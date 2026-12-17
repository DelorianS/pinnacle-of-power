package com.pinnacle.pop.net;

import com.pinnacle.pop.mmo.GalacticFaction;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.mmo.GalacticSpecies;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client <-> Server packets for the holographic Galactic Standing & Species Registry console. */
public record StandingPacket(Action action, String arg) {
    public enum Action { OPEN, PLEDGE, SET_SPECIES }

    public static void encode(StandingPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.action);
        buf.writeUtf(msg.arg == null ? "" : msg.arg, 32);
    }

    public static StandingPacket decode(FriendlyByteBuf buf) {
        return new StandingPacket(buf.readEnum(Action.class), buf.readUtf(32));
    }

    public static void handle(StandingPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer p = ctx.get().getSender();
            if (p == null || !p.isAlive() || p.isSpectator()) return;
            switch (msg.action) {
                case OPEN -> GalacticProfile.sync(p, true);
                case PLEDGE -> {
                    GalacticFaction faction = GalacticFaction.byId(msg.arg);
                    if (faction != null) GalacticProfile.pledge(p, faction, false);
                }
                case SET_SPECIES -> {
                    GalacticSpecies sp = GalacticSpecies.byId(msg.arg);
                    if (sp != null) GalacticProfile.selectSpecies(p, sp, false);
                }
            }
        });
        ctx.get().setPacketHandled(true);
    }

    public record View(GalacticProfile.Snapshot snapshot, boolean openScreen) {
        public static void encode(View msg, FriendlyByteBuf buf) {
            msg.snapshot.encode(buf);
            buf.writeBoolean(msg.openScreen);
        }

        public static View decode(FriendlyByteBuf buf) {
            return new View(GalacticProfile.Snapshot.decode(buf), buf.readBoolean());
        }

        public static void handle(View msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.pinnacle.pop.client.StandingClient.receive(msg.snapshot, msg.openScreen)));
            ctx.get().setPacketHandled(true);
        }
    }
}
