package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.ForcePose;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.SkillTree;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Comparator;
import java.util.Locale;
import java.util.WeakHashMap;

public final class ForceArt extends Power {
    public enum Move { PUSH, PULL, CRUSH, AEGIS }
    static final int FLIGHT_TICKS = 6;
    public static final int LAND = 4, MIRROR = 5, BREACH = 8;
    private record Ward(long until, int remaining) {}
    private final WeakHashMap<ServerPlayer, Ward> wards = new WeakHashMap<>();
    public final Move move;

    public ForceArt(Move move, int cost, int cooldown, int color) {
        super("force_" + move.name().toLowerCase(Locale.ROOT), cost, cooldown, color);
        this.move = move;
    }

    @Override public boolean cast(ServerPlayer p, ServerLevel level) {
        int bonus = SkillTree.rank(p, this) - 1;
        Vec3 aim = p.getLookAngle();
        Vec3 origin = p.getEyePosition().add(0, -.29, 0);
        LivingEntity target = null;
        if (move == Move.PULL || move == Move.CRUSH) {
            Vec3 end = origin.add(aim.scale(move == Move.PULL ? 24 + bonus : 18));
            target = level.getEntitiesOfClass(LivingEntity.class, new AABB(origin, end).inflate(1.5),
                    e -> isValidTarget(p, e) && p.hasLineOfSight(e) && !e.isPassenger()
                            && e.getBoundingBox().inflate(.48).clip(origin, end).isPresent())
                    .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
            if (target == null) {
                p.displayClientMessage(Component.translatable("force.pinnacleofpower.aim"), true);
                return false;
            }
        }
        if (Compat.epicFight()) ForcePose.cast(p, move);
        show(p, move.ordinal(), target, origin, aim, 4 + bonus);
        switch (move) {
            case PUSH -> push(p, level, origin, aim, bonus);
            case PULL -> pull(p, level, target, bonus);
            case CRUSH -> crush(p, level, target, bonus);
            case AEGIS -> {
                wards.put(p, new Ward(level.getGameTime() + 120, 4 + bonus));
                Fx.sound(level, p.position(), ForceSounds.AEGIS.get(), .9f, 1);
            }
        }
        return true;
    }

    private static void show(ServerPlayer p, int type, LivingEntity target, Vec3 at, Vec3 axis, int charges) {
        Fx.send(p.serverLevel(), p.position(), 64, FxKind.FORCE_ART, type, p.getId(), target == null ? -1 : target.getId(),
                at.x, at.y, at.z, axis.x, axis.y, axis.z, charges);
    }

    private static boolean active(ServerPlayer p, ServerLevel level) {
        return p.isAlive() && !p.isRemoved() && !p.isSpectator() && p.level() == level;
    }

    private static void push(ServerPlayer p, ServerLevel level, Vec3 origin, Vec3 aim, int bonus) {
        Fx.soundVar(level, origin, ForceSounds.PUSH.get(), 1, 1);
        Scheduler.later(4, () -> {
            if (!active(p, level)) return;
            Fx.impact(level, origin, 24, .19f, 6, .045f);
            WallBreach breach = new WallBreach(p, level, bonus + 1);
            for (LivingEntity e : targetsAround(p, level, origin, 11, 11)) {
                Vec3 delta = e.getBoundingBox().getCenter().subtract(origin);
                if (delta.length() > 11 || delta.normalize().dot(aim) < .68 || !p.hasLineOfSight(e)) continue;
                if (e instanceof com.pinnacle.pop.entity.Droideka d) d.disruptShield(120);
                // Epic Fight's hit reactions take control of horizontal motion. Let the launch travel first.
                Scheduler.later(FLIGHT_TICKS, () -> {
                    if (!active(p, level) || e.level() != level || !isValidTarget(p, e)) return;
                    hurtMagic(p, e, 12 + bonus * 2);
                    if (e.isAlive()) Compat.stun(e, Compat.Stun.KNOCKDOWN, .75f);
                });
                e.setDeltaMovement(delta.normalize().scale(.58).add(aim.scale(1.1 + bonus * .19)).add(0, .62, 0));
                e.hurtMarked = true;
                breach.launch(e);
            }
        });
    }

    private static boolean bound(ServerPlayer p, ServerLevel level, LivingEntity target) {
        return active(p, level) && target.level() == level && isValidTarget(p, target)
                && !target.isPassenger() && p.distanceToSqr(target) < 900 && p.hasLineOfSight(target);
    }

