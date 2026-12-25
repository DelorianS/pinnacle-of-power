package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * VOXEL LEGION
 * <ul>
 *   <li>Duplicates the caster's voxel body into an autonomous hunting army of 6 voxel clones.</li>
 *   <li>Clones fan out across nearby enemies, flank, and strike them repeatedly for 8 seconds.</li>
 *   <li><b>Replicate</b>: whenever a clone scores a kill, it splits into an extra duplicate (up to 10 total).</li>
 * </ul>
 */
public class VoxelLegion extends Power {
    private static final int INITIAL_CLONES = 6;
    private static final int MAX_CLONES = 10;
    private static final int DURATION = 160;
    private static final double SEARCH_RADIUS = 18.0;
    private static final int ATTACK_CD = 14;
    private static final double CLONE_SPEED = 1.15;
    private static final double CLONE_DAMAGE = 4.5;

    private static final Set<UUID> ACTIVE = new HashSet<>();

    public VoxelLegion() { super("voxel_legion", 45, 260, 0xFF36EB83); }

    public static void clearPlayer(UUID id) { ACTIVE.remove(id); }

    private static final class CloneUnit {
        final int id;
        Vec3 pos;
        float yaw;
        int attackCd;
        LivingEntity target;
        final double orbitAngle;

        CloneUnit(int id, Vec3 pos, float yaw, int attackCd, double orbitAngle) {
            this.id = id;
            this.pos = pos;
            this.yaw = yaw;
            this.attackCd = attackCd;
            this.orbitAngle = orbitAngle;
        }
    }

