package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.client.ClientState;
import com.pinnacle.pop.entity.MeteorEntity;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.impl.VoxelSwarm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import team.lodestar.lodestone.handlers.ScreenshakeHandler;
import team.lodestar.lodestone.systems.easing.Easing;
import team.lodestar.lodestone.systems.screenshake.PositionedScreenshakeInstance;

import java.awt.Color;

import static com.pinnacle.pop.client.fx.Lode.*;

/** Client-side choreography for every power effect. */
public final class PowerFx {
    // Palette
    private static final Color GRAV_LIGHT = new Color(0xDCFFBE), GRAV = new Color(0x53F783), GRAV_DARK = new Color(0x0D692F);
    private static final Color VOLT_WHITE = new Color(0xF1FFD9), VOLT = new Color(0xB1FF50), VOLT_DEEP = new Color(0x27C84F);
    private static final Color FIRE_WHITE = new Color(0xE9FFA9), FIRE = new Color(0x91FF38), FIRE_DEEP = new Color(0x0A9934);
    private static final Color VOXEL_LIGHT = new Color(0xD5FFE4), VOXEL = new Color(0x4AF582), VOXEL_DEEP = new Color(0x117F45);
    private static final Color SMOKE = new Color(0x193723);
    private static final Color MANA_WHITE = new Color(235, 245, 255), MANA = new Color(66, 245, 179);

