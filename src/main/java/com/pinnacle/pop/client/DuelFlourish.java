package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.combat.Flourish;
import com.pinnacle.pop.item.SaberItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import java.util.WeakHashMap;

/** Vanilla-safe half: state, wrist paths and the plain model. Epic Fight bodies are posed by {@link EpicFlourish}.
 * Plays {@link Flourish} over whatever the fighter is doing. A real cut, catch or guard takes the blade back at once. */
public final class DuelFlourish {
    record Act(Flourish style, int start) {}
    private static final WeakHashMap<LivingEntity, Act> acts = new WeakHashMap<>();

    // Tick, then hand right, up and back of the chest, blade yaw, unwrapped pitch and wrist roll.
    static final float GUARD = 1.10f, TURN = 2 * Mth.PI;
    private static final float[][] SALUTE = {
            {0, .18f, -.28f, -.36f, 0, GUARD, 0}, {6, .05f, -.08f, -.34f, 0, 1.57f, 0}, {12, .05f, -.08f, -.34f, 0, 1.60f, 0},
            {18, .36f, .12f, -.10f, .22f, .62f, .24f}, {22, .38f, .17f, .02f, -.16f, .06f, .10f}, {32, .38f, .16f, .03f, -.18f, .02f, .10f},
            {38, .18f, -.28f, -.36f, 0, GUARD, 0}};
    private static final float[][] MENACE = {
            {0, .20f, -.28f, -.36f, 0, GUARD, 0}, {7, .48f, -.30f, -.14f, .85f, -.22f, .30f}, {17, .50f, -.33f, -.08f, .98f, -.46f, .34f},
            {21, .44f, -.24f, -.16f, .46f, -1.90f, .30f}, {25, .43f, -.12f, -.16f, .20f, -3.70f, .20f}, {34, .20f, -.28f, -.36f, 0, GUARD - TURN, 0}};
    private static final float[][] TWIRL = {
            {0, .20f, -.28f, -.36f, 0, GUARD, 0}, {3, .40f, -.23f, -.34f, .14f, -.05f, .10f}, {6.5f, .43f, -.26f, -.27f, .20f, -2.05f, .12f},
            {10, .42f, -.20f, -.28f, .14f, -3.95f, .10f}, {15, .20f, -.28f, -.36f, 0, GUARD - TURN, 0}};
    private static final float[][] CLOSE = {
            {0, .20f, -.28f, -.36f, 0, GUARD, 0}, {4, .40f, -.21f, -.36f, .12f, -.05f, .10f}, {8, .43f, -.25f, -.28f, .20f, -2.20f, .12f},
            {12, .42f, -.17f, -.27f, .16f, -4.40f, .12f}, {17, .46f, -.34f, -.16f, .62f, -6.94f, .26f}, {28, .46f, -.36f, -.13f, .66f, -7.02f, .28f},
            {36, .20f, -.28f, -.36f, 0, GUARD - TURN, 0}};

    private DuelFlourish() {}

    public static void play(LivingEntity fighter, int style) {
        var all = Flourish.values();
        if (style >= 0 && style < all.length) acts.put(fighter, new Act(all[style], fighter.tickCount));
    }

    static void stop(LivingEntity fighter) { acts.remove(fighter); }

    static Act live(LivingEntity fighter, float partial) {
        if (acts.isEmpty()) return null;
        var act = acts.get(fighter);
        if (act == null) return null;
        float age = fighter.tickCount + partial - act.start;
        if (age < act.style.life && age >= -1 && fighter.isAlive() && fighter.hurtTime == 0 && SaberItem.lit(fighter.getMainHandItem())) return act;
        acts.remove(fighter);
        return null;
    }

    static float ease(float t) { return (float) Mth.smoothstep(Mth.clamp(t, 0, 1)); }

    // Tangents stay flat at holds and turning points, so the wrist never overshoots its key.
    static float[] sample(float[][] keys, float t) {
        int i = 0;
        while (i < keys.length - 2 && t >= keys[i + 1][0]) i++;
        float h = keys[i + 1][0] - keys[i][0], f = Mth.clamp((t - keys[i][0]) / h, 0, 1), f2 = f * f, f3 = f2 * f;
        var v = new float[6];
        for (int k = 0; k < 6; k++)
            v[k] = (2 * f3 - 3 * f2 + 1) * keys[i][k + 1] + (f3 - 2 * f2 + f) * h * slope(keys, i, k + 1)
                    + (3 * f2 - 2 * f3) * keys[i + 1][k + 1] + (f3 - f2) * h * slope(keys, i + 1, k + 1);
        return v;
    }

