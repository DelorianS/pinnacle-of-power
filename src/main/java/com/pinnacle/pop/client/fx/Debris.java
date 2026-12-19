package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Client-only block visuals that never touch the world:
 * <ul>
 *   <li><b>Ripple</b>: copies of the ground pop up and settle as a shockwave ring passes.</li>
 *   <li><b>Chunks</b>: small spinning pieces of the actual ground thrown into the air.</li>
 * </ul>
 */
public final class Debris {
    private static final int MAX = 700;
    private static final List<Piece> PIECES = new ArrayList<>();

    private static final class Piece {
        final BlockState state;
        final boolean ripple;
        double x, y, z, px, py, pz, vx, vy, vz, floorY;
        float amp, scale, angle, prevAngle, spin;
        float ax, ay, az;
        int age, life, delay;

        Piece(BlockState s, boolean ripple) { this.state = s; this.ripple = ripple; }
    }

    /** Raise a ring of ground blocks outward from {@code c} to {@code radius}. */
    public static void ripple(Level l, Vec3 c, double radius, float amp) {
        Set<BlockPos> seen = new HashSet<>();
        for (double r = 1.0; r <= radius; r += 0.9) {
            int n = Math.max(6, (int) (r * Math.PI * 2 * 1.1));
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / n;
                BlockPos ground = surface(l, c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r);
                if (ground == null || !seen.add(ground) || PIECES.size() >= MAX) continue;
                Piece p = new Piece(l.getBlockState(ground), true);
                p.x = ground.getX(); p.y = ground.getY(); p.z = ground.getZ();
                double dist = Math.sqrt(Math.pow(ground.getX() + 0.5 - c.x, 2) + Math.pow(ground.getZ() + 0.5 - c.z, 2));
                p.delay = (int) (dist * 1.1);
                p.life = 9;
                p.amp = (float) (amp * (1.0 - dist / (radius + 1) * 0.6) * Lode.range(0.8f, 1.15f));
                p.ax = Lode.range(-1, 1); p.az = Lode.range(-1, 1);
                p.spin = Lode.range(-6f, 6f); // tilt degrees at peak
                PIECES.add(p);
            }
        }
    }

    /** Throw {@code count} chunks of the ground (or {@code override} if non-null) out of the impact. */
    public static void burst(Level l, Vec3 c, int count, double speed, double spread, BlockState override) {
        for (int i = 0; i < count && PIECES.size() < MAX; i++) {
            Vec3 h = Lode.randomHorizontal();
            double r = 0.9 + Lode.R.nextDouble() * Math.max(0, spread - 0.9);
            BlockPos ground = surface(l, c.x + h.x * r, c.y, c.z + h.z * r);
            BlockState s = override != null ? override : ground != null ? l.getBlockState(ground) : null;
            if (s == null) continue;
            Piece p = new Piece(s, false);
            p.x = p.px = c.x + h.x * r; p.y = p.py = c.y + 0.1; p.z = p.pz = c.z + h.z * r;
            p.floorY = ground != null ? ground.getY() + 1 : c.y;
            double out = speed * Lode.range(0.25f, 0.6f);
            p.vx = h.x * out; p.vz = h.z * out; p.vy = speed * Lode.range(0.55f, 1.05f);
            p.scale = Lode.range(0.22f, 0.5f);
            p.life = 30 + Lode.R.nextInt(20);
            Vec3 axis = Lode.randomUnit();
            p.ax = (float) axis.x; p.ay = (float) axis.y; p.az = (float) axis.z;
            p.spin = Lode.range(12f, 30f) * (Lode.R.nextBoolean() ? 1 : -1);
            PIECES.add(p);
        }
    }

    static void tick() {
        for (int i = PIECES.size() - 1; i >= 0; i--) {
            Piece p = PIECES.get(i);
            if (p.delay > 0) { p.delay--; continue; }
            if (++p.age > p.life) { PIECES.remove(i); continue; }
            if (p.ripple) continue;
            p.px = p.x; p.py = p.y; p.pz = p.z; p.prevAngle = p.angle;
            p.vy -= 0.075;
            p.x += p.vx; p.y += p.vy; p.z += p.vz;
            p.vx *= 0.97; p.vz *= 0.97;
            p.angle += p.spin;
            if (p.y < p.floorY && p.vy < 0) { // bounce and settle
                p.y = p.floorY; p.vy *= -0.3; p.vx *= 0.5; p.vz *= 0.5; p.spin *= 0.4;
            }
        }
    }

    static void render(PoseStack ps, MultiBufferSource.BufferSource buffers, float partial, Vec3 cam) {
        if (PIECES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        var dispatcher = mc.getBlockRenderer();
        Level level = mc.level;
        for (Piece p : PIECES) {
            if (p.delay > 0 || p.state.getRenderShape() != RenderShape.MODEL) continue;
            ps.pushPose();
            if (p.ripple) {
                float t = Mth.clamp((p.age + partial) / p.life, 0, 1);
                float off = (float) Math.sin(Math.PI * t) * p.amp;
                if (off < 0.02f) { ps.popPose(); continue; }
                ps.translate(p.x + 0.5 - cam.x, p.y + off + 0.5 - cam.y, p.z + 0.5 - cam.z);
                float tilt = p.spin * (float) Math.sin(Math.PI * t);
                ps.mulPose(Axis.XP.rotationDegrees(tilt * p.ax));
                ps.mulPose(Axis.ZP.rotationDegrees(tilt * p.az));
                ps.scale(1.001f, 1.001f, 1.001f);
                ps.translate(-0.5, -0.5, -0.5);
                int light = LevelRenderer.getLightColor(level, BlockPos.containing(p.x, p.y + 1, p.z));
                dispatcher.renderSingleBlock(p.state, ps, buffers, light, OverlayTexture.NO_OVERLAY);
            } else {
                double x = Mth.lerp(partial, p.px, p.x), y = Mth.lerp(partial, p.py, p.y), z = Mth.lerp(partial, p.pz, p.z);
                float remaining = p.life - (p.age + partial);
                float s = p.scale * Mth.clamp(remaining / 8f, 0, 1);
                double camDist = Math.sqrt((x - cam.x) * (x - cam.x) + (y - cam.y) * (y - cam.y) + (z - cam.z) * (z - cam.z));
                s *= (float) Mth.clamp((camDist - 0.8) / 1.7, 0, 1); // never pop into the player's face
                if (s <= 0.01f) { ps.popPose(); continue; }
                ps.translate(x - cam.x, y - cam.y, z - cam.z);
                ps.mulPose(Axis.of(new org.joml.Vector3f(p.ax, p.ay, p.az).normalize()).rotationDegrees(Mth.lerp(partial, p.prevAngle, p.angle)));
                ps.scale(s, s, s);
                ps.translate(-0.5, -0.5, -0.5);
                int light = LevelRenderer.getLightColor(level, BlockPos.containing(x, y + 0.5, z));
                dispatcher.renderSingleBlock(p.state, ps, buffers, light, OverlayTexture.NO_OVERLAY);
            }
            ps.popPose();
        }
        buffers.endBatch();
    }

    /** Top solid block near (x, y, z), searching 2 up and 4 down. */
    public static BlockPos surface(Level l, double x, double y, double z) {
        BlockPos.MutableBlockPos m = BlockPos.containing(x, y + 2, z).mutable();
        for (int i = 0; i < 7; i++) {
            BlockState s = l.getBlockState(m);
            if (!s.isAir() && s.isCollisionShapeFullBlock(l, m) && l.getBlockState(m.above()).getCollisionShape(l, m.above()).isEmpty()) {
                return m.immutable();
            }
            m.move(0, -1, 0);
        }
        return null;
    }

    static void clear() { PIECES.clear(); }

    private Debris() {}
}
