package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.net.CombatCue;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.util.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** A dome where time crawls for everyone but you: enemies nearly stop, projectiles hang in the air. */
public class StasisField extends Power {
    private static final double RADIUS = 8;
    public static final int DURATION = 100;

    public StasisField() { super("stasis_field", 40, 300, 0xFF64E78D); }

    @Override
    public boolean cast(ServerPlayer p, ServerLevel level) {
        Vec3 c = p.position();
        List<Projectile> frozen = new ArrayList<>();
        Fx.sound(level, c, SoundEvents.BEACON_ACTIVATE, 1f, 0.5f);
        Fx.impact(level, c, 24, 0.3f, 8, -0.08f);

        CombatCue.STASIS.field(level,c,RADIUS);
        Runnable release = () -> {
            for (Projectile pr : frozen) if (pr.isAlive()) pr.setNoGravity(false);
            Fx.sound(level, c, SoundEvents.BEACON_DEACTIVATE, 1f, 0.8f);
        };
        SorceryCast.of(p).during(DURATION, t -> {
            // Caster moves through time faster.
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 6, 1, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 6, 1, false, false));

            var box = new net.minecraft.world.phys.AABB(c, c).inflate(RADIUS, 4, RADIUS);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, x -> x != p)) {
                if (e.position().distanceTo(c) <= RADIUS) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 6, 5, false, false));
            }
            for (Projectile pr : level.getEntitiesOfClass(Projectile.class, box)) {
                if (pr.getOwner() == p || pr.position().distanceTo(c) > RADIUS) continue;
                if (!frozen.contains(pr)) frozen.add(pr);
                pr.setDeltaMovement(Vec3.ZERO);
                pr.setNoGravity(true);
            }
        }, release, release);
        return true;
    }
}
