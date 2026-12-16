package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.trials.ScoutDroid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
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
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Kestrel's ceramic shell carries two independently banking ducted fans and a nodding sensor mask. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ScoutDroidRenderer extends EntityRenderer<ScoutDroid> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID, "textures/entity/scout_droid.png");
    private static final int OVERLAY = OverlayTexture.NO_OVERLAY;
    private static final int GLOW = LightTexture.FULL_BRIGHT;
    private final ModelPart hull, crown, sensor, eyes, signal, fan, guard, tips, plus;

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ScoutDroid.TYPE.get(), ScoutDroidRenderer::new);
    }

    private ScoutDroidRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .19f;
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("hull", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6, -3, -4, 12, 7, 10)
                .texOffs(46, 0).addBox(-5, -5, -5, 10, 3, 10)
                .texOffs(88, 0).addBox(-4, 4, -3, 8, 2, 7)
                .texOffs(0, 20).addBox(-5, -2, 6, 10, 5, 2)
                .texOffs(28, 20).addBox(-3, -1, 7.8f, 6, 3, 1)
                .texOffs(44, 20).addBox(3, -8, 3, 1, 4, 1)
                .texOffs(50, 20).addBox(-9, -.8f, .5f, 18, 2, 2)
                .texOffs(94, 20).addBox(-1, 5, 0, 2, 2, 2), PartPose.ZERO);
        root.addOrReplaceChild("crown", CubeListBuilder.create()
                .texOffs(0, 30).addBox(-2, -5.3f, -5.2f, 4, 2, 11)
                .texOffs(32, 30).addBox(-2, 3.2f, 5.12f, 4, 1, 1), PartPose.ZERO);
        root.addOrReplaceChild("signal", CubeListBuilder.create()
                .texOffs(44, 30).addBox(-2, 0, 8.05f, 4, 1, 1)
                .texOffs(56, 30).addBox(2.5f, -9, 2.5f, 2, 1, 2), PartPose.ZERO);
        root.addOrReplaceChild("sensor", CubeListBuilder.create()
                .texOffs(0, 46).addBox(-5.5f, -3, -2, 11, 6, 4)
                .texOffs(32, 46).addBox(-4.5f, -2, -3, 9, 4, 1)
                .texOffs(54, 46).addBox(-2.5f, 3, -1, 5, 1, 3), PartPose.ZERO);
        root.addOrReplaceChild("eyes", CubeListBuilder.create()
                .texOffs(72, 46).addBox(-3, -1, -3.12f, 2, 2, 1)
                .texOffs(72, 46).addBox(1, -1, -3.12f, 2, 2, 1), PartPose.ZERO);
        root.addOrReplaceChild("plus", CubeListBuilder.create()
                .texOffs(80, 46).addBox(-1.5f, -.5f, -3.14f, 3, 1, 1)
                .texOffs(90, 46).addBox(-.5f, -1.5f, -3.16f, 1, 3, 1), PartPose.ZERO);
        var guardShape = CubeListBuilder.create()
                .texOffs(0, 60).addBox(-1.5f, -1, -1.5f, 3, 3, 3)
                .texOffs(14, 60).addBox(-4, .65f, -.5f, 8, 1, 1);
        var marks = CubeListBuilder.create();
        for (int s : new int[]{-1, 1}) {
            guardShape.texOffs(36, 60).addBox(-3, -1.5f, 4.5f*s-.5f, 6, 3, 1)
                    .texOffs(52, 60).addBox(4.5f*s-.5f, -1.5f, -3, 1, 3, 6);
            marks.texOffs(68, 60).addBox(-1, -1.65f, 4.6f*s-.5f, 2, 3, 1);
            for (int t : new int[]{-1, 1})
                guardShape.texOffs(78, 60).addBox(3.5f*s-1, -1.37f, 3.5f*t-1, 2, 3, 2);
        }
        root.addOrReplaceChild("guard", guardShape, PartPose.ZERO);
        root.addOrReplaceChild("tips", marks, PartPose.ZERO);
        root.addOrReplaceChild("fan", CubeListBuilder.create()
                .texOffs(0, 72).addBox(-4, -.5f, -.5f, 8, 1, 1)
                .texOffs(20, 72).addBox(-.5f, -.5f, -4, 1, 1, 8)
                .texOffs(40, 72).addBox(-1, -1, -1, 2, 2, 2), PartPose.ZERO);

        var rig = LayerDefinition.create(mesh, 128, 128).bakeRoot();
        hull = rig.getChild("hull");
        crown = rig.getChild("crown");
        signal = rig.getChild("signal");
        sensor = rig.getChild("sensor");
        eyes = rig.getChild("eyes");
        plus = rig.getChild("plus");
        guard = rig.getChild("guard");
        tips = rig.getChild("tips");
        fan = rig.getChild("fan");
    }

    @Override public ResourceLocation getTextureLocation(ScoutDroid entity) { return TEXTURE; }

    private static void painted(ModelPart part, PoseStack stack, VertexConsumer out, int light, int color) {
        part.render(stack, out, light, OVERLAY, (color >> 16 & 255) / 255f,
                (color >> 8 & 255) / 255f, (color & 255) / 255f, 1);
    }

    @Override public void render(ScoutDroid scout, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        var owner = scout.owner();
        var mc = Minecraft.getInstance();
        if (owner == null || mc.player == null || owner.isInvisibleTo(mc.player)) return;
        Vec3 pos = scout.getPosition(partial).add(0, .26, 0);
        if (mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(pos) < .56) return;
        int paint = switch (scout.paint()) {
            case 2 -> 0xFF903E;
            case 3 -> 0xBD83FF;
            default -> 0x4BDEFC;
        };
        float pulse = scout.healing(partial);
        int lightColor = pulse > .15f ? 0x66FFBA : paint;
        float time = scout.tickCount + partial + (scout.getId() & 31);
        float roll = Mth.sin(time*.13f) * .04f;
        float bearing = Mth.rotLerp(partial, owner.yBodyRotO, owner.yBodyRot);
        Vec3 toOwner = owner.getEyePosition(partial).subtract(pos);
        float look = Mth.rotLerp(pulse, bearing, (float)Math.toDegrees(Math.atan2(-toOwner.x, toOwner.z)));
        float speed = (float)Math.min(1, Math.sqrt(scout.distanceToSqr(scout.xo, scout.yo, scout.zo))*3);
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        pose.pushPose();
        pose.translate(0, .26 + Mth.sin(time*.17f)*.045, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - look));
        pose.scale(-.44f, -.44f, .44f);
        pose.mulPose(Axis.XP.rotation(-.22f*speed));
        pose.mulPose(Axis.ZP.rotation(roll));
        hull.render(pose, out, light, OVERLAY);
        painted(crown, pose, out, light, paint);
        painted(signal, pose, out, GLOW, lightColor);

        pose.pushPose();
        pose.translate(0, 0, -5.5f/16);
        pose.mulPose(Axis.YP.rotation(Mth.sin(time*.071f) * .22f * (1-speed)));
        pose.mulPose(Axis.XP.rotation(.065f*Mth.cos(time*.12f) - .24f*pulse));
        sensor.render(pose, out, light, OVERLAY);
        if (pulse > .15f) painted(plus, pose, out, GLOW, lightColor);
        else {
            pose.scale(1, Mth.clamp(Math.abs(time % 91 - 4)*.65f, .22f, 1), 1);
            painted(eyes, pose, out, GLOW, lightColor);
        }
        pose.popPose();

        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(side * 11f/16, -1f/16, 1f/16);
            pose.mulPose(Axis.ZP.rotation(-roll + side * .11f));
            guard.render(pose, out, light, OVERLAY);
            painted(tips, pose, out, light, paint);
            pose.translate(0, -1.15f/16, 0);
            pose.mulPose(Axis.YP.rotation(side*time*.48f));
            fan.render(pose, out, light, OVERLAY);
            pose.popPose();
        }
        pose.popPose();
        super.render(scout, yaw, partial, pose, buffers, light);
    }
}
