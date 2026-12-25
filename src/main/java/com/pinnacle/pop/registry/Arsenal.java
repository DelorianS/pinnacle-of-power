package com.pinnacle.pop.registry;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.item.BlasterItem;
import com.pinnacle.pop.item.JediCloak;
import com.pinnacle.pop.item.JetpackItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

public final class Arsenal {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PinnacleOfPower.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, PinnacleOfPower.MODID);
    public static final RegistryObject<JediCloak> CLOAK = ITEMS.register("jedi_cloak", () -> new JediCloak("jedi_cloak"));
    public static final RegistryObject<JediCloak> ASH = ITEMS.register("jedi_cloak_ash", () -> new JediCloak("jedi_cloak_ash"));
    public static final RegistryObject<JediCloak> DAWN = ITEMS.register("jedi_cloak_dawn", () -> new JediCloak("jedi_cloak_dawn"));
    public static final RegistryObject<BlasterItem> LAST_WORD = ITEMS.register("last_word", () -> new BlasterItem(BlasterItem.Profile.LAST_WORD));
    public static final RegistryObject<BlasterItem> KESTREL = ITEMS.register("kestrel", () -> new BlasterItem(false));
    public static final RegistryObject<BlasterItem> AURORA = ITEMS.register("aurora", () -> new BlasterItem(true));
    public static final RegistryObject<BlasterItem> E11_BLASTER = ITEMS.register("e11_blaster", () -> new BlasterItem(BlasterItem.Profile.E11));
    public static final RegistryObject<BlasterItem> DL44_BLASTER = ITEMS.register("dl44_blaster", () -> new BlasterItem(BlasterItem.Profile.DL44));
    public static final RegistryObject<BlasterItem> WESTAR34_BLASTER = ITEMS.register("westar34_blaster", () -> new BlasterItem(BlasterItem.Profile.WESTAR34));
    public static final RegistryObject<BlasterItem> DUAL_WESTAR34 = ITEMS.register("dual_westar34", () -> new BlasterItem(BlasterItem.Profile.DUAL_WESTAR34));
    public static final RegistryObject<BlasterItem> DLT19X_SNIPER = ITEMS.register("dlt19x_sniper", () -> new BlasterItem(BlasterItem.Profile.DLT19X));
    public static final RegistryObject<JetpackItem> JT12_JETPACK = ITEMS.register("jt12_jetpack", () -> new JetpackItem(JetpackItem.Variant.JT12));
    public static final RegistryObject<JetpackItem> Z6_JETPACK = ITEMS.register("z6_jetpack", () -> new JetpackItem(JetpackItem.Variant.Z6));
    private static final RegistryObject<Item> SCOUT = ITEMS.register("rift_scout_spawn_egg", () ->
            new ForgeSpawnEggItem(ModEntities.SCOUT, 0x342C44, 0xFF9B40, new Item.Properties()));
    private static final RegistryObject<Item> B2 = ITEMS.register("b2_super_battle_droid_spawn_egg", () ->
            new ForgeSpawnEggItem(ModEntities.B2, 0x556579, 0xBD3023, new Item.Properties()));
    private static final RegistryObject<Item> B1 = ITEMS.register("b1_battle_droid_spawn_egg", () ->
            new ForgeSpawnEggItem(ModEntities.B1, 0xC9B68A, 0x6E5B3A, new Item.Properties()));
    private static final RegistryObject<Item> DROIDEKA_EGG = ITEMS.register("droideka_spawn_egg", () ->
            new ForgeSpawnEggItem(ModEntities.DROIDEKA, 0x8E542B, 0x42B8FF, new Item.Properties()));
    private static final RegistryObject<Item> HOUND_EGG = ITEMS.register("ash_hound_spawn_egg", () ->
            new ForgeSpawnEggItem(ModEntities.ASH_HOUND, 0x382630, 0xFF942D, new Item.Properties()));
    private static final RegistryObject<Item> RANCOR_EGG = ITEMS.register("rancor_spawn_egg", () ->
            new ForgeSpawnEggItem(ModEntities.RANCOR, 0x663C2A, 0xEAC38A, new Item.Properties()));
    private static final RegistryObject<Item> TUSKEN_EGG = ITEMS.register("tusken_raider_spawn_egg", () ->
            new ForgeSpawnEggItem(ModEntities.TUSKEN, 0xD9BF99, 0x883F26, new Item.Properties()));
    private static final RegistryObject<Item> CANTINA_BAND_EGG = ITEMS.register("cantina_musician_spawn_egg", () ->
            new ForgeSpawnEggItem(ModEntities.CANTINA_MUSICIAN, 0xD8B394, 0xD6A84E, new Item.Properties()));
    public static final RegistryObject<SoundEvent> TUSKEN_RALLY = sound("tusken_rally");
    public static final RegistryObject<SoundEvent> PULSE = sound("pulse"), LANCE = sound("lance"),
            E11_SHOT = sound("e11_shot"), DL44_SHOT = sound("dl44_shot"), WESTAR34_SHOT = sound("westar34_shot"),
            DLT19X_SHOT = sound("dlt19x_shot"),
            CHARGE = sound("charge"), VENT = sound("vent"), BURST = sound("plasma_hit"),
            KICK = sound("wall_kick"), READY = sound("resonance"), RIFT = sound("rift_cut");

    public static final RegistryObject<SoundEvent> ENGINE=sound("fleet_engine"), SALVO=sound("fleet_salvo"),
            COLLAPSE=sound("fleet_collapse"), LAUNCH=sound("fleet_launch"), SHIELD=sound("fleet_shield");
    public static final RegistryObject<SoundEvent> JETPACK_IGNITE = sound("jetpack_ignite"),
            JETPACK_LOOP = sound("jetpack_loop"),
            JETPACK_MISSILE = sound("jetpack_missile"),
            JETPACK_EXPLODE = sound("jetpack_explode");

    private static RegistryObject<SoundEvent> sound(String id) {
        return SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, id)));
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        SOUNDS.register(bus);
        bus.addListener(Arsenal::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(CLOAK.get());
            event.accept(ASH.get());
            event.accept(DAWN.get());
            event.accept(KESTREL.get());
            event.accept(AURORA.get());
            event.accept(E11_BLASTER.get());
            event.accept(DL44_BLASTER.get());
            event.accept(WESTAR34_BLASTER.get());
            event.accept(DUAL_WESTAR34.get());
            event.accept(DLT19X_SNIPER.get());
            event.accept(JT12_JETPACK.get());
            event.accept(Z6_JETPACK.get());
        }
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(SCOUT.get());
            event.accept(B1.get());
            event.accept(B2.get());
            event.accept(DROIDEKA_EGG.get());
            event.accept(RANCOR_EGG.get());
            event.accept(TUSKEN_EGG.get());
            event.accept(CANTINA_BAND_EGG.get());
        }
    }
}
