package com.pinnacle.pop.story;

import com.pinnacle.pop.net.Network;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.List;
import java.util.Optional;

public final class StoryWire {
    public static final String DOCK_CHANNEL="DOCKWIRE   /   ";
    record Choice(int token, int index) {}
    public record Page(int token, String scene, String chapter, String speaker, String text, String objective,
                List<String> choices) {
        void encode(FriendlyByteBuf b) {
            b.writeInt(token);
            b.writeUtf(scene).writeUtf(chapter).writeUtf(speaker).writeUtf(text).writeUtf(objective);
            b.writeCollection(choices, (buf, label) -> buf.writeUtf(label));
        }
        static Page decode(FriendlyByteBuf b) {
            return new Page(b.readInt(), b.readUtf(), b.readUtf(), b.readUtf(), b.readUtf(), b.readUtf(),
                    b.readList(buf -> buf.readUtf()));
        }
        public void send(ServerPlayer p) {
            Network.CH.send(PacketDistributor.PLAYER.with(() -> p), this);
        }
    }

    public static void choose(int token, int index) {
        Network.CH.sendToServer(new Choice(token, index));
    }

    public static void register(SimpleChannel ch, int request, int response) {
        ch.registerMessage(request, Choice.class, (m,b) -> { b.writeInt(m.token); b.writeByte(m.index); },
                b -> new Choice(b.readInt(),b.readUnsignedByte()), (m,ctx) -> {
                    var context = ctx.get();
                    var p = context.getSender();
                    context.enqueueWork(() -> {
                        if (p != null && !p.hasDisconnected()
                                && !com.pinnacle.pop.holonet.Dockwire.choose(p,m.token,m.index)) Campaign.choose(p,m.token,m.index);
                    });
                    context.setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        ch.registerMessage(response, Page.class, Page::encode, Page::decode, (m,ctx) -> {
            var context = ctx.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    com.pinnacle.pop.client.ChronicleScreen.open(m.token,m.scene,m.chapter,m.speaker,
                            m.text,m.objective,m.choices)));
            context.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private StoryWire() {}
}
