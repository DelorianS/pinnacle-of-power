package com.pinnacle.pop.power;

import com.pinnacle.pop.power.impl.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Powers {
    private static final List<Power> ALL = new ArrayList<>();
    public static final SilverInstinct SILVER_INSTINCT = new SilverInstinct();
    public static final ForceLightning FORCE_LIGHTNING = new ForceLightning();

    static {
        // Selection is saved by index. Append new powers to preserve existing saves.
        add(new GravitySlam());      // mobility + AoE, aimable dive
        add(new ChainLightning());   // ranged, multi-target, conductive/overcharge
        add(new MeteorCall());       // telegraphed nuke + molten crater
        add(new VoxelSwarm());       // skin-voxel swarm dash, phase & shred
        add(new BlinkStep());        // prototype
        add(new FrostNova());        // prototype
        add(new StasisField());      // prototype
        add(new VampiricSurge());    // prototype
        add(SILVER_INSTINCT);
        add(new VoxelLegion());      // voxel duplicate army
        add(FORCE_LIGHTNING);        // channeled Sith storm
    }

    private static void add(Power p) { ALL.add(p); }
    public static List<Power> all() { return Collections.unmodifiableList(ALL); }
    public static int count() { return ALL.size(); }
    public static Power get(int i) { return ALL.get(Math.floorMod(i, ALL.size())); }

    public static Power byId(String id) {
        for (Power p : ALL) {
            if (p.id.equalsIgnoreCase(id)) return p;
        }
        return null;
    }
}
