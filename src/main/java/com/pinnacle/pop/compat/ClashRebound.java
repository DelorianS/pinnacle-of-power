package com.pinnacle.pop.compat;

import net.minecraft.util.Mth;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.GuardAnimation;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import static com.pinnacle.pop.compat.SaberStance.rotate;

/** Brief compression at the crossing, shoulder recoil, then a damped return to guard. */
final class ClashRebound extends GuardAnimation {
    static AnimationAccessor<ClashRebound> single, paired;
    private final boolean twin;

    ClashRebound(AnimationAccessor<ClashRebound> id, boolean twin) {
        super(.055f, id, Armatures.BIPED);
        this.twin = twin;
    }

    @Override public void loadAnimation() {
        animationClip = (twin ? Animations.SWORD_DUAL_GUARD_HIT : Animations.LONGSWORD_GUARD_ACTIVE_HIT1)
                .get().getAnimationClip();
    }

    @Override public float getPlaySpeed(LivingEntityPatch<?> patch, DynamicAnimation animation) {
        return super.getPlaySpeed(patch,animation)*com.pinnacle.pop.combat.BladeLock.speed(patch.getOriginal());
    }

    @Override public void modifyPose(DynamicAnimation anim, Pose pose, LivingEntityPatch<?> patch, float time, float partial) {
        super.modifyPose(anim, pose, patch, time, partial);
        float t = Mth.clamp(time / getTotalTime(), 0, 1);
        float press = (1 - t) * (1 - t);
        float recoil = Mth.sin(1.72f * Mth.PI * t) * (1 - t);
        float vibration = .041f * Mth.sin(t * 57) * press;
        rotate(pose, "Torso", .37f * recoil, -.39f * recoil, -.16f * recoil);
        rotate(pose, "Chest", vibration - .16f * press, .26f * press, 0);
        rotate(pose, "Head", -.25f * recoil, .31f * recoil - .21f * press, .12f * recoil);
        if (patch.getOriginal().getMainHandItem().getItem() instanceof com.pinnacle.pop.item.SaberItem saber) {
            switch (saber.design) {
                case VESPER -> {
                    rotate(pose, "Torso", 0, -.43f * recoil, -.19f * press);
                    rotate(pose, "Tool_R", .27f * recoil, -1.57f * Mth.sin(t * Mth.PI), 0);
                }
                case SOLSTICE, DARKSABER -> {
                    rotate(pose, "Hand_R", .32f * recoil, .28f * press, 0);
                    rotate(pose, "Tool_R", -.66f * recoil, .48f * press, vibration);
                    if (!twin) rotate(pose, "Arm_L", .52f * recoil, 0, .38f * press);
                }
                default -> {}
            }
        }
        if (twin) {
            rotate(pose, "Arm_L", .34f * press, .18f * recoil, .37f * press);
            rotate(pose, "Tool_L", -.31f * recoil, -.44f * press, vibration);
            rotate(pose, "Tool_R", .28f * recoil, .42f * press, -vibration);
        }
    }
}
