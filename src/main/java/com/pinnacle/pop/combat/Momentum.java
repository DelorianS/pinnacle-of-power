package com.pinnacle.pop.combat;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.SaberCombat;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.net.*;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.WeakHashMap;

/** Transient, per-life combat state. Only the server grants movement and charge. */
public final class Momentum {
    private static final int WALL_KICK_COOLDOWN = 2;
    private static final WeakHashMap<ServerPlayer, State> states = new WeakHashMap<>();

    private static final class State {
        int kicks, air, charge, quiet, kickDelay, hitDelay;
        Direction last;

        void endChain() {
            kicks = 0;
            last = null;
        }

        void sync(ServerPlayer p) {
            Network.CH.send(PacketDistributor.PLAYER.with(() -> p), new FxPacket(FxKind.RESONANCE, charge, air));
        }

        void gain(ServerPlayer p, int amount) {
            quiet = 120;
            if (charge < 100 && charge + amount >= 100)
                Fx.sound(p.serverLevel(), p.position(), Arsenal.READY.get(), .65f, 1);
            charge = Math.min(100, charge + amount);
            sync(p);
        }
    }

    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        State s = states.get(p);
        if (s == null) return;
        if (s.kickDelay > 0) s.kickDelay--;
        if (s.hitDelay > 0) s.hitDelay--;
        if (p.onGround() || interrupted(p)) s.endChain();
        if (s.air > 0) s.air--;
        if (s.quiet > 0) s.quiet--;
        else if (s.charge > 0 && p.tickCount % 5 == 0) {
            s.charge = Math.max(0, s.charge - 5);
            s.sync(p);
        }
    }

    private static boolean interrupted(ServerPlayer p) {
        return p.isInWaterOrBubble() || p.isInLava() || p.isFallFlying() || p.getAbilities().flying
                || p.onClimbable() || p.isSleeping() || p.isPassenger() || p.isSpectator() || !p.isAlive();
    }

    @SubscribeEvent public void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            State s = states.get(p);
            if (s != null) s.endChain();
        }
    }

    // The landing belongs to the kick chain even after Vault Strike consumes its attack window.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void land(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        State s = states.get(p);
        if (s == null || s.kicks == 0) return;
        s.endChain();
        if (interrupted(p)) return;
        p.resetFallDistance();
        event.setDistance(0);
        event.setCanceled(true);
    }

    public static void kick(ServerPlayer p) {
        if (p.onGround() || interrupted(p)) return;
        State s = states.computeIfAbsent(p, k -> new State());
        if (s.kickDelay > 0 || s.kicks >= 3 || Compat.epicFight() && !SaberCombat.mobile(p)) return;
        // Probe the sides of the torso, excluding floors, ceilings and passable blocks.
        AABB body = p.getBoundingBox().deflate(.04, .28, .04);
        Direction wall = null;
        double score = -2;
        Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
        // Only reach down for a lip while hanging over space. A flat landing is not a wall.
        AABB ankles = body.move(0,-.58,0);
        boolean reach = SaberItem.lit(p.getMainHandItem()) && p.getDeltaMovement().y <= .15
                && !p.level().getBlockCollisions(p,ankles).iterator().hasNext();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (side == s.last) continue;
            Vec3 axis = Vec3.atLowerCornerOf(side.getNormal());
            double dot = axis.dot(look);
            boolean ledge = reach && p.level().getBlockCollisions(p,ankles.move(axis.scale(.33))).iterator().hasNext();
            if (dot > score && (ledge || p.level().getBlockCollisions(p, body.move(axis.scale(.33))).iterator().hasNext())) {
                wall = side;
                score = dot;
            }
        }
        if (wall == null) return;
        Vec3 normal = Vec3.atLowerCornerOf(wall.getOpposite().getNormal());
        Vec3 along = look.subtract(normal.scale(normal.dot(look)));
        Vec3 launch = normal.scale(.56).add(along.scale(.42)).add(0, .68 - .045 * s.kicks, 0);
        s.last = wall;
        s.kicks++;
        s.kickDelay = WALL_KICK_COOLDOWN;
        s.air = 32;
        if (Compat.epicFight()) SaberCombat.kick(p, look.cross(normal).y > 0);
        p.setDeltaMovement(launch);
        p.hurtMarked = true;
        p.resetFallDistance();
        Vec3 pos = p.position().add(0, .48, 0).subtract(normal.scale(.32));
        Fx.send(p.serverLevel(), pos, 40, FxKind.WALL_KICK, pos.x, pos.y, pos.z,
                launch.x, launch.y, launch.z, p.getId(), color(p));
        Fx.soundVar(p.serverLevel(), pos, Arsenal.KICK.get(), .82f, .93f + s.kicks * .09f);
        s.sync(p);
    }

    private static int color(Player p) {
        var stack = p.getMainHandItem();
        return stack.getItem() instanceof SaberItem saber ? SaberStyle.read(stack).color(saber.design) : 0x82F8FF;
    }

    public static void clash(ServerPlayer p) {
        states.computeIfAbsent(p, k -> new State()).gain(p, 21);
    }

    public static void parry(ServerPlayer p) {
        states.computeIfAbsent(p, k -> new State()).gain(p, 32);
    }

    public static boolean strike(ServerPlayer p, boolean finisher) {
        State s = states.computeIfAbsent(p, k -> new State());
        boolean vault = s.air > 0;
        s.air = 0;
        // One sweep through a crowd earns one charge award.
        if (s.hitDelay == 0 || vault) {
            s.hitDelay = 3;
            s.gain(p, (finisher ? 28 : 14) + (vault ? 24 : 0));
        }
        return vault;
    }

    public static void release(ServerPlayer p) {
        State s = states.get(p);
        if (s == null || s.charge < 100 || !SaberItem.lit(p.getMainHandItem()) || !(p.getMainHandItem().getItem() instanceof SaberItem saber)
                || p.isUsingItem() || !Compat.epicFight() || !SaberCombat.mobile(p)) return;
        s.charge = 0;
        s.sync(p);
        SaberCombat.rift(p, saber.form);
        var level = p.serverLevel();
        var held = p.getMainHandItem();
        int rgb = color(p);
        Vec3 aim = p.getLookAngle();
        Fx.sound(level, p.position(), Arsenal.RIFT.get(), 1.1f, saber.design.pitch);
        Scheduler.later(5, () -> {
            if (p.isRemoved() || !p.isAlive() || p.level() != level || p.getMainHandItem() != held) return;
            Vec3 start = p.getEyePosition().add(0, -.42, 0);
            boolean heavy = saber.form == SaberForm.DOMINION;
            boolean water = saber.form == SaberForm.STILLWATER;
            double width = heavy ? 1.8 : water ? 2.45 : 3;
            double tilt = heavy ? 1.16 : water ? -.48 : .19;
            var struck = new HashSet<Integer>();
            Fx.impact(level, start, 24, .19f, 6, .05f);
            int[] tick = {0};
            Scheduler.repeat(() -> {
                if (!p.isAlive() || p.isRemoved() || p.level() != level) return true;
                Vec3 prev = start.add(aim.scale(tick[0] * 1.35));
                Vec3 next = prev.add(aim.scale(1.35));
                var ray = level.clip(new ClipContext(prev, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                Vec3 at = ray.getLocation();
                Fx.send(level, at, 56, FxKind.RIFT, at.x, at.y, at.z, aim.x, aim.y, aim.z, rgb, tilt, width);
                for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(prev, at).inflate(width))) {
                    if (target == p || target.isSpectator() || !target.isAlive() || p.isAlliedTo(target)
                            || target instanceof Player other && !p.canHarmPlayer(other) || struck.contains(target.getId())) continue;
                    Vec3 center = target.getBoundingBox().getCenter();
                    Vec3 delta = center.subtract(start);
                    double along = delta.dot(aim);
                    if (along < 0 || along > start.distanceTo(at) + .4
                            || delta.subtract(aim.scale(along)).length() > width + target.getBbWidth() * .5
                            || level.clip(new ClipContext(start, center, ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) continue;
                    struck.add(target.getId());
                    if (target.hurt(level.damageSources().playerAttack(p), heavy ? 32 : water ? 21 : 26)) {
                        if (heavy) Compat.stun(target, Compat.Stun.KNOCKDOWN, 1);
                        if (water) Compat.restoreStamina(p, .18f);
                        target.push(aim.x * .85, heavy ? .55 : .21, aim.z * .85);
                        target.hurtMarked = true;
                        Sabers.impact(level, saber.design, SaberStyle.read(held), p, target, true);
                    }
                }
                return ray.getType() != HitResult.Type.MISS || ++tick[0] >= (water ? 15 : 11);
            });
        });
    }
}
