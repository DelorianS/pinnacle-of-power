package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.SaberClash;
import com.pinnacle.pop.item.SaberItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.WeakHashMap;

import static com.pinnacle.pop.combat.BladeLock.*;

/** Blade contact on vanilla humanoid models and the vanilla first-person hand. Epic Fight plays its own clips. */
public final class DuelPose {
    private enum Role { CATCH, PRESS, PARRY, RECOIL, REEL, BIND }
    private record Beat(Role role, float side, int start, int life) {}
    private static final WeakHashMap<LivingEntity, Beat> beats = new WeakHashMap<>();

    private DuelPose() {}

    /** {@code attacker} struck, {@code defender} answered. */
    public static void contact(LivingEntity attacker, LivingEntity defender, int kind, int beat, int winner) {
        float side = beat == 2 ? -1 : 1;
        switch (kind) {
            case GUARD -> {
                set(defender, Role.CATCH, beat == 3 ? 0 : side, beat == 3 ? 10 : 8);
                set(attacker, Role.PRESS, side, 6);
            }
            case PARRY -> {
                set(defender, Role.PARRY, 1, 9);
                set(attacker, Role.RECOIL, 1, 12);
            }
            case LOCK -> {
                set(defender, Role.BIND, 1, DURATION);
                set(attacker, Role.BIND, 1, DURATION);
            }
            case CANCEL -> {
                beats.remove(attacker);
                beats.remove(defender);
            }
            case STAGGER -> {
                set(defender, Role.REEL, 1, 26);
                set(attacker, Role.PRESS, 1, 6);
            }
            case BREAK -> {
                if (winner < 0) {
                    set(attacker, Role.RECOIL, 1, 11);
                    set(defender, Role.RECOIL, -1, 11);
                } else {
                    set(winner == attacker.getId() ? attacker : defender, Role.PARRY, 1, 10);
                    set(winner == attacker.getId() ? defender : attacker, Role.REEL, 1, 26);
                }
            }
            default -> {
                set(attacker, Role.RECOIL, side, 9);
                set(defender, Role.RECOIL, -side, 9);
            }
        }
    }

    private static void set(LivingEntity fighter, Role role, float side, int life) {
        beats.put(fighter, new Beat(role, side, fighter.tickCount, life));
    }

    private static Beat live(LivingEntity fighter, float partial) {
        var beat = beats.get(fighter);
        if (beat == null) return null;
        if (fighter.tickCount + partial >= beat.start + beat.life || !SaberItem.lit(fighter.getMainHandItem())) {
            beats.remove(fighter);
            return null;
        }
        return beat;
    }

    private static float ease(float t) { return (float)Mth.smoothstep(Mth.clamp(t, 0, 1)); }

    private static void aim(ModelPart part, float weight, float x, float y, float z) {
        part.xRot = Mth.lerp(weight, part.xRot, x);
        part.yRot = Mth.lerp(weight, part.yRot, y);
        part.zRot = Mth.lerp(weight, part.zRot, z);
    }

    public static void apply(LivingEntity fighter, HumanoidModel<?> model, float partial) {
        if (beats.isEmpty() || Compat.epicFight()) return;
        var beat = live(fighter, partial);
        if (beat == null) return;
        float age = Math.max(0, fighter.tickCount + partial - beat.start), t = age / beat.life;
        float weight = Math.min(ease((age + .7f) / 1.4f), ease((beat.life - age) / 3.2f));
        float give = (1 - t) * (1 - t), shiver = .035f * Mth.sin(age * 5.1f) * give;
        float side = beat.side;
        var right = model.rightArm;
        var left = model.leftArm;
        switch (beat.role) {
            case CATCH -> {
                boolean high = side == 0;
                model.body.yRot += weight * (high ? .06f : -.24f * side) * give;
                aim(right, weight, (high ? -2.25f : -1.52f) + .28f * give + shiver, high ? -.42f : -.50f * side - .12f, .10f);
                aim(left, weight, (high ? -2.10f : -1.42f) + .28f * give + shiver, high ? .52f : .62f - .28f * side, -.10f);
                model.head.xRot -= high ? .18f * give * weight : 0;
            }
            case PRESS -> {
                model.body.yRot += .16f * side * give * weight;
                right.xRot += (.30f * give + shiver) * weight;
                left.xRot += .22f * give * weight;
            }
            case PARRY -> {
                float sweep = ease(t / .5f);
                model.body.yRot += Mth.lerp(sweep, -.34f, .40f) * weight;
                aim(right, weight, Mth.lerp(sweep, -.95f, -1.78f), Mth.lerp(sweep, -.85f, .52f), .12f);
                aim(left, weight, Mth.lerp(sweep, -.80f, -1.15f), .52f, -.12f);
            }
            case RECOIL -> {
                float arc = Mth.sin(Mth.PI * Math.min(1, t * 1.15f));
                model.body.yRot += .38f * side * arc * weight;
                aim(right, weight, -1.25f - .92f * arc, .46f * side, .62f * arc);
                aim(left, weight * .8f, -.95f - .22f * arc, .30f, -.38f * arc);
            }
            case REEL -> {
                float reel = (1 - t) * ease(age / 2.5f);
                model.body.xRot -= .20f * reel;
                model.head.xRot += .26f * reel;
                aim(right, weight, -2.05f * reel - .45f, .30f, 1.12f * reel + .12f);
                aim(left, weight, -.72f * reel - .20f, 0, -1.05f * reel - .10f);
            }
            case BIND -> {
                float push = Math.max(0, 1 - Math.abs(age - BEAT) / 5);
                float strain = Mth.sin(Mth.PI * t);
                float shake = .024f * Mth.sin(age * 4.7f) * strain;
                model.body.xRot += (.08f * strain + .10f * push) * weight;
                aim(right, weight, -1.56f - .16f * push + shake, -.36f, .04f);
                aim(left, weight, -1.48f - .16f * push + shake, .54f, -.04f);
            }
        }
        model.hat.copyFrom(model.head);
        if (model instanceof net.minecraft.client.model.PlayerModel<?> player) {
            player.rightSleeve.copyFrom(right);
            player.leftSleeve.copyFrom(left);
            player.jacket.copyFrom(model.body);
        }
    }

