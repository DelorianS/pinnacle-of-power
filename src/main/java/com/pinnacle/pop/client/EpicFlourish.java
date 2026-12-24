package com.pinnacle.pop.client;

import com.pinnacle.pop.combat.Flourish;
import com.pinnacle.pop.compat.Footing;
import com.pinnacle.pop.compat.GripSolver;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import static com.pinnacle.pop.client.DuelFlourish.*;

/** Flourishes on the Epic Fight rig. Loaded only from {@link EpicWeaponPose}. */
final class EpicFlourish {
    private EpicFlourish() {}

    private static void turn(Pose pose, String joint, float x, float y, float z) {
        var transform = pose.orElseEmpty(joint).copy();
        transform.rotation().rotateXYZ(x, y, z);
        pose.putJointData(joint, transform);
    }

    /** Epic Fight bodies, after every animation layer has been composed. */
    static boolean apply(LivingEntityPatch<?> patch, Pose pose, float partial) {
        var fighter = patch.getOriginal();
        var act = live(fighter, partial);
        if (act == null) return false;
        if (patch.getEntityState().inaction()) {
            stop(fighter);
            return false;
        }
        var rig = patch.getArmature();
        if (!rig.hasJoint("Tool_R") || !rig.hasJoint("Tool_L") || !rig.hasJoint("Chest") || !rig.hasJoint("Thigh_R")) return false;
        float t = Math.max(0, fighter.tickCount + partial - act.start()), life = act.style().life;
        float weight = Math.min(ease(t / 3), ease((life - t) / 4));
        float still = 1 - Mth.clamp(fighter.walkAnimation.speed(partial) * 1.8f, 0, 1);
        boolean twin = SaberItem.lit(fighter.getOffhandItem());
        boolean staff = ((SaberItem) fighter.getMainHandItem().getItem()).design == Design.VESPER;

        if (act.style() == Flourish.WARD) {
            Footing.lunge(pose, .42f, -1, weight * still);
            turn(pose, "Torso", .04f * weight, -.20f * weight, 0);
            turn(pose, "Head", 0, .20f * weight, 0);
            var axis = new Quaternionf().rotateZ(staff ? 1.15f : .10f).rotateX(1.50f);
            GripSolver.arm(rig, pose, 1, new Vector3f(.07f, -.13f, -.43f), axis, weight);
            GripSolver.arm(rig, pose, -1, twin ? new Vector3f(-.16f, -.18f, -.41f) : new Vector3f(-.13f, .02f, -.45f),
                    twin ? new Quaternionf().rotateZ(-.52f).rotateX(1.35f) : axis, weight);
            return true;
        }
        if (act.style() == Flourish.COIL) {
            // Weight sinks into the back leg and the blade goes up behind the head.
            float sink = ease(t / 8) * weight;
            Footing.lunge(pose, 1.05f * sink, -1, weight * still);
            turn(pose, "Torso", .26f * sink, -.28f * sink, 0);
            turn(pose, "Head", -.22f * sink, .26f * sink, 0);
            var axis = new Quaternionf().rotateZ(-.24f).rotateX(2.35f);
            var hand = new Vector3f(.17f, .15f, -.16f);
            GripSolver.arm(rig, pose, 1, hand, axis, weight);
            if (twin) GripSolver.arm(rig, pose, -1, new Vector3f(-.22f, .10f, -.16f), new Quaternionf().rotateZ(.30f).rotateX(2.25f), weight);
            else GripSolver.arm(rig, pose, -1, axis.transform(new Vector3f(0, 0, staff ? -.21f : .19f)).add(hand), axis, weight);
            return true;
        }
        if (act.style() == Flourish.WHEEL || staff) {
            // Hand over hand through two turns, accelerating and then checked across the body.
            float spin = -2 * TURN * ease(t / (life - 3)) + .70f, open = Mth.sin(Mth.PI * Mth.clamp(t / life, 0, 1));
            Footing.lunge(pose, .55f * open, 1, weight * still);
            turn(pose, "Torso", 0, .22f * Mth.sin(spin) * weight, 0);
            turn(pose, "Head", 0, -.22f * Mth.sin(spin) * weight, 0);
            GripSolver.arm(rig, pose, 1, new Vector3f(.08f + .06f * Mth.cos(spin), -.12f + .05f * Mth.sin(spin), -.46f),
                    new Quaternionf().rotateZ(spin).rotateX(1.46f), weight);
            GripSolver.arm(rig, pose, -1, new Vector3f(-.30f - .16f * open, -.20f + .14f * open, -.26f), new Quaternionf().rotateX(.5f), weight);
            return true;
        }

        var key = sample(path(act.style()), t);
        // The wrist path already starts and ends at guard. Only blend against the idle stance underneath.
        var axis = new Quaternionf().rotateY(-key[3]).rotateX(key[4]).rotateZ(key[5]);
        var free = new Vector3f(-.31f, -.30f, -.20f);
        float reach = 0;
        switch (act.style()) {
            case SALUTE -> {
                float draw = ease((t - 13) / 8) * (1 - ease((t - 31) / 6));
                reach = draw;
                Footing.lunge(pose, .72f * draw, -1, weight * still);
                turn(pose, "Torso", .05f * draw, -.46f * draw, .05f * draw);
                turn(pose, "Head", .12f * Mth.sin(Mth.PI * Mth.clamp(t / 12, 0, 1)), .46f * draw, -.04f * draw);
                free.lerp(new Vector3f(-.10f, .00f, -.55f), draw);
            }
            case MENACE -> {
                float low = ease(t / 8) * (1 - ease((t - 18) / 8));
                Footing.lunge(pose, .46f * low, -1, weight * still);
                turn(pose, "Torso", .10f * low, -.34f * low, -.08f * low);
                turn(pose, "Head", .16f * low, .32f * low, 0);
                free.add(-.10f * low, .02f * low, .04f * low);
            }
            case CLOSE -> {
                float low = ease((t - 13) / 5) * (1 - ease((t - 28) / 7));
                Footing.lunge(pose, .34f * low, -1, weight * still);
                turn(pose, "Torso", .08f * low, -.40f * low, -.05f * low);
                turn(pose, "Head", .10f * low, .30f * low, 0);
                free.add(-.06f * low, -.06f * low, .12f * low);
            }
            default -> turn(pose, "Torso", 0, -.12f * weight * Mth.sin(Mth.PI * t / life), 0);
        }
        GripSolver.arm(rig, pose, 1, new Vector3f(key[0], key[1], key[2]), axis, weight);
        if (twin) {
            // The second blade follows a third of a turn behind and stays outside the first.
            var second = sample(path(act.style()), Math.max(0, t - 2.5f));
            GripSolver.arm(rig, pose, -1, new Vector3f(-second[0], second[1], second[2]),
                    new Quaternionf().rotateY(second[3]).rotateX(second[4]).rotateZ(-second[5]), weight);
        } else GripSolver.arm(rig, pose, -1, free, new Quaternionf().rotateX(.5f + reach), weight);
        return true;
    }
}
