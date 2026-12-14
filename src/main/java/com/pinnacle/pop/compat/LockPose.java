package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.BladeLock;
import com.pinnacle.pop.item.SaberItem;
import net.minecraft.util.Mth;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.GuardAnimation;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import static com.pinnacle.pop.compat.SaberStance.rotate;

/** Brace against the crossing, compress into the beat, then wrench the blades apart. */
final class LockPose extends GuardAnimation {
    static AnimationAccessor<LockPose> pose;

    LockPose(AnimationAccessor<LockPose> id) { super(.075f, id, Armatures.BIPED); }

    @Override public void loadAnimation() { animationClip = Animations.BIPED_IDLE.get().getAnimationClip(); }

    @Override public float getPlaySpeed(LivingEntityPatch<?> patch, DynamicAnimation animation) {
        return getTotalTime() * 20 / BladeLock.DURATION;
    }

    @Override public void modifyPose(DynamicAnimation anim, Pose pose, LivingEntityPatch<?> patch, float time, float partial) {
        super.modifyPose(anim, pose, patch, time, partial);
        float t = Mth.clamp(time / getTotalTime(), 0, 1);
        float strain = Mth.sin(Mth.PI * t);
        float shiver = .027f * Mth.sin(88 * t) * strain;
        float release = Mth.clamp((t - .86f) * 7, 0, 1);
        float lean = .035f + .065f * strain - release * .26f;
        rotate(pose, "Torso", lean, -.24f, -.08f);
        rotate(pose, "Chest", shiver, .12f, .08f);
        rotate(pose, "Head", -lean, .12f, 0);
        rotate(pose, "Thigh_R", -.28f, .19f, .17f);
        rotate(pose, "Leg_R", .35f, 0, 0);
        rotate(pose, "Thigh_L", .2f, -.22f, -.22f);
        rotate(pose, "Arm_R", -.64f + shiver, -.15f, -.09f);
        rotate(pose, "Hand_R", -.88f - .04f * strain, 0, 0);
        rotate(pose, "Tool_R", .34f + shiver, -.43f + .38f * release, -.14f);
        if (patch.getOriginal().getOffhandItem().getItem() instanceof SaberItem) {
            rotate(pose, "Arm_L", .49f, 0, .52f);
            rotate(pose, "Tool_L", -.54f, -1.17f, .35f);
        } else {
            rotate(pose, "Arm_L", -.65f, .39f, -.12f);
            rotate(pose, "Hand_L", -.87f, .28f, .21f);
        }
    }
}
