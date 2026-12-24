package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Terrain;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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

import java.util.UUID;

/**
 * STARFALL LANCE (Cosmic tier)
 * <ul>
 *   <li>An orbital targeting reticle locks onto the ground where you aim while a thin guide laser drops from the
 *       sky.</li>
 *   <li>A column of stellar fire then hits for five and a half seconds. It follows your crosshair at a limited speed,
 *       so you can carve a molten trench through the landscape.</li>
 *   <li>The beam vaporizes terrain, fuses the rim into magma, basalt and obsidian, sets the area alight and
 *       incinerates anything caught in it (ignores hit immunity frames).</li>
 *   <li>When it ends, the beam collapses into a final detonation that blows out a crater.</li>
 * </ul>
 */
public class StarfallLance extends Power {
    public static final int TELEGRAPH = 34, BEAM = 110;
    private static final double RANGE = 128, TRACK_SPEED = 0.42;
    private static final double BEAM_R = 3.2, SEAR_R = 8, MAX_DEPTH = 22, FINALE_R = 7;

    public StarfallLance() { super("starfall_lance", 90, 900, 0xFFFF8A2A); }

    @Override
    public boolean cast(ServerPlayer p, ServerLevel level) {
        Vec3 target = groundAim(p, level, RANGE);
        if (target == null) {
            p.displayClientMessage(Component.literal("No ground in range"), true);
            return false;
        }
        Fx.send(level, target, 256, FxKind.STARFALL_TELEGRAPH, p.getId(), target.x, target.y, target.z, TELEGRAPH);
        Fx.sound(level, target, SoundEvents.BEACON_ACTIVATE, 3f, 0.5f);
        Fx.sound(level, target, SoundEvents.WARDEN_SONIC_CHARGE, 3f, 0.7f);
        Fx.soundVar(level, p.position(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 1f, 0.6f);
        PowerData.setNoFallUntil(p, level.getGameTime() + TELEGRAPH + BEAM + 80);

        UUID owner = p.getUUID();
        int casterId = p.getId();
        var cast = SorceryCast.of(p);
        Runnable cancel = () -> Fx.send(level, target, 400, FxKind.DISPEL, casterId, 0);
        cast.later(TELEGRAPH - 6, () -> Fx.sound(level, target, SoundEvents.PHANTOM_SWOOP, 4f, 0.4f));
        cast.later(TELEGRAPH, () -> fire(level, owner, casterId, target, cast, cancel), cancel);
        return true;
    }

    private static void fire(ServerLevel level, UUID ownerId, int casterId, Vec3 target, SorceryCast cast, Runnable cancel) {
        Vec3[] pos = {target};
        double floor = target.y - MAX_DEPTH;
        Fx.sound(level, target, SoundEvents.GENERIC_EXPLODE, 5f, 0.5f);
        Fx.sound(level, target, SoundEvents.LIGHTNING_BOLT_THUNDER, 5f, 0.6f);
        Fx.sound(level, target, SoundEvents.WARDEN_SONIC_BOOM, 4f, 0.6f);

        cast.during(BEAM, t -> {
            ServerPlayer owner = owner(level, ownerId);
            // Steer toward the caster's crosshair, but slowly: the beam has weight.
            if (owner != null && owner.isAlive()) {
                Vec3 aim = rawAim(owner, level, RANGE + 32);
                if (aim != null) {
                    Vec3 d = new Vec3(aim.x - pos[0].x, 0, aim.z - pos[0].z);
                    double len = d.length();
                    if (len > 0.05) pos[0] = pos[0].add(d.scale(Math.min(len, TRACK_SPEED) / len));
                }
            }
            Vec3 hit = surface(level, pos[0], floor);
            pos[0] = hit;

            // Drill: vaporize a sphere at the contact point every tick, scorch and ignite around it.
            Terrain.carve(level, owner, hit.add(0, -0.6, 0), BEAM_R, BEAM_R * 0.9, 220, null);
            if (t % 3 == 0) Terrain.scorch(level, owner, hit, BEAM_R + 0.3, BEAM_R + 2.4, 3, 0.35f);
            if (t % 2 == 0) Terrain.ignite(level, owner, hit, SEAR_R, 2);

            // Incinerate: everything in the column, from the crater floor up into the sky.
            if (t % 2 == 0) {
                AABB col = new AABB(hit.x - BEAM_R - 1, hit.y - 3, hit.z - BEAM_R - 1, hit.x + BEAM_R + 1, hit.y + 80, hit.z + BEAM_R + 1);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, col, e -> valid(owner, e))) {
                    if (horizontalDist(e.position(), hit) > BEAM_R + 0.6 + e.getBbWidth() * 0.5) continue;
                    e.invulnerableTime = 0;
                    e.hurt(source(level, owner), dmg(5));
                    e.setSecondsOnFire(10);
                    e.setDeltaMovement(e.getDeltaMovement().multiply(0.4, 0, 0.4).add(0, 0.12, 0));
                    e.hurtMarked = true;
                    Compat.stun(e, Compat.Stun.LONG, 0.6f);
                }
            }
            // Searing heat around the column pushes things away.
            if (t % 10 == 5) {
                for (LivingEntity e : around(level, owner, hit, SEAR_R, 6)) {
                    double d = horizontalDist(e.position(), hit);
                    if (d <= BEAM_R + 0.6) continue;
                    e.hurt(source(level, owner), dmg(2.5));
                    e.setSecondsOnFire(5);
                    knockFrom(hit, e, 0.55, 0.15);
                }
            }

            Fx.send(level, hit, 256, FxKind.STARFALL_BEAM, casterId, hit.x, hit.y, hit.z, BEAM - t);
            if (t % 4 == 0) Fx.impact(level, hit, 72, 0.32f, 8, 0.03f);
            if (t % 5 == 0) Fx.sound(level, hit, SoundEvents.FIRE_AMBIENT, 3f, 0.5f + level.random.nextFloat() * 0.2f);
            if (t % 8 == 0) Fx.sound(level, hit, SoundEvents.BLAZE_SHOOT, 2.5f, 0.35f);
            if (t % 20 == 0) Fx.sound(level, hit, SoundEvents.BEACON_AMBIENT, 4f, 0.5f);
            if (t % 14 == 7) Fx.sound(level, hit, SoundEvents.GENERIC_EXPLODE, 1.6f, 0.4f);
            if (t % 12 == 0 && level.random.nextBoolean()) Fx.sound(level, hit, SoundEvents.LAVA_POP, 2f, 0.6f);
        }, () -> finale(level, ownerId, casterId, pos[0]), cancel);
    }

    private static void finale(ServerLevel level, UUID ownerId, int casterId, Vec3 c) {
        ServerPlayer owner = owner(level, ownerId);
        Fx.send(level, c, 320, FxKind.STARFALL_END, casterId, c.x, c.y, c.z, FINALE_R);
        Fx.impact(level, c, 120, 1.6f, 34, 0.25f);
        Fx.sound(level, c, SoundEvents.GENERIC_EXPLODE, 7f, 0.45f);
        Fx.sound(level, c, SoundEvents.DRAGON_FIREBALL_EXPLODE, 5f, 0.5f);
        Fx.sound(level, c, SoundEvents.LIGHTNING_BOLT_THUNDER, 6f, 0.4f);
        Fx.sound(level, c, SoundEvents.WARDEN_SONIC_BOOM, 5f, 0.45f);

        Terrain.carve(level, owner, c.add(0, -1, 0), FINALE_R, FINALE_R * 0.75, 4000, null);
        Terrain.scorch(level, owner, c.add(0, -2, 0), FINALE_R - 1, FINALE_R + 3, 6, 0.55f);
        Terrain.ignite(level, owner, c, FINALE_R + 8, 40);

        double reach = FINALE_R + 5;
        for (LivingEntity e : around(level, owner, c, reach, 10)) {
            double d = horizontalDist(e.position(), c);
            double falloff = 1.0 - (d / reach) * 0.65;
            e.invulnerableTime = 0;
            e.hurt(source(level, owner), dmg(26 * falloff));
            e.setSecondsOnFire(10);
            knockFrom(c, e, 2.2 * falloff, 0.9 * falloff + 0.3);
            Compat.stun(e, Compat.Stun.KNOCKDOWN, 2.5f);
        }
    }

    // ------------------------------------------------------------------ shared helpers (also used by Event Horizon)

    static ServerPlayer owner(ServerLevel level, UUID id) {
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
        return p != null && p.level() == level ? p : null;
    }

    static boolean valid(ServerPlayer owner, LivingEntity e) {
        return owner != null ? isValidTarget(owner, e) : e.isAlive() && !e.isSpectator();
    }

    static java.util.List<LivingEntity> around(ServerLevel level, ServerPlayer owner, Vec3 c, double radius, double height) {
        if (owner != null) return targetsAround(owner, level, c, radius, height);
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius, height, radius),
                e -> e.isAlive() && horizontalDist(e.position(), c) <= radius);
    }

    static DamageSource source(ServerLevel level, ServerPlayer owner) {
        return owner != null ? level.damageSources().indirectMagic(owner, owner) : level.damageSources().magic();
    }

    /** Top of the ground (solid or fluid) under {@code at}, scanning from a few blocks above it down to {@code floor}. */
    static Vec3 surface(ServerLevel level, Vec3 at, double floor) {
        BlockPos.MutableBlockPos m = BlockPos.containing(at.x, at.y + 10, at.z).mutable();
        while (m.getY() > floor && m.getY() > level.getMinBuildHeight()) {
            BlockPos below = m.below();
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty() || !level.getFluidState(below).isEmpty()) {
                return new Vec3(at.x, m.getY(), at.z);
            }
            m.move(0, -1, 0);
        }
        return new Vec3(at.x, Math.max(floor, level.getMinBuildHeight() + 1), at.z);
    }

    /** Where the crosshair meets a block or valid target, or null if nothing is in range. */
    static Vec3 rawAim(ServerPlayer p, ServerLevel level, double range) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        var hit = level.clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        var ehr = ProjectileUtil.getEntityHitResult(level, p, eye, hit.getLocation(),
                p.getBoundingBox().expandTowards(look.scale(range)).inflate(1), e -> isValidTarget(p, e));
        if (ehr != null) return ehr.getEntity().position();
        return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
    }

    /** Crosshair point dropped to the ground (up to 48 blocks down); aiming at the sky projects 40 blocks out. */
    static Vec3 groundAim(ServerPlayer p, ServerLevel level, double range) {
        Vec3 point = rawAim(p, level, range);
        if (point == null) point = p.getEyePosition().add(p.getLookAngle().scale(40));
        BlockPos.MutableBlockPos m = BlockPos.containing(point.x, point.y + 0.5, point.z).mutable();
        for (int i = 0; i < 48; i++) {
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
