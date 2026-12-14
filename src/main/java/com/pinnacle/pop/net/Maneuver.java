package com.pinnacle.pop.net;

import com.pinnacle.pop.combat.Momentum;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public enum Maneuver {
    KICK, RIFT;

    static void encode(Maneuver action, FriendlyByteBuf buf) { buf.writeEnum(action); }
    static Maneuver decode(FriendlyByteBuf buf) { return buf.readEnum(Maneuver.class); }

    static void handle(Maneuver action, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var player = ctx.getSender();
            if (player != null && player.isAlive() && !player.isSpectator() && !player.isPassenger()) {
                if (action == KICK) Momentum.kick(player);
                else Momentum.release(player);
            }
        });
        ctx.setPacketHandled(true);
    }
}
