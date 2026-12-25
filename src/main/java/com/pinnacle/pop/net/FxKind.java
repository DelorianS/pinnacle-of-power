package com.pinnacle.pop.net;

/** Effect ids sent server -> client. Payload layouts are documented next to each id. */
public final class FxKind {
    public static final int SHAKE = 0;            // x y z intensity ticks fovPunch
    public static final int SLAM_LEAP = 1;        // x y z
    public static final int SLAM_HOVER = 2;       // entityId ticks
    public static final int SLAM_DIVE = 3;        // entityId maxTicks
    public static final int SLAM_IMPACT = 4;      // x y z radius power(0..1)
    public static final int BOLT = 5;             // fx fy fz tx ty tz power(0..1) wet(0/1)
    public static final int DISCHARGE = 6;        // x y z
    public static final int METEOR_TELEGRAPH = 7; // x y z radius ticks
    public static final int METEOR_IMPACT = 8;    // x y z radius craterTicks
    public static final int VOXEL_SWARM_DASH = 9;    // entityId sx sy sz dx dy dz arcHeight durationTicks startYaw
    public static final int VOXEL_SWARM_STRIKE = 10; // casterId targetId heavy(0/1)
    public static final int VOXEL_SWARM_SHRED = 11;  // casterId targetId durationTicks
    public static final int VOXEL_SWARM_ASSAULT = 12; // casterId targetId durationTicks
    public static final int VOXEL_SWARM_REFORM = 13; // x y z hitCount
    public static final int INSTINCT_STATE = 14;  // playerId remainingTicks focus
    public static final int INSTINCT_AWAKEN = 15; // x y z
    public static final int INSTINCT_SLIP = 16;   // playerId startXYZ endXYZ yaw side
    public static final int INSTINCT_HIT = 17;    // playerId targetXYZ counter(0/1)
    public static final int INSTINCT_RUSH = 18;   // playerId targetId targetXYZ
    public static final int INSTINCT_NOVA = 19;   // x y z
    public static final int SABER_HIT = 20;       // design, x y z, direction x y z, strength (0 normal, 1 combo, 2 finisher), style, playerId
    public static final int SABER_GUARD = 21;     // design, x y z, facing x y z, parried, style, playerId
    public static final int VOXEL_LEGION_START = 22;  // casterId, cloneCount, durationTicks
    public static final int VOXEL_LEGION_SYNC = 23;   // casterId, count, [id, x, y, z, yaw]...
    public static final int VOXEL_LEGION_STRIKE = 24; // casterId, cloneId, fx, fy, fz, targetId
    public static final int VOXEL_LEGION_END = 25;    // casterId
    public static final int MANA_GAIN = 26;           // x, y, z, amount, upgraded(0/1)
    public static final int FORCE_LIGHTNING_STATE = 27;   // casterId, mode (0 stopped, 1 Sith, 2 Jedi, 3 heal ready), intensity(0..1), targetCount, [tx, ty, tz]..., optional rgb, path
    public static final int FORCE_LIGHTNING_RELEASE = 28; // x, y, z, intensity, rgb, [chain x, y, z]...
    public static final int STARFALL_TELEGRAPH = 29;  // casterId, x, y, z, ticks
    public static final int STARFALL_BEAM = 30;       // casterId, x, y, z, ticksLeft
    public static final int STARFALL_END = 31;        // casterId, x, y, z, radius
    public static final int HORIZON_OPEN = 32;        // holeId, x, y, z, lifeTicks, groundY
    public static final int HORIZON_RIP = 33;         // holeId, count, [x, y, z, blockStateId]...
    public static final int HORIZON_COLLAPSE = 34;    // holeId, x, y, z, implodeTicks, novaRadius, groundY

    public static final int RESONANCE = 35; // charge, airborne window in ticks
    public static final int WALL_KICK = 36; // position, launch, player id, color
    public static final int RIFT = 37; // position, aim, color, tilt, width
    public static final int PLASMA = 38; // position, direction, color, intensity, shooter (-1 for impact)

    public static final int BLADE_CLASH = 39; // fighter ids, blade colors, kind, contact xyz, axis xyz, start tick, optional winner id, beat, BladeForm code
    public static final int FORCE_ART = 40; // technique, caster, target, origin xyz, direction xyz, charges

    public static final int ONLY_THE_FORCE = 57; // player id, ticks remaining

    public static final int SLING = 41; // caster, cast tick, capacity, aimed entity, holding, [slot, state, phase, xyz]...

    public static final int GUARD_POSE = 42; // player, state (2/-1 aim, 1/0 guard), [manual, x, y, roll, reserve, break ticks, contact]

    public static final int SABER_MOVE = 43; // player, move, horizontal direction
    public static final int JETPACK_MISSILE_LAUNCH = 46; // ownerId, x, y, z, dx, dy, dz, stage(0=eject, 1=boost)
    public static final int JETPACK_MISSILE_IMPACT = 45; // x, y, z, radius, variantOrdinal

    public static final int MARTIAL = 44; // fighter, beat, position, direction, color, power
    public static final int REVERSAL = 47; // phase (evade, step, hit), player, foe, blade colors, xyz, heading xyz
    public static final int REVERSAL_WINDOW = 48; // owner only, expiry in game ticks (0 closes)

    public static final int RESTRAIN = 49; // caster, target, duration (0 releases)
    public static final int EMERALD_RELEASE = 50; // caster, healing radius, rgb

    public static final int BLASTER_CONTACT = 51; // shooter only, precision hit and kill flags

    public static final int NANO_BUILD = 52; // owner id and welding target
    public static final int HURL = 53; // SLING layout, full-size terrain blocks
    public static final int ASSASSIN_CLOAK = 54; // player id, ticks
    public static final int DUEL_STATE = 55; // one duelist only: opponent id, poise, poise ceiling, ticks open, ticks left to riposte
    public static final int SABER_FLOURISH = 56; // fighter id, Flourish ordinal
    public static final int SABER_FLURRY = 58; // lead id, other id, start tick (-1 breaks it off), choreography
    public static final int DUEL_FINALE = 59; // winner id, fallen id, 1 to hand the winner's camera over
    public static final int DRAIN = 60; // caster, victim, pulse tick (zero for windup)
    public static final int CEASE = 61; // caster, victim, duration
    public static final int DISPEL = 62; // beam caster or horizon id, 1 for horizon
    public static final int COMBAT_CUE = 63; // cue, actor (-1 fixed), origin xyz, direction or end xyz, radius, tint
    private FxKind() {}
}
