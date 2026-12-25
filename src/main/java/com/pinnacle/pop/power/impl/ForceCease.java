package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.ForcePose;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.*;
import com.pinnacle.pop.story.Campaign;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.level.Level;

public final class ForceCease extends Power {
    private static final String UNTIL = "cease_until", GUARD = "cease_guard_until";

    public ForceCease() { super("force_cease", 30, 440, 0xFF72E7FF); }

    public boolean silenced(ServerPlayer p) {
        return PowerData.root(p).getLong(UNTIL) > p.level().getGameTime();
    }

    @Override public boolean cast(ServerPlayer p, ServerLevel level) {
        if (!SkillTree.isUnlocked(p, this)) return false;
        var target = aimedThreat(p, level, 12);
        if (!(target instanceof SpellcasterIllager)
                && !(target instanceof ServerPlayer other && (Campaign.sorcery(other) || Playtest.active(other)))) {
            p.displayClientMessage(Component.literal("Aim at a sorcerer or spellcasting illager within 12 blocks"), true);
            return false;
        }
        var data = target instanceof ServerPlayer other ? PowerData.root(other) : target.getPersistentData();
        long now = level.getGameTime();
        if (data.getLong(GUARD) > now) {
            p.displayClientMessage(Component.literal("This caster is protected against Force Cease"), true);
            return false;
        }
        int duration = 40 + 5 * (SkillTree.rank(p, this) - 1);
        // Protection belongs to the victim so multiple attackers cannot chain silences.
        data.putLong(GUARD, now + duration + 200);
        if (target instanceof ServerPlayer other) {
            data.putLong(UNTIL, now + duration);
            SorceryCast.interrupt(other);
            Powers.SILVER_INSTINCT.end(other);
            PowerData.setSurgeUntil(other, 0);
            other.displayClientMessage(Component.literal("Force Cease  ·  Sorcery blocked for " + duration / 20f + "s"), true);
        } else if (target instanceof SpellcasterIllager mob) {
            IllagerAccess.interrupt(mob);
            Scheduler.repeat(() -> {
                if (!mob.isAlive() || mob.level() != level || level.getGameTime() >= now + duration) return true;
                IllagerAccess.interrupt(mob);
                return false;
            });
        }
        if (Compat.epicFight()) ForcePose.cast(p, ForceArt.Move.PUSH);
        Fx.send(level, p.position(), 112, FxKind.CEASE, p.getId(), target.getId(), duration);
        Fx.sound(level, target.position(), SoundEvents.BEACON_DEACTIVATE, .8f, 1.65f);
        return true;
    }

    // Vanilla's spell goal and spell enum are protected nested types. Leave movement and targeting alone.
    private abstract static class IllagerAccess extends SpellcasterIllager {
        private IllagerAccess(EntityType<? extends SpellcasterIllager> type, Level level) { super(type, level); }

        static void interrupt(SpellcasterIllager mob) {
            mob.goalSelector.getRunningGoals().filter(g -> g.getGoal() instanceof SpellcasterUseSpellGoal)
                    .forEach(WrappedGoal::stop);
            mob.setIsCastingSpell(IllagerSpell.NONE);
        }
    }
}
