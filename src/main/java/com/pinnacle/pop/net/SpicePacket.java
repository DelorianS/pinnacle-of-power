package com.pinnacle.pop.net;

import com.pinnacle.pop.client.SpiceScreen;
import com.pinnacle.pop.smuggling.Smuggling;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** The client chooses a button. The server owns prices, time, location, cargo and the inspection roll. */
public record SpicePacket(Action action, int index, long stamp) {
    public static final int FALCON_COST = 3200, SPOOF_COST = 100;
    // Positive values are the target's opening tick. Zero keeps old in-progress inspections passive.
    public static final int SCAN_TICKS=100, PULSE_WIDTH=22, HIT=-1, MISSED=-2;
    public enum Action { OPEN, REFRESH, ACCEPT, PACK, DELIVER, ABANDON, SPOOF, BRIBE, BUY_FALCON, PULSE }
    public enum Place { REMOTE, BROKER, CUSTOMS }
    public enum Stash { LOOSE, BOTANICAL, DROID, FALCON }

    public record Offer(String name, int units, int credits, int seconds, int slots) {
        private void write(FriendlyByteBuf b) {
            b.writeUtf(name,64);
            b.writeVarInt(units).writeVarInt(credits).writeVarInt(seconds).writeVarInt(slots);
        }
        private static Offer read(FriendlyByteBuf b) {
            return new Offer(b.readUtf(64),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt());
        }
    }

    static void encode(SpicePacket m, FriendlyByteBuf b) {
        b.writeEnum(m.action);
        b.writeVarInt(m.index).writeLong(m.stamp);
    }

    static SpicePacket decode(FriendlyByteBuf b) {
        return new SpicePacket(b.readEnum(Action.class),b.readVarInt(),b.readLong());
    }

    static void handle(SpicePacket m, Supplier<NetworkEvent.Context> supplier) {
        var ctx=supplier.get();
        ctx.enqueueWork(() -> {
            var p=ctx.getSender();
            if (p!=null && p.isAlive() && !p.isSpectator() && !com.pinnacle.pop.law.Police.detained(p)) {
                if (m.action==Action.OPEN) Smuggling.open(p);
                else Smuggling.request(p,m);
            }
        });
        ctx.setPacketHandled(true);
    }

    public record View(long stamp, Place place, boolean coruscant, String location, String broker, String customs,
                       int balance, int charges, int bribe, int spoofSeconds, int completed, int refresh,
                       List<Offer> offers, Offer job, boolean arrived, boolean falcon, List<Integer> risks,
                       Stash stash, int scanTicks, int pulse, String notice) {}

    /** Distinguish opening a terminal from an action reply arriving after Escape. */
    public record Reply(boolean open, View view) {
        public void send(ServerPlayer p) {
            Network.CH.send(PacketDistributor.PLAYER.with(() -> p),this);
        }

        public static void encode(Reply m,FriendlyByteBuf b) {
            var v=m.view;
            b.writeBoolean(m.open).writeLong(v.stamp);
            b.writeEnum(v.place);
            b.writeBoolean(v.coruscant);
            b.writeUtf(v.location,64).writeUtf(v.broker,64).writeUtf(v.customs,64);
            b.writeVarInt(v.balance).writeVarInt(v.charges).writeVarInt(v.bribe).writeVarInt(v.spoofSeconds);
            b.writeVarInt(v.completed).writeVarInt(v.refresh).writeByte(v.offers.size());
            for (var offer : v.offers) offer.write(b);
            b.writeBoolean(v.job!=null);
            if (v.job!=null) v.job.write(b);
            b.writeBoolean(v.arrived).writeBoolean(v.falcon);
            if (v.job!=null) for (var stash : Stash.values()) b.writeByte(v.risks.get(stash.ordinal()));
            b.writeEnum(v.stash);
            b.writeVarInt(v.scanTicks).writeByte(v.pulse);
            b.writeUtf(v.notice,256);
        }

        public static Reply decode(FriendlyByteBuf b) {
            boolean open=b.readBoolean();
            long stamp=b.readLong();
            Place place=b.readEnum(Place.class);
            boolean coruscant=b.readBoolean();
            String location=b.readUtf(64), broker=b.readUtf(64), customs=b.readUtf(64);
            int balance=b.readVarInt(), charges=b.readVarInt(), bribe=b.readVarInt(), spoof=b.readVarInt();
            int completed=b.readVarInt(), refresh=b.readVarInt(), size=b.readUnsignedByte();
            if (size>3) throw new IllegalArgumentException("Too many freight offers");
            var offers=new ArrayList<Offer>(size);
            for (int i=0;i<size;i++) offers.add(Offer.read(b));
            Offer job=b.readBoolean() ? Offer.read(b) : null;
            boolean arrived=b.readBoolean(), falcon=b.readBoolean();
            var risks=new ArrayList<Integer>(4);
            if (job!=null) for (var ignored : Stash.values()) risks.add((int)b.readUnsignedByte());
            return new Reply(open,new View(stamp,place,coruscant,location,broker,customs,balance,charges,bribe,spoof,
                    completed,refresh,List.copyOf(offers),job,arrived,falcon,List.copyOf(risks),b.readEnum(Stash.class),b.readVarInt(),b.readByte(),b.readUtf(256)));
        }

        static void handle(Reply m,Supplier<NetworkEvent.Context> supplier) {
            var ctx=supplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
                SpiceScreen.scan(m.view);
                if (m.open) SpiceScreen.open(m.view);
                else SpiceScreen.update(m.view);
            }));
            ctx.setPacketHandled(true);
        }
    }
}
