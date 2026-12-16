package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.item.BlasterItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.ClientEngine;
import yesman.epicfight.client.renderer.patched.entity.PatchedLivingEntityRenderer;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** Claims {@link DualBlasterLayer} inside Epic Fight so the paired left-hand blaster tracks {@code Tool_L}. */
public final class EpicFightDualBlasterCompat {
    public static void register() {
        PatchedLivingEntityRenderer.claimLayer(DualBlasterLayer.class, EpicFightDualBlasterLayer::new);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static final class EpicFightDualBlasterLayer extends PatchedLayer<LivingEntity, LivingEntityPatch<LivingEntity>,
            HumanoidModel<LivingEntity>, DualBlasterLayer<LivingEntity, HumanoidModel<LivingEntity>>> {
        @Override
        protected void renderLayer(LivingEntityPatch<LivingEntity> patch, LivingEntity entity,
                                   DualBlasterLayer<LivingEntity, HumanoidModel<LivingEntity>> vanillaLayer,
                                   PoseStack ps, MultiBufferSource buffers, int packedLight,
                                   OpenMatrix4f[] poses, float bob, float yRot, float xRot, float partialTicks) {
            if (!(entity instanceof Player player) || player.isInvisible() || poses == null) return;
            if (!(player.getMainHandItem().getItem() instanceof BlasterItem gun)
                    || !gun.dual || !player.getOffhandItem().isEmpty()) {
                return;
            }
            ItemStack offStack = DualBlasterClient.pairedOffhandStack();
            ClientEngine.getInstance().renderEngine.getItemRenderer(offStack)
                    .renderItemInHand(offStack, patch, InteractionHand.OFF_HAND, poses, buffers, ps, packedLight, partialTicks);
        }
    }

    private EpicFightDualBlasterCompat() {}
}
