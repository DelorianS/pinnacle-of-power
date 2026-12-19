package com.pinnacle.pop.client.jetpack;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.item.JetpackItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Procedural 3D Mandalorian jetpack renderer (Kamino JT-12 / Z-6) with contoured backplate, center canister,
 * twin side thruster pods, articulated dorsal concussion missile, gimbaled exhaust bells, and flickering plasma plumes.
 */
public final class JetpackRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID, "textures/fx/white.png");
    private static JetpackRenderer instance;

    public static JetpackRenderer instance() {
        if (instance == null) {
            instance = new JetpackRenderer(Minecraft.getInstance());
        }
        return instance;
    }

    private JetpackRenderer(Minecraft mc) {
        super(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext view, PoseStack ps,
                             MultiBufferSource buffers, int light, int overlay) {
        if (!(stack.getItem() instanceof JetpackItem jp)) return;
        boolean armed = JetpackItem.getMissileCd(stack) <= 0;
        ps.pushPose();
        ps.translate(0.5, 0.45, 0.5);
        switch (view) {
            case GUI -> {
                ps.mulPose(Axis.XP.rotationDegrees(16));
                ps.mulPose(Axis.YP.rotationDegrees(152));
                ps.scale(1.08f, 1.08f, 1.08f);
            }
            case GROUND -> {
                ps.translate(0, -0.04, 0);
                ps.scale(0.65f, 0.65f, 0.65f);
            }
            case FIXED -> {
                ps.mulPose(Axis.YP.rotationDegrees(180));
                ps.scale(0.95f, 0.95f, 0.95f);
            }
            default -> {
                ps.mulPose(Axis.XP.rotationDegrees(14));
                ps.mulPose(Axis.YP.rotationDegrees(155));
                ps.scale(0.68f, 0.68f, 0.68f);
            }
        }
        renderJetpack(ps, buffers, jp.variant, armed, 1f, 0f, 0f, false, false, 0f, light, overlay);
        ps.popPose();
    }

    /** Renders the jetpack inside HumanoidModel.body space (+Y down, +Z back, origin at neck). */
    public static void renderOnBack(PoseStack ps, MultiBufferSource buffers, int light, int overlay,
                                    LivingEntity entity, ItemStack stack, float partialTicks) {
        if (!(stack.getItem() instanceof JetpackItem jp)) return;
        JetpackClientState.Entry state = JetpackClientState.get(entity.getId());
        boolean thrusting = state != null && state.thrusting;
        boolean hovering = state != null && state.hovering;
        int cd = state != null ? state.missileCd : JetpackItem.getMissileCd(stack);
        boolean armed = cd <= 0;
        float time = entity.tickCount + partialTicks;

        float launchElapsed = state != null ? (time - state.launchTick) : 1000f;
        float launchRecoil = (launchElapsed >= 0f && launchElapsed <= 10f)
                ? Mth.sin((launchElapsed / 10f) * Mth.PI) * (1f - (launchElapsed / 10f) * 0.45f)
                : 0f;
        float tubeHeat = (launchElapsed >= 0f && launchElapsed <= 24f)
                ? 1f - (launchElapsed / 24f)
                : 0f;
        float reloadProgress = cd <= 0 ? 1f : (cd <= 14 ? 1f - ((cd - partialTicks) / 14f) : 0f);
        reloadProgress = Mth.clamp(reloadProgress, 0f, 1f);
        reloadProgress = reloadProgress * reloadProgress * (3f - 2f * reloadProgress);

        ps.pushPose();
        // Mount lower and slightly further back behind the torso/armor so neither the canisters nor the
        // dorsal missile ever clip through the player's head or helmet (even when looking up or turning).
        ps.translate(0.0, 0.41 + launchRecoil * 0.028, 0.19 - launchRecoil * 0.015);
        // Rotate 180 deg around Z so +Y becomes UP while +Z remains pointing BACK out of the spine.
        ps.mulPose(Axis.ZP.rotationDegrees(180f));
        ps.mulPose(Axis.XP.rotationDegrees(launchRecoil * 9.5f));
        renderJetpack(ps, buffers, jp.variant, armed, reloadProgress, tubeHeat, launchRecoil,
                thrusting, hovering, time, light, overlay);
        ps.popPose();
    }

    public static void renderJetpack(PoseStack ps, MultiBufferSource buffers, JetpackItem.Variant v,
                                     boolean missileArmed, float reloadProgress, float tubeHeat, float launchRecoil,
                                     boolean thrusting, boolean hovering,
                                     float time, int light, int overlay) {
        VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(WHITE));
        PoseStack.Pose pose = ps.last();

        // 1. Contoured backplate harness
        box(solid, pose, -0.22f, -0.21f, 0.00f, 0.22f, 0.23f, 0.07f, v.dark, light, overlay);
        box(solid, pose, -0.25f, 0.08f, 0.01f, 0.25f, 0.21f, 0.08f, v.primary, light, overlay);
        // Twin shoulder harness straps set wide around the shoulders (well below head/neck clearance)
        for (int s : new int[]{-1, 1}) {
            box(solid, pose, s * 0.175f - 0.032f, 0.21f, -0.04f, s * 0.175f + 0.032f, 0.26f, 0.06f, v.secondary, light, overlay);
            box(solid, pose, s * 0.175f - 0.028f, 0.21f, -0.13f, s * 0.175f + 0.028f, 0.245f, -0.04f, v.dark, light, overlay);
        }

        // 2. Central pressurized fuel drum + ribbed bands + collar ring
        cylinder(solid, pose, 0f, -0.20f, 0.14f, 0.095f, 0.095f, 0.44f, 10, v.primary, light, overlay);
        cylinder(solid, pose, 0f, -0.18f, 0.14f, 0.100f, 0.100f, 0.05f, 10, v.secondary, light, overlay);
        cylinder(solid, pose, 0f, 0.15f, 0.14f, 0.100f, 0.100f, 0.06f, 10, v.secondary, light, overlay);
        cylinder(solid, pose, 0f, 0.24f, 0.14f, 0.088f, 0.065f, 0.06f, 10, v.accent, light, overlay);

        // Lower central vent / auxiliary stabilizer fin
        box(solid, pose, -0.055f, -0.25f, 0.07f, 0.055f, -0.18f, 0.19f, v.secondary, light, overlay);
        box(solid, pose, -0.035f, -0.27f, 0.09f, 0.035f, -0.25f, 0.17f, v.dark, light, overlay);

        // 3. Twin outboard thruster pods + painted chevrons + dome cowls
        for (int s : new int[]{-1, 1}) {
            float x = s * 0.165f;
            float z = 0.125f;
            cylinder(solid, pose, x, -0.19f, z, 0.068f, 0.068f, 0.40f, 8, v.primary, light, overlay);
            cylinder(solid, pose, x, -0.11f, z, 0.072f, 0.072f, 0.09f, 8, v.secondary, light, overlay);
            cylinder(solid, pose, x, 0.13f, z, 0.072f, 0.072f, 0.05f, 8, v.accent, light, overlay);
            // Tapered upper dome cap
            cylinder(solid, pose, x, 0.21f, z, 0.068f, 0.025f, 0.065f, 8, v.secondary, light, overlay);
            // Side stabilizer bridge linking center drum & thruster pod
            box(solid, pose, Math.min(s * 0.07f, s * 0.13f), -0.10f, 0.08f,
                    Math.max(s * 0.07f, s * 0.13f), 0.16f, 0.16f, v.dark, light, overlay);
        }

        // 4. Dorsal concussion missile (canted 10 deg rearward away from head/helmet; rises on reload)
        ps.pushPose();
        ps.translate(0f, 0.27f, 0.155f);
        ps.mulPose(Axis.XP.rotationDegrees(10f));
        if (missileArmed || reloadProgress > 0.01f) {
            float yOff = missileArmed ? 0f : -0.22f * (1f - reloadProgress);
            ps.pushPose();
            ps.translate(0f, yOff, 0f);
            PoseStack.Pose mPose = ps.last();
            cylinder(solid, mPose, 0f, 0.00f, 0f, 0.034f, 0.034f, 0.18f, 8, v.primary, light, overlay);
            cylinder(solid, mPose, 0f, 0.07f, 0f, 0.040f, 0.040f, 0.032f, 8, v.accent, light, overlay);
            cylinder(solid, mPose, 0f, 0.18f, 0f, 0.034f, 0.004f, 0.115f, 8, v.warhead, light, overlay);
            // Missile collar stabilizer fins
            for (int f = 0; f < 4; f++) {
                float a = (float) (f * Math.PI * 0.5 + Math.PI * 0.25);
                float fx = Mth.cos(a) * 0.038f;
                float fz = Mth.sin(a) * 0.038f;
                box(solid, mPose, fx - 0.011f, 0.02f, fz - 0.011f, fx + 0.011f, 0.08f, fz + 0.011f, v.secondary, light, overlay);
            }
            ps.popPose();
        } else {
            // Empty launch tube dark recess when missile is cooling down
            cylinder(solid, ps.last(), 0f, 0.01f, 0f, 0.028f, 0.028f, 0.04f, 8, 0x101216, light, overlay);
        }
        ps.popPose();

        // 5. Gimbaled twin exhaust nozzle bells
        float bellTilt = thrusting ? -18f : hovering ? -8f : -5f;
        for (int s : new int[]{-1, 1}) {
            ps.pushPose();
            ps.translate(s * 0.165f, -0.19f, 0.125f);
            ps.mulPose(Axis.XP.rotationDegrees(bellTilt));
            ps.mulPose(Axis.ZP.rotationDegrees(s * 7f));
            cylinder(solid, ps.last(), 0f, -0.075f, 0f, 0.072f, 0.052f, 0.075f, 8, v.dark, light, overlay);
            cylinder(solid, ps.last(), 0f, -0.078f, 0f, 0.074f, 0.074f, 0.015f, 8, v.accent, light, overlay);
            ps.popPose();
        }

        // 6. Emissive beacon LEDs, hot dorsal launch tube throat, + active plasma thrust plumes
        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        int beaconColor;
        if (tubeHeat > 0.2f) {
            beaconColor = 0xFFFF5A28;
        } else if (reloadProgress > 0.01f && !missileArmed) {
            int pulse = (int) (180 + 75 * Mth.sin(time * 0.65f));
            beaconColor = (pulse << 24) | 0x4CE6FF;
        } else {
            beaconColor = missileArmed ? 0xFF42F59B : (thrusting || hovering ? 0xFF56D8FF : 0xFFFF9038);
        }
        box(glow, pose, -0.025f, -0.02f, 0.232f, 0.025f, 0.03f, 0.242f, beaconColor, LightTexture.FULL_BRIGHT, overlay);

        if (tubeHeat > 0.02f) {
            int alpha = Math.round(tubeHeat * 225f);
            int heatColor = (alpha << 24) | 0xFF6A1E;
            ps.pushPose();
            ps.translate(0f, 0.27f, 0.155f);
            ps.mulPose(Axis.XP.rotationDegrees(10f));
            cylinder(glow, ps.last(), 0f, 0.015f, 0f, 0.026f, 0.032f, 0.052f, 8, heatColor, LightTexture.FULL_BRIGHT, overlay);
            ps.popPose();
        }

        if (thrusting || hovering) {
            float length = thrusting ? 0.52f + 0.16f * Mth.sin(time * 2.7f) : 0.26f + 0.07f * Mth.sin(time * 2.1f);
            float coreRad = thrusting ? 0.042f : 0.032f;
            float sheathRad = thrusting ? 0.068f : 0.050f;
            for (int s : new int[]{-1, 1}) {
                ps.pushPose();
                ps.translate(s * 0.165f, -0.19f, 0.125f);
                ps.mulPose(Axis.XP.rotationDegrees(bellTilt));
                ps.mulPose(Axis.ZP.rotationDegrees(s * 7f));
                PoseStack.Pose gPose = ps.last();
                // Bright inner white-cyan core cone pointing downward
                coneDown(glow, gPose, 0f, -0.07f, 0f, coreRad, length * 0.85f, 8, 0xF5D8FAFF);
                // Outer amber/cobalt jetpack flame sheath
                coneDown(glow, gPose, 0f, -0.07f, 0f, sheathRad, length, 8,
                        thrusting ? 0xB8FFA03A : 0x985AC8FF);
                ps.popPose();
            }
        }
    }

    private static void coneDown(VertexConsumer out, PoseStack.Pose pose, float cx, float topY, float cz,
                                 float radius, float height, int sides, int argb) {
        int a = (argb >>> 24) & 255;
        int r = (argb >>> 16) & 255;
        int g = (argb >>> 8) & 255;
        int b = argb & 255;
        Matrix4f m = pose.pose();
        Matrix3f nm = pose.normal();
        float tipY = topY - height;
        for (int i = 0; i < sides; i++) {
            double a0 = i * Math.PI * 2.0 / sides;
            double a1 = (i + 1) * Math.PI * 2.0 / sides;
            float x0 = cx + (float) Math.cos(a0) * radius;
            float z0 = cz + (float) Math.sin(a0) * radius;
            float x1 = cx + (float) Math.cos(a1) * radius;
            float z1 = cz + (float) Math.sin(a1) * radius;
            float nx = (float) Math.cos((a0 + a1) * 0.5);
            float nz = (float) Math.sin((a0 + a1) * 0.5);
            out.vertex(m, x0, topY, z0).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(nm, nx, 0, nz).endVertex();
            out.vertex(m, x1, topY, z1).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(nm, nx, 0, nz).endVertex();
            out.vertex(m, cx, tipY, cz).color(r, g, b, Math.min(a, 60)).uv(0.5f, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(nm, nx, -1, nz).endVertex();
            out.vertex(m, cx, tipY, cz).color(r, g, b, Math.min(a, 60)).uv(0.5f, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(nm, nx, -1, nz).endVertex();
        }
    }

    public static void cylinder(VertexConsumer out, PoseStack.Pose pose, float cx, float baseY, float cz,
                                float rBottom, float rTop, float height, int sides, int rgb, int light, int overlay) {
        int r = (rgb >>> 16) & 255;
        int g = (rgb >>> 8) & 255;
        int b = rgb & 255;
        Matrix4f m = pose.pose();
        Matrix3f nm = pose.normal();
        float topY = baseY + height;
        for (int i = 0; i < sides; i++) {
            double a0 = i * Math.PI * 2.0 / sides;
            double a1 = (i + 1) * Math.PI * 2.0 / sides;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float nx = (c0 + c1) * 0.5f, nz = (s0 + s1) * 0.5f;
            float len = Math.max(0.001f, Mth.sqrt(nx * nx + nz * nz));
            nx /= len; nz /= len;
            // Side wall
            out.vertex(m, cx + c0 * rBottom, baseY, cz + s0 * rBottom).color(r, g, b, 255).uv(0, 1).overlayCoords(overlay).uv2(light).normal(nm, nx, 0, nz).endVertex();
            out.vertex(m, cx + c1 * rBottom, baseY, cz + s1 * rBottom).color(r, g, b, 255).uv(1, 1).overlayCoords(overlay).uv2(light).normal(nm, nx, 0, nz).endVertex();
            out.vertex(m, cx + c1 * rTop, topY, cz + s1 * rTop).color(r, g, b, 255).uv(1, 0).overlayCoords(overlay).uv2(light).normal(nm, nx, 0, nz).endVertex();
            out.vertex(m, cx + c0 * rTop, topY, cz + s0 * rTop).color(r, g, b, 255).uv(0, 0).overlayCoords(overlay).uv2(light).normal(nm, nx, 0, nz).endVertex();
            // Top cap triangle fan quad
            if (rTop > 0.002f) {
                out.vertex(m, cx, topY, cz).color(r, g, b, 255).uv(0.5f, 0.5f).overlayCoords(overlay).uv2(light).normal(nm, 0, 1, 0).endVertex();
                out.vertex(m, cx + c0 * rTop, topY, cz + s0 * rTop).color(r, g, b, 255).uv(0, 0).overlayCoords(overlay).uv2(light).normal(nm, 0, 1, 0).endVertex();
                out.vertex(m, cx + c1 * rTop, topY, cz + s1 * rTop).color(r, g, b, 255).uv(1, 0).overlayCoords(overlay).uv2(light).normal(nm, 0, 1, 0).endVertex();
                out.vertex(m, cx, topY, cz).color(r, g, b, 255).uv(0.5f, 0.5f).overlayCoords(overlay).uv2(light).normal(nm, 0, 1, 0).endVertex();
            }
            // Bottom cap
            if (rBottom > 0.002f) {
                out.vertex(m, cx, baseY, cz).color(r, g, b, 255).uv(0.5f, 0.5f).overlayCoords(overlay).uv2(light).normal(nm, 0, -1, 0).endVertex();
                out.vertex(m, cx + c1 * rBottom, baseY, cz + s1 * rBottom).color(r, g, b, 255).uv(1, 0).overlayCoords(overlay).uv2(light).normal(nm, 0, -1, 0).endVertex();
                out.vertex(m, cx + c0 * rBottom, baseY, cz + s0 * rBottom).color(r, g, b, 255).uv(0, 0).overlayCoords(overlay).uv2(light).normal(nm, 0, -1, 0).endVertex();
                out.vertex(m, cx, baseY, cz).color(r, g, b, 255).uv(0.5f, 0.5f).overlayCoords(overlay).uv2(light).normal(nm, 0, -1, 0).endVertex();
            }
        }
    }

    public static void box(VertexConsumer out, PoseStack.Pose pose, float x0, float y0, float z0,
                           float x1, float y1, float z1, int rgb, int light, int overlay) {
        int a = (rgb >>> 24) == 0 ? 255 : (rgb >>> 24) & 255;
        int r = (rgb >>> 16) & 255;
        int g = (rgb >>> 8) & 255;
        int b = rgb & 255;
        Matrix4f m = pose.pose();
        Matrix3f nm = pose.normal();
        quad(out, m, nm, new Vector3f(0, 1, 0), r, g, b, a, light, overlay, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        quad(out, m, nm, new Vector3f(0, -1, 0), r, g, b, a, light, overlay, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        quad(out, m, nm, new Vector3f(0, 0, 1), r, g, b, a, light, overlay, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
        quad(out, m, nm, new Vector3f(0, 0, -1), r, g, b, a, light, overlay, x0, y1, z0, x1, y1, z0, x1, y0, z0, x0, y0, z0);
        quad(out, m, nm, new Vector3f(-1, 0, 0), r, g, b, a, light, overlay, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
        quad(out, m, nm, new Vector3f(1, 0, 0), r, g, b, a, light, overlay, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
    }

    private static void quad(VertexConsumer out, Matrix4f m, Matrix3f nm, Vector3f n, int r, int g, int b, int a,
                             int light, int overlay,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3) {
        out.vertex(m, x0, y0, z0).color(r, g, b, a).uv(0, 0).overlayCoords(overlay).uv2(light).normal(nm, n.x, n.y, n.z).endVertex();
        out.vertex(m, x1, y1, z1).color(r, g, b, a).uv(0, 1).overlayCoords(overlay).uv2(light).normal(nm, n.x, n.y, n.z).endVertex();
        out.vertex(m, x2, y2, z2).color(r, g, b, a).uv(1, 1).overlayCoords(overlay).uv2(light).normal(nm, n.x, n.y, n.z).endVertex();
        out.vertex(m, x3, y3, z3).color(r, g, b, a).uv(1, 0).overlayCoords(overlay).uv2(light).normal(nm, n.x, n.y, n.z).endVertex();
    }
}
