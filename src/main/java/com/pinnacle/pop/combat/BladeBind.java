package com.pinnacle.pop.combat;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.SaberClash;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.WeakHashMap;

import static com.pinnacle.pop.combat.BladeLock.*;

/** Contact between two blades: rebounds, locks, the ground they cost and the packet that draws them. */
public final class BladeBind {
    private record Bind(int opponent, long until) {}
    private static final WeakHashMap<LivingEntity, Bind> binds = new WeakHashMap<>();
    private static final WeakHashMap<LivingEntity, Grip> grips = new WeakHashMap<>();

    private static final class Grip {
        final long start;
        int miss;
        boolean posed;

        Grip(LivingEntity fighter) {
            start = fighter.level().getGameTime();
            miss = fighter instanceof ServerPlayer ? DURATION : WINDOW + 1;
        }
    }

    private BladeBind() {}

    /** Held by a lock or a flurry. Neither leaves a hand free. */
    public static boolean locked(LivingEntity fighter) { return grips.containsKey(fighter) || BladeFlurry.active(fighter); }

    public static boolean recovering(LivingEntity fighter) {
        var bind = binds.get(fighter);
        return bind != null && bind.until > fighter.level().getGameTime();
    }

    public static boolean recoveringFrom(LivingEntity fighter, LivingEntity opponent) {
        return recovering(fighter) && binds.get(fighter).opponent == opponent.getId();
    }

    public static void press(ServerPlayer fighter) {
        Grip grip = grips.get(fighter);
        if (grip == null || grip.miss != DURATION) return;
        int age = (int)(fighter.level().getGameTime() - grip.start);
        if (age >= 0 && age < DURATION) grip.miss = Math.abs(age - BEAT);
    }

    /** Fighters close enough, level and square to each other for the blades to hold. */
    static boolean canLock(LivingEntity a, LivingEntity b) {
        return canCross(a, b) && a.distanceToSqr(b) < 7.56 && BladeDuel.lockReady(a) && BladeDuel.lockReady(b);
    }

    static boolean canCross(LivingEntity a, LivingEntity b) {
        Vec3 line = a.position().subtract(b.position()).normalize();
        return a.onGround() && b.onGround() && a.distanceToSqr(b) < 9 && a.hurtTime == 0 && b.hurtTime == 0
                && !a.isPassenger() && !b.isPassenger() && !locked(a) && !locked(b)
                && Math.abs(line.y) < .34 && line.dot(b.getLookAngle()) > .62 && line.dot(a.getLookAngle()) < -.62;
    }

    /** Hold two fighters together until {@link #free}. Their cuts at each other wait for the last beat. */
    static void pin(LivingEntity fighter, LivingEntity opponent, int ticks) {
        binds.put(fighter, new Bind(opponent.getId(), fighter.level().getGameTime() + ticks));
        if (fighter instanceof ServerPlayer p) {
            BladeGuard.drop(p);
            if (Compat.epicFight()) SaberClash.interrupt(p);
        }
    }

    static void free(LivingEntity fighter) { binds.remove(fighter); }

    /** Steer a held fighter over solid ground. Edges and walls stop them without ending the exchange. */
    static void slide(LivingEntity fighter, LivingEntity opponent, Vec3 step) {
        face(fighter, opponent);
        if (step.lengthSqr() > 1e-6) {
            var ahead = fighter.getBoundingBox().move(step.normalize().scale(.5)).deflate(.08, 0, .08).move(0, -.6, 0);
            if (!fighter.level().getBlockCollisions(fighter, ahead).iterator().hasNext()) step = Vec3.ZERO;
        }
        fighter.setDeltaMovement(step.x, Math.min(0, fighter.getDeltaMovement().y), step.z);
        fighter.hurtMarked = true;
    }

    private static void face(LivingEntity fighter, LivingEntity opponent) {
        if (!(fighter instanceof net.minecraft.world.entity.Mob mob)) return;
        Vec3 line = opponent.position().subtract(fighter.position());
        mob.getNavigation().stop();
        float yaw = (float) Math.toDegrees(Math.atan2(-line.x, line.z));
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
    }

    public static boolean lockReady(LivingEntity a, LivingEntity b) {
        return BladeDuel.lockReady(a) && BladeDuel.lockReady(b);
    }

    /** Two live cuts met. {@code close} means Epic Fight's own spacing checks allow a lock. */
    public static boolean cross(LivingEntity attacker, LivingEntity defender, boolean close) {
        Vec3 line = attacker.position().subtract(defender.position()).normalize();
        if (line.dot(defender.getLookAngle()) < .25 || line.dot(attacker.getLookAngle()) > -.05
                || !defender.hasLineOfSight(attacker)) return false;
        boolean plunge = attacker.fallDistance > .45f || defender.fallDistance > .45f;
        if (!plunge && BladeDuel.lockReady(attacker) && BladeDuel.lockReady(defender)
                && (close || !Compat.epicFight() && canLock(attacker, defender))) {
            lock(attacker, defender);
            return true;
        }
        if (!plunge && BladeFlurry.ready(attacker, defender)) {
            BladeFlurry.begin(attacker, defender);
            return true;
        }
        boolean scissors = !plunge && (paired(attacker) || paired(defender));
        BladeDuel.crossed(attacker, defender);
        touch(attacker, defender, plunge ? PLUNGE : scissors ? SCISSOR : REBOUND, -1, 0);
        // Keep enough separation to clear the incoming lunge. At the tips a lighter recoil suffices.
        boolean glancing = !plunge && attacker.distanceToSqr(defender) > 10.56;
        Vec3 push = scissors ? line.scale(.82).add(-line.z, 0, line.x) : line.scale(plunge ? 1.63 : 1);
        if (glancing) push = push.scale(.62);
        recoil(attacker, defender, push);
        recoil(defender, attacker, push.reverse());
        return true;
    }

