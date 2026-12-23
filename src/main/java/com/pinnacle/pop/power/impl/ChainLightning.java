package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * CHAIN LIGHTNING
 * <ul>
 *   <li>Strikes what's under your crosshair (or the best target in a narrow cone). With nothing to hit it grounds
 *       out where you aim, shocking anything standing there, then still tries to arc onward.</li>
 *   <li>Arcs up to 5 more times, 2 ticks per jump, losing 15% damage per jump. Prefers monsters and never arcs
 *       to animals or villagers by itself.</li>
 *   <li><b>Conductive</b>: wet targets (water or rain) take +40% damage and the arc jumps 4 blocks further from them.</li>
 *   <li><b>Overcharge</b>: hitting a target struck in the last 4 seconds detonates its charge for an AoE discharge.</li>
 *   <li>Every hit causes an Epic Fight hit-stun, interrupting enemy attacks.</li>
 * </ul>
 */
public class ChainLightning extends Power {
    private static final double RANGE = 28;
    private static final int MAX_JUMPS = 5;
    private static final double JUMP_RANGE = 7, WET_BONUS_RANGE = 4;
    private static final int TICKS_PER_JUMP = 2;
    private static final int CHARGE_TICKS = 80;
    private static final double BASE_DAMAGE = 8;

    /** Entity -> game time its charge expires. Server thread only. */
    private static final Map<LivingEntity, Long> CHARGED = new WeakHashMap<>();

    public ChainLightning() { super("chain_lightning", 25, 100, 0xFFBBFF76); }

    private record Node(Vec3 pos, LivingEntity entity) {}

    @Override
    public boolean cast(ServerPlayer p, ServerLevel level) {
        Vec3 origin = handPos(p);
        LivingEntity primary = crosshairTarget(p, level);

        List<Node> chain = new ArrayList<>();
        if (primary != null) {
            chain.add(new Node(center(primary), primary));
        } else {
            Vec3 eye = p.getEyePosition();
            var hit = level.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            chain.add(new Node(hit.getLocation(), null));
        }

        // Build the arc path.
        Set<LivingEntity> used = new HashSet<>();
        if (primary != null) used.add(primary);
        while (chain.size() <= MAX_JUMPS) {
            Node cur = chain.get(chain.size() - 1);
            double range = JUMP_RANGE + (cur.entity != null && cur.entity.isInWaterRainOrBubble() ? WET_BONUS_RANGE : 0);
            LivingEntity next = nextTarget(p, level, cur.pos, range, used);
            if (next == null) break;
            used.add(next);
            chain.add(new Node(center(next), next));
        }

        Fx.soundVar(level, p.position(), SoundEvents.LIGHTNING_BOLT_THUNDER, 0.55f, 1.7f);
        Fx.soundVar(level, origin, SoundEvents.BEACON_DEACTIVATE, 0.6f, 2.0f);

        for (int i = 0; i < chain.size(); i++) {
            Node node = chain.get(i);
            Node prevNode = i == 0 ? null : chain.get(i - 1);
            int hop = i;
            Scheduler.later(i * TICKS_PER_JUMP, () -> {
                Vec3 from = prevNode == null ? handPos(p) : livePos(prevNode);
                strike(p, level, from, node, hop);
            });
        }
        return true;
    }

    private void strike(ServerPlayer p, ServerLevel level, Vec3 from, Node node, int hop) {
        LivingEntity e = node.entity;
        Vec3 to = livePos(node);
        boolean wet = e != null && e.isInWaterRainOrBubble();
        float power = hop == 0 ? 1f : Math.max(0.35f, 0.85f - hop * 0.1f);

        Fx.send(level, to, 80, FxKind.BOLT, from.x, from.y, from.z, to.x, to.y, to.z, power, wet ? 1 : 0);
        Fx.soundVar(level, to, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.9f, 1.35f + hop * 0.08f);

        double dmg = BASE_DAMAGE * Math.pow(0.85, hop) * (wet ? 1.4 : 1.0);
        if (e == null) {
            // Grounded strike: shock anything standing on the spot.
            for (LivingEntity t : targetsAround(p, level, to, 2.0, 2)) shock(p, t, dmg * 0.6);
            return;
        }
        if (!e.isAlive()) return;

        long now = level.getGameTime();
        Long charge = CHARGED.get(e);
        shock(p, e, dmg);
        if (charge != null && charge > now) {
            CHARGED.remove(e);
            discharge(p, level, to);
        } else {
            CHARGED.put(e, now + CHARGE_TICKS);
        }
    }

    private void shock(ServerPlayer p, LivingEntity t, double dmg) {
        hurtMagic(p, t, dmg);
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 1, false, false, true));
        Compat.stun(t, Compat.Stun.SHORT, 0.5f);
    }

    private void discharge(ServerPlayer p, ServerLevel level, Vec3 c) {
        Fx.send(level, c, 64, FxKind.DISCHARGE, c.x, c.y, c.z);
        Fx.soundVar(level, c, SoundEvents.TRIDENT_THUNDER, 0.9f, 1.4f);
        for (LivingEntity t : targetsAround(p, level, c, 3.0, 2.5)) {
            hurtMagic(p, t, 5);
            knockFrom(c, t, 0.45, 0.2);
            Compat.stun(t, Compat.Stun.LONG, 0.7f);
        }
    }

    /** Monsters first; animals and villagers are never auto-targeted by an arc. */
    private static LivingEntity nextTarget(ServerPlayer p, ServerLevel level, Vec3 from, double range, Set<LivingEntity> used) {
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : targetsAround(p, level, from, range, range)) {
            if (used.contains(e) || e instanceof Animal || e instanceof AbstractVillager) continue;
            double d = center(e).distanceTo(from);
            if (d > range) continue;
            double score = d - (e instanceof Enemy ? 100 : 0);
            if (score < bestScore) { bestScore = score; best = e; }
        }
        return best;
    }

    /** Exact crosshair entity first, then the most centred target in a narrow cone with line of sight. */
    private static LivingEntity crosshairTarget(ServerPlayer p, ServerLevel level) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        Vec3 end = eye.add(look.scale(RANGE));
        var blockHit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 limit = blockHit.getLocation();

        EntityHitResult ehr = ProjectileUtil.getEntityHitResult(level, p, eye, limit,
                p.getBoundingBox().expandTowards(look.scale(RANGE)).inflate(1), e -> isValidTarget(p, e));
        if (ehr != null && ehr.getEntity() instanceof LivingEntity le) return le;

        LivingEntity best = null;
        double bestDot = 0.965;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(RANGE), e -> isValidTarget(p, e))) {
            Vec3 to = center(e).subtract(eye);
            double dist = to.length();
            if (dist > RANGE) continue;
            double dot = to.scale(1 / dist).dot(look);
            if (dot > bestDot && p.hasLineOfSight(e)) { bestDot = dot; best = e; }
        }
        return best;
    }

    private static Vec3 livePos(Node n) { return n.entity != null && n.entity.isAlive() ? center(n.entity) : n.pos; }

    private static Vec3 center(LivingEntity e) { return e.position().add(0, e.getBbHeight() * 0.55, 0); }

    /** Approximate position of the casting hand so the bolt leaves the player's arm, not their face. */
    private static Vec3 handPos(ServerPlayer p) {
        Vec3 look = p.getLookAngle();
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
        double side = p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        return p.getEyePosition().add(look.scale(0.7)).add(right.scale(0.38 * side)).add(0, -0.4, 0);
    }
}
