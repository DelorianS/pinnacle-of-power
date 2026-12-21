package com.pinnacle.pop.relic;

import com.pinnacle.pop.client.ForceRelicScreen;
import com.pinnacle.pop.net.Network;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class RelicWire {
    public enum Action { EQUIP, IMPRINT }
    public record Change(Action action,ForceRelic relic,int revision) {
        public void send() { Network.CH.sendToServer(this); }
    }
    public record Page(int level,boolean testing,int revision,int owned,int equipped,int imprints,byte[] wins,String notice,boolean open) {
        void send(ServerPlayer p) { Network.CH.send(PacketDistributor.PLAYER.with(()->p),this); }
        private void write(FriendlyByteBuf b) {
            b.writeVarInt(level).writeBoolean(testing).writeInt(revision).writeInt(owned).writeInt(equipped).writeInt(imprints);
            b.writeByteArray(wins).writeUtf(notice).writeBoolean(open);
        }
        private static Page read(FriendlyByteBuf b) {
            return new Page(b.readVarInt(),b.readBoolean(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),
                    b.readByteArray(ForceRelic.ALL.length),b.readUtf(),b.readBoolean());
        }
    }
    public static void register(SimpleChannel channel,int request,int reply) {
        channel.registerMessage(request,Change.class,(m,b)->b.writeEnum(m.action).writeEnum(m.relic).writeInt(m.revision),
                b->new Change(b.readEnum(Action.class),b.readEnum(ForceRelic.class),b.readInt()),(m,ctx)->{
            var context=ctx.get();
            var p=context.getSender();
            context.enqueueWork(()->{
                if (p==null || p.hasDisconnected()) return;
                var s=Attunement.get(p);
                String result=s.change(p,m.action,m.relic,m.revision);
                s.page(p,result,false).send(p);
            });
            context.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(reply,Page.class,Page::write,Page::read,(m,ctx)->{
            var context=ctx.get();
            context.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->ForceRelicScreen.accept(m)));
            context.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private RelicWire() {}
}