    static boolean paired(LivingEntity fighter) { return SaberItem.lit(fighter.getOffhandItem()); }

    private static Grip brace(LivingEntity fighter, LivingEntity opponent) {
        Grip grip = new Grip(fighter);
        grips.put(fighter, grip);
        binds.put(fighter, new Bind(opponent.getId(), grip.start + DURATION + 1));
        BladeDuel.lockUsed(fighter);
        if (fighter instanceof ServerPlayer p) {
            BladeGuard.drop(p);
            if (Compat.epicFight()) SaberClash.interrupt(p);
        }
        return grip;
    }

    static void lock(LivingEntity a, LivingEntity b) {
        var level = (ServerLevel)a.level();
        Grip first = brace(a, b), second = brace(b, a);
        // Between two duelists nobody presses a key. The steadier one usually wins, and draws are rare.
        if (!(a instanceof ServerPlayer) && !(b instanceof ServerPlayer)) {
            first.miss += a.getRandom().nextInt(40) + (100 - BladeDuel.poise(a)) / 5;
            second.miss += b.getRandom().nextInt(40) + (100 - BladeDuel.poise(b)) / 5;
        }
        touch(a, b, LOCK, -1, 0);
        // Leaning on each other, they wheel slowly around the crossing.
        double turn = (a.getRandom().nextBoolean() ? 1 : -1) * .046;
        Scheduler.repeat(() -> {
            int age = (int)(level.getGameTime() - first.start);
            boolean valid = !a.isRemoved() && !b.isRemoved() && a.level() == level && b.level() == level
                    && BladeDuel.blades(a, b) && a.distanceToSqr(b) < 10 && a.hasLineOfSight(b)
                    && !a.isSpectator() && !b.isSpectator() && !a.isPassenger() && !b.isPassenger()
                    && a.hurtTime == 0 && b.hurtTime == 0;
            if (valid && age < DURATION) {
                if (age==7 || age==BEAT || age==BEAT+6)
                    Fx.soundVar(level,a.getEyePosition().lerp(b.getEyePosition(),.5),
                            ForceSounds.HISS.get(),age==BEAT ? .71f : .46f,age==BEAT ? 1.18f : .86f);
                hold(a, b, first, turn);
                hold(b, a, second, turn);
                return false;
            }
            grips.remove(a);
            grips.remove(b);
            binds.remove(a);
            binds.remove(b);
            if (!valid) {
                Fx.send(level, a.level() == level ? a.position() : b.position(), 56, FxKind.BLADE_CLASH,
                        a.getId(), b.getId(), 0, 0, CANCEL, 0, 0, 0, 0, 0, 0);
                return true;
            }
            int winnerId = first.miss == second.miss ? -1 : first.miss < second.miss ? a.getId() : b.getId();
            touch(a, b, BREAK, winnerId, 0);
            Vec3 axis = a.position().subtract(b.position()).multiply(1, 0, 1).normalize();
            if (first.miss == second.miss) {
                BladeDuel.crossed(a, b);
                recoil(a, b, axis.scale(1.45));
                recoil(b, a, axis.scale(-1.45));
            } else {
                boolean won = first.miss < second.miss;
                LivingEntity winner = won ? a : b, loser = won ? b : a;
                if (Compat.epicFight()) SaberClash.act(winner, SaberClash.Act.WIN, 0);
                if (winner instanceof ServerPlayer p) {
                    Momentum.parry(p);
                    Compat.restoreStamina(p, .25f);
                }
                BladeDuel.overpower(loser, winner);
                // Thrown back on their heels, still standing. A knockdown would shield them through the opening.
                if (Compat.epicFight()) SaberClash.act(loser, SaberClash.Act.STAGGER, 0);
                loser.setDeltaMovement(axis.scale(won ? -.46 : .46).add(0, .08, 0));
                loser.hurtMarked = true;
            }
            return true;
        });
    }

    private static void hold(LivingEntity fighter, LivingEntity opponent, Grip grip, double turn) {
        if (!grip.posed) {
            grip.posed = true;
            if (Compat.epicFight()) SaberClash.act(fighter, SaberClash.Act.LOCK, 0);
        }
        Vec3 line = opponent.position().subtract(fighter.position()).multiply(1, 0, 1);
        double shift = Math.max(-.16, Math.min(.16, (line.length() - 2.38) * .25));
        Vec3 dir = line.normalize();
        slide(fighter, opponent, dir.scale(shift).add(-dir.z * turn, 0, dir.x * turn));
    }

