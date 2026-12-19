package com.pinnacle.pop.fleet;

import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.ShipSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;

/** A single pass over a ground battle. Reconstruct the flight from game time for late observers. */
public final class TroopTransport extends Entity {
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(TroopTransport.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<BlockPos> PAD = SynchedEntityData.defineId(TroopTransport.class, EntityDataSerializers.BLOCK_POS);
    public static final int DEPLOY = 100, LIFTOFF = 150, END = 232;
    /** The client's engine loop, owned by TroopTransportRenderer. */
    public Object engineSound;

    public TroopTransport(EntityType<? extends TroopTransport> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        setInvulnerable(true);
    }

    public static TroopTransport dispatch(ServerLevel level, BlockPos landing) {
        // Leave clearance above the squad for the belly of the hovering ship.
        var space = new AABB(landing.offset(-2, 2, -3), landing.offset(3, 7, 4));
        if (landing.getY()+7 >= level.getMaxBuildHeight() || !level.noCollision(space)) return null;
        // The battle director releases its flight slot at touchdown. Reserve both wings
        // until the first ship is clear, so the next squad uses the other pad.
        if (!level.getEntitiesOfClass(TroopTransport.class,space.inflate(16,64,24),
                other -> other.age() < LIFTOFF+18 && other.entityData.get(PAD).closerThan(landing,11)).isEmpty())
            return null;
        var ship = ModEntities.TROOP_TRANSPORT.get().create(level);
        if (ship == null) return null;
        ship.entityData.set(PAD, landing.immutable());
        ship.entityData.set(START, level.getGameTime());
        ship.positionAt(0);
        return level.addFreshEntity(ship) ? ship : null;
    }

    @Override protected void defineSynchedData() {
        entityData.define(START, 0L);
        entityData.define(PAD, BlockPos.ZERO);
    }

    public boolean deployed() { return age() >= DEPLOY; }
    public long age() { return Math.max(0, level().getGameTime() - entityData.get(START)); }

    private void positionAt(long tick) {
        var pad = entityData.get(PAD);
        // Decelerate to a hover, then climb vertically before gaining forward speed.
        double a = Math.max(0, 1 - tick / 82.0);
        double b = Math.max(0, (tick - LIFTOFF) / (double)(END - LIFTOFF));
        double height = 2.04 + 54*a*a + 78*b*b + .07*Math.sin(tick*.135);
        setPos(pad.getX()+.5 + 4*a*a, pad.getY()+height, pad.getZ()+.5 + 16*a*a - 20*b*b*b);
    }

    @Override public void tick() {
        super.tick();
        long t = age();
        if (t >= END) {
            if (!level().isClientSide) discard();
            return;
        }
        positionAt(t);
        if (level().isClientSide) {
            if (t>=65 && t<=170) downwash(t);
            if (engineSound == null) net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.pinnacle.pop.client.TroopTransportRenderer.engine(this));
            return;
        }
        // The hover loop runs on clients. These mark the approach, the doors and the climb out.
        if (t==41)
            level().playSound(null, this, Arsenal.ENGINE.get(), SoundSource.AMBIENT, 2.6f, .66f);
        if (t==64 || t==127)
            level().playSound(null, this, ShipSounds.TRANSPORT_DOORS.get(), SoundSource.NEUTRAL, 1.6f, t==64 ? 1 : .9f);
        if (t==LIFTOFF)
            level().playSound(null, this, ShipSounds.TRANSPORT_LIFTOFF.get(), SoundSource.AMBIENT, 2.4f, 1);
    }

    private void downwash(long t) {
        var pad = entityData.get(PAD);
        int amount = t<85 || t>LIFTOFF ? 6 : 2;
        for (int i=0;i<amount;i++) {
            float a = random.nextFloat()*Mth.TWO_PI;
            double x=Mth.cos(a), z=Mth.sin(a), r=1.65 + random.nextDouble()*1.3;
            level().addParticle(ParticleTypes.CLOUD, getX()+x*r, pad.getY()+.12, getZ()+z*r,
                    x*.26, random.nextDouble()*.043, z*.26);
        }
    }

    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(6); }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong("Pad", entityData.get(PAD).asLong());
        tag.putLong("Start", entityData.get(START));
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(PAD, BlockPos.of(tag.getLong("Pad")));
        entityData.set(START, tag.getLong("Start"));
    }

    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
