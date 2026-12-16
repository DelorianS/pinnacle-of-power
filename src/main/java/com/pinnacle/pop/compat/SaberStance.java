package com.pinnacle.pop.compat;

import net.minecraft.util.Mth;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** Rest poses layered on the installed Epic Fight rig. Attack and guard clips take over normally. */
final class SaberStance extends StaticAnimation {
    enum Form { MERIDIAN, DUELIST, PAIRED, HIGH_GUARD, ORBIT, DOMINION, STILLWATER, TWIN_FANG, TWIN_HALO, KICK_LEFT, KICK_RIGHT, VAULT, ROLL, CATCH }
    private final Form form;

    SaberStance(AnimationAccessor<StaticAnimation> id, Form form) {
        super(kick(form) ? .055f : .22f, !kick(form), id, Armatures.BIPED);
        this.form = form;
    }

    private static boolean kick(Form form) { return form == Form.VAULT || form == Form.ROLL || form == Form.CATCH || form == Form.KICK_RIGHT || form == Form.KICK_LEFT; }

    @Override
    public void loadAnimation() {
        var base = switch (form) {
            case PAIRED, DUELIST, TWIN_FANG, TWIN_HALO -> Animations.BIPED_HOLD_DUAL_WEAPON;
            case MERIDIAN, HIGH_GUARD, DOMINION -> Animations.BIPED_HOLD_LIECHTENAUER;
            case STILLWATER, CATCH -> Animations.LONGSWORD_GUARD;
            case ORBIT -> Animations.SPEAR_GUARD;
            case KICK_LEFT, KICK_RIGHT, VAULT, ROLL -> Animations.BIPED_JUMP;
        };
        animationClip = base.get().getAnimationClip();
    }

    @Override public float getPlaySpeed(LivingEntityPatch<?> patch, DynamicAnimation animation) {
        if (form == Form.CATCH) return getTotalTime() / .17f;
        if (form == Form.ROLL) return getTotalTime() / .40f;
        return kick(form) ? getTotalTime() / .60f : super.getPlaySpeed(patch, animation);
    }

    @Override
    public void modifyPose(DynamicAnimation animation, Pose pose, LivingEntityPatch<?> patch, float time, float partial) {
        super.modifyPose(animation, pose, patch, time, partial);
        float breath = Mth.sin((patch.getOriginal().tickCount + partial) * .087f);
        switch (form) {
            case CATCH -> {
                float pressure = Mth.sin(Mth.PI * Mth.clamp(time / getTotalTime(),0,1));
                rotate(pose,"Chest",.16f*pressure,.26f*pressure,0);
                rotate(pose,"Tool_R",-.29f*pressure,0,.18f*pressure);
            }
            case ROLL, VAULT, KICK_LEFT, KICK_RIGHT -> {
                boolean right = form == Form.KICK_RIGHT;
                String near = right ? "_R" : "_L", far = right ? "_L" : "_R";
                float t = Mth.clamp(time / getTotalTime(), 0, 1);
                float push = Mth.sin(Mth.PI * t), side = right ? push : -push;
                float tuck = form == Form.ROLL ? Mth.clamp(push*1.7f,0,1) : push*push;
                if (form == Form.ROLL) {
                    rotate(pose,"Chest",.68f*tuck,0,.16f*tuck);
                    rotate(pose,"Head",.48f*tuck,0,0);
                    rotate(pose,"Arm_R",.78f*tuck,-.51f*tuck,0);
                }
                rotate(pose, "Torso", .14f * push, .44f * side, -.32f * side);
                rotate(pose, "Head", -.11f * push, -.32f * side, .24f * side);
                rotate(pose, "Thigh" + near, 1.82f * tuck - .22f * push, 0, -.42f * side);
                rotate(pose, "Leg" + near, -1.87f * tuck, 0, 0);
                rotate(pose, "Thigh" + far, 1.46f * tuck, 0, .19f * side);
                rotate(pose, "Leg" + far, -1.68f * tuck, 0, 0);
                rotate(pose, "Arm" + near, 1.17f * push, 0, -.63f * side);
                rotate(pose, "Arm" + far, 1.34f * push, 0, .35f * side);
            }
            case MERIDIAN -> {
                rotate(pose,"Torso",.045f,-.18f,.04f);
                rotate(pose,"Chest",-.06f+.025f*breath,.35f,-.09f);
                rotate(pose,"Head",.01f,-.17f,.05f);
                rotate(pose,"Thigh_R",-.18f,.14f,.08f);
                rotate(pose,"Leg_R",.24f,0,0);
                Meridian.ready(patch,pose,breath);
            }
            case DOMINION, TWIN_FANG -> {
                rotate(pose, "Chest", -.19f + .035f * breath, .57f, .24f);
                rotate(pose, "Head", .14f, -.46f, -.18f);
                if (form == Form.TWIN_FANG) {
                    rotate(pose, "Arm_R", .76f, -.21f, -.48f);
                    rotate(pose, "Arm_L", -.39f, .16f, .48f);
                    rotate(pose, "Tool_R", -.82f, 1.08f, .31f);
                    rotate(pose, "Tool_L", -.27f, -1.4f, -.12f);
                }
            }
            case STILLWATER, TWIN_HALO -> {
                rotate(pose, "Chest", .04f * breath, -.54f, -.15f);
                rotate(pose, "Head", 0, .42f, .14f);
                if (form == Form.TWIN_HALO) {
                    rotate(pose, "Arm_R", -.18f, 0, -.44f);
                    rotate(pose, "Arm_L", .78f, .13f, .26f);
                    rotate(pose, "Hand_L", .20f + .06f * breath, 0, 0);
                    rotate(pose, "Tool_R", -.44f, 1.52f, 0);
                    rotate(pose, "Tool_L", -1.44f, -1.16f, .28f);
                }
            }
            case DUELIST -> {
                rotate(pose, "Chest", .02f * breath, -.44f, -.08f);
                rotate(pose, "Arm_L", -.48f, 0, .22f);
                rotate(pose, "Arm_R", .56f + .04f * breath, 0, -.32f);
                rotate(pose, "Hand_R", .45f, 0, 0);
                rotate(pose, "Tool_R", -2.8f, -1.1f, 0);
            }
            case PAIRED -> {
                rotate(pose, "Chest", .03f * breath, .24f, 0);
                rotate(pose, "Arm_R", -.35f, 0, -.25f);
                rotate(pose, "Arm_L", .48f + .03f * breath, 0, .32f);
                rotate(pose, "Tool_R", -.2f, 1.2f, 0);
                rotate(pose, "Tool_L", -1.1f, -1.4f, 0);
            }
            // Rotate both arms together to keep the two-handed grips aligned.
            case HIGH_GUARD -> {
                rotate(pose, "Chest", -.12f + .025f * breath, .68f, .32f);
                rotate(pose, "Head", 0, -.4f, -.22f);
            }
            case ORBIT -> rotate(pose, "Chest", .06f, .16f + .04f * breath, -.24f);
        }
    }

    static void rotate(Pose pose, String joint, float x, float y, float z) {
        var transform = pose.orElseEmpty(joint).copy();
        transform.rotation().rotateXYZ(x, y, z);
        pose.putJointData(joint, transform);
    }
}
