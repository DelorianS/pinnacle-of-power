package com.pinnacle.pop.client;

import com.pinnacle.pop.net.SyncPacket;
import com.pinnacle.pop.power.ForcePath;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.Powers;
import com.pinnacle.pop.power.impl.ForceLightning;
import com.pinnacle.pop.power.LightningPath;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ClientState {
    public static int selected;
    public static float energy, maxEnergy = 100;
    public static int[] cooldowns = new int[0];
    public static long unlocked;
    public static ForcePath path = ForcePath.UNTRAINED;
    public static LightningPath lightning = LightningPath.UNBOUND;

    public static int powerColor(Power power) {
        if (!(power instanceof ForceLightning)) return power.color;
        return 0xFF000000 | lightning.rgb(power == Powers.EMERALD_LIGHTNING,
                rank(Powers.indexOf(power)));
    }

    public static boolean sorcery, hunter;
    public static int skillPoints;
    private static byte[] ranks = {};
    public static int rank(int index) {
        return index >= 0 && index < ranks.length ? Math.max(1, ranks[index]) : 1;
    }

    public static boolean isUnlocked(int index) { return index >= 0 && index < 64 && (unlocked >> index & 1L) != 0; }

    /** FOV kick, decays every client tick. Camera shake itself is handled by Lodestone. */
    public static float fovPunch;
    public static float channelFov;
    public static boolean channelingSent, emeraldReady;

    public static void applySync(SyncPacket m) {
        selected = m.selected; energy = m.energy; maxEnergy = m.maxEnergy; cooldowns = m.cooldowns;
        unlocked = m.unlocked; skillPoints = m.skillPoints; ranks = m.ranks;
        lightning = m.lightning; path = m.path; sorcery = m.sorcery; hunter = m.hunter;
        LevelMeter.receive(m.galacticXp);
    }
}
