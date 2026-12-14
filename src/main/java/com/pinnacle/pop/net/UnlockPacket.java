package com.pinnacle.pop.net;

import com.pinnacle.pop.power.SkillTree;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: spend skill points on the power at this index. The server checks every rule. */
public class UnlockPacket {
    public final int index, expectedRank;

    public UnlockPacket(int index) { this(index, 0); }
    public UnlockPacket(int index, int expectedRank) { this.index = index; this.expectedRank = expectedRank; }

    public static void encode(UnlockPacket m, FriendlyByteBuf b) { b.writeVarInt(m.index); b.writeVarInt(m.expectedRank); }
    public static UnlockPacket decode(FriendlyByteBuf b) { return new UnlockPacket(b.readVarInt(), b.readVarInt()); }

    public static void handle(UnlockPacket m, Supplier<NetworkEvent.Context> s) {
        var ctx = s.get();
        ctx.enqueueWork(() -> {
            var player = ctx.getSender();
            if (player == null) return;
            if (m.expectedRank == 0) SkillTree.requestUnlock(player, m.index);
            else SkillTree.upgrade(player, m.index, m.expectedRank);
        });
        ctx.setPacketHandled(true);
    }
}
