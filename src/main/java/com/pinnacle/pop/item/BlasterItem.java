package com.pinnacle.pop.item;

import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

import net.minecraft.sounds.SoundEvent;
import java.util.List;
import java.util.function.Supplier;

public final class BlasterItem extends Item {
    public enum Profile {
        KESTREL(false, false, 10, 24, 10, 9f, 2.25f, .08f, 0f, PlasmaBolt.RED, () -> Arsenal.PULSE.get()),
        AURORA(true, true, 12, 29, 12, 8f, 2.25f, .08f, 0f, PlasmaBolt.GREEN, () -> Arsenal.LANCE.get()),
        E11(false, true, 7, 17, 7, 10f, 2.55f, .10f, .12f, PlasmaBolt.RED, () -> Arsenal.E11_SHOT.get()),
        DL44(false, false, 13, 28, 13, 15f, 2.65f, .04f, .48f, 0xFF2818, () -> Arsenal.DL44_SHOT.get());

        public final boolean charged, twoHanded;
        public final int cadence, heatPerShot, cooldown, color;
        public final float damage, speed, spread, knockback;
        private final Supplier<SoundEvent> sound;

        Profile(boolean charged, boolean twoHanded, int cadence, int heatPerShot, int cooldown,
                float damage, float speed, float spread, float knockback, int color, Supplier<SoundEvent> sound) {
            this.charged = charged;
            this.twoHanded = twoHanded;
            this.cadence = cadence;
            this.heatPerShot = heatPerShot;
            this.cooldown = cooldown;
            this.damage = damage;
            this.speed = speed;
            this.spread = spread;
            this.knockback = knockback;
            this.color = color;
            this.sound = sound;
        }
    }

    public final Profile profile;
    public final boolean charged;
    public final boolean twoHanded;
    private static final String COOL = "PopCoolAt";

    public BlasterItem(boolean charged) {
        this(charged ? Profile.AURORA : Profile.KESTREL);
    }

    public BlasterItem(Profile profile) {
        super(new Properties().stacksTo(1).rarity(Rarity.RARE));
        this.profile = profile;
        this.charged = profile.charged;
        this.twoHanded = profile.twoHanded;
    }

    public static int heat(ItemStack item, Level level) {
        return item.hasTag() ? (int) Math.min(100, Math.max(0, item.getTag().getLong(COOL) - level.getGameTime())) : 0;
    }

    public static float charge(int ticks) { return Math.min(1, ticks / 22f); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        if (p.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        p.startUsingItem(hand);
        if (level instanceof ServerLevel server) {
            if (charged) Fx.sound(server, p.position(), Arsenal.CHARGE.get(), .6f, 1);
            else fire(p, stack, 0);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override public void onUseTick(Level level, LivingEntity living, ItemStack stack, int remaining) {
        if (!charged && !level.isClientSide && living instanceof Player p
                && (getUseDuration(stack) - remaining) % profile.cadence == 0
                && !p.getCooldowns().isOnCooldown(this)) fire(p, stack, 0);
    }

    @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        int ticks = getUseDuration(stack) - remaining;
        if (charged && ticks >= 4 && !level.isClientSide && user instanceof Player p && !p.getCooldowns().isOnCooldown(this))
            fire(p, stack, charge(ticks));
    }

    private void fire(Player p, ItemStack stack, float power) {
        ServerLevel level = (ServerLevel) p.level();
        if (profile == Profile.KESTREL || profile == Profile.AURORA) {
            PlasmaBolt.fire(p, p.getLookAngle(), power);
        } else {
            PlasmaBolt.fire(p, p.getLookAngle(), power, profile.color, profile.damage,
                    profile.speed, profile.spread, profile.sound.get(), profile.knockback);
        }
        int heat = Math.min(100, heat(stack, level) + (charged ? 29 + Math.round(26 * power) : profile.heatPerShot));
        stack.getOrCreateTag().putLong(COOL, level.getGameTime() + heat);
        boolean vent = heat >= 100;
        p.getCooldowns().addCooldown(this, vent ? 44 : profile.cooldown);
        if (vent) {
            stack.getOrCreateTag().putLong("PopVentUntil", level.getGameTime() + 44);
            Fx.sound(level, p.position(), Arsenal.VENT.get(), .83f, 1);
            p.stopUsingItem();
        }
    }

    @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
            @Override public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(LivingEntity entity,
                    net.minecraft.world.InteractionHand hand, ItemStack stack) {
                return com.pinnacle.pop.client.VanillaWeaponPose.pose(entity,hand,stack);
            }
        });
    }

    @Override public int getUseDuration(ItemStack stack) { return 72000; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.NONE; }
    @Override public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean slotChanged) {
        return slotChanged || !after.is(this);
    }

    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> text, TooltipFlag flag) {
        text.add(Component.translatable(getDescriptionId() + ".hint").withStyle(ChatFormatting.AQUA));
        text.add(Component.translatable("tooltip.pinnacleofpower.aim", Component.keybind("key.pinnacleofpower.guard"))
                .withStyle(ChatFormatting.GRAY));
        text.add(Component.translatable("tooltip.pinnacleofpower.heat").withStyle(ChatFormatting.GOLD));
    }
}
