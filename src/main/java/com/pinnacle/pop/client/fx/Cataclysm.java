package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.client.ClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import team.lodestar.lodestone.registry.client.LodestoneRenderTypeRegistry;
import team.lodestar.lodestone.systems.easing.Easing;
import team.lodestar.lodestone.systems.rendering.rendeertype.RenderTypeToken;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static com.pinnacle.pop.client.fx.Lode.*;

/**
 * Client visuals for the Cosmic and God tier spells.
 * <ul>
 *   <li><b>Starfall Lance</b>: orbital hex reticle, guide laser, then a layered column of stellar fire with scrolling
 *       plasma, a helix ribbon, a ground flare and a molten crater that follows the beam.</li>
 *   <li><b>Event Horizon</b>: a true black sphere with a dark lensing halo, a tilted accretion disk, an Einstein ring,
 *       infalling streaks, torn-up terrain spiralling into the core, then an implosion and a supernova made of
 *       expanding light shells.</li>
 * </ul>
 * Geometry is drawn directly (no entities), so effects are deterministic and cost no server bandwidth beyond the
 * position updates.
 */
public final class Cataclysm {
    private static final ResourceLocation HEX = tex("hex_reticle"), DISK = tex("accretion_disk"), FLOW = tex("beam_flow"),
            FLARE = tex("star_flare"), WHITE = tex("white"), RING = tex("shock_ring"), GLOW = tex("radial_glow");

    // Palette
    private static final Color STAR_WHITE = new Color(255, 248, 228), STAR = new Color(255, 168, 56), STAR_DEEP = new Color(240, 64, 8);
    private static final Color SMOKE = new Color(42, 36, 34), STEAM = new Color(210, 210, 215);
    private static final Color VOID_WHITE = new Color(255, 236, 205), VOID_GOLD = new Color(255, 150, 48),
            VOID_VIOLET = new Color(140, 80, 255), VOID_DEEP = new Color(45, 12, 110);

    // ------------------------------------------------------------------ state

    private static final class Beam {
        Vec3 prev, cur;
        int age, telegraph, sinceUpdate, fade = -1;
        boolean firing;
        Beam(Vec3 at, int telegraph) { prev = cur = at; this.telegraph = telegraph; }
    }

    private static final class Hole {
        final Vec3 c;
        final double groundY;
        final int life;
        int age, collapse = -1, implode = 16;
        Hole(Vec3 c, double groundY, int life) { this.c = c; this.groundY = groundY; this.life = life; }

        float grow(float partial) {
            float g = Mth.clamp((age + partial) / 30f, 0f, 1f);
            return Easing.BACK_OUT.ease(g, 0, 1, 1);
        }

        /** 0 while open, rising to 1 as it implodes. */
        float collapsing(float partial) {
            return collapse < 0 ? 0f : Mth.clamp((collapse + partial) / implode, 0f, 1f);
        }

        float radius(float partial) {
            float k = collapsing(partial);
            float pulse = 1f + 0.035f * Mth.sin((age + partial) * 0.45f);
            return 2.6f * grow(partial) * pulse * (1f - k * k * 0.97f);
        }
    }

    /** A block torn out of the ground, spiralling into a hole (polar coordinates around the hole centre). */
    private static final class Torn {
        final Hole hole;
        final BlockState state;
        double r, theta, y, pr, ptheta, py;
        float angle, prevAngle, spin;
        final Vector3f axis;
        int age;
        Torn(Hole hole, BlockState state, double r, double theta, double y) {
            this.hole = hole; this.state = state;
            this.r = pr = r; this.theta = ptheta = theta; this.y = py = y;
            this.spin = range(8f, 22f) * (R.nextBoolean() ? 1 : -1);
            Vec3 a = randomUnit();
            this.axis = new Vector3f((float) a.x, (float) a.y, (float) a.z);
        }
    }

    /** Expanding light: a sphere shell or a camera-facing ring/flare. */
    private static final class Shell {
        final Vec3 c;
        final ResourceLocation tex;
        final boolean sphere;
        final float from, to, alpha, r, g, b;
        final int life;
        final Easing ease;
        int age;
        Shell(Vec3 c, ResourceLocation tex, boolean sphere, float from, float to, int life, Easing ease, float alpha, float r, float g, float b) {
            this.c = c; this.tex = tex; this.sphere = sphere; this.from = from; this.to = to; this.life = life;
            this.ease = ease; this.alpha = alpha; this.r = r; this.g = g; this.b = b;
        }
    }

    private static final Map<Integer, Beam> BEAMS = new HashMap<>();
    private static final Map<Integer, Hole> HOLES = new HashMap<>();
    private static final List<Torn> TORN = new ArrayList<>();
    private static final List<Shell> SHELLS = new ArrayList<>();
    private static final int MAX_TORN = 600;

    // ================================================================== STARFALL LANCE

    public static void starfallTelegraph(ClientLevel l, int casterId, Vec3 c, int ticks) {
        BEAMS.put(casterId, new Beam(c, ticks));

        // Orbital reticle: drops in large and locks down onto the target.
        Decals.add(HEX, c, ticks + 8, 0, (d, t, age) -> {
            float lock = Easing.EXPO_OUT.ease(Math.min(1f, age / (float) ticks), 0, 1, 1);
            d.radius = 18f - 8f * lock;
            d.rot = 0.6f * (1f - lock) + 0.004f * age;
            float flick = age < 6 ? (age % 2 == 0 ? 0.3f : 1f) : 1f;
            float out = age > ticks ? Math.max(0f, 1f - (age - ticks) / 8f) : 1f;
            d.alpha = (0.55f + 0.25f * Mth.sin(age * 0.8f)) * flick * out;
            d.color(1f, 0.5f + 0.25f * lock, 0.12f);
        });
        Decals.add(HEX, c, ticks + 8, 4, (d, t, age) -> {
            d.radius = 5.5f;
            d.rot = -0.05f * age;
            d.alpha = 0.45f * (age > ticks - 4 ? Math.max(0f, 1f - (age - ticks + 4) / 8f) : 1f);
            d.color(1f, 0.75f, 0.3f);
        });
        Decals.add(Decals.RING, c, ticks, 0, (d, t, age) -> {
            d.radius = 10f * (2.2f - 1.2f * Easing.QUAD_IN.ease(t, 0, 1, 1));
            d.alpha = 0.2f + 0.7f * t;
            d.color(1f, 0.4f, 0.08f);
        });
        Decals.add(Decals.GLOW, c, ticks + 10, 0, (d, t, age) -> {
            d.radius = 12f;
            d.alpha = 0.1f + 0.5f * t;
            d.color(1f, 0.38f, 0.08f);
        });
        ClientTasks.during(ticks, t -> {
            // Heat shimmer: embers rise everywhere inside the reticle, faster near the end.
            float p = t / (float) ticks;
            for (int i = 0; i < 2 + (int) (p * 5); i++) {
                Vec3 h = randomHorizontal();
                double r = Math.sqrt(R.nextDouble()) * 10;
                glow(l, c.add(h.x * r, 0.1, h.z * r), new Vec3(0, range(0.05f, 0.16f), 0), STAR_WHITE, STAR_DEEP, range(0.1f, 0.25f), 18 + R.nextInt(12), 0.9f);
            }
            // Lock-on streaks sliding into the centre.
            if (t % 2 == 0) {
                Vec3 h = randomHorizontal();
                spark(l, c.add(h.scale(range(8f, 12f))).add(0, 0.15, 0), h.scale(-range(0.5f, 0.8f)), STAR_WHITE, STAR, 1.2f, 0.07f, 12, 0f);
            }
        });
    }

