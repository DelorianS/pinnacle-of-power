package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.Droideka;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/**
 * GeckoLib model for the Droideka with procedural head tracking, alternating twin-blaster recoil,
 * and ground-speed-coupled rolling wheel spin.
 */
public final class DroidekaModel extends DefaultedEntityGeoModel<Droideka> {
    public DroidekaModel() {
        super(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "droideka"));
    }

    @Override
    public void setCustomAnimations(Droideka droid, long instanceId, AnimationState<Droideka> state) {
        super.setCustomAnimations(droid, instanceId, state);
        float partial = state.getPartialTick();

        if (droid.isRolling()) {
            CoreGeoBone wheel = getAnimationProcessor().getBone("wheel_root");
            if (wheel != null) {
                float angle = Mth.lerp(partial, droid.prevClientWheelAngle, droid.clientWheelAngle);
                wheel.setRotX(angle);
            }
            return;
        }

        EntityModelData modelData = state.getData(DataTickets.ENTITY_MODEL_DATA);
        CoreGeoBone head = getAnimationProcessor().getBone("head_stalk");
        if (head != null && modelData != null) {
            head.setRotY(head.getRotY() + Mth.clamp(modelData.netHeadYaw(), -40f, 40f) * Mth.DEG_TO_RAD * 0.55f);
            head.setRotX(head.getRotX() + Mth.clamp(modelData.headPitch(), -25f, 25f) * Mth.DEG_TO_RAD * 0.45f);
        }

        // Alternating left/right twin-blaster recoil kick
        float age = droid.tickCount + partial;
        float fireElapsed = age - droid.fireTick();
        if (fireElapsed >= 0f && fireElapsed < 5.5f) {
            float kick = Mth.sin(Math.min(1f, fireElapsed * 0.65f) * Mth.HALF_PI) * (float) Math.exp(-0.55f * Math.max(0f, fireElapsed - 0.8f));
            boolean left = droid.fireSide() > 0;
            CoreGeoBone arm = getAnimationProcessor().getBone(left ? "arm_l" : "arm_r");
            CoreGeoBone forearm = getAnimationProcessor().getBone(left ? "forearm_l" : "forearm_r");
            if (arm != null) arm.setRotX(arm.getRotX() - 0.24f * kick);
            if (forearm != null) forearm.setRotX(forearm.getRotX() + 0.16f * kick);
        }
    }
}
