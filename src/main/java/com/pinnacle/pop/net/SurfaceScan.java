package com.pinnacle.pop.net;

import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.fleet.Starport;
import com.pinnacle.pop.space.ArrivalChunks;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.space.OrbitalTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

/** Live top blocks of the incoming 64 m square, shared by everyone in the cockpit. */
public record SurfaceScan(ResourceLocation world, BlockPos arrival, boolean fixed, BlockPos pier, int[] pixels) {
    public static final int SIDE=64;

    public int sample(int x,int z) {
        int u=x-arrival.getX()+SIDE/2,v=z-arrival.getZ()+SIDE/2;
        return u<0 || v<0 || u>=SIDE || v>=SIDE ? 0 : pixels[u+v*SIDE];
    }

    public static void survey(Starship ship, ServerLevel orbit) {
        var planet=OrbitalTerrain.of(orbit.dimension().location());
        if(planet==null || !planet.orbit.equals(orbit.dimension().location())) return;
        var ground=Galaxy.boundary(orbit,48);
        if(ground==null || !planet.world.equals(ground.dimension().location())) return;
        var port=Starport.get(ground);
        var fix=ArrivalChunks.fixed(ground,planet.orbit);
        var pad=port==null ? null : port.preview(ship);
        var center=pad!=null ? pad.above(46) : (fix!=null?fix:ship.blockPosition()).atY(ground.getMaxBuildHeight()-48);
        var packet=capture(ground,center,pad!=null || fix!=null,pad==null ? BlockPos.ZERO : port.origin());
        for(var passenger:ship.getPassengers())
            if(passenger instanceof ServerPlayer player && player.server.getPlayerList().getPlayer(player.getUUID())==player)
                Network.CH.send(PacketDistributor.PLAYER.with(()->player),packet);
    }

    public static SurfaceScan capture(ServerLevel ground,BlockPos center,boolean fixed,BlockPos pier) {
        int[] data=new int[SIDE*SIDE];
        int x0=center.getX()-SIDE/2,z0=center.getZ()-SIDE/2;
        var pos=new BlockPos.MutableBlockPos();
        for(int cx=x0>>4;cx<=(x0+SIDE-1)>>4;cx++) for(int cz=z0>>4;cz<=(z0+SIDE-1)>>4;cz++) {
            // Only look at already-ready chunks. A cold chunk leaves the generator sample in place.
            var chunk=ground.getChunkSource().getChunkNow(cx,cz);
            if(chunk==null) continue;
            for(int z=Math.max(z0,cz*16);z<Math.min(z0+SIDE,cz*16+16);z++)
                for(int x=Math.max(x0,cx*16);x<Math.min(x0+SIDE,cx*16+16);x++) {
                    int y=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15);
                    if(y>=ground.getMinBuildHeight() && ground.getWorldBorder().isWithinBounds(pos.set(x,y,z)))
                        data[x-x0+(z-z0)*SIDE]=OrbitalTerrain.pack(y+1,chunk.getBlockState(pos));
                }
        }
        return new SurfaceScan(ground.dimension().location(),center,fixed,pier,data);
    }

    static void register(SimpleChannel channel,int id) {
        channel.registerMessage(id,SurfaceScan.class,
                (msg,b)->{
                    b.writeResourceLocation(msg.world).writeBlockPos(msg.arrival).writeBoolean(msg.fixed);
                    b.writeBlockPos(msg.pier);
                    b.writeVarIntArray(msg.pixels);
                },
                b->new SurfaceScan(b.readResourceLocation(),b.readBlockPos(),b.readBoolean(),b.readBlockPos(),b.readVarIntArray(SIDE*SIDE)),
                (msg,ctx)->{
                    var c=ctx.get();
                    if(msg.pixels.length==SIDE*SIDE) c.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            ()->()->com.pinnacle.pop.client.PlanetView.receive(msg)));
                    c.setPacketHandled(true);
                },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
