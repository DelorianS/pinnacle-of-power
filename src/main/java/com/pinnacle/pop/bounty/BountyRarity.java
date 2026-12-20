package com.pinnacle.pop.bounty;

import net.minecraft.network.chat.Component;

/** Shared board colours and base Guild reputation. */
public enum BountyRarity {
    COMMON("Common",0xC2D1DC,75),
    UNCOMMON("Uncommon",0x85E891,95),
    RARE("Rare",0x65BDFF,140),
    EPIC("Epic",0xD3A0FF,180),
    LEGENDARY("Legendary",0xFFBD53,240);

    public final String label;
    public final int color, guildRep;

    BountyRarity(String label,int color,int guildRep) {
        this.label=label;
        this.color=color;
        this.guildRep=guildRep;
    }

    public Component title() { return Component.literal(label).withStyle(s -> s.withColor(color)); }
}
