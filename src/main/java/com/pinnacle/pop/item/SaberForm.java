package com.pinnacle.pop.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The lead hilt sets the form for both hands. Values are percentage bonuses. */
public enum SaberForm {
    NATIVE("", 18, 12, 12, 10, 0xFF78DFEE),
    DOMINION("_dominion", 36, 2, 20, 2, 0xFFFF805C),
    STILLWATER("_stillwater", 10, 18, 3, 14, 0xFF70BDFF),
    MERIDIAN("_meridian", 26, 8, 14, 6, 0xFFFFCE70);

    public final String suffix;
    public final int poise, speed, strength, agility, tint;

    SaberForm(String suffix, int poise, int speed, int strength, int agility, int tint) {
        this.suffix = suffix;
        this.poise = poise;
        this.speed = speed;
        this.strength = strength;
        this.agility = agility;
        this.tint = tint;
    }

    public Component title() { return Component.translatable("saber.pinnacleofpower.form." + ordinal()); }

    // Epic Fight binds capabilities when a stack is constructed. Recreate it with
    // the selected preset and preserve durability, cosmetics, enchantments and caps.
    public ItemStack equip(ItemStack original) {
        if (!(original.getItem() instanceof SaberItem saber) || saber.form == this) return original;
        CompoundTag saved = original.save(new CompoundTag());
        saved.putString("id", saber.design.variant(this).getId().toString());
        return ItemStack.of(saved);
    }
}
