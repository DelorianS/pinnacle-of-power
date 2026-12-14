package com.pinnacle.pop.net;

import com.pinnacle.pop.power.SkillTree;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: spend skill points on the power at this index. The server checks every rule. */
public class UnlockPacket {
    public final int index;

    public UnlockPacket(int index) { this.index = index; }

    public static void encode(UnlockPacket m, FriendlyByteBuf b) { b.writeVarInt(m.index); }
    public static UnlockPacket decode(FriendlyByteBuf b) { return new UnlockPacket(b.readVarInt()); }

    public static void handle(UnlockPacket m, Supplier<NetworkEvent.Context> s) {
        var ctx = s.get();
        ctx.enqueueWork(() -> { if (ctx.getSender() != null) SkillTree.requestUnlock(ctx.getSender(), m.index); });
        ctx.setPacketHandled(true);
    }
}
