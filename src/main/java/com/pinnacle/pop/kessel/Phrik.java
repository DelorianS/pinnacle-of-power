package com.pinnacle.pop.kessel;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.SaberClash;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.entity.ReturningSaber;
import com.pinnacle.pop.item.SaberItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** The plating travels with the original armor stack, including its trim, name, wear and enchantments. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class Phrik extends Item {
    public static final int REWARD = 4;
    private static final int PERCENT = 8;
    private static final String KEY = "PinnaclePhrik";

    Phrik() { super(new Properties().rarity(Rarity.RARE).fireResistant()); }

    static boolean plated(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem && stack.hasTag() && stack.getTag().getBoolean(KEY);
    }

    @SubscribeEvent public static void plate(AnvilUpdateEvent event) {
        var armor = event.getLeft();
        if (!event.getRight().is(Kessel.PHRIK.get()) || !(armor.getItem() instanceof ArmorItem)
                || armor.getCount() != 1 || plated(armor)) return;
        var result = armor.copy();
        result.getOrCreateTag().putBoolean(KEY, true);
        event.setMaterialCost(1);
        event.setCost(1);
        event.setOutput(result);
    }

    private static Component description() {
        return Component.translatable("item.pinnacleofpower.phrik.plated", PERCENT).withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(description());
        lines.add(Component.translatable("item.pinnacleofpower.phrik.hint").withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent public static void tooltip(ItemTooltipEvent event) {
        if (plated(event.getItemStack())) event.getToolTip().add(description());
    }

    static boolean resisted(DamageSource source) {
        var direct = source.getDirectEntity();
        if (direct instanceof PlasmaBolt || direct instanceof ReturningSaber) return true;
        return direct instanceof LivingEntity attacker && attacker == source.getEntity()
                && (source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK)
                    || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO))
                && SaberItem.lit(attacker.getMainHandItem()) && (!Compat.epicFight() || !SaberClash.kick(source));
    }

    @SubscribeEvent public static void resist(LivingDamageEvent event) {
        var wearer = event.getEntity();
        if (!(wearer.level() instanceof ServerLevel level) || event.getAmount() <= 0 || !resisted(event.getSource())) return;
        int count = 0;
        for (var stack : wearer.getArmorSlots()) if (plated(stack)) count++;
        if (count == 0) return;
        event.setAmount(event.getAmount() * (1 - PERCENT * Math.min(count, 4) / 100f));
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, wearer.getX(), wearer.getY(.6), wearer.getZ(),
                2 + count, .3, .4, .3, .08);
    }
}