    public static void starfallBeam(ClientLevel l, int casterId, Vec3 pos, int left) {
        Beam b = BEAMS.computeIfAbsent(casterId, k -> new Beam(pos, 0));
        if (!b.firing) {
            b.firing = true;
            b.age = 0;
            b.prev = pos;
            ignite(l, pos);
        } else {
            b.prev = b.cur;
        }
        b.cur = pos;
        b.sinceUpdate = 0;
        b.fade = -1;
        beamImpactParticles(l, pos, b.age);
    }

    private static void ignite(Level l, Vec3 c) {
        glow(l, c.add(0, 2, 0), Vec3.ZERO, STAR_WHITE, STAR, 14f, 6, 1f);
        Decals.add(Decals.RING, c, 12, 0, (d, t, a) -> {
            d.radius = 1f + Easing.EXPO_OUT.ease(t, 0, 1, 1) * 22f;
            d.alpha = 1f - t;
            d.color(1f, 0.8f, 0.5f);
        });
        Debris.ripple(l, c, 12, 0.7f);
        Debris.burst(l, c, 26, 1.0, 4.0, null);
        for (int i = 0; i < 60; i++) {
            Vec3 dir = randomUnit();
            dir = new Vec3(dir.x, Math.abs(dir.y) * 0.8 + 0.2, dir.z).normalize();
            spark(l, c.add(0, 0.5, 0), dir.scale(range(0.8f, 1.8f)), STAR_WHITE, STAR_DEEP, 1.1f, 0.12f, 14 + R.nextInt(12), 0.6f);
        }
        SHELLS.add(new Shell(c, WHITE, true, 1f, 12f, 10, Easing.EXPO_OUT, 0.6f, 1f, 0.7f, 0.3f));
        punchNear(c, 40, 0.18f);
    }

    private static void beamImpactParticles(Level l, Vec3 c, int age) {
        // Molten droplets arcing out of the bore.
        for (int i = 0; i < 7; i++) {
            Vec3 h = randomHorizontal();
            float s = range(0.35f, 0.95f);
            spark(l, c.add(h.scale(range(1.5f, 3.2f))).add(0, 0.4, 0), new Vec3(h.x * s, range(0.35f, 0.85f), h.z * s),
                    STAR_WHITE, STAR_DEEP, 0.7f, 0.1f, 16 + R.nextInt(14), 1.1f);
        }
        // Plasma boiling up the column base.
        for (int i = 0; i < 3; i++) {
            Vec3 h = randomHorizontal();
            glow(l, c.add(h.scale(range(2.5f, 4.5f))).add(0, range(0f, 2f), 0), new Vec3(h.x * 0.04, range(0.15f, 0.4f), h.z * 0.04),
                    STAR_WHITE, STAR_DEEP, range(1.0f, 2.2f), 14 + R.nextInt(10), 0.75f);
        }
        // Black smoke rolling off the rim, rising in a slow plume.
        for (int i = 0; i < 2; i++) {
            Vec3 h = randomHorizontal();
            Vec3 p = c.add(h.scale(range(4f, 7f))).add(0, range(0.5f, 2.5f), 0);
            if (!nearCam(p, 3)) smoke(l, p, new Vec3(h.x * 0.05, range(0.1f, 0.25f), h.z * 0.05), SMOKE, range(3f, 5.5f), 70 + R.nextInt(40), 0.55f);
        }
        if (age % 3 == 0) {
            Debris.burst(l, c, 3, 0.95, 4.2, null);
            Debris.burst(l, c, 1, 0.8, 3.5, Blocks.MAGMA_BLOCK.defaultBlockState());
        }
        if (age % 2 == 0) {
            Decals.add(Decals.RING, c, 10, 0, (d, t, a) -> {
                d.radius = 3f + Easing.CIRC_OUT.ease(t, 0, 1, 1) * 8f;
                d.alpha = 0.7f * (1f - t);
                d.color(1f, 0.55f, 0.15f);
            });
        }
        if (R.nextInt(2) == 0) l.addParticle(ParticleTypes.LAVA, c.x + range(-2, 2), c.y + 0.3, c.z + range(-2, 2), 0, 0, 0);
        // Boiling water: steam explodes upward.
        BlockPos below = BlockPos.containing(c.x, c.y - 0.5, c.z);
        if (l.getFluidState(below).is(FluidTags.WATER) || l.getFluidState(below.above()).is(FluidTags.WATER)) {
            for (int i = 0; i < 4; i++) {
                Vec3 h = randomHorizontal();
                smoke(l, c.add(h.scale(range(2f, 6f))).add(0, 0.5, 0), new Vec3(h.x * 0.08, range(0.25f, 0.5f), h.z * 0.08), STEAM, range(3f, 6f), 40, 0.5f);
                l.addParticle(ParticleTypes.CLOUD, c.x + h.x * 3, c.y + 0.5, c.z + h.z * 3, h.x * 0.2, 0.4, h.z * 0.2);
            }
        }
        punchNear(c, 24, 0.05f);
    }

