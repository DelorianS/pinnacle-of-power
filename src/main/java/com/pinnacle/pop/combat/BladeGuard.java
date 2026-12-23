package com.pinnacle.pop.combat;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.SaberCombat;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.net.*;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.util.Fx;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.WeakHashMap;

/** Dedicated saber guard. Epic Fight's ordinary skill guard stays on its own input. */
@Mod.EventBusSubscriber(modid = "pinnacleofpower")
public final class BladeGuard {
    private BladeGuard() {}
    private static final WeakHashMap<ServerPlayer, State> states = new WeakHashMap<>();
    private static final class State {
        GuardInput pose = GuardInput.DOWN;
        GuardInput queued;
        net.minecraft.world.item.ItemStack queuedBlade;
        int deadline;
        int shown = 100, expires, perfectUntil, rearm, lastInput = -1;
        void send(ServerPlayer p, int contact) {
            Network.CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p),
                    new FxPacket(FxKind.GUARD_POSE, p.getId(), pose.raised()?1:0, pose.manual()?1:0,
                            pose.x(), pose.y(), pose.roll(), shown = BladeDuel.poise(p), BladeDuel.breakTicks(p), contact));
        }
        void lower(ServerPlayer p) {
            if (!pose.raised()) return;
            pose = GuardInput.DOWN;
            send(p,0);
        }
    }

    private static boolean ready(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.isSleeping() && !p.isFallFlying()
                && !p.isUsingItem() && !p.swinging && SaberItem.lit(p.getMainHandItem())
                && (!Compat.epicFight() || SaberCombat.canGuard(p));
    }

    /** An automatic catch raises the blade for a moment without entering a guard. */
    static void reflex(ServerPlayer p, BladeForm form) {
        var s = states.computeIfAbsent(p, k -> new State());
        s.send(p, 2 + form.code());
    }

    /** The guard was beaten open. No blade comes back up until the opening ends. */
    static void shatter(ServerPlayer p) {
        var s = states.computeIfAbsent(p, k -> new State());
        s.queued = null;
        s.pose = GuardInput.DOWN;
        s.rearm = p.tickCount + BladeDuel.BREAK_TICKS + 5;
        s.send(p, -1);
    }

    public static void drop(ServerPlayer p) {
        var s = states.get(p);
        if (s != null) {
            s.queued = null;
            s.lower(p);
        }
    }

    public static void input(ServerPlayer p, GuardInput in) {
        var s = states.get(p);
        if (p.getMainHandItem().getItem() instanceof com.pinnacle.pop.item.BlasterItem
                && p.isAlive() && !p.isSpectator()) {
            if (s==null) {
                s=new State();
                states.put(p,s);
            }
            s.lower(p);
            BlasterHandling.aim(p,in.raised());
            if (s.lastInput==p.tickCount) return;
            s.lastInput=p.tickCount;
            Network.CH.send(PacketDistributor.TRACKING_ENTITY.with(()->p),
                    new FxPacket(FxKind.GUARD_POSE,p.getId(),in.raised()?2:-1));
            return;
        }
        if (!in.raised() || !SaberItem.lit(p.getMainHandItem()) || p.isUsingItem()
                || p.isPassenger() || !p.isAlive() || p.isSpectator()) {
            drop(p);
            return;
        }
        if (s == null) {
            s = new State();
            states.put(p,s);
        }
        int now = p.tickCount;
        if (BladeDuel.broken(p) || now == s.lastInput) return;
        if (!ready(p)) {
            if (BladeBind.locked(p)) { drop(p); return; }
            s.lower(p);
            s.queued = in;
            s.queuedBlade = p.getMainHandItem();
            s.deadline = now + 7;
            return;
        }
        s.queued = null;
        s.lastInput = now;
        if (!s.pose.raised()) {
            if (Compat.epicFight()) com.pinnacle.pop.compat.SaberFlow.interrupt(p);
            s.perfectUntil = now >= s.rearm ? now+5 : now;
            s.rearm = now+14;
        }
        s.expires = now+14;
        s.pose = in.manual() ? new GuardInput(true,true, Mth.clamp(in.x(),-100,100),
                Mth.clamp(in.y(),-100,100), Mth.clamp(in.roll(),-80,80)) : new GuardInput(true,false,0,0,0);
        s.send(p,0);
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        var s = states.get(p);
        if (s == null) return;
        if (s.queued != null) {
            if (p.tickCount > s.deadline || p.getMainHandItem()!=s.queuedBlade || !SaberItem.lit(s.queuedBlade)
                    || p.isUsingItem() || p.isPassenger() || BladeBind.locked(p)) s.queued = null;
            else if (ready(p) || Compat.epicFight() && !p.swinging && com.pinnacle.pop.compat.SaberFlow.catchGuard(p)) {
                // The catch is a short non-attacking pose. Eligibility starts when the server accepts it.
                if (ready(p)) input(p,s.queued);
            }
        }
        if (s.pose.raised()) {
            if (p.tickCount >= s.expires || !ready(p)) s.lower(p);
            else {
                p.setSprinting(false);
                BladeDuel.hold(p);
            }
        }
        int poise = BladeDuel.poise(p);
        if (poise != s.shown && !s.pose.raised() && p.tickCount%4==0) s.send(p,0);
        if (s.queued==null && !s.pose.raised() && poise==s.shown && p.tickCount>=s.rearm && p.tickCount-s.lastInput>14) states.remove(p);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void melee(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getAmount() <= 0 || !states.containsKey(p)) return;
        var source = event.getSource();
        if (!(source.getDirectEntity() instanceof LivingEntity attacker) || attacker == p || attacker != source.getEntity()
                || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.BYPASSES_SHIELD)
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.IS_PROJECTILE)
                || p.isAlliedTo(attacker) || attacker instanceof Player other && !p.canHarmPlayer(other)) return;
        Vec3 line = attacker.getEyePosition().subtract(p.getEyePosition()).normalize();
        if (intercept(p,line,source, Mth.clamp(13 + Math.round(event.getAmount()*1.5f),16,50), event.getAmount()) != 0)
            event.setCanceled(true);
    }

    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void projectile(ProjectileImpactEvent event) {
        if (event.getImpactResult()!=ProjectileImpactEvent.ImpactResult.DEFAULT
                || !(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof ServerPlayer p) || !states.containsKey(p)) return;
        var shot = event.getProjectile();
        if (!ReturnShot.hostile(p,shot)) return;
        var line = shot.getDeltaMovement().reverse().normalize();
        int result = intercept(p,line,null,shot instanceof com.pinnacle.pop.entity.PlasmaBolt bolt
                ? 11 + Math.round(bolt.power()*15) : 16, 0);
        if (result==0) return;
        event.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
        Vec3 point = p.getBoundingBox().inflate(.3).clip(shot.position(),shot.position().add(shot.getDeltaMovement()))
                .orElse(hit.getLocation());
        if (result==2) ReturnShot.launch(p,(LivingEntity)shot.getOwner(),shot,point);
        shot.discard();
    }

    /** Remote cuts spend guard reserve without triggering a blade lock across the room. */
    public static int remoteCut(ServerPlayer defender, Vec3 incoming) {
        return intercept(defender, incoming, null, 20, 0);
    }

    // A turn of the wrist biases coverage, never enough to allow a hit from behind.
    private static int intercept(ServerPlayer p, Vec3 incoming, net.minecraft.world.damagesource.DamageSource source, int cost, float damage) {
        LivingEntity attacker = source==null ? null : (LivingEntity)source.getDirectEntity();
        var s = states.get(p);
        if (s == null || !s.pose.raised() || p.tickCount>=s.expires || !ready(p)) return 0;
        GuardInput pose = s.pose;
        Vec3 forward = p.getLookAngle();
        Vec3 right = Vec3.directionFromRotation(0,p.getYRot()+90);
        Vec3 up = right.cross(forward);
        double x = pose.x()*.01, y = pose.y()*.01;
        Vec3 cover = forward.add(right.scale(x*.65 + pose.roll()*.0025)).add(up.scale(y*.62)).normalize();
        double alignment = incoming.dot(cover);
        if (forward.dot(incoming)<=0 || alignment < (pose.manual()?.50:.38)) return 0;
        boolean duel = attacker != null && BladeDuel.contact(p, source);
        boolean perfect = p.tickCount < s.perfectUntil;
        s.perfectUntil = 0;
        if (!perfect) {
            // A held blade can carry a full flurry, with a finite reserve even against light strikes.
            if (duel) cost = BladeDuel.guardCost(source, damage);
            if (pose.manual() && alignment > .93) cost = (cost+1)/2;
        }
        var stack = p.getMainHandItem();
        var saber = (SaberItem)stack.getItem();
        Vec3 point = p.getEyePosition().add(forward.scale(.72)).add(right.scale(x*.35)).add(up.scale(-.32+y*.31));
        if (!perfect && BladeDuel.spend(p, attacker, cost, duel)) {
            // A saber cut is spent on the blade it beats aside. Anything heavier carries on through.
            if (!duel) Fx.sound(p.serverLevel(),point,ForceSounds.SUNDER.get(),1,.82f);
            p.knockback(.45,incoming.x,incoming.z);
            return duel ? 1 : 0;
        }
        s.send(p,perfect?2:1);
        if (!duel || !BladeDuel.guarded(p,source,perfect)) {
            Fx.send(p.serverLevel(),point,48,FxKind.SABER_GUARD,saber.design.ordinal(),
                    point.x,point.y,point.z,incoming.x,incoming.y,incoming.z,perfect?(attacker==null?2:1):0,
                    SaberStyle.read(stack).packed(),p.getId());
            if (attacker!=null && SaberItem.lit(attacker.getMainHandItem()))
                Fx.soundVar(p.serverLevel(),point,ForceSounds.HISS.get(),.48f,perfect ? 1.22f : 1);
            Fx.soundVar(p.serverLevel(),point,attacker==null ? Sabers.RICOCHET.get() : Sabers.CLASH.get(),
                    .94f,perfect ? 1.32f : .9f);
        }
        if (perfect) {
            com.pinnacle.pop.relic.RelicCombat.parry(p);
            if (Compat.epicFight()) SaberCombat.parry(p,saber);
            else Momentum.parry(p);
            if (attacker!=null) attacker.knockback(.54,-incoming.x,-incoming.z);
        }
        return perfect?2:1;
    }
}
