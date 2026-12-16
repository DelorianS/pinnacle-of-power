package com.pinnacle.pop.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server-to-client sync packet carrying fuel gauge, missile cooldown, and live thruster flames per player. */
public record JetpackSyncPacket(int entityId, short fuel, short maxFuel, short missileCd, byte flags) {
    public static void encode(JetpackSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeShort(msg.fuel);
        buf.writeShort(msg.maxFuel);
        buf.writeShort(msg.missileCd);
        buf.writeByte(msg.flags);
    }

    public static JetpackSyncPacket decode(FriendlyByteBuf buf) {
        return new JetpackSyncPacket(
                buf.readVarInt(),
                buf.readShort(),
                buf.readShort(),
                buf.readShort(),
                buf.readByte()
        );
    }

    public static void handle(JetpackSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        var c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.pinnacle.pop.client.jetpack.JetpackClientState.update(
                        msg.entityId, msg.fuel, msg.maxFuel, msg.missileCd,
                        (msg.flags & 1) != 0, (msg.flags & 2) != 0)));
        c.setPacketHandled(true);
    }
}
