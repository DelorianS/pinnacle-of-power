package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.BladeLock;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.property.AnimationProperty.ActionAnimationProperty;
import yesman.epicfight.api.animation.types.GuardAnimation;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import static com.pinnacle.pop.compat.SaberStance.rotate;

/** A duelist's end: the cut lands, the knees go, the head bows, and the body falls forward. */
final class DefeatPose extends GuardAnimation {
    static AnimationAccessor<DefeatPose> clip;
    private static final int TICKS = 50;
    private static final float BONE = .375f;

    DefeatPose(AnimationAccessor<DefeatPose> id) {
        super(.06f, id, Armatures.BIPED);
        // Epic Fight holds the body in the world until a death clip has finished.
        addProperty(ActionAnimationProperty.IS_DEATH_ANIMATION, true);
    }

    @Override public void loadAnimation() { animationClip = Animations.LONGSWORD_GUARD.get().getAnimationClip(); }

    @Override public float getPlaySpeed(LivingEntityPatch<?> patch, DynamicAnimation animation) {
        return getTotalTime() * 20 / TICKS * BladeLock.speed(patch.getOriginal());
    }

    private static float ease(float t) { return (float) Mth.smoothstep(Mth.clamp(t, 0, 1)); }

    @Override public void modifyPose(DynamicAnimation anim, Pose pose, LivingEntityPatch<?> patch, float time, float partial) {
        super.modifyPose(anim, pose, patch, time, partial);
        if (!patch.getArmature().hasJoint("Tool_R") || !patch.getArmature().hasJoint("Thigh_R")) return;
        float t = Mth.clamp(time / getTotalTime(), 0, 1) * TICKS;
        float jolt = ease(t / 2.5f) * (1 - ease((t - 5) / 8));
        float knees = ease((t - 4) / 7), bow = ease((t - 12) / 9);
        // Gravity: slow to start and quick to land.
        float tip = Mth.clamp((t - 27) / 11, 0, 1), fall = tip * tip * (1.35f - .35f * tip);
        float settle = tip >= 1 ? .035f * Mth.sin(Mth.PI * Mth.clamp((t - 38) / 4, 0, 1)) : 0;
        float bend = Mth.HALF_PI * knees;
        for (String side : new String[]{"_R", "_L"}) {
            float out = side.equals("_R") ? 1 : -1;
            Footing.set(pose, "Thigh" + side, .04f * knees - .10f * fall, 0, (.05f + .06f * fall) * out, Math.max(knees, jolt));
            Footing.set(pose, "Leg" + side, bend * (1 - .92f * fall), 0, 0, Math.max(knees, jolt));
        }
        // The body pivots over the knees, then lies along the ground.
        float angle = Mth.HALF_PI * .98f * fall;
        var root = pose.orElseEmpty("Root").copy();
        root.translation().y = -BONE * (1 - Mth.cos(bend)) - (BONE - .13f) * (1 - Mth.cos(angle)) + settle;
        root.translation().z -= BONE * Mth.sin(angle);
        pose.putJointData("Root", root);
        rotate(pose, "Root", angle, 0, .10f * fall);
        rotate(pose, "Torso", -.34f * jolt + .22f * bow * (1 - fall), -.18f * jolt, .06f * bow);
        rotate(pose, "Chest", -.16f * jolt + .16f * bow * (1 - fall), 0, 0);
        rotate(pose, "Head", -.42f * jolt + .55f * bow * (1 - .6f * fall), .10f * jolt - .55f * fall, .08f * bow);
        // The sword arm is thrown wide, then drops with nothing left to hold up.
        var right = new Vector3f(.46f, .06f, -.18f).lerp(new Vector3f(.34f, -.52f, -.10f), bow).lerp(new Vector3f(.42f, .18f, -.16f), fall);
        var left = new Vector3f(-.44f, .02f, -.12f).lerp(new Vector3f(-.30f, -.54f, -.08f), bow).lerp(new Vector3f(-.40f, .02f, -.14f), fall);
        float weight = ease(t / 3);
        var rig = patch.getArmature();
        GripSolver.arm(rig, pose, 1, right, new Quaternionf().rotateZ(-.9f + .5f * bow).rotateX(1.1f - 1.5f * bow + .4f * fall), weight);
        GripSolver.arm(rig, pose, -1, left, new Quaternionf().rotateZ(.6f - .4f * bow).rotateX(.9f - 1.3f * bow + .4f * fall), weight);
    }
}
