package com.pinnacle.pop.net;

import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record SaberStylePacket(InteractionHand hand, int slot, int design, int previous, int next) {
    static void encode(SaberStylePacket packet, FriendlyByteBuf buf) {
        buf.writeEnum(packet.hand).writeByte(packet.slot).writeByte(packet.design)
                .writeShort(packet.previous).writeShort(packet.next);
    }

    static SaberStylePacket decode(FriendlyByteBuf buf) {
        return new SaberStylePacket(buf.readEnum(InteractionHand.class), buf.readByte(), buf.readByte(),
                buf.readUnsignedShort(), buf.readUnsignedShort());
    }

    static void handle(SaberStylePacket packet, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var player = ctx.getSender();
            if (player == null || !player.isAlive() || player.isSpectator() || !SaberStyle.valid(packet.next)
                    || player.getInventory().selected != packet.slot) return;
            var held = player.getItemInHand(packet.hand);
            if (!(held.getItem() instanceof SaberItem saber) || saber.design.ordinal() != packet.design
                    || SaberStyle.read(held).packed() != packet.previous) return;
            SaberStyle.decode(packet.next).apply(held);
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        });
        ctx.setPacketHandled(true);
    }
}