    private static void pull(ServerPlayer p, ServerLevel level, LivingEntity target, int bonus) {
        if (target instanceof com.pinnacle.pop.entity.Droideka d) d.disruptShield(120);
        Fx.soundVar(level, p.position(), ForceSounds.PULL.get(), .94f, 1);
        Compat.stun(target, Compat.Stun.LONG, .7f);
        // Follow the player's hand with damped motion, keeping the target at saber reach.
        int[] age = {0};
        Scheduler.repeat(() -> {
            if (!bound(p, level, target)) return true;
            Vec3 forward = p.getLookAngle().multiply(1, 0, 1).normalize();
            Vec3 goal = p.position().add(forward.scale(1.95)).add(0, .36, 0);
            Vec3 delta = goal.subtract(target.position());
            boolean done = ++age[0] >= 16 || delta.length() < .52;
            target.setDeltaMovement(done ? new Vec3(0, .08, 0) :
                    delta.normalize().scale(Math.min(2.1, delta.length() * .38)).add(0, .08, 0));
            target.hurtMarked = true;
            if (done) {
                Compat.stun(target, Compat.Stun.SHORT, .48f);
                Compat.restoreStamina(p, .18f + .05f * bonus);
                Fx.soundVar(level, target.position(), ForceSounds.MIRROR.get(), .46f, .71f);
            }
            return done;
        });
    }

    private static void crush(ServerPlayer p, ServerLevel level, LivingEntity target, int bonus) {
        if (target instanceof com.pinnacle.pop.entity.Droideka d) d.disruptShield(140);
        Vec3 anchor = target.position().add(0, 3.4, 0);
        Fx.soundVar(level, target.position(), ForceSounds.CRUSH.get(), .98f, 1);
        Compat.stun(target, Compat.Stun.LONG, 1.15f);
        int[] age = {0};
        Scheduler.repeat(() -> {
            if (!bound(p, level, target)) return true;
            int t = ++age[0];
            if (t <= 21) {
                Vec3 delta = anchor.subtract(target.position());
                target.setDeltaMovement(delta.scale(Math.min(.3, .58 / Math.max(.01, delta.length()))).add(0, .08, 0));
            } else if (t <= 32 && (t == 22 || !target.onGround())) {
                target.setDeltaMovement(0, -1.75, 0);
            } else {
                Vec3 at = target.position();
                show(p, LAND, target, at, new Vec3(0, 1, 0), 0);
                Fx.impact(level, at, 32, .37f, 10, .05f);
                Fx.soundVar(level, at, ForceSounds.BREAK.get(), 1.12f, 1);
                hurtMagic(p, target, 34 + 6 * bonus);
                Compat.stun(target, Compat.Stun.KNOCKDOWN, .85f);
                for (var other : targetsAround(p, level, at, 4.8, 3)) {
                    if (other == target || !target.hasLineOfSight(other)) continue;
                    hurtMagic(p, other, 13 + 2 * bonus);
                    knockFrom(at, other, .87, .45);
                }
                return true;
            }
            target.hurtMarked = true;
            target.fallDistance = 0;
            return false;
        });
    }

    // Timed blade parries resolve first. Only spend a facet on an incoming, unhandled shot.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void intercept(ProjectileImpactEvent event) {
        if (event.getImpactResult() != ProjectileImpactEvent.ImpactResult.DEFAULT
                || !(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof ServerPlayer p)) return;
        Ward ward = wards.get(p);
        if (ward == null || ward.until <= p.level().getGameTime() || !active(p, p.serverLevel())) return;
        var shot = event.getProjectile();
        if (shot.isRemoved() || !(shot instanceof PlasmaBolt || shot instanceof Arrow || shot instanceof SpectralArrow)
                || !(shot.getOwner() instanceof LivingEntity enemy) || !isValidTarget(p, enemy)) return;
        int remaining = ward.remaining - 1;
        if (remaining == 0) wards.remove(p);
        else wards.put(p, new Ward(ward.until, remaining));
        event.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
        shot.discard();
        Vec3 dir = enemy.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize();
        Vec3 at = p.getEyePosition().add(dir.scale(1.15)).add(0, -.25, 0);
        show(p, MIRROR, enemy, at, dir, remaining);
        Fx.soundVar(p.serverLevel(), at, ForceSounds.MIRROR.get(), .83f, 1 + .09f * remaining);
        PlasmaBolt.fire(p, dir, .48f);
    }
}
