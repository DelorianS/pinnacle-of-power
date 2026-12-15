package com.pinnacle.pop.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

/** Cosmetic chest equipment. No armor model or vanilla chestplate is drawn underneath. */
public final class JediCloak extends Item implements Equipable {
    public final String fabric;

    public JediCloak(String fabric) {
        super(new Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
        this.fabric = fabric;
    }

    @Override public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.CHEST; }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return swapWithEquipmentSlot(this,level,player,hand);
    }
}
