package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.entity.MeteorEntity;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * METEOR CALL
 * <ul>
 *   <li>A blazing sigil burns onto the ground where you aim (snapped to the ground, or under a targeted enemy).
 *       It spins faster and a closing ring counts down: enemies can see it coming and dodge.</li>
 *   <li>A meteor (GeckoLib model) streaks in at an angle from behind you and lands as the ring closes.</li>
 *   <li>Impact: heavy damage with falloff, ignites, blows enemies outward, knockdown in the core (Epic Fight).
 *       Never breaks blocks.</li>
 *   <li>Leaves a molten crater that burns enemies standing in it for 5 seconds.</li>
 * </ul>
 */
public class MeteorCall extends Power {
    public static final float RADIUS = 6.5f;
    private static final int TELEGRAPH = 36, FLIGHT = 24;
    private static final int CRATER_TICKS = 100;
    private static final double CRATER_RADIUS = 3.5;
    private static final double RANGE = 48;

    public MeteorCall() { super("meteor_call", 50, 400, 0xFF9BFF39); }

    @Override
    public boolean cast(ServerPlayer p, ServerLevel level) {
        Vec3 target = aimPoint(p, level);
        if (target == null) {
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("No ground to strike"), true);
            return false;
        }

        Vec3 look = p.getLookAngle();
        Vec3 h = new Vec3(look.x, 0, look.z);
        h = h.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : h.normalize();
        Vec3 side = new Vec3(-h.z, 0, h.x).scale((level.random.nextDouble() - 0.5) * 8);
        // Enter from beyond the target, flying toward the caster, so they watch it streak in.
        Vec3 start = target.add(h.scale(20)).add(side).add(0, 40, 0);

        Fx.send(level, target, 96, FxKind.METEOR_TELEGRAPH, target.x, target.y, target.z, RADIUS, TELEGRAPH);
        Fx.sound(level, target, SoundEvents.BEACON_POWER_SELECT, 1.6f, 0.5f);
        Fx.sound(level, target, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.4f, 0.55f);
        Fx.soundVar(level, p.position(), SoundEvents.EVOKER_PREPARE_ATTACK, 0.7f, 0.6f);

        SorceryCast.of(p).later(TELEGRAPH - FLIGHT, () -> {
            MeteorEntity meteor = MeteorEntity.create(level, p, start, target, FLIGHT, RADIUS);
            level.addFreshEntity(meteor);
            Scheduler.later(FLIGHT + 3, meteor::impactNow); // no-op if it already landed
            Fx.sound(level, target, SoundEvents.FIRECHARGE_USE, 2.5f, 0.45f);
            Fx.sound(level, target.add(0, 20, 0), SoundEvents.BLAZE_SHOOT, 3f, 0.4f);
        });
        SorceryCast.of(p).later(TELEGRAPH - 10, () -> Fx.sound(level, target, SoundEvents.PHANTOM_SWOOP, 3f, 0.5f));
        return true;
    }

    /** Called by the meteor entity when it lands. {@code owner} may be null if the caster logged out. */
    public static void impact(ServerLevel level, ServerPlayer owner, Vec3 c, float radius) {
        double core = radius * 0.45;
        var targets = owner != null ? targetsAround(owner, level, c, radius, 4)
                : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius, 4, radius), LivingEntity::isAlive);

        for (LivingEntity e : targets) {
            double d = horizontalDist(e.position(), c);
            if (d > radius) continue;
            double falloff = 1.0 - (d / radius) * 0.6;
            e.hurt(source(level, owner), dmg(22 * falloff));
            e.setSecondsOnFire(5);
            knockFrom(c, e, 1.5 * falloff, 0.55 + 0.35 * falloff);
            Compat.stun(e, d <= core ? Compat.Stun.KNOCKDOWN : Compat.Stun.LONG, d <= core ? 2.5f : 1.0f);
        }

        Fx.send(level, c, 160, FxKind.METEOR_IMPACT, c.x, c.y, c.z, radius, CRATER_TICKS);
        Fx.sound(level, c, SoundEvents.GENERIC_EXPLODE, 4f, 0.55f);
        Fx.sound(level, c, SoundEvents.DRAGON_FIREBALL_EXPLODE, 2.5f, 0.6f);
        Fx.sound(level, c, SoundEvents.LIGHTNING_BOLT_THUNDER, 3f, 0.45f);
        Fx.sound(level, c, SoundEvents.ANVIL_LAND, 1.5f, 0.3f);

        // Molten crater: burns anything inside every half second.
        Scheduler.during(CRATER_TICKS, t -> {
            if (t % 10 != 0) return;
            if (t % 20 == 0) Fx.sound(level, c, SoundEvents.LAVA_AMBIENT, 1.2f, 0.7f + level.random.nextFloat() * 0.3f);
            var inside = owner != null && owner.isAlive() ? targetsAround(owner, level, c, CRATER_RADIUS, 2)
                    : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(CRATER_RADIUS, 2, CRATER_RADIUS), LivingEntity::isAlive);
            for (LivingEntity e : inside) {
                e.hurt(source(level, owner), dmg(2.0));
                e.setSecondsOnFire(3);
            }
        }, () -> Fx.sound(level, c, SoundEvents.FIRE_EXTINGUISH, 1f, 0.6f));
    }

    private static DamageSource source(ServerLevel level, ServerPlayer owner) {
        return owner != null ? level.damageSources().indirectMagic(owner, owner) : level.damageSources().magic();
    }

    /** Crosshair enemy's feet, else the block you're looking at; aiming at the sky snaps down to the ground. */
    private static Vec3 aimPoint(ServerPlayer p, ServerLevel level) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        var hit = level.clip(new ClipContext(eye, eye.add(look.scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        var ehr = ProjectileUtil.getEntityHitResult(level, p, eye, hit.getLocation(),
                p.getBoundingBox().expandTowards(look.scale(RANGE)).inflate(1), e -> isValidTarget(p, e));
        Vec3 point = ehr != null ? ehr.getEntity().position() : hit.getLocation();
        if (ehr == null && hit.getType() == HitResult.Type.MISS) point = eye.add(look.scale(24));

        // Drop to the ground (up to 32 blocks).
        BlockPos.MutableBlockPos m = BlockPos.containing(point.x, point.y + 0.5, point.z).mutable();
        for (int i = 0; i < 32; i++) {
            BlockPos below = m.below();
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty() || !level.getFluidState(below).isEmpty()) {
                return new Vec3(point.x, m.getY(), point.z);
            }
            m.move(0, -1, 0);
            if (m.getY() <= level.getMinBuildHeight()) break;
        }
        return null;
    }
}
