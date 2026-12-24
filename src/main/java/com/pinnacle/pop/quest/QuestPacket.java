package com.pinnacle.pop.quest;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

/** Client request from the quest menu. A null quest means none, such as when navigation is cancelled. */
public record QuestPacket(Action action, Quest quest) {
    public enum Action { OPEN, TRACK, CLAIM }

    public static void register(SimpleChannel ch, int request, int view) {
        ch.registerMessage(request, QuestPacket.class, QuestPacket::encode, QuestPacket::decode, QuestPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        ch.registerMessage(view, View.class, View::encode, View::decode, View::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static void write(FriendlyByteBuf b, Quest q) { b.writeVarInt(q == null ? 0 : q.ordinal() + 1); }

    private static Quest read(FriendlyByteBuf b) {
        int i = b.readVarInt() - 1;
        return i < 0 || i >= Quest.values().length ? null : Quest.values()[i];
    }

    public static void encode(QuestPacket m, FriendlyByteBuf b) { b.writeEnum(m.action); write(b, m.quest); }
    public static QuestPacket decode(FriendlyByteBuf b) { return new QuestPacket(b.readEnum(Action.class), read(b)); }

    public static void handle(QuestPacket m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer p = ctx.get().getSender();
            if (p == null || !p.isAlive() || p.isSpectator()) return;
            switch (m.action) {
                case OPEN -> Quests.open(p);
                case TRACK -> Quests.track(p, m.quest);
                case CLAIM -> { if (m.quest != null) Quests.claim(p, m.quest); }
            }
        });
        ctx.get().setPacketHandled(true);
    }

    /** One player's journal, indexed by quest ordinal. */
    public record View(Quests.Status[] status, int[] progress, Quest tracked, boolean open, QuestGuide guide, boolean gear, boolean wishes) {
        public Quests.Status status(Quest q) { return status[q.ordinal()]; }
        public int progress(Quest q) { return progress[q.ordinal()]; }

        public boolean claimable() {
            for (var s : status) if (s == Quests.Status.READY) return true;
            return false;
        }

        public static void encode(View m, FriendlyByteBuf b) {
            for (int i = 0; i < m.status.length; i++) {
                b.writeEnum(m.status[i]);
                b.writeVarInt(m.progress[i]);
            }
            write(b, m.tracked);
            b.writeBoolean(m.open);
            m.guide.write(b);
            b.writeBoolean(m.gear);
            b.writeBoolean(m.wishes);
        }

        public static View decode(FriendlyByteBuf b) {
            int n = Quest.values().length;
            var status = new Quests.Status[n];
            var progress = new int[n];
            for (int i = 0; i < n; i++) {
                status[i] = b.readEnum(Quests.Status.class);
                progress[i] = b.readVarInt();
            }
            return new View(status, progress, read(b), b.readBoolean(), QuestGuide.decode(b),b.readBoolean(),b.readBoolean());
        }

        public static void handle(View m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.pinnacle.pop.client.QuestClient.receive(m)));
            ctx.get().setPacketHandled(true);
        }
    }
}
