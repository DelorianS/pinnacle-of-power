package com.pinnacle.pop.fleet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** The pad remains in its deck chunk while its interceptor is in orbit. */
public final class DockedFighter extends Entity {
    private static final EntityDataAccessor<Boolean> PRESENT=SynchedEntityData.defineId(DockedFighter.class,EntityDataSerializers.BOOLEAN);
    int bay;

    public DockedFighter(EntityType<? extends DockedFighter> type,Level level) {
        super(type,level);
        setNoGravity(true);
        setInvulnerable(true);
    }
    @Override protected void defineSynchedData(){entityData.define(PRESENT,true);}
    public boolean parked(){return entityData.get(PRESENT);}
    void parked(boolean present){entityData.set(PRESENT,present);}
    @Override protected void addAdditionalSaveData(CompoundTag tag){tag.putInt("Bay",bay);tag.putBoolean("Present",parked());}
    @Override protected void readAdditionalSaveData(CompoundTag tag){bay=tag.getInt("Bay");parked(tag.getBoolean("Present"));}
    @Override public boolean isPickable(){return parked();}
    @Override public boolean canBeCollidedWith(){return parked();}
    @Override public boolean isPushable(){return false;}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(5);}
    @Override public InteractionResult interact(Player p, InteractionHand hand) {
        if(!parked()) return InteractionResult.PASS;
        if(p instanceof ServerPlayer sp) FleetCommand.launch(sp,this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){
        return net.minecraftforge.network.NetworkHooks.getEntitySpawningPacket(this);
    }
}
