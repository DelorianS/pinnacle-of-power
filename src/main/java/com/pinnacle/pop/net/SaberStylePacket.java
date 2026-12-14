package com.pinnacle.pop.net;

import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberStyle;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record SaberStylePacket(InteractionHand hand, int slot, int design, int previous, int next, SaberForm from, SaberForm to) {
    static void encode(SaberStylePacket packet, FriendlyByteBuf buf) {
        buf.writeEnum(packet.hand).writeByte(packet.slot).writeByte(packet.design)
                .writeShort(packet.previous).writeShort(packet.next);
        buf.writeEnum(packet.from).writeEnum(packet.to);
    }

    static SaberStylePacket decode(FriendlyByteBuf buf) {
        return new SaberStylePacket(buf.readEnum(InteractionHand.class), buf.readByte(), buf.readByte(),
                buf.readUnsignedShort(), buf.readUnsignedShort(), buf.readEnum(SaberForm.class), buf.readEnum(SaberForm.class));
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
            if (saber.form != packet.from) return;
            var updated = packet.to.equip(held);
            SaberStyle.decode(packet.next).apply(updated);
            if (updated != held) player.setItemInHand(packet.hand, updated);
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        });
        ctx.setPacketHandled(true);
    }
}
