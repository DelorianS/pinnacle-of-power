package com.pinnacle.pop.power;

import com.pinnacle.pop.util.Reward;
import com.pinnacle.pop.Config;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.story.Campaign;
import com.pinnacle.pop.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

/**
 * Server-side skill tree rules. Campaign lessons grant Force techniques, skill points improve each technique.
 * Sorcery and legacy Force purchases use the tier costs and prerequisites.
 */
public final class SkillTree {

    public static boolean enabled() { return Config.SKILL_TREE.get(); }

    /** Whether {@code p} may select and cast {@code power}. */
    public static boolean isUnlocked(Player p, Power power) {
        return Playtest.active(p) || isUnlocked(p, power, ForcePath.current(p), Campaign.sorcery(p));
    }

    public static boolean learned(Player p, Power power) {
        return isUnlocked(p, power, ForcePath.earned(p), Campaign.sorcery(p));
    }

    /** The Guild career, or a free-study world where the player has already closed a contract. */
    public static boolean hunter(Player p) {
        return Playtest.active(p) || Campaign.stage(p) == Campaign.Stage.HUNTER
                || !Campaign.active(p) && com.pinnacle.pop.bounty.Bounties.wins(p) > 0;
    }

    private static boolean isUnlocked(Player p, Power power, ForcePath path, boolean sorcery) {
        if (power.isAssassin())
            return hunter(p) && (!enabled() || power.starter || PowerData.hasUnlocked(p, power));
        if (power == Powers.FORCE_CEASE || power == Powers.FORCE_DRAIN)
            return path == ForcePath.TEST || path.grants(power)
                    && com.pinnacle.pop.mmo.GalacticLevel.at(com.pinnacle.pop.mmo.GalacticLevel.total(p)).level()
                    >= (power == Powers.FORCE_CEASE ? 35 : 40);
        if (power == Powers.ONLY_THE_FORCE)
            return path == ForcePath.TEST || (path.grants(power) || path == ForcePath.LEGACY && PowerManager.isJedi(p))
                    && com.pinnacle.pop.mmo.GalacticLevel.at(com.pinnacle.pop.mmo.GalacticLevel.total(p)).level() >= 50;
        if (power == Powers.SABER_TRIAD)
            return path == ForcePath.TEST || path.grants(power) && Powers.SABER_TRIAD.meetsLevel(p);
        // Apply story gates before starter flags, config and admin-granted purchases.
        if (power.isForce() && (path != ForcePath.LEGACY || ForcePath.requiresTraining(power))) return path.grants(power);
        if (!power.isForce() && !sorcery) return false;
        return !enabled() || power.starter || PowerData.hasUnlocked(p, power);
    }

    private static boolean storyGate(Player p, Power power) {
        if (ForcePath.requiresTraining(power)) return true;
        if (power.isAssassin()) return !hunter(p);
        return power.isForce() ? ForcePath.current(p) != ForcePath.LEGACY : !Campaign.sorcery(p);
    }

    public static final String HUNTER_GATE = "Sign on as a Bounty Hunter, or close a bounty contract in free study.";

    public static String lockReason(Player p, Power power) {
        if (power.isAssassin() && !hunter(p)) return HUNTER_GATE;
        if (storyGate(p, power)) return ForcePath.instruction(power);
        return "Unlock this power in the skill tree (O).";
    }

    public static boolean prerequisitesMet(Player p, Power power) {
        for (String id : power.requires) {
            Power req = Powers.byId(id);
            if (req != null && !isUnlocked(p, req)) return false;
        }
        return true;
    }

    /** Bit i set = power i is usable. Sent to the client for the HUD and tree screen. */
    public static long unlockedMask(Player p) {
        return unlockedMask(p, ForcePath.current(p), Campaign.sorcery(p));
    }

    static long unlockedMask(Player p, ForcePath path, boolean sorcery) {
        long mask = 0;
        for (int i = 0; i < Math.min(64, Powers.count()); i++)
            if (Playtest.active(p) || isUnlocked(p, Powers.get(i), path, sorcery)) mask |= 1L << i;
        return mask;
    }

    public static final int MAX_RANK = 5;

    public static boolean canRank(Power power) { return power.isForce() && power != Powers.ONLY_THE_FORCE; }

    public static int rank(Player p, Power power) {
        if (power.isForce() && ForcePath.current(p)==ForcePath.TEST) return MAX_RANK;
        return trainedRank(p, power);
    }

    public static int trainedRank(Player p, Power power) {
        int saved = PowerData.root(p).getCompound("force_ranks").getInt(power.id);
        return Math.max(1, Math.min(MAX_RANK, saved));
    }

    static byte[] ranks(Player p, ForcePath path) {
        byte[] ranks = new byte[Powers.count()];
        for (Power power : Powers.all()) {
            if (canRank(power)) ranks[Powers.indexOf(power)] = (byte) (path == ForcePath.TEST ? MAX_RANK : trainedRank(p, power));
        }
        return ranks;
    }

