package com.pinnacle.pop.city;

import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Single-seat express car. The server drives the ride, including both eased stops. */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class LiftCar extends Entity {
    private BlockPos from=BlockPos.ZERO;
    private int to;
    private long start;
    private double clientHeight;
    private int clientSteps;

    public LiftCar(EntityType<? extends LiftCar> type,Level level) {
        super(type,level);
        noPhysics=true;
        setInvulnerable(true);
    }

    public boolean cloud() { return level().dimension().location().equals(Bespin.WORLD); }
    public boolean eclipse() { return level().dimension().location().equals(com.pinnacle.pop.story.StorySite.ECLIPSE); }
    public boolean residential() { return !cloud() && getBlockX()==HomePlan.X && getBlockZ()==-HomePlan.Z; }

    static boolean board(ServerLevel level,BlockPos from,BlockPos to,ServerPlayer p) {
        if (!level.getEntitiesOfClass(LiftCar.class,new AABB(from).inflate(.2,level.getHeight(),.2)).isEmpty()) return false;
        if (!LiftShaft.prepare(level,from,to)) return false;
        var car=new LiftCar(ModEntities.LIFT_CAR.get(),level);
        car.from=from.immutable();
        car.to=to.getY();
        car.start=level.getGameTime()+7;
        car.setPos(Vec3.atBottomCenterOf(from.above()));
        if (!level.addFreshEntity(car) || !p.startRiding(car,true)) { car.discard(); return false; }
        level.playSound(null,from,SoundEvents.IRON_DOOR_CLOSE,SoundSource.BLOCKS,.55f,.8f);
        p.displayClientMessage(Component.literal("§b↑↓  §f"+(from.getY()+1)+"  →  "+(to.getY()+1)),true);
        return true;
    }

    static int duration(int floors) { return 18+Math.abs(floors)*2; }
    static double height(int from,int to,long elapsed) {
        double t=Math.max(0,Math.min(1,elapsed/(double)duration(to-from)));
        return from+1+(to-from)*t*t*(3-2*t);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (clientSteps>0) setPos(getX(),getY()+(clientHeight-getY())/clientSteps--,getZ());
            return;
        }
        int delta=to-from.getY();
        long age=level().getGameTime()-start;
        double y=height(from.getY(),to,age);
        setPos(from.getX()+.5,y,from.getZ()+.5);
        if (!(level() instanceof ServerLevel server)) return;
        if (!(getFirstPassenger() instanceof ServerPlayer p)) { discard(); return; }
        p.resetFallDistance();
        if (age>=0 && age<duration(delta)) {
            for (int h=(int)Math.floor(y)-1; h<=Math.floor(y)+2; h++)
                TransitPad.retract(server,from.atY(h));
            if (age%22==0) server.playSound(null,blockPosition(),SoundEvents.PISTON_EXTEND,SoundSource.BLOCKS,.28f,cloud()?1.6f:.84f);
        }
        if (age>=duration(delta)+3) {
            var dock=from.atY(to);
            TransitPad.close(server,dock);
            server.playSound(null,dock,SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.BLOCKS,.8f,delta>0?1.48f:1.05f);
            String stop=cloud() ? (to+1)+"  •  Cloud City" : eclipse() ? (to==96 ? "Hangar deck" : "Flight deck")
                    : residential() ? (to==84 ? "Gallery lobby" : to==148 ? "Lower penthouses" : "Upper penthouses")
                    : switch(to) {
                        case -58 -> "Night Line  •  Shops and trains";
                        case -15 -> "Works  •  Ride down for the Night Line";
                        case 121 -> "Skybridge";
                        default -> "Public gallery";
                    };
            p.displayClientMessage(Component.literal("§b◆  §f"+stop+"   §7Y "+(to+1)),true);
            ejectPassengers();
            discard();
        }
    }
    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void dismount(net.minecraftforge.event.entity.EntityMountEvent event) {
        if (!event.isDismounting() || !(event.getEntityBeingMounted() instanceof LiftCar car)
                || !car.isAlive() || !event.getEntityMounting().isAlive()) return;
        if (event.getEntityMounting() instanceof ServerPlayer p && p.hasDisconnected()) return;
        long age=car.level().getGameTime()-car.start;
        if (!car.level().isClientSide && age<duration(car.to-car.from.getY()))
            event.setCanceled(true);
    }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity rider) { return position(); }
    @Override protected void positionRider(Entity e,MoveFunction move) {
        if (hasPassenger(e)) move.accept(e,getX(),getY(),getZ());
    }
    @Override public boolean shouldRiderSit() { return false; }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps,boolean teleport) {
        clientHeight=y;
        clientSteps=2;
        if (tickCount==0) setPos(x,y,z);
    }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return net.minecraftforge.network.NetworkHooks.getEntitySpawningPacket(this);
    }
    @Override protected void defineSynchedData() {}

    // Minecraft saves the root vehicle with a disconnected rider. Pause the journey while offline.
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        from=BlockPos.of(tag.getLong("Dock"));
        to=tag.getInt("Destination");
        start=level().getGameTime()-tag.getLong("Elapsed");
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong("Dock",from.asLong());
        tag.putInt("Destination",to);
        tag.putLong("Elapsed",level().getGameTime()-start);
    }
}
