package com.pinnacle.pop.client.jetpack;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.client.fx.WishScene;
import com.pinnacle.pop.client.compat.FirstPersonCompat;
import com.pinnacle.pop.item.JetpackItem;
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

/** Claims {@link JetpackLayer} inside Epic Fight so the 3D jetpack tracks the animated torso joint. */
public final class EpicFightJetpackCompat {
    public static void register() {
        PatchedLivingEntityRenderer.claimLayer(JetpackLayer.class, EpicFightJetpackLayer::new);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static final class EpicFightJetpackLayer extends PatchedLayer<LivingEntity, LivingEntityPatch<LivingEntity>,
            HumanoidModel<LivingEntity>, JetpackLayer<LivingEntity, HumanoidModel<LivingEntity>>> {
        @Override
        protected void renderLayer(LivingEntityPatch<LivingEntity> patch, LivingEntity entity,
                                   JetpackLayer<LivingEntity, HumanoidModel<LivingEntity>> vanillaLayer,
                                   PoseStack ps, MultiBufferSource buffers, int packedLight,
                                   OpenMatrix4f[] poses, float bob, float yRot, float xRot, float partialTicks) {
            ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
            var sabers = WishScene.sabers(entity);
            if ((sabers.isEmpty() && !(chest.getItem() instanceof JetpackItem)) || poses == null) return;
            if (FirstPersonCompat.shouldHideInFirstPerson(entity)) return;
            var rig = patch.getArmature();
            int idx = rig != null && rig.hasJoint("Chest") ? rig.searchJointByName("Chest").getId() : 8;
            if (idx < 0 || idx >= poses.length) return;

            OpenMatrix4f mat = new OpenMatrix4f()
                    .scale(new Vec3f(-1f, -1f, 1f))
                    .translate(new Vec3f(0f, -0.45f, 0.01f))
                    .mulFront(poses[idx]);
            ps.pushPose();
            MathUtils.mulStack(ps, mat);
            if (!sabers.isEmpty()) WishScene.harness(ps,buffers,sabers,entity,partialTicks);
            else JetpackRenderer.renderOnBack(ps, buffers, packedLight, LivingEntityRenderer.getOverlayCoords(entity, 0f),
                    entity, chest, partialTicks);
            ps.popPose();
        }
    }

    private EpicFightJetpackCompat() {}
}
