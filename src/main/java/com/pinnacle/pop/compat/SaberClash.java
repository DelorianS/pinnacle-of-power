package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.Momentum;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;

import java.util.WeakHashMap;

import static com.pinnacle.pop.combat.BladeLock.*;

/** Resolve overlapping contact windows before body damage, including cuts that would pass by each other. */
public final class SaberClash {
    private record Bind(int opponent, long until) {}
    private static final WeakHashMap<LivingEntity, Bind> binds = new WeakHashMap<>();

    // Epic Fight lunges can close a full block before contact. Preserve spacing at the start of the cut.
    private record Windup(Vec3 origin, long tick, boolean grounded) {}
    private static final WeakHashMap<LivingEntity, Windup> windups = new WeakHashMap<>();

    static void windup(LivingEntity fighter) {
        if (!(fighter.level() instanceof ServerLevel level) || recovering(fighter)
                || !SaberItem.lit(fighter.getMainHandItem()) || fighter.isSpectator()) return;
        long now = level.getGameTime();
        windups.put(fighter, new Windup(fighter.position(), now, fighter.onGround()));
        // At point blank, two lunges can pass through each other before the hitboxes open.
        // Catch simultaneous commitments here, then replace the clips at the end of the tick.
        for (var other : level.getEntitiesOfClass(LivingEntity.class, fighter.getBoundingBox().inflate(2.75))) {
            var cut = windups.get(other);
            if (cut == null || now - cut.tick > 3 || !opponents(fighter, other) || recovering(other)) continue;
            if (bind(fighter, other, true)) break;
        }
    }

    private static Vec3 start(LivingEntity fighter) {
        Windup cut = windups.get(fighter);
        return cut != null && fighter.level().getGameTime() - cut.tick <= 12 ? cut.origin : fighter.position();
    }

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

    public static boolean locked(LivingEntity fighter) { return grips.containsKey(fighter); }

    public static void press(ServerPlayer fighter) {
        Grip grip = grips.get(fighter);
        if (grip == null || grip.miss != DURATION) return;
        int age = (int)(fighter.level().getGameTime() - grip.start);
        if (age >= 0 && age < DURATION) grip.miss = Math.abs(age - BEAT);
    }

    static void swing(net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent event) {
        LivingEntity a = event.getEntity();
        if (!(a.level() instanceof ServerLevel level) || !SaberItem.lit(a.getMainHandItem())
                || !a.isAlive() || a.isSpectator() || recovering(a) || !cutting(a)) return;
        for (var b : level.getEntitiesOfClass(LivingEntity.class, a.getBoundingBox().inflate(3.6),
                e -> e != a && SaberItem.lit(e.getMainHandItem()))) {
            if (a.distanceToSqr(b) > 12.96 || !opponents(a, b) || recovering(b) || !cutting(b)) continue;
            if (bind(a, b, false)) break;
        }
    }

    static boolean recovering(LivingEntity e) {
        var bind = binds.get(e);
        return bind != null && bind.until > e.level().getGameTime();
    }

    static void crossing(LivingAttackEvent event) {
        LivingEntity defender = event.getEntity();
        if (!(defender.level() instanceof ServerLevel level) || event.getAmount() <= 0
                || !(event.getSource() instanceof EpicFightDamageSource damage)
                || !(event.getSource().getDirectEntity() instanceof LivingEntity attacker)
                || !opponents(attacker, defender)) return;
        if (damage.getAnimation()!=null && damage.getAnimation().get() instanceof MartialStrike strike && strike.kick()) return;
        if (defender instanceof ServerPlayer p && damage.getAnimation() != null
                && damage.getAnimation().get() instanceof AttackAnimation attack && SaberFlow.ducks(p,attack)) {
            event.setCanceled(true);
            if (bladeStrike(p, event.getSource())) {
                windups.remove(attacker);
                SaberFlow.openReversal(p, attacker, true);
            }
            return;
        }
        Bind bind = binds.get(defender);
        if (bind != null && bind.opponent == attacker.getId() && bind.until > level.getGameTime()) {
            event.setCanceled(true);
            return;
        }
        if (!recovering(defender) && !recovering(attacker) && cutting(defender) && bind(attacker, defender, false))
            event.setCanceled(true);
    }

