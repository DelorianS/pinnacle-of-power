package com.pinnacle.pop.client.jetpack;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.JetpackMissile;
import com.pinnacle.pop.item.JetpackItem;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Renders the 2-stage dorsal concussion missile with axial spin stabilization, animated
 * deploying swept fins, seeker optic band, and pulsing Mach shock-diamond exhaust plumes.
 */
public final class JetpackMissileRenderer extends EntityRenderer<JetpackMissile> {
    private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID, "textures/fx/white.png");

    public JetpackMissileRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override public void render(JetpackMissile missile, float yaw, float partialTicks, PoseStack ps,
                                 MultiBufferSource buffers, int packedLight) {
        Vec3 v = missile.getDeltaMovement();
        if (v.lengthSqr() < 1e-6) v = new Vec3(0, 0, 1);
        double horiz = Math.hypot(v.x, v.z);
        float yRot = (float) (Mth.atan2(v.x, v.z) * Mth.RAD_TO_DEG);
        float xRot = (float) (Mth.atan2(v.y, horiz) * Mth.RAD_TO_DEG);

        float age = missile.tickCount + partialTicks;
        boolean boosted = missile.stage() == 1;
        float roll = age * (boosted ? 46f : 18f);
        float deploy = missile.finDeploy(partialTicks);
        deploy = deploy * deploy * (3f - 2f * deploy);

        JetpackItem.Variant variant = missile.variant();
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(yRot));
        ps.mulPose(Axis.XP.rotationDegrees(-xRot + 90f));
        ps.mulPose(Axis.YP.rotationDegrees(roll));

        VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(WHITE));
        PoseStack.Pose pose = ps.last();

        // Exhaust nozzle bell, lower motor casing, main fuselage, collar ring, seeker housing, and warhead nose cone
        JetpackRenderer.cylinder(solid, pose, 0f, -0.25f, 0f, 0.044f, 0.056f, 0.06f, 8, variant.dark, packedLight, OverlayTexture.NO_OVERLAY);
        JetpackRenderer.cylinder(solid, pose, 0f, -0.19f, 0f, 0.056f, 0.056f, 0.24f, 8, variant.secondary, packedLight, OverlayTexture.NO_OVERLAY);
        JetpackRenderer.cylinder(solid, pose, 0f, 0.05f, 0f, 0.058f, 0.058f, 0.14f, 8, variant.primary, packedLight, OverlayTexture.NO_OVERLAY);
        JetpackRenderer.cylinder(solid, pose, 0f, 0.14f, 0f, 0.065f, 0.065f, 0.045f, 8, variant.accent, packedLight, OverlayTexture.NO_OVERLAY);
        JetpackRenderer.cylinder(solid, pose, 0f, 0.19f, 0f, 0.055f, 0.055f, 0.055f, 8, 0x242A32, packedLight, OverlayTexture.NO_OVERLAY);
        JetpackRenderer.cylinder(solid, pose, 0f, 0.245f, 0f, 0.055f, 0.005f, 0.19f, 8, variant.warhead, packedLight, OverlayTexture.NO_OVERLAY);

        // Deploying swept cruciform tail fins (unfold smoothly over ticks 0..4)
        float finRadius = Mth.lerp(deploy, 0.042f, 0.078f);
        float finSweepDeg = Mth.lerp(deploy, 6f, 32f);
        for (int f = 0; f < 4; f++) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(f * 90f));
            ps.translate(finRadius, -0.18f, 0f);
            ps.mulPose(Axis.ZP.rotationDegrees(-finSweepDeg));
            JetpackRenderer.box(solid, ps.last(), -0.024f, -0.05f, -0.009f,
                    0.028f, 0.08f, 0.009f, variant.secondary, packedLight, OverlayTexture.NO_OVERLAY);
            JetpackRenderer.box(solid, ps.last(), 0.014f, -0.04f, -0.010f,
                    0.030f, 0.04f, 0.010f, variant.accent, packedLight, OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }

        // Emissive seeker optic ring & pulsing Mach shock-diamond booster exhaust plume
        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        JetpackRenderer.cylinder(glow, pose, 0f, 0.205f, 0f, 0.058f, 0.058f, 0.024f, 8, 0xD872E8FF, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);

        float pulse = 0.88f + 0.20f * Mth.sin(age * 3.4f);
        float plumeLen = (boosted ? 0.56f : 0.22f) * pulse;
        float coreRad = boosted ? 0.044f : 0.028f;
        float sheathRad = boosted ? 0.074f : 0.046f;

        // Inner white-gold supersonic core + outer amber flame sheath
        JetpackRenderer.cylinder(glow, pose, 0f, -0.25f - plumeLen * 0.72f, 0f,
                0.005f, coreRad, plumeLen * 0.72f, 8, 0xF8FFF8D6, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        JetpackRenderer.cylinder(glow, pose, 0f, -0.25f - plumeLen, 0f,
                0.006f, sheathRad, plumeLen, 8, boosted ? 0xC8FF8C2A : 0xA0FFB84A, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);

        if (boosted) {
            // Dual bright Mach shock diamonds trailing behind the nozzle
            for (int d = 0; d < 2; d++) {
                float dy = -0.34f - d * 0.16f - 0.015f * Mth.sin(age * 4.1f + d * 1.4f);
                float dr = 0.036f - d * 0.010f;
                JetpackRenderer.cylinder(glow, pose, 0f, dy - 0.045f, 0f,
                        0.004f, dr, 0.045f, 8, 0xECFFF4C2, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                JetpackRenderer.cylinder(glow, pose, 0f, dy, 0f,
                        dr, 0.004f, 0.045f, 8, 0xECFFF4C2, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            }
        }
        ps.popPose();
    }

    @Override public ResourceLocation getTextureLocation(JetpackMissile entity) {
        return WHITE;
    }
}
