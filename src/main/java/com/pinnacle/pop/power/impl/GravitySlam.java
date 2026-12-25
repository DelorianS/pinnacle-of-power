package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * GRAVITY SLAM
 * <ol>
 *   <li><b>Leap</b> (grounded cast): launch skyward and slightly forward. Cast while airborne to skip straight to the hover.</li>
 *   <li><b>Hover</b>: hang at the apex while a gravity well drags nearby enemies together beneath you.</li>
 *   <li><b>Dive</b>: plunge along your look direction (always at least 35 degrees down). Steer it mid-flight.</li>
 *   <li><b>Impact</b>: crash on the ground or on an enemy. Damage and radius scale with the height fallen.
 *       Enemies in the core are launched up and knocked down (Epic Fight), outer ring is blown outward.</li>
 * </ol>
 */
public class GravitySlam extends Power {
    private static final int HOVER_TICKS = 6;
    private static final int MAX_DIVE_TICKS = 40;
    private static final double DIVE_SPEED = 2.4;
    private static final Set<UUID> ACTIVE = new HashSet<>();

    public GravitySlam() { super("gravity_slam", 30, 160, 0xFF9B6BFF); }

    private enum Phase { ASCEND, HOVER, DIVE }

    @Override
    public boolean cast(ServerPlayer p, ServerLevel level) {
        if (ACTIVE.contains(p.getUUID())) return false;
        ACTIVE.add(p.getUUID());

        boolean grounded = p.onGround();
        Phase[] phase = {grounded ? Phase.ASCEND : Phase.HOVER};
        int[] t = {0}, phaseT = {0};
        double[] peak = {p.getY()};
        double[] lastY = {p.getY()};

        if (grounded) {
            Vec3 look = p.getLookAngle();
            Vec3 h = new Vec3(look.x, 0, look.z);
            h = h.lengthSqr() > 1e-4 ? h.normalize().scale(0.45) : Vec3.ZERO;
            p.setDeltaMovement(h.x, 1.25, h.z);
            p.hurtMarked = true;
            Fx.send(level, p.position(), 48, FxKind.SLAM_LEAP, p.getX(), p.getY(), p.getZ());
            Fx.soundVar(level, p.position(), SoundEvents.ENDER_DRAGON_FLAP, 0.9f, 0.75f);
            Fx.soundVar(level, p.position(), SoundEvents.WARDEN_SONIC_CHARGE, 0.35f, 1.6f);
        } else {
            startHover(p, level);
        }

        var cast = SorceryCast.of(p);
        Scheduler.repeat(() -> {
            if (cast.broken() || !p.isAlive() || p.level() != level || p.hasDisconnected()) {
                if (cast.broken()) PowerData.setNoFallUntil(p, Math.max(PowerData.noFallUntil(p), level.getGameTime() + 60));
                ACTIVE.remove(p.getUUID());
                return true;
            }
            t[0]++; phaseT[0]++;
            p.fallDistance = 0;
            peak[0] = Math.max(peak[0], p.getY());
            double rise = p.getY() - lastY[0];
            lastY[0] = p.getY();

            switch (phase[0]) {
                case ASCEND -> {
                    // Server-side player velocity isn't simulated; use the observed climb rate instead.
                    if ((phaseT[0] > 3 && rise < 0.12) || phaseT[0] > 14) {
                        phase[0] = Phase.HOVER; phaseT[0] = 0;
                        startHover(p, level);
                    }
                }
                case HOVER -> {
                    p.setDeltaMovement(0, 0.02, 0);
                    p.hurtMarked = true;
                    pullEnemies(p, level);
                    if (phaseT[0] >= HOVER_TICKS) {
                        phase[0] = Phase.DIVE; phaseT[0] = 0;
                        Fx.send(level, p.position(), 64, FxKind.SLAM_DIVE, p.getId(), MAX_DIVE_TICKS);
                        Fx.soundVar(level, p.position(), SoundEvents.TRIDENT_RIPTIDE_3, 1f, 0.55f);
                    }
                }
                case DIVE -> {
                    // Re-applied every tick so the player can steer the dive with their camera.
                    Vec3 look = p.getLookAngle();
                    Vec3 dir = new Vec3(look.x, Math.min(look.y, -0.57), look.z).normalize();
                    p.setDeltaMovement(dir.scale(DIVE_SPEED));
                    p.hurtMarked = true;

                    boolean hitEntity = !level.getEntitiesOfClass(LivingEntity.class,
                            p.getBoundingBox().inflate(0.5).expandTowards(dir.scale(1.2)), e -> isValidTarget(p, e)).isEmpty();
                    if (p.onGround() || p.isInWater() || hitEntity || phaseT[0] > MAX_DIVE_TICKS) {
                        ACTIVE.remove(p.getUUID());
                        PowerData.setNoFallUntil(p, level.getGameTime() + 10);
                        p.setDeltaMovement(Vec3.ZERO);
                        p.hurtMarked = true;
                        if (phaseT[0] <= MAX_DIVE_TICKS) impact(p, level, peak[0] - p.getY());
                        return true;
                    }
                }
            }
            if (t[0] > 120) { ACTIVE.remove(p.getUUID()); return true; } // hard safety stop
            return false;
        });
        return true;
    }

