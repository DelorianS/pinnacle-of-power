package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.Config;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * VOXEL SWARM
 * <ul>
 *   <li><b>Swarm Rush</b> (default cast): split into a dense swarm of your own skin voxels, surging up to 22 blocks
 *       in a single click along your aim (or snapping past a targeted mob), phasing through incoming attacks and fall
 *       damage while shredding enemies along the path and at the reform point.</li>
 *   <li><b>Hunting Swarm Assault</b> (sneak + aim at a mob): stay anchored while unleashing your voxel swarm to
 *       strike and shred the target and nearby enemies.</li>
 *   <li><b>Execution Reset</b>: killing any mob with the swarm refunds Resolve and cuts the remaining cooldown.</li>
 * </ul>
 */
public class VoxelSwarm extends Power {
    private static final double MAX_RANGE = 22.0;
    private static final double AIR_RANGE = 19.0;
    private static final double ASSAULT_RANGE = 20.0;
    private static final Set<UUID> ACTIVE = new HashSet<>();

    public VoxelSwarm() { super("voxel_swarm", 22, 70, 0xFF42F5B3); }

    public static boolean isDispersed(ServerPlayer p) { return ACTIVE.contains(p.getUUID()); }

    public static void clearPlayer(UUID id) { ACTIVE.remove(id); }

    /** Shared flight curve used identically by server movement and client voxel swarm interpolation. */
    public static Vec3 evalPath(Vec3 start, Vec3 dest, double arcHeight, double u) {
        double clamped = Mth.clamp(u, 0.0, 1.0);
        double ease = 1.0 - Math.pow(1.0 - clamped, 2.2);
        return start.lerp(dest, ease).add(0.0, Math.sin(Math.PI * clamped) * arcHeight, 0.0);
    }

    @Override
    public boolean cast(ServerPlayer p, ServerLevel level) {
        if (p.isShiftKeyDown()) {
            LivingEntity primary = crosshairTarget(p, level, ASSAULT_RANGE);
            if (primary != null) {
                return castAssault(p, level, primary);
            }
        }
        return castSwarmRush(p, level);
    }

    private boolean castAssault(ServerPlayer p, ServerLevel level, LivingEntity primary) {
        Fx.soundVar(level, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.9f, 1.2f);
        Fx.soundVar(level, p.position(), SoundEvents.SHULKER_TELEPORT, 0.65f, 1.4f);
        Fx.soundVar(level, p.position(), SoundEvents.PHANTOM_FLAP, 0.85f, 1.35f);
        Fx.send(level, p.position(), 96, FxKind.VOXEL_SWARM_ASSAULT, p.getId(), primary.getId(), 30);

        boolean[] resetTriggered = {false};
        SorceryCast.of(p).later(4, () -> {
            if (!p.isAlive() || p.level() != level || p.hasDisconnected()) return;
            Vec3 center = primary.position();

            if (primary.isAlive() && isValidTarget(p, primary)) {
                hurtMelee(p, primary, 8.0);
                Compat.stun(primary, Compat.Stun.LONG, 0.8f);
                Fx.send(level, center, 80, FxKind.VOXEL_SWARM_STRIKE, p.getId(), primary.getId(), 1);
                Fx.soundVar(level, center, SoundEvents.PLAYER_ATTACK_SWEEP, 0.95f, 1.2f);
                Fx.soundVar(level, center, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.9f, 1.15f);
                if (!primary.isAlive()) triggerKillReset(p, level, resetTriggered);
            }

            int chained = 0;
            for (LivingEntity sec : targetsAround(p, level, center, 5.0, 3.0)) {
                if (sec == primary) continue;
                hurtMelee(p, sec, 5.5);
                Compat.stun(sec, Compat.Stun.SHORT, 0.5f);
                Fx.send(level, sec.position(), 80, FxKind.VOXEL_SWARM_STRIKE, p.getId(), sec.getId(), 0);
                Fx.soundVar(level, sec.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 0.7f, 1.35f);
                if (!sec.isAlive()) triggerKillReset(p, level, resetTriggered);
                if (++chained >= 2) break;
            }

            if (primary.isAlive() && isValidTarget(p, primary)) {
                applyShred(p, level, primary, 30, resetTriggered);
            }
        });
        return true;
    }

