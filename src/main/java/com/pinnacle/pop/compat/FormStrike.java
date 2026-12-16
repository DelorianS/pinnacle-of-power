package com.pinnacle.pop.compat;

import net.minecraft.util.Mth;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.world.InteractionHand;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.property.AnimationProperty.ActionAnimationProperty;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.BasicAttackAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

import static com.pinnacle.pop.compat.SaberStance.rotate;

/** Keep Epic Fight's footwork, handed contact windows and root motion. Add a
 * keyed shoulder, counter-arm and wrist pass to the server and client poses. */
final class FormStrike extends BasicAttackAnimation {
    private final AnimationAccessor<? extends AttackAnimation> base;
    private final boolean heavy, twin;
    private final float side;
    private final boolean finisher;
    private final Meridian.Cut cut;

    FormStrike(AnimationAccessor<FormStrike> id, AnimationAccessor<? extends AttackAnimation> base, Meridian.Cut cut) {
        super(.1f, id, Armatures.BIPED, phasesFor(base, cut));
        this.base = base;
        this.cut = cut;
        heavy = true;
        twin = false;
        side = 1;
        finisher = cut == Meridian.Cut.SUNDOWN;
    }

    boolean meridian() { return cut != null; }

    /** Time contact from the authored blade path. The hand and collider still come from the source clip. */
    private static Phase[] phasesFor(AnimationAccessor<? extends AttackAnimation> base, Meridian.Cut cut) {
        Phase first = base.get().phases[0];
        return new Phase[]{new Phase(0, cut.strike, cut.strike, cut.contact, cut.recovery, Float.MAX_VALUE,
                first.noStateBind, first.hand, first.colliders)};
    }

    FormStrike(AnimationAccessor<FormStrike> id, AnimationAccessor<? extends AttackAnimation> base,
               boolean heavy, boolean twin, float side, boolean finisher) {
        super(.11f, id, Armatures.BIPED, phasesFor(base));
        this.base = base;
        this.heavy = heavy;
        this.twin = twin;
        this.side = side;
        this.finisher = finisher;
        cut = null;
    }

    private static Phase[] phasesFor(AnimationAccessor<? extends AttackAnimation> base) {
        Phase[] original = base.get().phases;
        // Some Epic Fight presets resolve the opening sword cut at t=0. Allow a
        // simultaneous counter-cut before damage without editing the shared sword animation.
        if (base != Animations.SWORD_AUTO1 && base != Animations.SWORD_DUAL_AUTO1) return original;
        Phase first = original[0];
        if (first.preDelay >= .15f) return original;
        Phase[] local = original.clone();
        float contact = Math.min(first.recovery, Math.max(first.contact, .23f));
        local[0] = new Phase(first.start, first.antic, Math.min(.15f, contact), contact,
                first.recovery, first.end, first.noStateBind, first.hand, first.colliders);
        return local;
    }

    @Override public void begin(LivingEntityPatch<?> patch) {
        super.begin(patch);
        SaberClash.windup(patch.getOriginal());
    }

    @Override public void loadAnimation() {
        animationClip = base.get().getAnimationClip();
        // Loading the source clip also reads its forward step, which belongs to that animation alone.
        if (cut != null) base.get().getProperty(ActionAnimationProperty.COORD)
                .ifPresent(step -> addProperty(ActionAnimationProperty.COORD, step));
    }

    @Override public float getPlaySpeed(LivingEntityPatch<?> patch, DynamicAnimation animation) {
        if (cut == null || !(patch instanceof PlayerPatch<?> player)) return super.getPlaySpeed(patch, animation);
        return cut.pace * player.getAttackSpeed(InteractionHand.MAIN_HAND) / Meridian.BASIS;
    }

    private static float smooth(float t, float a, float b) {
        float x = Mth.clamp((t - a) / Math.max(.001f, b - a), 0, 1);
        return x * x * (3 - 2 * x);
    }

    @Override public void modifyPose(DynamicAnimation animation, Pose pose, LivingEntityPatch<?> patch,
                                     float time, float partial) {
        super.modifyPose(animation, pose, patch, time, partial);
        if (cut != null) {
            Meridian.strike(patch, pose, cut, time, getTotalTime());
            return;
        }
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
        if (!(patch.getOriginal().getMainHandItem().getItem() instanceof SaberItem saber)) return;
        // Rotate the staff into the windup and roll the rear emitter through recovery.
        // The contact interval stays on the source clip's axis.
        float recover = Mth.sin(Mth.PI * reset);
        if (saber.design == Design.VESPER) {
            float orbit = side * (load - recover);
            rotate(pose, "Torso", -.085f * load, .21f * orbit, .13f * orbit);
            rotate(pose, "Head", .065f * load, -.15f * orbit, -.11f * orbit);
            rotate(pose, "Tool_R", .17f * recover, side * (.58f * load +
                    (finisher ? 2 * Mth.PI * reset : -.87f * recover)), .13f * orbit);
        } else if (saber.design == Design.SOLSTICE && !twin) {
            // Open the free arm as a counterweight, then fold it behind the riposte.
            rotate(pose, "Arm_L", .48f * follow - .29f * load, .16f * turn, .45f * (load + follow));
            rotate(pose, "Hand_L", -.42f * load, 0, -.21f * follow);
            rotate(pose, "Tool_R", -.28f * load + .32f * recover, -.38f * side * load,
                    side * (finisher ? .86f : .22f) * recover);
        }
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
