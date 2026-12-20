package com.pinnacle.pop.relic;

import com.pinnacle.pop.client.SpoilsScreen;
import com.pinnacle.pop.net.Network;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class SpoilsWire {
    public enum Mode { NOTICE, READY, FULL, OBTAINED, COLLECTION }
    // Zero opens the collection or oldest outstanding award. Only the server ever supplies items.
    record Request(long ticket) {}
    public record Page(Mode mode,long ticket,int found,int pending,List<ItemStack> items) {
        void send(ServerPlayer p) {
            Network.CH.send(PacketDistributor.PLAYER.with(()->p),this);
        }
        void encode(FriendlyByteBuf b) {
            b.writeEnum(mode).writeLong(ticket).writeInt(found);
            b.writeVarInt(pending);
            b.writeByte(items.size());
            for (var stack:items) b.writeItem(stack);
        }
        static Page decode(FriendlyByteBuf b) {
            var mode=b.readEnum(Mode.class);
            long ticket=b.readLong();
            int found=b.readInt(),pending=b.readVarInt(),count=b.readUnsignedByte();
            if (count<1 || count>Relic.values().length) throw new IllegalArgumentException("Invalid relic count");
            var items=new ArrayList<ItemStack>();
            for (int i=0;i<count;i++) {
                var stack=b.readItem();
                if (Relic.of(stack)==null) throw new IllegalArgumentException("Unknown relic");
                items.add(stack);
            }
            return new Page(mode,ticket,found,pending,List.copyOf(items));
        }
    }

    public static void request(long ticket) { Network.CH.sendToServer(new Request(ticket)); }

    public static void register(SimpleChannel ch,int request,int reply) {
        ch.registerMessage(request,Request.class,(m,b)->b.writeLong(m.ticket),b->new Request(b.readLong()),(m,ctx)->{
            var context=ctx.get();
            var p=context.getSender();
            context.enqueueWork(()->{
                if (p!=null && !p.hasDisconnected()) Spoils.respond(p,m.ticket);
            });
            context.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        ch.registerMessage(reply,Page.class,Page::encode,Page::decode,(m,ctx)->{
            var context=ctx.get();
            context.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->SpoilsScreen.accept(m)));
            context.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private SpoilsWire() {}
}
