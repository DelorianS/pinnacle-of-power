package com.pinnacle.pop.compat;

import com.pinnacle.pop.power.impl.ForceArt.Move;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

import static com.pinnacle.pop.compat.SaberStance.rotate;

/** Gesture timing in seconds. The off arm casts while the lead blade clears the body. */
public final class ForcePose extends StaticAnimation {
    static AnimationAccessor<ForcePose> push, pull, crush, aegis;
    private final Move move;

    ForcePose(AnimationAccessor<ForcePose> id, Move move) {
        super(.065f, false, id, Armatures.BIPED);
        this.move = move;
    }

    public static void cast(ServerPlayer p, Move move) {
        var patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
        if (patch == null || !patch.isEpicFightMode() || !SaberCombat.mobile(p)) return;
        patch.playAnimationSynchronized(switch (move) {
            case PUSH -> push;
            case PULL -> pull;
            case CRUSH -> crush;
            case AEGIS -> aegis;
        }, 0);
    }

    @Override public void loadAnimation() { animationClip = Animations.BIPED_IDLE.get().getAnimationClip(); }

    @Override public float getPlaySpeed(LivingEntityPatch<?> patch, DynamicAnimation animation) {
        return getTotalTime() / switch (move) {
            case PUSH -> .61f;
            case PULL -> .84f;
            case CRUSH -> 1.42f;
            case AEGIS -> .95f;
        };
    }

    private static float ramp(float t, float a, float b) {
        float f = Mth.clamp((t-a)/(b-a), 0, 1);
        return f*f*(3-2*f);
    }

    @Override public void modifyPose(DynamicAnimation animation, Pose pose, LivingEntityPatch<?> patch, float time, float partial) {
        super.modifyPose(animation, pose, patch, time, partial);
        float t = time/getTotalTime();
        float hold = ramp(t, 0, .16f) * (1 - ramp(t, .79f, 1));
        float sweep = Mth.sin(t * Mth.PI);
        float arm, elbow, twist, lean;
        switch (move) {
            case PUSH -> {
                float strike = ramp(t, .19f, .36f);
                arm = (.58f + 1.04f * strike) * hold;
                elbow = 1.43f * hold * (1 - strike);
                twist = (.46f - .98f * strike) * hold;
                lean = (.17f - .44f * strike) * hold;
            }
            case PULL -> {
                float snap = ramp(t, .28f, .65f);
                arm = (1.63f - 1.48f * snap) * hold;
                elbow = 1.69f * snap * hold;
                twist = (1.13f * snap - .48f) * hold;
                lean = (.48f * snap - .18f) * hold;
            }
            case CRUSH -> {
                float slam = ramp(t, .69f, .83f);
                arm = (1.37f + .85f * ramp(t, .1f, .52f) - 1.89f * slam) * hold;
                elbow = .46f * sweep;
                twist = -.42f * hold;
                lean = (.13f - .48f * slam) * hold;
            }
            case AEGIS -> {
                arm = (2.41f - ramp(t, .38f, .78f)) * hold;
                elbow = .56f * sweep;
                twist = .66f * Mth.sin(t * Mth.TWO_PI) * hold;
                lean = .12f * hold;
            }
            default -> throw new AssertionError();
        }
        rotate(pose, "Torso", lean, twist * .65f, .12f * sweep);
        rotate(pose, "Chest", 0, twist * .35f, 0);
        rotate(pose, "Head", -lean, -twist * .84f, -.11f * sweep);
        rotate(pose, "Arm_L", arm, .12f * hold, move == Move.AEGIS ? -.96f * sweep : -.23f * hold);
        rotate(pose, "Hand_L", elbow, 0, -.24f * hold);
        rotate(pose, "Arm_R", -.52f * sweep, 0, .52f * hold);
        rotate(pose, "Tool_R", -.73f * hold, .9f * sweep, 0);
    }
}
