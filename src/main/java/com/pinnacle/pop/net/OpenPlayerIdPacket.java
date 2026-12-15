package com.pinnacle.pop.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: request to open a player's holographic ID card (-1 for self). */
public record OpenPlayerIdPacket(int targetId) {
    public static void encode(OpenPlayerIdPacket m, FriendlyByteBuf b) { b.writeVarInt(m.targetId); }
    public static OpenPlayerIdPacket decode(FriendlyByteBuf b) { return new OpenPlayerIdPacket(b.readVarInt()); }

    public static void handle(OpenPlayerIdPacket m, Supplier<NetworkEvent.Context> s) {
        var ctx = s.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender == null || !sender.isAlive()) return;
            ServerPlayer subject = sender;
            if (m.targetId >= 0 && sender.level().getEntity(m.targetId) instanceof ServerPlayer other
                    && !other.isSpectator() && other.distanceToSqr(sender) <= 64) {
                subject = other;
            }
            PlayerIdPacket.send(sender, subject);
        });
        ctx.setPacketHandled(true);
    }
}
