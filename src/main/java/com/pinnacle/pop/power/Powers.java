package com.pinnacle.pop.power;

import com.pinnacle.pop.power.impl.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Powers {
    private static final List<Power> ALL = new ArrayList<>();
    public static final SilverInstinct SILVER_INSTINCT = new SilverInstinct();
    public static final ForceLightning FORCE_LIGHTNING = new ForceLightning();

    public static final ForceArt FORCE_PUSH = new ForceArt(ForceArt.Move.PUSH, 14, 60, 0xFF47DBFF);
    public static final ForceArt FORCE_PULL = new ForceArt(ForceArt.Move.PULL, 18, 80, 0xFF61FFD4);
    public static final ForceArt FORCE_CRUSH = new ForceArt(ForceArt.Move.CRUSH, 35, 160, 0xFFFF487A);
    public static final ForceArt FORCE_AEGIS = new ForceArt(ForceArt.Move.AEGIS, 45, 320, 0xFFFFC565);

    public static final ForceSling FORCE_SLING = new ForceSling();
    public static final ForceChoke FORCE_CHOKE = new ForceChoke();
    public static final ForceRestrain FORCE_RESTRAIN = new ForceRestrain();
    public static final ForceLightning EMERALD_LIGHTNING = ForceLightning.emerald();

    public static final SaberTriad SABER_TRIAD = new SaberTriad();
    public static final ForceHurl FORCE_HURL = new ForceHurl();

    public static final AssassinArt SHADOW_CLOAK = new AssassinArt(AssassinArt.Move.CLOAK, 30, 400, 0xFF9AA7C7);
    public static final AssassinArt VENOM_DART = new AssassinArt(AssassinArt.Move.DART, 20, 140, 0xFF8DFF4A);
    public static final AssassinArt SHADOW_STEP = new AssassinArt(AssassinArt.Move.STEP, 25, 160, 0xFFB48CFF);
    public static final AssassinArt DEATH_MARK = new AssassinArt(AssassinArt.Move.MARK, 35, 360, 0xFFFF5A4D);

    public static final OnlyTheForce ONLY_THE_FORCE = new OnlyTheForce();

    public static final ForceCease FORCE_CEASE = new ForceCease();
    public static final ForceDrain FORCE_DRAIN = new ForceDrain();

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
        add(FORCE_LIGHTNING, Tier.COSMIC, 3, "force_sling");
        add(new StarfallLance(), Tier.COSMIC, 0, "meteor_call");                         // orbital stellar beam
        add(new EventHorizon(), Tier.GOD, 2, "starfall_lance", "voxel_legion", "silver_instinct"); // black hole
        add(FORCE_PUSH, Tier.MORTAL, 1);
        add(FORCE_PULL, Tier.ADEPT, 1, "force_push");
        add(FORCE_CRUSH, Tier.ASCENDANT, 1, "force_pull");
        add(FORCE_AEGIS, Tier.COSMIC, 1, "force_crush");
        add(FORCE_CHOKE, Tier.GOD, 1, "force_aegis");
        add(FORCE_SLING, Tier.ASCENDANT, 3, "force_pull");
        add(FORCE_RESTRAIN, Tier.COSMIC, 4, "force_sling");
        add(EMERALD_LIGHTNING, Tier.GOD, 4, "force_restrain");
        add(SABER_TRIAD, Tier.GOD, 2);
        add(FORCE_HURL, Tier.COSMIC, 2);
        starter(add(SHADOW_CLOAK, Tier.MORTAL, 2));
        add(VENOM_DART, Tier.ADEPT, 1, "shadow_cloak");
        add(SHADOW_STEP, Tier.ADEPT, 3, "shadow_cloak");
        add(DEATH_MARK, Tier.ASCENDANT, 2, "venom_dart", "shadow_step");
        add(ONLY_THE_FORCE, Tier.GOD, 0);
        add(FORCE_CEASE, Tier.ADEPT, 4);
        add(FORCE_DRAIN, Tier.ASCENDANT, 4);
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
