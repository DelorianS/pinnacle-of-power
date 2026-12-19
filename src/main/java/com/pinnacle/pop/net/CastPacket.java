package com.pinnacle.pop.net;

import com.pinnacle.pop.power.PowerManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class CastPacket {
    public static void encode(CastPacket m, FriendlyByteBuf b) {}
    public static CastPacket decode(FriendlyByteBuf b) { return new CastPacket(); }
    public static void handle(CastPacket m, Supplier<NetworkEvent.Context> s) {
        var ctx = s.get();
        ctx.enqueueWork(() -> { if (ctx.getSender() != null) PowerManager.cast(ctx.getSender()); });
        ctx.setPacketHandled(true);
    }
}
