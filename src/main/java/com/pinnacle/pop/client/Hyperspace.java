package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.pinnacle.pop.entity.Starship;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** One ship-local volume for the helm and the Wayfarer. +Z is the direction of travel. */
final class Hyperspace extends RenderType {
    private Hyperspace() {
        super("hyperspace", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 256,
                false, false, () -> {}, () -> {});
    }

    // Draw the distant sheath first, then the trails. Both test against the hull and terrain.
    private static final RenderType FLOW = create("pop_hyperspace", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 262144, false, false, CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER).setCullState(NO_CULL)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    static void shuttle(RenderLevelStageEvent e) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getVehicle() instanceof Starship ship) || ship.jumpTicks() <= 0) return;
        float partial = e.getPartialTick();
        float progress = Mth.clamp(1 - (ship.jumpTicks() - partial) / Starship.JUMP_TICKS, 0, 1);
        var ps = new PoseStack();
        ps.mulPose(Axis.YP.rotationDegrees(180));
        ps.mulPose(new Quaternionf(e.getCamera().rotation()).conjugate());
        Vec3 center = ship.getPosition(partial).add(0, 1.2, 0).subtract(e.getCamera().getPosition());
        draw(ps, mc.renderBuffers().bufferSource(), center, ship.getViewYRot(partial), ship.getViewXRot(partial),
                20, mc.gameRenderer.getDepthFar() * .85f, progress);
    }

    static void draw(PoseStack ps, MultiBufferSource.BufferSource buffers, Vec3 center, float yaw,
                     float pitch, float radius, float range, float progress) {
        ps.pushPose();
        ps.translate(center.x, center.y, center.z);
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        ps.mulPose(Axis.XP.rotationDegrees(pitch));
        ps.scale(radius, radius, Math.min(radius, range / 8));
        var mat = ps.last().pose();
        var out = buffers.getBuffer(FLOW);
        float speed = progress * progress;
        float travel = progress * (2 + 32 * speed);
        float bloom = smooth(.85f, 1, progress);
        float density = smooth(.14f, .58f, progress);
        if (density > 0) {
            for (int j = -10; j < 10; j++) {
                for (int i = 0; i < 64; i++) {
                    wall(out, mat, i, j, travel, density, bloom);
                    wall(out, mat, i+1, j, travel, density, bloom);
                    wall(out, mat, i+1, j+1, travel, density, bloom);
                    wall(out, mat, i, j+1, travel, density, bloom);
                }
            }
        }
        for (int i = 0; i < 620; i++) {
            float angle = i * 2.399963f;
            float distance = .34f + .6f * Mth.frac(i * .754878f);
            float z = 6 - 12 * Mth.frac(i * .56984f + travel / 12);
            float alpha = smooth(0, .22f, progress) * (1 - smooth(4, 6, Math.abs(z)));
            float length = .018f + speed * (.5f + Mth.frac(i * .41421f) * 1.7f);
            float width = .0026f + .004f * Mth.frac(i * .81917f);
            float x = Mth.cos(angle), y = Mth.sin(angle);
            int tint = i % 3 == 0 ? 0x71ffff : 0x579cff;
            trail(out, mat, x, y, distance, z, length, width * 6, tint, alpha * .42f);
            trail(out, mat, x, y, distance, z, length, width, 0xe2faff, alpha);
        }
        buffers.endBatch(FLOW);
        ps.popPose();
    }

    // A twisted blue vault closes at both ends. Light travels down its fluted surface.
    private static void wall(VertexConsumer out, Matrix4f mat, int i, int j, float travel, float density, float bloom) {
        float a = i * Mth.TWO_PI / 64;
        float z = j * .7f;
        float far = smooth(2, 7, Math.abs(z));
        float r = 1 - smooth(6, 7, Math.abs(z));
        float light = .5f + .25f * Mth.sin(a * 7 + z + travel * .6f)
                + .25f * Mth.cos(a * 13 - z * .7f - travel * .32f);
        float blue = light * light * .50f + .5f * far;
        float crest = smooth(.54f, .91f, light) * (.24f + .18f * Mth.sin(3*a + z + travel * .65f));
        int bands = blend(blend(0x030b27, 0x1569db, blue), 0x36d5ff, crest);
        int rgb = blend(bands, 0xc7fcff, Math.max(far * far, bloom * .82f));
        a += .11f * z + .025f * travel;
        point(out, mat, r * Mth.cos(a), r * Mth.sin(a), z, rgb, density);
    }

    private static void trail(VertexConsumer out, Matrix4f mat, float x, float y, float r, float z,
                              float length, float w, int rgb, float alpha) {
        // Feather across the trail as well as along it. A tiny bright head leads a tapered tail.
        for (int side=-1; side<=1; side+=2) {
            float dx = -y*w*side, dy = x*w*side;
            point(out, mat, x*r, y*r, z, rgb, alpha);
            point(out, mat, x*r, y*r, z-length*.09f, rgb, 0);
            point(out, mat, x*r+dx, y*r+dy, z, rgb, 0);
            point(out, mat, x*r, y*r, z+length, rgb, 0);
        }
    }

    private static void point(VertexConsumer out, Matrix4f mat, float x, float y, float z, int rgb, float alpha) {
        out.vertex(mat, x, y, z).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int)(255 * alpha)).endVertex();
    }

    private static int blend(int a, int b, float t) {
        return Mth.lerpInt(t, a >> 16, b >> 16) << 16 | Mth.lerpInt(t, a >> 8 & 255, b >> 8 & 255) << 8
                | Mth.lerpInt(t, a & 255, b & 255);
    }

    private static float smooth(float start, float end, float value) {
        float t = Mth.clamp((value - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
