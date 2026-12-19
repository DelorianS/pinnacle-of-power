package com.pinnacle.pop.client.helmet;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.helmet.CustomHelmetItem;
import com.pinnacle.pop.exile.BaneRelics;
import com.pinnacle.pop.helmet.HelmetDesign;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Renders baked sculpted 3D helmets as items, in the Helmet Forge UI, and worn on entities. */
public final class HelmetRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID, "textures/fx/white.png");
    private static HelmetRenderer instance;

    public static HelmetRenderer instance() {
        if (instance == null) {
            instance = new HelmetRenderer(Minecraft.getInstance());
        }
        return instance;
    }

    private HelmetRenderer(Minecraft mc) {
        super(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext view, PoseStack ps,
                             MultiBufferSource buffers, int light, int overlay) {
        if (!(stack.getItem() instanceof CustomHelmetItem)) return;
        HelmetDesign design = HelmetDesign.read(stack);
        ps.pushPose();
        ps.translate(0.5, 0.5, 0.5);
        switch (view) {
            case GUI -> {
                ps.mulPose(Axis.XP.rotationDegrees(18));
                ps.mulPose(Axis.YP.rotationDegrees(-26));
                ps.scale(1.18f, 1.18f, 1.18f);
            }
            case GROUND -> {
                ps.translate(0, -0.05, 0);
                ps.scale(0.68f, 0.68f, 0.68f);
            }
            case FIXED -> {
                ps.mulPose(Axis.YP.rotationDegrees(180));
                ps.scale(1.02f, 1.02f, 1.02f);
            }
            case HEAD -> {
                ps.translate(0, -0.02, 0);
                ps.scale(0.98f, 0.98f, 0.98f);
            }
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> {
                ps.mulPose(Axis.XP.rotationDegrees(18));
                ps.mulPose(Axis.YP.rotationDegrees(view == ItemDisplayContext.THIRD_PERSON_LEFT_HAND ? 25 : -25));
                ps.scale(0.55f, 0.55f, 0.55f);
            }
            default -> {
                ps.mulPose(Axis.XP.rotationDegrees(12));
                ps.mulPose(Axis.YP.rotationDegrees(150));
                ps.scale(0.75f, 0.75f, 0.75f);
            }
        }
        renderDesign(ps, buffers, design, light, overlay);
        ps.popPose();
    }

    static boolean supports(ItemStack stack) {
        return stack.getItem() instanceof CustomHelmetItem || stack.is(BaneRelics.HELMET.get());
    }

    /** Renders the helmet aligned inside HumanoidModel.getHead() space (+Y down, -Z front, origin at neck). */
    public static void renderOnHead(PoseStack ps, MultiBufferSource buffers, int light, int overlay, ItemStack stack) {
        ps.pushPose();
        ps.translate(0.0, -0.25, 0.0);
        ps.mulPose(Axis.XP.rotationDegrees(180f));
        if (stack.is(BaneRelics.HELMET.get())) {
            ps.mulPose(Axis.YP.rotationDegrees(180));
            var mc = Minecraft.getInstance();
            mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.HEAD, light, overlay, ps, buffers, mc.level, 0);
        } else renderDesign(ps, buffers, HelmetDesign.read(stack), light, overlay);
        ps.popPose();
    }

    public static void renderDesign(PoseStack ps, MultiBufferSource buffers, HelmetDesign design, int light, int overlay) {
        HelmetMeshBuilder.BakedHelmetMesh mesh = HelmetMeshBuilder.get(design);
        PoseStack.Pose pose = ps.last();
        Matrix4f mat = pose.pose();
        Matrix3f normMat = pose.normal();
        Vector3f nVec = new Vector3f();

        if (mesh.solid.quadCount > 0) {
            VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
            emitBuffer(out, mat, normMat, nVec, mesh.solid, light, overlay);
        }
        if (mesh.emissive.quadCount > 0) {
            VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
            emitBuffer(out, mat, normMat, nVec, mesh.emissive, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
    }

    /** Draws a subtle translucent cyan reference cube matching the outer skin layer in Helmet-Local space. */
    public static void renderHeadGuide(PoseStack ps, MultiBufferSource buffers) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        PoseStack.Pose pose = ps.last();
        Matrix4f mat = pose.pose();
        float r = 4.5f / 16f;
        int fill = 0x2658B8E8;
        int eye = 0x5588EEFF;

        emitBoxFace(out, mat, -r, r, r, -r, -r, r, r, -r, r, r, r, r, fill, 0, 0, 1);
        emitBoxFace(out, mat, r, r, -r, r, -r, -r, -r, -r, -r, -r, r, -r, fill, 0, 0, -1);
        emitBoxFace(out, mat, -r, r, -r, -r, -r, -r, -r, -r, r, -r, r, r, fill, -1, 0, 0);
        emitBoxFace(out, mat, r, r, r, r, -r, r, r, -r, -r, r, r, -r, fill, 1, 0, 0);
        emitBoxFace(out, mat, -r, r, -r, -r, r, r, r, r, r, r, r, -r, fill, 0, 1, 0);
        emitBoxFace(out, mat, -r, -r, r, -r, -r, -r, r, -r, -r, r, -r, r, fill, 0, -1, 0);

        // Eye-level reference bar across front face
        emitBoxFace(out, mat, -r * 0.85f, 0.03f, r + 0.002f, -r * 0.85f, -0.02f, r + 0.002f,
                r * 0.85f, -0.02f, r + 0.002f, r * 0.85f, 0.03f, r + 0.002f, eye, 0, 0, 1);
    }

    private static void emitBoxFace(VertexConsumer out, Matrix4f mat,
                                    float x0, float y0, float z0,
                                    float x1, float y1, float z1,
                                    float x2, float y2, float z2,
                                    float x3, float y3, float z3,
                                    int argb, float nx, float ny, float nz) {
        int a = (argb >>> 24) & 255, r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        out.vertex(mat, x0, y0, z0).color(r, g, b, a).uv(0.5f, 0.5f).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(nx, ny, nz).endVertex();
        out.vertex(mat, x1, y1, z1).color(r, g, b, a).uv(0.5f, 0.5f).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(nx, ny, nz).endVertex();
        out.vertex(mat, x2, y2, z2).color(r, g, b, a).uv(0.5f, 0.5f).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(nx, ny, nz).endVertex();
        out.vertex(mat, x3, y3, z3).color(r, g, b, a).uv(0.5f, 0.5f).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(nx, ny, nz).endVertex();
    }

    private static void emitBuffer(VertexConsumer out, Matrix4f mat, Matrix3f normMat, Vector3f nVec,
                                   HelmetMeshBuilder.QuadBuffer buf, int light, int overlay) {
        float[] pos = buf.pos;
        float[] norm = buf.norm;
        int[] rgba = buf.rgba;
        int count = buf.quadCount;
        for (int q = 0; q < count; q++) {
            int ni = q * 3;
            nVec.set(norm[ni], norm[ni + 1], norm[ni + 2]).mul(normMat).normalize();
            float nx = nVec.x, ny = nVec.y, nz = nVec.z;
            int pi = q * 12;
            int ci = q * 4;
            for (int v = 0; v < 4; v++) {
                int argb = rgba[ci + v];
                int a = (argb >>> 24) & 255;
                int r = (argb >> 16) & 255;
                int g = (argb >> 8) & 255;
                int b = argb & 255;
                int p = pi + v * 3;
                out.vertex(mat, pos[p], pos[p + 1], pos[p + 2])
                        .color(r, g, b, a)
                        .uv(0.5f, 0.5f)
                        .overlayCoords(overlay)
                        .uv2(light)
                        .normal(nx, ny, nz)
                        .endVertex();
            }
        }
    }
}
