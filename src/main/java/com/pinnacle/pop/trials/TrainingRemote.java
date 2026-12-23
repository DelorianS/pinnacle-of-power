package com.pinnacle.pop.trials;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.item.SaberItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import org.joml.Vector3f;

import java.util.UUID;

/** Ephemeral, server-owned practice partner. Only its student can score or intercept its pulses. */
public final class TrainingRemote extends Mob {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, PinnacleOfPower.MODID);
    public static final RegistryObject<EntityType<TrainingRemote>> REMOTE = TYPES.register("training_remote", () ->
            EntityType.Builder.<TrainingRemote>of(TrainingRemote::new, MobCategory.MISC).sized(1.08f, 1.08f)
                    .noSave().noSummon().fireImmune().clientTrackingRange(5).updateInterval(1).build("training_remote"));
    public static final RegistryObject<EntityType<Pulse>> PULSE = TYPES.register("training_remote_pulse", () ->
            EntityType.Builder.<Pulse>of(Pulse::new, MobCategory.MISC).sized(.22f, .22f)
                    .noSave().noSummon().fireImmune().clientTrackingRange(5).updateInterval(1).build("training_remote_pulse"));

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(REMOTE.get(), Mob.createMobAttributes().build()));
        // BladeGuard and Epic Fight's optional parry run first. Only an actual interception counts.
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, TrainingRemote::intercepted);
    }

    private static final EntityDataAccessor<Integer> STUDENT = SynchedEntityData.defineId(TrainingRemote.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> SIGNAL = SynchedEntityData.defineId(TrainingRemote.class, EntityDataSerializers.BYTE);
    private static final byte CYAN = 0, AMBER = 1, WINDUP = 2;
    private static final int RIPOSTE_TICKS = 74;
    private UUID learner;
    private Vec3 center, bearing;
    private int round, countdown = 44, opening, hits, recover;
    private float oldExtension, extension;

    private TrainingRemote(EntityType<? extends TrainingRemote> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setNoAi(true);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STUDENT, -1);
        entityData.define(SIGNAL, CYAN);
    }

    public Entity student() { return level().getEntity(entityData.get(STUDENT)); }
    public boolean open() { return entityData.get(SIGNAL) == CYAN; }
    public float extension(float partial) { return Mth.lerp(partial, oldExtension, extension); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeLeashed(Player p) { return false; }
    @Override public boolean isPickable() {
        return super.isPickable() && (!level().isClientSide || student() instanceof Player p && p.isLocalPlayer());
    }

    public static void train(ServerPlayer player, BlockPos center, int round) {
        if (round < 0 || round > 2 || !JediTrials.trainingActive(player, round)) return;
        ServerLevel level = player.serverLevel();
        if (!level.getEntitiesOfClass(TrainingRemote.class, new AABB(center).inflate(13),
                r -> r.round == round && player.getUUID().equals(r.learner)).isEmpty()) return;
        TrainingRemote remote = new TrainingRemote(REMOTE.get(), level);
        remote.learner = player.getUUID();
        remote.entityData.set(STUDENT, player.getId());
        remote.entityData.set(SIGNAL, round == 0 ? CYAN : AMBER);
        remote.center = Vec3.atBottomCenterOf(center);
        remote.round = round;
        Vec3 inward = remote.center.subtract(player.position()).multiply(1, 0, 1);
        remote.bearing = inward.lengthSqr() > 16 ? inward.normalize() : Vec3.directionFromRotation(0, player.getYRot());
        remote.setPos(remote.destination(player));
        if (level.addFreshEntity(remote)) remote.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, .8f, 1 + round * .24f);
    }

    private boolean active(ServerPlayer p) {
        return isAlive() && p.isAlive() && !p.isSpectator() && p.getUUID().equals(learner)
                && p.level() == level() && JediTrials.trainingActive(p, round);
    }

    private Vec3 destination(ServerPlayer p) {
        // A narrow orbit gives the student a clear approach. On a block the remote closes the gap.
        float time = tickCount * .075f;
        Vec3 student = p.position().subtract(center).multiply(1, 0, 1);
        // A student strafing to the edge should still have room to see and parry the next pulse.
        if (student.lengthSqr() > 36 && student.dot(bearing) > -2) bearing = student.normalize().reverse();
        Vec3 offset = bearing.yRot(Mth.sin(time * .63f) * (open() ? .43f : .26f)).scale(open() ? 2.15 : 5.6);
        Vec3 radial = student.add(offset);
        if (radial.lengthSqr() > 64) radial = radial.normalize().scale(8);
        return center.add(radial).add(0, (open() ? .8 : 1.25) + .15 * Mth.sin(time * 1.8f), 0);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            oldExtension = extension;
            extension = Mth.approach(extension, open() ? .48f : entityData.get(SIGNAL) == WINDUP ? 1 : 0, .10f);
            return;
        }
        if (!(student() instanceof ServerPlayer p) || !active(p)) {
            discard();
            return;
        }
        // Hold briefly so a perfect return has a stationary target before the rush.
        if (opening <= RIPOSTE_TICKS - 6) {
            setDeltaMovement(Vec3.ZERO);
            setPos(position().lerp(destination(p), opening > 0 ? .24 : .14));
        }
        if (round == 0) {
            if (recover>0 && --recover==0) {
                entityData.set(SIGNAL,CYAN);
                playSound(SoundEvents.AMETHYST_BLOCK_CHIME,.7f,1.2f+hits*.2f);
            }
            return;
        }
        if (opening > 0) {
            if (--opening == 0) {
                entityData.set(SIGNAL, AMBER);
                countdown = 37;
            }
            return;
        }
        if (!SaberItem.lit(p.getMainHandItem()) || !hasLineOfSight(p)) {
            entityData.set(SIGNAL, AMBER);
            countdown = 34;
            return;
        }
        if (--countdown == 18) {
            entityData.set(SIGNAL, WINDUP);
            playSound(SoundEvents.AMETHYST_BLOCK_CHIME, .85f, .76f);
        } else if (countdown == 8) {
            playSound(SoundEvents.AMETHYST_BLOCK_CHIME, .85f, 1.32f);
        } else if (countdown == 0) {
            entityData.set(SIGNAL, AMBER);
            countdown = 54;
            Vec3 origin = getBoundingBox().getCenter();
            Vec3 aim = p.getBoundingBox().getCenter().add(0, .18, 0).subtract(origin);
            Pulse pulse = new Pulse(PULSE.get(), level());
            pulse.setOwner(this);
            pulse.setPos(origin.add(aim.normalize().scale(.42)));
            pulse.setDeltaMovement(aim.scale(1 / 13d));
            level().addFreshEntity(pulse);
            playSound(SoundEvents.ALLAY_AMBIENT_WITH_ITEM, .45f, 1.8f);
        }
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(source.getDirectEntity() instanceof ServerPlayer p) || !source.is(DamageTypes.PLAYER_ATTACK)
                || amount <= 0 || !active(p) || !open() || !SaberItem.lit(p.getMainHandItem())) return false;
        pass(p);
        return true;
    }

    private static void intercepted(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof Pulse pulse) || !pulse.isRemoved()
                || e.getImpactResult() != ProjectileImpactEvent.ImpactResult.SKIP_ENTITY
                || !(pulse.getOwner() instanceof TrainingRemote remote)
                || !(e.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof ServerPlayer p) || !remote.active(p)
                || !SaberItem.lit(p.getMainHandItem())) return;
        if (remote.round == 1) remote.pass(p);
        else if (remote.round == 2) {
            remote.opening = RIPOSTE_TICKS;
            remote.entityData.set(SIGNAL, CYAN);
            remote.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, .9f, 1.8f);
        }
    }

    private void pass(ServerPlayer p) {
        Vec3 at = getBoundingBox().getCenter();
        p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 16, .23, .23, .23, .14);
        p.serverLevel().sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 9, .12, .12, .12, .06);
        playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, .65f, 1 + .35f * round);
        int required=3-round;
        if (++hits<required) {
            bearing=bearing.yRot(hits==1 ? 1.04f : -1.68f);
            entityData.set(SIGNAL,AMBER);
            if (round==0) recover=16;
            else countdown=32;
            JediTrials.tip(p,"§b"+"◆".repeat(hits)+"§7"+"◇".repeat(required-hits)
                    +(round==0 ? "   §fFollow the eye • strike on cyan" : "   §fTurn with it • guard the second pulse"));
            return;
        }
        discard();
        JediTrials.trainingSuccess(p, round);
    }

    /** Uses the same return path as snowballs. No damage, block effects, item drops or persistent entities. */
    public static final class Pulse extends Snowball {
        private static final DustParticleOptions HOT = new DustParticleOptions(new Vector3f(1, .54f, .13f), .6f);
        private static final DustParticleOptions COLD = new DustParticleOptions(new Vector3f(.23f, 1, .92f), .6f);

        private Pulse(EntityType<? extends Pulse> type, Level level) {
            super(type, level);
            setNoGravity(true);
        }

        @Override protected boolean canHitEntity(Entity target) {
            if (getOwner() instanceof TrainingRemote remote) return target == remote.student();
            return getOwner() instanceof Player p && target instanceof TrainingRemote remote && remote.student() == p;
        }

        @Override protected void onHit(HitResult result) {
            if (!(level() instanceof ServerLevel level)) return;
            if (result instanceof EntityHitResult hit && hit.getEntity() instanceof TrainingRemote remote
                    && getOwner() instanceof ServerPlayer p && remote.opening > 0 && remote.active(p)) remote.pass(p);
            else level.sendParticles(ParticleTypes.WAX_OFF, getX(), getY(), getZ(), 4, .12, .12, .12, .015);
            discard();
        }

        @Override public void tick() {
            Entity shooter = getOwner();
            if (tickCount >= 22 || (!level().isClientSide && (shooter == null || !shooter.isAlive()))) {
                discard();
                return;
            }
            if (level().isClientSide) {
                int steps = shooter instanceof Player ? 5 : 1;
                for (int i = 0; i < steps; i++) {
                    Vec3 at = position().add(getDeltaMovement().scale((double)i / steps));
                    level().addParticle(shooter instanceof Player ? COLD : HOT, at.x, at.y, at.z, 0, 0, 0);
                }
            }
            super.tick();
        }
    }
}
