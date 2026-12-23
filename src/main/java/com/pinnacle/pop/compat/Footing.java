package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.BladeForm;
import net.minecraft.util.Mth;
import yesman.epicfight.api.animation.JointTransform;
import yesman.epicfight.api.animation.Pose;

import static com.pinnacle.pop.compat.SaberStance.rotate;

/** Stances that keep both soles on the floor. Hips drop by exactly what the bent legs give up. */
public final class Footing {
    private static final float BONE = .375f;

    private Footing() {}

    /** Fencing lunge. The lead shin stays upright and the rear leg reaches back. */
    public static void lunge(Pose pose, float knee, int lead, float weight) {
        if (weight <= .001f) return;
        float soft = .16f;
        float back = (float)Math.acos(Mth.clamp((1 + Mth.cos(knee)) / (2 * Mth.cos(soft / 2)), 0, 1)) - soft / 2;
        String front = lead > 0 ? "_R" : "_L", rear = lead > 0 ? "_L" : "_R";
        set(pose, "Thigh" + front, -knee, 0, .05f * lead, weight);
        set(pose, "Leg" + front, knee, 0, 0, weight);
        set(pose, "Thigh" + rear, back, -.20f * lead, -.07f * lead, weight);
        set(pose, "Leg" + rear, soft, 0, 0, weight);
        drop(pose, BONE * (1 - Mth.cos(knee)), weight);
    }

    /** Down on the right knee at depth 1. */
    public static void kneel(Pose pose, float depth, float weight) {
        float bend = Mth.HALF_PI * Mth.clamp(depth, 0, 1);
        set(pose, "Thigh_L", -bend, 0, -.06f, weight);
        set(pose, "Leg_L", bend, 0, 0, weight);
        set(pose, "Thigh_R", .05f * depth, 0, .06f, weight);
        set(pose, "Leg_R", bend, 0, 0, weight);
        drop(pose, BONE * (1 - Mth.cos(bend)), weight);
    }

    /** Shoulders follow the blade, eyes stay on the opponent. */
    public static void shoulders(Pose pose, BladeForm form, float give, float push) {
        float turn = form.turn * give - form.turn * .5f * push;
        rotate(pose, "Torso", form.bend * give + .09f * push, turn, form.lean * give);
        rotate(pose, "Chest", 0, turn * .7f, 0);
        rotate(pose, "Head", -form.bend * .7f * give - (form == BladeForm.HIGH ? .16f * give : 0), -turn * 1.35f, -form.lean * .6f * give);
    }

    private static void drop(Pose pose, float amount, float weight) {
        var root = pose.orElseEmpty("Root").copy();
        root.translation().y = Mth.lerp(weight, root.translation().y, -amount);
        pose.putJointData("Root", root);
    }

    static void set(Pose pose, String joint, float x, float y, float z, float weight) {
        var target = JointTransform.empty();
        target.rotation().rotateXYZ(x, y, z);
        pose.putJointData(joint, weight >= 1 ? target : JointTransform.interpolate(pose.orElseEmpty(joint), target, weight));
    }
}
