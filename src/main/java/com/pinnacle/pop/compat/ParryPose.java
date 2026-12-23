package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.BladeLock;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.GuardAnimation;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import static com.pinnacle.pop.compat.SaberStance.rotate;

/**
 * The blade is already across the line when a cut arrives, gives under the weight, then presses back.
 * Three catches alternate sides and finish high. A parry sweeps through instead of absorbing.
 */
final class ParryPose extends GuardAnimation {
    enum Move {
        RIGHT(9, .20f, -.13f, -.62f), LEFT(9, -.13f, -.19f, .84f), HIGH(11, .15f, .13f, 1.24f),
        PARRY(8, .10f, -.10f, .70f), TURNED(10, .34f, -.28f, -1.35f), STAGGER(27, .42f, .02f, -1.10f);

        final int ticks;
        final float x, y, tilt;
        Move(int ticks, float x, float y, float tilt) {
            this.ticks = ticks;
            this.x = x;
            this.y = y;
            this.tilt = tilt;
        }
    }

    private static final Move[] CATCHES = {Move.RIGHT, Move.LEFT, Move.HIGH, Move.PARRY};
    @SuppressWarnings("unchecked")
    static final AnimationAccessor<ParryPose>[] catches = new AnimationAccessor[CATCHES.length];
    static AnimationAccessor<ParryPose> turned, stagger;

    private final Move move;

    private ParryPose(AnimationAccessor<ParryPose> id, Move move) {
        super(move == Move.STAGGER ? .07f : .04f, id, Armatures.BIPED);
        this.move = move;
    }

    static void register(yesman.epicfight.api.animation.AnimationManager.AnimationBuilder builder) {
        for (int i = 0; i < CATCHES.length; i++) {
            var move = CATCHES[i];
            catches[i] = builder.nextAccessor("saber/catch_" + move.name().toLowerCase(java.util.Locale.ROOT), a -> new ParryPose(a, move));
        }
        turned = builder.nextAccessor("saber/turned", a -> new ParryPose(a, Move.TURNED));
        stagger = builder.nextAccessor("saber/stagger", a -> new ParryPose(a, Move.STAGGER));
    }

    static AnimationAccessor<ParryPose> pick(int beat) { return catches[Mth.clamp(beat, 1, CATCHES.length) - 1]; }

    @Override public void loadAnimation() {
        animationClip = (move == Move.STAGGER ? Animations.GREATSWORD_GUARD_BREAK : Animations.LONGSWORD_GUARD)
                .get().getAnimationClip();
    }

    @Override public float getPlaySpeed(LivingEntityPatch<?> patch, DynamicAnimation animation) {
        return getTotalTime() * 20 / move.ticks * BladeLock.speed(patch.getOriginal());
    }

    private static float bump(float t, float from, float to) {
        return Mth.sin(Mth.PI * Mth.clamp((t - from) / (to - from), 0, 1));
    }

