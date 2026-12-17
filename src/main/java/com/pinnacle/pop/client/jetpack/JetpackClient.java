package com.pinnacle.pop.client.jetpack;

import com.mojang.blaze3d.platform.InputConstants;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.item.JetpackItem;
import com.pinnacle.pop.jetpack.JetpackFlight;
import com.pinnacle.pop.net.JetpackPacket;
import com.pinnacle.pop.net.Network;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * Client controls, local flight responsiveness, exhaust particles, looping thruster audio,
 * and compact Mandalorian HUD gauges for equipped jetpacks.
 */
public final class JetpackClient {
    public static final KeyMapping MISSILE = new KeyMapping("key.pinnacleofpower.jetpack_missile",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.pinnacleofpower");
    public static final KeyMapping HOVER = new KeyMapping("key.pinnacleofpower.jetpack_hover",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.pinnacleofpower");

    private static boolean hoverMode;
    private static boolean jumpReleasedSinceGround = true;
    private static int prevFlags = -1;

    private JetpackClient() {}

    @Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ModBus {
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e) {
            e.register(MISSILE);
            e.register(HOVER);
        }

        @SubscribeEvent public static void overlays(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("jetpack_hud", (gui, g, partial, w, h) -> renderHud(g, w, h));
        }
    }

    @Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static class ForgeBus {
        @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            var mc = Minecraft.getInstance();
            var player = mc.player;
            if (player == null || mc.level == null) {
                hoverMode = false;
                prevFlags = -1;
                JetpackAudio.update(mc, false, false);
                return;
            }

            ItemStack chest = JetpackFlight.equipped(player);
            if (chest.isEmpty() || mc.isPaused()) {
                hoverMode = false;
                if (prevFlags > 0) {
                    Network.CH.sendToServer(new JetpackPacket((byte) 0));
                    prevFlags = 0;
                }
                JetpackAudio.update(mc, false, false);
                spawnRemoteExhaust(mc);
                return;
            }

            JetpackItem jp = (JetpackItem) chest.getItem();
            JetpackClientState.Entry state = JetpackClientState.get(player.getId());
            int fuel = state != null ? state.fuel : JetpackItem.getFuel(chest);
            boolean canBurn = fuel > 0 || player.getAbilities().instabuild;

            boolean inScreen = mc.screen != null;
            boolean jumpDown = !inScreen && mc.options.keyJump.isDown();
            boolean shiftDown = !inScreen && mc.options.keyShift.isDown();
            boolean fireMissile = !inScreen && MISSILE.consumeClick();
            while (MISSILE.consumeClick()) {}

            if (!inScreen) {
                while (HOVER.consumeClick()) {
                    hoverMode = !hoverMode;
                }
            } else {
                while (HOVER.consumeClick()) {}
            }

            if (player.onGround()) {
                hoverMode = false;
                jumpReleasedSinceGround = !jumpDown;
            } else if (!jumpDown) {
                jumpReleasedSinceGround = true;
            }

            boolean blocked = player.isSpectator() || player.isPassenger() || player.getAbilities().flying;
            boolean sneakHover = !blocked && !player.onGround() && shiftDown && jumpDown && canBurn;
            boolean thrust = !blocked && jumpDown && jumpReleasedSinceGround && !sneakHover && canBurn;
            boolean hover = !blocked && !thrust && !player.onGround() && (hoverMode || sneakHover) && canBurn;

            if (thrust || hover) {
                double fwd = mc.player.input != null ? mc.player.input.forwardImpulse : 0;
                double str = mc.player.input != null ? mc.player.input.leftImpulse : 0;
                JetpackFlight.applyFlightVelocity(player, jp.variant, thrust, hover, fwd, str);
            }

            byte flags = (byte) ((thrust ? JetpackPacket.FLAG_THRUST : 0)
                    | (hover ? JetpackPacket.FLAG_HOVER : 0)
                    | (fireMissile ? JetpackPacket.FLAG_MISSILE : 0));
            if (flags != prevFlags || fireMissile || thrust || hover) {
                Network.CH.sendToServer(new JetpackPacket(flags));
                prevFlags = flags & (JetpackPacket.FLAG_THRUST | JetpackPacket.FLAG_HOVER);
            }

            JetpackAudio.update(mc, thrust, hover);
            if (thrust || hover || EpicJetpackPose.isFlying(player)) {
                player.walkAnimation.setSpeed(0f);
            }
            if (thrust || hover) emitLocalExhaust(player, thrust);
            emitTubeVenting(player, state);
            spawnRemoteExhaust(mc);
        }
    }

