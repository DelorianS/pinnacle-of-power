package com.pinnacle.pop.space;

import com.pinnacle.pop.yavin.Yavin;
import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.bespin.CloudCity;
import com.pinnacle.pop.city.CityColumn;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.exile.ExileGenerator;
import com.pinnacle.pop.exile.YavinTerrain;
import com.pinnacle.pop.geonosis.Geonosis;
import com.pinnacle.pop.geonosis.GeonosisColumn;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.kessel.KesselGenerator;
import com.pinnacle.pop.mandalore.Mandalore;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.naboo.NabooColumn;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

import java.util.HashMap;
import java.util.Map;

/** The same pure, seed-independent columns used to fill the native dimensions. No level or chunk access. */
public enum OrbitalTerrain {
    CITY(Coruscant.CITY, Coruscant.ORBIT, 110, 0x7185bc, 0x827979, .14f),
    LAKES(Naboo.WORLD, Naboo.ORBIT, 72, 0x649feb, 0x486544, .66f),
    DESERT(Geonosis.WORLD, Geonosis.ORBIT, 78, 0xf59c67, 0xbb633c, .19f),
    MINES(Kessel.WORLD, Kessel.ORBIT, 81, 0xe8b174, 0x946841, .34f),
    CANOPY(Yavin.WORLD, Yavin.ORBIT, 91, 0x78cde4, 0x356841, .48f),
    HIGHLANDS(Mandalore.WORLD, Mandalore.ORBIT, 88, 0x91b4d6, 0x807d73, .38f),
    CLOUDS(Bespin.WORLD, Bespin.ORBIT, 151, 0xffb986, 0xd98e5b, 1f),
    ICE(TrialGenerator.ILUM, TrialGenerator.ORBITS.get(TrialGenerator.ILUM), 100, 0x7cbbff, 0xb3d4eb, .44f),
    SEA(TrialGenerator.KAMINO, TrialGenerator.ORBITS.get(TrialGenerator.KAMINO), 69, 0x829fd3, 0x244362, .86f),
    DUNES(TatooineTowns.WORLD, TatooineTowns.ORBIT, 101, 0xffc891, 0xd49861, .12f);

    public final ResourceLocation world,orbit;
    public final int datum,air,soil;
    public final float clouds;

    OrbitalTerrain(ResourceLocation world, ResourceLocation orbit, int datum, int air, int soil, float clouds) {
        this.world=world;
        this.orbit=orbit;
        this.datum=datum;
        this.air=air;
        this.soil=soil;
        this.clouds=clouds;
    }

    private static final Map<ResourceLocation,OrbitalTerrain> BY_ID=new HashMap<>();
    static {
        for(var t:values()) {
            BY_ID.put(t.world,t);
            BY_ID.put(t.orbit,t);
        }
    }

    public static OrbitalTerrain of(ResourceLocation id) { return BY_ID.get(id); }

    public int entry() {
        return switch(this) {
            case HIGHLANDS, CANOPY -> 208;
            case CLOUDS -> 400;
            default -> 272;
        };
    }

    /** Scratch arrays belong to one worker. A zero sample means no solid surface (e.g. outside Cloud City). */
    public interface Columns { BlockState[] at(int x,int z); }

    private int minY() { return this==HIGHLANDS || this==CANOPY ? 0 : -64; }

    public Columns columns() {
        var scratch=new BlockState[minY()==0?256:384];
        return switch(this) {
            case CITY -> new CityColumn()::build;
            case LAKES -> new NabooColumn()::build;
            case CLOUDS -> new CloudCity()::build;
            case DESERT -> new GeonosisColumn()::skyline;
            case MINES -> (x,z)->KesselGenerator.column(scratch,x,z);
            case CANOPY -> (x,z)->YavinTerrain.column(scratch,x,z);
            case HIGHLANDS -> (x,z)->ExileGenerator.mandalore(scratch,x,z);
            case SEA,ICE -> (x,z)->TrialGenerator.column(scratch,x,z,this==SEA);
            case DUNES -> (x,z)->TatooineTowns.skyline(scratch,x,z);
        };
    }

    public int sample(Columns columns, int x, int z) {
        var states=columns.at(x,z);
        for(int i=states.length-1;i>=0;i--) {
            if(!states[i].isAir()) return pack(i+1+minY(),states[i]);
        }
        return 0;
    }

    /** First free Y, Minecraft map colour, block light. Never sends block entities, inventories or a seed. */
    public static int pack(int y,BlockState state) {
        MapColor color=state.getMapColor(EmptyBlockGetter.INSTANCE,BlockPos.ZERO);
        return (y+1024)<<10 | color.id<<4 | state.getLightEmission();
    }
    public static int height(int packed) { return (packed>>10)-1024; }
    public static MapColor color(int packed) { return MapColor.byId(packed>>4 & 63); }
}
