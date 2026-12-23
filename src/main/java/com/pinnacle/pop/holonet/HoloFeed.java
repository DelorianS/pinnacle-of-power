package com.pinnacle.pop.holonet;

import com.pinnacle.pop.client.HoloScreen;
import com.pinnacle.pop.net.Network;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.List;
import java.util.Optional;

public record HoloFeed(ResourceLocation world, boolean open, boolean sensitive, int shadow, List<BlockPos> relays, List<Card> cards) {
    public record Card(String source,String title,String body,String face,long tick) {
        public boolean wanted() { return source.equals("PLANETARY WATCH"); }
        Card(String source,String title,String body) { this(source,title,body,"",0); }
        void write(FriendlyByteBuf b) {
            b.writeUtf(source).writeUtf(title).writeUtf(body).writeUtf(face).writeLong(tick);
        }
        static Card read(FriendlyByteBuf b) {
            return new Card(b.readUtf(),b.readUtf(),b.readUtf(),b.readUtf(),b.readLong());
        }
    }
    void send(ServerPlayer p) { Network.CH.send(PacketDistributor.PLAYER.with(()->p),this); }

    private void encode(FriendlyByteBuf b) {
        b.writeResourceLocation(world).writeBoolean(open).writeBoolean(sensitive).writeByte(shadow);
        b.writeCollection(relays,FriendlyByteBuf::writeBlockPos);
        b.writeCollection(cards,(buf,card)->card.write(buf));
    }
    private static HoloFeed decode(FriendlyByteBuf b) {
        return new HoloFeed(b.readResourceLocation(),b.readBoolean(),b.readBoolean(),b.readUnsignedByte(),
                b.readList(FriendlyByteBuf::readBlockPos),b.readList(Card::read));
    }
    public static void register(SimpleChannel ch,int id) {
        ch.registerMessage(id,HoloFeed.class,HoloFeed::encode,HoloFeed::decode,(m,ctx)->{
            var context=ctx.get();
            context.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->HoloScreen.accept(m)));
            context.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
