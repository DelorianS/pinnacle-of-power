package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.BladeGuard;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.net.FxPacket;
import com.pinnacle.pop.net.Maneuver;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.registry.Sabers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.PacketDistributor;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.BasicAttackAnimation;
import yesman.epicfight.api.animation.types.AirSlashAnimation;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

import java.util.WeakHashMap;

import static com.pinnacle.pop.combat.BladeLock.REVERSAL_TICKS;
import static com.pinnacle.pop.net.Maneuver.*;

/** Epic Fight keeps the light attack queue. One replaceable intent covers the extra saber inputs. */
public final class SaberFlow {
    private static final WeakHashMap<ServerPlayer, State> states = new WeakHashMap<>();

    private static final class State {
        Maneuver next;
        ItemStack blade;
        int expiry, moveReady, heavyReady, rollStart = -100, lastPress = -1;
        boolean flipped;
        int pendingTarget;
        Mark mark, opening, reversal;
        ItemStack rollBlade;
        boolean evaded;
        ItemStack martialBlade;
        MartialStrike active;
        int linkUntil=-1, activeUntil=-1, kickReady;
        boolean charged;
    }

    private record Mark(int id, ItemStack blade, int until) {}

    static void openReversal(ServerPlayer p, LivingEntity foe, boolean evade) {
        var patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
        if (patch == null || !patch.isEpicFightMode() || patch.getEntityState().hurt()
                || p.isPassenger() || SaberClash.recovering(p) || !ReversalCut.opponent(p, foe)) return;
        State s = states.computeIfAbsent(p, k -> new State());
        if (evade && s.evaded) return; // One opening per roll, even across a multi-hit sweep.
        if (evade) {
            s.evaded = true;
            ReversalCut.evade(p, foe);
        }
        // A heavy buffered before the defense is not a deliberate answer to it.
        s.next = null;
        s.opening = new Mark(foe.getId(), p.getMainHandItem(), p.tickCount + REVERSAL_TICKS);
        window(p, p.level().getGameTime() + REVERSAL_TICKS);
    }

    private static void window(ServerPlayer p, long until) {
        Network.CH.send(PacketDistributor.PLAYER.with(() -> p), new FxPacket(FxKind.REVERSAL_WINDOW, until));
    }

    private static void closeOpening(ServerPlayer p, State s) {
        if (s.opening == null) return;
        if (s.next == HEAVY) s.next = null;
        s.opening = null;
        window(p, 0);
    }

    static void hurt(ServerPlayer p) {
        State s = states.get(p);
        if (s == null) return;
        closeOpening(p, s);
        s.reversal = null;
    }

    private static LivingEntity opponent(ServerPlayer p, Mark mark) {
        if (mark == null || p.tickCount >= mark.until || p.getMainHandItem() != mark.blade
                || !(p.level().getEntity(mark.id) instanceof LivingEntity foe)
                || !ReversalCut.opponent(p, foe)) return null;
        return foe;
    }