    private static float slope(float[][] keys, int i, int k) {
        if (i == 0 || i == keys.length - 1) return 0;
        float a = (keys[i][k] - keys[i - 1][k]) / (keys[i][0] - keys[i - 1][0]);
        float b = (keys[i + 1][k] - keys[i][k]) / (keys[i + 1][0] - keys[i][0]);
        return a * b <= 0 ? 0 : 2 * a * b / (a + b);
    }

    static float[][] path(Flourish style) {
        return switch (style) {
            case SALUTE -> SALUTE;
            case MENACE -> MENACE;
            case CLOSE -> CLOSE;
            default -> TWIRL;
        };
    }

    /** Vanilla bodies have one joint per limb. Shoulders carry the same beats. */
    static void apply(LivingEntity fighter, HumanoidModel<?> model, float partial) {
        var act = live(fighter, partial);
        if (act == null) return;
        if (fighter.swinging) {
            acts.remove(fighter);
            return;
        }
        float t = Math.max(0, fighter.tickCount + partial - act.start), life = act.style.life;
        float weight = Math.min(ease(t / 3), ease((life - t) / 4));
        float x, y = 0, z = 0, lx = -.25f, ly = 0, lz = -.12f;
        switch (act.style) {
            case SALUTE -> {
                float draw = ease((t - 13) / 8);
                x = Mth.lerp(draw, -1.75f, -2.70f);
                y = Mth.lerp(draw, -.55f, .35f);
                lx = Mth.lerp(draw, -.25f, -1.62f);
                ly = .10f * draw;
                model.rightLeg.xRot += .32f * draw * weight;
                model.leftLeg.xRot -= .32f * draw * weight;
            }
            case MENACE -> { x = -.42f - 1.1f * ease((t - 17) / 9); z = .85f * (1 - ease((t - 17) / 9)); }
            case COIL -> {
                x = -2.75f; y = -.25f; lx = -2.65f; ly = .35f;
                model.body.xRot += .18f * weight;
                model.rightLeg.xRot += .55f * weight;
                model.leftLeg.xRot -= .55f * weight;
            }
            case WARD -> { x = -1.50f; y = -.45f; lx = -1.50f; ly = .55f; }
            case CLOSE -> { float low = ease((t - 12) / 5); x = Mth.lerp(low, -1.5f + .55f * Mth.sin(t * TURN / 12), -.40f); z = .50f * low; }
            default -> { x = -1.35f + .60f * Mth.sin(t * TURN / life); y = .30f * Mth.cos(t * TURN / life); }
        }
        blend(model.rightArm, weight, x, y, z);
        blend(model.leftArm, weight, lx, ly, lz);
    }

    private static void blend(net.minecraft.client.model.geom.ModelPart part, float weight, float x, float y, float z) {
        part.xRot = Mth.lerp(weight, part.xRot, x);
        part.yRot = Mth.lerp(weight, part.yRot, y);
        part.zRot = Mth.lerp(weight, part.zRot, z);
    }

    /** First person: only the turn of the wrist after a win, and the one before a flurry's last crossing, belong in view. */
    static void hand(PoseStack pose, LivingEntity fighter, float side, float partial) {
        var act = live(fighter, partial);
        if (act == null) return;
        float t = Math.max(0, fighter.tickCount + partial - act.start);
        if (act.style == Flourish.TWIRL && DuelFlurry.style(fighter) >= 0) {
            float turn = ease((t - 3) / 7.5f), swell = Mth.sin(Mth.PI * turn);
            pose.translate(-side * .30 * swell, .10 * swell, -.16 * swell);
            pose.mulPose(Axis.ZP.rotation(side * TURN * turn));
            pose.mulPose(Axis.XP.rotation(-.35f * swell));
            return;
        }
        if (act.style != Flourish.CLOSE) return;
        float out = ease(t / 4) * (1 - ease((t - 28) / 8)), low = ease((t - 13) / 5) * (1 - ease((t - 28) / 8));
        pose.translate(side * .10 * out, .05 * out - .10 * low, -.10 * out);
        pose.mulPose(Axis.ZP.rotation(-side * (.18f * out + .62f * low)));
        pose.mulPose(Axis.XP.rotation(-TURN * ease(t / 14) - .42f * low));
    }
}
