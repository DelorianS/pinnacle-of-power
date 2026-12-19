package com.pinnacle.pop.net;

import com.pinnacle.pop.entity.Starship;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record BoostPacket(int entity, boolean held) {
    static void encode(BoostPacket m,FriendlyByteBuf b) { b.writeVarInt(m.entity).writeBoolean(m.held); }
    static BoostPacket decode(FriendlyByteBuf b) { return new BoostPacket(b.readVarInt(),b.readBoolean()); }
    static void handle(BoostPacket m, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var p = ctx.getSender();
            if (p != null && p.isAlive() && !p.isSpectator() && p.getVehicle() instanceof Starship ship
                    && ship.getId()==m.entity && ship.getControllingPassenger()==p) ship.requestBoost(m.held);
        });
        ctx.setPacketHandled(true);
    }
}
