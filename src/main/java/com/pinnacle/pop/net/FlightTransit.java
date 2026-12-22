package com.pinnacle.pop.net;

import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

/** Sent to each traveler, immediately before the vanilla dimension change. */
public record FlightTransit(ResourceLocation destination, BlockPos threshold, BlockPos pier, Kind kind, boolean providence) {
    public enum Kind { RAMP, SURFACE, ORBIT, PAD, PASSAGE }

    public static void aboard(ServerPlayer passenger,ServerLevel to,BlockPos arrival,BlockPos pier) {
        var kind=pier!=null ? Kind.PAD : Galaxy.isOrbit(to) ? Kind.ORBIT : Kind.SURFACE;
        send(passenger,to,arrival,pier,kind);
    }

    public static void passage(ServerPlayer passenger,ServerLevel to,BlockPos arrival) {
        send(passenger,to,arrival,null,Kind.PASSAGE);
    }

    private static void send(ServerPlayer passenger,ServerLevel to,BlockPos arrival,BlockPos pier,Kind kind) {
        if (passenger.server.getPlayerList().getPlayer(passenger.getUUID())!=passenger || passenger.level()==to) return;
        Network.CH.send(PacketDistributor.PLAYER.with(()->passenger),
                new FlightTransit(to.dimension().location(),arrival,pier==null ? BlockPos.ZERO : pier,kind,false));
    }

    static void register(SimpleChannel channel,int id) {
        channel.registerMessage(id,FlightTransit.class,
                (msg,b)->b.writeResourceLocation(msg.destination).writeBlockPos(msg.threshold).writeBlockPos(msg.pier).writeEnum(msg.kind).writeBoolean(msg.providence),
                b->new FlightTransit(b.readResourceLocation(),b.readBlockPos(),b.readBlockPos(),b.readEnum(Kind.class),b.readBoolean()),
                (msg,ctx)->{
                    var c=ctx.get();
                    c.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            ()->()->com.pinnacle.pop.client.TransitView.begin(msg)));
                    c.setPacketHandled(true);
                },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
