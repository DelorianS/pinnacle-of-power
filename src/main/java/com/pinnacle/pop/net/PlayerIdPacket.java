package com.pinnacle.pop.net;

import com.pinnacle.pop.client.PlayerIdClient;
import com.pinnacle.pop.identity.PlayerIdentity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** Server -> client: snapshot of a player's holographic chain code identity. */
public record PlayerIdPacket(PlayerIdentity.Snapshot snapshot) {
    public static void send(ServerPlayer viewer, ServerPlayer subject) {
        Network.CH.send(PacketDistributor.PLAYER.with(() -> viewer),
                new PlayerIdPacket(PlayerIdentity.snapshot(subject,viewer!=subject)));
    }

    public static void encode(PlayerIdPacket m, FriendlyByteBuf b) { m.snapshot.encode(b); }
    public static PlayerIdPacket decode(FriendlyByteBuf b) { return new PlayerIdPacket(PlayerIdentity.Snapshot.decode(b)); }

    public static void handle(PlayerIdPacket m, Supplier<NetworkEvent.Context> s) {
        var ctx = s.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PlayerIdClient.open(m.snapshot)));
        ctx.setPacketHandled(true);
    }
}
