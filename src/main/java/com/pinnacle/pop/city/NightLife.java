package com.pinnacle.pop.city;

import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.life.Species;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class NightLife {
    public static final String COUNTER="pop_night_counter", LOCAL="pop_night_commuter";
    private static final Species[] CROWD={Species.DUROS_PILOT,Species.KESH_COURIER,Species.VELI_GUIDE,
            Species.AQUALISH_STEVEDORE,Species.RODIAN_MECHANIC,Species.SELN_SURVEYOR};

    @SubscribeEvent public static void shift(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || !level.dimension().location().equals(Coruscant.CITY) || level.getGameTime()%20!=3) return;
        for (var stop:NightLine.STOPS) {
            if (!level.hasNearbyAlivePlayer(stop.x(),-57,16,40)) continue;
            if (stop.vendor!=null) staff(level,stop,-1,stop.vendor,0,7);
            for (int i=0;i<4;i++) staff(level,stop,i,CROWD[(stop.ordinal()+i)%CROWD.length],
                    i%2==0 ? -3 : 3,i<2 ? 12 : 26);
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
        guest.moveTo(pos.getX()+.5,-57,z+.5,role<0 ? 0 : 180,0);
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

    /** Commuters circulate between the hall and platform. Retire strays rather than repopulating the city. */
    public static Vec3 walk(Inhabitant local) {
        var origin=BlockPos.of(local.getPersistentData().getLong("platform"));
        int x=48*Math.floorDiv(origin.getX()+24,48);
        int side=origin.getX()<x ? -1 : 1;
        boolean outside=local.getZ()>18;
        if (local.getRandom().nextBoolean()) return Vec3.atBottomCenterOf(new BlockPos(x+side, -57, outside ? 13 : 19));
        return Vec3.atBottomCenterOf(new BlockPos(x+side*(2+local.getRandom().nextInt(3)),-57,outside ? 26 : 12));
    }

    private NightLife() {}
}
