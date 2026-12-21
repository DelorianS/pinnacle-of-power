package com.pinnacle.pop.net;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

/** Sent only to the walker, immediately before the vanilla dimension change. */
public record RampTransit(ResourceLocation destination, BlockPos threshold, BlockPos pier, boolean providence) {
    static void register(SimpleChannel channel,int id) {
        channel.registerMessage(id,RampTransit.class,
                (msg,b)->b.writeResourceLocation(msg.destination).writeBlockPos(msg.threshold).writeBlockPos(msg.pier).writeBoolean(msg.providence),
                b->new RampTransit(b.readResourceLocation(),b.readBlockPos(),b.readBlockPos(),b.readBoolean()),
                (msg,ctx)->{
                    var c=ctx.get();
                    c.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            ()->()->com.pinnacle.pop.client.RampView.begin(msg)));
                    c.setPacketHandled(true);
                },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
