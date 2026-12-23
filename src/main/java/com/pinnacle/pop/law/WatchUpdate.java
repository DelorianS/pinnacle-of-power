package com.pinnacle.pop.law;

import com.pinnacle.pop.net.Network;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

/** Private status for the suspect only. The server never accepts a wanted level from a client. */
public record WatchUpdate(Phase phase, int rank, int stun, int seconds, boolean identified, boolean capital) {
    public enum Phase { CLEAR, SEARCH, PURSUIT, HIDDEN, HELD }

    /** Field restraints send rank zero. A cell block keeps the sentencing rank on the same wire format. */
    public boolean inPrison() { return phase==Phase.HELD && rank>0; }

    // Inmates have no stun meter. Its high bit marks lockdown, leaving the sentence timer independent.
    private static final int LOCKDOWN=0x80;

    static int alert(int seconds,boolean lockdown) {
        if (seconds<=0) return 0;
        return lockdown ? LOCKDOWN | Math.min(127,seconds) : Math.min(20,seconds);
    }

    public int alertSeconds() { return inPrison() ? stun & 0x7F : 0; }
    public boolean lockdown() { return inPrison() && (stun & LOCKDOWN)!=0; }

    static void show(ServerPlayer p, Phase phase, int rank, int stun, int seconds, boolean identified) {
        if (p.connection!=null) Network.CH.send(PacketDistributor.PLAYER.with(()->p),
                new WatchUpdate(phase,rank,stun,seconds,identified,Police.capital(p.level())));
    }

    public static void clear(ServerPlayer player) { show(player,Phase.CLEAR,0,0,0,false); }

    void encode(FriendlyByteBuf b) {
        b.writeEnum(phase);
        b.writeByte(rank).writeByte(stun).writeByte(seconds).writeBoolean(identified).writeBoolean(capital);
    }

    static WatchUpdate decode(FriendlyByteBuf b) {
        return new WatchUpdate(b.readEnum(Phase.class),b.readUnsignedByte(),b.readUnsignedByte(),
                b.readUnsignedByte(),b.readBoolean(),b.readBoolean());
    }

    public static void register(SimpleChannel channel,int index) {
        channel.registerMessage(index,WatchUpdate.class,WatchUpdate::encode,WatchUpdate::decode,(m,ctx)->{
            var context=ctx.get();
            context.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->
                    com.pinnacle.pop.client.WatchHud.accept(m)));
            context.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
