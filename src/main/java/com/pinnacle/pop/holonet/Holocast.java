package com.pinnacle.pop.holonet;

import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A local, non-interactive mirror. No player inventory, equipment or position goes on the wire. */
public final class Holocast extends Entity {
    private static final EntityDataAccessor<Integer> OWNER=SynchedEntityData.defineId(Holocast.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START=SynchedEntityData.defineId(Holocast.class,EntityDataSerializers.LONG);
    private static final String ACTIVE="popHolocast";
    public static final int DURATION=600;

    public Holocast(EntityType<? extends Holocast> type,Level level) {
        super(type,level);
        noPhysics=true;
    }
    @Override protected void defineSynchedData() {
        entityData.define(OWNER,-1);
        entityData.define(START,0L);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    public Player owner() { return level().getEntity(entityData.get(OWNER)) instanceof Player p?p:null; }
    public long age() { return level().getGameTime()-entityData.get(START); }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        var p=owner();
        if (p==null || !p.isAlive() || p.isSpectator() || p.isInvisible() || distanceToSqr(p)>24*24
                || age()>=DURATION || !p.getPersistentData().hasUUID(ACTIVE)
                || !getUUID().equals(p.getPersistentData().getUUID(ACTIVE))) discard();
    }

    static int toggle(ServerPlayer p) {
        var level=p.serverLevel();
        var data=p.getPersistentData();
        if (data.hasUUID(ACTIVE) && level.getEntity(data.getUUID(ACTIVE)) instanceof Holocast old && old.owner()==p) {
            old.discard();
            data.remove(ACTIVE);
            p.displayClientMessage(Component.literal("HoloNet  /  Link closed"),true);
            return 1;
        }
        if (!p.isAlive() || p.isInvisible() || p.isSpectator()) return 0;
        long now=level.getGameTime();
        if (data.getLong("popNextCast")>now) return 0;
        var eye=p.getEyePosition();
        var end=eye.add(Vec3.directionFromRotation(0,p.getYRot()).scale(3));
        var ray=level.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        var floor=level.clip(new ClipContext(end,end.add(0,-4,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        var at=floor.getLocation();
        if (ray.getType()!=HitResult.Type.MISS || floor.getType()==HitResult.Type.MISS
                || !level.noCollision(new AABB(at.x-.33,at.y+.01,at.z-.33,at.x+.33,at.y+2,at.z+.33))) {
            p.displayClientMessage(Component.literal("HoloNet  /  Face open ground three blocks ahead"),true);
            return 0;
        }
        var cast=new Holocast(ModEntities.HOLOCAST.get(),level);
        cast.moveTo(at.x,at.y,at.z,p.getYRot()+180,0);
        cast.entityData.set(OWNER,p.getId());
        cast.entityData.set(START,now);
        if (!level.addFreshEntity(cast)) return 0;
        data.putUUID(ACTIVE,cast.getUUID());
        data.putLong("popNextCast",now+20);
        p.displayClientMessage(Component.literal("HoloNet  /  Live for 30s   •   /holonet project to close"),true);
        return 1;
    }
}