    // Price is the current rank. A repeated request for the same purchase cannot buy another rank.
    public static boolean upgrade(ServerPlayer p, int index, int expectedRank) {
        if (index < 0 || index >= Powers.count()) return false;
        Power power = Powers.get(index);
        if (!canRank(power) || !isUnlocked(p, power)) return false;
        int current = rank(p, power);
        if (current != expectedRank || current >= MAX_RANK || PowerData.skillPoints(p) < current) return false;
        var root = PowerData.root(p);
        var ranks = root.getCompound("force_ranks");
        ranks.putInt(power.id, current + 1);
        root.put("force_ranks", ranks);
        PowerData.setSkillPoints(p, PowerData.skillPoints(p) - current);
        celebrate(p, power);
        PowerManager.sync(p);
        return true;
    }

    public enum Result { OK, ALREADY, PREREQUISITES, POINTS, STORY }

    /** Spends skill points to unlock {@code power}. */
    public static Result tryUnlock(ServerPlayer p, Power power) {
        if (isUnlocked(p, power)) return Result.ALREADY;
        if (storyGate(p, power)) return Result.STORY;
        if (!prerequisitesMet(p, power)) return Result.PREREQUISITES;
        int cost = power.skillCost();
        if (PowerData.skillPoints(p) < cost) return Result.POINTS;
        PowerData.setSkillPoints(p, PowerData.skillPoints(p) - cost);
        PowerData.setUnlocked(p, power, true);
        celebrate(p, power);
        return Result.OK;
    }

    /** Handles an unlock request from the skill tree screen, with chat feedback. */
    public static void requestUnlock(ServerPlayer p, int index) {
        if (index < 0 || index >= Powers.count()) return;
        Power power = Powers.get(index);
        switch (tryUnlock(p, power)) {
            case OK -> {
                // Jump straight to the new power so it can be tried immediately.
                PowerManager.select(p, index);
                Reward.SKILL.flash(p,"Unlocked",power.displayName().copy()
                        .withStyle(s -> s.withColor(power.tier.color & 0xFFFFFF)));
                return;
            }
            case PREREQUISITES -> p.displayClientMessage(Component.literal("Unlock its prerequisites first").withStyle(ChatFormatting.RED), true);
            case POINTS -> p.displayClientMessage(Component.literal("Not enough skill points").withStyle(ChatFormatting.RED), true);
            case STORY -> p.displayClientMessage(Component.literal(lockReason(p, power)).withStyle(ChatFormatting.GOLD), true);
            case ALREADY -> { PowerManager.select(p, index); return; }
        }
        PowerManager.sync(p);
    }

    /** Admin grant: unlocks without cost or prerequisites. */
    public static void grant(ServerPlayer p, Power power) { PowerData.setUnlocked(p, power, true); }

    public static void revoke(ServerPlayer p, Power power) {
        PowerData.setUnlocked(p, power, false);
        if (PowerData.selected(p) == Powers.indexOf(power)) ensureSelectable(p);
    }

    /** Moves the selection off a locked power (e.g. after a revoke, or an old save). */
    public static void ensureSelectable(ServerPlayer p) {
        int sel = PowerData.selected(p);
        if (isUnlocked(p, Powers.get(sel))) return;
        for (int i = 0; i < Powers.count(); i++) {
            if (isUnlocked(p, Powers.get(i))) { PowerData.setSelected(p, i); return; }
        }
        // No selectable arts yet. Start on the Force page with its first lesson highlighted.
        PowerData.setSelected(p, Powers.indexOf(Powers.FORCE_PUSH));
    }

    /** Awards points for every XP level above the player's previous peak. Called each tick. */
    public static void tickLevels(ServerPlayer p) {
        int level = p.experienceLevel, peak = PowerData.peakLevel(p);
        if (level <= peak) return;
        PowerData.setPeakLevel(p, level);
        int gained = (level - peak) * Config.SKILL_POINTS_PER_LEVEL.get();
        if (gained <= 0) return;
        PowerData.setSkillPoints(p, PowerData.skillPoints(p) + gained);
        if (enabled() && p.tickCount > 40) { // stay quiet for the retroactive grant at login
            Reward.SKILL.flash(p,"Level up",Component.literal("+" + gained + " skill point" + (gained == 1 ? "" : "s")
                    + "  (" + PowerData.skillPoints(p) + ")   [O] Skill tree"));
        }
        PowerManager.sync(p);
    }

    private static void celebrate(ServerPlayer p, Power power) {
        if (!(p.level() instanceof ServerLevel l)) return;
        Fx.send(l, p.position(), 48, FxKind.MANA_GAIN, p.getX(), p.getY(), p.getZ(), 1, 1);
        Fx.soundVar(l, p.position(), SoundEvents.PLAYER_LEVELUP, 0.8f, power.tier.ordinal() >= Tier.COSMIC.ordinal() ? 0.6f : 1.1f);
        if (power.tier.ordinal() >= Tier.COSMIC.ordinal()) {
            Fx.sound(l, p.position(), SoundEvents.BEACON_ACTIVATE, 1f, 0.7f);
            Fx.sound(l, p.position(), SoundEvents.END_PORTAL_SPAWN, 0.5f, 1.4f);
        }
    }

    private SkillTree() {}
}
