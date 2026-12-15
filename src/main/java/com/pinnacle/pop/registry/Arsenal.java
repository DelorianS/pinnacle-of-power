package com.pinnacle.pop.registry;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.item.BlasterItem;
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
    public static final RegistryObject<BlasterItem> KESTREL = ITEMS.register("kestrel", () -> new BlasterItem(false));
    public static final RegistryObject<BlasterItem> AURORA = ITEMS.register("aurora", () -> new BlasterItem(true));
    private static final RegistryObject<Item> SCOUT = ITEMS.register("rift_scout_spawn_egg", () ->
            new ForgeSpawnEggItem(ModEntities.SCOUT, 0x342C44, 0xFF9B40, new Item.Properties()));
    private static final RegistryObject<Item> B1 = ITEMS.register("b1_battle_droid_spawn_egg", () ->
            new ForgeSpawnEggItem(ModEntities.B1, 0xC9B68A, 0x6E5B3A, new Item.Properties()));
    public static final RegistryObject<SoundEvent> PULSE = sound("pulse"), LANCE = sound("lance"),
            CHARGE = sound("charge"), VENT = sound("vent"), BURST = sound("plasma_hit"),
            KICK = sound("wall_kick"), READY = sound("resonance"), RIFT = sound("rift_cut");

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
            event.accept(KESTREL.get());
            event.accept(AURORA.get());
        }
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(SCOUT.get());
            event.accept(B1.get());
        }
    }
}
