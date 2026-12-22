package com.pinnacle.pop.campaigns;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.client.CampaignScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;
import static com.pinnacle.pop.campaigns.Briefing.*;

/** Read-only snapshots. Every action goes through the same server command as the chat shortcut. */
public final class WarTable {
    private static final net.minecraftforge.network.simple.SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"campaigns"),()->"2","2"::equals,"2"::equals);
    public enum Mode { BRIEF, JOIN, ACTIVE }
    public record Menu(Mode mode, Contract contract, int wins, int best, long seed, Side side, Tier tier, String info) {
        void write(FriendlyByteBuf b) {
            b.writeEnum(mode); b.writeEnum(contract); b.writeVarInt(wins).writeByte(best).writeLong(seed);
            b.writeEnum(side); b.writeEnum(tier); b.writeUtf(info);
        }
        static Menu read(FriendlyByteBuf b) {
            return new Menu(b.readEnum(Mode.class),b.readEnum(Contract.class),b.readVarInt(),b.readUnsignedByte(),
                    b.readLong(),b.readEnum(Side.class),b.readEnum(Tier.class),b.readUtf());
        }
    }
    public record Mark(Order order, BlockPos at, int percent) {}
    public record Pulse(ResourceLocation world, Side side, int seconds, int secured, int kills, int squad,
                        boolean intel, int contribution, List<Mark> marks, List<BlockPos> danger) {
        void write(FriendlyByteBuf b) {
            b.writeResourceLocation(world); b.writeEnum(side);
            b.writeVarInt(seconds).writeByte(secured); b.writeVarInt(kills).writeByte(squad).writeBoolean(intel).writeByte(contribution);
            b.writeCollection(marks,(buf,m)->{
                buf.writeEnum(m.order); buf.writeBlockPos(m.at); buf.writeByte(m.percent);
            });
            b.writeCollection(danger,FriendlyByteBuf::writeBlockPos);
        }
        static Pulse read(FriendlyByteBuf b) {
            return new Pulse(b.readResourceLocation(),b.readEnum(Side.class),b.readVarInt(),b.readUnsignedByte(),
                    b.readVarInt(),b.readUnsignedByte(),b.readBoolean(),b.readUnsignedByte(),b.readList(buf->new Mark(buf.readEnum(Order.class),
                    buf.readBlockPos(),buf.readUnsignedByte())),b.readList(FriendlyByteBuf::readBlockPos));
        }
    }

    static void send(ServerPlayer p,Object snapshot) {
        if (p.connection!=null) CHANNEL.send(PacketDistributor.PLAYER.with(()->p),snapshot);
    }

    public static void register() {
        CHANNEL.registerMessage(0,Menu.class,Menu::write,Menu::read,(m,c)->{
            var ctx=c.get();
            ctx.enqueueWork(()-> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()-> CampaignScreen.open(m)));
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(1,Pulse.class,Pulse::write,Pulse::read,(m,c)->{
            var ctx=c.get();
            ctx.enqueueWork(()-> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()-> CampaignScreen.receive(m)));
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