    static void recoil(LivingEntity fighter, LivingEntity opponent, Vec3 direction) {
        var level = fighter.level();
        binds.put(fighter, new Bind(opponent.getId(), level.getGameTime() + 5));
        if (fighter instanceof ServerPlayer p) Momentum.clash(p);
        if (fighter instanceof SaberDuelist duelist) recover(duelist);
        // Epic Fight replaces the clip after it finishes iterating this tick's contact list.
        Scheduler.later(1, () -> {
            if (fighter.isRemoved() || !fighter.isAlive() || fighter.level() != level) return;
            if (Compat.epicFight()) SaberClash.act(fighter, SaberClash.Act.REBOUND, 0);
            fighter.push(direction.x * .39, direction.lengthSqr() < .85 ? 0 : .105, direction.z * .39);
            fighter.hurtMarked = true;
        });
    }

    /** Without Epic Fight a duelist has no recoil clip to wait for, so its goal holds the beat instead. */
    static void recover(LivingEntity fighter) {
        if (!Compat.epicFight() && fighter instanceof SaberDuelist duelist) duelist.recoil(7);
    }

    // Preserve the defender's strafe. Skip the forced step at a wall or an unsupported edge.
    static void giveGround(LivingEntity defender, LivingEntity attacker, int beat, double share) {
        if (!defender.onGround() || defender.isPassenger() || defender.isShiftKeyDown()) return;
        Vec3 away = defender.position().subtract(attacker.position()).multiply(1,0,1).normalize();
        double impulse = (.105 + beat * .045) * share - Math.max(0, defender.getDeltaMovement().dot(away));
        if (impulse <= 0) return;
        var landing = defender.getBoundingBox().move(away.scale(.65)).deflate(.08, 0, .08);
        var level = defender.level();
        if (!level.noCollision(defender, landing)
                || !level.getBlockCollisions(defender, landing.move(0, -.18, 0)).iterator().hasNext()) return;
        defender.push(away.x * impulse, 0, away.z * impulse);
        defender.hurtMarked = true;
    }

    private static int color(LivingEntity e) {
        var stack = e.getMainHandItem();
        return stack.getItem() instanceof SaberItem saber ? SaberStyle.read(stack).color(saber.design) : 0xFFFFFF;
    }

    /** The guard gives way: the blade is thrown wide and the defender is driven back a step. */
    static void sunder(LivingEntity attacker, LivingEntity defender, BladeForm form) {
        touch(attacker, defender, STAGGER, attacker.getId(), 0, form);
        Vec3 away = defender.position().subtract(attacker.position()).multiply(1, 0, 1).normalize();
        defender.push(away.x * .24, 0, away.z * .24);
        defender.hurtMarked = true;
    }

    static void touch(LivingEntity a, LivingEntity b, int kind, int winnerId, int beat) { touch(a, b, kind, winnerId, beat, null); }

    static void touch(LivingEntity a, LivingEntity b, int kind, int winnerId, int beat, BladeForm form) {
        ServerLevel level = (ServerLevel) b.level();
        Vec3 at = a.getEyePosition().lerp(b.getEyePosition(), .5).add(0, -.34, 0);
        Vec3 axis = a.position().subtract(b.position()).normalize();
        Fx.send(level, at, 56, FxKind.BLADE_CLASH, a.getId(), b.getId(), color(a), color(b), kind,
                at.x, at.y, at.z, axis.x, axis.y, axis.z, level.getGameTime(), winnerId, beat, form == null ? 0 : form.code());
        impact(a,kind);
        impact(b,kind);
        float friction = kind == GUARD ? .38f + beat * .09f : kind == LOCK ? .78f : .61f;
        Fx.soundVar(level,at,ForceSounds.HISS.get(),friction,kind==PARRY ? 1.22f : kind==LOCK ? .78f : 1);
        var sound = switch (kind) {
            case LOCK -> ForceSounds.LOCK;
            case BREAK, STAGGER -> ForceSounds.SUNDER;
            case GUARD -> beat == 3 ? ForceSounds.BIND : ForceSounds.CONTACT;
            case PLUNGE, REBOUND -> ForceSounds.BIND;
            case SCISSOR, PARRY -> ForceSounds.REPEL;
            default -> ForceSounds.CONTACT;
        };
        float pitch = beat == 3 ? .78f : beat == 2 ? 1.13f : kind == PLUNGE ? .68f : kind == SCISSOR ? 1.22f
                : kind == STAGGER ? .82f : 1;
        // The lock tone peaks on the timing marker. Keep that sample at its authored speed.
        if (kind == LOCK) Fx.sound(level, at, sound.get(), 1.17f, 1);
        else Fx.soundVar(level, at, sound.get(), kind >= REBOUND ? 1.17f : .96f, pitch);
        if (kind == SCISSOR) Scheduler.later(2, () -> Fx.soundVar(level, at, ForceSounds.CONTACT.get(), .76f, .88f));
        if (kind == STAGGER) Fx.soundVar(level, at, ForceSounds.REPEL.get(), .8f, .7f);
    }
}
