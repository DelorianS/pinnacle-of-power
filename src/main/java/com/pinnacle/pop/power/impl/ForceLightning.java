package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.Config;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.ForcePath;
import com.pinnacle.pop.power.LightningPath;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import com.pinnacle.pop.power.Powers;
import com.pinnacle.pop.power.SkillTree;
import com.pinnacle.pop.quest.Deed;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Force Lightning and its Jedi counterpart share channel timing, pose and targeting.
 * <ul>
 *   <li>Hold the cast key to unleash continuous arcs of lightning from your fingertips.</li>
 *   <li>Ramps in intensity and arc count (up to 4 targets) over 2 seconds while imposing a deliberate slow stride.</li>
 *   <li>Shocks, convulses, and stuns targets every 4 ticks (+35% damage vs wet targets).</li>
 *   <li>Release after one second for a Sith blast or a Jedi healing pulse earned by hitting a foe.</li>
 * </ul>
 */
public class ForceLightning extends Power {
    private static final double RANGE = 16.0;
    private static final float DRAIN_PER_TICK = 0.85f;
    private static final int RAMP_TICKS = 40;
    private static final int RELEASE_MIN_TICKS = 20;
    private static final UUID STRIDE_UUID = UUID.fromString("3e7a90f4-4c6c-4a38-8d24-6d4757c4b8e2");
    private static final AttributeModifier CHANNEL_STRIDE = new AttributeModifier(
            STRIDE_UUID, "Force Lightning stride", -0.30, AttributeModifier.Operation.MULTIPLY_TOTAL);

    private static final class ChannelState {
        final ServerPlayer player;
        final ServerLevel level;
        final LightningPath path;
        final int rank, color;
        int ticks;
        List<LivingEntity> locked = List.of();
        Vec3 lastScorch;
        boolean connected;

        boolean healingReady() { return connected && ticks >= RELEASE_MIN_TICKS; }

        ChannelState(ServerPlayer player, ServerLevel level, ForceLightning power) {
            rank = SkillTree.rank(player, power);
            path = power.emerald ? LightningPath.UNBOUND : LightningPath.current(player);
            color = path.rgb(power.emerald, rank);
            this.player = player;
            this.level = level;
        }
    }

    private final Map<UUID, ChannelState> active = new HashMap<>();

    private final boolean emerald;
    private static final int HEAL_RADIUS = 6;

    public ForceLightning() { this(false); }

    public static ForceLightning emerald() { return new ForceLightning(true); }

    private ForceLightning(boolean emerald) {
        super(emerald ? "force_emerald_lightning" : "force_lightning", emerald ? 10 : 8,
                emerald ? 160 : 18, emerald ? 0xFF49FF9A : 0xFFB266FF);
        this.emerald = emerald;
    }

    @Override
    public boolean isChanneled() { return true; }

    @Override
    public boolean cast(ServerPlayer p, ServerLevel level) {
        if (isChanneling(p)) return false;
        startChannel(p, level);
        var tap = active.get(p.getUUID());
        Scheduler.later(12, () -> {
            if (active.get(p.getUUID()) == tap) stopChannel(p, false);
        });
        return true;
    }

    public boolean isChanneling(ServerPlayer p) {
        return active.containsKey(p.getUUID());
    }

    public void startChannel(ServerPlayer p, ServerLevel level) {
        if (active.containsKey(p.getUUID())) return;
        PowerData.addMana(p, -cost);
        PowerManager.sync(p);

        var attr = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr != null && !attr.hasModifier(CHANNEL_STRIDE)) attr.addTransientModifier(CHANNEL_STRIDE);

        ChannelState state = new ChannelState(p, level, this);
        active.put(p.getUUID(), state);
        if (ForcePath.current(p) == ForcePath.SITH)
            Quests.record(p, Deed.LIGHTNING);

