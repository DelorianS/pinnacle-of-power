package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.BladeForm;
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
 * Each catch answers the line it met, see {@link BladeForm}. A parry sweeps through instead of absorbing.
 */
final class ParryPose extends GuardAnimation {
    enum Move {
        RIGHT(9, BladeForm.RIGHT), LEFT(9, BladeForm.LEFT), HIGH(11, BladeForm.HIGH), HANG(10, BladeForm.HANG),
        LOW(10, BladeForm.LOW), WRAP(10, BladeForm.WRAP), PARRY(8, null), SPIN(14, null),
        TURNED(10, null), STAGGER(27, null), KNEEL(27, null);

        final int ticks;
        final BladeForm form;
        Move(int ticks, BladeForm form) {
            this.ticks = ticks;
            this.form = form;
        }
        boolean open() { return this == TURNED || this == STAGGER; }
    }

    /** The first six follow {@link BladeForm#code()}. */
    private static final Move[] CATCHES = {Move.RIGHT, Move.LEFT, Move.HIGH, Move.HANG, Move.LOW, Move.WRAP, Move.PARRY, Move.SPIN};
    static final int PARRY = 7, SPIN = 8;
    @SuppressWarnings("unchecked")
    static final AnimationAccessor<ParryPose>[] catches = new AnimationAccessor[CATCHES.length];
    static AnimationAccessor<ParryPose> turned, stagger, kneel;

    private final Move move;

    private ParryPose(AnimationAccessor<ParryPose> id, Move move) {
        super(move.ticks == 27 ? .07f : .04f, id, Armatures.BIPED);
        this.move = move;
    }

    static void register(yesman.epicfight.api.animation.AnimationManager.AnimationBuilder builder) {
        for (int i = 0; i < CATCHES.length; i++) {
            var move = CATCHES[i];
            catches[i] = builder.nextAccessor("saber/catch_" + move.name().toLowerCase(java.util.Locale.ROOT), a -> new ParryPose(a, move));
        }
        turned = builder.nextAccessor("saber/turned", a -> new ParryPose(a, Move.TURNED));
        kneel = builder.nextAccessor("saber/kneel", a -> new ParryPose(a, Move.KNEEL));
        stagger = builder.nextAccessor("saber/stagger", a -> new ParryPose(a, Move.STAGGER));
    }

    static AnimationAccessor<ParryPose> pick(int beat) { return catches[Mth.clamp(beat, 1, CATCHES.length) - 1]; }

