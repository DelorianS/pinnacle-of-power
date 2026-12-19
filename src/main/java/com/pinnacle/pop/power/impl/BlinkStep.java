package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.util.Fx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;

/** Instant dash along the look vector. Slashes anything on the path and grants a short dodge window. */
public class BlinkStep extends Power {
    private static final double RANGE = 12;

    public BlinkStep() { super("blink_step", 15, 40, 0xFF8A5CFF); }

    @Override
    public boolean cast(ServerPlayer p, ServerLevel level) {
        Vec3 start = p.position();
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        var hit = level.clip(new ClipContext(eye, eye.add(look.scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double dist = Math.max(0, eye.distanceTo(hit.getLocation()) - 0.6);

        // Walk back from the far point until the player's hitbox fits.
        Vec3 dest = null;
        for (double d = dist; d >= 1.0; d -= 0.5) {
            Vec3 cand = start.add(look.scale(d));
            AABB box = p.getBoundingBox().move(cand.subtract(start));
            if (level.noCollision(p, box)) { dest = cand; break; }
        }
        if (dest == null) return false;

        Fx.line(level, ParticleTypes.REVERSE_PORTAL, start.add(0, 1, 0), dest.add(0, 1, 0), 0.35);
        level.sendParticles(ParticleTypes.PORTAL, start.x, start.y + 1, start.z, 40, 0.3, 0.8, 0.3, 0.6);

        // Slash everything along the path.
        AABB sweep = new AABB(start, dest).inflate(1.2, 1.0, 1.2);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, sweep, x -> x != p)) {
            Vec3 c = e.position().add(0, e.getBbHeight() / 2, 0);
            Vec3 ab = dest.subtract(start);
            double t = Math.max(0, Math.min(1, c.subtract(start).dot(ab) / ab.lengthSqr()));
            if (c.distanceTo(start.add(ab.scale(t))) < 1.6) {
                hurtMelee(p, e, 6);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            }
        }

        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0;
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 10, 4, false, false));
        level.sendParticles(ParticleTypes.PORTAL, dest.x, dest.y + 1, dest.z, 40, 0.3, 0.8, 0.3, 0.6);
        Fx.sound(level, start, SoundEvents.ENDERMAN_TELEPORT, 0.8f, 1.4f);
        Fx.sound(level, dest, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1.2f);
        Fx.impact(level, dest, 24, 0.25f, 5, 0.1f);
        return true;
    }
}
