package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.ForcePose;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.*;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** Each pulse draws only from real health lost after damage mitigation. */
public final class ForceDrain extends Power {
    private static final int REACH = 10;
    private final Set<ServerPlayer> active = Collections.newSetFromMap(new WeakHashMap<>());

    public ForceDrain() { super("force_drain", 32, 320, 0xFFFF536E); }

    @Override public boolean cast(ServerPlayer p, ServerLevel level) {
        if (!SkillTree.isUnlocked(p, this) || active.contains(p)) return false;
        var victim = aimedThreat(p, level, REACH);
        if (victim == null) {
            p.displayClientMessage(Component.literal("Aim at a threat within 10 blocks"), true);
            return false;
        }
        if (victim instanceof ServerPlayer other)
            other.displayClientMessage(Component.literal("Force Drain! Break sight or move beyond 10 blocks"), true);
        if (Compat.epicFight()) ForcePose.cast(p, ForceArt.Move.PULL);
        Fx.sound(level, victim.position(), SoundEvents.SOUL_ESCAPE, .8f, .6f);
        Fx.send(level, p.position(), 64, FxKind.DRAIN, p.getId(), victim.getId(), 0);
        active.add(p);
        boolean duel = victim instanceof ServerPlayer;
        float damage = dmg(5 + .5 * (SkillTree.rank(p, this) - 1)) * (duel ? .65f : 1);
        int[] age = {0};
        Scheduler.repeat(() -> {
            if (!p.isAlive() || p.isSpectator() || p.hasDisconnected() || p.level() != level || Police.detained(p)
                    || Powers.get(PowerData.selected(p)) != this || !SkillTree.isUnlocked(p, this)
                    || victim.level() != level || !isForceThreat(p, victim) || !p.hasLineOfSight(victim)
                    || p.distanceToSqr(victim) > REACH * REACH
                    || p.getLookAngle().dot(victim.getEyePosition().subtract(p.getEyePosition()).normalize()) < .72) {
                active.remove(p);
                return true;
            }
            int tick = ++age[0];
            if (tick == 6 || tick == 18 || tick == 30) {
                float before = victim.getHealth();
                if (victim.hurt(level.damageSources().indirectMagic(p, p), damage)) {
                    float lost = before - victim.getHealth();
                    if (lost > 0) {
                        p.heal(Math.min(duel ? 1 : 1.5f, lost * .5f));
                        Fx.send(level, p.position(), 64, FxKind.DRAIN, p.getId(), victim.getId(), tick);
                        Fx.sound(level, p.position(), SoundEvents.SOUL_ESCAPE, .6f, .85f + tick * .02f);
                    }
                }
            }
            if (tick < 30) return false;
            active.remove(p);
            return true;
        });
        return true;
    }
}