    public static void handle(int kind, double[] d) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        switch (kind) {
            case FxKind.ONLY_THE_FORCE -> ForceAura.receive(level,(int)d[0],(int)d[1]);
            case FxKind.COMBAT_CUE -> AbilityFx.receive(level,d);
            case FxKind.REVERSAL -> {
                ForceVisuals.reversal(level, d);
                if ((int)d[0] == 2) {
                    if (level.getEntity((int)d[1]) instanceof net.minecraft.world.entity.LivingEntity fighter)
                        com.pinnacle.pop.combat.BladeLock.impact(fighter, com.pinnacle.pop.combat.BladeLock.REBOUND);
                    com.pinnacle.pop.client.DuelCamera.reversal((int)d[1], (int)d[2]);
                }
            }
            case FxKind.REVERSAL_WINDOW -> com.pinnacle.pop.client.CombatHud.reversal((long)d[0]);
            case FxKind.MARTIAL -> ForceVisuals.martial(level,(int)d[0],(int)d[1],v(d,2),v(d,5),(int)d[8],d[9]);
            case FxKind.SABER_MOVE -> {
                if (level.getEntity((int)d[0]) instanceof net.minecraft.world.entity.player.Player player)
                    com.pinnacle.pop.client.WallFlip.step(player,(int)d[1],d[2],d[3]);
            }
            case FxKind.BLASTER_CONTACT -> com.pinnacle.pop.client.BlasterSight.contact(d[0]>0,d[1]>0);
            case FxKind.ASSASSIN_CLOAK -> com.pinnacle.pop.client.CloakedPlayers.hide((int)d[0], (int)d[1]);
            case FxKind.DUEL_STATE -> com.pinnacle.pop.client.DuelHud.receive(d);
            case FxKind.SABER_FLOURISH -> {
                if (level.getEntity((int)d[0]) instanceof net.minecraft.world.entity.LivingEntity fighter)
                    com.pinnacle.pop.client.DuelFlourish.play(fighter,(int)d[1]);
            }
            case FxKind.SABER_FLURRY -> com.pinnacle.pop.client.DuelFlurry.receive((int)d[0], (int)d[1], (long)d[2], (int)d[3]);
            case FxKind.DUEL_FINALE -> ForceVisuals.finale(level, (int)d[0], (int)d[1], d[2] > 0);
            case FxKind.GUARD_POSE -> com.pinnacle.pop.client.WeaponMotion.guard(level, d);
            case FxKind.SLING, FxKind.HURL -> SlingFx.receive(level, d, kind == FxKind.HURL);
            case FxKind.BLADE_CLASH -> ForceVisuals.clash(level, d, v(d, 5), v(d, 8));
            case FxKind.DISPEL -> Cataclysm.dispel((int)d[0], d[1] != 0);
            case FxKind.DRAIN, FxKind.CEASE -> {
                if (kind == FxKind.CEASE) VoxelSwarms.interrupt((int)d[1]);
                ForceVisuals.siphon(level, (int)d[0], (int)d[1], (int)d[2], kind == FxKind.CEASE);
            }
            case FxKind.RESTRAIN -> ForceVisuals.restrain(level, (int)d[0], (int)d[1], (int)d[2]);
            case FxKind.EMERALD_RELEASE -> ForceVisuals.mend(level, (int)d[0], (int)d[1], d.length>2 ? (int)d[2] : 0x36FF86);
            case FxKind.FORCE_ART -> ForceVisuals.art(level, (int)d[0], (int)d[1], (int)d[2], v(d, 3), v(d, 6), (int)d[9]);
            case FxKind.RESONANCE -> com.pinnacle.pop.client.CombatHud.sync((int)d[0], (int)d[1]);
            case FxKind.PLASMA -> CombatFx.plasma(level, v(d, 0), v(d, 3), (int)d[6], (float)d[7], (int)d[8], d.length > 9 ? (int)d[9] : 0);
            case FxKind.RIFT -> CombatFx.rift(level, v(d, 0), v(d, 3), (int)d[6], d[7], d[8]);
            case FxKind.NANO_BUILD -> NanoFlight.target(level,(int)d[0],v(d,1));
            case FxKind.WALL_KICK -> CombatFx.kick(level, v(d, 0), v(d, 3), (int)d[6], (int)d[7]);
            case FxKind.SABER_HIT -> SaberFx.impact(level, (int) d[0], v(d, 1), v(d, 4), (int) d[7], (int) d[8], (int) d[9]);
            case FxKind.SABER_GUARD -> SaberFx.guard(level, (int) d[0], v(d, 1), v(d, 4), (int) d[7], (int) d[8], (int) d[9]);
            case FxKind.INSTINCT_STATE -> InstinctFx.state(level, (int) d[0], (int) d[1], (int) d[2]);
            case FxKind.INSTINCT_AWAKEN -> InstinctFx.awaken(level, v(d, 0));
            case FxKind.INSTINCT_SLIP -> InstinctFx.slip(level, (int) d[0], v(d, 1), v(d, 4), (float) d[7], (int) d[8]);
            case FxKind.INSTINCT_HIT -> InstinctFx.hit(level, (int) d[0], v(d, 1), d[4] > 0);
            case FxKind.INSTINCT_RUSH -> InstinctFx.rush(level, (int) d[0], (int) d[1], v(d, 2));
            case FxKind.INSTINCT_NOVA -> InstinctFx.nova(level, v(d, 0));
            case FxKind.SHAKE -> shake(v(d, 0), (float) d[3], (int) d[4], (float) d[5]);
            case FxKind.SLAM_LEAP -> slamLeap(level, v(d, 0));
            case FxKind.SLAM_HOVER -> slamHover(level, (int) d[0], (int) d[1]);
            case FxKind.SLAM_DIVE -> slamDive(level, (int) d[0], (int) d[1]);
            case FxKind.SLAM_IMPACT -> slamImpact(level, v(d, 0), (float) d[3], (float) d[4]);
            case FxKind.BOLT -> bolt(level, v(d, 0), v(d, 3), (float) d[6], d[7] > 0);
            case FxKind.DISCHARGE -> discharge(level, v(d, 0));
            case FxKind.METEOR_TELEGRAPH -> meteorTelegraph(level, v(d, 0), (float) d[3], (int) d[4]);
            case FxKind.METEOR_IMPACT -> meteorImpact(level, v(d, 0), (float) d[3], (int) d[4]);
            case FxKind.VOXEL_SWARM_DASH -> voxelDash(level, (int) d[0], v(d, 1), v(d, 4), d[7], (int) d[8], (float) d[9]);
            case FxKind.VOXEL_SWARM_STRIKE -> voxelStrike(level, (int) d[0], (int) d[1], d[2] > 0);
            case FxKind.VOXEL_SWARM_SHRED -> VoxelSwarms.startShred(level, (int) d[0], (int) d[1], (int) d[2]);
            case FxKind.VOXEL_SWARM_ASSAULT -> voxelAssault(level, (int) d[0], (int) d[1], (int) d[2]);
            case FxKind.VOXEL_SWARM_REFORM -> voxelReform(level, v(d, 0), (int) d[3]);
            case FxKind.VOXEL_LEGION_START -> voxelLegionStart(level, (int) d[0], (int) d[2]);
            case FxKind.VOXEL_LEGION_SYNC -> VoxelSwarms.syncLegion(level, d);
            case FxKind.VOXEL_LEGION_STRIKE -> voxelLegionStrike(level, (int) d[0], (int) d[1], v(d, 2), (int) d[5]);
            case FxKind.VOXEL_LEGION_END -> voxelLegionEnd(level, (int) d[0]);
            case FxKind.MANA_GAIN -> manaGain(level, v(d, 0), d[4] > 0);
            case FxKind.FORCE_LIGHTNING_STATE -> ForceLightningFx.state(level, d);
            case FxKind.FORCE_LIGHTNING_RELEASE -> ForceLightningFx.release(level, v(d, 0), d);
            case FxKind.STARFALL_TELEGRAPH -> Cataclysm.starfallTelegraph(level, (int) d[0], v(d, 1), (int) d[4]);
            case FxKind.STARFALL_BEAM -> Cataclysm.starfallBeam(level, (int) d[0], v(d, 1), (int) d[4]);
            case FxKind.STARFALL_END -> Cataclysm.starfallEnd(level, (int) d[0], v(d, 1), (float) d[4]);
            case FxKind.HORIZON_OPEN -> Cataclysm.horizonOpen(level, (int) d[0], v(d, 1), (int) d[4], d[5]);
            case FxKind.HORIZON_RIP -> Cataclysm.horizonRip(level, d);
            case FxKind.HORIZON_COLLAPSE -> Cataclysm.horizonCollapse(level, (int) d[0], v(d, 1), (int) d[4], (float) d[5], d[6]);
            case FxKind.JETPACK_MISSILE_LAUNCH -> JetpackFx.launch(level, (int) d[0], v(d, 1), v(d, 4), (int) d[7]);
            case FxKind.JETPACK_MISSILE_IMPACT -> JetpackFx.impact(level, v(d, 0), (float) d[3], (int) d[4]);
            default -> {}
        }
    }

    // ------------------------------------------------------------------ shared

    static void shake(Vec3 at, float intensity, int ticks, float fov) {
        ScreenshakeHandler.addScreenshake(new PositionedScreenshakeInstance(ticks, at, 6f + intensity * 10f, 40f + intensity * 40f, Easing.QUAD_IN)
                .setIntensity(intensity, 0f).setEasing(Easing.EXPO_OUT));
        var player = Minecraft.getInstance().player;
        if (player != null && fov > 0) {
            double dist = player.position().distanceTo(at);
            float f = fov * (float) Mth.clamp(1 - dist / 28.0, 0, 1);
            ClientState.fovPunch = Math.max(ClientState.fovPunch, f);
        }
    }

    private static Color groundColor(Level l, Vec3 c) {
        BlockPos g = Debris.surface(l, c.x, c.y, c.z);
        if (g == null) return new Color(120, 110, 100);
        int col = l.getBlockState(g).getMapColor(l, g).col;
        return col == 0 ? new Color(120, 110, 100) : new Color(col);
    }

    private static BlockState groundState(Level l, Vec3 c) {
        BlockPos g = Debris.surface(l, c.x, c.y, c.z);
        return g == null ? Blocks.STONE.defaultBlockState() : l.getBlockState(g);
    }

    /** Low, outward-rolling dust ring tinted by the ground's map colour. */
    private static void dustRing(Level l, Vec3 c, int count, float speed, float scale, int life) {
        Color dust = groundColor(l, c);
        // If the camera is at the centre (your own slam), start the ring further out: smoke billboards right
        // under a first-person camera render as big flat tinted squares.
        double start = nearCamera(c, 3) ? 2.2 : 0.6;
        for (int i = 0; i < count; i++) {
            Vec3 h = randomHorizontal();
            Vec3 p = c.add(h.scale(start)).add(0, 0.25, 0);
            if (nearCamera(p, 1.8)) continue;
            float s = speed * range(0.6f, 1.1f);
            smoke(l, p, new Vec3(h.x * s, range(0.0f, 0.04f), h.z * s), dust, scale * range(0.8f, 1.3f), life + R.nextInt(life / 2 + 1), 0.55f);
        }
    }

    // ------------------------------------------------------------------ gravity slam

    static void slamLeap(Level l, Vec3 c) {
        dustRing(l, c, 18, 0.18f, 0.8f, 18);
        Debris.ripple(l, c, 2.2, 0.22f);
        BlockState g = groundState(l, c);
        for (int i = 0; i < 16; i++) {
            Vec3 h = randomHorizontal();
            l.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, g), c.x + h.x * 0.6, c.y + 0.1, c.z + h.z * 0.6, h.x * 0.2, 0.3, h.z * 0.2);
        }
        glow(l, c.add(0, 0.2, 0), Vec3.ZERO, GRAV_LIGHT, GRAV_DARK, 1.6f, 8, 0.7f);
        Decals.add(Decals.RING, c, 8, 0, (d, t, a) -> {
            d.radius = 0.4f + Easing.EXPO_OUT.ease(t, 0, 1, 1) * 2.6f;
            d.alpha = 0.8f * (1 - t);
            d.color(.36f, 1f, .52f);
        });
    }

    static void slamHover(Level l, int id, int ticks) {
        ClientTasks.during(ticks + 1, t -> {
            Entity e = l.getEntity(id);
            if (e == null) return;
            boolean self = isLocalFirstPerson(e);
            // First person: the well gathers at your feet so you see it pulling in beneath you.
            Vec3 c = self ? e.position().add(0, -0.4, 0) : e.position().add(0, e.getBbHeight() * 0.5, 0);
            for (int i = 0; i < 6; i++) {
                Vec3 dir = randomUnit();
                if (self && dir.y > 0.2) dir = new Vec3(dir.x, -dir.y, dir.z);
                Vec3 p = c.add(dir.scale(range(2.4f, 3.4f)));
                glow(l, p, dir.scale(-0.42), GRAV, GRAV_DARK, range(0.16f, 0.28f), 7, 0.9f);
            }
            if (t % 2 == 0) {
                Vec3 dir = randomUnit();
                spark(l, c.add(dir.scale(2.8)), dir.scale(-0.5), GRAV_LIGHT, GRAV, 0.6f, 0.06f, 6, 0);
            }
            if (!self) glow(l, c, Vec3.ZERO, GRAV, GRAV_DARK, 1.3f + t * 0.15f, 3, 0.35f);
        });
    }

    static void slamDive(Level l, int id, int maxTicks) {
        ClientTasks.repeat(t -> {
            Entity e = l.getEntity(id);
            if (e == null || t > maxTicks) return true;
            if (t > 1 && e.onGround()) return true;
            double h = isLocalFirstPerson(e) ? 0.1 : e.getBbHeight() * 0.5;
            Vec3 now = e.position().add(0, h, 0);
            Vec3 prev = new Vec3(e.xo, e.yo + h, e.zo);
            Vec3 vel = now.subtract(prev);
            for (int i = 0; i < 4; i++) {
                Vec3 p = prev.lerp(now, i / 4.0);
                if (!nearCamera(p, 1.6)) glow(l, p, Vec3.ZERO, GRAV_LIGHT, GRAV_DARK, 0.7f, 9, 0.45f);
            }
            for (int i = 0; i < 3; i++) {
                spark(l, now.add(randomUnit().scale(0.4)), vel.scale(-0.25).add(randomUnit().scale(0.08)), VOLT_WHITE, GRAV, 0.9f, 0.08f, 7, 0);
            }
            if (e == Minecraft.getInstance().player) ClientState.fovPunch = Math.max(ClientState.fovPunch, 0.14f);
            return false;
        });
    }

    static void slamImpact(Level l, Vec3 c, float radius, float power) {
        shake(c, 0.35f + power * 0.8f, 14 + (int) (power * 12), 0.08f + power * 0.1f);
        Debris.ripple(l, c, radius * 1.15, 0.38f + power * 0.35f);
        Debris.burst(l, c, 10 + (int) (power * 18), 0.5 + power * 0.35, 2.2, null);
        dustRing(l, c, 40, 0.32f + power * 0.15f, 1.1f, 28);

        for (int i = 0; i < 34; i++) {
            Vec3 h = randomHorizontal();
            float s = range(0.55f, 1.05f);
            spark(l, c.add(0, 0.3, 0), new Vec3(h.x * s, range(0.05f, 0.3f), h.z * s), VOLT_WHITE, GRAV, 0.9f, 0.09f, 12 + R.nextInt(6), 0.6f);
        }
        // Big billboard flash only for onlookers: from inside it (your own slam) it reads as a flat tinted plane.
        if (!nearCamera(c, 3.5)) {
            glow(l, c.add(0, 0.3, 0), Vec3.ZERO, VOLT_WHITE, GRAV, 2.6f + power * 2.4f, 6, 1f);
            glow(l, c.add(0, 0.3, 0), Vec3.ZERO, GRAV, GRAV_DARK, 4f + power * 3f, 14, 0.5f);
        } else {
            for (int i = 0; i < 8; i++) {
                Vec3 h = randomHorizontal();
                glow(l, c.add(h.scale(range(1.8f, 3f))).add(0, 0.2, 0), h.scale(0.12), VOLT_WHITE, GRAV, range(0.5f, 0.9f), 10, 0.8f);
            }
        }

        float maxR = radius * 1.25f;
        Decals.add(Decals.RING, c, 12, 0, (d, t, a) -> {
            d.radius = 0.5f + Easing.EXPO_OUT.ease(t, 0, 1, 1) * maxR;
            d.alpha = 1f - Easing.QUAD_IN.ease(t, 0, 1, 1);
            d.color(.75f, 1f, .65f);
        });
        Decals.add(Decals.RING, c, 14, 3, (d, t, a) -> {
            d.radius = 0.3f + Easing.CIRC_OUT.ease(t, 0, 1, 1) * maxR * 0.7f;
            d.alpha = 0.7f * (1f - t);
            d.color(.12f, .81f, .31f);
        });
        float glowAlpha = nearCamera(c, 3.5) ? 0.3f : 0.6f; // subtler from the caster's own eyes
        Decals.add(Decals.GLOW, c, 24, 0, (d, t, a) -> {
            d.radius = radius * 0.7f;
            d.alpha = glowAlpha * (1f - t) * (1f - t);
            d.color(.25f, .9f, .4f);
        });

        BlockState g = groundState(l, c);
        for (int i = 0; i < 40; i++) {
            Vec3 h = randomHorizontal();
            double r = R.nextDouble() * radius;
            l.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, g), c.x + h.x * r, c.y + 0.1, c.z + h.z * r, h.x * 0.3, 0.4 + R.nextDouble() * 0.4, h.z * 0.3);
        }
    }

    // ------------------------------------------------------------------ chain lightning

    static void bolt(Level l, Vec3 a, Vec3 b, float power, boolean wet) {
        Bolts.add(a, b, power, 9);
        // Small secondary arcs crawling over the target.
        for (int i = 0; i < 2 + (int) (power * 2); i++) Bolts.add(b, b.add(randomUnit().scale(range(0.7f, 1.4f))), 0.15f, 5);

        glow(l, b, Vec3.ZERO, VOLT_WHITE, VOLT, 1.0f + power * 0.8f, 6, 1f);
        glow(l, a, Vec3.ZERO, VOLT_WHITE, VOLT, nearCamera(a, 2) ? 0.12f : 0.5f, 4, nearCamera(a, 2) ? 0.5f : 0.8f);
        for (int i = 0; i < 10 + (int) (power * 8); i++) {
            Vec3 dir = randomUnit();
            spark(l, b, dir.scale(range(0.2f, 0.5f)), VOLT_WHITE, VOLT, 0.4f, 0.05f, 6 + R.nextInt(5), 0.5f);
        }
        if (wet) {
            for (int i = 0; i < 10; i++) {
                Vec3 h = randomHorizontal();
                l.addParticle(ParticleTypes.SPLASH, b.x + h.x * 0.5, b.y - 0.3, b.z + h.z * 0.5, h.x * 0.2, 0.25, h.z * 0.2);
                spark(l, b, h.scale(0.4).add(0, 0.2, 0), VOLT_WHITE, VOLT_DEEP, 0.5f, 0.05f, 8, 0.5f);
            }
        }
        shake(b, 0.12f + power * 0.18f, 6, 0.015f * power);
    }

    static void discharge(Level l, Vec3 c) {
        for (int i = 0; i < 7; i++) {
            Vec3 h = randomHorizontal();
            Bolts.add(c, c.add(h.scale(range(2.0f, 3.0f))).add(0, range(-0.6f, 0.5f), 0), 0.45f, 7);
        }
        glow(l, c, Vec3.ZERO, VOLT_WHITE, VOLT_DEEP, 2.6f, 7, 1f);
        Vec3 ground = new Vec3(c.x, Math.floor(c.y - 0.5) + 1, c.z);
        BlockPos g = Debris.surface(l, c.x, c.y - 1, c.z);
        if (g != null) ground = new Vec3(c.x, g.getY() + 1, c.z);
        Decals.add(Decals.RING, ground, 9, 0, (d, t, a) -> {
            d.radius = 0.3f + Easing.EXPO_OUT.ease(t, 0, 1, 1) * 3.2f;
            d.alpha = 1f - t;
            d.color(.7f, 1f, .32f);
        });
        shake(c, 0.35f, 8, 0.04f);
    }

    // ------------------------------------------------------------------ meteor

    static void meteorTelegraph(Level l, Vec3 c, float radius, int ticks) {
        int life = ticks + 6;
        // Outer rune: pops in, spins faster and faster, flares white just before impact.
        Decals.add(Decals.RUNE, c, life, 0, (d, t, age) -> {
            float grow = Easing.BACK_OUT.ease(Math.min(1f, age / 9f), 0, 1, 1);
            d.radius = radius * grow;
            d.rot = 0.015f * age + 0.0011f * age * age;
            float end = Mth.clamp((age - (ticks - 8)) / 8f, 0, 1);
            float fade = age > ticks ? Math.max(0, 1 - (age - ticks) / 6f) : 1;
            d.alpha = (0.6f + 0.18f * Mth.sin(age * 0.7f) + end * 0.4f) * fade;
            d.color(.42f + end * .38f, 1f, .18f + end * .34f);
        });
        // Inner counter-rotating rune.
        Decals.add(Decals.RUNE, c, life, 3, (d, t, age) -> {
            d.radius = radius * 0.48f * Easing.BACK_OUT.ease(Math.min(1f, age / 9f), 0, 1, 1);
            d.rot = -(0.03f * age + 0.0016f * age * age);
            d.alpha = (0.55f + 0.2f * Mth.sin(age * 0.9f)) * (age > ticks - 3 ? Math.max(0, 1 - (age - ticks + 3) / 6f) : 1);
            d.color(.56f, 1f, .21f);
        });
        // Countdown ring closing in on the rune's edge.
        Decals.add(Decals.RING, c, ticks, 0, (d, t, age) -> {
            d.radius = radius * (2.0f - Easing.QUAD_IN.ease(t, 0, 1, 1));
            d.alpha = 0.15f + 0.75f * t;
            d.color(.12f, .83f, .2f);
        });
        // Heat glow under the circle.
        Decals.add(Decals.GLOW, c, life, 0, (d, t, age) -> {
            d.radius = radius * 1.15f;
            d.alpha = 0.18f + 0.45f * t;
            d.color(.2f, .85f, .19f);
        });
        // Rising embers.
        ClientTasks.during(ticks, t -> {
            for (int i = 0; i < 3; i++) {
                Vec3 h = randomHorizontal();
                double r = Math.sqrt(R.nextDouble()) * radius;
                glow(l, c.add(h.x * r, 0.1, h.z * r), new Vec3(0, range(0.04f, 0.12f), 0), FIRE_WHITE, FIRE_DEEP, range(0.1f, 0.24f), 20 + R.nextInt(12), 0.9f);
            }
            if (t % 5 == 0) {
                Vec3 h = randomHorizontal();
                smoke(l, c.add(h.scale(R.nextDouble() * radius)).add(0, 0.2, 0), new Vec3(0, 0.03, 0), SMOKE, 0.8f, 30, 0.25f);
            }
        });
    }

    /** Called each client tick by the meteor entity. */
    public static void meteorTrail(MeteorEntity m) {
        Level l = m.level();
        Vec3 now = m.position().add(0, 0.9, 0);
        Vec3 prev = new Vec3(m.xo, m.yo + 0.9, m.zo);
        Vec3 dir = m.flightDir();
        // Trail starts just behind the rock so the GeckoLib model and its glowing cracks stay readable.
        for (int i = 0; i < 5; i++) {
            Vec3 p = now.subtract(dir.scale(1.1 + i * 0.45)).add(randomUnit().scale(0.3));
            glow(l, p, dir.scale(-0.04).add(randomUnit().scale(0.02)), FIRE_WHITE, FIRE_DEEP, range(0.8f, 1.4f), 10 + R.nextInt(8), 0.8f);
        }
        for (int i = 0; i < 2; i++) {
            smoke(l, now.add(randomUnit().scale(0.6)), dir.scale(-0.05).add(0, 0.02, 0), SMOKE, range(1.4f, 2.2f), 40 + R.nextInt(25), 0.5f);
        }
        for (int i = 0; i < 3; i++) {
            spark(l, now.add(randomUnit().scale(0.5)), dir.scale(-0.35).add(randomUnit().scale(0.18)), FIRE_WHITE, FIRE, 0.7f, 0.07f, 8 + R.nextInt(6), 0.3f);
        }
        glow(l, now, Vec3.ZERO, FIRE, FIRE_DEEP, 3.6f, 2, 0.18f); // faint heat halo
        if (R.nextInt(3) == 0) glow(l, now, new Vec3(0, .09, 0), FIRE_WHITE, FIRE, .24f, 12, .7f);
    }

    static void meteorImpact(Level l, Vec3 c, float radius, int craterTicks) {
        shake(c, 1.15f, 30, 0.2f);
        glow(l, c.add(0, 1, 0), Vec3.ZERO, FIRE_WHITE, FIRE, 9f, 8, 1f);
        glow(l, c.add(0, 1, 0), Vec3.ZERO, FIRE, FIRE_DEEP, 6f, 16, 0.7f);

        Debris.ripple(l, c, radius * 1.45, 0.65f);
        Debris.burst(l, c, 30, 0.85, 3.0, null);
        Debris.burst(l, c, 6, 0.75, 1.5, Blocks.BLACKSTONE.defaultBlockState());
        Debris.burst(l, c, 4, 0.7, 1.5, Blocks.BLACKSTONE.defaultBlockState());
        dustRing(l, c, 46, 0.5f, 1.4f, 26);

        for (int i = 0; i < 80; i++) {
            Vec3 dir = randomUnit();
            dir = new Vec3(dir.x, Math.abs(dir.y) * 0.9 + 0.15, dir.z).normalize();
            spark(l, c.add(0, 0.5, 0), dir.scale(range(0.5f, 1.35f)), FIRE_WHITE, FIRE_DEEP, 0.6f, 0.09f, 16 + R.nextInt(16), 1.0f);
        }
        for (int i = 0; i < 30; i++) {
            Vec3 h = randomHorizontal();
            glow(l, c.add(h.scale(R.nextDouble() * 1.5)).add(0, 0.5, 0), new Vec3(h.x * 0.06, range(0.12f, 0.32f), h.z * 0.06), FIRE_WHITE, FIRE_DEEP, range(1.0f, 1.9f), 18 + R.nextInt(14), 0.9f);
        }
        for (int i = 0; i < 40; i++) {
            Vec3 h = randomHorizontal();
            smoke(l, c.add(h.scale(R.nextDouble() * 2.0)).add(0, 0.5 + R.nextDouble() * 2, 0),
                    new Vec3(h.x * 0.03, range(0.04f, 0.12f), h.z * 0.03), SMOKE, range(2.0f, 3.6f), 60 + R.nextInt(50), 0.55f);
        }

        float maxR = radius * 1.8f;
        Decals.add(Decals.RING, c, 14, 0, (d, t, a) -> {
            d.radius = 0.5f + Easing.EXPO_OUT.ease(t, 0, 1, 1) * maxR;
            d.alpha = 1f - Easing.QUAD_IN.ease(t, 0, 1, 1);
            d.color(.78f, 1f, .46f);
        });
        Decals.add(Decals.RING, c, 16, 4, (d, t, a) -> {
            d.radius = 0.5f + Easing.CIRC_OUT.ease(t, 0, 1, 1) * maxR * 0.7f;
            d.alpha = 0.8f * (1f - t);
            d.color(.26f, .94f, .16f);
        });
        // Molten crater glow that pulses and cools.
        Decals.add(Decals.GLOW, c, craterTicks, 0, (d, t, age) -> {
            d.radius = radius * 0.85f;
            float cool = 1f - Easing.QUAD_IN.ease(t, 0, 1, 1);
            d.alpha = (0.95f + 0.15f * Mth.sin(age * 0.35f)) * cool;
            d.color(.15f + .32f * cool, .91f, .1f);
        });
        ClientTasks.during(craterTicks, t -> {
            float cool = 1f - t / (float) craterTicks;
            if (R.nextFloat() < 0.4f + cool) {
                Vec3 h = randomHorizontal();
                double r = Math.sqrt(R.nextDouble()) * 3.3;
                glow(l, c.add(h.x * r, 0.15, h.z * r), new Vec3(0, range(0.03f, 0.1f), 0), FIRE_WHITE, FIRE_DEEP, range(0.12f, 0.3f), 18 + R.nextInt(10), 0.9f);
            }
            if (t % 4 == 0) {
                Vec3 h = randomHorizontal();
                smoke(l, c.add(h.scale(R.nextDouble() * 3)).add(0, 0.3, 0), new Vec3(0, 0.05, 0), SMOKE, range(0.9f, 1.6f), 40, 0.35f * cool + 0.1f);
            }
            if (t % 7 == 0) {
                Vec3 h = randomHorizontal();
                glow(l, c.add(h.x * 2, .2, h.z * 2), new Vec3(0, .09, 0), FIRE_WHITE, FIRE, .24f, 12, .7f);
            }
        });
    }

    // ------------------------------------------------------------------ voxel swarm

    static void voxelDash(Level l, int entityId, Vec3 start, Vec3 dest, double arcHeight, int duration, float startYaw) {
        VoxelSwarms.startDash(l, entityId, start, dest, arcHeight, duration, startYaw);
        shake(start, 0.25f, 7, 0.08f);
        Debris.ripple(l, start, 2.4, 0.22f);

        Decals.add(Decals.RING, start, 9, 0, (d, t, a) -> {
            d.radius = 0.35f + Easing.EXPO_OUT.ease(t, 0, 1, 1) * 2.4f;
            d.alpha = 0.85f * (1f - t);
            d.color(.31f, .98f, .48f);
        });
        for (int i = 0; i < 14; i++) {
            Vec3 dir = randomUnit();
            spark(l, start.add(0, 0.9, 0), dir.scale(range(0.25f, 0.55f)), VOXEL_LIGHT, VOXEL, 0.65f, 0.06f, 7 + R.nextInt(4), 0.1f);
        }
        if (!nearCamera(start, 2.5)) {
            glow(l, start.add(0, 0.9, 0), Vec3.ZERO, VOXEL_LIGHT, VOXEL_DEEP, 1.8f, 6, 0.65f);
        }

        Entity caster = l.getEntity(entityId);
        boolean isSelf = caster == Minecraft.getInstance().player;
        ClientTasks.during(duration, t -> {
            double u = (t + 0.5) / Math.max(1, duration);
            Vec3 pos = VoxelSwarm.evalPath(start, dest, arcHeight, u).add(0, 0.9, 0);
            for (int i = 0; i < 3; i++) {
                Vec3 off = randomUnit().scale(0.55);
                if (!nearCamera(pos.add(off), 1.2)) {
                    spark(l, pos.add(off), randomUnit().scale(0.14), VOXEL_LIGHT, VOXEL, 0.75f, 0.05f, 6, 0f);
                }
            }
            if (isSelf) ClientState.fovPunch = Math.max(ClientState.fovPunch, 0.10f);
        });
    }

    static void voxelStrike(Level l, int casterId, int targetId, boolean heavy) {
        VoxelSwarms.burstStrike(l, casterId, targetId, heavy);
        Entity target = l.getEntity(targetId);
        if (target == null) return;
        Vec3 c = target.position().add(0, target.getBbHeight() * 0.5, 0);
        Entity caster = l.getEntity(casterId);
        Vec3 dir = caster != null ? c.subtract(caster.position().add(0, 1.0, 0)) : new Vec3(0, 0, 1);
        VoxelLight.cut(c, dir, heavy ? 1 : -1, heavy ? 2.0f : 1.5f, 6);
        int count = heavy ? 16 : 9;
        for (int i = 0; i < count; i++) {
            spark(l, c, randomUnit().scale(range(0.3f, 0.7f)), VOXEL_LIGHT, VOXEL_DEEP, 0.65f, 0.06f, 7 + R.nextInt(4), 0.25f);
        }
        if (!nearCamera(c, 2.2)) {
            glow(l, c, Vec3.ZERO, VOXEL_LIGHT, VOXEL, heavy ? 1.5f : 0.95f, 5, 0.8f);
        }
        shake(c, heavy ? 0.22f : 0.12f, 6, heavy ? 0.03f : 0.015f);
    }

    static void voxelAssault(Level l, int casterId, int targetId, int duration) {
        VoxelSwarms.startAssault(l, casterId, targetId, duration);
        Entity caster = l.getEntity(casterId);
        if (caster != null) {
            Vec3 c = caster.position().add(0, 1.0, 0);
            for (int i = 0; i < 12; i++) {
                spark(l, c, randomUnit().scale(range(0.2f, 0.45f)), VOXEL_LIGHT, VOXEL, 0.6f, 0.05f, 6, 0f);
            }
        }
    }

    static void voxelReform(Level l, Vec3 c, int hitCount) {
        VoxelSwarms.burstReform(l, c, hitCount);
        float shakeAmt = 0.22f + (hitCount > 0 ? 0.18f : 0f);
        shake(c, shakeAmt, 9, hitCount > 0 ? 0.06f : 0.03f);
        Debris.ripple(l, c, hitCount > 0 ? 3.2 : 2.0, hitCount > 0 ? 0.26f : 0.14f);

        Decals.add(Decals.RING, c, 10, 0, (d, t, a) -> {
            d.radius = 0.4f + Easing.EXPO_OUT.ease(t, 0, 1, 1) * (hitCount > 0 ? 3.2f : 2.2f);
            d.alpha = 0.9f * (1f - t);
            d.color(.31f, .98f, .48f);
        });
        for (int i = 0; i < 18; i++) {
            Vec3 h = randomHorizontal();
            spark(l, c.add(0, 0.4, 0), new Vec3(h.x * range(0.3f, 0.7f), range(0.08f, 0.3f), h.z * range(0.3f, 0.7f)),
                    VOXEL_LIGHT, VOXEL_DEEP, 0.7f, 0.06f, 8 + R.nextInt(4), 0.35f);
        }
        if (!nearCamera(c, 2.5)) {
            glow(l, c.add(0, 0.5, 0), Vec3.ZERO, VOXEL_LIGHT, VOXEL, 1.9f, 6, 0.75f);
        }
    }

    // ------------------------------------------------------------------ voxel legion & mana

    static void voxelLegionStart(Level l, int casterId, int duration) {
        VoxelSwarms.startLegion(l, casterId, 6, duration);
        VoxelLight.startAura(casterId, duration);
        Entity caster = l.getEntity(casterId);
        if (caster == null) return;
        Vec3 c = caster.position();
        shake(c, 0.35f, 10, 0.08f);
        Debris.ripple(l, c, 3.8, 0.30f);

        Decals.add(Decals.RUNE, c, 24, 0, (d, t, age) -> {
            d.radius = 2.6f * Easing.BACK_OUT.ease(Math.min(1f, age / 7f), 0, 1, 1);
            d.rot = age * 0.08f;
            d.alpha = 0.8f * (1f - t);
            d.color(.21f, .96f, .39f);
        });
        Decals.add(Decals.RING, c, 12, 0, (d, t, a) -> {
            d.radius = 0.4f + Easing.EXPO_OUT.ease(t, 0, 1, 1) * 4.2f;
            d.alpha = 0.95f * (1f - t);
            d.color(.21f, .96f, .39f);
        });
        Decals.add(Decals.RING, c, 14, 3, (d, t, a) -> {
            d.radius = 0.3f + Easing.CIRC_OUT.ease(t, 0, 1, 1) * 2.8f;
            d.alpha = 0.75f * (1f - t);
            d.color(.84f, 1f, .86f);
        });
        for (int i = 0; i < 26; i++) {
            Vec3 h = randomHorizontal();
            spark(l, c.add(0, 0.9, 0), new Vec3(h.x * range(0.28f, 0.65f), range(0.08f, 0.35f), h.z * range(0.28f, 0.65f)),
                    VOXEL_LIGHT, VOXEL, 0.78f, 0.06f, 9 + R.nextInt(5), 0.08f);
        }
    }

    static void voxelLegionStrike(Level l, int casterId, int cloneId, Vec3 from, int targetId) {
        VoxelSwarms.strikeLegion(l, casterId, cloneId, from, targetId);
        Entity target = l.getEntity(targetId);
        if (target == null) return;
        Vec3 c = target.position().add(0, target.getBbHeight() * 0.5, 0);
        Vec3 dir = c.subtract(from);
        VoxelLight.cut(c, dir, (cloneId & 1) == 0 ? 1 : -1, 2.1f, 6);
        for (int i = 0; i < 10; i++) {
            spark(l, c, randomUnit().scale(range(0.32f, 0.68f)), VOXEL_LIGHT, VOXEL_DEEP, 0.65f, 0.055f, 6 + R.nextInt(4), 0.2f);
        }
        if (!nearCamera(c, 2.2)) {
            glow(l, c, Vec3.ZERO, VOXEL_LIGHT, VOXEL, 1.15f, 5, 0.75f);
        }
        shake(c, 0.14f, 5, 0.015f);
    }

    static void voxelLegionEnd(Level l, int casterId) {
        VoxelSwarms.endLegion(l, casterId);
        VoxelLight.endAura(casterId);
        Entity caster = l.getEntity(casterId);
        if (caster == null) return;
        Vec3 c = caster.position();
        Decals.add(Decals.RING, c, 10, 0, (d, t, a) -> {
            d.radius = 2.6f * (1f - Easing.QUAD_IN.ease(t, 0, 1, 1)) + 0.3f;
            d.alpha = 0.8f * Mth.sin(t * Mth.PI);
            d.color(.21f, .96f, .39f);
        });
        if (!nearCamera(c, 2.2)) {
            glow(l, c.add(0, 1.0, 0), Vec3.ZERO, VOXEL_LIGHT, VOXEL, 1.8f, 8, 0.75f);
        }
    }

    static void manaGain(Level l, Vec3 c, boolean upgraded) {
        int count = upgraded ? 22 : 12;
        for (int i = 0; i < count; i++) {
            Vec3 h = randomHorizontal();
            double r = range(0.35f, 0.95f);
            Vec3 p = c.add(h.x * r, range(0.2f, 1.4f), h.z * r);
            if (!nearCamera(p, 0.8)) {
                glow(l, p, new Vec3(0, range(0.05f, 0.14f), 0), MANA_WHITE, MANA, upgraded ? 0.3f : 0.22f, 12, 0.85f);
            }
        }
        if (upgraded) {
            Decals.add(Decals.RING, c, 12, 0, (d, t, a) -> {
                d.radius = 0.4f + Easing.EXPO_OUT.ease(t, 0, 1, 1) * 2.6f;
                d.alpha = 0.9f * (1f - t);
                d.color(0.35f, 0.9f, 1f);
            });
            shake(c, 0.2f, 7, 0.04f);
        }
    }

    /** True if {@code e} is the local player viewed in first person: effects on them must not fill the camera. */
    private static boolean isLocalFirstPerson(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        return e == mc.player && mc.options.getCameraType().isFirstPerson();
    }

    private static boolean nearCamera(Vec3 p, double r) {
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        return cam.isInitialized() && cam.getPosition().distanceToSqr(p) < r * r;
    }

    private static Vec3 v(double[] d, int i) { return new Vec3(d[i], d[i + 1], d[i + 2]); }

    private PowerFx() {}
}
