package com.pinnacle.pop.client;

import com.pinnacle.pop.item.SaberItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** The opponent's composure: a thin line above the crosshair, and a call when their guard is open. */
public final class DuelHud {
    private static final int LINGER = 60, FADE = 14, HALF = 27;
    private static int foe = -1, poise, ceiling, open;
    private static long at, openUntil, riposteUntil;
    private static float shown = 100;

    private DuelHud() {}

    public static void receive(double[] d) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (foe != (int)d[0]) shown = 100;
        foe = (int)d[0];
        poise = (int)d[1];
        ceiling = (int)d[2];
        open = (int)d[3];
        at = level.getGameTime();
        openUntil = at + open;
        riposteUntil = at + (d.length > 4 ? (int)d[4] : 0);
    }

    static void draw(Minecraft mc, GuiGraphics g, int x, int centre, boolean prompt) {
        if (foe < 0 || !SaberItem.lit(mc.player.getMainHandItem())) return;
        float now = mc.level.getGameTime() + mc.getFrameTime(), age = now - at, left = openUntil - now;
        if (age < 0 || age > LINGER || !(mc.level.getEntity(foe) instanceof LivingEntity target) || !target.isAlive()) {
            foe = -1;
            return;
        }
        float fade = Mth.clamp((LINGER - age) / FADE, 0, 1);
        int alpha = (int)(fade * 255) << 24;
        if (fade < .05f) return;
        shown += (poise - shown) * .22f;
        int y = centre - 17;
        g.fill(x - HALF - 1, y - 1, x + HALF + 1, y + 2, (int)(fade * 140) << 24 | 0x070E18);
        if (left > 0) {
            // The line refills with the time left to strike.
            int half = Math.round(HALF * Mth.clamp(left / Math.max(1, open), 0, 1));
            boolean pulse = (int)now % 4 < 2;
            g.fill(x - half, y, x + half, y + 1, alpha | (pulse ? 0xFFF3C4 : 0xFFC24A));
            if (!prompt) g.drawCenteredString(mc.font, Component.translatable("hud.pinnacleofpower.opening"),
                    x, y - 11, alpha | 0xFFE6A0);
            return;
        }
        float answer = riposteUntil - now;
        if (answer > 0) {
            // Two marks close on the crosshair while the counter is there to take.
            int gap = 9 + Math.round(answer * .7f);
            for (int side = -1; side <= 1; side += 2) for (int i = 0; i < 4; i++)
                g.fill(x + side * (gap + i) - (side < 0 ? 1 : 0), centre - i, x + side * (gap + i) + (side < 0 ? 0 : 1), centre + 1 + i, 0xE08CF3FF);
            if (!prompt) g.drawCenteredString(mc.font, Component.translatable("hud.pinnacleofpower.riposte"), x, y - 11, 0xFFB9F7FF);
        }
        int half = Math.round(HALF * shown / 100), cap = Math.round(HALF * ceiling / 100f);
        g.fill(x - half, y, x + half, y + 1, alpha | (shown < 30 ? 0xFF7A4A : 0xD8E6F2));
        // Fatigue marks close in from the ends as an exchange wears on.
        if (cap < HALF) {
            g.fill(x - cap - 1, y - 1, x - cap, y + 2, alpha | 0x7C8794);
            g.fill(x + cap, y - 1, x + cap + 1, y + 2, alpha | 0x7C8794);
        }
    }
}