    static LivingEntity reversalTarget(ServerPlayer p) {
        State s = states.get(p);
        return s != null && s.reversal != null && valid(p, EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class))
                ? opponent(p, s.reversal) : null;
    }

    private static boolean vulnerable(Player p, LivingEntity foe) {
        if (foe == p || !foe.isAlive() || foe.isInvulnerable() || foe.isSpectator() || p.isAlliedTo(foe)
                || foe.getHealth()+foe.getAbsorptionAmount() > foe.getMaxHealth()*.30f
                || !(foe instanceof Mob || foe instanceof Player other && !other.isCreative() && p.canHarmPlayer(other))
                || !p.canAttack(foe) || p.distanceToSqr(foe)>2.65*2.65) return false;
        return p.hasLineOfSight(foe);
    }

    // Selection is authoritative on the server. Aim stops at the first body or solid cover.
    private static LivingEntity aimed(Player p) {
        Vec3 eye = p.getEyePosition(), end = p.pick(3,1,false).getLocation();
        var lane = p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(.4);
        double nearest = eye.distanceToSqr(end);
        LivingEntity target = null;
        for (var entity : p.level().getEntities(p,lane,e -> e.isPickable() && !e.isSpectator())) {
            var box = entity.getBoundingBox().inflate(.1);
            var point = box.contains(eye) ? eye : box.clip(eye,end).orElse(null);
            if (point == null || eye.distanceToSqr(point) >= nearest) continue;
            nearest = eye.distanceToSqr(point);
            target = entity instanceof LivingEntity living ? living : null;
        }
        return target != null && vulnerable(p,target) ? target : null;
    }

    public static Component hint(Player p, Component key) {
        if (!SaberItem.lit(p.getMainHandItem()) || p.isShiftKeyDown() || p.isPassenger() || p.isUsingItem()) return null;
        var patch = EpicFightCapabilities.getEntityPatch(p,PlayerPatch.class);
        if (patch == null || !patch.isEpicFightMode() || patch.getEntityState().hurt()
                || patch.getEntityState().inaction() || aimed(p)==null) return null;
        var style = FinishingCut.select(p).get().style;
        return Component.translatable("hud.pinnacleofpower.finish." + style.name().toLowerCase(java.util.Locale.ROOT),key);
    }

    static LivingEntity markedTarget(ServerPlayer p, AttackAnimation clip) {
        State s = states.get(p);
        if (s == null || s.mark == null || p.tickCount > s.mark.until || p.getMainHandItem() != s.mark.blade
                || !SaberItem.lit(s.mark.blade) || !p.isAlive() || p.isPassenger() || p.isSpectator()
                || FinishingCut.select(p).get() != clip || SaberClash.locked(p) || SaberClash.recovering(p)
                || !(p.level().getEntity(s.mark.id) instanceof LivingEntity foe) || !vulnerable(p,foe)) return null;
        return foe;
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
        if (move == FINISH) {
            var target = aimed(p);
            if (target == null || p.tickCount+7 < s.heavyReady) {
                p.displayClientMessage(Component.translatable(target == null
                        ? "hud.pinnacleofpower.finish.aim" : "hud.pinnacleofpower.finish.recover"),true);
                return;
            }
            s.pendingTarget = target.getId();
        }
        if (move != HEAVY) closeOpening(p, s);
        s.blade = p.getMainHandItem();
        s.next = move;
        // The second press can arrive while the first knee is still being raised.
        s.expiry = p.tickCount + (move == STRIKE_KICK || move == PUSH_KICK || move == BACKSPIN
                || move == HEAVY && s.active == MartialStrike.snap.get() ? 10 : 7);
        execute(p, patch, s);
    }

    static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        State s = states.get(p);
        if (s == null) return;
        if (p.onGround() || p.isInWaterOrBubble()) s.flipped = false;
        if (s.opening != null) {
            var patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
            // Native Epic Fight parries may still be holding guard here.
            if (patch == null || !patch.isEpicFightMode() || patch.getEntityState().hurt()
                    || p.isPassenger() || p.isUsingItem() || SaberClash.recovering(p)
                    || opponent(p, s.opening) == null) closeOpening(p, s);
        }
        if (s.reversal != null && reversalTarget(p) == null) s.reversal = null;
        if (s.active != null && (p.tickCount > s.activeUntil || p.getMainHandItem()!=s.martialBlade
                || !SaberItem.lit(s.martialBlade) || !valid(p,EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class)))) {
            s.active=null;
            s.linkUntil=-1;
        }
        if (s.next != null) {
            var patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
            if (s.blade != p.getMainHandItem() || p.tickCount > s.expiry || !valid(p, patch)) s.next = null;
            else execute(p, patch, s);
        }
        if (s.next == null && !s.flipped && s.active==null && s.opening == null && s.reversal == null
                && p.tickCount > Math.max(s.kickReady,Math.max(s.heavyReady,s.moveReady))) states.remove(p);
    }

    /** Only the tail of an ordinary swing may be traded away. Multi-hit cuts must finish every contact. */
    static boolean cancelable(ServerPlayerPatch patch, boolean guard) {
        var track = patch.getAnimator().getPlayerFor(null);
        if (!(track.getAnimation().get() instanceof AttackAnimation clip)
                || clip instanceof FinishingCut || !(clip instanceof BasicAttackAnimation || clip instanceof AirSlashAnimation)) return false;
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
        if (s != null) {
            closeOpening(p, s);
            s.reversal = null;
            s.next=null;
            s.active=null;
            s.linkUntil=-1;
        }
    }

    static boolean active(ServerPlayer p, MartialStrike strike) {
        State s=states.get(p);
        return s!=null && s.active==strike && p.tickCount<=s.activeUntil && s.martialBlade==p.getMainHandItem()
                && valid(p,EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class));
    }

    static boolean charged(ServerPlayer p) {
        State s=states.get(p);
        return s!=null && s.charged;
    }

    static void confirm(ServerPlayer p) {
        State s=states.get(p);
        if (s!=null && s.active==MartialStrike.snap.get()) s.linkUntil=p.tickCount+14;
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
        boolean link = now<=s.linkUntil && s.martialBlade==p.getMainHandItem();
        boolean backspin = move==BACKSPIN || move==HEAVY && link;
        if (backspin || move==STRIKE_KICK || move==PUSH_KICK) {
            if (now-s.rollStart<5 || (backspin ? now<s.heavyReady : now<s.kickReady)) return;
            if (!p.onGround() || p.getAbilities().flying || p.isInWaterOrBubble() || p.isInLava() || p.onClimbable()) return;
            s.next=null;
            var clip = backspin ? MartialStrike.spin : move==PUSH_KICK ? MartialStrike.push
                    : link ? MartialStrike.heel : MartialStrike.snap;
            float cost = backspin && link ? .20f : clip.get().move.cost;
            if (!pay(p,patch,cost)) return;
            BladeGuard.drop(p);
            s.martialBlade=s.blade;
            s.active=clip.get();
            s.activeUntil=now+30;
            s.charged=backspin && link;
            s.linkUntil=-1;
            s.kickReady=now+(clip==MartialStrike.snap ? 6 : 12);
            if (backspin) s.heavyReady=now+22;
            patch.playAnimationSynchronized(clip,0);
            return;
        }
        if (move == HEAVY || move == FINISH) {
            if (now < s.heavyReady || now-s.rollStart < 5) return;
            if (move == HEAVY && s.opening != null) {
                LivingEntity foe = opponent(p, s.opening);
                // Allow the normal input buffer to cover turning back toward a slipped sweep.
                if (foe == null || !ReversalCut.aligned(p, foe) || !pay(p, patch, .16f)) return;
                closeOpening(p, s);
                BladeGuard.drop(p);
                s.heavyReady = now + 15;
                s.reversal = new Mark(foe.getId(), s.blade, now + 14);
                ReversalCut.launch(p, patch, foe);
                return;
            }
            s.next = null;
            if (move == FINISH) {
                var target = aimed(p);
                if (target == null || target.getId() != s.pendingTarget) return;
                if (!pay(p,patch,.25f)) {
                    p.displayClientMessage(Component.translatable("hud.pinnacleofpower.finish.stamina"),true);
                    return;
                }
                s.mark = new Mark(target.getId(),s.blade,now+18);
                s.heavyReady = now+24;
                BladeGuard.drop(p);
                patch.playAnimationSynchronized(FinishingCut.select(p),0);
                Fx.soundVar(p.serverLevel(),p.position(),Sabers.SURGE.get(),.72f,.68f);
            } else {
                if (!pay(p,patch,.22f)) return;
                BladeGuard.drop(p);
                s.heavyReady = now+15;
                patch.playAnimationSynchronized(SaberCombat.powerCut,0);
            }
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
        s.active=null; s.linkUntil=-1;
        if (!ground) s.flipped = true;
        if (roll) {
            s.rollStart = now;
            s.rollBlade = s.blade;
            s.evaded = false;
        }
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
        if (s == null || s.rollBlade != p.getMainHandItem() || !SaberItem.lit(s.rollBlade)) return false;
        int t = p.tickCount-s.rollStart;
        return t>=1 && t<=5 && (clip==SaberCombat.sweep.get() || clip==SaberCombat.wheel.get()
                || clip==SaberCombat.hew.get() || clip==SaberCombat.backhand.get()
                || clip==SaberCombat.scythe.get() || clip==SaberCombat.horizon.get()
                || clip==SaberCombat.arc.get() || clip==SaberCombat.orbitCut.get()
                || clip==SaberCombat.spinCut.get() || clip==SaberCombat.sunset.get());
    }

    private SaberFlow() {}
}
