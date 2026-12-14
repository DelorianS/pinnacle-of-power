package com.pinnacle.pop.client;

import com.pinnacle.pop.item.*;
import com.pinnacle.pop.net.Maneuver;
import com.pinnacle.pop.net.Network;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class CombatHud {
    private static LocalPlayer last;
    private static boolean jumping;
    private static int charge, air, kick;
    private static float bank;

    public static void sync(int value, int window) { charge = value; air = window; }

    public static void kick(Vec3 dir) {
        var p = Minecraft.getInstance().player;
        if (p == null) return;
        kick = 11;
        bank = (float) (p.getLookAngle().cross(dir).y * 6);
        ClientState.fovPunch = Math.max(.055f, ClientState.fovPunch);
    }

    static float roll(float partial) {
        return kick > 0 ? bank * Mth.sin((kick - partial) * Mth.PI / 11) : 0;
    }

    static void tick(Minecraft mc) {
        if (last != mc.player) {
            last = mc.player;
            jumping = false;
            charge = air = kick = 0;
        }
        var p = mc.player;
        if (p == null || mc.isPaused()) return;
        if (air > 0) air--;
        if (kick > 0) kick--;
        BlasterView.tick();
        boolean pressed = mc.options.keyJump.isDown();
        if (pressed && !jumping && mc.screen == null && !p.onGround() && !p.isSpectator()
                && !p.getAbilities().flying && !p.isInWaterOrBubble() && !p.isPassenger())
            Network.CH.sendToServer(Maneuver.KICK);
        jumping = pressed;
    }

    static void draw(Minecraft mc, GuiGraphics g, int w, int h) {
        var p = mc.player;
        if (p.isSpectator() || mc.screen != null) return;
        var held = p.getMainHandItem();
        int x = w / 2, y = h / 2 + 21;
        if (held.getItem() instanceof BlasterItem gun) {
            int heat = BlasterItem.heat(held, p.level());
            boolean charging = gun.charged && p.getUseItem() == held;
            float progress = charging ? BlasterItem.charge(p.getTicksUsingItem()) : 0;
            int spread = 10 - (int) (progress * 5) + (int) (BlasterView.recoil * 6);
            int tint = heat > 78 ? 0xFFFF5349 : gun.charged ? 0xFF59EAFF : 0xFFFFB34A;
            for (int i : new int[]{-1, 1}) {
                int edge = x + spread * i;
                g.fill(edge, h/2 - 3, edge + 1, h/2 + 4, tint);
                g.fill(edge, h/2, edge + 3 * i, h/2 + 1, tint);
            }
            if (heat > 0) meter(g, x, y, heat, tint);
            if (heat > 55 && held.getTag() != null && held.getTag().getLong("PopVentUntil") > p.level().getGameTime())
                g.drawCenteredString(mc.font, Component.translatable("hud.pinnacleofpower.vent"), x, y + 6, 0xFFFF9663);
            if (charging) meter(g, x, y - 5, (int)(100 * progress), progress == 1 ? 0xFFFFFFFF : tint);
            return;
        }
        if (!(held.getItem() instanceof SaberItem saber) || charge == 0 && air == 0) return;
        int tint = 0xFF000000 | SaberStyle.read(held).color(saber.design);
        meter(g, x, y, charge, tint);
        if (air > 0) g.fill(x - air, y + 4, x + air, y + 5, 0xEEFFFFFF);
        if (charge == 100 || air > 0) {
            var hint = charge == 100 ? Component.translatable("hud.pinnacleofpower.rift",
                    mc.options.keyShift.getTranslatedKeyMessage(), ClientEvents.FLOURISH.getTranslatedKeyMessage())
                    : Component.translatable("hud.pinnacleofpower.vault");
            g.drawCenteredString(mc.font, hint, x, y + 8, 0xFFFFFFFF);
        }
    }

    private static void meter(GuiGraphics g, int x, int y, int percent, int tint) {
        for (int i = 0; i < 5; i++) {
            int start = x - 29 + 12 * i;
            g.fill(start - 1, y - 1, start + 11, y + 3, 0x98070E18);
            int fill = Mth.clamp((percent - 20 * i + 1) / 2, 0, 10);
            if (fill > 0) g.fill(start, y, start + fill, y + 2, tint);
        }
    }
}
