package com.pinnacle.pop.net;

import com.pinnacle.pop.combat.BladeGuard;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Signed, quantized hand offsets. Timing and guard strength are never client inputs. */
public record GuardInput(boolean raised, boolean manual, int x, int y, int roll) {
    public static final GuardInput DOWN = new GuardInput(false,false,0,0,0);

    static void encode(GuardInput pose, FriendlyByteBuf out) {
        out.writeBoolean(pose.raised).writeBoolean(pose.manual)
                .writeByte(pose.x).writeByte(pose.y).writeByte(pose.roll);
    }

    static GuardInput decode(FriendlyByteBuf in) {
        return new GuardInput(in.readBoolean(), in.readBoolean(), in.readByte(), in.readByte(), in.readByte());
    }

    static void handle(GuardInput pose, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var player = ctx.getSender();
            if (player != null) BladeGuard.input(player, pose);
        });
        ctx.setPacketHandled(true);
    }
}
