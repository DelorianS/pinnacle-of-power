package com.pinnacle.pop.racing;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The heat owns movement. Vanilla passenger input reaches the server without client vehicle authority. */
public final class Pod extends Entity {
    private static final EntityDataAccessor<Integer> LIVERY=SynchedEntityData.defineId(Pod.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BOOST=SynchedEntityData.defineId(Pod.class,EntityDataSerializers.BOOLEAN);
    private Vec3 target;
    private float heading;
    private int steps;

    public Pod(EntityType<? extends Pod> type, Level level) {
        super(type,level);
        noPhysics=true;
        setNoGravity(true);
        setInvulnerable(true);
    }

    @Override protected void defineSynchedData() {
        entityData.define(LIVERY,0);
        entityData.define(BOOST,false);
    }
    void color(int slot) { entityData.set(LIVERY,slot); }
    void boost(boolean on) { entityData.set(BOOST,on); }
    public int color() { return entityData.get(LIVERY); }
    public boolean boosting() { return entityData.get(BOOST); }
    @Override public double getPassengersRidingOffset() { return .58; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int count,boolean teleport) {
        target=new Vec3(x,y,z);
        heading=yaw;
        steps=teleport ? 1 : 2;
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide && steps>0) {
            float delta=Mth.wrapDegrees(heading-getYRot())/steps;
            setYRot(getYRot()+delta);
            setPos(position().lerp(target,1.0/steps--));
            for (Entity rider : getPassengers()) {
                rider.setYRot(rider.getYRot()+delta);
                rider.setYHeadRot(rider.getYHeadRot()+delta);
            }
        }
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return net.minecraftforge.network.NetworkHooks.getEntitySpawningPacket(this);
    }
}
