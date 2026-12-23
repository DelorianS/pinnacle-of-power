package com.pinnacle.pop.space;

import com.pinnacle.pop.yavin.Yavin;
import com.pinnacle.pop.Config;
import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.compat.AdAstraCompat;
import com.pinnacle.pop.fleet.Starport;
import com.pinnacle.pop.geonosis.Geonosis;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.mandalore.Mandalore;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.locks.LockSupport;

/** Server-thread requests only. Distance zero asks for FULL terrain without simulating the area. */
@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class ArrivalChunks extends SavedData {
    private static final TicketType<ChunkPos> SURVEY = ticket("pop_survey",600);
    private static final TicketType<ChunkPos> INBOUND = ticket("pop_inbound",120);
    private static final BlockPos EXPEDITION = new BlockPos(0,96,64);

    private static TicketType<ChunkPos> ticket(String name,int timeout) {
        return TicketType.create(name,Comparator.comparingLong(ChunkPos::toLong),timeout);
    }

    /** Shared by pregeneration, approaching ships and the final border check. */
    public static BlockPos fixed(ServerLevel target, ResourceLocation from) {
        var id=target.dimension().location();
        BlockPos at=null;
        if (id.equals(Bespin.WORLD)) at=Bespin.PORT;
        else if (id.equals(Yavin.WORLD) && !Yavin.ORBIT.equals(from)) at=Yavin.CLEARING;
        else if (id.equals(Mandalore.WORLD)) at=Mandalore.PORT;
        else if (id.equals(Coruscant.CITY) && !Coruscant.ORBIT.equals(from)) at=Coruscant.PORT;
        else if (id.equals(Naboo.WORLD) && !Naboo.ORBIT.equals(from)) at=Naboo.PORT;
        else if (id.equals(TatooineTowns.WORLD) && !TatooineTowns.ORBIT.equals(from)) at=TatooineTowns.APPROACH;
        else if (id.equals(Geonosis.WORLD) && !Geonosis.ORBIT.equals(from)) at=Geonosis.PORT;
        else if (id.equals(Kessel.WORLD) && !Kessel.ORBIT.equals(from)) at=Kessel.PORT;
        else if (TrialGenerator.ORBITS.containsValue(id) && !Galaxy.surface(id).equals(from)
                || TrialGenerator.isSite(target) && !id.equals(Galaxy.surface(from))) at=EXPEDITION;
        return at!=null && target.getWorldBorder().isWithinBounds(at) ? at : null;
    }

    public static void approach(ServerLevel target, ResourceLocation from, BlockPos ship) {
        var port=Starport.get(target);
        if (port!=null) {
            // All eight pad collision boxes. Never reserve a bay until the pilot actually departs.
            request(target,new ChunkPos(port.pad(0).offset(-12,0,-12)),new ChunkPos(port.pad(7).offset(12,0,12)));
        } else {
            var fixed=fixed(target,from);
            var center=new ChunkPos(fixed!=null ? fixed : ship);
            int r=Galaxy.isOrbit(target) ? 1 : 2;
            request(target,new ChunkPos(center.x-r,center.z-r),new ChunkPos(center.x+r,center.z+r));
        }
    }

    private static void request(ServerLevel level,ChunkPos first,ChunkPos last) {
        ChunkPos.rangeClosed(first,last).filter(level.getWorldBorder()::isWithinBounds)
                .forEach(p->level.getChunkSource().addRegionTicket(INBOUND,p,0,p));
    }

    /** A pier batch must never block a server tick waiting on a cold column. */
    public static boolean available(ServerLevel level, ChunkPos pos) {
        var source=level.getChunkSource();
        if (source.getChunkNow(pos.x,pos.z)!=null) return true;
        source.addRegionTicket(INBOUND,pos,0,pos);
        return false;
    }

    private final CompoundTag completed;
    private final ArrayDeque<Site> queue=new ArrayDeque<>();
    private int issued, started;
    private record Site(ServerLevel level,String key,int radius,List<ChunkPos> chunks) {}

    private ArrivalChunks(CompoundTag tag) { completed=tag; }
    @Override public CompoundTag save(CompoundTag tag) { return tag.merge(completed); }

    private static ArrivalChunks data(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(ArrivalChunks::new,
                ()->new ArrivalChunks(new CompoundTag()),"pop_arrivals");
    }

    private void add(ServerLevel level,BlockPos at,int radius) {
        if (at==null || !level.getWorldBorder().isWithinBounds(at)) return;
        var center=new ChunkPos(at);
        String key=level.dimension().location()+"/"+center.x+"/"+center.z;
        if (completed.getInt(key)>=radius) return;
        var area=ChunkPos.rangeClosed(center,radius).filter(level.getWorldBorder()::isWithinBounds)
                .sorted(Comparator.comparingInt(center::getChessboardDistance)).toList();
        if (!area.isEmpty()) queue.add(new Site(level,key,radius,area));
    }

    @SubscribeEvent public static void start(ServerStartingEvent event) {
        int radius=Config.LANDING_RADIUS.get();
        if (radius==0) return;
        var server=event.getServer();
        var work=data(server);
        var hidden=AdAstraCompat.hiddenWorlds();
        for (var id:List.of(TatooineTowns.WORLD,Coruscant.CITY,Naboo.WORLD,Bespin.WORLD,Geonosis.WORLD,
                Mandalore.WORLD,Kessel.WORLD,Yavin.WORLD,TrialGenerator.ILUM,TrialGenerator.KAMINO)) {
            var level=Galaxy.level(server,id);
            if (level==null || Galaxy.world(id)==null || hidden.contains(id.toString())) continue;
            // The story opens at the south gate. Prioritize this before the first player logs in.
            if (id.equals(TatooineTowns.WORLD)) work.add(level,TatooineTowns.APPROACH.south(9),radius);
            var port=Starport.get(level);
            if (port!=null) work.add(level,port.pad(1).offset(14,0,14),radius);
            if (!id.equals(TatooineTowns.WORLD)) work.add(level,fixed(level,Galaxy.HOME),radius);
        }
        for (var pair:TrialGenerator.ORBITS.entrySet()) {
            var orbit=Galaxy.level(server,pair.getValue());
            if (orbit!=null && !hidden.contains(pair.getKey().toString()) && !hidden.contains(pair.getValue().toString()))
                work.add(orbit,EXPEDITION,Math.min(2,radius));
        }
        if (work.queue.isEmpty()) return;
        int total=work.queue.size();
        long start=System.nanoTime(), budget=Config.STARTUP_BUDGET.get()*1_000_000L;
        // Pump the active level's normal chunk pipeline only within the creation budget.
        // getChunkFuture on the server thread would block until completion.
        while (!work.queue.isEmpty() && System.nanoTime()-start<budget) {
            var source=work.queue.element().level.getChunkSource();
            work.advance(server.getTickCount(),true);
            if (!source.pollTask()) LockSupport.parkNanos(500_000L);
        }
        LoggerFactory.getLogger("pinnacleofpower").info("Prepared {}/{} landing sites in {} ms. {} queued.",
                total-work.queue.size(),total,(System.nanoTime()-start)/1_000_000,work.queue.size());
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || Config.LANDING_RADIUS.get()==0) return;
        var server=event.getServer();
        int now=server.getTickCount();
        if (now%3!=0) return;
        var work=data(server);
        if (!work.queue.isEmpty()) work.advance(now,event.haveTime() && server.getAverageTickTime()<45);
    }

    private void advance(int now,boolean allowMore) {
        var site=queue.element();
        var source=site.level.getChunkSource();
        int ready=0;
        for (int i=0;i<issued;i++) {
            var pos=site.chunks.get(i);
            if (source.getChunkNow(pos.x,pos.z)!=null) ready++;
        }
        if (ready==site.chunks.size() || issued>0 && now-started>=500) {
            if (ready==site.chunks.size()) {
                completed.putInt(site.key,site.radius);
                setDirty();
            }
            for (int i=0;i<issued;i++) {
                var pos=site.chunks.get(i);
                source.removeRegionTicket(SURVEY,pos,0,pos);
            }
            queue.remove();
            issued=0;
            return;
        }
        if (!allowMore) return;
        if (issued==0) started=now;
        int end=Math.min(site.chunks.size(),Math.min(ready+9,issued+3));
        while (issued<end) {
            var pos=site.chunks.get(issued++);
            source.addRegionTicket(SURVEY,pos,0,pos);
        }
    }
}
