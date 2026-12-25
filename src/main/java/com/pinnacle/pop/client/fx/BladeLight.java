package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.model.data.ModelData;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Coloured light from blades and clashes. Nearby block faces are drawn again with their own texture, added on top
 * and scaled by the light that reaches them, so snow glows, stone keeps its joints and two blades mix.
 * No light blocks are placed and the world's light is never changed. {@link LitBuffers} lights bodies with the same lamps.
 */
public final class BladeLight {
    private static final float REACH = 5.6f, FLASH_REACH = 8;
    private static final int MOST = 8, FLASH_LIFE = 7;

    /** A glowing line. A flash is a line with no length. */
    static final class Lamp {
        double ax, ay, az, bx, by, bz;
        float r, g, b, reach;
        boolean flash;
        private int bit = -1;
        private long cell;

        void set(Vec3 from, Vec3 to, int rgb, float power, float reach) {
            ax = from.x; ay = from.y; az = from.z;
            bx = to.x; by = to.y; bz = to.z;
            // A pool of light is deeper in colour than the hot blade that throws it.
            r = deep(rgb >> 16 & 255) * power;
            g = deep(rgb >> 8 & 255) * power;
            b = deep(rgb & 255) * power;
            this.reach = reach;
        }

        private static float deep(int channel) {
            float c = channel / 255f;
            return flat ? c : c * (float) Math.sqrt(c) * .94f + .02f;
        }
        private static boolean flat;

        double distanceSqr(double x, double y, double z) {
            double ux = bx - ax, uy = by - ay, uz = bz - az, vx = x - ax, vy = y - ay, vz = z - az;
            double t = Mth.clamp((ux * vx + uy * vy + uz * vz) / (ux * ux + uy * uy + uz * uz + 1e-6), 0, 1);
            vx -= ux * t; vy -= uy * t; vz -= uz * t;
            return vx * vx + vy * vy + vz * vz;
        }
    }

    /** How much of a lamp reaches a surface. The offset runs from the surface to the nearest point on the lamp. */
    static float falloff(double dx, double dy, double dz, float nx, float ny, float nz, float reach) {
        double d2 = dx * dx + dy * dy + dz * dz;
        float q = 1 - (float) d2 / (reach * reach);
        if (q <= 0) return 0;
        float facing = (float) ((dx * nx + dy * ny + dz * nz) / Math.sqrt(d2 + 1e-5));
        if (facing <= -.35f) return 0;
        return q * q * (facing + .35f) / 1.35f / (.62f + .17f * (float) d2);
    }

    private static final class Flash {
        final Lamp lamp = new Lamp();
        Vec3 at;
        int rgb, age;
        float power;
    }

    private static final List<Flash> flashes = new ArrayList<>();
    private static final List<Lamp> lamps = new ArrayList<>();
    private static Lamp[] bits = new Lamp[0];
    private static final Long2IntOpenHashMap surface = new Long2IntOpenHashMap();
    private static Lit[] shown = new Lit[0];
    private static final Long2ObjectOpenHashMap<Cell> cells = new Long2ObjectOpenHashMap<>();
    private static boolean dirty, moved, open;

    static List<Lamp> lamps() { return open ? lamps : List.of(); }

    /** White-hot burst where blades meet. Close repeats feed the same burst instead of piling up. */
    static void flash(Vec3 at, int rgb, float power) {
        var mc = Minecraft.getInstance();
        if (mc.options.hideLightningFlash().get()) power *= .3f;
        if (mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(at) > 32 * 32) return;
        Flash f = null;
        for (var old : flashes) if (old.at.distanceToSqr(at) < 2.5) f = old;
        if (f == null) {
            if (flashes.size() > 2) flashes.remove(0);
            flashes.add(f = new Flash());
            dirty = true;
        } else if (strength(f.age) * f.power > power) return;
        f.at = at;
        f.rgb = rgb;
        f.power = power;
        f.age = 0;
    }

