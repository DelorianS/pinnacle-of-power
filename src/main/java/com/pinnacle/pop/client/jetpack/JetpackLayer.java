package com.pinnacle.pop.client.jetpack;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.client.fx.WishScene;
import com.pinnacle.pop.client.compat.FirstPersonCompat;
import com.pinnacle.pop.item.JetpackItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Renders the equipped 3D Mandalorian jetpack on players, armor stands, and humanoid mobs. */
public final class JetpackLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    public JetpackLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, T entity,
                       float limbSwing, float limbSwingAmount, float partialTicks,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        var sabers = WishScene.sabers(entity);
        if (sabers.isEmpty() && !(chest.getItem() instanceof JetpackItem)) return;
        if (FirstPersonCompat.shouldHideInFirstPerson(entity)) return;
        ps.pushPose();
        getParentModel().body.translateAndRotate(ps);
        if (!sabers.isEmpty()) WishScene.harness(ps,buffers,sabers,entity,partialTicks);
        else JetpackRenderer.renderOnBack(ps, buffers, light, LivingEntityRenderer.getOverlayCoords(entity, 0f), entity, chest, partialTicks);
        ps.popPose();
    }
}
