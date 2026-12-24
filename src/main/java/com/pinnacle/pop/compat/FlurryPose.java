package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.BladeFlurry;
import com.pinnacle.pop.combat.BladeForm;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.AnimationManager.AnimationBuilder;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.GuardAnimation;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import static com.pinnacle.pop.combat.BladeFlurry.BEATS;
import static com.pinnacle.pop.combat.BladeFlurry.END;
import static com.pinnacle.pop.compat.SaberStance.rotate;

/**
 * One half of a flurry. Every contact is drawn from the same {@link BladeForm} table the sparks use, so both halves meet
 * in the middle. Between contacts the blade is drawn back on the side it will strike from, and before the last one each
 * fighter turns: a full spin of the body, or two turns of the blade in front of it.
 */
final class FlurryPose extends GuardAnimation {
    /** Two per choreography, the fighter who leads and then the other. */
    @SuppressWarnings("unchecked")
    static final AnimationAccessor<FlurryPose>[] clips = new AnimationAccessor[BladeFlurry.STYLES * 2];

    private static final float SPIN_FROM = 39.5f, SPIN_TO = 51;

    static void register(AnimationBuilder builder) {
        for (int i = 0; i < clips.length; i++) {
            int style = i / 2;
            boolean lead = i % 2 == 0;
            clips[i] = builder.nextAccessor("saber/flurry_" + style + (lead ? "_lead" : "_answer"), a -> new FlurryPose(a, style, lead));
        }
    }

    private final int style;
    private final boolean lead;

    private FlurryPose(AnimationAccessor<FlurryPose> id, int style, boolean lead) {
        super(.09f, id, Armatures.BIPED);
        this.style = style;
        this.lead = lead;
    }

    @Override public void loadAnimation() { animationClip = Animations.LONGSWORD_GUARD.get().getAnimationClip(); }

    // Contact ticks come from the server, so a hit pause would only pull the blades off the beat.
    @Override public float getPlaySpeed(LivingEntityPatch<?> patch, DynamicAnimation animation) { return getTotalTime() * 20 / (END + 1); }

    private static float ease(float t) { return (float) Mth.smoothstep(Mth.clamp(t, 0, 1)); }

    /** Hand right, up and back, blade tilt and pitch, shoulder turn, forward bend. */
    private static final int X = 0, Y = 1, Z = 2, TILT = 3, PITCH = 4, TURN = 5, BEND = 6;
    private static final float[] READY = {.16f, -.20f, -.38f, .10f, 1.25f, 0, .02f};

    private float[] contact(int beat) {
        var form = BladeFlurry.line(style, beat, lead);
        boolean strike = BladeFlurry.strikes(beat, lead);
        return new float[]{form.x * (strike ? .8f : 1), form.y, form.z - (strike ? .09f : 0), form.tilt, strike ? 1.02f : 1.30f,
                form.turn * (strike ? -.8f : .7f), form.bend + (strike ? .15f : .02f)};
    }

    /** Drawn back on the side the next line starts from. A strike loads further than an answer. */
    private float[] load(int beat) {
        var form = BladeFlurry.line(style, beat, lead);
        boolean strike = BladeFlurry.strikes(beat, lead);
        float side = form == BladeForm.LEFT ? -1 : 1, reach = strike ? 1 : .45f;
        float low = form == BladeForm.LOW ? -1 : 1;
        return new float[]{side * (.16f + .18f * reach), low > 0 ? -.10f + .32f * reach : -.24f - .10f * reach, -.34f + .14f * reach,
                form.tilt * .55f, 1.35f + .95f * reach * low, side * .46f * reach, -.10f * reach * low};
    }

    private float[] sample(float t) {
        int next = 0;
        while (next < BEATS.length && t >= BEATS[next]) next++;
        if (next == BEATS.length) return mix(contact(next - 1), READY, .6f * ease((t - BEATS[next - 1]) / 5));
        float from = next == 0 ? 0 : BEATS[next - 1], span = BEATS[next] - from;
        float f = (t - from) / span;
        var start = next == 0 ? READY : contact(next - 1);
        float peak = next == BEATS.length - 1 ? .78f : .52f;
        // Hold the bind for an instant, ease out into the load, then accelerate all the way into contact.
        if (f < peak) return mix(start, load(next), ease((f / peak - .10f) / .90f));
        float drive = (f - peak) / (1 - peak);
        return mix(load(next), contact(next), drive * drive * (1.6f - .6f * drive));
    }

    private static float[] mix(float[] a, float[] b, float f) {
        var v = new float[a.length];
        for (int i = 0; i < v.length; i++) v[i] = Mth.lerp(f, a[i], b[i]);
        return v;
    }