    private static boolean opponents(LivingEntity a, LivingEntity b) {
        return blades(a, b) && hostile(a, b);
    }

    static boolean hostile(LivingEntity a, LivingEntity b) {
        return !a.isSpectator() && !b.isSpectator() && !a.isAlliedTo(b)
                && (!(a instanceof ServerPlayer p) || !(b instanceof ServerPlayer other)
                || p.server.isPvpAllowed() && p.canHarmPlayer(other));
    }

    private static boolean grounded(LivingEntity fighter, boolean windup) {
        if (fighter.onGround()) return true;
        // Epic Fight root motion clears onGround during horizontal travel, even on a flat floor.
        Windup cut = windups.get(fighter);
        return windup && cut != null && cut.grounded && fighter.level().getGameTime() - cut.tick <= 3
                && Math.abs(fighter.getY() - cut.origin.y) < .08 && fighter.getDeltaMovement().y < .1
                && !fighter.level().noCollision(fighter, fighter.getBoundingBox().move(0, -.09, 0));
    }

    private static boolean bind(LivingEntity attacker, LivingEntity defender, boolean windup) {
        Vec3 line = attacker.position().subtract(defender.position()).normalize();
        if (line.dot(defender.getLookAngle()) < .25 || line.dot(attacker.getLookAngle()) > -.05
                || !defender.hasLineOfSight(attacker)) return false;
        boolean plunge = attacker.fallDistance > .45f || defender.fallDistance > .45f;
        if (!plunge && grounded(attacker, windup) && grounded(defender, windup) && attacker.distanceToSqr(defender) < 7.56
                && start(attacker).distanceToSqr(start(defender)) < 7.56
                && attacker.hurtTime == 0 && defender.hurtTime == 0
                && Math.abs(line.y) < .34 && line.dot(defender.getLookAngle()) > .62
                && line.dot(attacker.getLookAngle()) < -.62) {
            lock(attacker, defender);
            return true;
        }
        if (windup) return false;
        boolean scissors = !plunge && (paired(attacker) || paired(defender));
        touch(attacker, defender, plunge ? PLUNGE : scissors ? SCISSOR : REBOUND);
        // Keep enough separation to clear the incoming lunge. At the tips a lighter recoil suffices.
        boolean glancing = !plunge && attacker.distanceToSqr(defender) > 10.56;
        Vec3 push = scissors ? line.scale(.82).add(-line.z, 0, line.x) : line.scale(plunge ? 1.63 : 1);
        if (glancing) push = push.scale(.62);
        recoil(attacker, defender, push);
        recoil(defender, attacker, push.reverse());
        return true;
    }

    private static boolean paired(LivingEntity fighter) {
        return SaberItem.lit(fighter.getOffhandItem());
    }

    private static Grip brace(LivingEntity fighter, LivingEntity opponent) {
        Grip grip = new Grip(fighter);
        grips.put(fighter, grip);
        binds.put(fighter, new Bind(opponent.getId(), grip.start + DURATION + 1));
        return grip;
    }

