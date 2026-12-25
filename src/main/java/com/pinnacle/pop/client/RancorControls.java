package com.pinnacle.pop.client;

import com.pinnacle.pop.entity.Rancor;
import com.pinnacle.pop.entity.Rancor.Attack;
import com.pinnacle.pop.net.Maneuver;
import com.pinnacle.pop.net.Network;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class RancorControls {
    private static final int READY = 0xFFFFE5B5, ACTIVE = 0xFFFFAC4A, DIM = 0xFF9CABB9;

    private static boolean riding(Minecraft mc, Rancor rancor) {
        return mc.screen == null && mc.player.isAlive() && !mc.player.isSpectator()
                && rancor.getControllingPassenger() == mc.player;
    }

    static void tick(Minecraft mc, Rancor rancor) {
        if (!riding(mc, rancor)) return;
        boolean reach = claim(mc, mc.options.keyAttack);
        boolean stomp = claim(mc, mc.options.keyUse);
        if ((reach || stomp) && rancor.attack() == Attack.NONE)
            Network.CH.sendToServer(reach ? Maneuver.RANCOR_REACH : Maneuver.RANCOR_STOMP);
    }

    // Forge queues the same press on every matching binding, including Epic Fight's attack.
    // Consume the press before handleKeybinds and release held use so mounting never triggers a stomp.
    private static boolean claim(Minecraft mc, KeyMapping button) {
        boolean pressed = button.consumeClick();
        if (pressed || button.isDown()) {
            for (var key : mc.options.keyMappings) {
                if (!key.getKey().equals(button.getKey()) || key.getKeyModifier() != button.getKeyModifier()) continue;
                while (key.consumeClick()) { /* one command per tick */ }
                key.setDown(false);
            }
        }
        return pressed;
    }

    static void draw(Minecraft mc, Rancor rancor, GuiGraphics g, int width, int height, float partial) {
        if (!riding(mc, rancor) || mc.options.renderDebug) return;
        var reach = Component.translatable("hud.pinnacleofpower.rancor.reach", mc.options.keyAttack.getTranslatedKeyMessage());
        var stomp = Component.translatable("hud.pinnacleofpower.rancor.stomp", mc.options.keyUse.getTranslatedKeyMessage());
        int size = Math.max(mc.font.width(reach), mc.font.width(stomp)) + 12;
        float scale = Math.min(1, (width / 2f - 106) / size);
        var attack = rancor.attack();
        boolean ready = attack == Attack.NONE;
        g.pose().pushPose();
        g.pose().translate(8, height - 8, 0);
        g.pose().scale(scale, scale, 1);
        g.fill(0, -31, size, 0, 0xCC07121D);
        g.drawString(mc.font, reach, 6, -26, ready ? READY : attack == Attack.REACH ? ACTIVE : DIM);
        g.drawString(mc.font, stomp, 6, -15, ready ? READY : attack == Attack.STOMP ? ACTIVE : DIM);
        g.fill(0, -2, size, 0, 0xFF435363);
        if (ready) g.fill(0, -2, size, 0, READY);
        else {
            float progress = Mth.clamp((rancor.elapsed() + partial) / attack.duration, 0, 1);
            g.fill(0, -2, Math.round(size * progress), 0, ACTIVE);
            int contact = size * attack.impact / attack.duration;
            g.fill(contact, -4, contact + 1, 0, 0xFFFFFFFF);
        }
        g.pose().popPose();
    }

    private RancorControls() {}
}
