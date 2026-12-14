package com.pinnacle.pop.net;

import com.pinnacle.pop.power.PowerManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class ChannelPacket {
    public final boolean active;

    public ChannelPacket(boolean active) { this.active = active; }

    public static void encode(ChannelPacket m, FriendlyByteBuf b) { b.writeBoolean(m.active); }

    public static ChannelPacket decode(FriendlyByteBuf b) { return new ChannelPacket(b.readBoolean()); }

    public static void handle(ChannelPacket m, Supplier<NetworkEvent.Context> s) {
        var ctx = s.get();
        ctx.enqueueWork(() -> { if (ctx.getSender() != null) PowerManager.channel(ctx.getSender(), m.active); });
        ctx.setPacketHandled(true);
    }
}
