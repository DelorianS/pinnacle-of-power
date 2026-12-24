package com.pinnacle.pop.city;

import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.life.Inhabitant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Five scheduled trains. The end platforms use a lateral transfer rather than a tight turn. */
@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class NightTrain extends Entity {
    public static final int DWELL=90, LEG=190, PERIOD=LEG*8;
    private static final EntityDataAccessor<Integer> SLOT=SynchedEntityData.defineId(NightTrain.class, EntityDataSerializers.INT);
    public static final int TRAINS=5, INTERVAL=PERIOD/TRAINS;
    // Coordinates relative to the continuous deck in tools/gen_night_train.py.
    static final double DECK=.5, AISLE_END=8.45, SIDE=.75;
    private static final double STEP=.18;
    private static final ResourceLocation PLATE=ResourceLocation.fromNamespaceAndPath("ad_astra","encased_steel_block");
    private static final EntityDataAccessor<CompoundTag> WALKERS=SynchedEntityData.defineId(NightTrain.class, EntityDataSerializers.COMPOUND_TAG);
    // Stand along opposite walls in the two halves. The last two commuters use the doors.
    static double wall(int i) { return i%2==0 ? -.83 : .83; }
    private static final double[] PLACES={6.24,7.2,8.16,4.6,2.6,3.6};
    static final int CAPACITY=PLACES.length*2;
    static double place(int i) { return PLACES[i/2]*(i%2==0 ? 1 : -1); }

    private static final UUID[] IDS = new UUID[TRAINS];
    static {
        for (int i=0;i<IDS.length;i++)
            IDS[i]=UUID.nameUUIDFromBytes(("night_line_"+i).getBytes(StandardCharsets.UTF_8));
    }

    public record Run(int from,int to,int tick,Vec3 at) {
        public boolean boarding() { return tick<DWELL; }
        public String next() { return NightLine.STOPS[to].name; }
    }

    public static Run run(long time,int slot) {
        int phase=Math.floorMod(time+slot*INTERVAL,PERIOD);
        int leg=phase/LEG, tick=phase%LEG;
        int from=4-Math.abs(4-leg), to=4-Math.abs(3-leg);
        double t=Math.max(0,tick-DWELL)/(double)(LEG-DWELL);
        double x=.5+48*(from+(to-from)*t*t*(3-2*t));
        double z=leg<4 ? 21.5 : 24.5;
        if (to==0 || to==4) {
            double transfer=Math.max(0,(t-.7)/.3);
            z+=(to==4 ? 3 : -3)*transfer*transfer*(3-2*transfer);
        }
        return new Run(from,to,tick,new Vec3(x,-57,z));
    }

    public NightTrain(EntityType<? extends NightTrain> type, Level level) {
        super(type,level);
        noPhysics=true;
        setInvulnerable(true);
    }

    @Override protected void defineSynchedData() {
        entityData.define(SLOT,0);
        entityData.define(WALKERS,new CompoundTag());
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return net.minecraftforge.network.NetworkHooks.getEntitySpawningPacket(this);
    }
    @Override public boolean shouldRiderSit() { return false; }
    @Override public boolean isPickable() { return true; }
    @Override protected boolean canAddPassenger(Entity e) {
        return e instanceof Player && getPassengers().stream().filter(Player.class::isInstance).count()<3;
    }
    boolean hasRoom() { return getPassengers().stream().filter(Inhabitant.class::isInstance).count()<CAPACITY; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(9,0,0); }

    public Run current() { return run(level().getGameTime(),entityData.get(SLOT)); }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (!level().isClientSide && !player.isSpectator() && !player.isPassenger()) {
            if (!current().boarding()) player.displayClientMessage(Component.literal("Wait for the next stop"),true);
            else if (!player.startRiding(this)) player.displayClientMessage(Component.literal("Car full • Next train in 15s"),true);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    // Passenger order changes at every stop. Key offsets by entity ID so nobody
    // moves when another player leaves or the local commuters change over.
    private CompoundTag offset(Player player) {
        return entityData.get(WALKERS).getCompound(Integer.toString(player.getId()));
    }

    @Override protected void addPassenger(Entity e) {
        super.addPassenger(e);
        if (level().isClientSide || !(e instanceof Player p)) return;
        var walkers=entityData.get(WALKERS).copy();
        var start=new CompoundTag();
        for (int x:new int[]{0,1,-1}) {
            if (getPassengers().stream().noneMatch(other -> other!=p && other instanceof Player rider
                    && Math.abs(offset(rider).getFloat("x")-x)<.6)) {
                start.putFloat("x",x);
                break;
            }
        }
        walkers.put(Integer.toString(p.getId()),start);
        entityData.set(WALKERS,walkers);
    }

    @Override protected void removePassenger(Entity e) {
        super.removePassenger(e);
        if (level().isClientSide || !(e instanceof Player)) return;
        var walkers=entityData.get(WALKERS).copy();
        walkers.remove(Integer.toString(e.getId()));
        entityData.set(WALKERS,walkers);
    }

    void walk(Player p) {
        // Vanilla sends passenger strafe/forward and view yaw to the server each tick.
        var input=new Vec3(p.xxa,0,p.zza);
        if (input.lengthSqr()<1.e-5) return;
        if (input.lengthSqr()>1) input=input.normalize();
        var delta=input.yRot(-p.getYRot()*Mth.DEG_TO_RAD).scale(STEP);
        var old=offset(p);
        double x=Mth.clamp(old.getFloat("x")+delta.x,-AISLE_END,AISLE_END);
        // Taper the centre vestibule into the clear side of each commuter car.
        double limit=Mth.clamp(2.15-Math.abs(x),.12,SIDE);
        double z=Mth.clamp(old.getFloat("z")+delta.z,x>0 ? -limit : -SIDE,x<0 ? limit : SIDE);
        var next=new CompoundTag();
        next.putFloat("x",(float)x);
        next.putFloat("z",(float)z);
        if (next.equals(old)) return;
        var walkers=entityData.get(WALKERS).copy();
        walkers.put(Integer.toString(p.getId()),next);
        entityData.set(WALKERS,walkers);
    }

    @Override protected void positionRider(Entity e,MoveFunction move) {
        if (e instanceof Player player) {
            var at=offset(player);
            move.accept(e,getX()+at.getFloat("x"),getY()+DECK,getZ()+at.getFloat("z"));
            return;
        }
        int seat=0;
        for (var other:getPassengers()) {
            if (other==e) break;
            if (other instanceof Inhabitant) seat++;
        }
        if (seat<CAPACITY) {
            move.accept(e,getX()+place(seat),getY()+DECK,getZ()+wall(seat));
            float facing=wall(seat)<0 ? 0 : 180;
            e.setYRot(facing);
            e.setYBodyRot(facing);
            e.setYHeadRot(facing+18*(float)Math.sin((tickCount+seat*17)*.045));
        }
    }

    @Override public Vec3 getDismountLocationForPassenger(LivingEntity rider) {
        int side=getZ()<23 ? -1 : 1;
        double door=Math.abs(rider.getX()-getX())<1.8 ? 0 : Math.copySign(3.6,rider.getX()-getX());
        for (int distance:new int[]{2,3,4}) {
            var at=new Vec3(getX()+door,getY(),getZ()+side*distance);
            if (level().noCollision(rider,rider.getDimensions(Pose.STANDING).makeBoundingBox(at))
                    && level().getBlockState(BlockPos.containing(at).below()).isSolid()) return at;
        }
        return super.getDismountLocationForPassenger(rider);
    }

    @Override public void tick() {
        super.tick();
        var run=current();
        if (level() instanceof ServerLevel server) {
            if (!inService(server,run.at) || distanceToSqr(run.at)>9) {
                discard();
                return;
            }
            for (var e:getPassengers()) if (e instanceof Player p) {
                // The passenger tick tests sneak immediately after the vehicle tick.
                if (!run.boarding() && p.isShiftKeyDown()) p.setShiftKeyDown(false);
                walk(p);
            }
            if (run.boarding()) NightLife.interchange(server,this,run);
            if (run.tick==2)
                server.playSound(null,blockPosition(),SoundEvents.PISTON_EXTEND,SoundSource.BLOCKS,.29f,1.25f);
            if (run.tick==DWELL)
                server.playSound(null,blockPosition(),SoundEvents.PISTON_CONTRACT,SoundSource.BLOCKS,.34f,.65f);
            if (run.tick==0 || run.tick==DWELL-15)
                server.playSound(null,blockPosition(),SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.BLOCKS,.68f,run.tick==0 ? 1.4f : .91f);
            if (run.tick%10==0) {
                String text=run.boarding() ? "§b"+NightLine.STOPS[run.from].name+"  §7•  §fSneak to exit  §6"+((DWELL-run.tick+19)/20)+"s"
                        : "§fWASD to walk  §7•  §fNext stop  §6"+run.next();
                for (var e:getPassengers()) if (e instanceof Player p) p.displayClientMessage(Component.literal(text),true);
            }
        } else {
            // Measure only deck-relative movement, before moving the train itself.
            for (var e:getPassengers()) if (e instanceof Player p) {
                var at=offset(p);
                double stride=Math.hypot(getX()+at.getFloat("x")-p.getX(),getZ()+at.getFloat("z")-p.getZ());
                p.walkAnimation.update((float)Math.min(1,stride*4),.55f);
            }
            if (!run.boarding() && tickCount%2==0) level().addParticle(ParticleTypes.ELECTRIC_SPARK,getX()+(run.from<run.to ? -8.9 : 8.9),-56.7,getZ(),0,.01,0);
        }
        setPos(run.at);
    }

    // Smooth client motion comes from the same clock as the platform indicators.
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps,boolean teleport) {
        if (teleport || tickCount==0) setPos(x,y,z);
    }

    static boolean trackBed(BlockState track) {
        return track.is(Coruscant.TITANIUM.get()) || track.is(Coruscant.DECK_LIGHT.get())
                || track==Furnishings.state("pinnacleofpower:route_lamp")
                || PLATE.equals(BuiltInRegistries.BLOCK.getKey(track.getBlock()));
    }

    private static boolean inService(ServerLevel level,Vec3 at) {
        var pos=BlockPos.containing(at);
        if (!level.hasNearbyAlivePlayer(at.x,at.y,at.z,68) || !level.isPositionEntityTicking(pos)) return false;
        var track=level.getBlockState(new BlockPos(pos.getX(),NightLine.FLOOR,21));
        if (!trackBed(track)) return false;
        return level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                && level.getBlockState(pos.above(2)).isAir() && level.getBlockState(pos.above(3)).isAir()
                && level.getBlockState(pos.below()).isSolid();
    }

    @SubscribeEvent public static void service(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || !level.dimension().location().equals(Coruscant.CITY) || level.players().isEmpty()) return;
        for (int slot=0;slot<IDS.length;slot++) {
            var at=run(level.getGameTime(),slot).at;
            var existing=level.getEntity(IDS[slot]);
            if (existing instanceof NightTrain train) {
                if (!inService(level,at) || train.distanceToSqr(at)>9) train.discard();
                else continue;
            }
            if (!inService(level,at)) continue;
            var train=ModEntities.NIGHT_TRAIN.get().create(level);
            if (train==null) continue;
            train.entityData.set(SLOT,slot);
            train.setUUID(IDS[slot]);
            train.moveTo(at.x,at.y,at.z,0,0);
            if (level.addFreshEntity(train)) NightLife.populate(level,train);
        }
    }
}
