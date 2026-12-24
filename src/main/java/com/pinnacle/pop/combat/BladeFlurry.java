package com.pinnacle.pop.combat;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.SaberClash;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.WeakHashMap;

import static com.pinnacle.pop.combat.BladeLock.*;

/**
 * A long exchange breaks into a storm of blades: four fast contacts, a turn, and one last crossing.
 * Each fighter answers every beat with a tap. Whoever keeps better time drives the other back and takes the opening.
 */
public final class BladeFlurry {
    /** Contact ticks from the start. The long gap before the last one is the turn. */
    public static final int[] BEATS = {14, 22, 30, 38, 53};
    public static final int END = 57, PERFECT = 1, WINDOW = 2, EARLY = 7;
    /** Contacts two fighters trade before one can start, and the rest that follows it. */
    static final int WARM = 5, COOLDOWN = 420;
    /** Points clear of the other fighter for the last crossing to break their guard outright. */
    static final int ROUT = 6;
    static final int LOSS = 24, OPEN = 22;

    /** Where the blades cross on each beat, seen from the fighter who leads. The other side mirrors it. */
    private static final BladeForm[][] LINES = {
            {BladeForm.HIGH, BladeForm.RIGHT, BladeForm.LOW, BladeForm.LEFT, BladeForm.HIGH},
            {BladeForm.RIGHT, BladeForm.LEFT, BladeForm.HIGH, BladeForm.RIGHT, BladeForm.LEFT},
            {BladeForm.LEFT, BladeForm.LOW, BladeForm.RIGHT, BladeForm.HIGH, BladeForm.HIGH}};
    public static final int STYLES = LINES.length;

    public static BladeForm line(int style, int beat, boolean lead) {
        var form = LINES[Math.floorMod(style, STYLES)][beat];
        return lead ? form : form == BladeForm.RIGHT ? BladeForm.LEFT : form == BladeForm.LEFT ? BladeForm.RIGHT : form;
    }

    /** The lead strikes on even beats and answers on odd ones. */
    public static boolean strikes(int beat, boolean lead) { return (beat % 2 == 0) == lead; }

    /** One fighter's timing. The client keeps its own copy, so the player sees each result at once. */
    public static final class Score {
        public static final int NONE = -1, MISS = 0, GOOD = 2, BEST = 3;
        public final int[] marks = new int[BEATS.length];
        public Score() { Arrays.fill(marks, NONE); }

        /** Returns the mark, or {@link #NONE} when the tap was too early to belong to any beat. */
        public int press(int age) {
            for (int i = 0; i < BEATS.length; i++) {
                int off = age - BEATS[i];
                if (off > WINDOW || marks[i] != NONE) continue;
                if (off < -EARLY) return NONE;
                // A tap spends its beat. Hammering the button misses most of them.
                return marks[i] = Math.abs(off) <= PERFECT ? BEST : Math.abs(off) <= WINDOW ? GOOD : MISS;
            }
            return NONE;
        }

        public int points() {
            int sum = 0;
            for (int mark : marks) sum += Math.max(0, mark);
            return sum;
        }

        public boolean flawless() {
            for (int mark : marks) if (mark != BEST) return false;
            return true;
        }
    }

    private record Side(long start, Score score) {}
    private static final WeakHashMap<LivingEntity, Side> sides = new WeakHashMap<>();

    private BladeFlurry() {}

    public static boolean active(LivingEntity fighter) { return sides.containsKey(fighter); }

    /** Returns false when this fighter is not in a flurry. */
    public static boolean press(ServerPlayer fighter) {
        var side = sides.get(fighter);
        if (side == null) return false;
        // The beat was seen and answered half a round trip apart, each way.
        int lag = Mth.clamp(Math.round(fighter.latency / 50f), 0, 4);
        side.score.press((int) (fighter.level().getGameTime() - side.start) - lag);
        return true;
    }

    static boolean ready(LivingEntity a, LivingEntity b) {
        return BladeDuel.warm(a) && BladeDuel.warm(b) && BladeBind.canCross(a, b);
    }

    public static void begin(LivingEntity a, LivingEntity b) { begin(a, b, a.getRandom().nextInt(STYLES)); }

    static void begin(LivingEntity a, LivingEntity b, int style) {
        var level = (ServerLevel) a.level();
        long start = level.getGameTime();
        var one = new Side(start, new Score());
        var two = new Side(start, new Score());
        sides.put(a, one);
        sides.put(b, two);
        for (var fighter : new LivingEntity[]{a, b}) {
            BladeDuel.flurried(fighter);
            BladeBind.pin(fighter, fighter == a ? b : a, END + 1);
        }
        Vec3 at = a.getEyePosition().lerp(b.getEyePosition(), .5);
        Fx.send(level, at, 64, FxKind.SABER_FLURRY, a.getId(), b.getId(), start, style);
        Fx.soundVar(level, at, Sabers.SURGE.get(), .9f, 1.12f);
        Fx.soundVar(level, at, ForceSounds.HISS.get(), .7f, .72f);
        if (Compat.epicFight()) {
            SaberClash.act(a, SaberClash.Act.FLURRY, style * 2 + 1);
            SaberClash.act(b, SaberClash.Act.FLURRY, style * 2 + 2);
        }
        int turn = a.getRandom().nextBoolean() ? 1 : -1;
        Scheduler.repeat(() -> {
            int age = (int) (level.getGameTime() - start);
            boolean valid = sides.get(a) == one && sides.get(b) == two && a.level() == level && b.level() == level
                    && !a.isRemoved() && !b.isRemoved() && BladeDuel.blades(a, b) && a.distanceToSqr(b) < 20
                    && a.hurtTime == 0 && b.hurtTime == 0 && !a.isPassenger() && !b.isPassenger()
                    && !a.isSpectator() && !b.isSpectator();
            if (!valid) {
                release(a, b, one, two);
                Fx.send(level, at, 64, FxKind.SABER_FLURRY, a.getId(), b.getId(), -1, style);
                return true;
            }
            for (int i = 0; i < BEATS.length; i++) if (age == BEATS[i]) contact(level, a, b, one.score, two.score, i, style);
            if (age < END) {
                travel(a, b, one.score.points() - two.score.points(), turn, age);
                return false;
            }
            release(a, b, one, two);
            settle(level, a, b, one.score, two.score);
            return true;
        });
    }