    private static float strength(float age) {
        float t = Math.max(0, age) / 1.75f;
        return Math.max(0, 1 - age / FLASH_LIFE) / (1 + t * t * t);
    }

    static boolean flashing() { return !flashes.isEmpty(); }

    /** The burst itself, a smooth bloom that swells for a frame and collapses. */
    static void bursts(GlowBatch batch, float partial) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        for (var f : flashes) {
            float age = f.age + partial, glow = f.power * strength(age);
            // Close to the eye the bloom would hide the fight.
            float near = Mth.clamp((float) Math.sqrt(camera.distanceToSqr(f.at)) / 3.2f, .22f, 1);
            float size = (.55f + .75f * glow) * near;
            batch.halo(f.at, size * 1.9f, f.rgb, Math.min(.42f, .34f * glow));
            batch.halo(f.at, size * .85f, f.rgb, Math.min(.85f, .70f * glow));
            batch.halo(f.at, size * .42f, 0xFFFFFF, Math.min(1, glow));
        }
    }

    static void tick() {
        flashes.removeIf(f -> ++f.age >= FLASH_LIFE);
        for (var l : lamps) if (l.cell != cell(l)) moved = true;
        var level = Minecraft.getInstance().level;
        long now = level == null ? 0 : level.getGameTime();
        // A light that has crossed into another block spreads again every other tick. New ones never wait.
        if (now % 10 == 0 || moved && now % 2 == 0) dirty = true;
        if (cells.size() > 3000) cells.clear();
    }

    static void clear() {
        flashes.clear(); lamps.clear(); surface.clear(); cells.clear();
        bits = new Lamp[0];
        shown = new Lit[0];
        open = false;
    }

    private static long cell(Lamp l) {
        return BlockPos.asLong(Mth.floor(l.ax), Mth.floor(l.ay), Mth.floor(l.az)) * 31
                + BlockPos.asLong(Mth.floor(l.bx), Mth.floor(l.by), Mth.floor(l.bz));
    }

    /** Collect this frame's lamps before any body is drawn. */
    static void prepare(ClientLevel level, float partial, Vec3 camera) {
        lamps.clear();
        SaberFx.lamps(lamps, partial);
        for (var f : flashes) {
            Lamp.flat = true;
            f.lamp.flash = true;
            f.lamp.set(f.at, f.at, f.rgb, f.power * strength(f.age + partial), FLASH_REACH);
            Lamp.flat = false;
            lamps.add(f.lamp);
        }
        open = !lamps.isEmpty();
        if (!open) return;
        if (lamps.size() > MOST) {
            lamps.sort(Comparator.comparingDouble(l -> l.flash ? 0 : l.distanceSqr(camera.x, camera.y, camera.z)));
            lamps.subList(MOST, lamps.size()).clear();
        }
        float day = Mth.clamp((level.getSkyDarken(partial) - .2f) / .8f, 0, 1);
        for (var l : lamps) {
            // Blade light washes out under the sun and in bright rooms.
            var at = BlockPos.containing((l.ax + l.bx) / 2, (l.ay + l.by) / 2, (l.az + l.bz) / 2);
            float sky = level.getBrightness(LightLayer.SKY, at) / 15f * day, lit = level.getBrightness(LightLayer.BLOCK, at) / 15f;
            float shade = 1 - Math.max(.74f * sky, .38f * lit);
            l.r *= shade; l.g *= shade; l.b *= shade;
            if (l.bit < 0) dirty = true;
        }
        if (dirty || bits.length != lamps.size()) flood(level);
    }

    static float ease(Lamp l) { return l.flash ? 1.35f : 1; }

    // Spread out from each lamp through open air. A wall keeps its far side dark, and only faces the light can reach are kept.
    private static void flood(ClientLevel level) {
        dirty = moved = false;
        surface.clear();
        for (var l : bits) if (l != null) l.bit = -1;
        bits = lamps.toArray(new Lamp[0]);
        var pos = new BlockPos.MutableBlockPos();
        long now = level.getGameTime();
        var seen = new LongOpenHashSet(1500);
        var queue = new LongArrayFIFOQueue(512);
        for (int i = 0; i < bits.length; i++) {
            var l = bits[i];
            l.bit = i;
            l.cell = cell(l);
            seen.clear();
            for (int s = 0; s <= 2; s++) {
                long start = BlockPos.asLong(Mth.floor(Mth.lerp(s * .5, l.ax, l.bx)), Mth.floor(Mth.lerp(s * .5, l.ay, l.by)),
                        Mth.floor(Mth.lerp(s * .5, l.az, l.bz)));
                if (seen.add(start)) queue.enqueue(start);
            }
            double limit = (l.reach + .6) * (l.reach + .6);
            while (!queue.isEmpty()) {
                long at = queue.dequeueLong();
                pos.set(at);
                var state = level.getBlockState(pos);
                if (!state.isAir()) {
                    if (state.getRenderShape() == RenderShape.MODEL && build(level, pos, state, at, now))
                        surface.put(at, surface.get(at) | 1 << i);
                    if (state.isSolidRender(level, pos)) continue;
                }
                for (var side : Direction.values()) {
                    long next = BlockPos.offset(at, side);
                    if (l.distanceSqr(BlockPos.getX(next) + .5, BlockPos.getY(next) + .5, BlockPos.getZ(next) + .5) < limit && seen.add(next))
                        queue.enqueue(next);
                }
            }
        }
        shown = new Lit[surface.size()];
        int n = 0;
        for (var entry : surface.long2IntEntrySet()) {
            long at = entry.getLongKey();
            shown[n++] = new Lit(cells.get(at), BlockPos.getX(at), BlockPos.getY(at), BlockPos.getZ(at), entry.getIntValue());
        }
    }

    /** A block the light reaches, and which lamps reach it. */
    private record Lit(Cell cell, int x, int y, int z, int mask) {}

    private static boolean build(ClientLevel level, BlockPos pos, BlockState state, long at, long now) {
        var old = cells.get(at);
        if (old == null || old.state != state || now >= old.stale) cells.put(at, old = new Cell(level, pos.immutable(), state, now));
        return old.faces.length > 0;
    }

    private static final class Cell {
        final BlockState state;
        final long stale;
        final Face[] faces;

        Cell(ClientLevel level, BlockPos pos, BlockState state, long now) {
            this.state = state;
            stale = now + 30 + (pos.hashCode() & 15);
            var mc = Minecraft.getInstance();
            var model = mc.getBlockRenderer().getBlockModel(state);
            var manager = level.getModelDataManager();
            var stored = manager == null ? null : manager.getAt(pos);
            var data = model.getModelData(level, pos, state, stored == null ? ModelData.EMPTY : stored);
            var random = RandomSource.create();
            var found = new ArrayList<Face>();
            Vec3 nudge = state.getOffset(level, pos);
            for (int d = 0; d <= 6; d++) {
                var side = d == 6 ? null : Direction.from3DDataValue(d);
                if (side != null && !Block.shouldRenderFace(state, level, pos, side, pos.relative(side))) continue;
                random.setSeed(state.getSeed(pos));
                for (BakedQuad quad : model.getQuads(state, side, random, data, null)) {
                    int tint = quad.isTinted() ? mc.getBlockColors().getColor(state, level, pos, quad.getTintIndex()) : -1;
                    found.add(new Face(quad, tint, nudge));
                }
            }
            faces = found.toArray(new Face[0]);
        }
    }

    /** One model quad, cut in four when it is large enough for the falloff to show. */
    private static final class Face {
        final int n;
        final float[] x, y, z, u, v;
        final float nx, ny, nz, r, g, b;

        Face(BakedQuad quad, int tint, Vec3 nudge) {
            int[] raw = quad.getVertices();
            int stride = raw.length / 4;
            float[][] c = new float[4][5];
            for (int i = 0; i < 4; i++) {
                for (int k = 0; k < 3; k++) c[i][k] = Float.intBitsToFloat(raw[i * stride + k]);
                c[i][0] += (float) nudge.x; c[i][1] += (float) nudge.y; c[i][2] += (float) nudge.z;
                c[i][3] = Float.intBitsToFloat(raw[i * stride + 4]);
                c[i][4] = Float.intBitsToFloat(raw[i * stride + 5]);
            }
            float w = Math.abs(c[1][0] - c[0][0]) + Math.abs(c[1][1] - c[0][1]) + Math.abs(c[1][2] - c[0][2]);
            float h = Math.abs(c[2][0] - c[1][0]) + Math.abs(c[2][1] - c[1][1]) + Math.abs(c[2][2] - c[1][2]);
            n = Math.min(w, h) > .7f ? 3 : 2;
            x = new float[n * n]; y = new float[n * n]; z = new float[n * n]; u = new float[n * n]; v = new float[n * n];
            for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
                float s = i / (n - 1f), t = j / (n - 1f);
                float[] p = new float[5];
                for (int k = 0; k < 5; k++)
                    p[k] = Mth.lerp(t, Mth.lerp(s, c[0][k], c[1][k]), Mth.lerp(s, c[3][k], c[2][k]));
                int at = i * n + j;
                x[at] = p[0]; y[at] = p[1]; z[at] = p[2]; u[at] = p[3]; v[at] = p[4];
            }
            var normal = new Vec3(c[1][0] - c[0][0], c[1][1] - c[0][1], c[1][2] - c[0][2])
                    .cross(new Vec3(c[2][0] - c[0][0], c[2][1] - c[0][1], c[2][2] - c[0][2])).normalize();
            // Crossed plants catch light from every side.
            boolean slanted = Math.max(Math.abs(normal.x), Math.max(Math.abs(normal.y), Math.abs(normal.z))) < .95;
            nx = slanted ? 0 : (float) normal.x;
            ny = slanted ? 1 : (float) normal.y;
            nz = slanted ? 0 : (float) normal.z;
            r = (tint >> 16 & 255) / 255f; g = (tint >> 8 & 255) / 255f; b = (tint & 255) / 255f;
        }
    }

    private static final float[] red = new float[9], green = new float[9], blue = new float[9];

    static void draw(MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera) {
        if (!open) return;
        VertexConsumer out = null;
        for (var lit : shown) {
            int bx = lit.x, by = lit.y, bz = lit.z, mask = lit.mask;
            float ox = (float) (bx - camera.x), oy = (float) (by - camera.y), oz = (float) (bz - camera.z);
            // Nothing behind the camera. The matrix is right even when a staged shot has turned the view.
            if ((ox + .5f) * pose.m02() + (oy + .5f) * pose.m12() + (oz + .5f) * pose.m22() > 1) continue;
            for (var f : lit.cell.faces) {
                // Skip faces turned away from the camera.
                if (f.nx * (ox + f.x[0]) + f.ny * (oy + f.y[0]) + f.nz * (oz + f.z[0]) >= 0 && f.ny < .99f) continue;
                int near = 0, size = f.n * f.n;
                for (int k = 0; k < bits.length; k++) if ((mask & 1 << k) != 0) {
                    var l = bits[k];
                    double range = l.reach + .72;
                    if (l.distanceSqr(bx + (f.x[0] + f.x[size - 1]) * .5, by + (f.y[0] + f.y[size - 1]) * .5,
                            bz + (f.z[0] + f.z[size - 1]) * .5) < range * range) near |= 1 << k;
                }
                if (near == 0) continue;
                float most = 0;
                for (int i = 0; i < size; i++) {
                    float r = 0, g = 0, b = 0;
                    double px = bx + f.x[i], py = by + f.y[i], pz = bz + f.z[i];
                    for (int k = 0; k < bits.length; k++) {
                        if ((near & 1 << k) == 0) continue;
                        var l = bits[k];
                        double ux = l.bx - l.ax, uy = l.by - l.ay, uz = l.bz - l.az;
                        double t = Mth.clamp((ux * (px - l.ax) + uy * (py - l.ay) + uz * (pz - l.az)) / (ux * ux + uy * uy + uz * uz + 1e-6), 0, 1);
                        float power = falloff(l.ax + ux * t - px, l.ay + uy * t - py, l.az + uz * t - pz, f.nx, f.ny, f.nz, l.reach) * ease(l);
                        r += l.r * power; g += l.g * power; b += l.b * power;
                    }
                    red[i] = f.r * r; green[i] = f.g * g; blue[i] = f.b * b;
                    most = Math.max(most, Math.max(r, Math.max(g, b)));
                }
                if (most < .008f) continue;
                // Ease into full brightness so the ground keeps its texture under a flash.
                for (int i = 0; i < size; i++) {
                    float peak = Math.max(red[i], Math.max(green[i], blue[i]));
                    if (peak < .01f) continue;
                    float scale = 1.5f / (1 + 1.2f * peak);
                    red[i] *= scale; green[i] *= scale; blue[i] *= scale;
                }
                if (out == null) out = buffers.getBuffer(Layers.GROUND);
                for (int i = 0; i < f.n - 1; i++) for (int j = 0; j < f.n - 1; j++) {
                    int a = i * f.n + j;
                    vertex(out, pose, f, a, ox, oy, oz);
                    vertex(out, pose, f, a + f.n, ox, oy, oz);
                    vertex(out, pose, f, a + f.n + 1, ox, oy, oz);
                    vertex(out, pose, f, a + 1, ox, oy, oz);
                }
            }
        }
        if (out != null) buffers.endBatch(Layers.GROUND);
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, Face f, int i, float ox, float oy, float oz) {
        out.vertex(pose, ox + f.x[i], oy + f.y[i], oz + f.z[i])
                .color(Math.min(1, red[i]), Math.min(1, green[i]), Math.min(1, blue[i]), 1)
                .uv(f.u[i], f.v[i]).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0, 1, 0).endVertex();
    }

    static void done() { open = false; }

    /** Additive passes built on the emissive entity shader, so shader packs treat them like other glowing parts. */
    static final class Layers extends RenderType {
        private Layers() {
            super("blade_light", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, false, () -> {}, () -> {});
        }

        private static CompositeState.CompositeStateBuilder glow(ResourceLocation texture, boolean mips) {
            return CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                    .setTextureState(new TextureStateShard(texture, false, mips)).setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setOverlayState(OVERLAY).setWriteMaskState(COLOR_WRITE);
        }

        static final RenderType GROUND = create("pop_blade_ground", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 65536,
                false, false, glow(TextureAtlas.LOCATION_BLOCKS, true).setLayeringState(POLYGON_OFFSET_LAYERING).createCompositeState(false));
        static final RenderType FAN = create("pop_blade_fan", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 32768,
                false, false, glow(InstinctLight.WHITE, false).setCullState(NO_CULL).createCompositeState(false));
        // Drawn a second time over bodies. Equal depth keeps it off the holes in their skins.
        static final RenderType BODY = sheen("pop_blade_body", VertexFormat.Mode.QUADS);
        static final RenderType MESH = sheen("pop_blade_mesh", VertexFormat.Mode.TRIANGLES);

        private static RenderType sheen(String name, VertexFormat.Mode mode) {
            return create(name, DefaultVertexFormat.NEW_ENTITY, mode, 65536, false, false,
                    glow(InstinctLight.WHITE, false).setCullState(NO_CULL).setDepthTestState(EQUAL_DEPTH_TEST).createCompositeState(false));
        }
    }

    private BladeLight() {}
}
