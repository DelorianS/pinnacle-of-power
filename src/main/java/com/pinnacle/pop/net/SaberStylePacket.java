package com.pinnacle.pop.net;

import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberStyle;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record SaberStylePacket(InteractionHand hand, int slot, int design, SaberStyle previous, SaberStyle next, SaberForm from, SaberForm to) {
    static void encode(SaberStylePacket packet, FriendlyByteBuf buf) {
        buf.writeEnum(packet.hand).writeByte(packet.slot).writeByte(packet.design);
        buf.writeVarInt(packet.previous.packed());
        packet.previous.fine().write(buf);
        buf.writeVarInt(packet.next.packed());
        packet.next.fine().write(buf);
        buf.writeEnum(packet.from).writeEnum(packet.to);
    }

    private static SaberStyle readStyle(FriendlyByteBuf buf) {
        int packed = buf.readVarInt();
        if (!SaberStyle.valid(packed)) throw new io.netty.handler.codec.DecoderException("Invalid saber preset");
        return SaberStyle.decode(packed).withFine(com.pinnacle.pop.item.SaberTuning.decode(buf));
    }

    static SaberStylePacket decode(FriendlyByteBuf buf) {
        return new SaberStylePacket(buf.readEnum(InteractionHand.class), buf.readByte(), buf.readByte(),
                readStyle(buf), readStyle(buf), buf.readEnum(SaberForm.class), buf.readEnum(SaberForm.class));
    }

    static void handle(SaberStylePacket packet, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var player = ctx.getSender();
            if (player == null || !player.isAlive() || player.isSpectator()
                    || player.getInventory().selected != packet.slot) return;
            var held = player.getItemInHand(packet.hand);
            if (!(held.getItem() instanceof SaberItem saber) || saber.design.ordinal() != packet.design
                    || !SaberStyle.read(held).equals(packet.previous)) return;
            if (saber.form != packet.from || com.pinnacle.pop.entity.ReturningSaber.away(held)) return;
            var updated = packet.to.equip(held);
            packet.next.apply(updated);
            if (updated != held) player.setItemInHand(packet.hand, updated);
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        });
        ctx.setPacketHandled(true);
    }
}
