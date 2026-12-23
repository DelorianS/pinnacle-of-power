package com.pinnacle.pop.client;

import net.minecraft.client.gui.GuiGraphics;

/** Keep drawing, pointer positions and Forge 1.20.1's screen-space clipping in sync. */
record StoryPanel(int w, int h, int left, int top, float scale) {
    static StoryPanel fit(int width, int height, int maxW, int maxH, float fraction) {
        float scale = .78f;
        int w = Math.min(maxW, Math.round(width * fraction / scale));
        int h = Math.min(maxH, Math.round(height * fraction / scale));
        return new StoryPanel(w, h, Math.round((width - w * scale) / 2),
                Math.round((height - h * scale) / 2), scale);
    }

    int x(double screenX) { return (int)Math.floor((screenX - left) / scale); }
    int y(double screenY) { return (int)Math.floor((screenY - top) / scale); }

    void begin(GuiGraphics g, int width, int height) {
        g.fillGradient(0, 0, width, height, 0x44060911, 0x86050710);
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(scale, scale, 1);
    }

    void clip(GuiGraphics g, int x, int y, int right, int bottom) {
        g.enableScissor(left + Math.round(x * scale), top + Math.round(y * scale),
                left + Math.round(right * scale), top + Math.round(bottom * scale));
    }
}
