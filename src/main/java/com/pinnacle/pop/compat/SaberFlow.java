package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.BladeGuard;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.net.Maneuver;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.util.Fx;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.BasicAttackAnimation;
import yesman.epicfight.api.animation.types.AirSlashAnimation;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

import java.util.WeakHashMap;

import static com.pinnacle.pop.net.Maneuver.*;

/** Epic Fight keeps the light attack queue. One replaceable intent covers the extra saber inputs. */
public final class SaberFlow {
    private static final WeakHashMap<ServerPlayer, State> states = new WeakHashMap<>();

    private static final class State {
        Maneuver next;
        ItemStack blade;
        int expiry, moveReady, heavyReady, rollStart = -100, lastPress = -1;
        boolean flipped;
    }

    private static boolean valid(ServerPlayer p, ServerPlayerPatch patch) {
        return patch != null && patch.isEpicFightMode() && !patch.getEntityState().hurt()
                && patch.getHoldingSkill() == null && !SaberClash.locked(p) && !SaberClash.recovering(p)
                && p.isAlive() && !p.isRemoved() && !p.isPassenger() && !p.isSpectator()
                && !p.isSleeping() && !p.isUsingItem() && !p.isFallFlying() && SaberItem.lit(p.getMainHandItem());
    }

    public static void press(ServerPlayer p, Maneuver move) {
        var patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
        if (!valid(p, patch)) return;
        State s = states.computeIfAbsent(p, k -> new State());
        if (s.lastPress == p.tickCount) return;
        s.lastPress = p.tickCount;
        s.blade = p.getMainHandItem();
        s.next = move;
        s.expiry = p.tickCount + 7;
        execute(p, patch, s);
    }

