package com.pinnacle.pop.armor;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class Armory {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PinnacleOfPower.MODID);
    public static final RegistryObject<Item> CARBON_COTTON = ITEMS.register("carbon_cotton", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PLASTOID = ITEMS.register("plastoid", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> DURASTEEL = ITEMS.register("durasteel", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> BESKAR = ITEMS.register("beskar", () -> new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

    private enum Suit implements ArmorMaterial {
        DURASTEEL;

        public int getDurabilityForType(ArmorItem.Type type) { return ArmorMaterials.IRON.getDurabilityForType(type) * 5 / 3; }
        public int getDefenseForType(ArmorItem.Type type) {
            return switch (type) {
                case HELMET -> 3;
                case CHESTPLATE -> 7;
                case LEGGINGS -> 6;
                case BOOTS -> 2;
            };
        }
        public int getEnchantmentValue() { return 12; }
        public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_IRON; }
        public Ingredient getRepairIngredient() { return Ingredient.of(Items.IRON_INGOT); }
        public String getName() { return PinnacleOfPower.MODID + ":durasteel"; }
        public float getToughness() { return 1; }
        public float getKnockbackResistance() { return .025f; }
    }

    private static final java.util.Map<ArmorItem.Type, RegistryObject<Item>> SUIT =
            new java.util.EnumMap<>(ArmorItem.Type.class);

    public static ItemStack piece(ArmorItem.Type type) { return new ItemStack(SUIT.get(type).get()); }

    public static void register(IEventBus bus) {
        for (var type : ArmorItem.Type.values())
            SUIT.put(type, ITEMS.register("durasteel_" + type.getName(), () -> new ArmorItem(Suit.DURASTEEL, type, new Item.Properties())));
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            for (var item : ITEMS.getEntries()) {
                var tab = item.get() instanceof ArmorItem ? CreativeModeTabs.COMBAT : CreativeModeTabs.INGREDIENTS;
                if (e.getTabKey()==tab) e.accept(item.get());
            }
        });
    }

    private Armory() {}
}