    private static void lock(LivingEntity a, LivingEntity b) {
        var level = (ServerLevel)a.level();
        Grip first = brace(a, b), second = brace(b, a);
        if (a instanceof ServerPlayer p) SaberFlow.interrupt(p);
        if (b instanceof ServerPlayer p) SaberFlow.interrupt(p);
        touch(a, b, LOCK);
        Scheduler.repeat(() -> {
            int age = (int)(level.getGameTime() - first.start);
            boolean valid = !a.isRemoved() && !b.isRemoved() && a.level() == level && b.level() == level
                    && blades(a, b) && a.distanceToSqr(b) < 10 && a.hasLineOfSight(b)
                    && !a.isSpectator() && !b.isSpectator() && !a.isPassenger() && !b.isPassenger()
                    && a.hurtTime == 0 && b.hurtTime == 0;
            if (valid && age < DURATION) {
                if (age==7 || age==BEAT || age==BEAT+6)
                    Fx.soundVar(level,a.getEyePosition().lerp(b.getEyePosition(),.5),
                            ForceSounds.HISS.get(),age==BEAT ? .71f : .46f,age==BEAT ? 1.18f : .86f);
                hold(a, b, first);
                hold(b, a, second);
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
            touch(a, b, BREAK, winnerId);
            Vec3 axis = a.position().subtract(b.position()).multiply(1, 0, 1).normalize();
            if (first.miss == second.miss) {
                recoil(a, b, axis.scale(1.45));
                recoil(b, a, axis.scale(-1.45));
            } else {
                boolean won = first.miss < second.miss;
                LivingEntity winner = won ? a : b, loser = won ? b : a;
                var patch = EpicFightCapabilities.getEntityPatch(winner, LivingEntityPatch.class);
                if (patch != null) patch.playAnimationSynchronized(LockPose.release, 0);
                if (winner instanceof ServerPlayer p) {
                    Momentum.parry(p);
                    Compat.restoreStamina(p, .25f);
                }
                Compat.stun(loser, Compat.Stun.KNOCKDOWN, .92f);
                loser.setDeltaMovement(axis.scale(won ? -1.19 : 1.19).add(0, .36, 0));
                loser.hurtMarked = true;
            }
            return true;
        });
    }

    private static void hold(LivingEntity fighter, LivingEntity opponent, Grip grip) {
        if (!grip.posed) {
            grip.posed = true;
            var patch = EpicFightCapabilities.getEntityPatch(fighter, LivingEntityPatch.class);
            if (patch != null) patch.playAnimationSynchronized(LockPose.pose, 0);
        }
        Vec3 line = opponent.position().subtract(fighter.position()).multiply(1, 0, 1);
        if (fighter instanceof net.minecraft.world.entity.Mob mob) {
            mob.getNavigation().stop();
            float yaw = (float) Math.toDegrees(Math.atan2(-line.x, line.z));
            mob.setYRot(yaw);
            mob.setYHeadRot(yaw);
            mob.setYBodyRot(yaw);
        }
        double shift = Math.max(-.16, Math.min(.16, (line.length() - 2.38) * .25));
        fighter.setDeltaMovement(line.normalize().scale(shift).add(0, fighter.getDeltaMovement().y, 0));
        fighter.hurtMarked = true;
    }

    private static boolean cutting(LivingEntity entity) {
        var patch = EpicFightCapabilities.getEntityPatch(entity, LivingEntityPatch.class);
        if (patch == null || patch.getEntityState().hurt()) return false;
        var player = patch.getAnimator().getPlayerFor(null);
        if (!(player.getAnimation().get() instanceof AttackAnimation clip)) return false;
        if (clip instanceof MartialStrike strike && strike.kick()) return false;
        float t = player.getElapsedTime();
        var phase = clip.getPhaseByTime(t);
        // A riposte starts under the spent blade. It can clash as the point comes back up.
        float lead = clip instanceof ReversalCut ? .04f : .155f;
        return phase != null && t >= phase.preDelay - lead && t <= phase.contact + .095f;
    }

    private static boolean blades(LivingEntity a, LivingEntity b) {
        return a != b && a.distanceToSqr(b) <= 18 && a.isAlive() && b.isAlive()
                && SaberItem.lit(a.getMainHandItem()) && SaberItem.lit(b.getMainHandItem());
    }

    private static void recoil(LivingEntity fighter, LivingEntity opponent, Vec3 direction) {
        var level = fighter.level();
        binds.put(fighter, new Bind(opponent.getId(), level.getGameTime() + 5));
        if (fighter instanceof ServerPlayer p) Momentum.clash(p);
        // Replace the animation after Epic Fight finishes iterating this tick's contact list.
        Scheduler.later(1, () -> {
            if (fighter.isRemoved() || !fighter.isAlive() || fighter.level() != level) return;
            var patch = EpicFightCapabilities.getEntityPatch(fighter, LivingEntityPatch.class);
            if (patch != null && !patch.getEntityState().hurt()) {
                boolean twin = paired(fighter);
                patch.playAnimationSynchronized(twin ? ClashRebound.paired : ClashRebound.single, 0);
            }
            fighter.push(direction.x * .39, direction.lengthSqr() < .85 ? 0 : .105, direction.z * .39);
            fighter.hurtMarked = true;
        });
    }

    private record Pressure(int attacker, int tick, int beat) {}
    private static final WeakHashMap<LivingEntity, Pressure> pressure = new WeakHashMap<>();

    public static boolean bladeStrike(LivingEntity defender, DamageSource source) {
        if (!(source.getDirectEntity() instanceof LivingEntity attacker) || attacker != source.getEntity()
                || !opponents(attacker, defender) || !defender.hasLineOfSight(attacker)) return false;
        return !kick(source);
    }

    public static boolean kick(DamageSource source) {
        return source instanceof EpicFightDamageSource damage && damage.getAnimation() != null
                && damage.getAnimation().get() instanceof MartialStrike strike && strike.kick();
    }

    public static boolean guarded(LivingEntity defender, DamageSource source, boolean perfect) {
        if (!bladeStrike(defender, source)) return false;
        var attacker = (LivingEntity)source.getDirectEntity();
        var last = pressure.get(defender);
        int beat = 1;
        if (last != null && last.attacker == attacker.getId() && defender.tickCount - last.tick <= 42) {
            // Multiple colliders can report one strike. Only advance the exchange once.
            if (last.tick == defender.tickCount) return true;
            beat = last.beat % 3 + 1;
        }
        pressure.put(defender, new Pressure(attacker.getId(), defender.tickCount, perfect ? 0 : beat));
        if (attacker instanceof SaberDuelist duelist) {
            if (perfect) duelist.parried();
            else duelist.pressGuard(defender, beat);
        }
        if (perfect) {
            windups.remove(attacker);
            if (defender instanceof ServerPlayer p) SaberFlow.openReversal(p, attacker, false);
        } else giveGround(defender, attacker, beat);
        touch(attacker, defender, perfect ? PARRY : GUARD, -1, perfect ? 0 : beat);
        return true;
    }

    // Preserve the defender's strafe. Skip the forced step at a wall or an unsupported edge.
    private static void giveGround(LivingEntity defender, LivingEntity attacker, int beat) {
        if (!defender.onGround() || defender.isPassenger() || defender.isShiftKeyDown()) return;
        Vec3 away = defender.position().subtract(attacker.position()).multiply(1,0,1).normalize();
        double impulse = .105 + beat * .045 - Math.max(0, defender.getDeltaMovement().dot(away));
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
        return SaberStyle.read(stack).color(((SaberItem) stack.getItem()).design);
    }

    private static void touch(LivingEntity a, LivingEntity b, int kind) {
        touch(a, b, kind, -1);
    }

    private static void touch(LivingEntity a, LivingEntity b, int kind, int winnerId) {
        touch(a, b, kind, winnerId, 0);
    }

    private static void touch(LivingEntity a, LivingEntity b, int kind, int winnerId, int beat) {
        ServerLevel level = (ServerLevel) b.level();
        Vec3 at = a.getEyePosition().lerp(b.getEyePosition(), .5).add(0, -.34, 0);
        Vec3 axis = a.position().subtract(b.position()).normalize();
        Fx.send(level, at, 56, FxKind.BLADE_CLASH, a.getId(), b.getId(), color(a), color(b), kind,
                at.x, at.y, at.z, axis.x, axis.y, axis.z, level.getGameTime(), winnerId, beat);
        impact(a,kind);
        impact(b,kind);
        float friction = kind == GUARD ? .38f + beat * .09f : kind == LOCK ? .78f : .61f;
        Fx.soundVar(level,at,ForceSounds.HISS.get(),friction,kind==PARRY ? 1.22f : kind==LOCK ? .78f : 1);
        var sound = switch (kind) {
            case LOCK -> ForceSounds.LOCK;
            case BREAK -> ForceSounds.SUNDER;
            case GUARD -> beat == 3 ? ForceSounds.BIND : ForceSounds.CONTACT;
            case PLUNGE, REBOUND -> ForceSounds.BIND;
            case SCISSOR, PARRY -> ForceSounds.REPEL;
            default -> ForceSounds.CONTACT;
        };
        float pitch = beat == 3 ? .78f : beat == 2 ? 1.13f : kind == PLUNGE ? .68f : kind == SCISSOR ? 1.22f : 1;
        // The lock tone peaks on the timing marker. Keep that sample at its authored speed.
        if (kind == LOCK) Fx.sound(level, at, sound.get(), 1.17f, 1);
        else Fx.soundVar(level, at, sound.get(), kind >= REBOUND ? 1.17f : .96f, pitch);
        if (kind == SCISSOR) Scheduler.later(2, () -> Fx.soundVar(level, at, ForceSounds.CONTACT.get(), .76f, .88f));
    }

    private SaberClash() {}
}
