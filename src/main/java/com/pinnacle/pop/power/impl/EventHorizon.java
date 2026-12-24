package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import com.pinnacle.pop.util.Terrain;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * EVENT HORIZON (God tier)
 * <ul>
 *   <li>Tears open a black hole that hovers above the ground where you aim, wrapped in a blazing accretion disk.</li>
 *   <li>For seven seconds it drags in creatures, items and projectiles, crushes whatever reaches the core, and rips
 *       the terrain beneath it apart. Torn-up blocks spiral into the singularity.</li>
 *   <li>It then implodes and goes supernova: a blinding shell of light, a huge crater, and the surrounding land set
 *       on fire.</li>
 * </ul>
 * The caster is never pulled or hurt by their own singularity.
 */
public class EventHorizon extends Power {
    public static final int LIFE = 150, IMPLODE = 16;
    private static final double RANGE = 72, HOVER = 9, PULL_R = 30, CORE_R = 3.3;
    private static final double NOVA_R = 24, CRATER_R = 14;
    private static int nextId;

    public EventHorizon() { super("event_horizon", 100, 1800, 0xFFFFE27A); }

    @Override
    public boolean cast(ServerPlayer p, ServerLevel level) {
        Vec3 ground = StarfallLance.groundAim(p, level, RANGE);
        if (ground == null) {
            p.displayClientMessage(Component.literal("No ground in range"), true);
            return false;
        }
        Vec3 c = ground.add(0, HOVER, 0);
        int id = ++nextId;
        UUID ownerId = p.getUUID();

        Fx.send(level, c, 320, FxKind.HORIZON_OPEN, id, c.x, c.y, c.z, LIFE, ground.y);
        Fx.sound(level, c, SoundEvents.WARDEN_SONIC_CHARGE, 4f, 0.5f);
        Fx.sound(level, c, SoundEvents.END_PORTAL_SPAWN, 3f, 0.5f);
        Fx.sound(level, c, SoundEvents.BEACON_DEACTIVATE, 4f, 0.5f);
        Fx.impact(level, c, 96, 0.5f, 20, 0.08f);
        PowerData.setNoFallUntil(p, level.getGameTime() + LIFE + IMPLODE + 120);

        var cast = SorceryCast.of(p);
        Runnable cancel = () -> Fx.send(level, c, 400, FxKind.DISPEL, id, 1);
        cast.during(LIFE, t -> tick(level, ownerId, id, c, ground, t),
                () -> implode(level, ownerId, id, c, ground, cast, cancel), cancel);
        return true;
    }

    private static float grow(int t) { return Mth.clamp(t / 30f, 0f, 1f); }

    private static void tick(ServerLevel level, UUID ownerId, int id, Vec3 c, Vec3 ground, int t) {
        ServerPlayer owner = StarfallLance.owner(level, ownerId);
        float g = grow(t);
        pull(level, owner, c, PULL_R * (0.5 + 0.5 * g), 0.75 + 0.5 * g, t % 3 == 0, 7);

        // Rip the ground apart: random surface blocks under the hole, more and wider as it grows.
        int rips = (int) (3 + 20 * g);
        double radius = 5 + 11 * g;
        List<double[]> torn = new ArrayList<>();
        for (int i = 0; i < rips; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = Math.sqrt(level.random.nextDouble()) * radius;
            BlockPos top = topBlock(level, c.x + Math.cos(a) * r, c.y - 1, c.z + Math.sin(a) * r, ground.y - 10);
            if (top == null) continue;
            BlockState s = level.getBlockState(top);
            if (!Terrain.breakable(level, owner, top, s) || !Terrain.vaporize(level, owner, top)) continue;
            torn.add(new double[]{top.getX(), top.getY(), top.getZ(), Block.getId(s)});
        }
        sendRips(level, id, c, torn);

        if (t % 4 == 0) Fx.impact(level, c, 80, 0.18f + 0.25f * g, 8, 0.02f);
        if (t % 20 == 0) Fx.sound(level, c, SoundEvents.BEACON_AMBIENT, 5f, 0.5f);
        if (t % 30 == 10) Fx.sound(level, c, SoundEvents.PORTAL_AMBIENT, 4f, 0.5f);
        if (t % 9 == 0) Fx.sound(level, c, SoundEvents.WARDEN_HEARTBEAT, 4f, 0.6f + 0.3f * g);
        if (t % 6 == 0 && !torn.isEmpty()) Fx.sound(level, ground, SoundEvents.STONE_BREAK, 3f, 0.5f);
    }

    /**
     * Drags living things, items, orbs, projectiles and falling blocks toward {@code c} with a swirl. Anything
     * that reaches the core is crushed (living) or consumed (everything else).
     */
    private static void pull(ServerLevel level, ServerPlayer owner, Vec3 c, double radius, double strength, boolean crush, double crushDmg) {
        AABB box = new AABB(c, c).inflate(radius);
        for (Entity e : level.getEntities((Entity) null, box, e -> pullable(owner, e))) {
            Vec3 center = e.position().add(0, e.getBbHeight() * 0.5, 0);
            Vec3 d = c.subtract(center);
            double dist = d.length();
            if (dist > radius || dist < 1e-3) continue;
            Vec3 dir = d.scale(1 / dist);
            Vec3 swirl = new Vec3(-dir.z, 0, dir.x);
            double s = strength * (0.05 + 0.85 / (dist + 1.8));
            e.setDeltaMovement(e.getDeltaMovement().scale(0.82).add(dir.scale(s)).add(swirl.scale(s * 0.55)));
            e.hurtMarked = true;
            e.fallDistance = 0;
            if (dist > CORE_R) continue;
            if (e instanceof LivingEntity le) {
                if (!crush) continue;
                le.invulnerableTime = 0;
                le.hurt(StarfallLance.source(level, owner), dmg(crushDmg));
                Compat.stun(le, Compat.Stun.LONG, 0.4f);
            } else {
                e.discard();
            }
        }
    }

