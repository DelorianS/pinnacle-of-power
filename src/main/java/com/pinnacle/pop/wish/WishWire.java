package com.pinnacle.pop.wish;

import com.pinnacle.pop.client.fx.WishScene;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.UUID;

/** The only request from a player is a choice on a single server-issued invitation. */
public final class WishWire {
    public record Choice(long ticket,Prism.Kind kind) {}
    public record Open(long ticket) {}
    public record Reveal(UUID owner,long start,Vec3 origin,ItemStack reward) {}
    public record Wardrobe(UUID owner,ItemStack mask,ItemStack sabers,ItemStack droid) {}

    public static void register(SimpleChannel channel,int id) {
        var toClient=Optional.of(NetworkDirection.PLAY_TO_CLIENT);
        channel.registerMessage(id++,Choice.class,
                (m,b)->{ b.writeLong(m.ticket); b.writeEnum(m.kind); },b->new Choice(b.readLong(),b.readEnum(Prism.Kind.class)),
                (m,s)->{
                    var ctx=s.get();
                    ctx.enqueueWork(()->{ if(ctx.getSender()!=null) Wishes.confirm(ctx.getSender(),m); });
                    ctx.setPacketHandled(true);
                },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(id++,Open.class,(m,b)->b.writeLong(m.ticket),b->new Open(b.readLong()),
                (m,s)->{
                    var ctx=s.get();
                    ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->WishScene.open(m.ticket)));
                    ctx.setPacketHandled(true);
                },toClient);
        channel.registerMessage(id++,Reveal.class,WishWire::write,WishWire::read,
                (m,s)->{
                    var ctx=s.get();
                    ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->WishScene.start(m)));
                    ctx.setPacketHandled(true);
                },toClient);
        channel.registerMessage(id,Wardrobe.class,
                (m,b)->b.writeUUID(m.owner).writeItem(m.mask).writeItem(m.sabers).writeItem(m.droid),
                b->new Wardrobe(b.readUUID(),b.readItem(),b.readItem(),b.readItem()),
                (m,s)->{
                    var ctx=s.get();
                    ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->WishScene.dress(m)));
                    ctx.setPacketHandled(true);
                },toClient);
    }
    static void write(Reveal m,FriendlyByteBuf b) {
        b.writeUUID(m.owner).writeLong(m.start);
        b.writeDouble(m.origin.x).writeDouble(m.origin.y).writeDouble(m.origin.z);
        b.writeItem(m.reward);
    }
    static Reveal read(FriendlyByteBuf b) {
        return new Reveal(b.readUUID(),b.readLong(),new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readItem());
    }
}
