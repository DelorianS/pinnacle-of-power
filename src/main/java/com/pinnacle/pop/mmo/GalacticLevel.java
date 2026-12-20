package com.pinnacle.pop.mmo;

import com.pinnacle.pop.Config;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.util.Reward;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.util.FakePlayer;

import java.util.Arrays;

/** Only lifetime XP is stored. Level and the partial bar are derived from the same table on both sides. */
public record GalacticLevel(int level, int progress, int required) {
    public static final int MAX = 50;
    static final String KEY = "galactic_xp";
    private static final int[] THRESHOLDS = new int[MAX];

    static {
        for (int i = 1; i < MAX; i++)
            THRESHOLDS[i] = THRESHOLDS[i-1] + (int)Math.round(100 * Math.pow(1.08, i-1));
    }

    public static int total(Player p) {
        return Math.max(0, Math.min(THRESHOLDS[MAX-1], PowerData.root(p).getInt(KEY)));
    }

    public static GalacticLevel at(int xp) {
        if (xp >= THRESHOLDS[MAX-1]) return new GalacticLevel(MAX, 0, 0);
        xp = Math.max(0, xp);
        int i = Arrays.binarySearch(THRESHOLDS, xp);
        if (i < 0) i = -i - 2;
        return new GalacticLevel(i+1, xp-THRESHOLDS[i], THRESHOLDS[i+1]-THRESHOLDS[i]);
    }

    public String label() {
        return "Galactic Lv. " + level + (level == MAX ? "  •  MAX" : "  •  " + progress + " / " + required + " XP");
    }

    public float fraction() { return required == 0 ? 1 : (float)progress / required; }

    /** Called only by server-side successes, never by UI refreshes or client-supplied amounts. */
    public static void award(ServerPlayer p, int amount) {
        if (amount <= 0 || p instanceof FakePlayer || p.isSpectator()) return;
        int old = total(p);
        int next = (int)Math.min((long)old + amount, THRESHOLDS[MAX-1]);
        if (next == old) return;
        PowerData.root(p).putInt(KEY, next);
        int from = at(old).level, to = at(next).level;
        if (to > from) {
            int points = (to-from) * Config.SKILL_POINTS_PER_LEVEL.get();
            PowerData.setSkillPoints(p, PowerData.skillPoints(p) + points);
            int credits = Credits.add(p, (to/5 - from/5) * 250);
            var reward = Component.literal("+" + (next-old) + " XP");
            if (points > 0) reward.append("   +" + points + (points == 1 ? " skill point" : " skill points"));
            if (credits > 0) reward.append("   ").append(Reward.paid(credits));
            Reward.RANK.send(p, "Galactic level " + to, reward);
            p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, .65f, 1.15f);
        }
        if (p.connection != null) PowerManager.sync(p);
    }
}
