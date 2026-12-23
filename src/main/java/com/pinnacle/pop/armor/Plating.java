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

    /** Both materials must be on the same piece. Each benefit triggers once per cast. */
    public enum Link {
        RELAY("Relay","10% faster ability recovery",CARBON_COTTON,PLASTOID),
        MEDIC("Medic","Heal 1 heart on ability use",DURASTEEL,PHRIK),
        GUARD("Guard","2 absorption hearts for 5s",BESKAR,PLASTOID);
        final String name,bonus;
        final Plating first, second;
        Link(String name,String bonus,Plating first,Plating second) {
            this.name=name; this.bonus=bonus; this.first=first; this.second=second;
        }
        public boolean matched(ItemStack item) { return first.installed(item) && second.installed(item); }
        public boolean active(LivingEntity wearer) {
            for (var piece:wearer.getArmorSlots()) if (matched(piece)) return true;
            return false;
        }
        public String title() { return name; }
        String recipe() { return first.title()+" + "+second.title(); }
    }

    private String title() {
        return switch(this) {
            case CARBON_COTTON -> "Carbon-Cotton";
            case DURASTEEL -> "Durasteel";
            case BESKAR -> "Beskar";
            case PHRIK -> "Phrik";
            case PLASTOID -> "Plastoid";
        };
    }

    private String story() {
        return switch(this) {
            case CARBON_COTTON -> "Ilum pilots stitched this into their landing boots.";
            case PLASTOID -> "Kamino's armorers chose it for the first clone battalions.";
            case DURASTEEL -> "Cut from a freighter hull over the Kessel Run.";
            case PHRIK -> "Smuggled out of the night shift, one sliver at a time.";
            case BESKAR -> "Beneath the hammer, the metal remembers its clan.";
        };
    }

    public static final int LIMIT = 3;
    private static final String ADDED="PinnacleAddedPlates";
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
        // Only player-fitted plates can be stripped. No refund or duplication of the material.
        if (event.getRight().is(net.minecraft.world.item.Items.AMETHYST_SHARD) && armor.hasTag()) {
            var result=armor.copy();
            var tag=result.getOrCreateTag();
            var added=tag.getList(ADDED,net.minecraft.nbt.Tag.TAG_STRING);
            if (added.isEmpty()) return;
            String last=added.getString(added.size()-1);
            for (var plate:TYPES) if (plate.name().equals(last) && plate.installed(result)) {
                tag.remove(plate.key);
                added.remove(added.size()-1);
                if (added.isEmpty()) tag.remove(ADDED);
                event.setMaterialCost(1);
                event.setCost(1);
                event.setOutput(result);
                return;
            }
            return;
        }
        var type = material(event.getRight());
        if (type==null || type.installed(armor) || count(armor)>=LIMIT) return;
        var result = armor.copy();
        type.install(result);
        var tag=result.getOrCreateTag();
        var added=tag.getList(ADDED,net.minecraft.nbt.Tag.TAG_STRING);
        added.add(net.minecraft.nbt.StringTag.valueOf(type.name()));
        tag.put(ADDED,added);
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
            player.sendSystemMessage(Component.literal("Fit a pair on one piece. Each bonus applies once per field ability.").withStyle(ChatFormatting.GOLD));
            for (var pair:Link.values()) player.sendSystemMessage(Component.literal(pair.name+"  •  "+pair.recipe()+"  /  "+pair.bonus));
            player.sendSystemMessage(Component.literal("Anvil + amethyst shard + 1 level destroys the last plate you added. Original plates stay."));
            return 1;
        }));
    }

    // Match the port stock by registry ID. The expansion mods remain optional.
    private static String provenance(ItemStack stack) {
        var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id==null) return null;
        String key=id.toString();
        int part=key.lastIndexOf('_');
        if (part<0) return null;
        return switch (key.substring(0,part)) {
            case "star_wars_expansion:skiff_armor" -> "Sand rattles in the seams. Mos Eisley never quite lets go.";
            case "star_wars_expansion:naboo_royal_guard_armor" -> "Theed issues these by hand on the palace steps.";
            case "star_wars_expansion:clone_armor" -> "One of a million. The number inside belongs to one man.";
            case "star_wars_expansion:clone_armor_501" -> "The blue paint covers a scar from Kamino.";
            case "star_wars_expansion:clone_armor_212" -> "Geonosis dust turned the white seams rust red.";
            case "star_wars_expansion:heavy_combat_armor" -> "A tally of shifts on Kessel lines the inner rim.";
            case "star_wars_expansion:jedi_temple_guard_armor" -> "On Ilum the guards recite their vows in silence.";
            case "star_wars_expansion:fallen_sith_armor" -> "The last owner scratched out the name of a master.";
            case "swplanets:stormtrooper" -> "A Bespin customs seal still hangs from the lining.";
            case "swplanets:beskar_armor", "star_wars_expansion:beskar_armor" -> "A clan smith struck the three oath seals into this iron.";
            default -> null;
        };
    }

    @SubscribeEvent public static void tooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        var lines = event.getToolTip();
        if (stack.getItem() instanceof ArmorItem) {
            String story=provenance(stack);
            if (story!=null) lines.add(Component.literal(story).withStyle(ChatFormatting.GRAY,ChatFormatting.ITALIC));
            int n = count(stack);
            lines.add(Component.translatable("plating.pinnacleofpower.slots", n, LIMIT)
                    .withStyle(n==LIMIT ? ChatFormatting.GOLD : ChatFormatting.DARK_AQUA));
            for (var type : TYPES) if (type.installed(stack)) lines.add(type.effect());
            for (var pair:Link.values()) {
                if (pair.matched(stack)) lines.add(Component.literal("◆ "+pair.name+"  •  "+pair.bonus).withStyle(ChatFormatting.GOLD));
                else if (n<LIMIT && (pair.first.installed(stack) || pair.second.installed(stack))) {
                    var missing=pair.first.installed(stack) ? pair.second : pair.first;
                    lines.add(Component.literal("+ "+missing.title()+" → "+pair.name).withStyle(ChatFormatting.GRAY));
                }
            }
            if (stack.hasTag()) {
                var added=stack.getTag().getList(ADDED,net.minecraft.nbt.Tag.TAG_STRING);
                if (!added.isEmpty()) for (var plate:TYPES)
                    if (plate.name().equals(added.getString(added.size()-1)))
                        lines.add(Component.literal("Amethyst at anvil destroys "+plate.title()).withStyle(ChatFormatting.DARK_GRAY));
            }
        } else {
            var type = material(stack);
            if (type==null) return;
            lines.add(Component.literal(type.story()).withStyle(ChatFormatting.GRAY,ChatFormatting.ITALIC));
            lines.add(type.effect());
            for (var pair:Link.values()) if (type==pair.first || type==pair.second) {
                var other=type==pair.first ? pair.second : pair.first;
                lines.add(Component.literal(pair.name+" + "+other.title()+"  •  "+pair.bonus).withStyle(ChatFormatting.GOLD));
            }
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
