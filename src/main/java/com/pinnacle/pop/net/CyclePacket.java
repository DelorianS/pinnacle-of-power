package com.pinnacle.pop.net;

import com.pinnacle.pop.power.PowerManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class CyclePacket {
    public final int dir;
    public CyclePacket(int dir) { this.dir = dir; }
    public static void encode(CyclePacket m, FriendlyByteBuf b) { b.writeVarInt(m.dir); }
    public static CyclePacket decode(FriendlyByteBuf b) { return new CyclePacket(b.readVarInt()); }
    public static void handle(CyclePacket m, Supplier<NetworkEvent.Context> s) {
        var ctx = s.get();
        // Clamp so a modified client can't send nonsense.
        ctx.enqueueWork(() -> { if (ctx.getSender() != null) PowerManager.cycle(ctx.getSender(), Integer.signum(m.dir)); });
        ctx.setPacketHandled(true);
    }
}
