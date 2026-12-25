package com.pinnacle.pop.life;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Each native has its own save id, spawn egg, voice and silhouette. */
public enum Species {
    VELI_GUIDE(.62f, 2.05f, 1, 22, .27, 0x197571,0xe3b666),
    ORRI_BROKER(.68f, 1.89f, .92f, 24, .24, 0x8d3654,0xffb0a6),
    KESH_COURIER(.58f, 1.57f, .76f, 18, .32, 0x9d5b2d,0x71eaff),
    ITHORIAN_BOTANIST(.76f, 2.15f, .95f, 26, .22, 0x86623c,0xeed68a),
    SELN_SURVEYOR(.68f, 1.73f, .78f, 20, .30, 0xac875e,0x375569),
    VEYR_NAVIGATOR(.71f, 2.10f, .96f, 24, .26, 0xbd784c,0x7be7f0),
    DUNE_BELLOW(1.62f, 1.85f, 1.36f, 46, .19, 0x906041,0xf5d092),
    RIME_STRIDER(1.1f, 1.84f, 1.13f, 30, .29, 0xe9e7da,0x3b6375),
    CANOPY_VIX( .73f, .83f, .76f, 14, .33, 0x415839,0xfbbb3b),
    IRON_TUSK(1.24f, 1.23f, 1.05f, 36, .23, 0x32485a,0xa5d3da),
    CINDER_NEWT(.9f, .72f, .96f, 24, .25, 0x392533,0xff5b19),
    CRATER_MITE(.82f, .64f, .82f, 18, .24, 0x696b91,0x90ecff),
    RUST_SAIL(1.1f, 1.4f, 1, 24, .27, 0xb35437,0x77dbca),
    RODIAN_MECHANIC(.65f, 1.95f, .88f, 22, .29, 0x61964a,0xe47b39),
    DUROS_PILOT(.63f, 2.04f, .98f, 20, .27, 0x47969e,0xe34639),
    AQUALISH_STEVEDORE(.81f, 1.93f, .96f, 30, .23, 0x654440,0xffdfae),
    GUNGAN_RESIDENT(.68f, 2.10f, 1, 24, .26, 0xc7824d,0x27968f);

    public static final Map<String,Species> HABITATS = Map.of(
            "swplanets:tatooine", DUNE_BELLOW, "swplanets:hot", RIME_STRIDER,
            "swplanets:endor", CANOPY_VIX, "swplanets:mandalore", IRON_TUSK,
            "swplanets:mustafar", CINDER_NEWT, "ad_astra:moon", CRATER_MITE,
            "ad_astra:mars", RUST_SAIL, "ad_astra:glacio", RIME_STRIDER,
            "ad_astra:venus", CINDER_NEWT, "ad_astra:mercury", CRATER_MITE);

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, PinnacleOfPower.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PinnacleOfPower.MODID);
    public final String id = name().toLowerCase(Locale.ROOT);
    public final float width, height, scale;
    private final double health, speed;
    private final int shell, accent;
    private RegistryObject<EntityType<Inhabitant>> type;
    private RegistryObject<SoundEvent> call, alarm;
    private List<RegistryObject<SoundEvent>> speech;
    private List<String> tracks;
    private RegistryObject<ForgeSpawnEggItem> egg;

    Species(float width, float height, float scale, double health, double speed, int shell, int accent) {
        this.width = width;
        this.height = height;
        this.scale = scale;
        this.health = health;
        this.speed = speed;
        this.shell = shell;
        this.accent = accent;
    }

    public boolean citizen() {
        return switch (this) {
            case VELI_GUIDE, ORRI_BROKER, KESH_COURIER, ITHORIAN_BOTANIST, SELN_SURVEYOR, VEYR_NAVIGATOR,
                    RODIAN_MECHANIC, DUROS_PILOT, AQUALISH_STEVEDORE, GUNGAN_RESIDENT -> true;
            default -> false;
        };
    }
    public EntityType<Inhabitant> type() { return type.get(); }
    public SoundEvent call() { return call.get(); }
    public SoundEvent speech(int index) { return speech.get(index).get(); }
    int phrases() { return tracks.size(); }
    String track(int index) { return tracks.get(index); }
    public SoundEvent alarm() { return alarm.get(); }

    private static RegistryObject<SoundEvent> voice(String key) {
        return SOUNDS.register(key, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,key)));
    }

    public static void register(IEventBus bus) {
        for (Species kind : values()) {
            kind.type = ModEntities.ENTITIES.register(kind.id, () -> {
                var builder = EntityType.Builder.<Inhabitant>of((t,l) -> new Inhabitant(t,l,kind), MobCategory.CREATURE)
                        .sized(kind.width,kind.height).clientTrackingRange(6).updateInterval(3);
                if (kind == CINDER_NEWT || kind == CRATER_MITE) builder.fireImmune();
                return builder.build(kind.id);
            });
            kind.call = voice(kind.id + "_call");
            kind.tracks = SpeechTiming.forSpecies(kind);
            kind.speech = java.util.stream.IntStream.range(0,kind.phrases())
                    .mapToObj(i -> voice(kind.id + "_speech_" + i)).toList();
            kind.alarm = voice(kind.id + "_alarm");
            kind.egg = ITEMS.register(kind.id + "_spawn_egg", () ->
                    new ForgeSpawnEggItem(kind.type, kind.shell, kind.accent, new Item.Properties()));
        }
        SOUNDS.register(bus);
        ITEMS.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) -> {
            for (Species k : values()) event.put(k.type(), Inhabitant.createMobAttributes()
                    .add(Attributes.MAX_HEALTH,k.health).add(Attributes.MOVEMENT_SPEED,k.speed)
                    .add(Attributes.FOLLOW_RANGE,18).build());
        });
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) for (Species k : values()) event.accept(k.egg.get());
        });
    }
}
