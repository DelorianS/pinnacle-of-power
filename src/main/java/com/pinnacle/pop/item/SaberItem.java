package com.pinnacle.pop.item;

import com.pinnacle.pop.entity.ReturningSaber;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import com.google.common.collect.Multimap;
import com.google.common.collect.ImmutableMultimap;
import java.util.UUID;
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
    private static final String OFF = "PinnacleBladeOff";
    private static final UUID POISE_ID = UUID.fromString("711d5d88-4ece-4976-832f-cc8151f34990");
    private static final UUID SPEED_ID = UUID.fromString("711d5d88-4ece-4976-832f-cc8151f34991");
    private static final UUID STRENGTH_ID = UUID.fromString("711d5d88-4ece-4976-832f-cc8151f34992");
    private static final UUID AGILITY_ID = UUID.fromString("711d5d88-4ece-4976-832f-cc8151f34993");
    private static final Multimap<Attribute, AttributeModifier> EMPTY = ImmutableMultimap.of();

    public static boolean lit(ItemStack stack) {
        return stack.getItem() instanceof SaberItem && !ReturningSaber.away(stack) && (stack.getTag() == null || !stack.getTag().getBoolean(OFF));
    }

    public static boolean pairedSolstice(LivingEntity player) {
        var main = player.getMainHandItem();
        var off = player.getOffhandItem();
        return main.getItem() instanceof SaberItem lead && lead.design == Design.SOLSTICE
                && off.getItem() instanceof SaberItem second && second.design == Design.SOLSTICE
                && lit(main) && lit(off);
    }

    @Override public void inventoryTick(ItemStack stack,Level level,net.minecraft.world.entity.Entity holder,int slot,boolean selected) {
        super.inventoryTick(stack,level,holder,slot,selected);
        if(level instanceof ServerLevel server && ReturningSaber.away(stack)) ReturningSaber.validate(server,stack);
    }

    public static void toggle(LivingEntity player) {
        if(ReturningSaber.away(player.getMainHandItem())) return;
        ItemStack main = player.getMainHandItem();
        boolean shutDown = lit(main.getItem() instanceof SaberItem ? main : player.getOffhandItem());
        for (ItemStack stack : player.getHandSlots()) {
            if (!(stack.getItem() instanceof SaberItem)) continue;
            if (shutDown) stack.getOrCreateTag().putBoolean(OFF, true);
            else stack.removeTagKey(OFF);
        }
    }

    public final Design design;

    public final SaberForm form;
    private final Multimap<Attribute, AttributeModifier> mainhandModifiers;

    public SaberItem(Design design, int damage, float speed, SaberForm form) {
        super(Tiers.NETHERITE, damage, speed, new Properties().fireResistant().rarity(Rarity.EPIC));
        this.design = design;
        this.form = form;
        var base = super.getDefaultAttributeModifiers(EquipmentSlot.MAINHAND);
        var total = AttributeModifier.Operation.MULTIPLY_TOTAL;
        this.mainhandModifiers = ImmutableMultimap.<Attribute, AttributeModifier>builder()
                .putAll(base)
                .put(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(POISE_ID, "Saber poise", form.poise / 100d, AttributeModifier.Operation.ADDITION))
                .put(Attributes.ATTACK_SPEED, new AttributeModifier(SPEED_ID, "Saber speed", form.speed / 100d, total))
                .put(Attributes.ATTACK_DAMAGE, new AttributeModifier(STRENGTH_ID, "Saber strength", form.strength / 100d, total))
                .put(Attributes.MOVEMENT_SPEED, new AttributeModifier(AGILITY_ID, "Saber agility", form.agility / 100d, total))
                .build();
    }

    @Override
    public String getDescriptionId() { return "item.pinnacleofpower." + design.id; }

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot slot, ItemStack stack) {
        if (!lit(stack)) return EMPTY;
        return slot == EquipmentSlot.MAINHAND ? mainhandModifiers : super.getAttributeModifiers(slot, stack);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(LivingEntity entity,
                    net.minecraft.world.InteractionHand hand, ItemStack stack) {
                return com.pinnacle.pop.client.VanillaWeaponPose.pose(entity,hand,stack);
            }

            @Override public boolean applyForgeHandTransform(com.mojang.blaze3d.vertex.PoseStack pose,
                    net.minecraft.client.player.LocalPlayer player, net.minecraft.world.entity.HumanoidArm arm,
                    ItemStack held, float partial, float equip, float swing) {
                // Match the end of the draw, including the mirrored left-hand grip.
                float side=arm==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1;
                float cut=net.minecraft.util.Mth.sin(net.minecraft.util.Mth.sqrt(swing)*net.minecraft.util.Mth.PI);
                pose.translate(side*(.34-.24*cut),-.32+.08*cut,-.67-.10*cut);
                pose.mulPose(com.mojang.math.Axis.ZP.rotation(side*.85f*cut));
                pose.mulPose(com.mojang.math.Axis.XP.rotation(-.64f*cut));
                com.pinnacle.pop.client.DuelPose.hand(pose, player, side, partial, arm == player.getMainArm(), cut);
                return true;
            }

            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return SaberRenderer.instance();
            }
        });
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (lit(stack) && attacker.level() instanceof ServerLevel level && !Compat.epicFight()) {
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
        lines.add(Component.translatable("tooltip.pinnacleofpower.guard", Component.keybind("key.pinnacleofpower.guard"),
                Component.keybind("key.pinnacleofpower.precision")).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.pinnacleofpower.throw", Component.keybind("key.pinnacleofpower.throw")).withStyle(ChatFormatting.GOLD));
        lines.add(form.title().copy().withStyle(s -> s.withColor(form.tint & 0xFFFFFF)));
        if (level != null && level.isClientSide)
            lines.add(Component.translatable("tooltip.pinnacleofpower.workshop", ClientEvents.WORKSHOP.getTranslatedKeyMessage()).withStyle(ChatFormatting.AQUA));
        if (Compat.epicFight()) {
            lines.add(Component.translatable(getDescriptionId() + ".skill").withStyle(ChatFormatting.GRAY));
            if (level != null && level.isClientSide)
                lines.add(Component.translatable("tooltip.pinnacleofpower.rift", ClientEvents.RIFT.getTranslatedKeyMessage()).withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("tooltip.pinnacleofpower.footwork", Component.keybind("key.pinnacleofpower.heavy"),
                    Component.keybind("key.pinnacleofpower.footwork")).withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("tooltip.pinnacleofpower.reversal",
                    Component.keybind("key.pinnacleofpower.heavy")).withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("tooltip.pinnacleofpower.finisher",
                    Component.keybind("key.pinnacleofpower.flourish")).withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("tooltip.pinnacleofpower.saber_combo", Component.keybind("key.pinnacleofpower.strike_kick"),
                    Component.keybind("key.pinnacleofpower.heavy"),Component.keybind("key.sneak")).withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
