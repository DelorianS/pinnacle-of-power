package com.pinnacle.pop.net;

import com.pinnacle.pop.fleet.FleetCommand;
import com.pinnacle.pop.fleet.FleetFrame;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

public record FleetPacket(int keys,int action,int target,byte steer,byte pitch) {
    static void encode(FleetPacket m,FriendlyByteBuf b) {
        b.writeShort(m.keys).writeByte(m.action).writeByte(m.target).writeByte(m.steer).writeByte(m.pitch);
    }
    static FleetPacket decode(FriendlyByteBuf b) {
        return new FleetPacket(b.readUnsignedShort(),b.readByte(),b.readByte(),b.readByte(),b.readByte());
    }
    static void handle(FleetPacket m,Supplier<NetworkEvent.Context> s) {
        var ctx=s.get();
        ctx.enqueueWork(()->{if(ctx.getSender()!=null) FleetCommand.input(ctx.getSender(),m);});
        ctx.setPacketHandled(true);
    }

    public record View(int mode,long berth,ResourceLocation orbit,ResourceLocation planet,int charge,FleetFrame frame) {
        public static final int OPEN=1, UPDATE=2, CLOSE=3, OUTSIDE=4, WINDOW=5;
        static void encode(View m,FriendlyByteBuf b) {
            b.writeByte(m.mode).writeLong(m.berth);b.writeResourceLocation(m.orbit);
            b.writeResourceLocation(m.planet);b.writeVarInt(m.charge);
            if(m.mode!=CLOSE && m.mode!=WINDOW) m.frame.write(b);
        }
        static View decode(FriendlyByteBuf b) {
            int mode=b.readByte();
            return new View(mode,b.readLong(),b.readResourceLocation(),b.readResourceLocation(),b.readVarInt(),mode==CLOSE || mode==WINDOW?null:FleetFrame.read(b));
        }
        static void handle(View m,Supplier<NetworkEvent.Context> s) {
            var ctx=s.get();
            ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->com.pinnacle.pop.client.FleetScreen.receive(m)));
            ctx.setPacketHandled(true);
        }
    }
}
