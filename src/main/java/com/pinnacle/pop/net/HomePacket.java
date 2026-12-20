package com.pinnacle.pop.net;

import com.pinnacle.pop.city.HomePlan;
import com.pinnacle.pop.city.Homes;
import com.pinnacle.pop.client.ApartmentScreen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.List;
import java.util.function.Supplier;

/** Server -> client: the apartment listings. {@code deal} is the outcome of the last purchase, or -1. */
public record HomePacket(int selected, int deal, int balance, int cheap, int luxury, int fund, boolean counter, List<Row> rows) {
    public record Row(String owner, boolean mine, boolean open, boolean guest) {}

    public static void send(ServerPlayer p, HomePacket m) { Network.CH.send(PacketDistributor.PLAYER.with(() -> p),m); }

    public static int discount(int list, int fund) { return Math.min(list/4,fund); }
    public int listPrice(HomePlan.Tier tier) { return tier == HomePlan.Tier.CHEAP ? cheap : luxury; }
    public int price(HomePlan.Tier tier) {
        int list = listPrice(tier);
        return list-discount(list,fund);
    }

    public static void encode(HomePacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.selected+1); b.writeVarInt(m.deal+1); b.writeVarInt(m.balance);
        b.writeVarInt(m.cheap); b.writeVarInt(m.luxury); b.writeVarInt(m.fund); b.writeBoolean(m.counter);
        b.writeCollection(m.rows,(buf,row) -> { buf.writeUtf(row.owner,64); buf.writeBoolean(row.mine); buf.writeBoolean(row.open); buf.writeBoolean(row.guest); });
    }

    public static HomePacket decode(FriendlyByteBuf b) {
        return new HomePacket(b.readVarInt()-1,b.readVarInt()-1,b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readBoolean(),
                b.readList(buf -> new Row(buf.readUtf(64),buf.readBoolean(),buf.readBoolean(),buf.readBoolean())));
    }

    public static void handle(HomePacket m, Supplier<NetworkEvent.Context> s) {
        var ctx = s.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ApartmentScreen.show(m)));
        ctx.setPacketHandled(true);
    }

    public enum Action { LIST, VISIT, BUY }
    public record Request(Action action, int unit, int price) {
        public static void encode(Request m, FriendlyByteBuf b) { b.writeEnum(m.action); b.writeVarInt(m.unit+1); b.writeVarInt(m.price); }
        public static Request decode(FriendlyByteBuf b) { return new Request(b.readEnum(Action.class),b.readVarInt()-1,b.readVarInt()); }
        public static void handle(Request m, Supplier<NetworkEvent.Context> s) {
            var ctx = s.get();
            ctx.enqueueWork(() -> {
                var p = ctx.getSender();
                if (p == null || !p.isAlive() || p.isSpectator() || com.pinnacle.pop.law.Police.detained(p)) return;
                switch (m.action) {
                    case LIST -> Homes.show(p,m.unit,null);
                    case BUY -> Homes.show(p,m.unit,Homes.buy(p,m.unit,m.price));
                    case VISIT -> {
                        var failure = Homes.visit(p,m.unit);
                        if (failure != null) p.displayClientMessage(Component.translatable("homes.pinnacleofpower.deal."
                                +failure.name().toLowerCase(java.util.Locale.ROOT)),true);
                    }
                }
            });
            ctx.setPacketHandled(true);
        }
    }
}
