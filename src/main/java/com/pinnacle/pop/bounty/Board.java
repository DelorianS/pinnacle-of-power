package com.pinnacle.pop.bounty;

import com.pinnacle.pop.net.Network;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

/** Read-only offer. Acceptance goes through the server's proximity and serial checks. */
public record Board(int contact,int serial,int wins,Contract capture,Contract kill,int livePay,int killPay) {
    static void open(ServerPlayer p,BountyActor agent) {
        var live=Bounties.offer(p,agent.palace(),false);
        var dead=Bounties.offer(p,agent.palace(),true);
        var l=Bounties.ledger(p);
        Network.CH.send(PacketDistributor.PLAYER.with(()->p),new Board(agent.getId(),l.getInt("serial"),
                l.getInt("wins"),live,dead,Bounties.reward(p,live),Bounties.reward(p,dead)));
    }

    void encode(FriendlyByteBuf b) {
        b.writeVarInt(contact).writeVarInt(serial).writeVarInt(wins);
        b.writeEnum(capture);
        b.writeEnum(kill);
        b.writeVarInt(livePay).writeVarInt(killPay);
    }

    static Board decode(FriendlyByteBuf b) {
        return new Board(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readEnum(Contract.class),
                b.readEnum(Contract.class),b.readVarInt(),b.readVarInt());
    }

    public static void register(SimpleChannel channel,int index) {
        channel.registerMessage(index,Board.class,Board::encode,Board::decode,(m,ctx)->{
            var context=ctx.get();
            context.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->
                    com.pinnacle.pop.client.BountyScreen.open(m)));
            context.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
