package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.item.SaberTuning.Dial;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** The sheet of light a fast blade sweeps out. White against the blade, then its own colour as it thins and fades. */
final class SaberTrails {
    /** Tip and emitter of the blade, then the same for the second blade of a staff. */
    record Tips(Vec3 front, Vec3 rear, Vec3 root, Vec3 heel) {}

    private static final int KEEP = 11, STEPS = 15;
    // Distance along the blade, and how brightly the sheet burns there. The last strip softens the outer edge.
    private static final float[] SPAN = {.14f, .50f, .84f, .985f, 1.03f}, GLOW = {0, .30f, .72f, 1, 0};

    private record Sample(Tips tips, float speed) {}

    /** Poses at the end of each tick. Curves run through them, so a swing stays round at any frame rate. */
    static final class Fan {
        private final List<Sample> samples = new ArrayList<>(KEEP);

        void add(Tips tips, float speed) {
            if (samples.size() == KEEP) samples.remove(0);
            samples.add(new Sample(tips, Mth.clamp((speed - .42f) / .85f, 0, 1)));
        }

        void clear() { samples.clear(); }

        void draw(VertexConsumer out, Matrix4f pose, Design design, SaberStyle style, Tips shown, float partial) {
            float weight = style.fine().scale(Dial.TRAIL);
            int last = samples.size() - 1;
            if (weight <= 0 || last < 1) return;
            float head = last - 1 + partial, life = style.fine().get(Dial.LINGER) + 1.2f, tail = Math.max(0, head - life);
            boolean moving = false;
            for (int i = Mth.floor(tail); i <= last; i++) moving |= samples.get(i).speed > 0;
            if (!moving || head - tail < .02f) return;
            sweep(out, pose, false, style.color(design), shown.front, shown.root, head, tail, life, last, partial, weight);
            if (shown.rear != null && shown.heel != null)
                sweep(out, pose, true, style.edge(design), shown.rear, shown.heel, head, tail, life, last, partial, weight);
        }

        private void sweep(VertexConsumer out, Matrix4f pose, boolean rear, int rgb, Vec3 tip, Vec3 root,
                           float head, float tail, float life, int last, float partial, float weight) {
            int count = Math.max(2, Mth.ceil((head - tail) * STEPS));
            Vec3[] guess = curve(head, last, rear);
            if (guess == null) return;
            // Pull the newest stretch onto the blade as it is drawn this frame.
            Vec3 slipTip = tip.subtract(guess[1]), slipRoot = root.subtract(guess[0]);
            Vec3 wasRoot = null, wasReach = null;
            float wasAlpha = 0, wasHeat = 0;
            for (int i = 0; i <= count; i++) {
                float u = Mth.lerp((float) i / count, tail, head);
                Vec3[] at = curve(u, last, rear);
                if (at == null) { wasRoot = null; continue; }
                float pull = partial < .01f ? (i == count ? 1 : 0) : Mth.clamp((u - (last - 1)) / partial, 0, 1);
                Vec3 base = at[0].add(slipRoot.scale(pull)), reach = at[1].add(slipTip.scale(pull)).subtract(base);
                int from = Math.min(last - 1, Mth.floor(u));
                float speed = Mth.lerp(u - from, samples.get(from).speed, samples.get(from + 1).speed);
                float fresh = 1 - (head - u) / life;
                float alpha = weight * speed * fresh * fresh * 1.05f;
                float heat = Mth.clamp(fresh * 2.2f - .95f, 0, .92f) * speed;
                if (wasRoot != null && alpha + wasAlpha > .01f) for (int k = 0; k < SPAN.length - 1; k++) {
                    vertex(out, pose, wasRoot, wasReach, k, rgb, wasHeat, wasAlpha);
                    vertex(out, pose, wasRoot, wasReach, k + 1, rgb, wasHeat, wasAlpha);
                    vertex(out, pose, base, reach, k + 1, rgb, heat, alpha);
                    vertex(out, pose, base, reach, k, rgb, heat, alpha);
                }
                wasRoot = base;
                wasReach = reach;
                wasAlpha = alpha;
                wasHeat = heat;
            }
        }

        // The hand follows one curve and the blade turns about it, which keeps the sheet's rim a true arc.
        private Vec3[] curve(float u, int last, boolean rear) {
            int i = Math.min(last - 1, Mth.floor(u));
            float t = u - i;
            Vec3[] root = new Vec3[4], way = new Vec3[4];
            double[] length = new double[4];
            for (int k = 0; k < 4; k++) {
                var tips = samples.get(Mth.clamp(i - 1 + k, 0, last)).tips;
                root[k] = rear ? tips.heel : tips.root;
                Vec3 tip = rear ? tips.rear : tips.front;
                if (root[k] == null || tip == null) return null;
                way[k] = tip.subtract(root[k]);
                length[k] = way[k].length();
                way[k] = way[k].normalize();
            }
            Vec3 base = spline(root, t), dir = spline(way, t).normalize();
            return new Vec3[]{base, base.add(dir.scale(Mth.lerp(t, length[1], length[2])))};
        }

        private static Vec3 spline(Vec3[] p, double t) {
            double a = -.5 * t + t * t - .5 * t * t * t, b = 1 - 2.5 * t * t + 1.5 * t * t * t;
            double c = .5 * t + 2 * t * t - 1.5 * t * t * t, d = -.5 * t * t + .5 * t * t * t;
            return p[0].scale(a).add(p[1].scale(b)).add(p[2].scale(c)).add(p[3].scale(d));
        }

        private static void vertex(VertexConsumer out, Matrix4f pose, Vec3 root, Vec3 reach, int k, int rgb, float heat, float alpha) {
            float white = heat * (.45f + .55f * GLOW[Math.min(k, 3)]);
            int r = (int) Mth.lerp(white, rgb >> 16 & 255, 255), g = (int) Mth.lerp(white, rgb >> 8 & 255, 255), b = (int) Mth.lerp(white, rgb & 255, 255);
            out.vertex(pose, (float) (root.x + reach.x * SPAN[k]), (float) (root.y + reach.y * SPAN[k]), (float) (root.z + reach.z * SPAN[k]))
                    .color(r, g, b, (int) (255 * Math.min(1, alpha * GLOW[k]))).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
        }
    }

    static VertexConsumer open(MultiBufferSource.BufferSource buffers) { return buffers.getBuffer(BladeLight.Layers.FAN); }
    static void close(MultiBufferSource.BufferSource buffers) { buffers.endBatch(BladeLight.Layers.FAN); }

    private SaberTrails() {}
}
