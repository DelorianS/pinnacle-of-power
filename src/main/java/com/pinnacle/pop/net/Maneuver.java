package com.pinnacle.pop.net;

import com.pinnacle.pop.combat.Momentum;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public enum Maneuver {
    KICK, RIFT, LOCK, CANCEL_SLING, TOGGLE;

    static void encode(Maneuver action, FriendlyByteBuf buf) { buf.writeEnum(action); }
    static Maneuver decode(FriendlyByteBuf buf) { return buf.readEnum(Maneuver.class); }

    static void handle(Maneuver action, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var player = ctx.getSender();
            if (player != null && player.isAlive() && !player.isSpectator()) {
                if (action == TOGGLE) com.pinnacle.pop.item.SaberItem.toggle(player);
                else if (action == CANCEL_SLING) com.pinnacle.pop.power.Powers.FORCE_SLING.cancel(player);
                else if (player.isPassenger()) return;
                else if (action == KICK) Momentum.kick(player);
                else if (action == RIFT) Momentum.release(player);
                else if (com.pinnacle.pop.compat.Compat.epicFight()) com.pinnacle.pop.compat.SaberClash.press(player);
            }
        });
        ctx.setPacketHandled(true);
    }
}
