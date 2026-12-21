package com.pinnacle.pop.net;

import com.pinnacle.pop.entity.Starship;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import org.joml.Quaternionf;

import java.util.function.Supplier;

/** The vanilla vehicle packet still carries position. Only the pilot can publish a manual attitude. */
public record AttitudePacket(int entity, Quaternionf rotation) {
    static void encode(AttitudePacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.entity);
        buf.writeNullable(m.rotation, FriendlyByteBuf::writeQuaternion);
    }

    static AttitudePacket decode(FriendlyByteBuf buf) {
        return new AttitudePacket(buf.readVarInt(), buf.readNullable(FriendlyByteBuf::readQuaternion));
    }

    static void handle(AttitudePacket m, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var pilot = ctx.getSender();
            if (pilot != null && pilot.isAlive() && !pilot.isSpectator() && pilot.getVehicle() instanceof Starship ship
                    && ship.getId() == m.entity && ship.getControllingPassenger() == pilot) ship.setAttitude(m.rotation);
        });
        ctx.setPacketHandled(true);
    }
}
