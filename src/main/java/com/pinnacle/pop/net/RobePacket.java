package com.pinnacle.pop.net;

import com.pinnacle.pop.item.JediCloak;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.UUID;
import com.pinnacle.pop.item.SaberBelt;
import java.util.function.Supplier;

public record RobePacket(int style) {
    static void encode(RobePacket m,FriendlyByteBuf b) { b.writeInt(m.style); }
    static RobePacket decode(FriendlyByteBuf b) { return new RobePacket(b.readInt()); }
    static void handle(RobePacket m,Supplier<NetworkEvent.Context> s) {
        var ctx=s.get();
        ctx.enqueueWork(()->{
            if(ctx.getSender()!=null) JediCloak.change(ctx.getSender(),m.style);
        });
        ctx.setPacketHandled(true);
    }

    public record View(UUID id,int style,SaberBelt belt) {
        static void encode(View m,FriendlyByteBuf b) { b.writeUUID(m.id).writeInt(m.style); m.belt.write(b); }
        static View decode(FriendlyByteBuf b) { return new View(b.readUUID(),b.readInt(),SaberBelt.read(b)); }
        static void handle(View m,Supplier<NetworkEvent.Context> s) {
            var ctx=s.get();
            ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->
                    com.pinnacle.pop.client.RobeScreen.sync(m.id,m.style,m.belt)));
            ctx.setPacketHandled(true);
        }
    }
}