    @Override public void modifyPose(DynamicAnimation anim, Pose pose, LivingEntityPatch<?> patch, float time, float partial) {
        super.modifyPose(anim, pose, patch, time, partial);
        var fighter = patch.getOriginal();
        if (!(fighter.getMainHandItem().getItem() instanceof SaberItem saber)) return;
        boolean paired = SaberItem.lit(fighter.getOffhandItem()), staff = saber.design == Design.VESPER;
        float t = Mth.clamp(time / getTotalTime(), 0, 1) * (END + 1);
        var v = sample(t);

        // Feet: settle into each contact on the foot that carries it, and pass through between them.
        int near = 0;
        for (int i = 1; i < BEATS.length; i++) if (Math.abs(t - BEATS[i]) < Math.abs(t - BEATS[near])) near = i;
        var form = BladeFlurry.line(style, near, lead);
        boolean strike = BladeFlurry.strikes(near, lead);
        float plant = 1 - ease((Math.abs(t - BEATS[near]) - .8f) / 3.4f);
        int foot = strike ? near % 2 == 0 ? 1 : -1 : form.lead;
        Footing.lunge(pose, form.knee * (strike ? 1.05f : .85f), foot, plant);

        float gap = Mth.clamp((t - SPIN_FROM) / (SPIN_TO - SPIN_FROM), 0, 1), whirl = Mth.sin(Mth.PI * gap);
        boolean body = style == 0 || style == 2 && lead, wheel = !body;
        rotate(pose, "Torso", v[BEND], v[TURN], 0);
        rotate(pose, "Chest", 0, v[TURN] * .55f, 0);
        rotate(pose, "Head", -v[BEND] * .7f, -v[TURN] * 1.35f, 0);
        float weight = Math.min(1, t / 3);
        if (whirl > 0 && body) {
            // Turn away from the last bind. The head comes round last.
            float turn = ease(gap), way = lead ? -1 : 1;
            rotate(pose, "Root", 0, way * 2 * Mth.PI * turn, 0);
            rotate(pose, "Torso", .16f * whirl, way * .34f * whirl, 0);
            rotate(pose, "Head", 0, -way * (.80f * Mth.sin(2 * Mth.PI * turn) + .2f * whirl), 0);
            v[X] = Mth.lerp(whirl, v[X], .40f);
            v[Y] = Mth.lerp(whirl, v[Y], -.22f);
            v[TILT] = Mth.lerp(whirl, v[TILT], -1.45f);
            v[PITCH] = Mth.lerp(whirl, v[PITCH], 1.20f);
        }
        var axis = new Quaternionf().rotateZ(v[TILT]).rotateX(v[PITCH]);
        if (whirl > 0 && wheel) {
            // Two turns of the wrist, the blade drawing a disc in front of the body.
            float spin = -4 * Mth.PI * ease(gap);
            float hold = Math.min(1, whirl * 2.4f);
            var disc = new Quaternionf().rotateZ(v[TILT] + spin * (lead ? 1 : -1)).rotateX(1.50f);
            axis = hold >= 1 ? disc : axis.slerp(disc, hold);
            v[X] = Mth.lerp(hold, v[X], .17f + .05f * Mth.cos(spin));
            v[Y] = Mth.lerp(hold, v[Y], -.08f + .05f * Mth.sin(spin));
            v[Z] = Mth.lerp(hold, v[Z], -.47f);
        }
        var hand = new Vector3f(v[X], v[Y], v[Z]);
        GripSolver.arm(patch.getArmature(), pose, 1, hand, axis, weight);
        boolean both = !body && !wheel || whirl <= .02f;
        if (paired) {
            // The second blade follows half a beat behind on the other side.
            var trail = sample(Math.max(0, t - 2.2f));
            GripSolver.arm(patch.getArmature(), pose, -1, new Vector3f(-Math.abs(trail[X]) - .16f, trail[Y] - .08f, trail[Z] + .06f),
                    new Quaternionf().rotateZ(-trail[TILT] * .7f).rotateX(trail[PITCH] - .1f), weight);
        } else if (both && (staff || saber.design != Design.SOLSTICE || saber.form != SaberForm.NATIVE)) {
            var support = axis.transform(new Vector3f(0, 0, staff ? -.21f : .19f)).add(hand);
            GripSolver.arm(patch.getArmature(), pose, -1, support, axis, weight);
        } else {
            // A free hand balances behind the blade.
            GripSolver.arm(patch.getArmature(), pose, -1, new Vector3f(-.40f - .10f * whirl, -.16f + .14f * whirl, -.06f),
                    new Quaternionf().rotateX(.6f), weight);
        }
    }
}
