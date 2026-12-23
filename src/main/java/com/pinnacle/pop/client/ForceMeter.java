package com.pinnacle.pop.client;

import com.pinnacle.pop.client.fx.ForceAura;
import com.pinnacle.pop.power.Powers;
import com.pinnacle.pop.power.impl.OnlyTheForce;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/** Keep the gauge aligned with the hotbar and the cast threshold tied to actual energy. */
final class ForceMeter {
    private static final int WIDTH = 170;

    static void draw(GuiGraphics g, Font font, int width, int height, String name, String discipline,
                     float energy, float maximum, int cost, int color, boolean locked, int cooldown, boolean mend) {
        int left = (width - WIDTH) / 2, right = left + WIDTH, y = height - 81;
        float max = Math.max(1, maximum);
        int amount = Math.round(WIDTH * Mth.clamp(energy / max, 0, 1));
        int accent = locked ? 0xFF8696A9 : mend ? 0xFF76EFBE : color | 0xFF000000;
        int shine = FastColor.ARGB32.lerp(.55f, accent, 0xFFFFFFFF);
        int shade = FastColor.ARGB32.lerp(.46f, accent, 0xFF071127);
        boolean shortfall = !mend && energy < cost;

        // Clipped corners and illuminated end caps.
        g.fill(left-4, y-15, right+4, y+10, 0xDA06101D);
        g.fill(left-6, y-13, left-4, y+8, 0xDA06101D);
        g.fill(right+4, y-13, right+6, y+8, 0xDA06101D);
        g.fill(left-6, y-1, left-5, y+7, shine);
        g.fill(right+5, y-1, right+6, y+7, shine);
        g.fill(left-1, y-1, right+1, y+7, 0xFF45586C);
        g.fill(left, y, right, y+6, 0xFF142234);
        if (amount > 0) {
            int end = left + amount;
            g.fillGradient(left, y, end, y+6, accent, shade);
            g.fill(left, y, end, y+1, shine);
            g.fill(end-1, y, end, y+6, shine);
        }
        for (int i=1; i<10; i++) {
            int x = left + i * WIDTH / 10;
            g.fill(x, y, x+1, y+6, 0x8005101F);
        }
        if (!mend && cost > 0 && cost <= max) {
            int x = left + Math.round(WIDTH * cost / max);
            int marker = shortfall ? 0xFFFFB358 : 0xFFFFFFFF;
            g.fill(x-2, y-2, x+3, y-1, marker);
            g.fill(x-1, y-1, x+2, y, marker);
            g.fill(x, y, x+1, y+2, marker);
            g.fill(x, y+4, x+1, y+7, marker);
            g.fill(x-1, y+7, x+2, y+8, marker);
        }

        int focus = ForceAura.remaining();
        if (focus > 0) {
            int end = left + Math.round(WIDTH * focus / (float) OnlyTheForce.DURATION);
            g.fill(left-4, y-30, right+4, y-15, 0xE0091B36);
            g.fill(left, y-18, end, y-16, 0xFF408CFF);
            g.fill(end-2, y-18, end, y-16, 0xFFEEFFFF);
            g.drawString(font, Powers.ONLY_THE_FORCE.displayName(), left, y-28, 0xFFA0E7FF);
            String seconds = (focus + 19) / 20 + "s";
            g.drawString(font, seconds, right - font.width(seconds), y-28, 0xFFFFFFFF);
        }

        String value = Math.round(energy) + "/" + Math.round(max);
        int valueX = right - font.width(value);
        int baseline = y - 11;
        g.drawString(font, value, valueX, baseline, shortfall ? 0xFFFFBE76 : shine);
        String state = locked ? "Locked" : cooldown > 0 ? String.format("%.1fs", cooldown / 20f) : "";
        int stateX = valueX - 8 - font.width(state);
        if (!state.isEmpty()) g.drawString(font, state, stateX, baseline, 0xFFFFD29A);
        int room = stateX - left - (state.isEmpty() ? 0 : 5);
        String prefix = discipline + " / ";
        if (!discipline.isEmpty() && font.width(prefix) + font.width(name) <= room) {
            g.drawString(font, prefix, left, baseline, 0xFFA3BDD1);
            left += font.width(prefix);
        } else if (font.width(name) > room) {
            name = font.plainSubstrByWidth(name, Math.max(0, room - font.width("..."))) + "...";
        }
        g.drawString(font, name, left, baseline, mend ? shine : locked ? 0xFFABB9C9 : 0xFFFFFFFF);
    }
}
