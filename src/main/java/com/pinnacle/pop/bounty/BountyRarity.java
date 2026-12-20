package com.pinnacle.pop.bounty;

import com.pinnacle.pop.registry.SpaceRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.Supplier;

/** A dossier's guaranteed handover reward. Resolve registered items only after startup. */
public enum BountyRarity {
    COMMON("Common",0xC2D1DC,75,2,() -> SpaceRegistry.NUTRITION_BAR.get()),
    UNCOMMON("Uncommon",0x85E891,95,2,() -> Items.ENDER_PEARL),
    RARE("Rare",0x65BDFF,140,1,() -> Items.GOLDEN_APPLE),
    EPIC("Epic",0xD3A0FF,180,3,() -> Items.DIAMOND),
    LEGENDARY("Legendary",0xFFBD53,240,1,() -> Items.NETHERITE_INGOT);

    public final String label;
    public final int color, guildRep;
    private final int count;
    private final Supplier<Item> item;

    BountyRarity(String label,int color,int guildRep,int count,Supplier<Item> item) {
        this.label=label;
        this.color=color;
        this.guildRep=guildRep;
        this.count=count;
        this.item=item;
    }

    public ItemStack supplies() { return new ItemStack(item.get(),count); }

    public Component title() { return Component.literal(label).withStyle(s -> s.withColor(color)); }

    public Component contents() {
        return Component.literal(count+" × ").append(item.get().getDescription());
    }
}
