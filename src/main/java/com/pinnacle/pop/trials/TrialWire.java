package com.pinnacle.pop.trials;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

import static com.pinnacle.pop.trials.JediTrials.*;

public final class TrialWire {
    public record Request(Action action, int choice) {}
    public record View(Stage stage, Action action, Gathering.Step gathering, int prism, int pull, int crystal, int paint, boolean docked, int score,
                       int seconds, int best, int wave, boolean open, boolean canReturn) {
        void encode(FriendlyByteBuf b) {
            b.writeEnum(stage); b.writeEnum(action); b.writeEnum(gathering);
            b.writeByte(prism).writeByte(pull).writeByte(crystal).writeByte(paint).writeBoolean(docked);
            b.writeVarInt(score).writeVarInt(seconds).writeVarInt(best).writeVarInt(wave);
            b.writeBoolean(open).writeBoolean(canReturn);
        }
        static View decode(FriendlyByteBuf b) {
            return new View(b.readEnum(Stage.class), b.readEnum(Action.class), b.readEnum(Gathering.Step.class), b.readByte(), b.readUnsignedByte(), b.readUnsignedByte(),
                    b.readUnsignedByte(), b.readBoolean(), b.readVarInt(), b.readVarInt(),
                    b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readBoolean());
        }
        void send(ServerPlayer player) {
            if (player.connection != null) com.pinnacle.pop.net.Network.CH.send(PacketDistributor.PLAYER.with(() -> player),this);
        }
    }

    public static void register(SimpleChannel ch, int id) {
        ch.registerMessage(id++, Request.class, (m,b) -> {b.writeEnum(m.action()); b.writeByte(m.choice());},
                b -> new Request(b.readEnum(Action.class), b.readUnsignedByte()), (m,ctx) -> {
                    var context = ctx.get();
                    ServerPlayer sender = context.getSender();
                    context.enqueueWork(() -> {
                        if (sender != null && !com.pinnacle.pop.law.Police.detained(sender)) JediTrials.request(sender,m.action(),m.choice());
                    });
                    context.setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        ch.registerMessage(id, View.class, View::encode, View::decode, (m,ctx) -> {
            var context = ctx.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TrialJournal.accept(m)));
            context.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private TrialWire() {}
}
