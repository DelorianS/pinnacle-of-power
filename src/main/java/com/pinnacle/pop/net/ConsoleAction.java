package com.pinnacle.pop.net;

import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.space.Exchange;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: a ship console or exchange request. The server checks every rule. */
public record ConsoleAction(Kind kind, ResourceLocation target, int amount) {
    public enum Kind { MAP, EXCHANGE, LAUNCH, SELL, BUY, WITHDRAW, BOARD, CHART, JUMP }

    public ConsoleAction(Kind kind) { this(kind, Galaxy.HOME, 0); }

    public static void encode(ConsoleAction m, FriendlyByteBuf b) {
        b.writeEnum(m.kind); b.writeResourceLocation(m.target); b.writeVarInt(m.amount);
    }
    public static ConsoleAction decode(FriendlyByteBuf b) {
        return new ConsoleAction(b.readEnum(Kind.class), b.readResourceLocation(), b.readVarInt());
    }

    public static void handle(ConsoleAction m, Supplier<NetworkEvent.Context> s) {
        var ctx = s.get();
        ctx.enqueueWork(() -> {
            var p = ctx.getSender();
            if (p == null || !p.isAlive() || p.isSpectator() || com.pinnacle.pop.law.Police.detained(p)) return;
            switch (m.kind) {
                case CHART -> com.pinnacle.pop.fleet.FleetCommand.chart(p);
                case JUMP -> com.pinnacle.pop.fleet.FleetCommand.jump(p,m.target);
                case BOARD -> com.pinnacle.pop.fleet.FleetCommand.board(p);
                case MAP -> ConsolePacket.send(p, ConsolePacket.Page.MAP, p.getVehicle() instanceof Starship);
                case EXCHANGE -> ConsolePacket.send(p, ConsolePacket.Page.EXCHANGE, Exchange.canUse(p));
                case SELL -> Exchange.sell(p, m.target, m.amount);
                case BUY -> Exchange.buy(p, m.target, m.amount);
                case WITHDRAW -> Exchange.withdraw(p, m.amount);
                case LAUNCH -> {
                    if (!(p.getVehicle() instanceof Starship ship)) return;
                    var refused = ship.plot(p, m.target);
                    if (refused != null) p.displayClientMessage(refused.copy().withStyle(ChatFormatting.RED), true);
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}
