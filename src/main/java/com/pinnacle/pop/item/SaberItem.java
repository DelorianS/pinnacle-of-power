package com.pinnacle.pop.item;

import com.pinnacle.pop.client.SaberRenderer;
import com.pinnacle.pop.client.ClientEvents;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.registry.Sabers.Design;
import com.pinnacle.pop.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.List;
import java.util.function.Consumer;

public final class SaberItem extends SwordItem {
    public final Design design;

    public SaberItem(Design design, int damage, float speed) {
        super(Tiers.NETHERITE, damage, speed, new Properties().fireResistant().rarity(Rarity.EPIC));
        this.design = design;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override public boolean applyForgeHandTransform(com.mojang.blaze3d.vertex.PoseStack pose,
                    net.minecraft.client.player.LocalPlayer player, net.minecraft.world.entity.HumanoidArm arm,
                    ItemStack held, float partial, float equip, float swing) {
                // The renderer animates the entire grip, including draw and attack motion.
                return true;
            }

            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return SaberRenderer.instance();
            }
        });
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker.level() instanceof ServerLevel level && !Compat.epicFight()) {
            Fx.soundVar(level, target.position(), Sabers.CLASH.get(), .9f, design.pitch);
            Sabers.impact(level, design, SaberStyle.read(stack), attacker, target, false);
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".style").withStyle(s -> s.withColor(SaberStyle.read(stack).color(design))));
        if (level != null && level.isClientSide)
            lines.add(Component.translatable("tooltip.pinnacleofpower.workshop", ClientEvents.WORKSHOP.getTranslatedKeyMessage(),
                    ClientEvents.FLOURISH.getTranslatedKeyMessage()).withStyle(ChatFormatting.AQUA));
        if (Compat.epicFight()) {
            lines.add(Component.translatable(getDescriptionId() + ".skill").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("tooltip.pinnacleofpower.saber_combo").withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
