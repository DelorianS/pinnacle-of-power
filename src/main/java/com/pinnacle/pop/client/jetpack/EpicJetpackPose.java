package com.pinnacle.pop.client.jetpack;

import com.pinnacle.pop.jetpack.JetpackFlight;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import yesman.epicfight.api.animation.JointTransform;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

import java.util.WeakHashMap;

/**
 * Overrides Epic Fight's walking/running lower-body pose during active jetpack flight or hover
 * while preserving upper-body weapon, blaster, and attack animations.
 */
public final class EpicJetpackPose {
    private static final WeakHashMap<Player, State> STATES = new WeakHashMap<>();

    private static final class State {
        int lastTick = Integer.MIN_VALUE;
        float blend, oldBlend;
        float pitchLean, oldPitchLean;
        float rollLean, oldRollLean;
    }

    private EpicJetpackPose() {}

    public static boolean isFlying(Player p) {
        if (p == null || !p.isAlive() || p.onGround() || p.isSwimming() || p.isFallFlying()
                || p.isPassenger() || p.isSleeping() || JetpackFlight.equipped(p).isEmpty()) {
            return false;
        }
        JetpackClientState.Entry e = JetpackClientState.get(p.getId());
        return e != null && (e.thrusting || e.hovering);
    }

    public static void apply(PlayerPatch<?> patch, Pose pose, float partial) {
        Player p = patch.getOriginal();
        if (p == null || pose == null || patch.getArmature() == null) return;

        boolean flying = isFlying(p);
        State st = STATES.get(p);
        if (st == null) {
            if (!flying) return;
            st = new State();
            STATES.put(p, st);
        }

        if (st.lastTick != p.tickCount) {
            st.lastTick = p.tickCount;
            st.oldBlend = st.blend;
            st.oldPitchLean = st.pitchLean;
            st.oldRollLean = st.rollLean;

            st.blend = Mth.approach(st.blend, flying ? 1f : 0f, flying ? 0.24f : 0.20f);

            float targetPitch = 0f;
            float targetRoll = 0f;
            if (flying) {
                Vec3 vel = p.getDeltaMovement();
                float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
                double fwdX = -Mth.sin(yaw);
                double fwdZ = Mth.cos(yaw);
                double rightX = -Mth.cos(yaw);
                double rightZ = -Mth.sin(yaw);
                double fwdSpeed = vel.x * fwdX + vel.z * fwdZ;
                double strafeSpeed = vel.x * rightX + vel.z * rightZ;

                JetpackClientState.Entry e = JetpackClientState.get(p.getId());
                boolean thrusting = e != null && e.thrusting;
                targetPitch = Mth.clamp((float) fwdSpeed * 0.42f + (thrusting ? 0.08f : 0.04f), -0.14f, 0.28f);
                targetRoll = Mth.clamp((float) -strafeSpeed * 0.26f, -0.14f, 0.14f);
            }
            st.pitchLean += (targetPitch - st.pitchLean) * 0.30f;
            st.rollLean += (targetRoll - st.rollLean) * 0.30f;
        }

        float w = Mth.lerp(partial, st.oldBlend, st.blend);
        if (w <= 0.001f) {
            if (!flying && st.blend <= 0.001f) STATES.remove(p);
            return;
        }
        w = w * w * (3f - 2f * w);

        Armature rig = patch.getArmature();
        if (!rig.hasJoint("Thigh_R") || !rig.hasJoint("Thigh_L")
                || !rig.hasJoint("Leg_R") || !rig.hasJoint("Leg_L")) {
            return;
        }

        float pitchLean = Mth.lerp(partial, st.oldPitchLean, st.pitchLean);
        float rollLean = Mth.lerp(partial, st.oldRollLean, st.rollLean);
        float sway = Mth.sin((p.tickCount + partial) * 0.16f) * 0.03f;

        if (rig.hasJoint("Root")) {
            blendRot(pose, "Root", pitchLean * 0.65f, 0f, rollLean * 0.7f, w);
        }
        if (rig.hasJoint("Torso")) {
            blendRot(pose, "Torso", pitchLean * 0.35f, 0f, rollLean * 0.3f, w);
        }

        // Mandalorian aerial hover/flight stance: lead knee slightly raised, trailing leg swept back.
        blendRot(pose, "Thigh_R", 0.32f + sway, -0.05f, 0.06f, w);
        blendRot(pose, "Leg_R", -0.52f - sway * 0.5f, 0f, 0f, w);
        blendRot(pose, "Thigh_L", -0.18f - sway, 0.05f, -0.06f, w);
        blendRot(pose, "Leg_L", -0.22f + sway * 0.5f, 0f, 0f, w);
        if (rig.hasJoint("Knee_R")) blendRot(pose, "Knee_R", 0f, 0f, 0f, w);
        if (rig.hasJoint("Knee_L")) blendRot(pose, "Knee_L", 0f, 0f, 0f, w);

        // Steady aerial arm poise so unequipped flight never swings arms like a land walk.
        // Weapon poses (blasters, sabers, melee attacks) override these immediately afterward.
        if (!patch.getEntityState().inaction() && !p.swinging) {
            if (rig.hasJoint("Arm_R")) blendRot(pose, "Arm_R", -0.12f + sway * 0.5f, 0f, 0.18f, w * 0.85f);
            if (rig.hasJoint("Hand_R")) blendRot(pose, "Hand_R", 0.18f, 0f, 0f, w * 0.85f);
            if (rig.hasJoint("Arm_L")) blendRot(pose, "Arm_L", -0.12f - sway * 0.5f, 0f, -0.18f, w * 0.85f);
            if (rig.hasJoint("Hand_L")) blendRot(pose, "Hand_L", 0.18f, 0f, 0f, w * 0.85f);
        }
    }

    private static void blendRot(Pose pose, String joint, float rx, float ry, float rz, float weight) {
        JointTransform target = JointTransform.rotation(new Quaternionf().rotationXYZ(rx, ry, rz));
        pose.putJointData(joint, weight >= 0.999f
                ? target
                : JointTransform.interpolate(pose.orElseEmpty(joint), target, weight));
    }
}
