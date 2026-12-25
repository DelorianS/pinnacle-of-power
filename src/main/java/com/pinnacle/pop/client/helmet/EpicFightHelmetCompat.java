package com.pinnacle.pop.client.helmet;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.client.fx.WishScene;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import yesman.epicfight.api.utils.math.MathUtils;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.client.renderer.patched.entity.PatchedLivingEntityRenderer;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** Claims {@link HelmetLayer} inside Epic Fight so custom 3D helmets track the animated head joint. */
public final class EpicFightHelmetCompat {
    public static void register() {
        PatchedLivingEntityRenderer.claimLayer(HelmetLayer.class, EpicFightHelmetLayer::new);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static final class EpicFightHelmetLayer extends PatchedLayer<LivingEntity, LivingEntityPatch<LivingEntity>,
            HumanoidModel<LivingEntity>, HelmetLayer<LivingEntity, HumanoidModel<LivingEntity>>> {
        @Override
        protected void renderLayer(LivingEntityPatch<LivingEntity> patch, LivingEntity entity,
                                   HelmetLayer<LivingEntity, HumanoidModel<LivingEntity>> vanillaLayer,
                                   PoseStack ps, MultiBufferSource buffers, int packedLight,
                                   OpenMatrix4f[] poses, float bob, float yRot, float xRot, float partialTicks) {
            ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
            var mask = WishScene.mask(entity);
            if ((mask.isEmpty() && !HelmetRenderer.supports(head)) || poses == null || poses.length <= 9) return;

            OpenMatrix4f mat = new OpenMatrix4f()
                    .scale(new Vec3f(-1f, -1f, 1f))
                    .mulFront(poses[9])
                    .translate(0f, 0.02f, 0f);
            ps.pushPose();
            MathUtils.mulStack(ps, mat);
            if (entity.isBaby()) {
                ps.translate(0f, -1.2f, 0f);
                ps.scale(1.6f, 1.6f, 1.6f);
            }
            if (!mask.isEmpty()) WishScene.mask(ps,buffers,mask,!head.isEmpty());
            else HelmetRenderer.renderOnHead(ps, buffers, packedLight, LivingEntityRenderer.getOverlayCoords(entity, 0f), head);
            ps.popPose();
        }
    }

    private EpicFightHelmetCompat() {}
}
