package com.pinnacle.pop.net;

import com.pinnacle.pop.client.fx.PowerFx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Generic "play this effect" message. Gameplay stays on the server; visuals are built on the client. */
public class FxPacket {
    public final int kind;
    public final double[] data;

    public FxPacket(int kind, double... data) { this.kind = kind; this.data = data; }

    public static void encode(FxPacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.kind);
        b.writeVarInt(m.data.length);
        for (double d : m.data) b.writeDouble(d);
    }

    public static FxPacket decode(FriendlyByteBuf b) {
        int kind = b.readVarInt();
        int n = Math.min(b.readVarInt(), 64);
        double[] d = new double[n];
        for (int i = 0; i < n; i++) d[i] = b.readDouble();
        return new FxPacket(kind, d);
    }

    public static void handle(FxPacket m, Supplier<NetworkEvent.Context> s) {
        var ctx = s.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PowerFx.handle(m.kind, m.data)));
        ctx.setPacketHandled(true);
    }
}