    static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        State s = states.get(p);
        if (s == null) return;
        if (p.onGround() || p.isInWaterOrBubble()) s.flipped = false;
        if (s.next != null) {
            var patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
            if (s.blade != p.getMainHandItem() || p.tickCount > s.expiry || !valid(p, patch)) s.next = null;
            else execute(p, patch, s);
        }
        if (s.next == null && !s.flipped && p.tickCount > Math.max(s.heavyReady,s.moveReady)) states.remove(p);
    }

    /** Only the tail of an ordinary swing may be traded away. Multi-hit cuts must finish every contact. */
    static boolean cancelable(ServerPlayerPatch patch, boolean guard) {
        var track = patch.getAnimator().getPlayerFor(null);
        if (!(track.getAnimation().get() instanceof AttackAnimation clip)
                || !(clip instanceof BasicAttackAnimation || clip instanceof AirSlashAnimation)) return false;
        var phase = clip.phases[clip.phases.length-1];
        float delay = clip == SaberCombat.powerCut.get() ? .115f : guard ? .025f : .065f;
        return track.getElapsedTime() >= phase.contact + delay;
    }

    public static boolean catchGuard(ServerPlayer p) {
        var patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
        if (!valid(p,patch) || !cancelable(patch,true)) return false;
        patch.playAnimationSynchronized(SaberCombat.catchBlade,0);
        return true;
    }

    public static void interrupt(ServerPlayer p) {
        State s = states.get(p);
        if (s != null) s.next = null;
    }

    private static boolean pay(ServerPlayer p, ServerPlayerPatch patch, float fraction) {
        if (p.isCreative()) return true;
        float cost = patch.getMaxStamina()*fraction;
        if (cost <= 0 || patch.getStamina() < cost) return false;
        patch.setStamina(patch.getStamina()-cost);
        patch.setStaminaRegenAwaitTicks(18);
        return true;
    }

    private static void execute(ServerPlayer p, ServerPlayerPatch patch, State s) {
        int now = p.tickCount;
        if (patch.getEntityState().inaction() && !cancelable(patch,false)) return;
        Maneuver move = s.next;
        if (move == HEAVY) {
            if (now < s.heavyReady || now-s.rollStart < 5) return;
            s.next = null;
            if (!pay(p,patch,.22f)) return;
            BladeGuard.drop(p);
            s.heavyReady = now+15;
            patch.playAnimationSynchronized(SaberCombat.powerCut,0);
            return;
        }
        if (now < s.moveReady) return;
        s.next = null;
        if (p.getAbilities().flying || p.isInWaterOrBubble() || p.isInLava() || p.onClimbable()) return;
        boolean ground = p.onGround();
        if (!ground && s.flipped) return;
        Vec3 dir = Vec3.directionFromRotation(0,p.getYRot());
        boolean roll = ground && (move == ROLL_LEFT || move == ROLL_RIGHT || move == DIVE || move == RETREAT);
        boolean spin = move == LUNGE && ground;
        if (roll) {
            if (move == RETREAT) dir = dir.reverse();
            if (move == ROLL_LEFT || move == ROLL_RIGHT) dir = dir.yRot(move == ROLL_LEFT ? 1.5707964f : -1.5707964f);
        }
        // Sweep the leading part of the body. Natural movement still resolves the rest against terrain.
        var body = p.getBoundingBox().deflate(.03);
        boolean low = !p.level().noCollision(p, body.expandTowards(dir.scale(.88)));
        boolean clearAbove = p.level().noCollision(p,body.expandTowards(0,1.15,0));
        if (low && clearAbove && p.level().noCollision(p,body.move(0,1.1,0).expandTowards(dir.scale(.88)))) {
            roll = spin = false;
        } else if (low || !roll && !spin && !clearAbove) return;
        if (!pay(p,patch,roll ? .12f : spin ? .20f : .16f)) return;
        BladeGuard.drop(p);
        s.moveReady = now+(roll ? 12 : 15);
        if (!ground) s.flipped = true;
        if (roll) s.rollStart = now;
        double lift = roll ? .055 : spin ? .12 : ground ? .65 : .39;
        double speed = roll ? 1.03 : spin ? approach(p,dir) : .64;
        var velocity = dir.scale(speed).add(0,lift,0);
        patch.playAnimationSynchronized(roll ? SaberCombat.roll : spin ? SaberCombat.spinCut : SaberCombat.vault,0);
        p.setDeltaMovement(velocity);
        p.hurtMarked = true;
        Fx.send(p.serverLevel(),p.position(),48,FxKind.SABER_MOVE,p.getId(),roll ? 1 : spin ? 2 : 0,dir.x,dir.z);
        Fx.soundVar(p.serverLevel(),p.position(),Arsenal.KICK.get(),.52f,roll ? .82f : 1.21f);
    }

    // Brake for the nearest visible opponent in the chosen lane without turning the player.
    // The first few ticks of travel plus the clip's own step should end at blade range.
    private static double approach(ServerPlayer p, Vec3 dir) {
        double speed = 1.23;
        var lane = p.getBoundingBox().expandTowards(dir.scale(7)).inflate(.75,.35,.75);
        for (var target : p.level().getEntitiesOfClass(LivingEntity.class,lane)) {
            if (target == p || !target.isAlive() || !p.canAttack(target) || p.isAlliedTo(target)) continue;
            if (!(target instanceof Mob) && !(target instanceof Player other && p.canHarmPlayer(other))) continue;
            Vec3 gap = target.position().subtract(p.position());
            double along = gap.dot(dir);
            if (along <= 0 || gap.horizontalDistanceSqr()-along*along > .81 || !p.hasLineOfSight(target)) continue;
            speed = Math.min(speed, Math.max(.18,(along-1.75)/4.7));
        }
        return speed;
    }

    static boolean ducks(ServerPlayer p, AttackAnimation clip) {
        State s = states.get(p);
        if (s == null || s.blade != p.getMainHandItem() || !SaberItem.lit(s.blade)) return false;
        int t = p.tickCount-s.rollStart;
        return t>=1 && t<=5 && (clip==SaberCombat.sweep.get() || clip==SaberCombat.wheel.get()
                || clip==SaberCombat.scythe.get() || clip==SaberCombat.horizon.get()
                || clip==SaberCombat.arc.get() || clip==SaberCombat.orbitCut.get()
                || clip==SaberCombat.spinCut.get() || clip==SaberCombat.sunset.get());
    }

    private SaberFlow() {}
}
