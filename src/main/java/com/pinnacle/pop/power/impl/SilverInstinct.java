package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.net.FxPacket;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.registry.InstinctSounds;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.IdentityHashMap;
import java.util.Map;

/** A timed stance. Each activation owns its callbacks, even across rapid recasts or respawns. */
public final class SilverInstinct extends Power {
    public static final int DURATION = 320, MAX_FOCUS = 4, RUSH_TICKS = 10;
    private static final ResourceKey<DamageType> ECHO = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "instinct"));
    private static final AttributeModifier SPEED = new AttributeModifier("Silver Instinct stride", 0.32,
            AttributeModifier.Operation.MULTIPLY_TOTAL);
    private static final AttributeModifier HASTE = new AttributeModifier("Silver Instinct haste", 0.45,
            AttributeModifier.Operation.MULTIPLY_TOTAL);

    private static final class Form {
        final long until;
        long nextSlip, nextHit;
        int focus, side = 1;

        Form(long now) { until = now + DURATION; }

        FxPacket packet(ServerPlayer p) {
            return new FxPacket(FxKind.INSTINCT_STATE, p.getId(), Math.max(0, until - p.level().getGameTime()), focus);
        }

        void sync(ServerPlayer p) {
            Network.CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), packet(p));
        }
    }

    private final Map<ServerPlayer, Form> forms = new IdentityHashMap<>();

    public SilverInstinct() { super("silver_instinct", 55, 640, 0xFFBDEBFF); }

    @Override
    public boolean cast(ServerPlayer p, ServerLevel level) {
        if (forms.containsKey(p)) return false;
        Form form = new Form(level.getGameTime());
        forms.put(p, form);
        p.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(SPEED);
        p.getAttribute(Attributes.ATTACK_SPEED).addTransientModifier(HASTE);
        Compat.restoreStamina(p, 1);
        form.sync(p);
        Fx.send(level, p.position(), 80, FxKind.INSTINCT_AWAKEN, p.getX(), p.getY(), p.getZ());
        Fx.sound(level, p.position(), InstinctSounds.AWAKEN.get(), 1.4f, 1);
        return true;
    }

    private Form active(ServerPlayer p) {
        Form f = forms.get(p);
        return f != null && p.isAlive() && !p.isSpectator() && p.level().getGameTime() < f.until ? f : null;
    }

    @SubscribeEvent
    public void track(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer p && e.getEntity() instanceof ServerPlayer viewer) {
            Form f = active(p);
            if (f != null) Network.CH.send(PacketDistributor.PLAYER.with(() -> viewer), f.packet(p));
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.player instanceof ServerPlayer p && forms.containsKey(p)
                && active(p) == null) {
            end(p);
            Fx.sound(p.serverLevel(), p.position(), InstinctSounds.FADE.get(), 0.8f, 1);
        }
    }

    void end(ServerPlayer p) {
        if (forms.remove(p) == null) return;
        p.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(SPEED);
        p.getAttribute(Attributes.ATTACK_SPEED).removeModifier(HASTE);
        Network.CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p),
                new FxPacket(FxKind.INSTINCT_STATE, p.getId(), 0, 0));
    }

    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) end(p);
    }
    @SubscribeEvent public void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) end(p);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void death(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) end(p);
    }
    @SubscribeEvent public void stop(ServerStoppedEvent e) { forms.clear(); }

    // Let arrows fly past, including tridents. Cancelling damage alone can bounce them back.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void arrow(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof AbstractArrow arrow)
                || !(e.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof ServerPlayer p) || arrow.getOwner() == p) return;
        Form f = active(p);
        if (f == null || VoxelSwarm.isDispersed(p)) return;
        e.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
        evade(p, f, arrow.getOwner(), arrow.position());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void attack(LivingAttackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAmount() <= 0) return;
        Form f = active(p);
        if (f == null || VoxelSwarm.isDispersed(p)) return;
        DamageSource src = e.getSource();
        Entity attacker = src.getEntity();
        if (attacker == p || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || src.is(DamageTypes.THORNS)
                || !(attacker instanceof LivingEntity || src.getDirectEntity() instanceof Projectile
                || src.is(DamageTypeTags.IS_PROJECTILE))) return;
        e.setCanceled(true);
        // An echo can be evaded but never produces another counter, even in a duel.
        if (!src.is(ECHO)) evade(p, f, attacker, src.getSourcePosition());
    }

    private void evade(ServerPlayer p, Form f, Entity attacker, Vec3 origin) {
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime();
        if (now < f.nextSlip) return; // The entire volley misses, with one step and counter.
        f.nextSlip = now + 6;
        Vec3 start = p.position();
        Vec3 toward = origin == null ? Vec3.ZERO : origin.subtract(start).multiply(1, 0, 1);
        if (toward.lengthSqr() < 0.01) toward = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 side = new Vec3(-toward.z, 0, toward.x).normalize().scale(1.15);
        f.side *= -1;
        if (p.onGround() && !p.isShiftKeyDown() && !p.isPassenger() && !p.isSleeping() && !p.isSwimming()) {
            if (!step(level, p, side.scale(f.side)) && step(level, p, side.scale(-f.side))) f.side *= -1;
        }
        Fx.send(level, start, 64, FxKind.INSTINCT_SLIP, p.getId(), start.x, start.y, start.z,
                p.getX(), p.getY(), p.getZ(), p.yBodyRot, f.side);
        Fx.soundVar(level, start, InstinctSounds.SLIP.get(), 0.95f, 1);
        gain(p, f);
        if (!(attacker instanceof LivingEntity target) || !isValidTarget(p, target)) return;
        Scheduler.later(3, () -> {
            if (active(p) != f || !reachable(p, target, 28)) return;
            if (echo(p, target, 24)) {
                strikeFx(p, target, true);
                Compat.stun(target, Compat.Stun.LONG, 0.75f);
            }
        });
    }

    private static boolean step(ServerLevel level, ServerPlayer p, Vec3 offset) {
        Vec3 dest = p.position().add(offset);
        var path = p.getBoundingBox().expandTowards(offset);
        if (!level.getWorldBorder().isWithinBounds(path) || !level.noCollision(p, path)
                || level.containsAnyLiquid(path)) return false;
        // Require support under the player's centre, with no fire, powder snow or hot landing.
        BlockPos below = BlockPos.containing(dest.add(0, -0.05, 0));
        var floor = level.getBlockState(below);
        var feet = level.getBlockState(BlockPos.containing(dest));
        if (!floor.isCollisionShapeFullBlock(level, below) || floor.is(Blocks.MAGMA_BLOCK)
                || floor.is(Blocks.CACTUS) || floor.is(Blocks.POWDER_SNOW) || feet.is(BlockTags.FIRE)
                || feet.is(Blocks.SWEET_BERRY_BUSH) || feet.is(Blocks.POWDER_SNOW)
                || feet.is(Blocks.WITHER_ROSE) || feet.is(Blocks.NETHER_PORTAL)) return false;
        p.connection.teleport(dest.x, dest.y, dest.z, 0f, 0f, RelativeMovement.ROTATION);
        return true;
    }

    private static boolean melee(DamageSource src, ServerPlayer p) {
        return src.getDirectEntity() == p && src.is(DamageTypes.PLAYER_ATTACK);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void empower(LivingHurtEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && active(p) != null && melee(e.getSource(), p)
                && e.getAmount() > 0 && isValidTarget(p, e.getEntity())) {
            e.setAmount(e.getAmount() + dmg(6 + e.getAmount() * 0.75));
        }
    }

    // Charge only on damage that made it through guard and armor. Count a sweep once.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void hit(LivingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !melee(e.getSource(), p)
                || e.getAmount() <= 0 || !isValidTarget(p, e.getEntity())) return;
        Form f = active(p);
        long now = p.level().getGameTime();
        if (f == null || now < f.nextHit) return;
        f.nextHit = now + 3;
        if (f.focus == MAX_FOCUS) {
            f.focus = 0;
            f.sync(p);
            requiem(p, e.getEntity());
        } else {
            strikeFx(p, e.getEntity(), false);
            gain(p, f);
        }
    }

    private static void gain(ServerPlayer p, Form f) {
        Compat.restoreStamina(p, 0.22f);
        if (f.focus == MAX_FOCUS) return;
        if (++f.focus == MAX_FOCUS) Fx.sound(p.serverLevel(), p.position(), InstinctSounds.READY.get(), 1, 1);
        f.sync(p);
    }

    private static void strikeFx(ServerPlayer p, LivingEntity target, boolean counter) {
        Vec3 at = target.getBoundingBox().getCenter();
        Fx.send(p.serverLevel(), at, 72, FxKind.INSTINCT_HIT, p.getId(), at.x, at.y, at.z, counter ? 1 : 0);
        Fx.soundVar(p.serverLevel(), at, InstinctSounds.STRIKE.get(), counter ? 1 : 0.7f, counter ? 0.9f : 1.15f);
    }

    private static boolean reachable(ServerPlayer p, LivingEntity t, double range) {
        return p.level() == t.level() && isValidTarget(p, t) && p.distanceToSqr(t) <= range * range && p.hasLineOfSight(t);
    }

    // Bypass only the vanilla hurt cooldown so a rapid follow-up actually lands.
    private static boolean echo(ServerPlayer p, LivingEntity target, double amount) {
        float damage = dmg(amount);
        return damage > 0 && target.hurt(new DamageSource(
                p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(ECHO), p), damage);
    }

    private static void requiem(ServerPlayer p, LivingEntity primary) {
        ServerLevel level = p.serverLevel();
        Vec3 start = primary.getBoundingBox().getCenter();
        Fx.send(level, start, 80, FxKind.INSTINCT_RUSH, p.getId(), primary.getId(), start.x, start.y, start.z);
        Fx.sound(level, start, InstinctSounds.RUSH.get(), 1.2f, 1);
        // Finish even if the initiating hit kills the target or the form expires mid-barrage.
        var cast = SorceryCast.of(p);
        Scheduler.repeat(new java.util.function.BooleanSupplier() {
            int age;
            Vec3 center = start;

            public boolean getAsBoolean() {
                if (cast.broken() || !p.isAlive() || p.isSpectator() || p.hasDisconnected() || p.level() != level) return true;
                if (++age % 2 != 0) return false;
                if (reachable(p, primary, 14)) {
                    center = primary.getBoundingBox().getCenter();
                    if (age < RUSH_TICKS && echo(p, primary, 5) && age == 2)
                        Compat.stun(primary, Compat.Stun.LONG, 0.65f);
                }
                if (age < RUSH_TICKS) return false;
                for (LivingEntity t : targetsAround(p, level, center, 7, 5)) {
                    if (t != primary && !(t instanceof Enemy) && !(t instanceof Mob mob && mob.getTarget() == p)) continue;
                    if (!p.hasLineOfSight(t) || !echo(p, t, t == primary ? 45 : 32)) continue;
                    knockFrom(t == primary ? p.position() : center, t, 1.3, 0.6);
                    Compat.stun(t, Compat.Stun.KNOCKDOWN, 1.2f);
                }
                Fx.send(level, center, 96, FxKind.INSTINCT_NOVA, center.x, center.y, center.z);
                Fx.sound(level, center, InstinctSounds.NOVA.get(), 1.8f, 1);
                return true;
            }
        });
    }
}
