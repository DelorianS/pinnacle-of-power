package com.pinnacle.pop.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.StandingPacket;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Client state cache, keybind, and screen controller for the Galactic Standing & Species Registry. */
public final class StandingClient {
    public static final KeyMapping OPEN_STANDING = new KeyMapping(
            "key.pinnacleofpower.standing", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, "key.categories.pinnacleofpower");

    private static GalacticProfile.Snapshot latest;

    private StandingClient() {}

    public static GalacticProfile.Snapshot latest() {
        return latest;
    }

    public static void requestOpen() {
        Network.CH.sendToServer(new StandingPacket(StandingPacket.Action.OPEN, ""));
    }

    public static void receive(GalacticProfile.Snapshot snapshot, boolean openScreen) {
        latest = snapshot;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof StandingScreen screen) {
            screen.update(snapshot);
        } else if (openScreen) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.48f, 0.22f));
            mc.setScreen(new StandingScreen(snapshot));
        }
    }

    @Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    // Forge 1.20.1 generates handlers from the package, simple class name and method.
    // Keep both names distinct from ClientEvents so neither keys nor client ticks alias.
    public static class StandingKeyRegistration {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(OPEN_STANDING);
        }
    }

    @Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static class StandingInput {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            Minecraft mc = Minecraft.getInstance();
            if (e.phase != TickEvent.Phase.END || mc.player == null || mc.screen != null) return;
            boolean pressed = false;
            while (OPEN_STANDING.consumeClick()) pressed = true;
            if (pressed) requestOpen();
        }
    }
}