    public static void starfallEnd(ClientLevel l, int casterId, Vec3 c, float radius) {
        Beam b = BEAMS.get(casterId);
        if (b != null) { b.fade = 0; b.cur = b.prev = c; }

        SHELLS.add(new Shell(c.add(0, 1, 0), WHITE, true, 1f, radius * 2.6f, 14, Easing.EXPO_OUT, 0.9f, 1f, 0.85f, 0.55f));
        SHELLS.add(new Shell(c.add(0, 1, 0), WHITE, true, 2f, radius * 3.6f, 24, Easing.CIRC_OUT, 0.45f, 1f, 0.4f, 0.08f));
        SHELLS.add(new Shell(c.add(0, 2, 0), FLARE, false, 10f, 46f, 14, Easing.EXPO_OUT, 1f, 1f, 0.9f, 0.7f));
        SHELLS.add(new Shell(c.add(0, 2, 0), RING, false, 4f, radius * 5f, 18, Easing.EXPO_OUT, 0.9f, 1f, 0.6f, 0.2f));
        punchNear(c, 60, 0.3f);

        float maxR = radius * 4.5f;
        Decals.add(Decals.RING, c, 18, 0, (d, t, a) -> {
            d.radius = 1f + Easing.EXPO_OUT.ease(t, 0, 1, 1) * maxR;
            d.alpha = 1f - Easing.QUAD_IN.ease(t, 0, 1, 1);
            d.color(1f, 0.85f, 0.6f);
        });
        Decals.add(Decals.RING, c, 24, 5, (d, t, a) -> {
            d.radius = 1f + Easing.CIRC_OUT.ease(t, 0, 1, 1) * maxR * 0.75f;
            d.alpha = 0.8f * (1f - t);
            d.color(1f, 0.35f, 0.06f);
        });
        Decals.add(HEX, c, 30, 0, (d, t, a) -> {
            d.radius = 10f + Easing.EXPO_OUT.ease(t, 0, 1, 1) * 14f;
            d.rot = 0.3f * t;
            d.alpha = 0.9f * (1f - t);
            d.color(1f, 0.6f, 0.2f);
        });
        // Molten crater that glows, pulses and slowly cools.
        Decals.add(Decals.GLOW, c, 200, 0, (d, t, age) -> {
            d.radius = radius * 1.6f;
            float cool = 1f - Easing.QUAD_IN.ease(t, 0, 1, 1);
            d.alpha = (0.95f + 0.15f * Mth.sin(age * 0.3f)) * cool;
            d.color(1f, 0.3f + 0.2f * cool, 0.05f);
        });

        Debris.ripple(l, c, radius * 2.6, 1.0f);
        Debris.burst(l, c, 50, 1.4, radius, null);
        Debris.burst(l, c, 12, 1.2, radius * 0.8, Blocks.MAGMA_BLOCK.defaultBlockState());
        Debris.burst(l, c, 8, 1.1, radius * 0.8, Blocks.BLACKSTONE.defaultBlockState());
        Debris.burst(l, c, 6, 1.0, radius * 0.8, Blocks.OBSIDIAN.defaultBlockState());

        for (int i = 0; i < 180; i++) {
            Vec3 dir = randomUnit();
            dir = new Vec3(dir.x, Math.abs(dir.y) * 0.9 + 0.1, dir.z).normalize();
            spark(l, c.add(0, 0.8, 0), dir.scale(range(0.8f, 2.4f)), STAR_WHITE, STAR_DEEP, 1.2f, 0.13f, 20 + R.nextInt(22), 0.9f);
        }
        for (int i = 0; i < 40; i++) {
            Vec3 h = randomHorizontal();
            glow(l, c.add(h.scale(R.nextDouble() * 3)).add(0, 1, 0), new Vec3(h.x * range(0.1f, 0.4f), range(0.2f, 0.6f), h.z * range(0.1f, 0.4f)),
                    STAR_WHITE, STAR_DEEP, range(1.8f, 3.4f), 20 + R.nextInt(16), 0.9f);
        }
        // Mushroom plume: a rising stem with a cap that rolls outward.
        for (int i = 0; i < 90; i++) {
            Vec3 h = randomHorizontal();
            boolean cap = i % 3 == 0;
            Vec3 p = cap ? c.add(h.scale(R.nextDouble() * 3)).add(0, 10 + R.nextDouble() * 4, 0)
                    : c.add(h.scale(R.nextDouble() * 2.5)).add(0, R.nextDouble() * 10, 0);
            Vec3 v = cap ? new Vec3(h.x * range(0.08f, 0.2f), range(0.02f, 0.08f), h.z * range(0.08f, 0.2f))
                    : new Vec3(h.x * 0.02, range(0.12f, 0.3f), h.z * 0.02);
            if (!nearCam(p, 4)) smoke(l, p, v, SMOKE, range(4f, 7f), 90 + R.nextInt(60), 0.6f);
        }
        ClientTasks.during(160, t -> {
            float cool = 1f - t / 160f;
            if (R.nextFloat() < 0.3f + cool) {
                Vec3 h = randomHorizontal();
                double r = Math.sqrt(R.nextDouble()) * radius;
                glow(l, c.add(h.x * r, 0.2, h.z * r), new Vec3(0, range(0.04f, 0.14f), 0), STAR_WHITE, STAR_DEEP, range(0.15f, 0.4f), 20 + R.nextInt(14), 0.9f);
            }
            if (t % 3 == 0) {
                Vec3 h = randomHorizontal();
                smoke(l, c.add(h.scale(R.nextDouble() * radius)).add(0, 0.5, 0), new Vec3(0, 0.08, 0), SMOKE, range(1.5f, 3f), 60, 0.4f * cool + 0.1f);
            }
            if (t % 6 == 0) l.addParticle(ParticleTypes.LAVA, c.x + range(-3, 3), c.y + 0.2, c.z + range(-3, 3), 0, 0, 0);
        });
    }

    // ================================================================== EVENT HORIZON

    public static void horizonOpen(ClientLevel l, int id, Vec3 c, int life, double groundY) {
        Hole h = new Hole(c, groundY, life);
        HOLES.put(id, h);
        Vec3 ground = new Vec3(c.x, groundY, c.z);
        SHELLS.add(new Shell(c, RING, false, 1f, 18f, 12, Easing.EXPO_OUT, 0.9f, 0.75f, 0.55f, 1f));
        SHELLS.add(new Shell(c, FLARE, false, 3f, 16f, 10, Easing.EXPO_OUT, 0.9f, 0.85f, 0.7f, 1f));
        for (int i = 0; i < 40; i++) {
            spark(l, c, randomUnit().scale(range(0.6f, 1.4f)), VOID_WHITE, VOID_VIOLET, 1f, 0.1f, 10 + R.nextInt(8), 0f);
        }
        // Sigil burned under the singularity for its whole life.
        Decals.add(Decals.RUNE, ground, life + 30, 0, (d, t, age) -> {
            float g = Easing.BACK_OUT.ease(Math.min(1f, age / 20f), 0, 1, 1);
            d.radius = 15f * g;
            d.rot = 0.02f * age + 0.00012f * age * age;
            float out = age > life ? Math.max(0f, 1f - (age - life) / 20f) : 1f;
            d.alpha = (0.45f + 0.15f * Mth.sin(age * 0.3f)) * out;
            d.color(0.6f, 0.35f, 1f);
        });
        Decals.add(Decals.GLOW, ground, life + 30, 0, (d, t, age) -> {
            d.radius = 18f;
            d.alpha = 0.35f * Math.min(1f, age / 20f) * (age > life ? Math.max(0f, 1f - (age - life) / 20f) : 1f);
            d.color(0.55f, 0.22f, 1f);
        });
        punchNear(c, 40, 0.15f);
    }

