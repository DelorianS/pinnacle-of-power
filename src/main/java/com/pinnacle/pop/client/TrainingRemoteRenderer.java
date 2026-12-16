package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.trials.TrainingRemote;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Ceramic vanes float on a rotating brass gimbal. The lens tracks its student independently. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TrainingRemoteRenderer extends EntityRenderer<TrainingRemote> {
    private static final ResourceLocation SHEET = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID, "textures/entity/training_remote.png");
    private static final int NONE = OverlayTexture.NO_OVERLAY;
    private final ModelPart hub, vane, eye, charge, blue, orange;

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TrainingRemote.REMOTE.get(), TrainingRemoteRenderer::new);
        event.registerEntityRenderer(TrainingRemote.PULSE.get(), PulseRenderer::new);
    }

    private TrainingRemoteRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .41f;
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("hub", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7, -7, -7.5f, 14, 14, 15)
                .texOffs(64, 0).addBox(-6, -8, -6, 12, 16, 12)
                .texOffs(0, 32).addBox(-6, -6, -9, 12, 12, 18)
                .texOffs(64, 32).addBox(-6, -6, -10, 12, 12, 3, new CubeDeformation(.05f))
                .texOffs(96, 32).addBox(-5, -5, -10.6f, 10, 10, 3)
                .texOffs(0, 96).addBox(-4, -4, 8, 8, 8, 2), PartPose.ZERO);
        root.addOrReplaceChild("vane", CubeListBuilder.create()
                .texOffs(58, 84).addBox(-2.5f, -1, -2.5f, 5, 4, 5)
                .texOffs(100, 64).addBox(-3, -.95f, -3.5f, 6, 2, 7)
                .texOffs(0, 64).addBox(-5.5f, -3, -7, 11, 3, 14)
                .texOffs(52, 64).addBox(-4.5f, -5, -6, 9, 2, 12)
                .texOffs(0, 84).addBox(-4, -4, -9, 8, 4, 4)
                .texOffs(28, 84).addBox(-2.5f, -6, -5, 5, 1, 8)
                .texOffs(82, 84).addBox(-4, -2.5f, 6, 8, 2, 2)
                .texOffs(108, 84).addBox(-1.5f, -5.3f, 3, 3, 1, 3), PartPose.ZERO);
        for (int i = 0; i < 2; i++) {
            root.addOrReplaceChild("eye" + i, CubeListBuilder.create().texOffs(64 + i*20, 48)
                    .addBox(-4, -4, -11, 8, 8, 1), PartPose.ZERO);
            root.addOrReplaceChild("bar" + i, CubeListBuilder.create().texOffs(106, 48 + i*4)
                    .addBox(-2, -2, -9.3f, 4, 1, 1), PartPose.ZERO);
        }
        ModelPart rig = LayerDefinition.create(mesh, 128, 128).bakeRoot();
        hub = rig.getChild("hub");
        vane = rig.getChild("vane");
        eye = rig.getChild("eye0");
        charge = rig.getChild("eye1");
        blue = rig.getChild("bar0");
        orange = rig.getChild("bar1");
    }

    @Override public ResourceLocation getTextureLocation(TrainingRemote entity) { return SHEET; }

    private static void face(PoseStack pose, Vec3 direction) {
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(-direction.x, -direction.z)));
        pose.mulPose(Axis.XP.rotation((float) Math.atan2(direction.y, direction.horizontalDistance())));
    }

    @Override public void render(TrainingRemote remote, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        var student = remote.student();
        if (student == null) return;
        float time = remote.tickCount + partial;
        float extension = remote.extension(partial);
        boolean local = student == Minecraft.getInstance().player;
        float tint = local ? 1 : .56f;
        int lit = local ? LightTexture.FULL_BRIGHT : light;
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(SHEET));
        pose.pushPose();
        pose.translate(0, .54, 0);
        face(pose, student.getEyePosition(partial).subtract(remote.getPosition(partial).add(0, .54, 0)));
        pose.scale(-.625f, -.625f, .625f);
        hub.render(pose, out, light, NONE, tint, tint, tint, 1);
        pose.pushPose();
        float breathe = Mth.sin(time * .16f) * .035f;
        float aperture = .74f + extension * .26f + breathe;
        pose.scale(aperture, aperture, 1);
        (remote.open() ? eye : charge).render(pose, out, lit, NONE, tint, tint, tint, 1);
        pose.popPose();

        pose.mulPose(Axis.ZP.rotation(.71f + time * .012f + extension * .72f));
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.translate(0, (-7 - 1.9f * extension - breathe) / 16f, 0);
            pose.mulPose(Axis.XP.rotation(.04f - extension * .31f));
            vane.render(pose, out, light, NONE, tint, tint, tint, 1);
            (remote.open() ? blue : orange).render(pose, out, lit, NONE, tint, tint, tint, 1);
            pose.popPose();
            pose.mulPose(Axis.ZP.rotationDegrees(90));
        }
        pose.popPose();
    }

    private static final class PulseRenderer extends EntityRenderer<TrainingRemote.Pulse> {
        private final ModelPart outgoing, returning;

        private PulseRenderer(EntityRendererProvider.Context context) {
            super(context);
            var mesh = new MeshDefinition();
            for (int i = 0; i < 2; i++) {
                mesh.getRoot().addOrReplaceChild("pulse" + i, CubeListBuilder.create()
                        .texOffs(24 + i*24, 96).addBox(-2, -2, -2, 4, 4, 4)
                        .texOffs(72 + i*26, 96).addBox(-1, -1, 1, 2, 2, 9), PartPose.ZERO);
            }
            var rig = LayerDefinition.create(mesh, 128, 128).bakeRoot();
            outgoing = rig.getChild("pulse1");
            returning = rig.getChild("pulse0");
        }

        @Override public ResourceLocation getTextureLocation(TrainingRemote.Pulse pulse) { return SHEET; }

        @Override public void render(TrainingRemote.Pulse pulse, float yaw, float partial, PoseStack pose,
                                     MultiBufferSource buffers, int light) {
            pose.pushPose();
            face(pose, pulse.getDeltaMovement());
            pose.mulPose(Axis.ZP.rotation((pulse.tickCount + partial) * .16f));
            (pulse.getOwner() instanceof Player ? returning : outgoing).render(pose,
                    buffers.getBuffer(RenderType.entityCutoutNoCull(SHEET)), LightTexture.FULL_BRIGHT, NONE);
            pose.popPose();
        }
    }
}
