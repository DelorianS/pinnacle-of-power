package com.pinnacle.pop.client;

import com.pinnacle.pop.net.SyncPacket;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ClientState {
    public static int selected;
    public static float energy, maxEnergy = 100;
    public static int[] cooldowns = new int[0];

    /** FOV kick, decays every client tick. Camera shake itself is handled by Lodestone. */
    public static float fovPunch;
    public static float channelFov;
    public static boolean channelingSent;

    public static void applySync(SyncPacket m) {
        selected = m.selected; energy = m.energy; maxEnergy = m.maxEnergy; cooldowns = m.cooldowns;
    }
}
