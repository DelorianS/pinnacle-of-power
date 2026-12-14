package com.pinnacle.pop.net;

import com.pinnacle.pop.client.ClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: selected power, energy and remaining cooldown per power. */
public class SyncPacket {
    public final int selected;
    public final float energy, maxEnergy;
    public final int[] cooldowns;

    public SyncPacket(int selected, float energy, float maxEnergy, int[] cooldowns) {
        this.selected = selected; this.energy = energy; this.maxEnergy = maxEnergy; this.cooldowns = cooldowns;
    }

    public static void encode(SyncPacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.selected); b.writeFloat(m.energy); b.writeFloat(m.maxEnergy);
        b.writeVarIntArray(m.cooldowns);
    }

    public static SyncPacket decode(FriendlyByteBuf b) {
        return new SyncPacket(b.readVarInt(), b.readFloat(), b.readFloat(), b.readVarIntArray());
    }

    public static void handle(SyncPacket m, Supplier<NetworkEvent.Context> s) {
        var ctx = s.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientState.applySync(m)));
        ctx.setPacketHandled(true);
    }
}