    @Override
    public boolean cast(ServerPlayer p, ServerLevel level) {
        if (ACTIVE.contains(p.getUUID())) return false;
        ACTIVE.add(p.getUUID());

        List<CloneUnit> clones = new ArrayList<>(MAX_CLONES);
        int[] nextId = {1};
        Vec3 center = p.position();
        for (int i = 0; i < INITIAL_CLONES; i++) {
            double ang = (Math.PI * 2.0 * i) / INITIAL_CLONES;
            Vec3 spawnPos = center.add(Math.cos(ang) * 0.2, 0.0, Math.sin(ang) * 0.2);
            float yaw = (float) Math.toDegrees(Math.atan2(-Math.cos(ang), Math.sin(ang)));
            clones.add(new CloneUnit(nextId[0]++, spawnPos, yaw, 2 + i * 2, ang));
        }

        Fx.send(level, center, 96, FxKind.VOXEL_LEGION_START, p.getId(), INITIAL_CLONES, DURATION);
        sendSync(level, p, clones);
        Fx.soundVar(level, center, SoundEvents.AMETHYST_BLOCK_CHIME, 0.95f, 1.15f);
        Fx.soundVar(level, center, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.9f, 1.35f);
        Fx.soundVar(level, center, SoundEvents.SHULKER_TELEPORT, 0.7f, 1.3f);

        int[] t = {0};
        var cast = SorceryCast.of(p);
        Scheduler.repeat(() -> {
            if (cast.broken() || !p.isAlive() || p.level() != level || p.hasDisconnected()) {
                ACTIVE.remove(p.getUUID());
                Fx.send(level, p.position(), 96, FxKind.VOXEL_LEGION_END, p.getId());
                return true;
            }

            t[0]++;
            List<LivingEntity> candidates = targetsAround(p, level, p.position(), SEARCH_RADIUS, 10.0);
            List<LivingEntity> targets = preferEnemies(candidates);

            Map<UUID, Integer> assigned = new HashMap<>();
            for (CloneUnit c : clones) {
                if (c.target != null && (!c.target.isAlive() || !targets.contains(c.target))) {
                    c.target = null;
                }
                if (c.target != null) {
                    assigned.merge(c.target.getUUID(), 1, Integer::sum);
                }
            }

            for (CloneUnit c : clones) {
                if (c.target == null && !targets.isEmpty()) {
                    LivingEntity best = pickBalancedTarget(c, targets, assigned);
                    c.target = best;
                    if (best != null) assigned.merge(best.getUUID(), 1, Integer::sum);
                }
            }

            boolean spawned = false;
            List<CloneUnit> added = new ArrayList<>();
            for (CloneUnit c : clones) {
                if (c.attackCd > 0) c.attackCd--;

                if (c.target != null && c.target.isAlive()) {
                    LivingEntity tgt = c.target;
                    double ang = c.orbitAngle + t[0] * 0.14;
                    double flank = 1.45 + tgt.getBbWidth() * 0.45;
                    Vec3 goal = tgt.position().add(Math.cos(ang) * flank, 0.0, Math.sin(ang) * flank);
                    c.pos = moveToward(c.pos, goal, CLONE_SPEED);
                    c.yaw = yawToward(c.pos, tgt.position());

                    double reach = 2.8 + tgt.getBbWidth() * 0.5;
                    if (c.attackCd <= 0 && c.pos.distanceTo(tgt.position()) <= reach) {
                        Vec3 from = c.pos;
                        hurtMelee(p, tgt, CLONE_DAMAGE);
                        Compat.stun(tgt, Compat.Stun.SHORT, 0.35f);
                        Fx.send(level, tgt.position(), 96, FxKind.VOXEL_LEGION_STRIKE,
                                p.getId(), c.id, from.x, from.y + 0.85, from.z, tgt.getId());
                        Fx.soundVar(level, tgt.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.65f, 1.35f);
                        Fx.soundVar(level, tgt.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 0.7f, 1.25f);
                        c.attackCd = ATTACK_CD;

                        Vec3 through = tgt.position().subtract(from);
                        if (through.lengthSqr() > 1e-4) {
                            c.pos = tgt.position().add(through.normalize().scale(0.95));
                        }

                        if (!tgt.isAlive() && clones.size() + added.size() < MAX_CLONES) {
                            double dupAng = (Math.PI * 2.0 * (clones.size() + added.size())) / MAX_CLONES;
                            CloneUnit dup = new CloneUnit(nextId[0]++, tgt.position(), c.yaw, 6, dupAng);
                            added.add(dup);
                            spawned = true;
                            Fx.soundVar(level, dup.pos, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.9f, 1.45f);
                            Fx.send(level, dup.pos, 80, FxKind.VOXEL_SWARM_STRIKE, p.getId(), tgt.getId(), 1);
                        }
                    }
                } else {
                    double ang = c.orbitAngle + t[0] * 0.12;
                    Vec3 goal = p.position().add(Math.cos(ang) * 3.2, 0.0, Math.sin(ang) * 3.2);
                    if (c.pos.distanceToSqr(goal) > 16.0 * 16.0) {
                        c.pos = goal;
                    } else {
                        c.pos = moveToward(c.pos, goal, CLONE_SPEED * 1.15);
                    }
                    c.yaw = yawToward(c.pos, goal.add(-Math.sin(ang), 0.0, Math.cos(ang)));
                }
            }
            if (!added.isEmpty()) clones.addAll(added);

            if (t[0] >= DURATION) {
                Set<UUID> burstHit = new HashSet<>();
                for (CloneUnit c : clones) {
                    for (LivingEntity e : targets) {
                        if (!e.isAlive() || burstHit.contains(e.getUUID())) continue;
                        if (c.pos.distanceTo(e.position()) <= 2.8 + e.getBbWidth() * 0.5) {
                            burstHit.add(e.getUUID());
                            hurtMelee(p, e, 3.0);
                            knockFrom(c.pos, e, 0.4, 0.18);
                        }
                    }
                }
                ACTIVE.remove(p.getUUID());
                Fx.send(level, p.position(), 96, FxKind.VOXEL_LEGION_END, p.getId());
                Fx.soundVar(level, p.position(), SoundEvents.AMETHYST_BLOCK_PLACE, 0.95f, 0.95f);
                Fx.soundVar(level, p.position(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.get(), 0.55f, 1.35f);
                return true;
            }

            if (t[0] % 2 == 0 || spawned) {
                sendSync(level, p, clones);
            }
            return false;
        });

        return true;
    }

    private static List<LivingEntity> preferEnemies(List<LivingEntity> all) {
        List<LivingEntity> enemies = new ArrayList<>();
        for (LivingEntity e : all) {
            if (e instanceof Enemy) enemies.add(e);
        }
        return enemies.isEmpty() ? all : enemies;
    }

    private static LivingEntity pickBalancedTarget(CloneUnit clone, List<LivingEntity> targets, Map<UUID, Integer> assigned) {
        LivingEntity best = null;
        int bestCount = Integer.MAX_VALUE;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity cand : targets) {
            if (!cand.isAlive()) continue;
            int cnt = assigned.getOrDefault(cand.getUUID(), 0);
            double d = clone.pos.distanceToSqr(cand.position());
            if (cnt < bestCount || (cnt == bestCount && d < bestDist)) {
                bestCount = cnt;
                bestDist = d;
                best = cand;
            }
        }
        return best;
    }

    private static Vec3 moveToward(Vec3 pos, Vec3 goal, double speed) {
        Vec3 delta = goal.subtract(pos);
        double dist = delta.length();
        if (dist <= speed || dist < 1e-4) return goal;
        return pos.add(delta.scale(speed / dist));
    }

    private static float yawToward(Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        if (dx * dx + dz * dz < 1e-5) return 0f;
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    private static void sendSync(ServerLevel level, ServerPlayer caster, List<CloneUnit> clones) {
        int count = Math.min(MAX_CLONES, clones.size());
        double[] payload = new double[2 + count * 6];
        payload[0] = caster.getId();
        payload[1] = count;
        for (int i = 0; i < count; i++) {
            CloneUnit c = clones.get(i);
            int base = 2 + i * 6;
            payload[base] = c.id;
            payload[base + 1] = c.pos.x;
            payload[base + 2] = c.pos.y;
            payload[base + 3] = c.pos.z;
            payload[base + 4] = c.yaw;
            payload[base + 5] = (c.target != null && c.target.isAlive()) ? c.target.getId() : -1;
        }
        Fx.send(level, caster.position(), 96, FxKind.VOXEL_LEGION_SYNC, payload);
    }
}
