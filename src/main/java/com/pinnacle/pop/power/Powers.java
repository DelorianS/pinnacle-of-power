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
        // Skill tree: tier column, row, prerequisites. Starters are unlocked for everyone.
        starter(add(new GravitySlam(), Tier.MORTAL, 0));                                 // mobility + AoE, aimable dive
        add(new ChainLightning(), Tier.ADEPT, 0, "gravity_slam");                        // ranged, multi-target
        add(new MeteorCall(), Tier.ASCENDANT, 0, "chain_lightning");                     // telegraphed nuke
        add(new VoxelSwarm(), Tier.ASCENDANT, 2, "vampiric_surge");                      // voxel swarm dash
        starter(add(new BlinkStep(), Tier.MORTAL, 2));                                   // prototype
        add(new FrostNova(), Tier.MORTAL, 4, "blink_step");                              // prototype
        add(new StasisField(), Tier.ADEPT, 4, "frost_nova");                             // prototype
        add(new VampiricSurge(), Tier.ADEPT, 2, "blink_step");                           // prototype
        add(SILVER_INSTINCT, Tier.ASCENDANT, 4, "stasis_field");
        add(new VoxelLegion(), Tier.COSMIC, 2, "voxel_swarm");                           // voxel duplicate army
        add(FORCE_LIGHTNING, Tier.COSMIC, 4, "chain_lightning");
        add(new StarfallLance(), Tier.COSMIC, 0, "meteor_call");                         // orbital stellar beam
        add(new EventHorizon(), Tier.GOD, 2, "starfall_lance", "voxel_legion", "silver_instinct"); // black hole
    }

    private static Power add(Power p, Tier tier, int row, String... requires) {
        p.tier = tier;
        p.row = row;
        p.requires = requires;
        ALL.add(p);
        return p;
    }

    private static void starter(Power p) { p.starter = true; }

    public static List<Power> all() { return Collections.unmodifiableList(ALL); }
    public static int count() { return ALL.size(); }
    public static Power get(int i) { return ALL.get(Math.floorMod(i, ALL.size())); }
    public static int indexOf(Power p) { return ALL.indexOf(p); }

    public static Power byId(String id) {
        for (Power p : ALL) {
            if (p.id.equalsIgnoreCase(id)) return p;
        }
        return null;
    }
}
