package com.pinnacle.pop.compat;

import net.minecraft.util.Mth;
import com.pinnacle.pop.combat.BladeForm;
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
        finisher = cut == Meridian.Cut.SUNDOWN || cut == Meridian.Cut.SUNDER;
    }

    boolean keyedGrip() { return cut != null; }

    int line() {
        if (cut != null) return switch (cut) {
            case BREAKER, SLOPE, RIPOSTE, HORIZON, HEW -> BladeForm.FOREHAND;
            case BACKHAND -> BladeForm.BACKHAND;
            case ASCENT, REVERSAL, STAFF_RETURN -> BladeForm.RISING;
            case THRUST -> BladeForm.THRUST;
            case SUNDER, SUNDOWN -> BladeForm.OVERHEAD;
        };
        if (this == SaberCombat.lance.get() || this == SaberCombat.point.get() || this == SaberCombat.cinderThrust.get()
                || this == SaberCombat.needle.get()) return BladeForm.THRUST;
        if (this == SaberCombat.rising.get()) return BladeForm.RISING;
        return finisher ? BladeForm.OVERHEAD : side > 0 ? BladeForm.FOREHAND : BladeForm.BACKHAND;
    }

    int guardPressure() {
        return cut != null && cut.pressure() ? (finisher ? 13 : 7) : 0;
    }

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

    // Keep the original contact data. Only the movement and next-basic lockout change.
    @Override protected void bindPhaseState(Phase phase) {
        float recovery = Math.min(phase.recovery, phase.contact + .125f);
        super.bindPhaseState(new Phase(phase.start, phase.antic, phase.preDelay, phase.contact, recovery,
                phase.end, phase.noStateBind, phase.hand, phase.colliders));
    }

    @Override public void begin(LivingEntityPatch<?> patch) {
        super.begin(patch);
        if (patch.getOriginal() instanceof net.minecraft.server.level.ServerPlayer p) {
            SaberFlow.interrupt(p);
            com.pinnacle.pop.combat.BladeGuard.drop(p);
        }
        SaberClash.windup(patch.getOriginal());
    }

    @Override public void loadAnimation() {
        animationClip = base.get().getAnimationClip();
        // Loading the source clip also reads its forward step, which belongs to that animation alone.
        if (cut != null) base.get().getProperty(ActionAnimationProperty.COORD)
                .ifPresent(step -> addProperty(ActionAnimationProperty.COORD, step));
    }

    @Override public float getPlaySpeed(LivingEntityPatch<?> patch, DynamicAnimation animation) {
        float rate = cut != null && patch instanceof PlayerPatch<?> player
                ? cut.pace * player.getAttackSpeed(InteractionHand.MAIN_HAND) / Meridian.BASIS
                : super.getPlaySpeed(patch, animation);
        // Keep the load readable even on faster hilts, while retaining their speed advantage.
        if (cut != null && cut.pressure() && patch instanceof PlayerPatch<?>)
            rate = Math.min(rate,cut.pace*1.48f);
        if (patch instanceof PlayerPatch<?>) {
            // During link construction the outgoing track may be empty (NaN clock) or
            // belong to the preceding move. Start a fresh clock in either case.
            var track = patch.getAnimator().getPlayerFor(null);
            float time = track.getAnimation().get() == this && Float.isFinite(track.getElapsedTime())
                    ? track.getElapsedTime() : 0;
            if (this == SaberCombat.spinCut.get()) {
                // The stock cut can hit on tick two, before the dash reaches its target.
                // Keep the blade wound through the turn, then accelerate out of contact.
                float drive = smooth(time,phases[0].preDelay,phases[0].contact+.015f);
                rate = .91f + (rate-.91f)*drive;
            } else if (this == SaberCombat.powerCut.get()) {
                float contact = phases[0].preDelay;
                rate *= .74f + .54f*smooth(time,contact-.12f,contact) - .45f*smooth(time,contact+.08f,contact+.22f);
            } else if (cut==null && !finisher) rate *= heavy ? 1.035f : 1.095f;
        } else if (patch.getOriginal() instanceof com.pinnacle.pop.entity.SaberDuelist && this == SaberCombat.pirouette.get()) {
            // Eight ticks of turning is the tell. The cut itself comes out at full speed.
            var track = patch.getAnimator().getPlayerFor(null);
            float time = track.getAnimation().get() == this && Float.isFinite(track.getElapsedTime()) ? track.getElapsedTime() : 0;
            if (time < phases[0].preDelay) rate = Math.min(rate, phases[0].preDelay * 20 / 8);
        } else if (patch.getOriginal() instanceof com.pinnacle.pop.entity.SaberDuelist && !finisher) {
            // Keep the windup readable. Accelerate the reset after the blade has passed the target.
            var track = patch.getAnimator().getPlayerFor(null);
            float end = phases[phases.length - 1].contact;
            if (track.getAnimation().get() == this && Float.isFinite(track.getElapsedTime()))
                rate *= 1 + .55f * smooth(track.getElapsedTime(), end + .06f, end + .26f);
        }
        return rate * com.pinnacle.pop.combat.BladeLock.speed(patch.getOriginal());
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
        if (this == SaberCombat.spinCut.get()) {
            float coil = Mth.sin(Mth.PI*smooth(time,0,phases[0].contact));
            rotate(pose,"Torso",.18f*coil,-.65f*coil,.24f*coil);
            rotate(pose,"Head",-.11f*coil,.50f*coil,-.16f*coil);
        }
        if (this == SaberCombat.pirouette.get()) {
            // One full turn on the ball of the foot, finished before the blade is live.
            float turn = smooth(time, 0, phases[0].preDelay), whirl = Mth.sin(Mth.PI * turn);
            rotate(pose, "Root", 0, -2 * Mth.PI * turn, 0);
            rotate(pose, "Torso", .16f * whirl, .24f * whirl, .08f * whirl);
            rotate(pose, "Head", 0, .85f * Mth.sin(2 * Mth.PI * turn), 0);
            Footing.lunge(pose, .42f, 1, whirl);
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
        // After blade contact, the hips brake first and the shoulders travel
        // through the arc. Both offsets settle before the next attack phase.
        if (time > phase.contact && time < end) {
            float progress = (time-phase.contact)/(end-phase.contact);
            float brake = Mth.sin(Mth.PI * smooth(progress,0,.72f));
            float drag = Mth.sin(Mth.PI * smooth(progress,.08f,1));
            float torque = side * (heavy ? .24f : .13f) * (finisher ? 1.25f : 1);
            rotate(pose,"Torso",.055f*brake,torque*brake,0);
            rotate(pose,"Chest",-.04f*drag,-torque*drag,0);
            rotate(pose,"Head",0,torque*(drag-brake),0);
        }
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
