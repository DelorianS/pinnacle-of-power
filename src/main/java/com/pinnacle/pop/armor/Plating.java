package com.pinnacle.pop.armor;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.SaberClash;
import com.pinnacle.pop.entity.ReturningSaber;
import com.pinnacle.pop.item.SaberItem;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Locale;

@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public enum Plating {
    CARBON_COTTON(12, 1, ChatFormatting.GREEN),
    PLASTOID(5, 1, ChatFormatting.AQUA),
    DURASTEEL(6, 2, ChatFormatting.BLUE),
    PHRIK(8, 1, ChatFormatting.LIGHT_PURPLE),
    BESKAR(7, 3, ChatFormatting.GOLD);

    public static final int LIMIT = 3;
    private static final TagKey<EntityType<?>> BOLTS = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "blaster_bolts"));
    private static final Plating[] TYPES = values();
    private final String key, description;
    private final TagKey<Item> materials;
    private final int percent, levels;
    private final ChatFormatting color;

    Plating(int percent, int levels, ChatFormatting color) {
        String id = name().toLowerCase(Locale.ROOT);
        // Keep the original boolean so existing Kessel armor occupies one slot.
        key = id.equals("phrik") ? "PinnaclePhrik" : "PinnaclePlate_" + id;
        description = "item.pinnacleofpower." + id + ".plated";
        materials = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "plating/" + id));
        this.percent = percent;
        this.levels = levels;
        this.color = color;
    }

    public boolean installed(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem && stack.hasTag() && stack.getTag().getBoolean(key);
    }

    void install(ItemStack stack) {
        if (!installed(stack) && count(stack)<LIMIT) stack.getOrCreateTag().putBoolean(key, true);
    }

    public static int count(ItemStack stack) {
        int n = 0;
        for (var type : TYPES) if (type.installed(stack)) n++;
        return n;
    }

    public static Plating material(ItemStack stack) {
        for (var type : TYPES) if (stack.is(type.materials)) return type;
        return null;
    }

    @SubscribeEvent public static void plate(AnvilUpdateEvent event) {
        var armor = event.getLeft();
        if (!(armor.getItem() instanceof ArmorItem) || armor.getCount()!=1) return;
        var type = material(event.getRight());
        if (type==null || type.installed(armor) || count(armor)>=LIMIT) return;
        var result = armor.copy();
        type.install(result);
        event.setMaterialCost(1);
        event.setCost(type.levels);
        event.setOutput(result);
    }

    public Component effect() { return Component.translatable(description, percent).withStyle(color); }

    @SubscribeEvent public static void guide(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("plating").executes(ctx -> {
            var player = ctx.getSource().getPlayerOrException();
            player.sendSystemMessage(Component.translatable("plating.pinnacleofpower.guide", LIMIT).withStyle(ChatFormatting.GOLD));
            for (var type : TYPES) {
                player.sendSystemMessage(type.effect().copy().append(Component.translatable(
                        type.description + ".source", type.levels).withStyle(ChatFormatting.GRAY)));
            }
            player.sendSystemMessage(Component.translatable("plating.pinnacleofpower.markets").withStyle(ChatFormatting.AQUA));
            return 1;
        }));
    }

    @SubscribeEvent public static void tooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        var lines = event.getToolTip();
        if (stack.getItem() instanceof ArmorItem) {
            int n = count(stack);
            lines.add(Component.translatable("plating.pinnacleofpower.slots", n, LIMIT)
                    .withStyle(n==LIMIT ? ChatFormatting.GOLD : ChatFormatting.DARK_AQUA));
            for (var type : TYPES) if (type.installed(stack)) lines.add(type.effect());
        } else {
            var type = material(stack);
            if (type==null) return;
            lines.add(type.effect());
            lines.add(Component.translatable("plating.pinnacleofpower.anvil", type.levels, LIMIT).withStyle(ChatFormatting.GRAY));
        }
    }

    private static boolean melee(DamageSource source) {
        return source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO);
    }

    private static boolean bolt(DamageSource source) {
        return source.getDirectEntity()!=null && source.getDirectEntity().getType().is(BOLTS);
    }

    private static boolean energy(DamageSource source) {
        var direct = source.getDirectEntity();
        if (bolt(source) || direct instanceof ReturningSaber) return true;
        return direct instanceof LivingEntity attacker && attacker == source.getEntity() && melee(source)
                && SaberItem.lit(attacker.getMainHandItem()) && (!Compat.epicFight() || !SaberClash.kick(source));
    }

    private boolean protects(DamageSource source) {
        return switch (this) {
            case CARBON_COTTON -> source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.FREEZE);
            case PLASTOID -> source.is(DamageTypeTags.IS_PROJECTILE) || bolt(source);
            case DURASTEEL -> melee(source) || source.is(DamageTypeTags.IS_EXPLOSION);
            case PHRIK -> energy(source);
            case BESKAR -> melee(source) || source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypeTags.IS_FIRE)
                    || source.is(DamageTypeTags.IS_EXPLOSION) || bolt(source)
                    || source.getDirectEntity() instanceof ReturningSaber;
        };
    }

    @SubscribeEvent public static void resist(LivingDamageEvent event) {
        var wearer = event.getEntity();
        if (!(wearer.level() instanceof ServerLevel level) || event.getAmount()<=0
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        // Add matching pieces within a material, then multiply the remaining damage across materials.
        float amount = event.getAmount();
        for (var type : TYPES) {
            int pieces = 0;
            for (var stack : wearer.getArmorSlots()) if (type.installed(stack)) pieces++;
            if (pieces==0 || !type.protects(event.getSource())) continue;
            amount *= 1 - type.percent * Math.min(pieces,4) / 100f;
            if (type==PHRIK) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, wearer.getX(), wearer.getY(.6),
                    wearer.getZ(), 2+pieces, .3,.4,.3,.08);
        }
        if (amount<event.getAmount()) event.setAmount(amount);
    }
}
