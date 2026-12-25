package com.pinnacle.pop.client.helmet;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.client.fx.WishScene;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Renders the equipped Forged Helmet mesh on players, armor stands, and humanoid mobs. */
public final class HelmetLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    public HelmetLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, T entity,
                       float limbSwing, float limbSwingAmount, float partialTicks,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        var mask = WishScene.mask(entity);
        if (mask.isEmpty() && !HelmetRenderer.supports(head)) return;
        ps.pushPose();
        getParentModel().getHead().translateAndRotate(ps);
        if (!mask.isEmpty()) WishScene.mask(ps,buffers,mask,!head.isEmpty());
        else HelmetRenderer.renderOnHead(ps, buffers, light, LivingEntityRenderer.getOverlayCoords(entity, 0f), head);
        ps.popPose();
    }
}
