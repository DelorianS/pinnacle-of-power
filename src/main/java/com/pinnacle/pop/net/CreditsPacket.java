package com.pinnacle.pop.net;

import com.pinnacle.pop.client.SpaceClient;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: current credit balance. */
public record CreditsPacket(int balance) {
    public static void encode(CreditsPacket m, FriendlyByteBuf b) { b.writeVarInt(m.balance); }
    public static CreditsPacket decode(FriendlyByteBuf b) { return new CreditsPacket(b.readVarInt()); }
    public static void handle(CreditsPacket m, Supplier<NetworkEvent.Context> s) {
        var ctx = s.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SpaceClient.balance(m.balance)));
        ctx.setPacketHandled(true);
    }
}
