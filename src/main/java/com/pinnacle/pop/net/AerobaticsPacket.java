package com.pinnacle.pop.net;

import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.space.Aerobatics;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** A button press only. The ship owns eligibility, timing and recovery. */
public record AerobaticsPacket(int entity, Aerobatics move) {
    static void encode(AerobaticsPacket m, FriendlyByteBuf buf) { buf.writeVarInt(m.entity).writeEnum(m.move); }
    static AerobaticsPacket decode(FriendlyByteBuf buf) { return new AerobaticsPacket(buf.readVarInt(), buf.readEnum(Aerobatics.class)); }

    static void handle(AerobaticsPacket m, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var p = ctx.getSender();
            if (p != null && p.isAlive() && !p.isSpectator() && p.getVehicle() instanceof Starship ship
                    && ship.getId() == m.entity && ship.getControllingPassenger() == p) ship.startManeuver(m.move);
        });
        ctx.setPacketHandled(true);
    }
}
