package com.pinnacle.pop.net;

import com.pinnacle.pop.jetpack.JetpackFlight;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client-to-server jetpack control packet (thrust, hover toggle/hold, dorsal missile trigger). */
public record JetpackPacket(byte flags) {
    public static final byte FLAG_THRUST = 1;
    public static final byte FLAG_HOVER = 2;
    public static final byte FLAG_MISSILE = 4;

    public static void encode(JetpackPacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.flags);
    }

    public static JetpackPacket decode(FriendlyByteBuf buf) {
        return new JetpackPacket(buf.readByte());
    }

    public static void handle(JetpackPacket msg, Supplier<NetworkEvent.Context> ctx) {
        var c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer sp = c.getSender();
            if (sp != null && !com.pinnacle.pop.law.Police.detained(sp)) {
                JetpackFlight.applyInput(
                        sp,
                        (msg.flags & FLAG_THRUST) != 0,
                        (msg.flags & FLAG_HOVER) != 0,
                        (msg.flags & FLAG_MISSILE) != 0
                );
            }
        });
        c.setPacketHandled(true);
    }
}