    public static void horizonRip(ClientLevel l, double[] d) {
        Hole h = HOLES.get((int) d[0]);
        if (h == null) return;
        int n = (int) d[1];
        for (int i = 0; i < n && 2 + i * 4 + 3 < d.length; i++) {
            int o = 2 + i * 4;
            BlockState s = Block.stateById((int) d[o + 3]);
            double bx = d[o] + 0.5, by = d[o + 1] + 0.5, bz = d[o + 2] + 0.5;
            Vec3 at = new Vec3(bx, by, bz);
            if (i % 2 == 0) {
                for (int k = 0; k < 3; k++) {
                    l.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, s), bx + range(-0.5f, 0.5f), by + 0.5, bz + range(-0.5f, 0.5f), 0, 0.3, 0);
                }
                if (!nearCam(at, 3)) smoke(l, at, new Vec3(0, 0.12, 0), SMOKE, range(1.2f, 2.2f), 30, 0.35f);
            }
            if (TORN.size() >= MAX_TORN || s.getRenderShape() != RenderShape.MODEL) continue;
            double dx = bx - h.c.x, dz = bz - h.c.z;
            TORN.add(new Torn(h, s, Math.sqrt(dx * dx + dz * dz), Math.atan2(dz, dx), by - h.c.y));
        }
    }

    public static void horizonCollapse(ClientLevel l, int id, Vec3 c, int implode, float novaR, double groundY) {
        Hole h = HOLES.get(id);
        if (h != null) { h.collapse = 0; h.implode = implode; }
        punchNear(c, 50, 0.12f);
        ClientTasks.during(implode, t -> {
            // Everything nearby rushes in.
            for (int i = 0; i < 10; i++) {
                Vec3 dir = randomUnit();
                double dist = range(8f, 22f);
                spark(l, c.add(dir.scale(dist)), dir.scale(-dist / 8.0), VOID_WHITE, VOID_VIOLET, 1.6f, 0.1f, 8, 0f);
            }
            if (t % 3 == 0) Bolts.add(c, c.add(randomUnit().scale(range(5f, 10f))), 0.8f, 5);
        });
        ClientTasks.after(l, implode, () -> nova(l, c, novaR, groundY));
    }

    private static void nova(ClientLevel l, Vec3 c, float radius, double groundY) {
        Vec3 ground = new Vec3(c.x, groundY, c.z);
        // Light: white-hot core shell, golden blast shell, violet afterglow shell, a flare and two rings.
        SHELLS.add(new Shell(c, WHITE, true, 0.5f, radius * 0.7f, 12, Easing.EXPO_OUT, 1f, 1f, 0.97f, 0.9f));
        SHELLS.add(new Shell(c, WHITE, true, 1f, radius * 1.15f, 26, Easing.CIRC_OUT, 0.6f, 1f, 0.6f, 0.16f));
        SHELLS.add(new Shell(c, WHITE, true, 2f, radius * 1.6f, 40, Easing.QUAD_OUT, 0.3f, 0.55f, 0.25f, 1f));
        SHELLS.add(new Shell(c, FLARE, false, 10f, 90f, 18, Easing.EXPO_OUT, 1f, 1f, 0.95f, 0.85f));
        SHELLS.add(new Shell(c, RING, false, 2f, radius * 2.2f, 26, Easing.EXPO_OUT, 1f, 1f, 0.75f, 0.4f));
        SHELLS.add(new Shell(c, RING, false, 2f, radius * 1.5f, 34, Easing.CIRC_OUT, 0.7f, 0.6f, 0.35f, 1f));
        punchNear(c, 90, 0.4f);

        float maxR = radius * 2.6f;
        // A flat ring in mid-air at the core (the equatorial blast wave) and more along the ground.
        Decals.add(Decals.RING, c, 24, 0, (d, t, a) -> {
            d.radius = 1f + Easing.EXPO_OUT.ease(t, 0, 1, 1) * maxR;
            d.alpha = 1f - Easing.QUAD_IN.ease(t, 0, 1, 1);
            d.color(1f, 0.85f, 0.6f);
        });
        Decals.add(Decals.RING, ground, 26, 3, (d, t, a) -> {
            d.radius = 1f + Easing.EXPO_OUT.ease(t, 0, 1, 1) * maxR;
            d.alpha = 1f - t;
            d.color(1f, 0.5f, 0.15f);
        });
        Decals.add(Decals.RING, ground, 34, 8, (d, t, a) -> {
            d.radius = 1f + Easing.CIRC_OUT.ease(t, 0, 1, 1) * maxR * 0.7f;
            d.alpha = 0.8f * (1f - t);
            d.color(0.6f, 0.3f, 1f);
        });
        Decals.add(Decals.GLOW, ground, 260, 0, (d, t, age) -> {
            d.radius = 16f;
            float cool = 1f - Easing.QUAD_IN.ease(t, 0, 1, 1);
            d.alpha = (0.95f + 0.15f * Mth.sin(age * 0.25f)) * cool;
            d.color(1f, 0.3f + 0.2f * cool, 0.06f);
        });

        Debris.ripple(l, ground, radius * 1.2, 1.3f);
        Debris.burst(l, ground, 80, 1.7, 12, null);
        Debris.burst(l, ground, 16, 1.5, 10, Blocks.MAGMA_BLOCK.defaultBlockState());
        Debris.burst(l, ground, 12, 1.4, 10, Blocks.OBSIDIAN.defaultBlockState());
        Debris.burst(l, ground, 12, 1.4, 10, Blocks.CRYING_OBSIDIAN.defaultBlockState());

        for (int i = 0; i < 320; i++) {
            Vec3 dir = randomUnit();
            spark(l, c, dir.scale(range(1.0f, 3.2f)), VOID_WHITE, i % 3 == 0 ? VOID_VIOLET : VOID_GOLD, 2f, 0.16f, 20 + R.nextInt(25), 0.2f);
        }
        for (int i = 0; i < 50; i++) {
            Vec3 dir = randomUnit();
            glow(l, c.add(dir.scale(2)), dir.scale(range(0.3f, 0.9f)), VOID_WHITE, i % 2 == 0 ? VOID_GOLD : VOID_VIOLET, range(3f, 6f), 18 + R.nextInt(14), 0.85f);
        }
        for (int i = 0; i < 8; i++) Bolts.add(c, c.add(randomUnit().scale(range(10f, 20f))), 1f, 8);
        // Ground-level dust wall rolling outward, plus a rising column.
        for (int i = 0; i < 140; i++) {
            Vec3 h = randomHorizontal();
            boolean wall = i % 2 == 0;
            Vec3 p = wall ? ground.add(h.scale(range(4f, 10f))).add(0, 0.8, 0) : ground.add(h.scale(R.nextDouble() * 5)).add(0, R.nextDouble() * 16, 0);
            Vec3 v = wall ? new Vec3(h.x * range(0.35f, 0.7f), range(0.02f, 0.1f), h.z * range(0.35f, 0.7f)) : new Vec3(h.x * 0.04, range(0.1f, 0.3f), h.z * 0.04);
            if (!nearCam(p, 4)) smoke(l, p, v, SMOKE, range(4f, 8f), 90 + R.nextInt(70), 0.6f);
        }
        ClientTasks.during(200, t -> {
            float cool = 1f - t / 200f;
            if (R.nextFloat() < 0.5f + cool) {
                Vec3 h = randomHorizontal();
                double r = Math.sqrt(R.nextDouble()) * 14;
                glow(l, ground.add(h.x * r, 0.3, h.z * r), new Vec3(0, range(0.05f, 0.18f), 0), VOID_WHITE, STAR_DEEP, range(0.2f, 0.5f), 22 + R.nextInt(14), 0.9f);
            }
            // Burning debris raining back down.
            if (t < 60 && t % 2 == 0) {
                Vec3 h = randomHorizontal();
                spark(l, ground.add(h.scale(range(4f, 30f))).add(0, range(15f, 30f), 0), new Vec3(h.x * 0.1, -0.6, h.z * 0.1), STAR_WHITE, STAR_DEEP, 1.2f, 0.12f, 30, 0.5f);
            }
            if (t % 3 == 0) {
                Vec3 h = randomHorizontal();
                smoke(l, ground.add(h.scale(R.nextDouble() * 14)).add(0, 0.5, 0), new Vec3(0, 0.1, 0), SMOKE, range(2f, 4f), 70, 0.4f * cool + 0.1f);
            }
        });
    }

    private static void holeParticles(Level l, Hole h) {
        float g = h.grow(0);
        float rad = h.radius(0);
        // Infalling streaks, concentrated toward the disk plane, with a swirl.
        for (int i = 0; i < 4 + (int) (6 * g); i++) {
            Vec3 dir = randomUnit();
            dir = new Vec3(dir.x, dir.y * 0.35, dir.z).normalize();
            double dist = range(7f, 17f) * (0.5 + 0.5 * g);
            Vec3 p = h.c.add(dir.scale(dist));
            Vec3 in = dir.scale(-1);
            Vec3 swirl = new Vec3(-dir.z, 0, dir.x);
            double speed = range(0.35f, 0.7f);
            Vec3 v = in.scale(speed).add(swirl.scale(speed * 0.7));
            int life = (int) Mth.clamp((dist - rad) / speed, 4, 40);
            spark(l, p, v, VOID_WHITE, i % 3 == 0 ? VOID_VIOLET : VOID_GOLD, 1.3f, 0.08f, life, 0f);
        }
        if (h.age % 2 == 0) {
            Vec3 dir = randomUnit();
            glow(l, h.c.add(dir.scale(rad * 2.2)), dir.scale(-0.12), VOID_VIOLET, VOID_DEEP, range(0.6f, 1.2f), 10, 0.6f);
        }
        if (h.age % 7 == 0 && g > 0.5f) {
            Bolts.add(h.c.add(randomUnit().scale(rad)), h.c.add(randomUnit().scale(range(5f, 10f))), 0.55f, 6);
        }
        // Dust sucked off the ground under it.
        if (h.age % 2 == 0) {
            Vec3 hz = randomHorizontal();
            double r = range(5f, 15f) * g;
            Vec3 p = new Vec3(h.c.x + hz.x * r, h.groundY + 0.5, h.c.z + hz.z * r);
            Vec3 v = new Vec3(-hz.x * 0.25 - hz.z * 0.15, 0.25, -hz.z * 0.25 + hz.x * 0.15);
            if (!nearCam(p, 3)) smoke(l, p, v, SMOKE, range(2f, 3.5f), 35, 0.45f);
        }
        punchNear(h.c, 30, 0.04f + 0.04f * g);
    }

    // ================================================================== ticking

    static void tick(ClientLevel l) {
        for (Iterator<Beam> it = BEAMS.values().iterator(); it.hasNext(); ) {
            Beam b = it.next();
            b.age++;
            if (b.firing) {
                b.sinceUpdate++;
                if (b.fade < 0 && b.sinceUpdate > 4) b.fade = 0;
                if (b.fade >= 0 && ++b.fade > 14) it.remove();
            } else if (b.age > b.telegraph + 30) {
                it.remove(); // never fired (caster left range)
            }
        }
        for (Iterator<Hole> it = HOLES.values().iterator(); it.hasNext(); ) {
            Hole h = it.next();
            h.age++;
            if (h.collapse >= 0) {
                if (++h.collapse > h.implode) it.remove();
            } else {
                holeParticles(l, h);
                if (h.age > h.life + 60) it.remove(); // server never sent the collapse
            }
        }
        for (int i = TORN.size() - 1; i >= 0; i--) {
            Torn t = TORN.get(i);
            t.pr = t.r; t.ptheta = t.theta; t.py = t.y; t.prevAngle = t.angle;
            t.age++;
            t.angle += t.spin;
            if (t.age < 7) {
                t.y += 0.32; // wrenched upward first
                t.r *= 0.985;
            } else {
                t.r = t.r * 0.93 - 0.06;
                t.theta += 0.06 + 1.4 / (t.r + 1.5);
                t.y *= 0.9;
                t.spin *= 1.02f;
            }
            float rad = t.hole.radius(0);
            boolean gone = !HOLES.containsValue(t.hole);
            if (t.r < Math.max(0.6, rad * 0.75) || t.age > 120 || gone) {
                if (!gone) {
                    Vec3 p = polar(t.hole.c, t.r, t.theta, t.y);
                    glow(l, p, Vec3.ZERO, VOID_WHITE, VOID_VIOLET, 0.7f, 5, 0.8f);
                }
                TORN.remove(i);
            }
        }
        for (int i = SHELLS.size() - 1; i >= 0; i--) {
            if (++SHELLS.get(i).age > SHELLS.get(i).life) SHELLS.remove(i);
        }
    }

    // ================================================================== rendering

    /** Solid pass (camera-relative pose, untranslated): black hole cores and torn blocks. */
    static void renderSolid(PoseStack ps, MultiBufferSource.BufferSource buffers, float partial, Vec3 cam) {
        if (HOLES.isEmpty() && TORN.isEmpty()) return;
        if (!HOLES.isEmpty()) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entitySolid(WHITE));
            for (Hole h : HOLES.values()) {
                float r = h.radius(partial);
                if (r < 0.02f) continue;
                ps.pushPose();
                ps.translate(h.c.x - cam.x, h.c.y - cam.y, h.c.z - cam.z);
                blackSphere(vc, ps.last().pose(), ps.last().normal(), r);
                ps.popPose();
            }
            buffers.endBatch(RenderType.entitySolid(WHITE));
        }
        if (!TORN.isEmpty()) {
            Minecraft mc = Minecraft.getInstance();
            var dispatcher = mc.getBlockRenderer();
            for (Torn t : TORN) {
                double r = Mth.lerp(partial, t.pr, t.r), th = Mth.lerp(partial, t.ptheta, t.theta), y = Mth.lerp(partial, t.py, t.y);
                Vec3 p = polar(t.hole.c, r, th, y);
                float rad = t.hole.radius(partial);
                float s = (float) Mth.clamp((r - rad * 0.7) / (rad * 2.5 + 0.01), 0.12, 1.0);
                if (p.distanceToSqr(cam) < 1.2) continue;
                ps.pushPose();
                ps.translate(p.x - cam.x, p.y - cam.y, p.z - cam.z);
                ps.mulPose(Axis.of(t.axis).rotationDegrees(Mth.lerp(partial, t.prevAngle, t.angle)));
                ps.scale(s, s, s);
                ps.translate(-0.5, -0.5, -0.5);
                int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(p));
                // Lit by the accretion disk: never fully dark.
                light = Math.max(light & 0xFFFF, 0xB0) | (light & 0xFFFF0000);
                dispatcher.renderSingleBlock(t.state, ps, buffers, light, OverlayTexture.NO_OVERLAY);
                ps.popPose();
            }
            buffers.endBatch();
        }
    }

    /** Glow pass. {@code ps} is already translated by {@code -cam} (world coordinates). */
    static void renderGlow(PoseStack ps, MultiBufferSource.BufferSource buffers, float partial, Vec3 cam) {
        if (BEAMS.isEmpty() && HOLES.isEmpty() && SHELLS.isEmpty()) return;
        Matrix4f m = ps.last().pose();
        Quaternionf camRot = Minecraft.getInstance().gameRenderer.getMainCamera().rotation();

        // Lensing halos first: they darken what's behind the hole, then everything additive draws over them.
        if (!HOLES.isEmpty()) {
            RenderType dark = LodestoneRenderTypeRegistry.TRANSPARENT_TEXTURE.applyAndCache(RenderTypeToken.createCachedToken(GLOW));
            VertexConsumer vc = buffers.getBuffer(dark);
            for (Hole h : HOLES.values()) {
                float r = h.radius(partial);
                if (r < 0.02f) continue;
                billboard(vc, m, camRot, h.c, r * 3.2f, 0, 0, 0, 0, 0.92f);
            }
            buffers.endBatch(dark);
        }

        for (Beam b : BEAMS.values()) renderBeam(buffers, m, camRot, b, partial);
        for (Hole h : HOLES.values()) renderHole(buffers, m, camRot, h, partial);
        for (Shell s : SHELLS) renderShell(buffers, m, camRot, s, partial);
    }

    private static void renderBeam(MultiBufferSource.BufferSource buffers, Matrix4f m, Quaternionf camRot, Beam b, float partial) {
        Vec3 p = b.prev.lerp(b.cur, partial);
        float time = b.age + partial;
        double top = p.y + 420;
        float x = (float) p.x, z = (float) p.z, y0 = (float) p.y - 2f;

        if (!b.firing) {
            // Targeting phase: a thin, flickering guide laser and a star brightening overhead.
            float k = Mth.clamp(time / Math.max(1, b.telegraph), 0f, 1f);
            float flick = 0.6f + 0.4f * Mth.sin(time * 2.3f);
            VertexConsumer vc = additive(buffers, WHITE);
            cylinder(vc, m, x, y0, (float) top, z, 0.06f + 0.22f * k, 10, 1f, 0.75f, 0.4f, 0.8f * flick, 1, 1, 0);
            cylinder(vc, m, x, y0, (float) top, z, 0.3f + 0.6f * k, 12, 1f, 0.4f, 0.1f, 0.18f * flick, 1, 1, 0);
            buffers.endBatch(additiveType(WHITE));
            vc = additive(buffers, FLARE);
            billboard(vc, m, camRot, p.add(0, 160, 0), 6f + 26f * k, time * 0.01f, 1f, 0.8f, 0.5f, 0.9f);
            billboard(vc, m, camRot, p.add(0, 0.4, 0), 1.5f + 3f * k, -time * 0.03f, 1f, 0.6f, 0.2f, 0.8f);
            buffers.endBatch(additiveType(FLARE));
            return;
        }

        float in = Easing.EXPO_OUT.ease(Mth.clamp(time / 5f, 0f, 1f), 0, 1, 1);
        float out = b.fade < 0 ? 1f : Mth.clamp(1f - (b.fade + partial) / 14f, 0f, 1f);
        // The collapse narrows the column to a thread before it vanishes.
        float width = in * (b.fade < 0 ? 1f : Easing.QUAD_IN.ease(out, 0, 1, 1));
        float a = Math.min(in, out);
        float pulse = 1f + 0.08f * Mth.sin(time * 1.7f) + 0.05f * Mth.sin(time * 4.3f);
        if (a <= 0.01f) return;

        VertexConsumer vc = additive(buffers, WHITE);
        cylinder(vc, m, x, y0, (float) top, z, 0.85f * width * pulse, 16, 1f, 0.98f, 0.92f, a, 1, 1, 0);
        buffers.endBatch(additiveType(WHITE));

        vc = additive(buffers, FLOW);
        float scroll = time * 0.09f;
        cylinder(vc, m, x, y0, (float) top, z, 1.7f * width * pulse, 18, 1f, 0.82f, 0.48f, 0.85f * a, 2, 0.06f, scroll);
        cylinder(vc, m, x, y0, (float) top, z, 2.9f * width, 20, 1f, 0.5f, 0.12f, 0.55f * a, 3, 0.04f, scroll * 0.7f);
        cylinder(vc, m, x, y0, (float) top, z, 4.6f * width, 22, 1f, 0.3f, 0.05f, 0.24f * a, 4, 0.025f, scroll * 0.45f);
        cylinder(vc, m, x, y0, (float) top, z, 7.0f * width, 24, 0.9f, 0.2f, 0.04f, 0.08f * a, 4, 0.015f, scroll * 0.3f);
        // Two counter-wound helix ribbons coiling down the lower column.
        helix(vc, m, p, 3.6f * width, 46f, 3.2f, time * 0.25f, 1f, 0.7f, 0.3f, 0.7f * a, scroll);
        helix(vc, m, p, 4.4f * width, 30f, -2.4f, -time * 0.18f, 1f, 0.45f, 0.1f, 0.45f * a, scroll);
        buffers.endBatch(additiveType(FLOW));

        // Ground contact: a reticle and a molten pool that travel with the beam, plus pulsing heat rings.
        vc = additive(buffers, HEX);
        flat(vc, m, p.add(0, 0.08, 0), 10.5f * Math.max(width, 0.3f), time * 0.02f, 1f, 0.55f, 0.15f, 0.55f * a);
        buffers.endBatch(additiveType(HEX));
        vc = additive(buffers, GLOW);
        flat(vc, m, p.add(0, 0.06, 0), 9f * width, 0, 1f, 0.45f, 0.08f, 0.9f * a);
        flat(vc, m, p.add(0, 0.07, 0), 4.5f * width, 0, 1f, 0.9f, 0.6f, 0.8f * a);
        buffers.endBatch(additiveType(GLOW));
        vc = additive(buffers, RING);
        for (int i = 0; i < 3; i++) {
            float ph = ((time + i * 6f) % 18f) / 18f;
            flat(vc, m, p.add(0, 0.1, 0), (3f + 9f * Easing.CIRC_OUT.ease(ph, 0, 1, 1)) * width, 0, 1f, 0.6f, 0.2f, 0.7f * (1f - ph) * a);
        }
        buffers.endBatch(additiveType(RING));
        vc = additive(buffers, FLARE);
        billboard(vc, m, camRot, p.add(0, 1.2, 0), (9f + 1.5f * Mth.sin(time * 1.3f)) * width, time * 0.02f, 1f, 0.85f, 0.6f, a);
        billboard(vc, m, camRot, p.add(0, 1.2, 0), 18f * width, -time * 0.01f, 1f, 0.4f, 0.08f, 0.45f * a);
        // The "star" the lance falls from.
        billboard(vc, m, camRot, p.add(0, 160, 0), 40f * width, time * 0.01f, 1f, 0.85f, 0.6f, a);
        buffers.endBatch(additiveType(FLARE));
    }

    private static void renderHole(MultiBufferSource.BufferSource buffers, Matrix4f m, Quaternionf camRot, Hole h, float partial) {
        float r = h.radius(partial);
        float g = h.grow(partial);
        float k = h.collapsing(partial);
        float time = h.age + partial;
        if (g <= 0.01f) return;
        // During the implosion the disk spins up, flattens and overloads.
        float spin = time * (0.09f + k * 0.5f);
        float diskR = 2.6f * g * (5.2f - 3.6f * k * k);
        float hot = 1f + 1.2f * k;
        // The disk's plane is tilted toward the viewer for the classic look, precessing slowly.
        float tilt = 0.32f, prec = time * 0.004f;
        Vector3f n = new Vector3f(0, 1, 0).rotateX(tilt).rotateY(prec);

        VertexConsumer vc = additive(buffers, DISK);
        disk(vc, m, h.c, n, diskR * 1.35f, -spin * 0.5f, 0.55f, 0.28f, 1f, 0.35f * g);
        disk(vc, m, h.c, n, diskR, spin, 1f, 0.55f * hot, 0.18f * hot, 0.95f * g);
        disk(vc, m, h.c, n, diskR * 0.62f, spin * 1.7f, 1f, 0.85f, 0.6f, 0.8f * g);
        // Einstein ring: the far side of the disk, lensed over and under the sphere.
        billboard(vc, m, camRot, h.c, r * 2.35f, spin * 0.8f, 1f, 0.7f * hot, 0.35f * hot, 0.6f * g);
        buffers.endBatch(additiveType(DISK));

        vc = additive(buffers, RING);
        float ringR = Math.max(r, 0.05f) * 1.28f / 0.86f;
        billboard(vc, m, camRot, h.c, ringR, 0, 1f, 0.95f, 0.85f, 0.95f * g);
        billboard(vc, m, camRot, h.c, ringR * 1.25f, 0, 0.7f, 0.45f, 1f, 0.5f * g);
        buffers.endBatch(additiveType(RING));

        if (k > 0) {
            vc = additive(buffers, FLARE);
            billboard(vc, m, camRot, h.c, 4f + 40f * k * k, time * 0.05f, 1f, 0.95f, 0.9f, k);
            buffers.endBatch(additiveType(FLARE));
        }
    }

    private static void renderShell(MultiBufferSource.BufferSource buffers, Matrix4f m, Quaternionf camRot, Shell s, float partial) {
        float t = Mth.clamp((s.age + partial) / s.life, 0f, 1f);
        float rad = s.from + (s.to - s.from) * s.ease.ease(t, 0, 1, 1);
        float a = s.alpha * (1f - Easing.QUAD_IN.ease(t, 0, 1, 1));
        if (a <= 0.005f) return;
        VertexConsumer vc = additive(buffers, s.tex);
        if (s.sphere) {
            sphere(vc, m, s.c, rad, 18, 12, s.r, s.g, s.b, a);
        } else {
            billboard(vc, m, camRot, s.c, rad, t * 0.6f, s.r, s.g, s.b, a);
        }
        buffers.endBatch(additiveType(s.tex));
    }

    // ================================================================== geometry

    private static RenderType additiveType(ResourceLocation tex) {
        return LodestoneRenderTypeRegistry.ADDITIVE_TEXTURE.applyAndCache(RenderTypeToken.createCachedToken(tex));
    }

    /** Always fetch the consumer right before drawing: switching render types flushes the shared buffer. */
    private static VertexConsumer additive(MultiBufferSource.BufferSource buffers, ResourceLocation tex) {
        return buffers.getBuffer(additiveType(tex));
    }

    /** POSITION_COLOR_TEX_LIGHTMAP vertex (Lodestone's additive/transparent texture types). */
    private static void v(VertexConsumer vc, Matrix4f m, float x, float y, float z, float r, float g, float b, float a, float u, float vv) {
        vc.vertex(m, x, y, z).color(r, g, b, a).uv(u, vv).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }

    /**
     * Outward-facing open cylinder. {@code uRep} wraps the texture around it; {@code vScale} is texture repeats per
     * block of height and {@code vOff} scrolls it (downward as it grows).
     */
    private static void cylinder(VertexConsumer vc, Matrix4f m, float x, float y0, float y1, float z, float radius, int segs,
                                 float r, float g, float b, float a, float uRep, float vScale, float vOff) {
        float v0 = vOff, v1 = vOff + (y1 - y0) * vScale;
        for (int i = 0; i < segs; i++) {
            float a0 = Mth.TWO_PI * i / segs, a1 = Mth.TWO_PI * (i + 1) / segs;
            float x0 = x + Mth.cos(a0) * radius, z0 = z + Mth.sin(a0) * radius;
            float x1 = x + Mth.cos(a1) * radius, z1 = z + Mth.sin(a1) * radius;
            float u0 = uRep * i / segs, u1 = uRep * (i + 1) / segs;
            v(vc, m, x0, y0, z0, r, g, b, a, u0, v1);
            v(vc, m, x0, y1, z0, r, g, b, a, u0, v0);
            v(vc, m, x1, y1, z1, r, g, b, a, u1, v0);
            v(vc, m, x1, y0, z1, r, g, b, a, u1, v1);
        }
    }

    /** A ribbon coiling around a vertical axis from the ground up to {@code height}, fading out as it rises. */
    private static void helix(VertexConsumer vc, Matrix4f m, Vec3 base, float radius, float height, float turns, float phase,
                              float r, float g, float b, float a, float scroll) {
        int steps = 64;
        float w = 0.9f;
        for (int i = 0; i < steps; i++) {
            float t0 = i / (float) steps, t1 = (i + 1) / (float) steps;
            float ang0 = phase + t0 * turns * Mth.TWO_PI, ang1 = phase + t1 * turns * Mth.TWO_PI;
            float rr0 = radius * (1f - 0.5f * t0), rr1 = radius * (1f - 0.5f * t1);
            float x0 = (float) base.x + Mth.cos(ang0) * rr0, z0 = (float) base.z + Mth.sin(ang0) * rr0, y0 = (float) base.y + t0 * height;
            float x1 = (float) base.x + Mth.cos(ang1) * rr1, z1 = (float) base.z + Mth.sin(ang1) * rr1, y1 = (float) base.y + t1 * height;
            float a0 = a * (1f - t0), a1 = a * (1f - t1);
            // Both windings: the ribbon is seen from inside and outside as it wraps.
            v(vc, m, x0, y0 - w, z0, r, g, b, a0, 0, scroll + t0 * 4);
            v(vc, m, x0, y0 + w, z0, r, g, b, a0, 1, scroll + t0 * 4);
            v(vc, m, x1, y1 + w, z1, r, g, b, a1, 1, scroll + t1 * 4);
            v(vc, m, x1, y1 - w, z1, r, g, b, a1, 0, scroll + t1 * 4);
            v(vc, m, x1, y1 - w, z1, r, g, b, a1, 0, scroll + t1 * 4);
            v(vc, m, x1, y1 + w, z1, r, g, b, a1, 1, scroll + t1 * 4);
            v(vc, m, x0, y0 + w, z0, r, g, b, a0, 1, scroll + t0 * 4);
            v(vc, m, x0, y0 - w, z0, r, g, b, a0, 0, scroll + t0 * 4);
        }
    }

    /** Upward-facing square centred on {@code c}. */
    private static void flat(VertexConsumer vc, Matrix4f m, Vec3 c, float s, float rot, float r, float g, float b, float a) {
        float cs = Mth.cos(rot) * s, sn = Mth.sin(rot) * s;
        float x = (float) c.x, y = (float) c.y, z = (float) c.z;
        // Corners (-1,-1), (-1,1), (1,1), (1,-1) rotated about Y: counter-clockwise from above.
        v(vc, m, x - cs + sn, y, z - sn - cs, r, g, b, a, 0, 0);
        v(vc, m, x - cs - sn, y, z - sn + cs, r, g, b, a, 0, 1);
        v(vc, m, x + cs - sn, y, z + sn + cs, r, g, b, a, 1, 1);
        v(vc, m, x + cs + sn, y, z + sn - cs, r, g, b, a, 1, 0);
    }

    /** Double-sided square in the plane with normal {@code n}, spun by {@code rot}. */
    private static void disk(VertexConsumer vc, Matrix4f m, Vec3 c, Vector3f n, float s, float rot, float r, float g, float b, float a) {
        Vector3f any = Math.abs(n.y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
        Vector3f e1 = new Vector3f(n).cross(any).normalize();
        Vector3f e2 = new Vector3f(n).cross(e1).normalize();
        Vector3f p1 = new Vector3f(e1).mul(Mth.cos(rot)).add(new Vector3f(e2).mul(Mth.sin(rot))).mul(s);
        Vector3f p2 = new Vector3f(e2).mul(Mth.cos(rot)).sub(new Vector3f(e1).mul(Mth.sin(rot))).mul(s);
        float x = (float) c.x, y = (float) c.y, z = (float) c.z;
        float[][] q = {
                {x - p1.x - p2.x, y - p1.y - p2.y, z - p1.z - p2.z, 0, 0},
                {x - p1.x + p2.x, y - p1.y + p2.y, z - p1.z + p2.z, 0, 1},
                {x + p1.x + p2.x, y + p1.y + p2.y, z + p1.z + p2.z, 1, 1},
                {x + p1.x - p2.x, y + p1.y - p2.y, z + p1.z - p2.z, 1, 0}};
        for (int i = 0; i < 4; i++) v(vc, m, q[i][0], q[i][1], q[i][2], r, g, b, a, q[i][3], q[i][4]);
        for (int i = 3; i >= 0; i--) v(vc, m, q[i][0], q[i][1], q[i][2], r, g, b, a, q[i][3], q[i][4]);
    }

    /** Camera-facing square of half-size {@code s}, rolled by {@code roll}. */
    private static void billboard(VertexConsumer vc, Matrix4f m, Quaternionf camRot, Vec3 c, float s, float roll,
                                  float r, float g, float b, float a) {
        float[][] corners = {{-1, -1, 1, 1}, {-1, 1, 1, 0}, {1, 1, 0, 0}, {1, -1, 0, 1}};
        float cr = Mth.cos(roll), sr = Mth.sin(roll);
        for (float[] k : corners) {
            Vector3f p = new Vector3f(k[0] * cr - k[1] * sr, k[0] * sr + k[1] * cr, 0).rotate(camRot).mul(s);
            v(vc, m, (float) c.x + p.x, (float) c.y + p.y, (float) c.z + p.z, r, g, b, a, k[2], k[3]);
        }
    }

    /** Double-sided lat/long sphere (visible from inside too, for shells that sweep past the camera). */
    private static void sphere(VertexConsumer vc, Matrix4f m, Vec3 c, float rad, int lon, int lat, float r, float g, float b, float a) {
        for (int i = 0; i < lat; i++) {
            float t0 = -Mth.HALF_PI + Mth.PI * i / lat, t1 = -Mth.HALF_PI + Mth.PI * (i + 1) / lat;
            for (int j = 0; j < lon; j++) {
                float p0 = Mth.TWO_PI * j / lon, p1 = Mth.TWO_PI * (j + 1) / lon;
                float[][] q = {sp(c, rad, t0, p0), sp(c, rad, t1, p0), sp(c, rad, t1, p1), sp(c, rad, t0, p1)};
                float[][] uv = {{0, 1}, {0, 0}, {1, 0}, {1, 1}};
                for (int k = 0; k < 4; k++) v(vc, m, q[k][0], q[k][1], q[k][2], r, g, b, a, uv[k][0], uv[k][1]);
                for (int k = 3; k >= 0; k--) v(vc, m, q[k][0], q[k][1], q[k][2], r, g, b, a, uv[k][0], uv[k][1]);
            }
        }
    }

    private static float[] sp(Vec3 c, float rad, float theta, float phi) {
        float ct = Mth.cos(theta);
        return new float[]{(float) c.x + rad * ct * Mth.cos(phi), (float) c.y + rad * Mth.sin(theta), (float) c.z + rad * ct * Mth.sin(phi)};
    }

    /** Pitch-black, outward-facing sphere in the entity format (for depth: it hides the disk behind it). */
    private static void blackSphere(VertexConsumer vc, Matrix4f m, Matrix3f nm, float rad) {
        int lon = 20, lat = 14;
        for (int i = 0; i < lat; i++) {
            float t0 = -Mth.HALF_PI + Mth.PI * i / lat, t1 = -Mth.HALF_PI + Mth.PI * (i + 1) / lat;
            for (int j = 0; j < lon; j++) {
                float p0 = Mth.TWO_PI * j / lon, p1 = Mth.TWO_PI * (j + 1) / lon;
                float[][] pts = {{t0, p0}, {t1, p0}, {t1, p1}, {t0, p1}};
                for (float[] tp : pts) {
                    float ct = Mth.cos(tp[0]);
                    float nx = ct * Mth.cos(tp[1]), ny = Mth.sin(tp[0]), nz = ct * Mth.sin(tp[1]);
                    vc.vertex(m, nx * rad, ny * rad, nz * rad).color(0, 0, 0, 255).uv(0.5f, 0.5f)
                            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(nm, nx, ny, nz).endVertex();
                }
            }
        }
    }

    // ================================================================== helpers

    private static Vec3 polar(Vec3 c, double r, double theta, double y) {
        return new Vec3(c.x + Math.cos(theta) * r, c.y + y, c.z + Math.sin(theta) * r);
    }

    private static boolean nearCam(Vec3 p, double r) {
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        return cam.isInitialized() && cam.getPosition().distanceToSqr(p) < r * r;
    }

    private static void punchNear(Vec3 c, double range, float amount) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        float f = amount * (float) Mth.clamp(1 - player.position().distanceTo(c) / range, 0, 1);
        ClientState.fovPunch = Math.max(ClientState.fovPunch, f);
    }

    private static ResourceLocation tex(String name) {
        return new ResourceLocation(PinnacleOfPower.MODID, "textures/fx/" + name + ".png");
    }

    static void dispel(int id, boolean horizon) {
        if (horizon) HOLES.remove(id);
        else BEAMS.remove(id);
    }

    static void clear() { BEAMS.clear(); HOLES.clear(); TORN.clear(); SHELLS.clear(); }

    private Cataclysm() {}
}