    private static boolean pullable(ServerPlayer owner, Entity e) {
        if (e == owner || e.isSpectator() || !e.isAlive()) return false;
        if (e instanceof Player pl && (pl.isCreative() || pl.isSpectator())) return false;
        if (e instanceof LivingEntity) return StarfallLance.valid(owner, (LivingEntity) e);
        if (e instanceof Projectile proj && owner != null && proj.getOwner() == owner) return false;
        return e instanceof ItemEntity || e instanceof ExperienceOrb || e instanceof Projectile || e instanceof FallingBlockEntity;
    }

    private static void implode(ServerLevel level, UUID ownerId, int id, Vec3 c, Vec3 ground, SorceryCast cast, Runnable cancel) {
        Fx.send(level, c, 400, FxKind.HORIZON_COLLAPSE, id, c.x, c.y, c.z, IMPLODE, NOVA_R, ground.y);
        Fx.sound(level, c, SoundEvents.WARDEN_SONIC_CHARGE, 5f, 1.2f);
        Fx.sound(level, c, SoundEvents.BEACON_DEACTIVATE, 5f, 0.6f);
        cast.during(IMPLODE, t -> pull(level, StarfallLance.owner(level, ownerId), c, PULL_R, 2.2, t % 2 == 0, 9),
                () -> nova(level, ownerId, c, ground), cancel);
    }

    private static void nova(ServerLevel level, UUID ownerId, Vec3 c, Vec3 ground) {
        ServerPlayer owner = StarfallLance.owner(level, ownerId);
        Fx.impact(level, c, 200, 2.4f, 50, 0.4f);
        Fx.sound(level, c, SoundEvents.GENERIC_EXPLODE, 10f, 0.4f);
        Fx.sound(level, c, SoundEvents.DRAGON_FIREBALL_EXPLODE, 8f, 0.45f);
        Fx.sound(level, c, SoundEvents.WARDEN_SONIC_BOOM, 8f, 0.4f);
        Fx.sound(level, c, SoundEvents.LIGHTNING_BOLT_THUNDER, 10f, 0.35f);
        Fx.sound(level, c, SoundEvents.END_GATEWAY_SPAWN, 8f, 0.5f);

        // Blast first (so the crater doesn't drop things out of its reach), then the crater in expanding shells.
        for (LivingEntity e : StarfallLance.around(level, owner, c, NOVA_R, NOVA_R)) {
            double d = e.position().distanceTo(c);
            if (d > NOVA_R) continue;
            double falloff = 1.0 - (d / NOVA_R) * 0.7;
            e.invulnerableTime = 0;
            e.hurt(StarfallLance.source(level, owner), dmg(48 * falloff));
            e.setSecondsOnFire(12);
            knockFrom(c, e, 3.2 * falloff, 1.1 * falloff + 0.35);
            Compat.stun(e, Compat.Stun.KNOCKDOWN, 3f);
        }

        Vec3 blast = new Vec3(c.x, ground.y, c.z);
        double[] shells = {4, 7.5, 10.5, CRATER_R};
        for (int i = 0; i < shells.length; i++) {
            double r = shells[i];
            Scheduler.later(1 + i * 2, () -> {
                ServerPlayer o = StarfallLance.owner(level, ownerId);
                Terrain.carve(level, o, blast, r, r * 0.6, 6000, null);
                // Anything left floating in the hole's old position goes too.
                Terrain.carve(level, o, c, Math.min(r, 6), Math.min(r, 6), 1500, null);
            });
        }
        Scheduler.later(10, () -> {
            ServerPlayer o = StarfallLance.owner(level, ownerId);
            Terrain.scorch(level, o, blast.add(0, -CRATER_R * 0.3, 0), CRATER_R - 3, CRATER_R + 5, CRATER_R * 0.7, 0.6f);
            Terrain.ignite(level, o, blast, NOVA_R + 6, 90);
        });
    }

    private static BlockPos topBlock(ServerLevel level, double x, double fromY, double z, double floor) {
        BlockPos.MutableBlockPos m = BlockPos.containing(x, fromY, z).mutable();
        while (m.getY() > floor && m.getY() > level.getMinBuildHeight()) {
            if (!level.getBlockState(m).isAir()) return m.immutable();
            m.move(0, -1, 0);
        }
        return null;
    }

    /** Clients animate torn blocks flying into the hole; 15 blocks per packet keeps payloads under the cap. */
    private static void sendRips(ServerLevel level, int id, Vec3 c, List<double[]> torn) {
        for (int i = 0; i < torn.size(); i += 15) {
            int n = Math.min(15, torn.size() - i);
            double[] d = new double[2 + n * 4];
            d[0] = id; d[1] = n;
            for (int k = 0; k < n; k++) System.arraycopy(torn.get(i + k), 0, d, 2 + k * 4, 4);
            Fx.send(level, c, 256, FxKind.HORIZON_RIP, d);
        }
    }
}
