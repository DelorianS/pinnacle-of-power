package com.pinnacle.pop.city;

import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.life.Species;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import java.util.Comparator;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class NightLife {
    public static final String COUNTER="pop_night_counter", LOCAL="pop_night_commuter";
    public static final String RIDER="pop_night_rider";
    private static final Species[] CROWD={Species.DUROS_PILOT,Species.KESH_COURIER,Species.VELI_GUIDE,
            Species.AQUALISH_STEVEDORE,Species.RODIAN_MECHANIC,Species.SELN_SURVEYOR,
            Species.VEYR_NAVIGATOR,Species.ITHORIAN_BOTANIST};
    // Leave the centre doors, lift and service counter clear. Mirror pitches across each hall.
    private static final int[][] PITCHES={{3,12},{3,26},{6,19},{4,19},{6,26},{2,15},{4,26}};
    private static final Species[] RIDERS={Species.RODIAN_MECHANIC,Species.SELN_SURVEYOR,
            Species.KESH_COURIER,Species.AQUALISH_STEVEDORE,Species.DUROS_PILOT};


    @SubscribeEvent public static void shift(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || !level.dimension().location().equals(Coruscant.CITY) || level.getGameTime()%20!=3) return;
        for (var stop:NightLine.STOPS) {
            if (!level.hasNearbyAlivePlayer(stop.x(),-57,16,40)) continue;
            if (stop.vendor!=null) staff(level,stop,-1,stop.vendor,0,7);
            for (int i=0;i<2*PITCHES.length;i++) {
                var pitch=PITCHES[i/2];
                staff(level,stop,i,CROWD[(stop.ordinal()+i)%CROWD.length],i%2==0 ? -pitch[0] : pitch[0],pitch[1]);
            }
            // Alternate the exhaust stacks. Check the cap so a removed vent stays quiet.
            int side = ((level.getGameTime()/20+stop.ordinal())&1)==0 ? 16 : -16;
            var vent = new BlockPos(stop.x()+side,NightLine.FLOOR+6,36);
            if (level.isPositionEntityTicking(vent)
                    && level.getBlockState(vent)==Furnishings.state("pinnacleofpower:corrugated_panel")
                    && level.isEmptyBlock(vent.above()))
                level.sendParticles(ParticleTypes.CLOUD,vent.getX()+.5,vent.getY()+1.2,36.5,3,.1,.16,.1,.018);
            if (stop==NightLine.Stop.DINER && level.getBlockState(new BlockPos(stop.x(),-57,8)).isSolid())
                level.sendParticles(ParticleTypes.POOF,stop.x()+3.5,-55.7,5.5,1,.1,.02,.1,.004);
        }
    }

    private static void staff(ServerLevel level,NightLine.Stop stop,int role,Species species,int dx,int z) {
        var pos=new BlockPos(stop.x()+dx,-57,z);
        if (!level.isPositionEntityTicking(pos) || !level.getBlockState(pos.below()).isSolid()
                || !level.getBlockState(new BlockPos(stop.x(),-58,20)).is(Coruscant.CYAN.get())) return;
        var id=UUID.nameUUIDFromBytes(("night_line/"+stop+"/"+role).getBytes(StandardCharsets.UTF_8));
        if (level.getEntity(id)!=null) return;
        var guest=species.type().create(level);
        if (guest==null) return;
        guest.setUUID(id);
        guest.moveTo(pos.getX()+.5,-57,z+.5,role<0 ? 0 : (z>21 ? 180 : 0)+level.random.nextInt(81)-40,0);
        if (!level.noCollision(guest)) return;
        guest.setPersistenceRequired();
        if (role<0) {
            guest.setInvulnerable(true);
            guest.setNoAi(true);
            guest.setCustomName(Component.literal("§6✦ §f"+stop.name+" §b• "+stop.trade));
            guest.setCustomNameVisible(true);
            guest.addTag(COUNTER);
        } else {
            guest.addTag(LOCAL);
            guest.getPersistentData().putLong("platform",pos.asLong());
        }
        level.addFreshEntity(guest);
    }

    /** Populate a train when it enters the simulation, even between stations. */
    static void populate(ServerLevel level,NightTrain train) {
        for (int i=0;i<NightTrain.CAPACITY;i++) {
            var kind=RIDERS[(i+train.getId())%RIDERS.length];
            var local=kind.type().create(level);
            if (local==null) continue;
            local.moveTo(train.getX()+NightTrain.place(i),train.getY()+NightTrain.DECK,train.getZ()+NightTrain.wall(i),NightTrain.wall(i)<0 ? 0 : 180,0);
            if (level.addFreshEntity(local) && !board(train,local)) local.discard();
        }
    }

    private static boolean board(NightTrain train,Inhabitant local) {
        if (!local.startRiding(train,true)) return false;
        local.getNavigation().stop();
        local.setNoAi(true);
        local.addTag(RIDER);
        local.setPersistenceRequired();
        return true;
    }

    /** The last pair of places face the two sliding doors. Unload before collecting the queue. */
    static void interchange(ServerLevel level,NightTrain train,NightTrain.Run run) {
        int phase=run.tick();
        if (phase==13 || phase==20) {
            var riders=train.getPassengers().stream().filter(Inhabitant.class::isInstance).toList();
            if (riders.size()<=NightTrain.CAPACITY-2) return;
            var local=(Inhabitant)riders.get(riders.size()-1);
            local.stopRiding();
            local.removeTag(RIDER);
            local.setNoAi(false);
            local.addTag(LOCAL);
            local.getPersistentData().putLong("platform",local.blockPosition().asLong());
            local.getPersistentData().putLong("arrived",level.getGameTime());
            local.getNavigation().moveTo(train.getX()+Math.signum(local.getX()-train.getX()),-57,train.getZ()<23 ? 15.5 : 29.5,1.04);
        }
        if (phase!=28 && phase!=52 && phase!=61) return;
        double z=train.getZ()<23 ? 19 : 26;
        for (int side:new int[]{1,-1}) {
            if (phase==52 && side<0 || phase==61 && side>0) continue;
            var door=new Vec3(train.getX()+3.6*side,-57,z+.5);
            var queue=level.getEntitiesOfClass(Inhabitant.class,new AABB(door,door).inflate(3.2,1,1.6),
                    e->e.getTags().contains(LOCAL) && !e.isPassenger() && e.isAlive() && !e.isLeashed()
                            && !e.getPersistentData().contains("arrived"));
            var local=queue.stream().min(Comparator.comparingDouble(e->e.distanceToSqr(door))).orElse(null);
            if (local==null) continue;
            if (phase==28) local.getNavigation().moveTo(door.x,door.y,door.z,1.05);
            else if (local.distanceToSqr(door)<4 && train.hasRoom()) board(train,local);
        }
    }

    /** Commuters circulate between the hall and platform. Retire strays rather than repopulating the city. */
    public static Vec3 walk(Inhabitant local) {
        var origin=BlockPos.of(local.getPersistentData().getLong("platform"));
        int x=48*Math.floorDiv(origin.getX()+24,48);
        int side=origin.getX()<x ? -1 : 1;
        // Commuters stay on the side where they boarded or arrived. Leave the crossing to the bridges.
        if (origin.getZ()>=25) {
            int z=local.getRandom().nextInt(4)==0 ? 32 : 26;
            return Vec3.atBottomCenterOf(new BlockPos(x+side*(3+local.getRandom().nextInt(4)),-57,z));
        }
        boolean outside=local.getZ()>18;
        if (origin.getZ()>=19 && local.getRandom().nextInt(5)!=0) {
            // Mill along the waiting strip instead of all crossing the tracks together.
            return Vec3.atBottomCenterOf(new BlockPos(x+side*(3+local.getRandom().nextInt(4)),-57,19));
        }
        if (local.getRandom().nextBoolean()) return Vec3.atBottomCenterOf(new BlockPos(x+side, -57, outside ? 13 : 19));
        return Vec3.atBottomCenterOf(new BlockPos(x+side*(2+local.getRandom().nextInt(3)),-57,outside ? 15 : 12));
    }

    private NightLife() {}
}
