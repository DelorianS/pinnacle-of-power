package com.pinnacle.pop.item;

import com.pinnacle.pop.entity.ReturningSaber;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;

/** Only visible cosmetics cross the network. Never send inventory stacks or slot indices. */
public record SaberBelt(Hilt first, Hilt second) {
    public static final SaberBelt EMPTY = new SaberBelt(null, null);
    public record Hilt(Design design, boolean meridian, SaberStyle style) {
        void write(FriendlyByteBuf buf) {
            buf.writeEnum(design); buf.writeBoolean(meridian); buf.writeVarInt(style.packed());
            style.fine().write(buf);
        }

        static Hilt read(FriendlyByteBuf buf) {
            return new Hilt(buf.readEnum(Design.class), buf.readBoolean(),
                    SaberStyle.decode(buf.readVarInt()).withFine(SaberTuning.decode(buf)));
        }
    }

    public static SaberBelt of(Player player) {
        var inventory = player.getInventory();
        Hilt first = null;
        boolean reserveFirst = false;
        // Main inventory starts with the hotbar and excludes the offhand.
        for (int i = 0; i < inventory.items.size(); i++) {
            var stack = inventory.items.get(i);
            if (!(stack.getItem() instanceof SaberItem saber)) continue;
            // Drawing the first of a pair must not teleport its partner across the waist.
            if (i == inventory.selected || ReturningSaber.away(stack)) {
                if (first == null) reserveFirst = true;
                continue;
            }
            var hilt = new Hilt(saber.design, saber.form == SaberForm.MERIDIAN, SaberStyle.read(stack));
            if (first != null) return reserveFirst ? new SaberBelt(hilt, first) : new SaberBelt(first, hilt);
            first = hilt;
        }
        if (first == null) return EMPTY;
        return reserveFirst ? new SaberBelt(null, first) : new SaberBelt(first, null);
    }

    public boolean empty() { return first == null && second == null; }

    public void write(FriendlyByteBuf buf) {
        if (empty()) return;
        buf.writeByte((first != null ? 1 : 0) | (second != null ? 2 : 0));
        if (first != null) first.write(buf);
        if (second != null) second.write(buf);
    }

    public static SaberBelt read(FriendlyByteBuf buf) {
        if (!buf.isReadable()) return EMPTY;
        int mask = buf.readUnsignedByte();
        return new SaberBelt((mask & 1) != 0 ? Hilt.read(buf) : null, (mask & 2) != 0 ? Hilt.read(buf) : null);
    }
}