    private boolean castSwarmRush(ServerPlayer p, ServerLevel level) {
        if (ACTIVE.contains(p.getUUID())) return false;

        Vec3 start = p.position();
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        LivingEntity lockedTarget = crosshairTarget(p, level, MAX_RANGE);

        Vec3 dest = resolveDestination(p, level, start, eye, look, lockedTarget);
        if (dest == null || (dest.distanceTo(start) < 1.5 && targetsAround(p, level, start, 4.0, 2.5).isEmpty())) {
            p.displayClientMessage(Component.literal("Path blocked").withStyle(ChatFormatting.RED), true);
            return false;
        }

        double dist = start.distanceTo(dest);
        int durationTicks = Mth.clamp((int) Math.ceil(dist / 2.2), 5, 11);

        Vec3 delta = dest.subtract(start);
        double horizDist = Math.hypot(delta.x, delta.z);
        double arcHeight = Math.abs(delta.y) < horizDist * 0.65 ? Math.min(1.5, dist * 0.08) : 0.0;
        if (arcHeight > 0.0) {
            Vec3 mid = start.lerp(dest, 0.5).add(0.0, arcHeight + 0.6, 0.0);
            if (!level.noCollision(p, boxAt(p, mid))) arcHeight = 0.0;
        }

        ACTIVE.add(p.getUUID());
        p.setNoGravity(true);
        p.fallDistance = 0;
        PowerData.setNoFallUntil(p, level.getGameTime() + durationTicks + 20);

        // Light scatter pulse against enemies crowding the caster's launch point.
        for (LivingEntity e : targetsAround(p, level, start, 2.6, 2.0)) {
            hurtMelee(p, e, 3.0);
            knockFrom(start, e, 0.55, 0.22);
        }

        Fx.send(level, start, 112, FxKind.VOXEL_SWARM_DASH,
                p.getId(), start.x, start.y, start.z, dest.x, dest.y, dest.z, arcHeight, durationTicks, p.yBodyRot);
        Fx.soundVar(level, start, SoundEvents.AMETHYST_BLOCK_CHIME, 0.9f, 1.25f);
        Fx.soundVar(level, start, SoundEvents.SHULKER_TELEPORT, 0.65f, 1.35f);
        Fx.soundVar(level, start, SoundEvents.PHANTOM_FLAP, 0.9f, 1.4f);

        final Vec3 finalDest = dest;
        final double finalArc = arcHeight;
        final int[] t = {0};
        final Set<UUID> hitInFlight = new HashSet<>();
        final boolean[] resetTriggered = {false};

        var cast = SorceryCast.of(p);
        Scheduler.repeat(() -> {
            if (cast.broken() || !p.isAlive() || p.level() != level || p.hasDisconnected()) {
                ACTIVE.remove(p.getUUID());
                p.setNoGravity(false);
                if (cast.broken()) {
                    p.setDeltaMovement(Vec3.ZERO);
                    p.hurtMarked = true;
                }
                return true;
            }

            t[0]++;
            Vec3 prevPos = evalPath(start, finalDest, finalArc, (t[0] - 1.0) / durationTicks);
            Vec3 curPos = evalPath(start, finalDest, finalArc, (double) t[0] / durationTicks);

            // Path slash across swept segment.
            AABB sweep = new AABB(prevPos, curPos).inflate(2.4, 1.4, 2.4);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, sweep, x -> isValidTarget(p, x))) {
                if (hitInFlight.contains(e.getUUID())) continue;
                Vec3 center = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
                double limit = e == lockedTarget ? 3.2 : 2.6;
                if (distToSegment(center, prevPos.add(0, 0.9, 0), curPos.add(0, 0.9, 0)) > limit) continue;

                hitInFlight.add(e.getUUID());
                if (e == lockedTarget) {
                    hurtMelee(p, e, 12.0);
                    Compat.stun(e, Compat.Stun.LONG, 0.8f);
                    Fx.send(level, e.position(), 80, FxKind.VOXEL_SWARM_STRIKE, p.getId(), e.getId(), 1);
                    if (e.isAlive()) applyShred(p, level, e, 30, resetTriggered);
                } else {
                    hurtMelee(p, e, 7.0);
                    Compat.stun(e, Compat.Stun.SHORT, 0.45f);
                    Fx.send(level, e.position(), 80, FxKind.VOXEL_SWARM_STRIKE, p.getId(), e.getId(), 0);
                }
                Fx.soundVar(level, e.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 1.25f);
                Fx.soundVar(level, e.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 0.85f, 1.2f);
                if (!e.isAlive()) triggerKillReset(p, level, resetTriggered);
            }

            if (t[0] < durationTicks) {
                p.fallDistance = 0;
                if (p.position().distanceTo(curPos) > 4.5) {
                    p.connection.teleport(curPos.x, curPos.y, curPos.z, 0f, 0f, RelativeMovement.ROTATION);
                } else {
                    Vec3 nextPos = evalPath(start, finalDest, finalArc, (double) (t[0] + 1) / durationTicks);
                    Vec3 vel = nextPos.subtract(p.position());
                    if (vel.lengthSqr() > 4.8 * 4.8) vel = vel.normalize().scale(4.8);
                    p.setDeltaMovement(vel);
                    p.hurtMarked = true;
                }
                return false;
            }

            // Arrival / reform
            ACTIVE.remove(p.getUUID());
            p.setNoGravity(false);
            p.fallDistance = 0;
            PowerData.setNoFallUntil(p, level.getGameTime() + 18);

            if (p.position().distanceToSqr(finalDest) > 0.64) {
                p.connection.teleport(finalDest.x, finalDest.y, finalDest.z, 0f, 0f, RelativeMovement.ROTATION);
            }

            Vec3 hd = new Vec3(finalDest.x - start.x, 0.0, finalDest.z - start.z);
            Vec3 carry = hd.lengthSqr() > 1e-4 ? hd.normalize().scale(0.22) : Vec3.ZERO;
            p.setDeltaMovement(carry);
            p.hurtMarked = true;

            int reformHits = 0;
            LivingEntity closestSurviving = null;
            double closestDist = Double.MAX_VALUE;
            for (LivingEntity e : targetsAround(p, level, finalDest, 3.2, 2.4)) {
                boolean already = hitInFlight.contains(e.getUUID());
                double d = horizontalDist(e.position(), finalDest);
                hurtMelee(p, e, already ? 3.0 : 5.0);
                knockFrom(finalDest, e, 0.55, 0.28);
                Compat.stun(e, d <= 1.8 ? Compat.Stun.LONG : Compat.Stun.SHORT, d <= 1.8 ? 0.7f : 0.5f);
                reformHits++;
                if (!e.isAlive()) {
                    triggerKillReset(p, level, resetTriggered);
                } else if (d < closestDist) {
                    closestDist = d;
                    closestSurviving = e;
                }
            }

            if (lockedTarget == null && closestSurviving != null) {
                applyShred(p, level, closestSurviving, 20, resetTriggered);
            }

            int totalHits = hitInFlight.size() + reformHits;
            Fx.send(level, finalDest, 96, FxKind.VOXEL_SWARM_REFORM, finalDest.x, finalDest.y, finalDest.z, totalHits);
            Fx.soundVar(level, finalDest, SoundEvents.AMETHYST_BLOCK_PLACE, 1.0f, 0.9f);
            Fx.soundVar(level, finalDest, SoundEvents.TRIDENT_RIPTIDE_1, 0.75f, 1.35f);
            Fx.soundVar(level, finalDest, SoundEvents.RESPAWN_ANCHOR_DEPLETE.get(), 0.55f, 1.4f);
            return true;
        });

        return true;
    }

    private void applyShred(ServerPlayer p, ServerLevel level, LivingEntity target, int durationTicks, boolean[] resetTriggered) {
        Fx.send(level, target.position(), 80, FxKind.VOXEL_SWARM_SHRED, p.getId(), target.getId(), durationTicks);
        SorceryCast.of(p).during(durationTicks, tick -> {
            if (tick == 0 || tick % 10 != 0) return;
            if (!p.isAlive() || p.level() != level || !target.isAlive()) return;
            hurtMelee(p, target, 2.0);
            Fx.soundVar(level, target.position(), SoundEvents.AMETHYST_BLOCK_HIT, 0.8f, 1.35f);
            if (!target.isAlive()) triggerKillReset(p, level, resetTriggered);
        }, () -> {}, () -> {});
    }

    private void triggerKillReset(ServerPlayer p, ServerLevel level, boolean[] resetTriggered) {
        if (resetTriggered[0] || !p.isAlive() || p.level() != level) return;
        resetTriggered[0] = true;
        PowerData.addMana(p, 12f);
        int cdLeft = PowerData.cooldownLeft(p, this);
        if (cdLeft > 0) {
            PowerData.setCooldown(p, this, Math.min(cdLeft, Math.max(12, (int) (cdLeft * 0.35))));
        }
        PowerManager.sync(p);
        Fx.soundVar(level, p.position(), SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7f, 1.35f);
        Fx.soundVar(level, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.85f, 1.3f);
    }

    private static Vec3 resolveDestination(ServerPlayer p, ServerLevel level, Vec3 start, Vec3 eye, Vec3 look, LivingEntity lockedTarget) {
        if (lockedTarget != null) {
            Vec3 tp = lockedTarget.position();
            Vec3 h = new Vec3(tp.x - start.x, 0.0, tp.z - start.z);
            if (h.lengthSqr() < 1e-4) h = new Vec3(look.x, 0.0, look.z);
            h = h.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : h.normalize();

            Vec3[] cands = {
                    tp.add(h.scale(2.2)),
                    tp.add(h.scale(1.4)),
                    tp.subtract(h.scale(1.4)),
                    tp
            };
            for (Vec3 cand : cands) {
                Vec3 fit = fitStandable(level, p, cand, lockedTarget.onGround());
                if (fit != null) return fit;
            }
        }

        var hit = level.clip(new ClipContext(eye, eye.add(look.scale(MAX_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.BLOCK) {
            var face = hit.getDirection();
            if (face.getStepY() == 0) {
                BlockPos bp = hit.getBlockPos();
                for (int dy = 1; dy <= 2; dy++) {
                    Vec3 ledge = new Vec3(bp.getX() + 0.5, bp.getY() + dy, bp.getZ() + 0.5);
                    if (ledge.distanceTo(start) <= MAX_RANGE + 1.5) {
                        Vec3 fit = fitStandable(level, p, ledge, true);
                        if (fit != null) return fit;
                    }
                }
            }

            Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
            Vec3 backed = hit.getLocation().add(normal.scale(0.45));
            Vec3 fit = fitStandable(level, p, backed, p.onGround());
            if (fit != null) return fit;

            double dist = Math.max(0.5, eye.distanceTo(hit.getLocation()) - 0.5);
            for (double d = dist; d >= 0.5; d -= 0.5) {
                Vec3 cand = start.add(look.scale(d));
                fit = fitStandable(level, p, cand, p.onGround());
                if (fit != null) return fit;
            }
            return null;
        }

        for (double d = AIR_RANGE; d >= 1.0; d -= 0.5) {
            Vec3 cand = start.add(look.scale(d));
            if (level.noCollision(p, boxAt(p, cand))) {
                Vec3 grounded = snapDown(level, p, cand, 1.5);
                return grounded != null ? grounded : cand;
            }
        }
        return null;
    }

    private static Vec3 fitStandable(ServerLevel level, ServerPlayer p, Vec3 cand, boolean preferGround) {
        if (level.noCollision(p, boxAt(p, cand))) {
            if (preferGround) {
                Vec3 g = snapDown(level, p, cand, 1.5);
                if (g != null) return g;
            }
            return cand;
        }
        Vec3 stepUp = cand.add(0.0, 1.0, 0.0);
        if (level.noCollision(p, boxAt(p, stepUp))) {
            Vec3 g = snapDown(level, p, stepUp, 1.0);
            return g != null ? g : stepUp;
        }
        return null;
    }

    private static Vec3 snapDown(ServerLevel level, ServerPlayer p, Vec3 pos, double maxDrop) {
        Vec3 lastValid = null;
        for (double dy = 0.0; dy <= maxDrop; dy += 0.25) {
            Vec3 probe = pos.subtract(0.0, dy, 0.0);
            if (level.noCollision(p, boxAt(p, probe))) {
                lastValid = probe;
            } else {
                break;
            }
        }
        return lastValid;
    }

    private static AABB boxAt(ServerPlayer p, Vec3 pos) {
        return p.getBoundingBox().move(pos.subtract(p.position()));
    }

    private static LivingEntity crosshairTarget(ServerPlayer p, ServerLevel level, double range) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        Vec3 end = eye.add(look.scale(range));
        var blockHit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 limit = blockHit.getLocation();

        EntityHitResult ehr = ProjectileUtil.getEntityHitResult(level, p, eye, limit,
                p.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0), e -> isValidTarget(p, e));
        if (ehr != null && ehr.getEntity() instanceof LivingEntity le) return le;

        LivingEntity best = null;
        double bestDot = 0.965;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range), x -> isValidTarget(p, x))) {
            Vec3 to = e.position().add(0.0, e.getBbHeight() * 0.55, 0.0).subtract(eye);
            double dist = to.length();
            if (dist < 1e-4 || dist > range) continue;
            double dot = to.scale(1.0 / dist).dot(look);
            if (dot > bestDot && p.hasLineOfSight(e)) {
                bestDot = dot;
                best = e;
            }
        }
        return best;
    }

    private static double distToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double lenSqr = ab.lengthSqr();
        if (lenSqr < 1e-6) return p.distanceTo(a);
        double u = Mth.clamp(p.subtract(a).dot(ab) / lenSqr, 0.0, 1.0);
        return p.distanceTo(a.add(ab.scale(u)));
    }
}
