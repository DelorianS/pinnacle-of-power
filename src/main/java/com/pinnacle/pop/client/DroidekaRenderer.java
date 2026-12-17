package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.Droideka;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * Renders the Droideka with glowing crimson eyes/emitters and its iconic Episode I translucent
 * shimmering blue spherical deflector shield bubble with hit ripples.
 */
public final class DroidekaRenderer extends GeoEntityRenderer<Droideka> {
    private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID, "textures/fx/white.png");

    public DroidekaRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new DroidekaModel());
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.shadowRadius = 0.72f;
    }

    @Override
    public void render(Droideka entity, float entityYaw, float partialTick, PoseStack ps,
                       MultiBufferSource buffers, int packedLight) {
        super.render(entity, entityYaw, partialTick, ps, buffers, packedLight);

        float shield = Mth.lerp(partialTick, entity.prevClientShieldAlpha, entity.clientShieldAlpha);
        if (shield <= 0.01f || !entity.isAlive()) return;

        float time = entity.tickCount + partialTick;
        float hitElapsed = time - entity.shieldHitTick();
        float ripple = (hitElapsed >= 0f && hitElapsed < 8f)
                ? Mth.sin((hitElapsed / 8f) * Mth.PI)
                : 0f;

        ps.pushPose();
        ps.translate(0.0, 1.04, 0.0);
        float radius = 1.24f * (0.82f + 0.18f * shield) + ripple * 0.045f;
        renderDeflectorDome(ps.last(), buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE)),
                radius, shield, ripple, time);
        ps.popPose();
    }

    private static void renderDeflectorDome(PoseStack.Pose pose, VertexConsumer out,
                                            float radius, float alphaScale, float ripple, float time) {
        final int rings = 12;
        final int segs = 20;
        Matrix4f m = pose.pose();
        Matrix3f nm = pose.normal();

        for (int r = 0; r < rings; r++) {
            float phi0 = (float) (-Math.PI * 0.44 + (Math.PI * 0.94) * (r / (float) rings));
            float phi1 = (float) (-Math.PI * 0.44 + (Math.PI * 0.94) * ((r + 1) / (float) rings));
            float y0 = Mth.sin(phi0) * radius;
            float y1 = Mth.sin(phi1) * radius;
            float c0 = Mth.cos(phi0) * radius;
            float c1 = Mth.cos(phi1) * radius;

            // Shimmering equatorial plasma energy scan wave moving up the dome
            float band0 = 0.5f + 0.5f * Mth.sin(phi0 * 6.0f - time * 0.24f);
            float band1 = 0.5f + 0.5f * Mth.sin(phi1 * 6.0f - time * 0.24f);

            int a0 = Mth.clamp(Math.round((44f + 34f * band0 + 82f * ripple) * alphaScale), 8, 220);
            int a1 = Mth.clamp(Math.round((44f + 34f * band1 + 82f * ripple) * alphaScale), 8, 220);

            int red0 = Mth.clamp(Math.round(52f + 135f * ripple + 24f * band0), 0, 255);
            int grn0 = Mth.clamp(Math.round(168f + 78f * ripple + 36f * band0), 0, 255);
            int blu0 = 255;

            int red1 = Mth.clamp(Math.round(52f + 135f * ripple + 24f * band1), 0, 255);
            int grn1 = Mth.clamp(Math.round(168f + 78f * ripple + 36f * band1), 0, 255);
            int blu1 = 255;

            for (int s = 0; s < segs; s++) {
                float t0 = (float) (Math.PI * 2.0 * s / segs);
                float t1 = (float) (Math.PI * 2.0 * (s + 1) / segs);
                float ct0 = Mth.cos(t0), st0 = Mth.sin(t0);
                float ct1 = Mth.cos(t1), st1 = Mth.sin(t1);

                float x00 = ct0 * c0, z00 = st0 * c0;
                float x10 = ct1 * c0, z10 = st1 * c0;
                float x11 = ct1 * c1, z11 = st1 * c1;
                float x01 = ct0 * c1, z01 = st0 * c1;

                // Outer face
                out.vertex(m, x00, y0, z00).color(red0, grn0, blu0, a0).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(nm, ct0, Mth.sin(phi0), st0).endVertex();
                out.vertex(m, x10, y0, z10).color(red0, grn0, blu0, a0).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(nm, ct1, Mth.sin(phi0), st1).endVertex();
                out.vertex(m, x11, y1, z11).color(red1, grn1, blu1, a1).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(nm, ct1, Mth.sin(phi1), st1).endVertex();
                out.vertex(m, x01, y1, z01).color(red1, grn1, blu1, a1).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(nm, ct0, Mth.sin(phi1), st0).endVertex();

                // Inner rim face (so the translucent sphere glows cleanly from all angles)
                out.vertex(m, x01, y1, z01).color(red1, grn1, blu1, a1 / 2).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(nm, -ct0, -Mth.sin(phi1), -st0).endVertex();
                out.vertex(m, x11, y1, z11).color(red1, grn1, blu1, a1 / 2).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(nm, -ct1, -Mth.sin(phi1), -st1).endVertex();
                out.vertex(m, x10, y0, z10).color(red0, grn0, blu0, a0 / 2).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(nm, -ct1, -Mth.sin(phi0), -st1).endVertex();
                out.vertex(m, x00, y0, z00).color(red0, grn0, blu0, a0 / 2).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(nm, -ct0, -Mth.sin(phi0), -st0).endVertex();
            }
        }
    }
}
