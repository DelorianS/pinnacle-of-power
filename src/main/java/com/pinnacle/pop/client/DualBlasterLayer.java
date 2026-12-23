package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.item.BlasterItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;

/** Third-person layer that places the paired WESTAR-34 pistol in the offhand when wielding Dual WESTAR-34. */
public final class DualBlasterLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    public DualBlasterLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int packedLight, T entity,
                       float limbSwing, float limbSwingAmount, float partialTick,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        if (!(entity instanceof Player player) || player.isInvisible()) return;
        if (!(player.getMainHandItem().getItem() instanceof BlasterItem gun) || !gun.dual || !player.getOffhandItem().isEmpty()) {
            return;
        }
        // This layer calls ItemRenderer directly, bypassing the hand mixin.
        if (com.pinnacle.pop.client.compat.FirstPersonCompat.shouldHideInFirstPerson(player)) return;
        HumanoidArm offArm = player.getMainArm().getOpposite();
        ps.pushPose();
        getParentModel().translateToHand(offArm, ps);
        ps.mulPose(Axis.XP.rotationDegrees(-90f));
        ps.mulPose(Axis.YP.rotationDegrees(180f));
        boolean left = offArm == HumanoidArm.LEFT;
        ps.translate((left ? -1 : 1) / 16f, 0.125f, -0.625f);
        Minecraft.getInstance().getItemRenderer().renderStatic(
                player,
                DualBlasterClient.pairedOffhandStack(),
                left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                left,
                ps,
                buffers,
                player.level(),
                packedLight,
                net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                player.getId() + ItemDisplayContext.THIRD_PERSON_LEFT_HAND.ordinal()
        );
        ps.popPose();
    }
}
