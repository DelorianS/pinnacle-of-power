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
    private static long reversalUntil;
    public static void reversal(long until) { reversalUntil = until; }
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
            reversalUntil = 0;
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
        float remaining = reversalUntil - p.level().getGameTime() - mc.getFrameTime();
        if (remaining > 0 && SaberItem.lit(held) && !p.isShiftKeyDown()) {
            var message = Component.translatable("hud.pinnacleofpower.reversal", WeaponMotion.HEAVY.getTranslatedKeyMessage());
            int half = mc.font.width(message) / 2 + 6;
            int top = h / 2 - 39;
            int bar = Math.round(half * Mth.clamp(remaining / REVERSAL_TICKS, 0, 1));
            g.fill(x-half, top, x+half, top+14, 0xC108131D);
            g.fill(x-bar, top+13, x+bar, top+14, 0xFF67F5EE);
            g.drawCenteredString(mc.font, message, x, top+3, 0xFFC9FFFC);
        } else if (finisher != null && SaberItem.lit(held)) {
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
            float scope = gun.sniper ? WeaponMotion.scopeAmount(mc.getFrameTime()) : 0f;
            if (scope > 0.15f) {
                drawSniperScope(mc, g, p, held, heat, scope, w, h);
                return;
            }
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

    private static void drawSniperScope(Minecraft mc, GuiGraphics g, LocalPlayer p, net.minecraft.world.item.ItemStack held,
                                        int heat, float scope, int w, int h) {
        int cx = w / 2, cy = h / 2;
        int radius = Math.min(w, h) * 40 / 100;
        int blackA = Math.round(scope * 238f) << 24;
        int mask = blackA | 0x05070B;

        // Circular tactical scope mask via scanline strips (clean & fast, no texture asset needed)
        int topBand = Math.max(0, cy - radius);
        int botBand = Math.min(h, cy + radius);
        if (topBand > 0) g.fill(0, 0, w, topBand, mask);
        if (botBand < h) g.fill(0, botBand, w, h, mask);
        int step = 2;
        for (int yy = topBand; yy < botBand; yy += step) {
            int dy = (yy + step / 2) - cy;
            int dx = (int) Math.sqrt(Math.max(0, (double) radius * radius - (double) dy * dy));
            int yEnd = Math.min(botBand, yy + step);
            if (cx - dx > 0) g.fill(0, yy, cx - dx, yEnd, mask);
            if (cx + dx < w) g.fill(cx + dx, yy, w, yEnd, mask);
        }

        int uiAlpha = Math.round(scope * 225f) << 24;
        int lineColor = uiAlpha | 0xFF5630;
        int softLine = (Math.round(scope * 115f) << 24) | 0xFF7048;
        int cyanText = uiAlpha | 0x7CE8FF;

        // Horizontal & vertical stadia crosshairs leaving an uncluttered center aiming pip
        int gap = 7 + (int) (recoil * 10);
        g.fill(cx - radius + 8, cy, cx - gap, cy + 1, softLine);
        g.fill(cx + gap + 1, cy, cx + radius - 8, cy + 1, softLine);
        g.fill(cx, cy - radius + 8, cx + 1, cy - gap, softLine);
        g.fill(cx, cy + gap + 1, cx + 1, cy + radius - 8, softLine);

        // Mil-dot range ticks
        for (int t = 1; t <= 4; t++) {
            int d = gap + t * 14;
            int tick = t == 2 ? 4 : 2;
            g.fill(cx - d, cy - tick, cx - d + 1, cy + tick + 1, lineColor);
            g.fill(cx + d, cy - tick, cx + d + 1, cy + tick + 1, lineColor);
            g.fill(cx - tick, cy + d, cx + tick + 1, cy + d + 1, lineColor);
        }

        // Live laser rangefinder & entity acquisition check out to 160 blocks
        double maxDist = 160.0;
        var eye = p.getEyePosition(mc.getFrameTime());
        var look = p.getViewVector(mc.getFrameTime());
        var end = eye.add(look.scale(maxDist));
        var blockHit = p.level().clip(new net.minecraft.world.level.ClipContext(
                eye, end, net.minecraft.world.level.ClipContext.Block.OUTLINE,
                net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        double dist = blockHit.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                ? eye.distanceTo(blockHit.getLocation()) : maxDist;
        var entHit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
                p.level(), p, eye, eye.add(look.scale(dist)),
                p.getBoundingBox().expandTowards(look.scale(dist)).inflate(1.0),
                e -> !e.isSpectator() && e.isPickable());
        boolean locked = entHit != null;
        if (locked) dist = eye.distanceTo(entHit.getLocation());

        // Crisp center laser dot + target lock corner brackets when aiming at a target
        int dotCol = locked ? (uiAlpha | 0xFF2820) : (uiAlpha | 0xFFE6A8);
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, dotCol);
        if (locked) {
            int b = 12;
            int lk = uiAlpha | 0xFF3424;
            g.fill(cx - b, cy - b, cx - b + 5, cy - b + 1, lk);
            g.fill(cx - b, cy - b, cx - b + 1, cy - b + 5, lk);
            g.fill(cx + b - 4, cy - b, cx + b + 1, cy - b + 1, lk);
            g.fill(cx + b, cy - b, cx + b + 1, cy - b + 5, lk);
            g.fill(cx - b, cy + b, cx - b + 5, cy + b + 1, lk);
            g.fill(cx - b, cy + b - 4, cx - b + 1, cy + b + 1, lk);
            g.fill(cx + b - 4, cy + b, cx + b + 1, cy + b + 1, lk);
            g.fill(cx + b, cy + b - 4, cx + b + 1, cy + b + 1, lk);
        }

        // Telemetry readouts: zoom magnification & laser rangefinder distance
        String zoomStr = String.format("OPTIC %.1fx", WeaponMotion.scopeZoom());
        String distStr = dist < maxDist - 0.5 ? String.format("RNG %dm", Math.round(dist)) : "RNG ---";
        g.drawString(mc.font, zoomStr, cx - radius + 16, cy - 12, cyanText, false);
        g.drawString(mc.font, distStr, cx + radius - mc.font.width(distStr) - 16, cy - 12,
                locked ? (uiAlpha | 0xFF5238) : cyanText, false);

        if (heat > 0) {
            meter(g, cx, cy + radius - 22, heat, heat > 78 ? 0xFFFF5349 : 0xFFFF7A3A);
        }
        if (heat > 55 && held.getTag() != null && held.getTag().getLong("PopVentUntil") > p.level().getGameTime()) {
            g.drawCenteredString(mc.font, Component.translatable("hud.pinnacleofpower.vent"), cx, cy + radius - 14, 0xFFFF9663);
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
