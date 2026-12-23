package com.pinnacle.pop.planet;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;

/** Exact surface IDs only. A ship interior or an orbit must never inherit surface weather. */
public enum PlanetProfile {
    TATOOINE("swplanets:tatooine","dune_wind","dune_song",0xEDC287,.42f),
    HOTH("swplanets:hot","ice_wind","ice_crack",0xD6E8FA,.45f),
    ENDOR("swplanets:endor","forest_air","canopy",0x94B8A3,.38f),
    MUSTAFAR("swplanets:mustafar","ambient.basalt_deltas.loop","furnace",0xDE4A21,.63f),
    KESSEL("pinnacleofpower:kessel","extractor","haul_horn",0xC79554,.81f),
    GEONOSIS("pinnacleofpower:geonosis","hive","wings",0xD6854D,.50f),
    NABOO("pinnacleofpower:naboo","shallows","reedbird",0x93CDC8,.24f),
    CORUSCANT("pinnacleofpower:coruscant","motorway","concourse",0,0),
    BESPIN("pinnacleofpower:bespin","updraft","harbor",0xFFC996,.34f),
    ILUM("pinnacleofpower:ilum","glacier","kyber",0x90B6E5,.46f),
    KAMINO("pinnacleofpower:kamino","breakers","sonar",0,0),
    DATHOMIR("pinnacleofpower:dathomir","veil","whisper",0xA45864,.38f),
    MORABAND("pinnacleofpower:moraband","canyon","tomb",0xE4874F,.43f),
    MANDALORE("pinnacleofpower:mandalore","uplands","anvil",0xB9B2B1,.31f),
    TYTHON("pinnacleofpower:tython","uplands","receiver",0x8494AD,.35f),
    GLACIO("ad_astra:glacio","glacier","ice_crack",0xAAC3EE,.47f),
    MARS("ad_astra:mars","suit","receiver",0xE19463,.23f),
    VENUS("ad_astra:venus","fumes","furnace",0xE5B552,.42f),
    MOON("ad_astra:moon","suit","receiver",0,0),
    MERCURY("ad_astra:mercury","suit","thermal",0,0),
    YAVIN("pinnacleofpower:yavin_4","forest_air","reedbird",0x88CFC0,.44f);

    public final ResourceLocation id;
    public final SoundEvent bed,call;
    public final float red,green,blue,tint;
    private static final Map<ResourceLocation,PlanetProfile> SURFACES=new HashMap<>();
    static {
        for (var profile:values()) SURFACES.put(profile.id,profile);
        SURFACES.put(ResourceLocation.fromNamespaceAndPath("pinnacleofpower","mustafar"),MUSTAFAR);
        SURFACES.put(ResourceLocation.fromNamespaceAndPath("swplanets","mandalore"),MANDALORE);
        SURFACES.put(ResourceLocation.fromNamespaceAndPath("swplanets","hoth"),HOTH);
    }

    PlanetProfile(String id,String bed,String call,int hue,float tint) {
        this.id=ResourceLocation.parse(id);
        this.bed=sound(bed);
        this.call=sound(call);
        red=(hue>>16)/255f;
        green=(hue>>8&255)/255f;
        blue=(hue&255)/255f;
        this.tint=tint;
    }

    public static SoundEvent sound(String key) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(
                key.startsWith("ambient.") ? "minecraft" : "pinnacleofpower",key));
    }

    public static PlanetProfile of(Level level) { return level==null ? null : find(level.dimension().location()); }
    public static PlanetProfile find(ResourceLocation id) { return SURFACES.get(id); }
    public boolean polar() { return this==HOTH || this==ILUM || this==GLACIO; }
    public boolean precipitation() { return polar() || this==ENDOR || this==MUSTAFAR; }
    public boolean suit() { return this==MOON || this==MERCURY || this==MARS; }
}
