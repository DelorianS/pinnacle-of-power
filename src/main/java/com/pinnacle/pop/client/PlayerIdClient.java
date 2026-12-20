package com.pinnacle.pop.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.OpenPlayerIdPacket;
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

/** Client wiring for the Player ID keybind and opening the holographic card screen. */
public final class PlayerIdClient {
    public static final KeyMapping OPEN_ID = new KeyMapping(
            "key.pinnacleofpower.player_id", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, "key.categories.pinnacleofpower");

    public static void open(PlayerIdentity.Snapshot snapshot) {
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.55f, 0.22f));
        mc.setScreen(mc.player != null && snapshot.playerId().equals(mc.player.getUUID())
                ? new DatapadScreen(snapshot) : new PlayerIdScreen(snapshot));
    }

    @Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class IdSetup {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(OPEN_ID);
        }
    }

    @Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static class IdTicks {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            Minecraft mc = Minecraft.getInstance();
            if (e.phase != TickEvent.Phase.END || mc.player == null || mc.screen != null) return;
            boolean pressed = false;
            while (OPEN_ID.consumeClick()) pressed = true;
            if (pressed) Network.CH.sendToServer(new OpenPlayerIdPacket(-1));
        }
    }

    private PlayerIdClient() {}
}
