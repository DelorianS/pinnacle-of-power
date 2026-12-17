package com.pinnacle.pop.client;

import com.pinnacle.pop.item.*;
import com.pinnacle.pop.net.Maneuver;
import com.pinnacle.pop.net.Network;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import static com.pinnacle.pop.combat.BladeLock.*;

public final class CombatHud {
    private static LocalPlayer last;
    private static boolean jumping;
    private static int charge, air, linkTicks;

    public static void link(boolean open) { linkTicks=open?14:0; }
    private static float recoil;
    private static Component finisher;

    private static long lockStart;
    private static int pressed = -1;
    private static boolean locking;

    public static void lock(boolean active, long start) {
        locking = active;
        lockStart = start;
        pressed = -1;
    }

    private static int lockAge(LocalPlayer p) {
        return (int)(p.level().getGameTime() - lockStart);
    }

    static boolean press(LocalPlayer p) {
        if (!locking) return false;
        if (pressed < 0) {
            pressed = Math.max(0, lockAge(p));
            Network.CH.sendToServer(Maneuver.LOCK);
        }
        return true;
    }

    public static void shot(float power) { recoil = .57f + power * .65f; }

    public static void sync(int value, int window) { charge = value; air = window; }

    static void tick(Minecraft mc) {
        if (last != mc.player) {
            last = mc.player;
            jumping = locking = false;
            charge = air = linkTicks = 0;
            recoil = 0;
        }
        var p = mc.player;
        if (p == null || mc.isPaused()) return;
        if (locking && lockAge(p) >= DURATION) locking = false;
        finisher = !locking && mc.screen == null && !p.isSpectator() && SaberItem.lit(p.getMainHandItem())
                && com.pinnacle.pop.compat.Compat.epicFight()
                ? com.pinnacle.pop.compat.SaberFlow.hint(p,ClientEvents.RIFT.getTranslatedKeyMessage()) : null;
        if (!SaberItem.lit(p.getMainHandItem()) || locking || p.hurtTime>0) linkTicks=0;
        else if (linkTicks>0) linkTicks--;
        if (air > 0) air--;
        recoil *= .59f;
        boolean pressed = mc.options.keyJump.isDown();
        if (pressed && !jumping && mc.screen == null && !p.onGround() && !p.isSpectator()
                && !p.getAbilities().flying && !p.isInWaterOrBubble() && !p.isPassenger())
            Network.CH.sendToServer(Maneuver.KICK);
        jumping = pressed;
    }

    static void draw(Minecraft mc, GuiGraphics g, int w, int h) {
        var p = mc.player;
        if (p.isSpectator() || mc.screen != null) return;
        DuelCamera.draw(mc, g, w, h);
        if (!locking && DuelCamera.inDuel(mc)) return;
        var held = p.getMainHandItem();
        int x = w / 2, y = h / 2 + 21;
        if (locking && held.getItem() instanceof SaberItem) {
            y = h / 6;
            float age = pressed < 0 ? lockAge(p) + mc.getFrameTime() : pressed;
            int marker = x + Math.round(3 * (Mth.clamp(age, 0, DURATION) - BEAT));
            int color = Math.abs(age - BEAT) <= WINDOW ? 0xFFFFE28C : 0xFFEDF7FF;
            g.fill(x - 57, y - 4, x + 57, y + 21, 0xC3080B17);
            g.fill(x - 57, y - 4, x + 57, y - 3, 0xFF97C4CA);
            g.fill(x - 54, y + 1, x + 55, y + 3, 0xFF657283);
            g.fill(x - 3 * WINDOW, y, x + 3 * WINDOW + 1, y + 4, 0xFFFFA82C);
            g.fill(marker - 1, y - 2, marker + 2, y + 6, color);
            g.drawCenteredString(mc.font, Component.translatable("hud.pinnacleofpower.lock",
                    ClientEvents.RIFT.getTranslatedKeyMessage()), x, y + 10, color);
            return;
        }
        if (com.pinnacle.pop.client.fx.SlingFx.hud(mc, g, w, h)) return;
        if (finisher != null && SaberItem.lit(held)) {
            int width = mc.font.width(finisher)/2 + 6;
            int top = h/2 - 34;
            g.fill(x-width,top,x+width,top+14,0xBC0B1019);
            g.fill(x-width,top+13,x+width,top+14,0xFFFFB949);
            g.drawCenteredString(mc.font,finisher,x,top+3,0xFFFFE6AB);
        }
        if (WeaponMotion.draw(mc,g,x,h/2)) return;
        if (linkTicks>0 && held.getItem() instanceof SaberItem blade) {
            var message=Component.translatable("hud.pinnacleofpower.link",WeaponMotion.KICK.getTranslatedKeyMessage(),
                    WeaponMotion.HEAVY.getTranslatedKeyMessage());
            int half=mc.font.width(message)/2+5;
            g.pose().pushPose();
            g.pose().translate(x,h/2-22,0);
            float size=Math.min(.8f,(w-8f)/(2*half));
            g.pose().scale(size,size,1);
            g.fill(-half,0,half,13,0xb307101b);
            int bar=Math.round(half*linkTicks/14f);
            g.fill(-bar,12,bar,13,0xff000000|SaberStyle.read(held).color(blade.design));
            g.drawCenteredString(mc.font,message,0,2,0xffecfaff);
            g.pose().popPose();
        }
        if (held.getItem() instanceof BlasterItem gun) {
            int heat = BlasterItem.heat(held, p.level());
            boolean charging = gun.charged && p.getUseItem() == held;
            float progress = charging ? BlasterItem.charge(p.getTicksUsingItem()) : 0;
            int spread = 10 - (int) (progress * 5) + (int) (recoil * 6);
            int tint = heat > 78 ? 0xFFFF5349 : gun.charged ? 0xFF48FF78 : 0xFFFF3842;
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
                    mc.options.keyShift.getTranslatedKeyMessage(), ClientEvents.RIFT.getTranslatedKeyMessage())
                    : Component.translatable("hud.pinnacleofpower.vault");
            g.drawCenteredString(mc.font, hint, x, y + 8, 0xFFFFFFFF);
        }
    }

    static void meter(GuiGraphics g, int x, int y, int percent, int tint) {
        for (int i = 0; i < 5; i++) {
            int start = x - 29 + 12 * i;
            g.fill(start - 1, y - 1, start + 11, y + 3, 0x98070E18);
            int fill = Mth.clamp((percent - 20 * i + 1) / 2, 0, 10);
            if (fill > 0) g.fill(start, y, start + fill, y + 2, tint);
        }
    }
}
