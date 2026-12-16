package com.pinnacle.pop.trials;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** A single server-tracked scout per pilot. The player owns the paint and charge, never the transient entity. */
public final class ScoutDroid extends Entity {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, PinnacleOfPower.MODID);
    public static final RegistryObject<EntityType<ScoutDroid>> TYPE = TYPES.register("scout_droid", () ->
            EntityType.Builder.of(ScoutDroid::new, MobCategory.MISC).sized(.82f, .52f).fireImmune()
                    .noSave().noSummon().clientTrackingRange(5).updateInterval(3)
                    .setShouldReceiveVelocityUpdates(false).build("scout_droid"));
    private static final EntityDataAccessor<Integer> PILOT = SynchedEntityData.defineId(ScoutDroid.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PAINT = SynchedEntityData.defineId(ScoutDroid.class, EntityDataSerializers.INT);
    private static final byte PULSE = 81;
    private static final String READY = "scoutReady";
    private UUID pilot;
    private int side = 1;
    private int lerpTicks, pulseTicks;
    private Vec3 destination = Vec3.ZERO;

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer p)
                recall(p.serverLevel().getServer().getLevel(event.getFrom()), p);
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer p) recall(p.serverLevel(), p);
        });
    }

    private ScoutDroid(EntityType<? extends ScoutDroid> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override protected void defineSynchedData() {
        entityData.define(PILOT, -1);
        entityData.define(PAINT, 1);
    }

    public Player owner() {
        return level().getEntity(entityData.get(PILOT)) instanceof Player p ? p : null;
    }

    public int paint() { return entityData.get(PAINT); }
    public float healing(float partial) {
        return pulseTicks > 0 ? Mth.sin((pulseTicks - partial) * Mth.PI / 24) : 0;
    }

    private static UUID id(ServerPlayer p) {
        return UUID.nameUUIDFromBytes(("pinnacleofpower:scout/" + p.getUUID()).getBytes(StandardCharsets.UTF_8));
    }

    private static void recall(ServerLevel level, ServerPlayer p) {
        if (level != null && level.getEntity(id(p)) instanceof ScoutDroid scout) scout.discard();
    }

    public static void follow(ServerPlayer p, int paint) {
        if (paint < 1 || paint > 3 || !p.isAlive() || p.isSpectator() || p.isPassenger()) return;
        var level = p.serverLevel();
        UUID id = id(p);
        if (level.getEntity(id) instanceof ScoutDroid scout) {
            scout.entityData.set(PILOT, p.getId());
            scout.entityData.set(PAINT, paint);
            if (scout.distanceToSqr(p) > 100) scout.setPos(scout.shoulder(p));
            return;
        }
        var scout = new ScoutDroid(TYPE.get(), level);
        scout.setUUID(id);
        scout.pilot = p.getUUID();
        scout.entityData.set(PILOT, p.getId());
        scout.entityData.set(PAINT, paint);
        scout.setYRot(p.getYRot());
        scout.setPos(scout.shoulder(p));
        level.addFreshEntity(scout);
    }

    private Vec3 shoulder(Player p) {
        Vec3 ahead = Vec3.directionFromRotation(0, p.yBodyRot);
        Vec3 center = p.getEyePosition().add(0, -.17, 0);
        Vec3 aft = center.subtract(ahead.scale(.63));
        Vec3 wing = new Vec3(ahead.z, 0, -ahead.x).scale(side);
        Vec3 target = aft.add(wing);
        if (clear(target)) return target;
        target = aft.subtract(wing);
        if (clear(target)) {
            side = -side;
            return target;
        }
        return clear(aft) ? aft : center;
    }

    private boolean clear(Vec3 target) {
        return level().hasChunkAt(BlockPos.containing(target))
                && level().noCollision(this, getBoundingBox().move(target.subtract(position())));
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world)) {
            if (lerpTicks > 0) setPos(position().lerp(destination, 1.0 / lerpTicks--));
            if (pulseTicks > 0) pulseTicks--;
            return;
        }
        if (!(owner() instanceof ServerPlayer p) || !p.getUUID().equals(pilot) || !p.isAlive()
                || p.isPassenger() || p.isSpectator() || JediTrials.paint(p) == 0) {
            discard();
            return;
        }
        Vec3 target = shoulder(p);
        setPos(target.distanceToSqr(position()) > 16 ? target : position().lerp(target, .48));
        if (tickCount % 20 == 0 && p.getHealth() <= p.getMaxHealth() - 2
                && TrialGenerator.KAMINO.equals(level().dimension().location()) && StormSiege.fighting(p)) {
            var data = JediTrials.data(p);
            if (world.getGameTime() < data.getLong(READY)) return;
            data.putLong(READY, world.getGameTime() + 240);
            p.heal(2);
            world.broadcastEntityEvent(this, PULSE);
            playSound(SoundEvents.ALLAY_ITEM_GIVEN, .5f, 1.35f);
            Vec3 start = getBoundingBox().getCenter();
            Vec3 end = p.position().add(0, p.getBbHeight() * .62, 0);
            for (int i = 1; i <= 5; i++) {
                Vec3 at = start.lerp(end, i / 5d);
                world.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y, at.z, 1, .05, .04, .05, .01);
            }
        }
    }

    @Override public void handleEntityEvent(byte status) {
        if (status == PULSE) pulseTicks = 24;
        else super.handleEntityEvent(status);
    }

    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        destination = new Vec3(x, y, z);
        lerpTicks = Math.max(1, Math.min(steps, 3));
        if (distanceToSqr(destination) > 16) setPos(destination);
    }

    @Override public boolean canChangeDimensions() { return false; }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
