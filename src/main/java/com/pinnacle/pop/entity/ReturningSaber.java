package com.pinnacle.pop.entity;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.SaberCombat;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.item.SaberTuning.Dial;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.util.Fx;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** A non-persistent flight proxy. Only the original inventory stack can be used or recovered. */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class ReturningSaber extends Entity {
    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void preventDoubleHit(net.minecraftforge.event.entity.living.LivingAttackEvent e) {
        var damage=e.getSource();
        if(damage.getEntity() instanceof ServerPlayer p && damage.getDirectEntity()==p
                && damage.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
                && away(p.getMainHandItem())) e.setCanceled(true);
    }

    private static final EntityDataAccessor<ItemStack> MODEL=SynchedEntityData.defineId(ReturningSaber.class,EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Boolean> RETURN=SynchedEntityData.defineId(ReturningSaber.class,EntityDataSerializers.BOOLEAN);
    private static final String FLIGHT="PopSaberFlight", NEXT="PopNextThrow";
    private final Set<UUID> struck=new HashSet<>();
    private ServerPlayer owner;
    private ItemStack source;
    private Vec3 heading=Vec3.ZERO, side=Vec3.ZERO, destination;
    private int steps;

    public ReturningSaber(EntityType<? extends ReturningSaber> type,Level level) {
        super(type,level);
        noPhysics=true;
    }

    @Override protected void defineSynchedData() {
        entityData.define(MODEL,ItemStack.EMPTY);
        entityData.define(RETURN,false);
    }
    @Override protected void addAdditionalSaveData(CompoundTag nbt) {}
    @Override protected void readAdditionalSaveData(CompoundTag nbt) {}
    public ItemStack model() { return entityData.get(MODEL); }
    public boolean returning() { return entityData.get(RETURN); }

    public static boolean away(ItemStack stack) {
        return stack.getTag()!=null && stack.getTag().hasUUID(FLIGHT);
    }

    // Stale markers (disconnect, chunk unload, death, inventory copy) never strand an item.
    public static ReturningSaber validate(ServerLevel level,ItemStack stack) {
        if(!away(stack)) return null;
        if(level.getEntity(stack.getTag().getUUID(FLIGHT)) instanceof ReturningSaber flight
                && !flight.isRemoved() && flight.source==stack) return flight;
        stack.removeTagKey(FLIGHT);
        return null;
    }

    public static void press(ServerPlayer player) {
        var level=player.serverLevel();
        ItemStack held=player.getMainHandItem();
        if(!(held.getItem() instanceof SaberItem saber) || !player.isAlive() || player.isSpectator()) return;
        var existing=validate(level,held);
        if(existing!=null) {
            if(existing.owner==player) existing.recall();
            return;
        }
        long now=level.getGameTime();
        if(!SaberItem.lit(held) || player.getPersistentData().getLong(NEXT)>now || player.isUsingItem()
                || Compat.epicFight() && !SaberCombat.mobile(player)) return;
        var flight=new ReturningSaber(ModEntities.RETURNING_SABER.get(),level);
        flight.source=held;
        flight.owner=player;
        flight.heading=player.getLookAngle();
        flight.side=Vec3.directionFromRotation(0,player.getYRot()+90);
        flight.setPos(flight.palm());
        flight.entityData.set(MODEL,held.copy());
        if(!level.addFreshEntity(flight)) return;
        held.getOrCreateTag().putUUID(FLIGHT,flight.getUUID());
        player.getPersistentData().putLong(NEXT,now+36);
        player.getCooldowns().addCooldown(saber,36);
        Fx.soundVar(level,flight.position(),saber.design.swing.get(),1f,SaberStyle.read(held).pitch(saber.design)*.85f);
    }

    private Vec3 palm() {
        return owner.getEyePosition().add(0,-.35,0).add(Vec3.directionFromRotation(0,owner.getYRot()+90).scale(.28));
    }

    /** Knocked out of the air by another blade. It turns for home without the stronger second pass. */
    public void batted(LivingEntity defender) {
        Vec3 out=position().subtract(defender.getEyePosition()).normalize();
        Fx.send((ServerLevel)level(),position(),48,FxKind.SABER_GUARD,((SaberItem)model().getItem()).design.ordinal(),
                getX(),getY(),getZ(),out.x,out.y,out.z,1,SaberStyle.read(model()).packed(),defender.getId());
        Fx.soundVar((ServerLevel)level(),position(),Sabers.RICOCHET.get(),.86f,1.05f);
        if(!returning()) entityData.set(RETURN,true);
    }

    private void recall() {
        if(returning()) return;
        entityData.set(RETURN,true);
        struck.clear();
        Fx.soundVar(owner.serverLevel(),position(),Sabers.SURGE.get(),.72f,1.38f);
    }

    @Override public void remove(RemovalReason reason) {
        if(source!=null && away(source) && getUUID().equals(source.getTag().getUUID(FLIGHT))) source.removeTagKey(FLIGHT);
        super.remove(reason);
    }

    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int ticks,boolean teleport) {
        destination=new Vec3(x,y,z);
        steps=teleport?1:2;
    }

    private boolean obstructed(Vec3 from,Vec3 to) {
        return level().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this)).getType()!=HitResult.Type.MISS;
    }

    @Override public void tick() {
        super.tick();
        if(!(level() instanceof ServerLevel level)) {
            if(steps>0) setPos(position().lerp(destination,1d/steps--));
            return;
        }
        if(owner==null || owner.level()!=level || !owner.isAlive() || owner.isRemoved() || owner.isSpectator()
                || owner.getMainHandItem()!=source || validate(level,source)!=this || tickCount>34 || distanceToSqr(owner)>40*40) {
            discard();
            return;
        }
        var saber=(SaberItem)model().getItem();
        var style=SaberStyle.read(model());
        Vec3 start=position();
        if(!returning() && tickCount>14) recall();
        Vec3 end;
        if(returning()) {
            Vec3 diff=palm().subtract(start);
            end=start.add(diff.scale(Math.min(1,2.05/Math.max(.001,diff.length()))));
        } else {
            // Bank off the sight line, ease out at the apex, cut straight back to the moving hand.
            double step=1.78-.0058*tickCount*tickCount;
            end=start.add(heading.scale(step)).add(side.scale(-.17*Math.sin(tickCount*.43)))
                    .add(0,.055*Math.cos(tickCount*.29),0);
        }
        var wall=level.clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
        boolean blocked=wall.getType()!=HitResult.Type.MISS;
        if(blocked) end=wall.getLocation().add(start.subtract(end).normalize().scale(.045));
        if(!blocked || end.distanceToSqr(start)>.01) sweep(level,start,end,saber,style);
        setPos(end);
        if(blocked) {
            Vec3 n=Vec3.atLowerCornerOf(wall.getDirection().getNormal());
            Fx.send(level,end,48,FxKind.SABER_GUARD,saber.design.ordinal(),end.x,end.y,end.z,n.x,n.y,n.z,0,style.packed(),owner.getId());
            Fx.soundVar(level,end,Sabers.RICOCHET.get(),.62f,1.22f);
            if(returning()) discard();
            else recall();
        } else if(returning() && end.distanceToSqr(palm())<.09) {
            Fx.soundVar(level,end,Sabers.CLASH.get(),.48f,1.58f);
            discard();
        } else if(tickCount%5==0) {
            Fx.soundVar(level,end,saber.design.swing.get(),.58f,style.pitch(saber.design)*(returning()?1.31f:1.06f));
        }
    }

    private void sweep(ServerLevel level,Vec3 from,Vec3 to,SaberItem saber,SaberStyle style) {
        double radius=Mth.clamp(style.fine().scale(Dial.LENGTH)*(saber.design==Sabers.Design.VESPER?1.4:1.14),.7,1.7);
        Vec3 path=to.subtract(from);
        for(var enemy:level.getEntitiesOfClass(LivingEntity.class,new AABB(from,to).inflate(radius))) {
            if(struck.contains(enemy.getUUID()) || !Power.isValidTarget(owner,enemy)) continue;
            Vec3 center=enemy.getBoundingBox().getCenter();
            Vec3 nearest=from.add(path.scale(Mth.clamp(center.subtract(from).dot(path)/Math.max(.001,path.lengthSqr()),0,1)));
            if(enemy.getBoundingBox().distanceToSqr(nearest)>radius*radius || obstructed(nearest,center)) continue;
            struck.add(enemy.getUUID());
            float damage=saber.design==Sabers.Design.CINDERWAKE?15:12;
            if(enemy.hurt(damageSources().thrown(this,owner),returning()?damage*1.25f:damage)) {
                Sabers.impact(level,saber.design,style,owner,enemy,returning());
                Fx.soundVar(level,center,Sabers.CLASH.get(),.82f,returning()?1.22f:.91f);
                if(returning()) Fx.impact(level,center,15,.085f,4,.018f);
            }
        }
    }
}
