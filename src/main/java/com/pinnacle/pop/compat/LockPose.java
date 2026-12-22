package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.BladeLock;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.registry.Sabers.Design;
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
    static AnimationAccessor<LockPose> pose, release;
    private final boolean victory;

    LockPose(AnimationAccessor<LockPose> id) { this(id, false); }

    LockPose(AnimationAccessor<LockPose> id, boolean victory) {
        super(victory ? .045f : .075f, id, Armatures.BIPED);
        this.victory = victory;
    }

    @Override public void loadAnimation() { animationClip = Animations.BIPED_IDLE.get().getAnimationClip(); }

    @Override public float getPlaySpeed(LivingEntityPatch<?> patch, DynamicAnimation animation) {
        return getTotalTime() * 20 / (victory ? 9 : BladeLock.DURATION);
    }

    @Override public void modifyPose(DynamicAnimation anim, Pose pose, LivingEntityPatch<?> patch, float time, float partial) {
        super.modifyPose(anim, pose, patch, time, partial);
        float t = Mth.clamp(time / getTotalTime(), 0, 1);
        var fighter = patch.getOriginal();
        if (!(fighter.getMainHandItem().getItem() instanceof SaberItem saber)) return;
        boolean paired = fighter.getOffhandItem().getItem() instanceof SaberItem;
        boolean staff = saber.design == Design.VESPER;
        boolean solo = saber.design == Design.SOLSTICE && !paired && !Meridian.dominion(saber) && saber.form!=com.pinnacle.pop.item.SaberForm.MERIDIAN;
        float age = t * BladeLock.DURATION;
        float beat = Mth.clamp(1 - Math.abs(age - BladeLock.BEAT) / 5f, 0, 1);
        float strain = victory ? 0 : Mth.sin(Mth.PI * t);
        float shiver = .027f * Mth.sin(88 * t) * strain;
        float drive = victory ? Mth.sin(Mth.PI * t) : beat * beat;
        float sweep = victory ? (float)Mth.smoothstep(t) : 0;
        float lean = .035f + .065f * strain - drive * (victory ? .34f : .085f);
        rotate(pose, "Torso", lean, -.24f, -.08f);
        rotate(pose, "Chest", shiver, .12f, .08f);
        rotate(pose, "Head", -lean, .12f, 0);
        rotate(pose, "Thigh_R", -.28f, .19f, .17f);
        rotate(pose, "Leg_R", .35f, 0, 0);
        rotate(pose, "Thigh_L", .2f, -.22f, -.22f);
        rotate(pose, "Arm_R", -.64f + shiver, -.15f, -.09f);
        rotate(pose, "Hand_R", -.88f - .04f * strain, 0, 0);
        rotate(pose, "Tool_R", .34f + shiver, -.43f + .38f * drive, -.14f);
        // Vesper pivots across the body, Solstice extends from a narrow fencing guard.
        float torque = staff ? -.43f : solo ? .31f : .19f;
        float push = torque * (strain - drive * 1.6f);
        rotate(pose, "Torso", -.08f * drive, push, -.28f * push);
        rotate(pose, "Head", .07f * drive, -.78f * push, .24f * push);
        rotate(pose, "Thigh_R", -.22f * drive, 0, -.1f * drive);
        rotate(pose, "Leg_R", .26f * drive, 0, 0);
        if (staff) {
            rotate(pose, "Arm_R", .21f * strain, -.34f * drive, -.34f);
            rotate(pose, "Hand_R", -.24f * strain, .22f * drive, 0);
            rotate(pose, "Arm_L", -.76f + .21f * strain, .48f, .09f);
            rotate(pose, "Hand_L", -.81f - .24f * strain, .22f, .14f);
            rotate(pose, "Tool_R", -.27f * strain, 2 * Mth.PI * sweep, .34f * drive);
        } else if (solo) {
            rotate(pose, "Arm_R", -.19f - drive * .33f, .14f * strain, -.18f * drive);
            rotate(pose, "Hand_R", .35f + .32f * drive, 0, .11f * strain);
            rotate(pose, "Arm_L", .55f + .45f * drive, -.26f, .57f + .26f * strain);
            rotate(pose, "Hand_L", -.58f + .35f * drive, .14f, .27f);
            rotate(pose, "Tool_R", -.69f * drive, .88f * drive, -.5f * drive);
        } else if (paired) {
            rotate(pose, "Arm_L", .49f - drive, .19f * strain, .52f - .6f * drive);
            rotate(pose, "Tool_L", -.54f, -1.17f + 1.68f * drive, .35f);
        } else {
            rotate(pose, "Arm_L", -.65f, .39f, -.12f);
            rotate(pose, "Hand_L", -.87f, .28f, .21f);
        }
    }
}
