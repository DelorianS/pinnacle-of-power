package com.pinnacle.pop.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.fleet.FleetCommand;
import com.pinnacle.pop.space.IonDrive;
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
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.EventPriority;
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
    public static final KeyMapping FREIGHT = new KeyMapping("key.pinnacleofpower.freight",InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,"key.categories.pinnacleofpower");
    private static int balance;

    public static void freight() {
        Network.CH.sendToServer(new com.pinnacle.pop.net.SpicePacket(com.pinnacle.pop.net.SpicePacket.Action.OPEN,0,0));
    }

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
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e) { e.register(MAP); e.register(FREIGHT); }
        @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(ModEntities.NABOO_SECURITY.get(),ctx -> new ConstableRenderer(ctx,false));
            e.registerEntityRenderer(ModEntities.CORUSCANT_GUARD.get(),ctx -> new ConstableRenderer(ctx,true));
            e.registerEntityRenderer(ModEntities.FIELD_CLONE.get(), FieldCloneRenderer::new);
            e.registerEntityRenderer(ModEntities.TROOP_TRANSPORT.get(), TroopTransportRenderer::new);
            e.registerEntityRenderer(ModEntities.CLONE_CREW.get(), CloneCrewRenderer::new);
            e.registerEntityRenderer(ModEntities.FIGHTER.get(), FleetModels.DockRenderer::new);
            e.registerEntityRenderer(ModEntities.POD.get(), PodRenderer::new);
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
            if (FREIGHT.consumeClick()) {
                if (!SpiceScreen.pulse()) freight();
                return;
            }
            boolean pressed = false;
            while (MAP.consumeClick()) pressed = true;
            if (pressed && mc.player.getVehicle() instanceof Starship) send(new ConsoleAction(ConsoleAction.Kind.MAP));
        }

        @SubscribeEvent public static void logout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) {
            SpiceScreen.clearScan();
        }

        // A title or destination marker must never obscure the timing window during landing.
        @SubscribeEvent(priority=EventPriority.LOWEST)
        public static void inspection(RenderGuiEvent.Post e) {
            SpiceScreen.drawScan(e.getGuiGraphics(),e.getWindow().getGuiScaledWidth(),e.getPartialTick());
        }

        @SubscribeEvent public static void boostLens(ViewportEvent.ComputeFov e) {
            var mc = Minecraft.getInstance();
            if (!e.usedConfiguredFov() || mc.player==null || mc.getCameraEntity()!=mc.player
                    || !(mc.player.getVehicle() instanceof Starship ship)) return;
            float burn=Mth.lerp((float)e.getPartialTick(),ship.burnO,ship.burn);
            e.setFOV(e.getFOV()*(1+.075*burn*mc.options.fovEffectScale().get()));
        }

        /** Pulls the third-person camera back far enough to frame the ship, stopping at walls. */
        @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles e) {
            var camera = e.getCamera();
            if (!camera.isDetached() || !(camera.getEntity().getVehicle() instanceof Starship ship)) return;
            try {
                // Freighter crew sit in the side cockpit: orbit the hull's middle, not the crew member.
                if (ship.isFalcon()) {
                    float partial = (float) e.getPartialTick();
                    Vec3 middle = ship.getPosition(partial).add(0, 4.2, 0);
                    SET_POSITION.invoke(camera, middle);
                }
                MOVE.invoke(camera, -(double) ZOOM.invoke(camera, ship.isFalcon() ? 23d : 6d), 0d, 0d);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Camera access", ex);
            }
        }
        // Camera.move and Camera.getMaxZoom
        private static final Method MOVE = ObfuscationReflectionHelper.findMethod(Camera.class, "m_90568_", double.class, double.class, double.class);
        private static final Method ZOOM = ObfuscationReflectionHelper.findMethod(Camera.class, "m_90566_", double.class);
        // Camera.setPosition(Vec3)
        private static final Method SET_POSITION = ObfuscationReflectionHelper.findMethod(Camera.class, "m_90581_", Vec3.class);
    }

    private static void hud(GuiGraphics g, float partial, int w, int h) {
        var mc = Minecraft.getInstance();
        if (mc.player==null || mc.options.hideGui) return;
        WatchHud.draw(g,w);
        if (mc.player.level().dimension().location().equals(FleetCommand.DECK)) DeckView.hud(mc,g,w);
        if (!(mc.player.getVehicle() instanceof Starship ship)) return;
        int jump = ship.jumpTicks();
        if (jump > 0) {
            float done = Mth.clamp((Starship.JUMP_TICKS - jump + partial) / Starship.JUMP_TICKS, 0, 1);
            g.drawCenteredString(mc.font, Component.translatable("starship.pinnacleofpower.jump", String.format("%.1f", jump / 20f)), w / 2, 34, 0xFFFFD58A);
            g.fill(w / 2 - 60, 46, w / 2 + 60, 48, 0x90000000);
            g.fill(w / 2 - 60, 46, w / 2 - 60 + (int) (120 * done), 48, 0xFF62E6D3);
            return;
        }
        int x = w / 2 - 92, y = 6;
        g.fill(x, y, x + 184, y + 40, 0xA0081019);
        g.fill(x, y, x + 184, y + 1, 0xFF62E6D3);
        double speed = ship.position().distanceTo(new Vec3(ship.xo, ship.yo, ship.zo)) * 20;
        g.drawString(mc.font, Component.translatable("starship.pinnacleofpower.speed", Math.round(speed)), x + 6, y + 5, 0xFFDDF7F3);
        g.drawCenteredString(mc.font, Component.translatable("starship.pinnacleofpower.altitude", Mth.floor(ship.getY())), w / 2, y + 5, 0xFFDDF7F3);
        var hull = Component.translatable("starship.pinnacleofpower.hull", Math.round(ship.hull() * 100));
        g.drawString(mc.font, hull, x + 178 - mc.font.width(hull), y + 5, ship.hull() < .4 ? 0xFFFF7A62 : 0xFFDDF7F3);
        g.drawString(mc.font, credits(balance), x + 6, y + 15, 0xFFFFD58A);
        var hint = Component.translatable("starship.pinnacleofpower.map_hint", MAP.getTranslatedKeyMessage());
        g.drawString(mc.font, hint, x + 178 - mc.font.width(hint), y + 15, 0xFF8FB7B4);
        int status=ship.driveStatus(), energy=status&127;
        boolean locked=(status&IonDrive.LOCKED)!=0, active=(status&IonDrive.ACTIVE)!=0;
        int color=locked?0xffffb059:active?0xffe5fbff:0xff62e6d3;
        var mode=Component.translatable((status&IonDrive.ORBIT)!=0?"starship.pinnacleofpower.space":"starship.pinnacleofpower.atmo");
        var action=Component.translatable(locked?"starship.pinnacleofpower.recharge":active?"starship.pinnacleofpower.burning":
                "starship.pinnacleofpower.boost",mc.options.keySprint.getTranslatedKeyMessage());
        g.drawString(mc.font,mode,x+6,y+25,0xff8fb7b4);
        String value=action.getString()+"  "+energy+"%";
        g.drawString(mc.font,value,x+178-mc.font.width(value),y+25,color);
        g.fill(x+6,y+35,x+178,y+37,0xff254258);
        g.fill(x+6,y+35,x+6+172*energy/IonDrive.FULL,y+37,color);
    }

    private SpaceClient() {}
}