    @Override public void loadAnimation() {
        // Every body path here is authored below. Clips with their own hip travel would lift the feet.
        animationClip = Animations.LONGSWORD_GUARD.get().getAnimationClip();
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
        float x = .10f, y = -.10f, z = -.41f + .13f * give - .07f * push, tilt = .70f, pitch = 1.30f - .16f * give;
        float weight = 1 - .85f * settle, legs = 1 - settle;
        switch (move) {
            case RIGHT, LEFT, HIGH, HANG, LOW, WRAP -> {
                var form = move.form;
                x = form.x;
                y = form.y - (form == BladeForm.HIGH ? .10f : .03f) * give + .04f * push;
                z += form.z + .41f;
                tilt = form.tilt + shiver;
                if (move == Move.WRAP) {
                    // Draw the point around in a tightening circle, then lead it off the line.
                    float turn = 2 * Mth.PI * (float) Mth.smoothstep(Mth.clamp(t / .62f, 0, 1));
                    float radius = .13f * (1 - settle);
                    x += radius * Mth.sin(turn);
                    y += radius * (Mth.cos(turn) - 1);
                    tilt += .62f * Mth.sin(turn);
                    pitch = .92f + .52f * Mth.cos(turn);
                }
                Footing.lunge(pose, form.knee * (.72f + .28f * give), form.lead, legs);
                Footing.shoulders(pose, form, give, push);
            }
            case SPIN -> {
                // Roll off the bind through a full turn and come out facing the opponent.
                float turn = (float) Mth.smoothstep(Mth.clamp((t - .14f) / .72f, 0, 1));
                float whirl = Mth.sin(Mth.PI * turn);
                x = .20f + .16f * whirl;
                y = -.13f - .10f * whirl;
                z = -.41f + .12f * whirl;
                tilt = -.62f - .88f * whirl;
                rotate(pose, "Root", 0, -2 * Mth.PI * turn, 0);
                rotate(pose, "Torso", .14f * whirl, -.32f * whirl, -.10f * whirl);
                // The head whips round last, eyes back on the opponent.
                rotate(pose, "Head", 0, .85f * Mth.sin(2 * Mth.PI * turn) + .2f * whirl, 0);
                Footing.lunge(pose, .30f + .34f * (1 - whirl), 1, legs);
            }
            case KNEEL -> {
                // Beaten down onto one knee under a level blade, then driven back up.
                float down = (float) Mth.smoothstep(Mth.clamp(t / .16f, 0, 1)) * (1 - (float) Mth.smoothstep(Mth.clamp((t - .66f) / .34f, 0, 1)));
                float shake = .05f * Mth.sin(t * 74) * down;
                x = .20f;
                y = -.05f + .20f * down + shake;
                z = -.36f;
                tilt = 1.36f + shake;
                weight = Mth.clamp(down * 1.6f + (1 - t), 0, 1);
                Footing.kneel(pose, down, weight);
                rotate(pose, "Torso", .26f * down, .18f * down, .06f * down);
                rotate(pose, "Chest", .10f * down + shake, 0, 0);
                rotate(pose, "Head", -.40f * down, -.12f * down, 0);
            }
            case PARRY -> {
                float sweep = (float) Mth.smoothstep(Mth.clamp(t / .45f, 0, 1));
                x = Mth.lerp(sweep, -.17f, .33f);
                y = Mth.lerp(sweep, -.31f, .01f);
                tilt = Mth.lerp(sweep, .95f, -.92f);
                z = -.36f - .11f * bump(t, 0, .7f);
                rotate(pose, "Torso", .08f * push, Mth.lerp(sweep, .30f, -.31f) * (1 - settle), 0);
                rotate(pose, "Head", 0, Mth.lerp(sweep, -.23f, .25f) * (1 - settle), 0);
                Footing.lunge(pose, .50f, 1, legs);
            }
            case TURNED -> {
                // The spent blade is carried out and down, dragging the shoulder after it.
                float drag = bump(t, -.22f, 1.05f);
                x = .16f + .26f * drag;
                y = -.18f - .14f * drag;
                tilt = -.45f - 1.12f * drag;
                rotate(pose, "Torso", .14f * drag, -.52f * drag, -.12f * drag);
                rotate(pose, "Head", 0, .38f * drag, .08f * drag);
                Footing.lunge(pose, .55f, -1, drag);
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
                // One foot thrown back to stay upright.
                Footing.lunge(pose, .62f, -1, reel);
            }
        }
        boolean paired = SaberItem.lit(fighter.getOffhandItem()), staff = saber.design == Design.VESPER;
        var axis = new Quaternionf().rotateZ(tilt).rotateX(pitch);
        var hand = new Vector3f(x, y, z);
        GripSolver.arm(patch.getArmature(), pose, 1, hand, axis, weight);
        if (paired) {
            // Cross the second blade under the first, opening as the pair pushes away.
            var left = new Vector3f(-x * .7f - .13f, y - .05f, z + .03f);
            GripSolver.arm(patch.getArmature(), pose, -1, left, new Quaternionf().rotateZ(-tilt * .82f).rotateX(1.22f), weight);
        } else if (!move.open() && move != Move.SPIN && (move == Move.KNEEL || saber.design != Design.SOLSTICE
                || saber.form == SaberForm.MERIDIAN || saber.form == SaberForm.DOMINION || saber.form == SaberForm.STILLWATER)) {
            var support = axis.transform(new Vector3f(0, 0, staff ? -.21f : .19f)).add(hand);
            GripSolver.arm(patch.getArmature(), pose, -1, support, axis, weight);
        }
    }
}
