package com.pinnacle.pop.net;

import com.pinnacle.pop.helmet.CustomHelmetItem;
import com.pinnacle.pop.helmet.HelmetDesign;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Syncs a player's sculpted 3D helmet design onto the target worn or held Forged Helmet. */
public record HelmetDesignPacket(Target target, int hotbarSlot, HelmetDesign design) {
    public enum Target { HEAD, MAIN_HAND, OFF_HAND }

    public static void encode(HelmetDesignPacket packet, FriendlyByteBuf buf) {
        buf.writeEnum(packet.target).writeByte(packet.hotbarSlot);
        packet.design.write(buf);
    }

    public static HelmetDesignPacket decode(FriendlyByteBuf buf) {
        return new HelmetDesignPacket(buf.readEnum(Target.class), buf.readByte(), HelmetDesign.decode(buf));
    }

    public static void handle(HelmetDesignPacket packet, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> applyToPlayer(ctx.getSender(), packet));
        ctx.setPacketHandled(true);
    }

    /** Applies the validated design onto the server player's corresponding helmet stack. */
    public static boolean applyToPlayer(net.minecraft.server.level.ServerPlayer player, HelmetDesignPacket packet) {
        if (player == null || !player.isAlive() || player.isSpectator()) return false;
        ItemStack stack = switch (packet.target) {
            case HEAD -> player.getItemBySlot(EquipmentSlot.HEAD);
            case MAIN_HAND -> player.getInventory().selected == packet.hotbarSlot
                    ? player.getMainHandItem() : ItemStack.EMPTY;
            case OFF_HAND -> player.getOffhandItem();
        };
        if (!(stack.getItem() instanceof CustomHelmetItem)) return false;
        packet.design.apply(stack);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        return true;
    }
}
