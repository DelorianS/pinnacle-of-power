package com.pinnacle.pop.item;

import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Consumable items that restore Mana, grant Mana Surge, or permanently raise Max Mana. */
public class ManaItem extends Item {
    public enum Kind { SHARD, ELIXIR, CRYSTAL }

    public final Kind kind;

    public ManaItem(Kind kind, Properties props) {
        super(props);
        this.kind = kind;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return kind == Kind.ELIXIR ? 20 : 0;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return kind == Kind.ELIXIR ? UseAnim.DRINK : UseAnim.NONE;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return kind == Kind.CRYSTAL || super.isFoil(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (kind == Kind.ELIXIR) {
            return ItemUtils.startUsingInstantly(level, player, hand);
        }

        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            if (kind == Kind.SHARD) {
                if (PowerData.mana(sp) >= PowerData.maxMana(sp)) {
                    sp.displayClientMessage(Component.literal("Mana is already full").withStyle(ChatFormatting.RED), true);
                    return InteractionResultHolder.fail(stack);
                }
                PowerManager.grantMana(sp, 25f, 0, true);
                sp.getCooldowns().addCooldown(this, 10);
                if (!sp.getAbilities().instabuild) stack.shrink(1);
            } else if (kind == Kind.CRYSTAL) {
                if (!PowerManager.upgradeMaxMana(sp, 20f, 500f)) {
                    sp.displayClientMessage(Component.literal("Max Mana already at limit").withStyle(ChatFormatting.RED), true);
                    return InteractionResultHolder.fail(stack);
                }
                sp.getCooldowns().addCooldown(this, 20);
                if (!sp.getAbilities().instabuild) stack.shrink(1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (kind != Kind.ELIXIR) return stack;
        if (!level.isClientSide && entity instanceof ServerPlayer sp) {
            PowerManager.grantMana(sp, 65f, 400, true);
            sp.getCooldowns().addCooldown(this, 10);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.7f, 1.1f);
            if (!sp.getAbilities().instabuild) {
                stack.shrink(1);
                if (stack.isEmpty()) return new ItemStack(Items.GLASS_BOTTLE);
                if (!sp.getInventory().add(new ItemStack(Items.GLASS_BOTTLE))) {
                    sp.drop(new ItemStack(Items.GLASS_BOTTLE), false);
                }
            }
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        String key = switch (kind) {
            case SHARD -> "tooltip.pinnacleofpower.mana_shard";
            case ELIXIR -> "tooltip.pinnacleofpower.mana_elixir";
            case CRYSTAL -> "tooltip.pinnacleofpower.mana_crystal";
        };
        tip.add(Component.translatable(key).withStyle(ChatFormatting.AQUA));
    }
}