    @Override public void modifyPose(DynamicAnimation anim, Pose pose, LivingEntityPatch<?> patch, float time, float partial) {
        super.modifyPose(anim, pose, patch, time, partial);
        var fighter = patch.getOriginal();
        if (!(fighter.getMainHandItem().getItem() instanceof SaberItem saber)) return;
        float t = Mth.clamp(time / getTotalTime(), 0, 1);
        // Contact lands on the first frame. Give, hold the bind, then push the line back.
        float give = (1 - t) * (1 - t);
        float push = bump(t, .28f, .95f);
        float settle = (float) Mth.smoothstep(Mth.clamp((t - .62f) / .38f, 0, 1));
        float shiver = .03f * Mth.sin(t * 61) * give;
        float side = Math.signum(move.tilt);
        float x = move.x, y = move.y, z = -.41f + .13f * give - .07f * push, tilt = move.tilt + shiver;
        float weight = 1 - .85f * settle;
        switch (move) {
            case RIGHT, LEFT -> {
                rotate(pose, "Torso", -.07f * give + .10f * push, -.24f * side * give + .12f * side * push, -.09f * side * give);
                rotate(pose, "Chest", shiver, -.20f * side * give, 0);
                rotate(pose, "Head", .05f * give, .27f * side * give, 0);
            }
            case HIGH -> {
                // Knees take the weight of an overhead cut.
                rotate(pose, "Torso", .16f * give - .05f * push, .10f * give, 0);
                rotate(pose, "Chest", -.10f * give + shiver, 0, 0);
                rotate(pose, "Head", -.24f * give, 0, 0);
                rotate(pose, "Thigh_R", -.30f * give, 0, .07f);
                rotate(pose, "Leg_R", .46f * give, 0, 0);
                rotate(pose, "Thigh_L", -.24f * give, 0, -.07f);
                rotate(pose, "Leg_L", .40f * give, 0, 0);
            }
            case PARRY -> {
                float sweep = (float) Mth.smoothstep(Mth.clamp(t / .45f, 0, 1));
                x = Mth.lerp(sweep, -.17f, .33f);
                y = Mth.lerp(sweep, -.31f, .01f);
                tilt = Mth.lerp(sweep, .95f, -.92f);
                z = -.36f - .11f * bump(t, 0, .7f);
                rotate(pose, "Torso", .08f * push, Mth.lerp(sweep, .30f, -.31f) * (1 - settle), 0);
                rotate(pose, "Head", 0, Mth.lerp(sweep, -.23f, .25f) * (1 - settle), 0);
            }
            case TURNED -> {
                // The spent blade is carried out and down, dragging the shoulder after it.
                float drag = bump(t, -.22f, 1.05f);
                x = .16f + .26f * drag;
                y = -.18f - .14f * drag;
                tilt = -.45f - 1.12f * drag;
                rotate(pose, "Torso", .14f * drag, -.52f * drag, -.12f * drag);
                rotate(pose, "Head", 0, .38f * drag, .08f * drag);
                rotate(pose, "Thigh_R", .26f * drag, 0, .08f * drag);
            }
            case STAGGER -> {
                float reel = (1 - t) * Mth.clamp(t / .09f, 0, 1);
                x = .30f + .17f * reel;
                y = -.24f + .40f * reel;
                z = -.24f + .22f * reel;
                tilt = -.55f - 1.05f * reel;
                weight = Mth.clamp(1.25f - t * 1.2f, 0, 1);
                rotate(pose, "Torso", -.30f * reel, -.27f * reel, .10f * reel);
                rotate(pose, "Head", .20f * reel, .16f * reel, -.12f * reel);
                rotate(pose, "Arm_L", -.50f * reel, 0, -.78f * reel);
                rotate(pose, "Thigh_L", .34f * reel, 0, 0);
            }
        }
        boolean paired = SaberItem.lit(fighter.getOffhandItem()), staff = saber.design == Design.VESPER;
        var axis = new Quaternionf().rotateZ(tilt).rotateX(1.30f - .16f * give);
        var hand = new Vector3f(x, y, z);
        GripSolver.arm(patch.getArmature(), pose, 1, hand, axis, weight);
        if (paired) {
            // Cross the second blade under the first, opening as the pair pushes away.
            var left = new Vector3f(-x * .7f - .13f, y - .05f, z + .03f);
            GripSolver.arm(patch.getArmature(), pose, -1, left, new Quaternionf().rotateZ(-tilt * .82f).rotateX(1.22f), weight);
        } else if (move != Move.STAGGER && move != Move.TURNED && (saber.design != Design.SOLSTICE
                || saber.form == SaberForm.MERIDIAN || saber.form == SaberForm.DOMINION || saber.form == SaberForm.STILLWATER)) {
            var support = axis.transform(new Vector3f(0, 0, staff ? -.21f : .19f)).add(hand);
            GripSolver.arm(patch.getArmature(), pose, -1, support, axis, weight);
        }
    }
}