        Fx.soundVar(level, p.position(), ForceSounds.START.get(), 1.1f, emerald ? 1.32f : 1.0f);
        updateTargetsAndSync(state, 0f, true);
    }

    private float intensity(ChannelState state) {
        int ramp = emerald ? RAMP_TICKS : RAMP_TICKS - 4 * (state.rank - 1);
        return Mth.clamp(state.ticks / (float) ramp, 0f, 1f);
    }

    public void stopChannel(ServerPlayer p, boolean allowFinisher) {
        ChannelState state = active.remove(p.getUUID());
        if (state == null) return;
        removeStride(p);

        ServerLevel level = state.level;
        float intensity = intensity(state);

        boolean release = allowFinisher && p.isAlive() && p.level() == level;
        if (release && emerald && state.healingReady() && !p.isSpectator() && !Police.detained(p)
                && SkillTree.isUnlocked(p, this) && Powers.get(PowerData.selected(p)) == this) {
            mend(p, level, state);
        } else if (release && !emerald && state.ticks >= RELEASE_MIN_TICKS) {
            List<LivingEntity> blastTargets = new ArrayList<>();
            for (LivingEntity t : state.locked) {
                if (t.isAlive() && isValidTarget(p, t) && p.hasLineOfSight(t)) blastTargets.add(t);
            }
            if (blastTargets.isEmpty() && state.lastScorch != null) {
                for (var t : targetsAround(p, level, state.lastScorch, 2.5, 2.5))
                    if (p.hasLineOfSight(t)) blastTargets.add(t);
            }
            var chain = state.path == LightningPath.VIOLET ? chain(state, blastTargets) : List.<Vec3>of();
            for (LivingEntity t : blastTargets) {
                if (state.path == LightningPath.CRIMSON && t == blastTargets.get(0) && !t.isInWaterRainOrBubble())
                    t.setSecondsOnFire(state.rank);
                if (state.path == LightningPath.VIOLET) weaken(t, state.rank);
                hurtMagic(p, t, 5.0 * intensity);
                knockFrom(p.position(), t, 0.75 + 0.45 * intensity, 0.28 + 0.16 * intensity);
                Compat.stun(t, intensity >= 0.75f ? Compat.Stun.KNOCKDOWN : Compat.Stun.LONG, 0.8f + 0.7f * intensity);
            }
            Vec3 releasePos = !blastTargets.isEmpty()
                    ? center(blastTargets.get(0))
                    : state.lastScorch != null
                    ? state.lastScorch
                    : p.getEyePosition().add(p.getLookAngle().scale(4.0));
            Fx.soundVar(level, p.position(), ForceSounds.RELEASE.get(), 1.15f, 0.98f);
            double[] discharge = new double[5 + 3 * chain.size()];
            discharge[0] = releasePos.x;
            discharge[1] = releasePos.y;
            discharge[2] = releasePos.z;
            discharge[3] = intensity;
            discharge[4] = state.color;
            int i = 5;
            for (Vec3 point : chain) {
                discharge[i++] = point.x;
                discharge[i++] = point.y;
                discharge[i++] = point.z;
            }
            Fx.send(level, releasePos, 96, FxKind.FORCE_LIGHTNING_RELEASE, discharge);
        }

        if (emerald) PowerManager.startCooldown(p, this);
        else {
            double mult = Config.COOLDOWN_MULT.get() * PowerData.cooldownMult(p);
            int cd = mult <= 0.0 ? 0 : Math.max(1, (int) Math.round(cooldownTicks * mult));
            PowerManager.applyCooldown(p, this, cd);
        }

        Fx.send(level, p.position(), 96, FxKind.FORCE_LIGHTNING_STATE, p.getId(), 0, 0, 0);
        PowerManager.sync(p);
    }

    private static void weaken(LivingEntity target, int rank) {
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * rank, 0, false, false));
    }

    // Each jump needs a clear path from the previous victim and may only strike a new threat.
    private static List<Vec3> chain(ChannelState state, List<LivingEntity> locked) {
        if (locked.isEmpty()) return List.of();
        var visited = new java.util.HashSet<>(locked);
        var points = new ArrayList<Vec3>();
        LivingEntity source = locked.get(0);
        for (int i = 0; i < state.rank / 2; i++) {
            LivingEntity from = source;
            double reach = 2 + .6 * state.rank;
            var next = state.level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(reach),
                    t -> !visited.contains(t) && from.distanceToSqr(t) <= reach*reach
                            && isForceThreat(state.player, t) && from.hasLineOfSight(t))
                    .stream().min(Comparator.comparingDouble(t -> from.distanceToSqr(t))).orElse(null);
            if (next == null) break;
            visited.add(next);
            points.add(center(next));
            hurtMagic(state.player, next, 1.5 + .5 * state.rank);
            weaken(next, state.rank);
            source = next;
        }
        return points;
    }

    // A volley earns one pulse, regardless of how many enemies the arcs struck.
    private void mend(ServerPlayer p, ServerLevel level, ChannelState state) {
        float amount = 1 + state.rank;
        p.heal(amount);
        for (ServerPlayer ally : level.getPlayers(other -> other != p && other.isAlive() && !other.isSpectator()
                && p.isAlliedTo(other) && p.distanceToSqr(other) <= HEAL_RADIUS * HEAL_RADIUS && p.hasLineOfSight(other))) {
            ally.heal(amount);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                    ally.getX(), ally.getY(.55), ally.getZ(), 12, .35, .5, .35, .02);
        }
        Fx.send(level, p.position(), 64, FxKind.EMERALD_RELEASE, p.getId(), HEAL_RADIUS, state.color);
        Fx.soundVar(level, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.25f);
    }

    public void clearPlayer(ServerPlayer p) {
        ChannelState state = active.remove(p.getUUID());
        if (state == null) return;
        removeStride(p);
        Fx.send(state.level, p.position(), 96, FxKind.FORCE_LIGHTNING_STATE, p.getId(), 0, 0, 0);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || active.isEmpty()) return;
        for (ChannelState state : List.copyOf(active.values())) {
            ServerPlayer p = state.player;
            ServerLevel level = state.level;
            if (!p.isAlive() || p.isSpectator() || p.hasDisconnected() || p.level() != level) {
                clearPlayer(p);
                continue;
            }

            if (Powers.get(PowerData.selected(p)) != this || !SkillTree.isUnlocked(p, this)) {
                stopChannel(p, false);
                continue;
            }
            state.ticks++;
            PowerData.addMana(p, -DRAIN_PER_TICK);
            if (PowerData.mana(p) <= 0.01f) {
                stopChannel(p, true);
                continue;
            }

            float intensity = intensity(state);
            boolean dealDamage = state.ticks % 4 == 1;
            boolean syncFx = state.ticks % 2 == 0;
            updateTargetsAndSync(state, intensity, syncFx || dealDamage);

            if (dealDamage) {
                double baseDmg = 2.2 + 1.4 * intensity;
                if (!state.locked.isEmpty()) {
                    for (LivingEntity t : state.locked) {
                        if (!t.isAlive()) continue;
                        double d = baseDmg * (t.isInWaterRainOrBubble() ? 1.35 : 1.0);
                        if (state.path == LightningPath.CRIMSON && t == state.locked.get(0))
                            d *= 1 + .10 * (state.rank - 1);
                        if (shock(p, t, d)) state.connected = true;
                    }
                } else if (!emerald && state.lastScorch != null) {
                    for (LivingEntity t : targetsAround(p, level, state.lastScorch, 1.8, 2.0)) {
                        shock(p, t, baseDmg * (t.isInWaterRainOrBubble() ? 1.35 : 1.0));
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent e) {
        for (ChannelState state : List.copyOf(active.values())) {
            removeStride(state.player);
        }
        active.clear();
    }

    private void updateTargetsAndSync(ChannelState state, float intensity, boolean sendPacket) {
        ServerPlayer p = state.player;
        ServerLevel level = state.level;
        int maxTargets = intensity >= 0.70f ? 4 : intensity >= 0.35f ? 3 : 2;
        if (emerald) maxTargets = Math.min(maxTargets, 3);
        double minDot = 0.86 - 0.08 * intensity;

        List<LivingEntity> found = coneTargets(p, level, minDot, maxTargets);
        state.locked = found;

        List<Vec3> pts = new ArrayList<>(Math.max(1, found.size()));
        if (!found.isEmpty()) {
            for (LivingEntity t : found) pts.add(center(t));
            state.lastScorch = pts.get(0);
        } else {
            Vec3 eye = p.getEyePosition();
            Vec3 end = eye.add(p.getLookAngle().scale(RANGE));
            var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            Vec3 aim = hit.getLocation();
            state.lastScorch = aim;
            pts.add(aim);
        }

        if (sendPacket) {
            int count = Math.min(4, pts.size());
            double[] payload = new double[6 + count * 3];
            payload[4 + count * 3] = state.color;
            payload[5 + count * 3] = state.path.ordinal();
            payload[0] = p.getId();
            payload[1] = !emerald ? 1 : state.healingReady() ? 3 : 2;
            payload[2] = intensity;
            payload[3] = count;
            for (int i = 0; i < count; i++) {
                Vec3 v = pts.get(i);
                int b = 4 + i * 3;
                payload[b] = v.x;
                payload[b + 1] = v.y;
                payload[b + 2] = v.z;
            }
            Fx.send(level, p.position(), 96, FxKind.FORCE_LIGHTNING_STATE, payload);
        }
    }

    private boolean eligible(ServerPlayer p, Entity target) {
        return emerald ? isForceThreat(p, target) : isValidTarget(p, target);
    }

    private List<LivingEntity> coneTargets(ServerPlayer p, ServerLevel level, double minDot, int maxTargets) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        Vec3 end = eye.add(look.scale(RANGE));
        var blockHit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        EntityHitResult ehr = ProjectileUtil.getEntityHitResult(level, p, eye, blockHit.getLocation(),
                p.getBoundingBox().expandTowards(look.scale(RANGE)).inflate(1.0), e -> eligible(p, e));
        LivingEntity exact = ehr != null && ehr.getEntity() instanceof LivingEntity le ? le : null;

        record Scored(LivingEntity entity, double score) {}
        List<Scored> pool = new ArrayList<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(RANGE), x -> eligible(p, x))) {
            Vec3 to = center(e).subtract(eye);
            double dist = to.length();
            if (dist < 0.25 || dist > RANGE) continue;
            double dot = to.scale(1.0 / dist).dot(look);
            if (e != exact && dot < minDot) continue;
            if (!p.hasLineOfSight(e)) continue;
            double score = (e == exact ? 100.0 : 0.0) + (e instanceof Enemy ? 20.0 : 0.0) + dot * 10.0 - dist * 0.25;
            pool.add(new Scored(e, score));
        }
        pool.sort(Comparator.comparingDouble((Scored s) -> s.score).reversed());

        List<LivingEntity> result = new ArrayList<>(Math.min(maxTargets, pool.size()));
        for (int i = 0; i < pool.size() && i < maxTargets; i++) {
            result.add(pool.get(i).entity);
        }
        return result;
    }

    private static boolean shock(ServerPlayer p, LivingEntity t, double amount) {
        boolean hit = t.hurt(p.level().damageSources().indirectMagic(p, p), dmg(amount));
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 2, false, false));
        Vec3 dv = t.getDeltaMovement();
        t.setDeltaMovement(dv.x * 0.45, Math.min(0.14, dv.y * 0.5 + 0.045), dv.z * 0.45);
        t.hurtMarked = true;
        Compat.stun(t, Compat.Stun.SHORT, 0.35f);
        return hit;
    }

    private static void removeStride(ServerPlayer p) {
        var attr = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr != null && attr.hasModifier(CHANNEL_STRIDE)) attr.removeModifier(CHANNEL_STRIDE);
    }

    private static Vec3 center(LivingEntity e) {
        return e.position().add(0.0, e.getBbHeight() * 0.55, 0.0);
    }
}
