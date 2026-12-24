package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.BladeBind;
import com.pinnacle.pop.combat.BladeDuel;
import com.pinnacle.pop.combat.BladeForm;
import com.pinnacle.pop.combat.BladeLock;
import com.pinnacle.pop.item.SaberItem;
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

/** Resolve overlapping contact windows before body damage, including cuts that would pass by each other. */
public final class SaberClash {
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

    static void crossing(LivingAttackEvent event) {
        LivingEntity defender = event.getEntity();
        if (!(defender.level() instanceof ServerLevel) || event.getAmount() <= 0
                || !(event.getSource() instanceof EpicFightDamageSource damage)
                || !(event.getSource().getDirectEntity() instanceof LivingEntity attacker)
                || !opponents(attacker, defender)) return;
        if (damage.getAnimation()!=null && damage.getAnimation().get() instanceof MartialStrike strike && strike.kick()) return;
        if (defender instanceof ServerPlayer p && damage.getAnimation() != null
                && damage.getAnimation().get() instanceof AttackAnimation attack && SaberFlow.ducks(p,attack)) {
            event.setCanceled(true);
            if (BladeDuel.contact(p, event.getSource())) {
                windups.remove(attacker);
                BladeDuel.expose(attacker, p, BladeLock.REVERSAL_TICKS);
                SaberFlow.openReversal(p, attacker, true);
            }
            return;
        }
        if (BladeBind.recoveringFrom(defender, attacker)) {
            event.setCanceled(true);
            return;
        }
        if (!recovering(defender) && !recovering(attacker) && cutting(defender) && bind(attacker, defender, false))
            event.setCanceled(true);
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
        // A blade already beaten aside cannot rise to meet the next cut.
        if (BladeDuel.opening(defender, attacker) > 0 || BladeDuel.opening(attacker, defender) > 0) return false;
        Vec3 line = attacker.position().subtract(defender.position()).normalize();
        boolean close = attacker.fallDistance <= .45f && defender.fallDistance <= .45f
                && grounded(attacker, windup) && grounded(defender, windup) && attacker.distanceToSqr(defender) < 7.56
                && start(attacker).distanceToSqr(start(defender)) < 7.56
                && attacker.hurtTime == 0 && defender.hurtTime == 0
                && Math.abs(line.y) < .34 && line.dot(defender.getLookAngle()) > .62
                && line.dot(attacker.getLookAngle()) < -.62
                && BladeBind.lockReady(attacker, defender);
        return (close || !windup) && BladeBind.cross(attacker, defender, close);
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

    /** What a fighter's body does when blades meet. Players keep their own reflexes for catches. */
    public enum Act { CATCH, SPIN, PARRY, TURNED, REBOUND, STAGGER, LOCK, WIN, FLURRY }

    public static void act(LivingEntity fighter, Act act, int beat) {
        if (act == Act.REBOUND || act == Act.LOCK || act == Act.WIN) {
            play(fighter, act, beat);
            return;
        }
        // Epic Fight may still be walking this tick's contact list. Swap clips once it is done.
        var level = fighter.level();
        Scheduler.later(1, () -> {
            if (fighter.isRemoved() || !fighter.isAlive() || fighter.level() != level || BladeBind.locked(fighter) != (act == Act.FLURRY)) return;
            play(fighter, act, beat);
        });
    }

    private static void play(LivingEntity fighter, Act act, int beat) {
        var patch = EpicFightCapabilities.getEntityPatch(fighter, LivingEntityPatch.class);
        // A golem can hold a saber. These clips need human shoulders.
        if (patch == null || !patch.getArmature().hasJoint("Tool_R") || !patch.getArmature().hasJoint("Arm_R")) return;
        if (fighter instanceof ServerPlayer p) {
            if (!epic(p)) return;
            // A caught cut never takes the player's own swing away from them.
            if (act == Act.CATCH || act == Act.SPIN || act == Act.PARRY) return;
        }
        boolean hurt = patch.getEntityState().hurt();
        boolean twin = SaberItem.lit(fighter.getOffhandItem());
        var clip = switch (act) {
            case CATCH -> hurt ? null : ParryPose.pick(beat);
            case SPIN -> hurt ? null : ParryPose.pick(ParryPose.SPIN);
            case PARRY -> hurt ? null : ParryPose.pick(ParryPose.PARRY);
            case REBOUND -> hurt ? null : twin ? ClashRebound.paired : ClashRebound.single;
            case TURNED -> hurt ? null : ParryPose.turned;
            // Beat down by a high cut, the legs go first.
            case STAGGER -> beat == BladeForm.HIGH.code() ? ParryPose.kneel : ParryPose.stagger;
            case LOCK -> LockPose.pose;
            case WIN -> LockPose.release;
            case FLURRY -> FlurryPose.clips[beat - 1];
        };
        if (clip != null) patch.playAnimationSynchronized(clip, 0);
    }

    public static boolean kick(DamageSource source) {
        return source instanceof EpicFightDamageSource damage && damage.getAnimation() != null
                && damage.getAnimation().get() instanceof MartialStrike strike && strike.kick();
    }

    public static boolean animated(DamageSource source) {
        return source instanceof EpicFightDamageSource damage && damage.getAnimation() != null
                && damage.getAnimation().get() instanceof AttackAnimation && !kick(source);
    }

    /** The line a cut travels, for the defender's answer. */
    public static int line(DamageSource source) {
        if (!(source instanceof EpicFightDamageSource damage) || damage.getAnimation() == null) return BladeForm.ANY;
        var clip = damage.getAnimation().get();
        if (clip instanceof FormStrike strike) return strike.line();
        return clip instanceof ReversalCut ? BladeForm.RISING : clip instanceof FinishingCut ? BladeForm.OVERHEAD : BladeForm.ANY;
    }

    /** Extra weight a cut carries into a guard. */
    public static int pressure(DamageSource source) {
        if (!(source instanceof EpicFightDamageSource damage) || damage.getAnimation() == null) return 0;
        var clip = damage.getAnimation().get();
        if (clip instanceof FinishingCut) return 24;
        if (clip instanceof ReversalCut) return 6;
        if (damage.getAnimation() == SaberCombat.powerCut || damage.getAnimation() == SaberCombat.spinCut) return 12;
        return SaberCombat.guardPressure(source);
    }

    public static boolean epic(LivingEntity fighter) {
        var patch = EpicFightCapabilities.getEntityPatch(fighter, LivingEntityPatch.class);
        return patch != null && (!(patch instanceof yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch<?> player)
                || player.isEpicFightMode());
    }

    public static boolean stunned(LivingEntity fighter) {
        var patch = EpicFightCapabilities.getEntityPatch(fighter, LivingEntityPatch.class);
        return patch != null && patch.getEntityState().hurt();
    }

    public static boolean skillGuard(ServerPlayer p) {
        var patch = EpicFightCapabilities.getEntityPatch(p,
                yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch.class);
        return patch != null && patch.getHoldingSkill() != null;
    }

    /** A committed cut that met neither blade nor body, still recovering. */
    public static boolean spent(LivingEntity fighter, long touched) {
        var cut = windups.get(fighter);
        if (cut == null || touched >= cut.tick) return false;
        var patch = EpicFightCapabilities.getEntityPatch(fighter, LivingEntityPatch.class);
        if (patch == null || !patch.getEntityState().inaction()) return false;
        var player = patch.getAnimator().getPlayerFor(null);
        if (!(player.getAnimation().get() instanceof AttackAnimation clip)) return false;
        return player.getElapsedTime() > clip.phases[clip.phases.length - 1].contact + .095f;
    }

    /** Where a live cut stands for the first-person hand: 0-1 winding up, 1-2 cutting, 2-3 recovering, -1 for none. */
    public static float progress(LivingEntity fighter, float partial) {
        var patch = EpicFightCapabilities.getEntityPatch(fighter, LivingEntityPatch.class);
        if (patch == null) return -1;
        var player = patch.getAnimator().getPlayerFor(null);
        if (!(player.getAnimation().get() instanceof AttackAnimation clip) || clip instanceof MartialStrike kick && kick.kick()) return -1;
        float t = player.getPrevElapsedTime() + (player.getElapsedTime() - player.getPrevElapsedTime()) * partial;
        var first = clip.phases[0];
        var last = clip.phases[clip.phases.length - 1];
        if (t < first.preDelay) return t / Math.max(.01f, first.preDelay);
        if (t < last.contact) return 1 + (t - first.preDelay) / Math.max(.01f, last.contact - first.preDelay);
        return Math.min(3, 2 + (t - last.contact) / Math.max(.18f, last.recovery - last.contact));
    }

    public static void forget(LivingEntity fighter) { windups.remove(fighter); }
    public static void interrupt(ServerPlayer p) { SaberFlow.interrupt(p); }
    public static void reversal(ServerPlayer p, LivingEntity foe) { SaberFlow.openReversal(p, foe, false); }

    public static boolean locked(LivingEntity fighter) { return BladeBind.locked(fighter); }
    public static boolean recovering(LivingEntity fighter) { return BladeBind.recovering(fighter); }
    static boolean opponents(LivingEntity a, LivingEntity b) { return BladeDuel.opponents(a, b); }
    static boolean hostile(LivingEntity a, LivingEntity b) { return BladeDuel.hostile(a, b); }

    private SaberClash() {}
}