    private static void startHover(ServerPlayer p, ServerLevel level) {
        Fx.send(level, p.position(), 48, FxKind.SLAM_HOVER, p.getId(), HOVER_TICKS);
        Fx.soundVar(level, p.position(), SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.6f);
        Fx.soundVar(level, p.position(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.7f, 0.7f);
    }

    /** Gravity well: drag enemies below toward the landing zone so the slam catches a group. */
    private static void pullEnemies(ServerPlayer p, ServerLevel level) {
        Vec3 c = p.position();
        for (LivingEntity e : targetsAround(p, level, c, 9, 14)) {
            if (e.getY() > c.y + 2) continue;
            Vec3 to = new Vec3(c.x - e.getX(), 0, c.z - e.getZ());
            double d = to.length();
            if (d < 1.0) continue;
            Vec3 pull = to.scale(Math.min(0.16, d * 0.05) / d);
            e.setDeltaMovement(e.getDeltaMovement().add(pull.x, 0, pull.z));
            e.hurtMarked = true;
        }
    }

    private static void impact(ServerPlayer p, ServerLevel level, double fell) {
        Vec3 c = p.position();
        double f = Math.min(Math.max(fell, 0), 20);
        float power = (float) (f / 20.0);
        double radius = 4.0 + f * 0.16;
        double damage = 8 + f * 0.5;
        double core = radius * 0.4;

        for (LivingEntity e : targetsAround(p, level, c, radius, 3)) {
            double d = horizontalDist(e.position(), c);
            double falloff = 1.0 - (d / radius) * 0.55;
            hurtMelee(p, e, damage * falloff);
            if (d <= core) {
                // Juggle: launched up, knocked down when they land (Epic Fight).
                e.setDeltaMovement(e.getDeltaMovement().multiply(0.2, 0, 0.2).add(0, 0.7 + power * 0.35, 0));
                e.hurtMarked = true;
                Compat.stun(e, Compat.Stun.KNOCKDOWN, 2.0f);
            } else {
                knockFrom(c, e, 1.15 * falloff, 0.38);
                Compat.stun(e, Compat.Stun.LONG, 0.8f);
            }
        }

        Fx.send(level, c, 96, FxKind.SLAM_IMPACT, c.x, c.y, c.z, radius, power);
        var state = level.getBlockState(BlockPos.containing(c.x, c.y - 0.2, c.z));
        if (!state.isAir()) Fx.soundVar(level, c, state.getSoundType().getBreakSound(), 1.5f, 0.6f);
        Fx.soundVar(level, c, SoundEvents.GENERIC_EXPLODE, 0.9f + power, 0.75f - power * 0.15f);
        Fx.soundVar(level, c, SoundEvents.ANVIL_LAND, 0.8f, 0.45f);
        Fx.soundVar(level, c, SoundEvents.WARDEN_ATTACK_IMPACT, 1.2f, 0.7f);
    }
}
