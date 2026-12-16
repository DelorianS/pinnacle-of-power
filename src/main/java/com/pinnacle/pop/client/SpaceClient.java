package com.pinnacle.pop.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.net.ConsoleAction;
import com.pinnacle.pop.net.ConsolePacket;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Method;

/**
 * Client wiring for the starship: map key, flight HUD and console pages. The nested subscriber names must stay unique
 * in this package: Forge names its generated handlers after them, so a second "ModBus" would collide with ClientEvents.
 */
public final class SpaceClient {
    public static final KeyMapping MAP = new KeyMapping("key.pinnacleofpower.galaxy_map", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_M, "key.categories.pinnacleofpower");
    private static int balance;

    public static int balance() { return balance; }
    public static void balance(int value) { balance = value; }
    public static void send(ConsoleAction action) { Network.CH.sendToServer(action); }

    public static Component credits(int amount) {
        return Component.translatable("credits.pinnacleofpower.amount", String.format("%,d", amount));
    }

    public static void open(ConsolePacket m) {
        balance = m.balance();
        Minecraft.getInstance().setScreen(m.page() != ConsolePacket.Page.EXCHANGE ? new GalaxyScreen(m.worlds(),m.page()==ConsolePacket.Page.CARRIER) : new ExchangeScreen(m.offers()));
    }

    @Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class SpaceSetup {
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e) { e.register(MAP); }
        @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(ModEntities.CLONE_CREW.get(), CloneCrewRenderer::new);
            e.registerEntityRenderer(ModEntities.FIGHTER.get(), FleetModels.DockRenderer::new);
            e.registerEntityRenderer(ModEntities.STARSHIP.get(), StarshipRenderer::new);
        }
        @SubscribeEvent public static void overlays(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("starship_hud", (gui, g, partial, w, h) -> hud(g, partial, w, h));
        }
    }

    @Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static class SpaceTicks {
        @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
            var mc = Minecraft.getInstance();
            if (e.phase != TickEvent.Phase.END || mc.player == null || mc.screen != null) return;
            boolean pressed = false;
            while (MAP.consumeClick()) pressed = true;
            if (pressed && mc.player.getVehicle() instanceof Starship) send(new ConsoleAction(ConsoleAction.Kind.MAP));
        }

        /** Pulls the third-person camera back far enough to frame the ship, stopping at walls. */
        @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles e) {
            var camera = e.getCamera();
            if (!camera.isDetached() || !(camera.getEntity().getVehicle() instanceof Starship)) return;
            try {
                MOVE.invoke(camera, -(double) ZOOM.invoke(camera, 6d), 0d, 0d);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Camera access", ex);
            }
        }
        // Camera.move and Camera.getMaxZoom
        private static final Method MOVE = ObfuscationReflectionHelper.findMethod(Camera.class, "m_90568_", double.class, double.class, double.class);
        private static final Method ZOOM = ObfuscationReflectionHelper.findMethod(Camera.class, "m_90566_", double.class);
    }

    private static void hud(GuiGraphics g, float partial, int w, int h) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !(mc.player.getVehicle() instanceof Starship ship)) return;
        int jump = ship.jumpTicks();
        if (jump > 0) {
            float done = Mth.clamp((Starship.JUMP_TICKS - jump + partial) / Starship.JUMP_TICKS, 0, 1);
            streaks(g, w, h, done);
            g.drawCenteredString(mc.font, Component.translatable("starship.pinnacleofpower.jump", String.format("%.1f", jump / 20f)), w / 2, 34, 0xFFFFD58A);
            g.fill(w / 2 - 60, 46, w / 2 + 60, 48, 0x90000000);
            g.fill(w / 2 - 60, 46, w / 2 - 60 + (int) (120 * done), 48, 0xFF62E6D3);
            return;
        }
        int x = w / 2 - 92, y = 6;
        g.fill(x, y, x + 184, y + 25, 0xA0081019);
        g.fill(x, y, x + 184, y + 1, 0xFF62E6D3);
        double speed = ship.position().distanceTo(new Vec3(ship.xo, ship.yo, ship.zo)) * 20;
        g.drawString(mc.font, Component.translatable("starship.pinnacleofpower.speed", Math.round(speed)), x + 6, y + 5, 0xFFDDF7F3);
        g.drawCenteredString(mc.font, Component.translatable("starship.pinnacleofpower.altitude", Mth.floor(ship.getY())), w / 2, y + 5, 0xFFDDF7F3);
        var hull = Component.translatable("starship.pinnacleofpower.hull", Math.round(ship.hull() * 100));
        g.drawString(mc.font, hull, x + 178 - mc.font.width(hull), y + 5, ship.hull() < .4 ? 0xFFFF7A62 : 0xFFDDF7F3);
        g.drawString(mc.font, credits(balance), x + 6, y + 15, 0xFFFFD58A);
        var hint = Component.translatable("starship.pinnacleofpower.map_hint", MAP.getTranslatedKeyMessage());
        g.drawString(mc.font, hint, x + 178 - mc.font.width(hint), y + 15, 0xFF8FB7B4);
    }

    /** Light streaks that rush outward as the jump charges, ending in a white-out. */
    static void streaks(GuiGraphics g, int w, int h, float done) {
        var pose = g.pose();
        for (int i = 0; i < 90; i++) {
            float seed = Mth.frac(i * .6180339f), run = Mth.frac(seed * 7 + done * (1 + 5 * done));
            float from = 20 + run * run * w * .7f, len = 2 + done * done * 130 * run;
            pose.pushPose();
            pose.translate(w / 2f, h / 2f, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(i * 137.5f));
            int alpha = (int) (200 * done * run);
            if (alpha > 4) g.fill((int) from, 0, (int) (from + len), 1, alpha << 24 | (i % 3 == 0 ? 0x9FF5E8 : 0xFFFFFF));
            pose.popPose();
        }
        if (done > .85f) g.fill(0, 0, w, h, (int) (255 * (done - .85f) / .15f) << 24 | 0xF4FFFD);
    }

    private SpaceClient() {}
}
