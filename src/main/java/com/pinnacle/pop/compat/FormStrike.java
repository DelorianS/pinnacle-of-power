package com.pinnacle.pop.compat;

import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.BasicAttackAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import static com.pinnacle.pop.compat.SaberStance.rotate;

/** Keep Epic Fight's footwork, handed contact windows and root motion. Add a
 * keyed shoulder, counter-arm and wrist pass to the server and client poses. */
final class FormStrike extends BasicAttackAnimation {
    private final AnimationAccessor<? extends AttackAnimation> base;
    private final boolean heavy, twin;
    private final float side;
    private final boolean finisher;

    FormStrike(AnimationAccessor<FormStrike> id, AnimationAccessor<? extends AttackAnimation> base,
               boolean heavy, boolean twin, float side, boolean finisher) {
        super(.11f, id, Armatures.BIPED, base.get().phases);
        this.base = base;
        this.heavy = heavy;
        this.twin = twin;
        this.side = side;
        this.finisher = finisher;
    }

    @Override public void begin(LivingEntityPatch<?> patch) {
        super.begin(patch);
        SaberClash.windup(patch.getOriginal());
    }

    @Override public void loadAnimation() {
        animationClip = base.get().getAnimationClip();
    }

    private static float smooth(float t, float a, float b) {
        float x = Mth.clamp((t - a) / Math.max(.001f, b - a), 0, 1);
        return x * x * (3 - 2 * x);
    }

    @Override public void modifyPose(DynamicAnimation animation, Pose pose, LivingEntityPatch<?> patch,
                                     float time, float partial) {
        super.modifyPose(animation, pose, patch, time, partial);
        var phase = getPhaseByTime(time);
        if (phase == null) return;
        float end = Math.min(getTotalTime(), phase.end);
        float wind = smooth(time, phase.start, phase.preDelay * .78f + phase.start * .22f);
        float drive = smooth(time, phase.preDelay - .075f, phase.contact);
        float reset = smooth(time, phase.contact, end);
        float load = wind * (1 - drive);
        float follow = drive * (1 - reset);
        float turn = side * (load - follow) * (heavy ? .41f : .23f);
        float bend = heavy ? .21f * load - .18f * follow : .08f * (follow - load);
        float roll = (finisher ? .29f : .14f) * side * (load + follow);
        rotate(pose, "Chest", bend, turn, roll);
        rotate(pose, "Head", -bend * .66f, -turn * .8f, -roll * .75f);
        if (twin) {
            boolean right = phase.hand == InteractionHand.MAIN_HAND;
            float mirror = right ? 1 : -1;
            String lead = right ? "_R" : "_L", rear = right ? "_L" : "_R";
            float coil = Mth.sin(Mth.PI * smooth(time, phase.start, end));
            rotate(pose, "Arm" + rear, (heavy ? -.58f : .69f) * coil, 0, mirror * .46f * coil);
            rotate(pose, "Hand" + lead, .32f * load, .22f * follow * mirror, 0);
            // The free blade curls into guard while the striking wrist snaps through.
            rotate(pose, "Tool" + rear, -coil * .84f, mirror * coil * (heavy ? .68f : 1.48f), 0);
            rotate(pose, "Tool" + lead, .28f * load, -turn * .75f, 0);
        }
    }
}
