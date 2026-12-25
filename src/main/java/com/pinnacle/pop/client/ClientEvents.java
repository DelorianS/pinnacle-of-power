package com.pinnacle.pop.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.client.fx.VoxelSwarms;
import com.pinnacle.pop.client.fx.InstinctFx;
import com.pinnacle.pop.entity.Rancor;
import com.pinnacle.pop.net.CastPacket;
import com.pinnacle.pop.net.ChannelPacket;
import com.pinnacle.pop.net.CyclePacket;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.Maneuver;
import com.pinnacle.pop.client.fx.ForceVisuals;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.Powers;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

public class ClientEvents {
    public static final KeyMapping THROW = new KeyMapping("key.pinnacleofpower.throw", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.pinnacleofpower");
    public static final KeyMapping HOOD = new KeyMapping("key.pinnacleofpower.hood", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, "key.categories.pinnacleofpower");
    public static final KeyMapping IGNITION = new KeyMapping("key.pinnacleofpower.ignition", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, "key.categories.pinnacleofpower");
    public static final KeyMapping STORY = new KeyMapping("key.pinnacleofpower.story", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_PERIOD, "key.categories.pinnacleofpower");
    public static final KeyMapping WORKSHOP = new KeyMapping("key.pinnacleofpower.workshop", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.pinnacleofpower");
    public static final KeyMapping RIFT = new KeyMapping("key.pinnacleofpower.flourish", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.pinnacleofpower");
    public static final KeyMapping CAST = new KeyMapping("key.pinnacleofpower.cast", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.pinnacleofpower");
    public static final KeyMapping ALTERNATE = new KeyMapping("key.pinnacleofpower.alternate", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.pinnacleofpower");
    public static final KeyMapping NEXT = new KeyMapping("key.pinnacleofpower.next", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.pinnacleofpower");
    public static final KeyMapping PREV = new KeyMapping("key.pinnacleofpower.prev", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, "key.categories.pinnacleofpower");
    public static final KeyMapping SKILLS = new KeyMapping("key.pinnacleofpower.skills", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, "key.categories.pinnacleofpower");

    @Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ModBus {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(WeaponMotion.GUARD);
            e.register(WeaponMotion.MODE);
            e.register(WeaponMotion.STEP);
            e.register(WeaponMotion.HEAVY);
            e.register(WeaponMotion.KICK);
            e.register(CAST);
            e.register(HOOD);
            e.register(THROW);
            e.register(STORY);
            e.register(WORKSHOP);
            e.register(IGNITION);
            e.register(RIFT);
            e.register(NEXT);
            e.register(PREV);
            e.register(SKILLS);
            // Epic Fight also binds R to switch combat mode.
            if (Compat.epicFight()) e.register(ALTERNATE);
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(ModEntities.HOLOCAST.get(), HologramRenderer::new);
            e.registerEntityRenderer(ModEntities.METEOR.get(), MeteorRenderer::new);
            e.registerEntityRenderer(ModEntities.ASSASSIN.get(), AssassinRenderer::new);
            e.registerEntityRenderer(ModEntities.SABER_ORBIT.get(), SaberOrbitRenderer::new);
            e.registerEntityRenderer(ModEntities.RETURNING_SABER.get(), ReturningSaberRenderer::new);
            e.registerEntityRenderer(ModEntities.BOLT.get(), BoltRenderer::new);
            e.registerEntityRenderer(ModEntities.JETPACK_MISSILE.get(), com.pinnacle.pop.client.jetpack.JetpackMissileRenderer::new);
            for (var type : ModEntities.duelists()) e.registerEntityRenderer(type, DuelistRenderer::new);
            e.registerEntityRenderer(ModEntities.B2.get(), SuperDroidRenderer::new);
            e.registerEntityRenderer(ModEntities.B1.get(), DroidRenderer::new);
            e.registerEntityRenderer(ModEntities.EXAR_KUN.get(), ExarKunRenderer::new);
            e.registerEntityRenderer(ModEntities.BANE_SPIRIT.get(), BaneRenderer::new);
            e.registerEntityRenderer(ModEntities.MANDALORE_SPIRIT.get(), MandaloreRenderer::new);
            e.registerEntityRenderer(ModEntities.ASH_HOUND.get(), AshHoundRenderer::new);
            e.registerEntityRenderer(ModEntities.RANCOR.get(), RancorRenderer::new);
            e.registerEntityRenderer(ModEntities.TUSKEN.get(), TuskenRenderer::new);
            e.registerEntityRenderer(ModEntities.WARDEN.get(), PitWardenRenderer::new);
            e.registerEntityRenderer(ModEntities.MINER.get(), WookieeMinerRenderer::new);
            e.registerEntityRenderer(ModEntities.ACKLAY.get(), AcklayRenderer::new);
            e.registerEntityRenderer(ModEntities.DROIDEKA.get(), DroidekaRenderer::new);
            e.registerEntityRenderer(ModEntities.TEMPLE_JEDI.get(), TempleJediRenderer::new);
            e.registerEntityRenderer(ModEntities.CANTINA_MUSICIAN.get(), CantinaMusicianRenderer::new);
        }

        @SubscribeEvent
        public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
            e.registerLayerDefinition(DroidModel.LAYER, DroidModel::create);
        }

        @SubscribeEvent
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void addLayers(EntityRenderersEvent.AddLayers e) {
            for (String skin : new String[]{"default", "slim"}) {
                var living = e.getSkin(skin);
                if (living != null && living.getModel() instanceof net.minecraft.client.model.HumanoidModel<?>) {
                    ((net.minecraft.client.renderer.entity.LivingEntityRenderer) living).addLayer(
                            new com.pinnacle.pop.client.helmet.HelmetLayer((net.minecraft.client.renderer.entity.LivingEntityRenderer) living));
                    ((net.minecraft.client.renderer.entity.LivingEntityRenderer) living).addLayer(
                            new com.pinnacle.pop.client.jetpack.JetpackLayer((net.minecraft.client.renderer.entity.LivingEntityRenderer) living));
                    ((net.minecraft.client.renderer.entity.LivingEntityRenderer) living).addLayer(
                            new com.pinnacle.pop.client.DualBlasterLayer((net.minecraft.client.renderer.entity.LivingEntityRenderer) living));
                }
            }
            for (var type : java.util.List.of(
                    net.minecraft.world.entity.EntityType.ARMOR_STAND,
                    net.minecraft.world.entity.EntityType.ZOMBIE,
                    net.minecraft.world.entity.EntityType.SKELETON,
                    ModEntities.ASH.get(), ModEntities.TIDE.get(), ModEntities.SCOUT.get(),
                    ModEntities.JEDI_KNIGHT.get(), ModEntities.JEDI_MASTER.get(), ModEntities.SITH_LORD.get())) {
                var renderer = e.getRenderer((net.minecraft.world.entity.EntityType) type);
                if (renderer instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer<?, ?> living
                        && living.getModel() instanceof net.minecraft.client.model.HumanoidModel<?>) {
                    living.addLayer(new com.pinnacle.pop.client.helmet.HelmetLayer(living));
                    living.addLayer(new com.pinnacle.pop.client.jetpack.JetpackLayer(living));
                }
            }
        }

        @SubscribeEvent
        public static void overlays(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("power_hud", ClientEvents::renderHud);
        }
    }

    @Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static class ForgeBus {
        private static int gripTicks(Minecraft mc) {
            if(mc.player==null || mc.screen!=null || mc.player.getVehicle() instanceof Rancor || !ClientState.channelingSent ||
                    Powers.get(ClientState.selected)!=Powers.FORCE_CHOKE) return 0;
            return ForceVisuals.gripTicks(mc.player.getId());
        }

        @SubscribeEvent(priority=EventPriority.HIGHEST)
        public static void gripDistance(InputEvent.MouseScrollingEvent e) {
            if(gripTicks(Minecraft.getInstance())==0 || e.getScrollDelta()==0) return;
            e.setCanceled(true);
            Network.CH.sendToServer(e.getScrollDelta()>0?Maneuver.GRIP_NEAR:Maneuver.GRIP_FAR);
        }

        // Epic Fight consumes attack clicks before vanilla fires its interaction event.
        @SubscribeEvent(priority=EventPriority.HIGHEST)
        public static void gripMouse(InputEvent.MouseButton.Pre e) {
            var mc=Minecraft.getInstance();
            if(e.getAction()!=GLFW.GLFW_PRESS || !mc.options.keyAttack.matchesMouse(e.getButton()) || gripTicks(mc)==0) return;
            e.setCanceled(true);
            Network.CH.sendToServer(Maneuver.GRIP_THROW);
        }

        @SubscribeEvent(priority=EventPriority.HIGHEST)
        public static void attackKeys(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.START) return;
            var mc=Minecraft.getInstance();
            if (mc.player != null && mc.player.getVehicle() instanceof Rancor rancor)
                RancorControls.tick(mc, rancor);
            else if (gripTicks(mc)>0 && mc.options.keyAttack.consumeClick())
                Network.CH.sendToServer(Maneuver.GRIP_THROW);
        }

        @SubscribeEvent(priority=EventPriority.HIGHEST)
        public static void gripThrow(InputEvent.InteractionKeyMappingTriggered e) {
            var mc=Minecraft.getInstance();
            if(!e.isAttack() || mc.player==null) return;
            if(com.pinnacle.pop.entity.ReturningSaber.away(mc.player.getMainHandItem()) && gripTicks(mc)==0) {
                e.setSwingHand(false);
                e.setCanceled(true);
                return;
            }
            if(gripTicks(mc)==0) return;
            e.setSwingHand(false);
            e.setCanceled(true);
            Network.CH.sendToServer(Maneuver.GRIP_THROW);
        }

        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase == TickEvent.Phase.START) {
                CombatHud.tick(Minecraft.getInstance());
                return;
            }
            ClientState.fovPunch *= 0.8f;
            for (int i = 0; i < ClientState.cooldowns.length; i++) if (ClientState.cooldowns[i] > 0) ClientState.cooldowns[i]--;

            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) {
                ClientState.channelingSent = false;
                ClientState.channelFov = 0f;
                return;
            }
            if (mc.screen != null) {
                if (ClientState.channelingSent) {
                    if (Powers.get(ClientState.selected) == Powers.FORCE_SLING)
                        Network.CH.sendToServer(com.pinnacle.pop.net.Maneuver.CANCEL_SLING);
                    else Network.CH.sendToServer(new ChannelPacket(false));
                    ClientState.channelingSent = false;
                }
                return;
            }
            if (STORY.consumeClick()) { mc.player.connection.sendCommand("story"); return; }
            while (THROW.consumeClick()) {
                if (mc.player.getMainHandItem().getItem() instanceof com.pinnacle.pop.item.SaberItem)
                    Network.CH.sendToServer(Maneuver.SABER_THROW);
            }
            if (HOOD.consumeClick() && RobeScreen.control(mc)) return;
            while (IGNITION.consumeClick()) {
                if (mc.player.getMainHandItem().getItem() instanceof com.pinnacle.pop.item.SaberItem
                        || mc.player.getOffhandItem().getItem() instanceof com.pinnacle.pop.item.SaberItem)
                    Network.CH.sendToServer(com.pinnacle.pop.net.Maneuver.TOGGLE);
            }
            if (WORKSHOP.consumeClick() && (SaberWorkshop.open(mc) || com.pinnacle.pop.client.helmet.HelmetWorkshopScreen.open(mc))) return;
            if (SKILLS.consumeClick()) { mc.setScreen(new SkillTreeScreen()); return; }
            if (RIFT.consumeClick()) {
                if (!CombatHud.press(mc.player) && Compat.epicFight()
                        && com.pinnacle.pop.item.SaberItem.lit(mc.player.getMainHandItem()))
                    Network.CH.sendToServer(mc.player.isShiftKeyDown() ? Maneuver.RIFT : Maneuver.FINISH);
            }

            Power sel = Powers.count() > 0 ? Powers.get(ClientState.selected) : null;
            if (sel != null && sel.isChanneled()) {
                boolean tapped = false;
                while (CAST.consumeClick()) tapped = true;
                while (ALTERNATE.consumeClick()) tapped = true;
                boolean held = (CAST.isDown() || (Compat.epicFight() && ALTERNATE.isDown())) && !mc.player.isSpectator();
                // A quick press and release can both arrive between client ticks.
                if (sel == Powers.FORCE_SLING && tapped && !held && !ClientState.channelingSent && !mc.player.isSpectator())
                    Network.CH.sendToServer(new CastPacket());
                if (held != ClientState.channelingSent) {
                    Network.CH.sendToServer(new ChannelPacket(held));
                    ClientState.channelingSent = held;
                }
            } else {
                if (ClientState.channelingSent) {
                    Network.CH.sendToServer(new ChannelPacket(false));
                    ClientState.channelingSent = false;
                }
                while (CAST.consumeClick()) Network.CH.sendToServer(new CastPacket());
                while (ALTERNATE.consumeClick()) Network.CH.sendToServer(new CastPacket());
            }
            while (NEXT.consumeClick()) Network.CH.sendToServer(new CyclePacket(1));
            while (PREV.consumeClick()) Network.CH.sendToServer(new CyclePacket(-1));
        }

        // Telekinesis 1.0.8 pushes a pose in RenderLiving.Pre and pops it in Post.
        // A cancelled player render skips Post, leaving the preview's transform
        // on the GUI stack. Undo only that exact frame before Forge draws slots.
        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void inventoryPreview(ContainerScreenEvent.Render.Background event) {
            boolean creative = event.getContainerScreen() instanceof CreativeModeInventoryScreen;
            if (!creative && !(event.getContainerScreen() instanceof InventoryScreen)) return;
            var poses = event.getGuiGraphics().pose();
            if (poses.clear()) return;
            var matrix = poses.last().pose();
            float scale = creative ? 20f : 30f;
            if (Math.abs(matrix.m32() - 50f) < .001f && Math.abs(matrix.m00() + scale) < .001f
                    && net.minecraftforge.fml.ModList.get().isLoaded("telekinesis")) {
                poses.popPose();
            }
        }

        @SubscribeEvent
        public static void fov(ComputeFovModifierEvent e) {
            e.setNewFovModifier(e.getNewFovModifier() * (1f + ClientState.fovPunch + ClientState.channelFov));
        }

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void onRenderLiving(RenderLivingEvent.Pre<?, ?> e) {
            if (e.getEntity() instanceof Player p && VoxelSwarms.isPlayerHidden(p.getId())) e.setCanceled(true);
        }

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void onRenderPlayer(RenderPlayerEvent.Pre e) {
            if (VoxelSwarms.isPlayerHidden(e.getEntity().getId())) e.setCanceled(true);
            else WallFlip.render(e);
        }

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void onRenderHand(RenderHandEvent e) {
            var p = Minecraft.getInstance().player;
            if (p == null) return;
            if (VoxelSwarms.isPlayerHidden(p.getId())) { e.setCanceled(true); return; }
            if (WeaponMotion.scopeAmount(e.getPartialTick()) > 0.55f) { e.setCanceled(true); return; }
        }

        @SubscribeEvent
        public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
            if (e.side.isClient() && e.phase == TickEvent.Phase.START && e.player == Minecraft.getInstance().player) {
                VoxelSwarms.tickLocalMovement(e.player);
            }
        }
    }

    private static void renderHud(ForgeGui gui, GuiGraphics g, float partial, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || Powers.count() == 0
                || mc.screen instanceof FleetScreen || mc.screen instanceof BridgeControls || TransitView.crossing() || DeckView.watchingBattle(mc)
                || mc.player.getVehicle() instanceof com.pinnacle.pop.racing.Pod) return;
        if (mc.player.getVehicle() instanceof Rancor rancor) RancorControls.draw(mc, rancor, g, w, h, partial);
        else CombatHud.draw(mc, g, w, h);
        if (DuelCamera.inDuel(mc) || ClientState.unlocked == 0L) return;
        int grip=ForgeBus.gripTicks(mc);
        if(grip>0) {
            int center=w/2,base=h/2+19;
            g.fill(center-41,base-1,center+41,base+3,0xC00D0917);
            g.fill(center-40,base,center-40+grip,base+2,0xFFFF608B);
            g.drawCenteredString(mc.font, Component.translatable("force.pinnacleofpower.grip",
                    mc.options.keyAttack.getTranslatedKeyMessage()),center,base+6,0xFFFFDCE6);
        }
        int sel = Math.floorMod(ClientState.selected, Powers.count());
        Power power = Powers.get(sel);
        int cd = sel < ClientState.cooldowns.length ? ClientState.cooldowns[sel] : 0;

        if (InstinctFx.hud(g, w, h, power, partial)) return;
        boolean mend = power == Powers.EMERALD_LIGHTNING && ClientState.emeraldReady;
        String name = mend ? Component.translatable("force.pinnacleofpower.mend_ready").getString()
                : power.displayName().getString();
        ForceMeter.draw(g, mc.font, w, h, name, mend ? "" : power.discipline().getString(),
                ClientState.energy, ClientState.maxEnergy, power.cost, ClientState.powerColor(power),
                !mend && !ClientState.isUnlocked(sel), mend ? 0 : cd, mend);
    }
}