    private static int stroke;
    private static float stage = -1;

    // Epic Fight cuts never reach the vanilla swing timer. Follow the clip itself, so the blade crosses on contact.
    private static void cut(PoseStack pose, Player p, float side, float partial) {
        float now = SaberClash.progress(p, partial);
        if (now >= 0 && (stage < 0 || now < stage - .5f)) stroke++;
        stage = now;
        if (now < 0) return;
        float draw = ease(now), sweep = ease((now - 1) * 1.15f), home = 1 - ease(now - 2);
        float drive = Mth.sin(Mth.PI * Mth.clamp(now - 1, 0, 1));
        // Forehand, backhand, then down from overhead.
        float roll, x, y, pitch;
        switch (stroke % 3) {
            case 1 -> { roll = Mth.lerp(sweep, -.42f, 1.32f); x = Mth.lerp(sweep, .10f, -.42f); y = Mth.lerp(sweep, .14f, -.02f); pitch = 0; }
            case 2 -> { roll = Mth.lerp(sweep, 1.18f, -.62f); x = Mth.lerp(sweep, -.40f, .12f); y = .06f; pitch = 0; }
            default -> { roll = Mth.lerp(sweep, .20f, .52f); x = Mth.lerp(sweep, -.08f, -.24f); y = Mth.lerp(sweep, .24f, -.08f); pitch = Mth.lerp(sweep, .55f, -1.05f); }
        }
        float weight = draw * home;
        pose.translate(side * x * weight, y * weight, (-.20f * drive + .05f * (1 - sweep)) * weight);
        pose.mulPose(Axis.ZP.rotation(side * roll * weight));
        pose.mulPose(Axis.XP.rotation((pitch - .30f * drive) * weight));
    }

    /** First person: bring the hilt across the view for a guard, a catch or a lock. */
    // Epic Fight's battle mode draws its own arms and skips this renderer. Its vanilla mode still comes through here.
    public static void hand(PoseStack pose, Player p, float side, float partial) {
        var motion = WeaponMotion.get(p);
        float guard = motion == null ? 0 : ease(motion.guard(partial));
        var beat = live(p, partial);
        float age = beat == null ? 0 : Math.max(0, p.tickCount + partial - beat.start), t = beat == null ? 1 : age / beat.life;
        float give = (1 - t) * (1 - t), across = 0, lift = 0, wild = 0;
        if (beat != null) switch (beat.role) {
            case CATCH -> { across = .35f * beat.side; lift = beat.side == 0 ? .55f : .12f; guard = Math.max(guard, ease((beat.life - age) / 3)); }
            case PARRY -> { across = Mth.lerp(ease(t / .5f), .75f, -.70f); guard = Math.max(guard, ease((beat.life - age) / 3)); }
            case BIND -> { guard = 1; lift = .10f * Mth.sin(Mth.PI * t); across = .03f * Mth.sin(age * 4.7f); }
            case RECOIL -> wild = .7f * Mth.sin(Mth.PI * Math.min(1, t * 1.1f));
            case REEL -> wild = (1 - t) * ease(age / 2.5f);
            case PRESS -> wild = .16f * give;
        }
        if (guard > 0) {
            pose.translate(-side * guard * (.17 + .12 * across), guard * (.13 + .17 * lift - .05 * give), -guard * (.12 - .12 * give));
            pose.mulPose(Axis.ZP.rotation(side * guard * (.72f + .52f * across + .30f * lift)));
            pose.mulPose(Axis.XP.rotation(guard * .17f * give));
        }
        if (beat == null && guard < .05f && Compat.epicFight()) cut(pose, p, side, partial);
        if (wild > 0) {
            pose.translate(side * .20 * wild, .12 * wild, .16 * wild);
            pose.mulPose(Axis.ZP.rotation(-side * .78f * wild));
            pose.mulPose(Axis.XP.rotation(.40f * wild));
        }
    }
}
