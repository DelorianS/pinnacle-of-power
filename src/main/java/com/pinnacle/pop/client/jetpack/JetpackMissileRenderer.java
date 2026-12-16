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

/** Renders the dorsal concussion missile in flight along its velocity vector. */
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

        JetpackItem.Variant variant = missile.variant();
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(yRot));
        ps.mulPose(Axis.XP.rotationDegrees(-xRot + 90f));

        VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(WHITE));
        PoseStack.Pose pose = ps.last();
        // Rocket body, collar band, nose cone, and tail fins
        JetpackRenderer.cylinder(solid, pose, 0f, -0.22f, 0f, 0.055f, 0.055f, 0.40f, 8, variant.primary, packedLight, OverlayTexture.NO_OVERLAY);
        JetpackRenderer.cylinder(solid, pose, 0f, 0.06f, 0f, 0.062f, 0.062f, 0.05f, 8, variant.accent, packedLight, OverlayTexture.NO_OVERLAY);
        JetpackRenderer.cylinder(solid, pose, 0f, 0.18f, 0f, 0.055f, 0.005f, 0.22f, 8, variant.warhead, packedLight, OverlayTexture.NO_OVERLAY);
        for (int f = 0; f < 4; f++) {
            float a = (float) (f * Math.PI * 0.5);
            float fx = Mth.cos(a) * 0.075f;
            float fz = Mth.sin(a) * 0.075f;
            JetpackRenderer.box(solid, pose, fx - 0.015f, -0.21f, fz - 0.015f,
                    fx + 0.015f, -0.07f, fz + 0.015f, variant.secondary, packedLight, OverlayTexture.NO_OVERLAY);
        }

        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        JetpackRenderer.cylinder(glow, pose, 0f, -0.34f, 0f, 0.008f, 0.050f, 0.14f, 8, 0xFFF2A0, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }

    @Override public ResourceLocation getTextureLocation(JetpackMissile entity) {
        return WHITE;
    }
}
