package com.pinnacle.pop.power;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;

import java.util.WeakHashMap;

/** The paths share the existing Force Lightning rank. Testing never spends or edits real training. */
public enum LightningPath {
    UNBOUND(0x689EFF, 0x689EFF, 0x689EFF, 0x689EFF, 0x689EFF),
    CRIMSON(0x689EFF, 0xB775ED, 0xF04896, 0xFF284E, 0xFF1018),
    VIOLET(0x689EFF, 0x787AFF, 0x8950FF, 0xA433FF, 0xBD16FF);

    private static final int[] EMERALD = {0xFF970A, 0xFFD21C, 0xCBFA15, 0x72FF24, 0x10FF69};
    private static final String KEY = "lightning_path";
    private static final WeakHashMap<ServerPlayer, LightningPath> trials = new WeakHashMap<>();
    private final int[] colors;

    LightningPath(int... colors) { this.colors = colors; }

    public int rgb(boolean emerald, int rank) {
        return (emerald ? EMERALD : colors)[Mth.clamp(rank, 1, SkillTree.MAX_RANK)-1];
    }

    public static LightningPath current(ServerPlayer player) {
        if (ForcePath.current(player) == ForcePath.TEST) return trials.getOrDefault(player, UNBOUND);
        if (SkillTree.trainedRank(player, Powers.FORCE_LIGHTNING) < 2) return UNBOUND;
        return switch (PowerData.root(player).getCompound("force_ranks").getString(KEY)) {
            case "CRIMSON" -> CRIMSON;
            case "VIOLET" -> VIOLET;
            default -> UNBOUND;
        };
    }

    public boolean choose(ServerPlayer player, int expectedRank) {
        var power = Powers.FORCE_LIGHTNING;
        if (this == UNBOUND || !SkillTree.isUnlocked(player, power) || expectedRank != SkillTree.rank(player, power)
                || power.isChanneling(player) || PowerData.cooldownLeft(player, power) > 0) return false;
        if (ForcePath.current(player) == ForcePath.TEST) {
            trials.put(player, this);
        } else {
            // Choosing at rank I buys rank II once. Old saves can specialise without paying twice.
            if (expectedRank == 1 && !SkillTree.upgrade(player, Powers.indexOf(power), 1)) return false;
            var root = PowerData.root(player);
            var ranks = root.getCompound("force_ranks");
            ranks.putString(KEY, name());
            root.put("force_ranks", ranks);
        }
        PowerManager.sync(player);
        return true;
    }
}
