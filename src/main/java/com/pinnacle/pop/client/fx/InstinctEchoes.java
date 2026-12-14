package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Independent models let the strike echoes animate without changing the live Epic Fight pose. */
final class InstinctEchoes {
    private static final List<Echo> echoes = new ArrayList<>();
    private static PlayerModel<AbstractClientPlayer> wide, slim;

    private static final class Echo {
        final ResourceLocation skin;
        final boolean thin;
        final Vec3 pos, travel;
        final float yaw;
        final int side, life;
        final boolean punch;
        int age;

        Echo(AbstractClientPlayer player, Vec3 pos, Vec3 travel, float yaw, int side, int life, boolean punch) {
            skin = player.getSkinTextureLocation();
            thin = "slim".equals(player.getModelName());
            this.pos = pos;
            this.travel = travel;
            this.yaw = yaw;
            this.side = side;
            this.life = life;
            this.punch = punch;
        }
    }

    static void add(Entity player, Vec3 pos, Vec3 travel, float yaw, int side, int life, boolean punch) {
        if (!(player instanceof AbstractClientPlayer caster) || player.isInvisible()) return;
        if (echoes.size() >= 48) echoes.remove(0);
        echoes.add(new Echo(caster, pos, travel, yaw, side, life, punch));
    }

    static void tick() { echoes.removeIf(e -> ++e.age >= e.life); }

    static void clear() {
        echoes.clear();
        wide = slim = null;
    }

    static void render(PoseStack ps, MultiBufferSource.BufferSource buffers, float partial, Vec3 camera) {
        if (echoes.isEmpty()) return;
        if (wide == null) {
            var models = Minecraft.getInstance().getEntityModels();
            wide = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER), false);
            slim = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        }
        for (Echo e : echoes) {
            float t = (e.age + partial) / e.life;
            float extend = 1 - (1 - t) * (1 - t) * (1 - t);
            Vec3 relative = e.pos.add(e.travel.scale(extend)).subtract(camera);
            if (relative.add(0, 1, 0).lengthSqr() < 1.15) continue;
            float alpha = (1 - t * t) * (e.punch ? 0.87f : 0.52f);
            var model = e.thin ? slim : wide;
            pose(model, e.side, e.punch, extend);
            ps.pushPose();
            ps.translate(relative.x, relative.y + 0.7, relative.z);
            ps.mulPose(Axis.YP.rotationDegrees(180 - e.yaw));
            ps.mulPose(Axis.ZP.rotation(e.side * (e.punch ? -0.09f : 0.32f) * extend));
            ps.mulPose(Axis.XP.rotation(e.punch ? -0.38f : -0.12f));
            ps.scale(-0.9375f, -0.9375f, 0.9375f);
            ps.translate(0, -0.75, 0);
            var type = RenderType.entityTranslucentEmissive(e.skin, false);
            model.renderToBuffer(ps, buffers.getBuffer(type), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    0.60f + 0.3f * t, 0.92f - 0.48f * t, 1, alpha);
            buffers.endBatch(type);
            var wash = RenderType.entityTranslucentEmissive(InstinctLight.WHITE, false);
            ps.scale(1.012f, 1.012f, 1.012f);
            model.renderToBuffer(ps, buffers.getBuffer(wash), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    .54f, .86f, 1, alpha * .32f);
            buffers.endBatch(wash);
            ps.popPose();
        }
    }

    private static void pose(PlayerModel<?> model, int side, boolean punch, float extend) {
        var lead = side > 0 ? model.rightArm : model.leftArm;
        var rear = side > 0 ? model.leftArm : model.rightArm;
        float twist = side * (punch ? 0.55f * extend : -0.35f);
        model.body.setRotation(0, twist, 0);
        model.head.setRotation(punch ? 0.24f : 0.06f, -twist * 0.3f, 0);
        lead.setRotation(punch ? -0.75f - 0.70f * extend : -0.58f, -side * 0.22f, side * 0.16f);
        rear.setRotation(punch ? 0.83f : 0.39f, 0, -side * 0.28f);
        model.rightArm.z = Mth.sin(twist) * 5;
        model.leftArm.z = -model.rightArm.z;
        model.rightLeg.setRotation(side * 0.59f, 0, 0.16f);
        model.leftLeg.setRotation(-side * 0.59f, 0, -0.16f);
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    private InstinctEchoes() {}
}
