package com.pinnacle.pop.registry;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.util.Fx;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class Sabers {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PinnacleOfPower.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, PinnacleOfPower.MODID);
    private static final RegistryObject<Item> JEDI_KNIGHT_EGG = ITEMS.register("jedi_knight_spawn_egg", () ->
            new net.minecraftforge.common.ForgeSpawnEggItem(ModEntities.JEDI_KNIGHT, 0x72422B, 0x448CFF, new Item.Properties()));
    private static final RegistryObject<Item> JEDI_MASTER_EGG = ITEMS.register("jedi_master_spawn_egg", () ->
            new net.minecraftforge.common.ForgeSpawnEggItem(ModEntities.JEDI_MASTER, 0xEEE3BD, 0x45FF88, new Item.Properties()));
    private static final RegistryObject<Item> SITH_LORD_EGG = ITEMS.register("sith_lord_spawn_egg", () ->
            new net.minecraftforge.common.ForgeSpawnEggItem(ModEntities.SITH_LORD, 0x171321, 0xFF283C, new Item.Properties()));
    private static final RegistryObject<Item> ASH_EGG = ITEMS.register("ash_knight_spawn_egg", () ->
            new net.minecraftforge.common.ForgeSpawnEggItem(ModEntities.ASH, 0x28212D, 0xFF542C, new Item.Properties()));
    private static final RegistryObject<Item> TIDE_EGG = ITEMS.register("tide_duelist_spawn_egg", () ->
            new net.minecraftforge.common.ForgeSpawnEggItem(ModEntities.TIDE, 0x174276, 0x81F8FF, new Item.Properties()));
    public static final RegistryObject<SoundEvent> IGNITE = sound("saber_ignite");
    public static final RegistryObject<SoundEvent> EXTINGUISH = sound("saber_extinguish");
    public static final RegistryObject<SoundEvent> HUM = sound("saber_hum");
    private static final java.util.List<RegistryObject<SoundEvent>> MOTORS = java.util.List.of(
            HUM, sound("saber_hum_forge"), sound("saber_hum_prism"), sound("saber_hum_storm"));
    private static final java.util.List<RegistryObject<SoundEvent>> STARTS = java.util.List.of(
            IGNITE, sound("saber_ignite_forge"), sound("saber_ignite_prism"), sound("saber_ignite_storm"),
            sound("saber_ignite_classic"));
    private static final java.util.List<RegistryObject<SoundEvent>> STOPS = java.util.List.of(
            EXTINGUISH, sound("saber_extinguish_forge"), sound("saber_extinguish_prism"), sound("saber_extinguish_storm"));

    public static SoundEvent hum(SaberStyle style) { return MOTORS.get(style.get(SaberStyle.Setting.HUM)).get(); }
    public static SoundEvent activation(SaberStyle style, boolean on) {
        int idx = style.get(SaberStyle.Setting.SWITCH);
        if (on) return STARTS.get(Math.min(idx, STARTS.size() - 1)).get();
        return (idx < STOPS.size() ? STOPS.get(idx) : EXTINGUISH).get();
    }

    public static final RegistryObject<SoundEvent> CLASH = sound("saber_clash");
    public static final RegistryObject<SoundEvent> RICOCHET = sound("saber_ricochet");
    public static final RegistryObject<SoundEvent> SURGE = sound("saber_surge");

    public enum Design {
        SOLSTICE("solstice", 0x14E5FF, 0x2969FF, 1.15f, 6, -1.85f),
        CINDERWAKE("cinderwake", 0xFF451C, 0xF20B40, .78f, 12, -2.85f),
        VESPER("vesper", 0xC274FF, 0xFF379C, .98f, 8, -2.25f),
        DARKSABER("darksaber", 0xF5FCFF, 0xA3C9FF, .88f, 6, -1.85f);

        public boolean oneHanded() { return this == SOLSTICE || this == DARKSABER; }

        public final String id;
        public final int color, edge;
        public final float pitch;
        public final RegistryObject<SaberItem> item;
        public final RegistryObject<SoundEvent> swing;
        private final java.util.EnumMap<SaberForm, RegistryObject<SaberItem>> variants = new java.util.EnumMap<>(SaberForm.class);

        public RegistryObject<SaberItem> variant(SaberForm form) { return variants.get(form); }

        Design(String id, int color, int edge, float pitch, int damage, float speed) {
            this.id = id;
            this.color = color;
            this.edge = edge;
            this.pitch = pitch;
            for (var form : SaberForm.values())
                variants.put(form, ITEMS.register(id + form.suffix, () -> new SaberItem(this, damage, speed, form)));
            this.item = variant(SaberForm.NATIVE);
            this.swing = sound(id + "_swing");
        }
    }

    private static RegistryObject<SoundEvent> sound(String id) {
        return SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, id)));
    }

    public static void register(IEventBus bus) {
        Design.values(); // Register each design before either registry fires.
        ITEMS.register(bus);
        SOUNDS.register(bus);
        bus.addListener(Sabers::creativeTab);
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(JEDI_KNIGHT_EGG.get());
            event.accept(JEDI_MASTER_EGG.get());
            event.accept(SITH_LORD_EGG.get());
            event.accept(ASH_EGG.get());
            event.accept(TIDE_EGG.get());
        }
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            for (Design design : Design.values()) event.accept(design.item.get());
        }
    }

    public static void impact(ServerLevel level, Design design, SaberStyle style, LivingEntity attacker, LivingEntity target, boolean finisher) {
        impact(level,design,style,attacker,target,finisher,false);
    }

    public static void impact(ServerLevel level, Design design, SaberStyle style, LivingEntity attacker,
                              LivingEntity target, boolean strong, boolean finishingCut) {
        Vec3 center = target.getBoundingBox().getCenter();
        Vec3 direction = center.subtract(attacker.getBoundingBox().getCenter()).normalize();
        Vec3 at = center.subtract(direction.scale(Math.min(.65, target.getBbWidth() * .46)));
        Fx.send(level, at, 60, FxKind.SABER_HIT, design.ordinal(), at.x, at.y, at.z,
                direction.x, direction.y, direction.z, finishingCut ? 2 : strong ? 1 : 0, style.packed(), attacker.getId());
    }

    private Sabers() {}
}