    private static void emitTubeVenting(net.minecraft.world.entity.LivingEntity entity, JetpackClientState.Entry st) {
        if (st == null || entity.tickCount < st.launchTick || entity.tickCount - st.launchTick > 22) return;
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player && mc.options.getCameraType().isFirstPerson()) return;
        float yaw = entity.yBodyRot * Mth.DEG_TO_RAD;
        double backX = Mth.sin(yaw) * 0.38;
        double backZ = -Mth.cos(yaw) * 0.38;
        double x = entity.getX() + backX;
        double y = entity.getY() + 1.48;
        double z = entity.getZ() + backZ;
        if (entity.tickCount % 2 == 0) {
            entity.level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y, z, backX * 0.04, 0.055, backZ * 0.04);
        }
        if (entity.tickCount - st.launchTick < 8) {
            entity.level().addParticle(ParticleTypes.FLAME, x, y, z, backX * 0.03, 0.04, backZ * 0.03);
        }
    }

    private static void emitLocalExhaust(net.minecraft.world.entity.LivingEntity entity, boolean thrust) {
        Minecraft mc = Minecraft.getInstance();
        boolean localFirstPerson = entity == mc.player && mc.options.getCameraType().isFirstPerson();
        float yaw = entity.yBodyRot * Mth.DEG_TO_RAD;
        double backDist = localFirstPerson ? 0.50 : 0.40;
        double backX = Mth.sin(yaw) * backDist;
        double backZ = -Mth.cos(yaw) * backDist;
        double rightX = -Mth.cos(yaw) * 0.165;
        double rightZ = -Mth.sin(yaw) * 0.165;
        double baseY = entity.getY() + (localFirstPerson ? 0.72 : 0.86);
        for (int s : new int[]{-1, 1}) {
            double x = entity.getX() + backX + rightX * s;
            double z = entity.getZ() + backZ + rightZ * s;
            entity.level().addParticle(ParticleTypes.FLAME, x, baseY, z,
                    backX * 0.18, thrust ? -0.26 : -0.14, backZ * 0.18);
            if (!localFirstPerson && entity.tickCount % 2 == 0) {
                entity.level().addParticle(ParticleTypes.SMOKE, x, baseY - 0.15, z,
                        backX * 0.12, -0.10, backZ * 0.12);
            }
        }
    }

    private static void spawnRemoteExhaust(Minecraft mc) {
        if (mc.level == null || mc.player == null) return;
        for (var p : mc.level.players()) {
            if (p == mc.player || p.distanceToSqr(mc.player) > 48 * 48) continue;
            var st = JetpackClientState.get(p.getId());
            if (st != null && (st.thrusting || st.hovering)) {
                p.walkAnimation.setSpeed(0f);
                emitLocalExhaust(p, st.thrusting);
            }
            emitTubeVenting(p, st);
        }
    }

    private static void renderHud(GuiGraphics g, int w, int h) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        ItemStack chest = JetpackFlight.equipped(mc.player);
        if (chest.isEmpty()) return;

        JetpackItem jp = (JetpackItem) chest.getItem();
        JetpackClientState.Entry st = JetpackClientState.get(mc.player.getId());
        int fuel = st != null ? st.fuel : JetpackItem.getFuel(chest);
        int maxFuel = st != null ? st.maxFuel : jp.variant.maxFuel;
        int cd = st != null ? st.missileCd : JetpackItem.getMissileCd(chest);
        boolean hovering = st != null ? st.hovering : hoverMode;
        boolean thrusting = st != null && st.thrusting;

        int boxW = 104, boxH = 32;
        int x = w - boxW - 10;
        int y = h - boxH - 12;

        g.fill(x, y, x + boxW, y + boxH, 0xA8071019);
        g.fill(x, y, x + boxW, y + 1, 0xFF4AD0FF);

        // Fuel bar
        float frac = Mth.clamp(fuel / (float) Math.max(1, maxFuel), 0f, 1f);
        g.drawString(mc.font, Component.translatable("hud.pinnacleofpower.jetpack.fuel"), x + 5, y + 4, 0xFFBCEFFF);
        if (hovering || thrusting) {
            String tag = hovering ? "HOVER" : "BOOST";
            int tagCol = hovering ? 0xFF62F2D2 : 0xFFFFB25A;
            g.drawString(mc.font, tag, x + boxW - mc.font.width(tag) - 5, y + 4, tagCol);
        }
        int barX = x + 5, barY = y + 14, barW = boxW - 10;
        g.fill(barX, barY, barX + barW, barY + 4, 0x90152230);
        int fuelColor = frac < 0.25f ? 0xFFFF6E4A : thrusting ? 0xFFFFBA52 : 0xFF4EE4FF;
        g.fill(barX, barY, barX + Math.round(barW * frac), barY + 4, fuelColor);

        // Missile status line
        if (cd <= 0) {
            Component ready = Component.translatable("hud.pinnacleofpower.jetpack.missile_ready",
                    MISSILE.getTranslatedKeyMessage());
            g.drawString(mc.font, ready, x + 5, y + 21, 0xFF79F2A8);
        } else {
            Component reload = Component.translatable("hud.pinnacleofpower.jetpack.missile_reload",
                    String.format("%.1f", cd / 20f));
            g.drawString(mc.font, reload, x + 5, y + 21, 0xFFFFA964);
        }
    }
}
