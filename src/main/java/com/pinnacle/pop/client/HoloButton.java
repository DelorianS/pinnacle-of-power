package com.pinnacle.pop.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;

/** Console control with the vanilla focus, sound, narration and click handling. */
public final class HoloButton extends Button {
    public HoloButton(Builder builder) { super(builder); }

    @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
        int x = getX(), y = getY(), right = x + getWidth(), bottom = y + getHeight();
        boolean lit = active && isHoveredOrFocused();
        int edge = !active ? 0xFF314052 : lit ? 0xFFFFC36D : 0xFF438B9C;
        g.fillGradient(x, y, right, bottom, lit ? 0xFF275067 : 0xFF163246, 0xFF091523);
        g.fill(x, y, right, y + 1, edge);
        g.fill(x, bottom - 1, right, bottom, edge);
        g.fill(x, y, x + 2, bottom, edge);
        g.fill(right - 2, bottom - 5, right, bottom, edge);
        renderScrollingString(g, Minecraft.getInstance().font, 4,
                !active ? 0xFF8898A5 : lit ? 0xFFFFDA90 : 0xFFB6F4FF);
    }
}
