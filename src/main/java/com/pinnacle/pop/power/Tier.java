package com.pinnacle.pop.power;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.network.chat.Component;

/** Skill-tree tiers. Each tier is a column in the tree; unlocking a power costs its tier's skill points. */
public enum Tier {
    MORTAL(1, 0xFFB8C4CC),
    ADEPT(3, 0xFF5FD38A),
    ASCENDANT(6, 0xFF4FA8FF),
    COSMIC(12, 0xFFFF8A2A),
    GOD(20, 0xFFFFE27A);

    /** Skill points needed to unlock a power of this tier (starter powers are free). */
    public final int cost;
    /** ARGB colour used by the skill tree and HUD. */
    public final int color;

    Tier(int cost, int color) { this.cost = cost; this.color = color; }

    public Component displayName() {
        return Component.translatable("tier." + PinnacleOfPower.MODID + "." + name().toLowerCase(java.util.Locale.ROOT));
    }
}
