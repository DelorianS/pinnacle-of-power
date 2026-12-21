package com.pinnacle.pop.net;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

/** The server advances one clock for both the off-axis bridge glass and surface observers. */
public record Approach(ResourceLocation planet, BlockPos pier, BlockPos berth, int ticks, int phase, long daylight, boolean providence) {
    public static final int FLIGHT=200;
    public static final int DESCENT=0, MOORING=1, LANDED=2, RELEASE=3, CLIMB=4, END=5;

    public static void register(SimpleChannel ch,int id) {
        ch.registerMessage(id,Approach.class,Approach::write,Approach::read,(packet,ctx)->{
            var context=ctx.get();
            context.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    ()->()->com.pinnacle.pop.client.LandingScene.receive(packet)));
            context.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(planet).writeBlockPos(pier).writeBlockPos(berth).writeVarInt(ticks)
                .writeByte(phase).writeLong(daylight).writeBoolean(providence);
    }

    public static Approach read(FriendlyByteBuf buf) {
        return new Approach(buf.readResourceLocation(),buf.readBlockPos(),buf.readBlockPos(),
                buf.readVarInt(),buf.readUnsignedByte(),buf.readLong(),buf.readBoolean());
    }

    public float time(float elapsed) {
        int direction=phase==DESCENT?-1:phase==CLIMB?1:0;
        return Mth.clamp(ticks+direction*Mth.clamp(elapsed,0,5),0,FLIGHT);
    }

    /** A shallow flare, followed by vertical settling. Forward travel stops before the feet touch. */
    public record Pose(float height,float aft,float bank,float pitch) {}
    public static Pose pose(float ticks) {
        float t=Mth.clamp(ticks/FLIGHT,0,1);
        float run=Mth.clamp((t-.16f)/.84f,0,1);
        return new Pose(t*t*(72+112*t),240*run*run,4*Mth.sin(run*Mth.PI),-3*Mth.sin(run*Mth.PI*2));
    }
}
