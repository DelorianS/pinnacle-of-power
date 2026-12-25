package com.pinnacle.pop.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.fleet.FleetCommand;
import com.pinnacle.pop.space.IonDrive;
import com.pinnacle.pop.space.Aerobatics;
import com.pinnacle.pop.space.FlightAttitude;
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
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Method;
import java.util.Map;

/**
 * Client wiring for the starship: map key, flight HUD and console pages. The nested subscriber names must stay unique
 * in this package: Forge names its generated handlers after them, so a second "ModBus" would collide with ClientEvents.
 */
public final class SpaceClient {
    public static final KeyMapping MAP = new KeyMapping("key.pinnacleofpower.galaxy_map", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_M, "key.categories.pinnacleofpower");
    public static final KeyMapping FREIGHT = new KeyMapping("key.pinnacleofpower.freight",InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,"key.categories.pinnacleofpower");
    private static KeyMapping flightKey(String name, int key) {
        return new KeyMapping("key.pinnacleofpower." + name, InputConstants.Type.KEYSYM, key, "key.categories.pinnacleofpower");
    }
    static final Map<Aerobatics, KeyMapping> MOVES = Map.of(
            Aerobatics.LEFT, flightKey("roll_left", GLFW.GLFW_KEY_LEFT),
            Aerobatics.RIGHT, flightKey("roll_right", GLFW.GLFW_KEY_RIGHT),
            Aerobatics.LOOP, flightKey("loop", GLFW.GLFW_KEY_UP),
            Aerobatics.OUTSIDE, flightKey("outside_loop", GLFW.GLFW_KEY_DOWN));
    static final KeyMapping MANUAL = flightKey("manual_flight", GLFW.GLFW_KEY_F6);
    static final KeyMapping LOOK = flightKey("ship_look", GLFW.GLFW_KEY_GRAVE_ACCENT);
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
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e) {
            e.register(MAP);
            e.register(FREIGHT);
            e.register(LOOK);
            e.register(MANUAL);
            MOVES.values().forEach(e::register);
        }
        @SubscribeEvent public static void models(net.minecraftforge.client.event.ModelEvent.RegisterAdditional e) {
            e.register(NightTrainRenderer.MODEL);
            e.register(TernModel.HULL);
            e.register(TernModel.CABIN);
        }
        @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(ModEntities.NABOO_SECURITY.get(),ctx -> new ConstableRenderer(ctx,false));
            e.registerEntityRenderer(ModEntities.CORUSCANT_GUARD.get(),ctx -> new ConstableRenderer(ctx,true));
            e.registerEntityRenderer(ModEntities.FIELD_CLONE.get(), FieldCloneRenderer::new);
            e.registerEntityRenderer(ModEntities.TROOP_TRANSPORT.get(), TroopTransportRenderer::new);
            e.registerEntityRenderer(ModEntities.CLONE_CREW.get(), CloneCrewRenderer::new);
            e.registerEntityRenderer(ModEntities.FIGHTER.get(), FleetModels.DockRenderer::new);
            e.registerEntityRenderer(ModEntities.POD.get(), PodRenderer::new);
            e.registerEntityRenderer(ModEntities.LIFT_CAR.get(), LiftRenderer::new);
            e.registerEntityRenderer(ModEntities.NIGHT_TRAIN.get(), NightTrainRenderer::new);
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
            if (e.phase != TickEvent.Phase.END) return;
            ShipControls.buttons(mc);
            if (mc.player == null || mc.screen != null) return;
            if (FREIGHT.consumeClick()) {
                if (!SpiceScreen.pulse()) freight();
                return;
            }
            boolean pressed = false;
            while (MAP.consumeClick()) pressed = true;
            if (pressed && mc.player.getVehicle() instanceof Starship) send(new ConsoleAction(ConsoleAction.Kind.MAP));
        }

        @SubscribeEvent public static void logout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) {
            ManualFlight.reset();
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

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void cabinHands(net.minecraftforge.client.event.RenderHandEvent e) {
            var player = Minecraft.getInstance().player;
            if (player != null && player.getVehicle() instanceof Starship ship
                    && (ship.isShuttle() || ship.model().nativeFighter())) e.setCanceled(true);
        }

        // LevelRenderer skips entities in sections whose terrain mesh is still compiling.
        // A fast fighter can cross several of those sections while the pilot is looking out.
        @SubscribeEvent public static void cockpitDuringLoad(RenderLevelStageEvent e) {
            if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
            var mc = Minecraft.getInstance();
            if (mc.player == null || e.getCamera().getEntity() != mc.player
                    || !(mc.player.getVehicle() instanceof Starship ship) || !ship.model().nativeFighter()
                    || ship.level().isOutsideBuildHeight(ship.blockPosition()) || mc.levelRenderer.isChunkCompiled(ship.blockPosition())) return;
            float partial = e.getPartialTick();
            var relative = ship.getPosition(partial).subtract(e.getCamera().getPosition());
            var dispatcher = mc.getEntityRenderDispatcher();
            var buffers = mc.renderBuffers().bufferSource();
            dispatcher.render(ship, relative.x, relative.y, relative.z, ship.getViewYRot(partial), partial,
                    e.getPoseStack(), buffers, dispatcher.getPackedLightCoords(ship, partial));
            buffers.endBatch(net.minecraft.client.renderer.RenderType.entityCutout(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS));
        }

        @SubscribeEvent public static void crew(net.minecraftforge.client.event.RenderPlayerEvent.Pre e) {
            var rider = e.getEntity();
            if (!(rider.getVehicle() instanceof Starship ship)) return;
            if (ship.fighter() || ship.isShuttle() && !StarshipRenderer.aboard(ship)) {
                // The outside glass is opaque. Don't let armour or capes protrude through the roof.
                e.setCanceled(true);
                return;
            }
            float t = e.getPartialTick();
            float yaw = Mth.rotLerp(t, ship.yRotO, ship.getYRot());
            var pose = e.getPoseStack();
            pose.translate(0, rider.getEyeHeight(), 0);
            pose.mulPose(ship.rotation(t));
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
            pose.translate(0, -rider.getEyeHeight(), 0);
        }

        @SubscribeEvent public static void tour(net.minecraftforge.client.event.InputEvent.MouseScrollingEvent e) {
            var mc = Minecraft.getInstance();
            if (mc.screen != null || mc.player == null || !mc.options.getCameraType().isFirstPerson()
                    || !(mc.player.getVehicle() instanceof Starship ship) || !ship.isShuttle() || !ship.lookingAround) return;
            ship.aisleTarget = Mth.clamp(ship.aisleTarget - (float)e.getScrollDelta() * .65f, 0, 5.6f);
            e.setCanceled(true);
        }

        /** Assisted chase keeps the horizon steady. Manual chase follows the canopy through rolls and loops. */
        @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles e) {
            var camera = e.getCamera();
            if (!(camera.getEntity().getVehicle() instanceof Starship ship)) return;
            float partial = (float) e.getPartialTick();
            float loop = ship.loop(partial);
            boolean mirrored = Minecraft.getInstance().options.getCameraType().isMirrored();
            try {
                if (ship.manualFlight()) {
                    ManualFlight.camera(ship, e, partial, mirrored);
                    ROTATE.invoke(camera, e.getYaw(), e.getPitch());
                }
                if (!camera.isDetached()) {
                    SET_POSITION.invoke(camera, ship.seatEye(camera.getEntity(), partial));
                    if (!ship.manualFlight()) cockpitView(e, ship, partial);
                    return;
                }
                if (!ship.manualFlight() && loop != 0) {
                    e.setPitch(e.getPitch() + (mirrored ? -loop : loop));
                    ROTATE.invoke(camera, e.getYaw(), e.getPitch());
                }
                double height = ship.fighter() ? ship.pivot()+1.8 : ship.isFalcon() ? 4.2 : ship.isShuttle() ? 2.7 : 1.9;
                Vec3 middle = ship.getPosition(partial).add(0, ship.pivot(), 0);
                Vec3 offset = new Vec3(0, height - ship.pivot(), 0);
                middle = middle.add(ship.manualFlight() ? FlightAttitude.rotate(ship.rotation(partial), offset) : offset);
                SET_POSITION.invoke(camera, middle);
                double distance = ship.model().nativeFighter() ? 17 : ship.fighter() ? 14 : ship.isFalcon() ? 23 : ship.isShuttle() ? 14 : 10;
                MOVE.invoke(camera, -(double) ZOOM.invoke(camera, distance), 0d, 0d);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Camera access", ex);
            }
        }
        // Compose the head turn in cabin space. Adding Euler angles directly would roll a
        // side-facing passenger around their line of sight instead of around the fuselage.
        private static void cockpitView(ViewportEvent.ComputeCameraAngles e, Starship ship, float partial) {
            float bank = ship.bank(partial), loop = ship.loop(partial);
            if (Math.abs(bank) < .001f && loop == 0) return;
            float yaw = Mth.rotLerp(partial, ship.yRotO, ship.getYRot());
            float pitch = Mth.lerp(partial, ship.xRotO, ship.getXRot());
            float relative = Mth.wrapDegrees(e.getYaw() - yaw);
            if (Math.abs(relative) < .001f && Math.abs(e.getPitch() - pitch) < .001f) {
                e.setPitch(e.getPitch() + loop);
                e.setRoll(e.getRoll() + bank);
                return;
            }
            var angles = new org.joml.Quaternionf().rotationX(e.getPitch() * Mth.DEG_TO_RAD)
                    .rotateY((180 + relative) * Mth.DEG_TO_RAD).rotateX(pitch * Mth.DEG_TO_RAD)
                    .rotateZ(-bank * Mth.DEG_TO_RAD).rotateX(-(pitch + loop) * Mth.DEG_TO_RAD)
                    .rotateY(yaw * Mth.DEG_TO_RAD).getEulerAnglesZXY(new org.joml.Vector3f());
            e.setPitch(angles.x * Mth.RAD_TO_DEG);
            e.setYaw(angles.y * Mth.RAD_TO_DEG - 180);
            e.setRoll(e.getRoll() + angles.z * Mth.RAD_TO_DEG);
        }

        private static final Method ROTATE = ObfuscationReflectionHelper.findMethod(Camera.class, "m_90572_", float.class, float.class);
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
        int x = w / 2 - 101, y = 6;
        g.fill(x, y, x + 202, y + 40, 0xA0081019);
        g.fill(x, y, x + 202, y + 1, 0xFF62E6D3);
        double speed = ship.position().distanceTo(new Vec3(ship.xo, ship.yo, ship.zo)) * 20;
        g.drawString(mc.font, Component.translatable("starship.pinnacleofpower.speed", Math.round(speed)), x + 6, y + 5, 0xFFDDF7F3);
        g.drawCenteredString(mc.font, Component.translatable("starship.pinnacleofpower.altitude", Mth.floor(ship.getY())), w / 2, y + 5, 0xFFDDF7F3);
        var hull = Component.translatable("starship.pinnacleofpower.hull", Math.round(ship.hull() * 100));
        g.drawString(mc.font, hull, x + 196 - mc.font.width(hull), y + 5, ship.hull() < .4 ? 0xFFFF7A62 : 0xFFDDF7F3);
        g.drawString(mc.font, credits(balance), x + 6, y + 15, 0xFFFFD58A);
        var hint = Component.translatable("starship.pinnacleofpower.map_hint", MAP.getTranslatedKeyMessage());
        g.drawString(mc.font, hint, x + 196 - mc.font.width(hint), y + 15, 0xFF8FB7B4);
        int status=ship.driveStatus(), energy=status&127;
        boolean locked=(status&IonDrive.LOCKED)!=0, active=(status&IonDrive.ACTIVE)!=0;
        int color=locked?0xffffb059:active?0xffe5fbff:0xff62e6d3;
        var mode=Component.translatable((status&IonDrive.ORBIT)!=0?"starship.pinnacleofpower.space":"starship.pinnacleofpower.atmo");
        var action=Component.translatable(locked?"starship.pinnacleofpower.recharge":active?"starship.pinnacleofpower.burning":
                "starship.pinnacleofpower.boost",mc.options.keySprint.getTranslatedKeyMessage());
        g.drawString(mc.font,mode,x+6,y+25,0xff8fb7b4);
        String value=action.getString()+"  "+energy+"%";
        g.drawString(mc.font,value,x+196-mc.font.width(value),y+25,color);
        g.fill(x+6,y+35,x+196,y+37,0xff254258);
        g.fill(x+6,y+35,x+6+190*energy/IonDrive.FULL,y+37,color);
        if (ship.getControllingPassenger() == mc.player) {
            if (ship.manualFlight() && !ship.lookingAround) {
                var angles = FlightAttitude.angles(ship.rotation(partial), ship.getYRot());
                var manual = Component.translatable("starship.pinnacleofpower.manual", MANUAL.getTranslatedKeyMessage(),
                        Math.round(-angles.pitch()), Math.round(angles.roll()));
                g.drawCenteredString(mc.font, manual, w/2, y+43, 0xffffd58a);
                return;
            }
            var move = ship.maneuver();
            var label = move != null ? Component.translatable(MOVES.get(move).getName())
                    : ship.lookingAround ? Component.translatable(ship.isShuttle() && mc.options.getCameraType().isFirstPerson()
                            ? "starship.pinnacleofpower.aisle" : LOOK.getName())
                    : Component.translatable("starship.pinnacleofpower.tricks",
                            key(Aerobatics.LEFT, "←"), key(Aerobatics.RIGHT, "→"),
                            key(Aerobatics.LOOP, "↑"), key(Aerobatics.OUTSIDE, "↓"),
                            LOOK.getTranslatedKeyMessage(), MANUAL.getTranslatedKeyMessage());
            g.drawCenteredString(mc.font,label,w/2,y+43,move == null ? 0xffb7e8e8 : 0xffffd58a);
        }
    }

    private static Component key(Aerobatics move, String arrow) {
        var key = MOVES.get(move);
        return key.isDefault() ? Component.literal(arrow) : key.getTranslatedKeyMessage();
    }

    private SpaceClient() {}
}
