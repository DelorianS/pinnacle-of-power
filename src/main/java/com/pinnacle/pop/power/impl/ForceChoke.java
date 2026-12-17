package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.*;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.util.Fx;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.WeakHashMap;

public final class ForceChoke extends Power {
    public static final int EFFECT = 7;
    public static final double DEFAULT_HOLD_RANGE = 3.0;
    public static final double MIN_HOLD_RANGE = 1.8;
    public static final double MAX_HOLD_RANGE = 14.0;
    private static final double LIFT_HEIGHT = 1.45;

    private static final class Grip {
        final LivingEntity target;
        final long start;
        final Vec3 offset;
        double range;
        Grip(ServerPlayer p,LivingEntity victim) {
            target=victim;
            start=p.level().getGameTime();
            Vec3 relative=victim.position().subtract(p.position());
            // Pull targets right in front of the caster at close quarters, Lego Star Wars style.
            range=net.minecraft.util.Mth.clamp(Math.min(relative.dot(p.getLookAngle()), DEFAULT_HOLD_RANGE), 2.1, DEFAULT_HOLD_RANGE);
            offset=new Vec3(0, LIFT_HEIGHT, 0);
        }
    }
    private final WeakHashMap<ServerPlayer, Grip> active = new WeakHashMap<>();

    public ForceChoke() { super("force_choke", 18, 200, 0xFFDB448B); }
    @Override public boolean isChanneled() { return true; }
    public boolean isHolding(ServerPlayer p) { return active.containsKey(p); }

    @Override public boolean cast(ServerPlayer p, ServerLevel level) {
        if (isHolding(p)) return false;
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(18));
        var victim = level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1),
                e -> isValidTarget(p, e) && !e.isPassenger() && p.hasLineOfSight(e)
                && e.getBoundingBox().inflate(.34).clip(eye, end).isPresent())
                .stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (victim == null) {
            p.displayClientMessage(Component.translatable("force.pinnacleofpower.aim"), true);
            return false;
        }
        if (victim instanceof com.pinnacle.pop.entity.Droideka d) d.disruptShield(120);
        active.put(p, new Grip(p,victim));
        pulse(p, victim, 1);
        return true;
    }

    private void pulse(ServerPlayer p, LivingEntity victim, int stage) {
        Vec3 at = victim.getEyePosition();
        Fx.send(p.serverLevel(), at, 64, FxKind.FORCE_ART, EFFECT, p.getId(), victim.getId(),
                at.x, at.y, at.z, 0, 1, 0, stage);
        if (stage > 0) {
            Fx.soundVar(p.serverLevel(), at, ForceSounds.CHOKE.get(), .85f, .78f + .055f * stage);
            Compat.stun(victim, Compat.Stun.SHORT, .48f);
        }
    }

    public void release(ServerPlayer p) {
        Grip g = active.remove(p);
        if (g == null) return;
        if (g.target.level() == p.level()) pulse(p, g.target, 0);
    }

    public void adjust(ServerPlayer p,boolean closer) {
        var grip=active.get(p);
        if(grip!=null) grip.range=net.minecraft.util.Mth.clamp(grip.range+(closer?-1.0:1.0),MIN_HOLD_RANGE,MAX_HOLD_RANGE);
    }

    private boolean valid(ServerPlayer p, Grip g) {
        var victim=g.target;
        return p.level().getGameTime()-g.start<=80 && p.isAlive() && !p.isSpectator() && !p.hasDisconnected()
                && victim.level()==p.level() && isValidTarget(p,victim) && !victim.isPassenger()
                && p.distanceToSqr(victim)<=400 && p.hasLineOfSight(victim)
                && Powers.get(PowerData.selected(p))==this && SkillTree.isUnlocked(p,this);
    }

    public void fling(ServerPlayer p) {
        var g=active.get(p);
        if(g==null) return;
        boolean allowed=valid(p,g);
        release(p);
        if(!allowed) return;
        var victim=g.target;
        Vec3 direction=p.getLookAngle();
        double power=1.55+.12*SkillTree.rank(p,this);
        victim.setDeltaMovement(direction.scale(power).add(0,.21,0));
        victim.hurtMarked=true;
        Fx.soundVar(p.serverLevel(),victim.position(),ForceSounds.PUSH.get(),.92f,1.23f);
        Vec3 at=victim.getEyePosition();
        Fx.send(p.serverLevel(),at,64,FxKind.FORCE_ART,ForceArt.BREACH,p.getId(),victim.getId(),
                at.x,at.y,at.z,direction.x,direction.y,direction.z,1);
    }

    public void tick(ServerPlayer p) {
        Grip g = active.get(p);
        if (g == null) return;
        var victim = g.target;
        long age = p.level().getGameTime() - g.start;
        if (!valid(p,g) || PowerData.mana(p) < .65f) {
            release(p);
            return;
        }
        if (age <= 0) return;
        PowerData.addMana(p, -.65f);
        Vec3 anchor=p.position().add(p.getLookAngle().scale(g.range)).add(g.offset);
        Vec3 delta=anchor.subtract(victim.position());
        victim.setDeltaMovement(delta.scale(Math.min(.42, .95 / Math.max(.01, delta.length())))
                .add(0, (victim.isNoGravity() ? 0 : .08) + .026 * Math.sin(age * .63), 0));
        // Turn the suspended victim to face the caster so their neck-clutching struggle is clearly visible.
        Vec3 toCaster = p.position().subtract(victim.position());
        if (toCaster.horizontalDistanceSqr() > 1.0E-4) {
            float targetYaw = (float) (Math.atan2(-toCaster.x, toCaster.z) * (180.0 / Math.PI));
            float nextYaw = net.minecraft.util.Mth.rotLerp(0.35f, victim.getYRot(), targetYaw);
            victim.setYRot(nextYaw);
            victim.setYBodyRot(nextYaw);
            victim.setYHeadRot(nextYaw);
        }
        victim.hurtMarked = true;
        victim.fallDistance = 0;
        if (age % 10 == 0) {
            int beat = (int)age / 10;
            hurtMagic(p, victim, 3 + beat + SkillTree.rank(p, Powers.FORCE_CHOKE) - 1);
            if (age == 80 || !victim.isAlive()) release(p);
            else pulse(p, victim, beat + 1);
        }
    }
}
