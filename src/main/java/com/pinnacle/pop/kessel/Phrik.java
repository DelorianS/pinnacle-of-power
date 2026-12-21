package com.pinnacle.pop.kessel;

import com.pinnacle.pop.armor.Plating;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

public final class Phrik extends Item {
    public static final int REWARD = 4;

    Phrik() { super(new Properties().rarity(Rarity.RARE).fireResistant()); }

    static boolean plated(ItemStack stack) { return Plating.PHRIK.installed(stack); }
}
