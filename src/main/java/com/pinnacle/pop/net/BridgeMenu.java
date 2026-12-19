package com.pinnacle.pop.net;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Server snapshot for the captain's helm. Each action still uses its normal server checks. */
public record BridgeMenu(ResourceLocation planet, boolean landed, boolean strip, int ashore, List<UUID> aboard) {
    static void register(SimpleChannel channel,int id) {
        channel.registerMessage(id,BridgeMenu.class,(m,b)->{
            b.writeResourceLocation(m.planet).writeBoolean(m.landed).writeBoolean(m.strip);
            b.writeVarInt(m.ashore);
            b.writeCollection(m.aboard,(buf,uuid)->buf.writeUUID(uuid));
        },b->new BridgeMenu(b.readResourceLocation(),b.readBoolean(),b.readBoolean(),b.readVarInt(),
                b.readList(buf->buf.readUUID())),(msg,ctx)->{
            var c=ctx.get();
            c.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    ()->()->com.pinnacle.pop.client.BridgeControls.open(msg)));
            c.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
