package com.pinnacle.pop.net;

import com.pinnacle.pop.client.SpaceClient;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Exchange;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.List;
import java.util.function.Supplier;

/** Server -> client: everything the galaxy map or the exchange shows. Opens the page when asked to. */
public record ConsolePacket(Page page, int balance, List<Galaxy.Entry> worlds, List<Exchange.Offer> offers) {
    public enum Page { MAP, EXCHANGE, CARRIER }

    public static void send(ServerPlayer p, Page page, boolean allowed) {
        if (!allowed) return;
        Network.CH.send(PacketDistributor.PLAYER.with(() -> p), new ConsolePacket(page, Credits.get(p),
                page == Page.MAP ? Galaxy.chartFor(p) : List.of(), page == Page.EXCHANGE ? Exchange.offers(p) : List.of()));
    }

    public static void encode(ConsolePacket m, FriendlyByteBuf b) {
        b.writeEnum(m.page);
        b.writeVarInt(m.balance);
        b.writeCollection(m.worlds, (buf, w) -> w.encode(buf));
        b.writeCollection(m.offers, (buf, o) -> o.encode(buf));
    }

    public static ConsolePacket decode(FriendlyByteBuf b) {
        return new ConsolePacket(b.readEnum(Page.class), b.readVarInt(), b.readList(Galaxy.Entry::decode), b.readList(Exchange.Offer::decode));
    }

    public static void handle(ConsolePacket m, Supplier<NetworkEvent.Context> s) {
        var ctx = s.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SpaceClient.open(m)));
        ctx.setPacketHandled(true);
    }
}
