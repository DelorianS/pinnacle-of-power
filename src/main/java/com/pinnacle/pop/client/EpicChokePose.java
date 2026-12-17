package com.pinnacle.pop.client;

import com.pinnacle.pop.client.fx.ForceVisuals;
import com.pinnacle.pop.compat.GripSolver;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import yesman.epicfight.api.animation.JointTransform;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/**
 * Epic Fight rig pose for any armed humanoid creature caught in Force Choke:
 * solves both hands directly onto the throat with struggling tremor, tilts the head back gasping,
 * and kicks the legs helplessly in mid-air.
 */
public final class EpicChokePose {
    private EpicChokePose() {}

    public static void apply(LivingEntityPatch<?> patch, Pose pose, float partial) {
        LivingEntity entity = patch.getOriginal();
        if (entity == null || !entity.isAlive() || pose == null || !ForceVisuals.isChoked(entity.getId())) return;
        Armature rig = patch.getArmature();
        if (rig == null || !rig.hasJoint("Chest") || !rig.hasJoint("Arm_R") || !rig.hasJoint("Arm_L")
                || !rig.hasJoint("Hand_R") || !rig.hasJoint("Hand_L")
                || !rig.hasJoint("Tool_R") || !rig.hasJoint("Tool_L")) {
            return;
        }

        float age = entity.tickCount + partial;
        float kick = Mth.sin(age * 0.92f) * 0.36f;
        float gasp = Mth.sin(age * 0.55f);

        // Slight arched-back torso & gasping head tilt
        if (rig.hasJoint("Torso")) {
            setRot(pose, "Torso", -0.10f + gasp * 0.03f, 0f, Mth.cos(age * 0.44f) * 0.05f);
        }
        if (rig.hasJoint("Head")) {
            setRot(pose, "Head", -0.34f + gasp * 0.08f, Mth.sin(age * 0.38f) * 0.14f, Mth.cos(age * 0.44f) * 0.12f);
        }

        // Helplessly kicking dangling legs
        if (rig.hasJoint("Thigh_R") && rig.hasJoint("Leg_R")) {
            setRot(pose, "Thigh_R", 0.24f + kick, 0f, 0.09f);
            setRot(pose, "Leg_R", -0.45f - Math.max(0f, kick) * 0.55f, 0f, 0f);
        }
        if (rig.hasJoint("Thigh_L") && rig.hasJoint("Leg_L")) {
            setRot(pose, "Thigh_L", 0.24f - kick, 0f, -0.09f);
            setRot(pose, "Leg_L", -0.45f - Math.max(0f, -kick) * 0.55f, 0f, 0f);
        }

        // Solve both arms with GripSolver so both hands clamp right in front of the neck/throat
        for (int side : new int[]{1, -1}) {
            float tremorY = Mth.sin(age * (side > 0 ? 1.45f : 1.62f)) * 0.025f;
            float tremorX = Mth.cos(age * (side > 0 ? 1.32f : 1.50f)) * 0.015f;
            Vector3f throatTarget = new Vector3f(0.075f * side + tremorX, 0.035f + tremorY, -0.155f);
            Quaternionf wristAxis = new Quaternionf().rotationXYZ(0.95f, -0.45f * side, 0.28f * side);
            GripSolver.arm(rig, pose, side, throatTarget, wristAxis, 1f);
        }
    }

    private static void setRot(Pose pose, String joint, float rx, float ry, float rz) {
        pose.putJointData(joint, JointTransform.rotation(new Quaternionf().rotationXYZ(rx, ry, rz)));
    }
}
