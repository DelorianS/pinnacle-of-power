package com.pinnacle.pop.net;

import com.pinnacle.pop.client.ClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: selected power, energy, remaining cooldown per power and skill tree state. */
public class SyncPacket {
    public final int selected;
    public final float energy, maxEnergy;
    public final int[] cooldowns;
    /** Bit i set = power i is unlocked in the skill tree. */
    public final long unlocked;
    public final int skillPoints;
    public final byte[] ranks;

    public SyncPacket(int selected, float energy, float maxEnergy, int[] cooldowns, long unlocked, int skillPoints, byte[] ranks) {
        this.selected = selected; this.energy = energy; this.maxEnergy = maxEnergy; this.cooldowns = cooldowns;
        this.unlocked = unlocked; this.skillPoints = skillPoints; this.ranks = ranks;
    }

    public static void encode(SyncPacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.selected); b.writeFloat(m.energy); b.writeFloat(m.maxEnergy);
        b.writeVarIntArray(m.cooldowns);
        b.writeLong(m.unlocked); b.writeVarInt(m.skillPoints); b.writeByteArray(m.ranks);
    }

    public static SyncPacket decode(FriendlyByteBuf b) {
        return new SyncPacket(b.readVarInt(), b.readFloat(), b.readFloat(), b.readVarIntArray(), b.readLong(), b.readVarInt(), b.readByteArray(64));
    }

    public static void handle(SyncPacket m, Supplier<NetworkEvent.Context> s) {
        var ctx = s.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientState.applySync(m)));
        ctx.setPacketHandled(true);
    }
}
