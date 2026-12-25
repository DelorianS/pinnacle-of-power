package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Lights a body, its clothes and armour with nearby blades, vertex by vertex. Unlit sides keep the world's own light. */
public final class LitBuffers implements MultiBufferSource {
    private static final MultiBufferSource.BufferSource sheen = MultiBufferSource.immediateWithBuffers(Map.of(
            BladeLight.Layers.BODY, new BufferBuilder(BladeLight.Layers.BODY.bufferSize()),
            BladeLight.Layers.MESH, new BufferBuilder(BladeLight.Layers.MESH.bufferSize())), new BufferBuilder(256));
    private static final Map<RenderType, Boolean> accepted = new IdentityHashMap<>();
    private static boolean used;

    /** A lamp in the same rotated space as the vertices. */
    private record Beam(float ax, float ay, float az, float ux, float uy, float uz, float length,
                        float r, float g, float b, float reach, boolean flash) {}

    private final MultiBufferSource inner;
    private final Beam[] beams;

    private LitBuffers(MultiBufferSource inner, Beam[] beams) {
        this.inner = inner;
        this.beams = beams;
    }

    public static MultiBufferSource wrap(MultiBufferSource inner, Entity entity, PoseStack pose, Vec3 camera) {
        var lamps = BladeLight.lamps();
        if (lamps.isEmpty() || !(entity instanceof LivingEntity) || inner instanceof LitBuffers) return inner;
        List<Beam> near = null;
        double y = entity.getY() + entity.getBbHeight() * .5, size = entity.getBbHeight() * .5;
        Matrix4f view = pose.last().pose();
        for (var l : lamps) {
            double range = l.reach + size;
            if (l.distanceSqr(entity.getX(), y, entity.getZ()) > range * range) continue;
            var a = view.transformPosition(new Vector3f((float) (l.ax - camera.x), (float) (l.ay - camera.y), (float) (l.az - camera.z)));
            var b = view.transformPosition(new Vector3f((float) (l.bx - camera.x), (float) (l.by - camera.y), (float) (l.bz - camera.z))).sub(a);
            if (near == null) near = new ArrayList<>(4);
            near.add(new Beam(a.x, a.y, a.z, b.x, b.y, b.z, b.lengthSquared() + 1e-6f, l.r, l.g, l.b, l.reach, l.flash));
        }
        return near == null ? inner : new LitBuffers(inner, near.toArray(new Beam[0]));
    }

    /** The second pass needs the bodies' depth, so it waits until they have all been drawn. */
    static void finish() {
        if (!used) return;
        used = false;
        sheen.endBatch();
    }

    @Override public VertexConsumer getBuffer(RenderType type) {
        var out = inner.getBuffer(type);
        if (accepted.size() > 1024) accepted.clear();
        boolean lit = accepted.computeIfAbsent(type, t -> {
            String state = t.toString();
            return t.format() == DefaultVertexFormat.NEW_ENTITY && (t.mode() == VertexFormat.Mode.QUADS || t.mode() == VertexFormat.Mode.TRIANGLES)
                    && !state.contains("additive_transparency") && !state.contains("glint") && !state.contains("misc/shadow");
        });
        return lit ? new Lit(out, type.mode() == VertexFormat.Mode.QUADS) : out;
    }

    private final class Lit implements VertexConsumer {
        final VertexConsumer out, glow;
        final int corners;
        final float[] face = new float[24];
        int count;
        float shine;
        // The vertex being assembled by chained calls.
        float x, y, z, r = 1, g = 1, b = 1, a = 1, u, v, nx, ny, nz;
        int overlay = OverlayTexture.NO_OVERLAY, light;

        Lit(VertexConsumer out, boolean quads) {
            this.out = out;
            corners = quads ? 4 : 3;
            glow = sheen.getBuffer(quads ? BladeLight.Layers.BODY : BladeLight.Layers.MESH);
            used = true;
        }

        @Override public void vertex(float x, float y, float z, float r, float g, float b, float a, float u, float v,
                                     int overlay, int light, float nx, float ny, float nz) {
            float lr = 0, lg = 0, lb = 0, sr = 0, sg = 0, sb = 0;
            int block = light & 0xFFFF;
            // Blades and other glowing parts already burn at full strength.
            if (block < 240) for (var l : beams) {
                float dx = x - l.ax, dy = y - l.ay, dz = z - l.az;
                float t = Mth.clamp((dx * l.ux + dy * l.uy + dz * l.uz) / l.length, 0, 1);
                float power = BladeLight.falloff(l.ux * t - dx, l.uy * t - dy, l.uz * t - dz, nx, ny, nz, l.reach);
                if (power <= 0) continue;
                lr += l.r * power; lg += l.g * power; lb += l.b * power;
                power *= l.flash ? .80f : .26f;
                sr += l.r * power; sg += l.g * power; sb += l.b * power;
            }
            float most = Math.max(lr, Math.max(lg, lb));
            if (most > .004f) {
                float k = Math.min(1, most);
                light = light & 0xFFFF0000 | Math.max(block, (int) (225 * Math.min(1, k * 1.25f)));
                float mix = k * .85f;
                out.vertex(x, y, z, r * (1 - mix + mix * lr / most), g * (1 - mix + mix * lg / most), b * (1 - mix + mix * lb / most), a,
                        u, v, overlay, light, nx, ny, nz);
            } else out.vertex(x, y, z, r, g, b, a, u, v, overlay, light, nx, ny, nz);
            int i = count * 6;
            face[i] = x; face[i + 1] = y; face[i + 2] = z;
            face[i + 3] = Math.min(1, sr * a); face[i + 4] = Math.min(1, sg * a); face[i + 5] = Math.min(1, sb * a);
            shine = Math.max(shine, Math.max(sr, Math.max(sg, sb)) * a);
            if (++count < corners) return;
            if (shine > .01f) for (int c = 0; c < corners; c++) {
                int j = c * 6;
                glow.vertex(face[j], face[j + 1], face[j + 2], face[j + 3], face[j + 4], face[j + 5], 1, 0, 0,
                        OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, 0, 1, 0);
            }
            count = 0;
            shine = 0;
        }

        @Override public VertexConsumer vertex(double x, double y, double z) {
            this.x = (float) x; this.y = (float) y; this.z = (float) z;
            return this;
        }
        @Override public VertexConsumer color(int r, int g, int b, int a) {
            this.r = r / 255f; this.g = g / 255f; this.b = b / 255f; this.a = a / 255f;
            return this;
        }
        @Override public VertexConsumer uv(float u, float v) { this.u = u; this.v = v; return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { overlay = u | v << 16; return this; }
        @Override public VertexConsumer uv2(int u, int v) { light = u | v << 16; return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { nx = x; ny = y; nz = z; return this; }
        @Override public void endVertex() { vertex(x, y, z, r, g, b, a, u, v, overlay, light, nx, ny, nz); }
        @Override public void defaultColor(int r, int g, int b, int a) { out.defaultColor(r, g, b, a); }
        @Override public void unsetDefaultColor() { out.unsetDefaultColor(); }
    }
}