    private static void release(LivingEntity a, LivingEntity b, Side one, Side two) {
        if (sides.get(a) == one) { sides.remove(a); BladeBind.free(a); }
        if (sides.get(b) == two) { sides.remove(b); BladeBind.free(b); }
    }

    private static void contact(ServerLevel level, LivingEntity a, LivingEntity b, Score one, Score two, int beat, int style) {
        answer(a, one, beat);
        answer(b, two, beat);
        boolean lead = strikes(beat, true);
        var striker = lead ? a : b;
        var other = lead ? b : a;
        boolean last = beat == BEATS.length - 1;
        // The form belongs to whoever answers.
        BladeBind.touch(striker, other, GUARD, -1, last ? 3 : beat % 2 + 1, line(style, beat, !lead));
        Vec3 at = a.getEyePosition().lerp(b.getEyePosition(), .5);
        Fx.sound(level, at, ForceSounds.CONTACT.get(), .55f, .84f + .11f * beat);
        if (last) {
            Fx.soundVar(level, at, ForceSounds.BIND.get(), 1.1f, .72f);
            Fx.impact(level, at, 14, .24f, 7, .03f);
        }
    }

    // Nobody presses a key for a duelist. Better fighters drop fewer beats.
    private static void answer(LivingEntity fighter, Score score, int beat) {
        if (fighter instanceof ServerPlayer) return;
        float skill = fighter instanceof SaberDuelist duelist ? duelist.timing() : .6f;
        float roll = fighter.getRandom().nextFloat();
        score.marks[beat] = roll > skill ? Score.MISS : roll < skill * .35f ? Score.BEST : Score.GOOD;
    }

    /** The better sword advances, and both circle. They step apart for the turn and close again on the last beat. */
    private static void travel(LivingEntity a, LivingEntity b, int lead, int turn, int age) {
        Vec3 line = b.position().subtract(a.position()).multiply(1, 0, 1);
        double distance = line.length();
        if (distance < 1e-4) return;
        Vec3 dir = line.scale(1 / distance);
        double want = age > 39 && age < 48 ? 3.15 : 2.3;
        double close = Mth.clamp((distance - want) * .24, -.17, .19);
        double drive = Mth.clamp(lead * .022, -.10, .10);
        Vec3 side = new Vec3(-dir.z, 0, dir.x).scale(.052 * turn * Mth.clamp((age - 6) / 10f, 0, 1));
        BladeBind.slide(a, b, dir.scale(close + drive).add(side));
        BladeBind.slide(b, a, dir.scale(drive - close).subtract(side));
    }

    private static void settle(ServerLevel level, LivingEntity a, LivingEntity b, Score one, Score two) {
        int margin = one.points() - two.points();
        Vec3 axis = a.position().subtract(b.position()).multiply(1, 0, 1).normalize();
        if (Math.abs(margin) < 2) {
            BladeBind.touch(a, b, BREAK, -1, 0);
            BladeDuel.crossed(a, b);
            BladeBind.recoil(a, b, axis.scale(1.5));
            BladeBind.recoil(b, a, axis.scale(-1.5));
            return;
        }
        boolean lead = margin > 0;
        var winner = lead ? a : b;
        var loser = lead ? b : a;
        var score = lead ? one : two;
        boolean rout = Math.abs(margin) >= ROUT;
        if (rout) {
            BladeBind.touch(a, b, BREAK, winner.getId(), 0);
            BladeDuel.overpower(loser, winner);
            loser.setDeltaMovement(axis.scale(lead ? -.52 : .52).add(0, .10, 0));
            loser.hurtMarked = true;
        } else {
            BladeBind.touch(loser, winner, PARRY, winner.getId(), 0);
            BladeDuel.outpaced(loser, winner, LOSS, OPEN);
        }
        if (Compat.epicFight()) {
            SaberClash.act(winner, SaberClash.Act.WIN, 0);
            // A guard broken on points throws its own stagger.
            if (rout || !BladeDuel.broken(loser)) SaberClash.act(loser, rout ? SaberClash.Act.STAGGER : SaberClash.Act.TURNED, 0);
        }
        if (winner instanceof ServerPlayer p) {
            Momentum.parry(p);
            Compat.restoreStamina(p, score.flawless() ? .5f : .25f);
            if (score.flawless()) Momentum.parry(p);
        }
        Fx.soundVar(level, loser.getEyePosition(), ForceSounds.SUNDER.get(), rout ? 1.1f : .8f, rout ? .8f : 1.1f);
    }
}
