package com.pinnacle.pop;

import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** POP_BESPIN_PREVIEW=1 with -PinstinctTests runClient opens a fresh, playable Cloud City tour. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class BespinPreview {
    private static final String NAME = "Cloud City " + System.currentTimeMillis();
    private static boolean done = !"1".equals(System.getenv("POP_BESPIN_PREVIEW"));
    private static boolean started, requested, pause;
    private static int ticks;

    @SubscribeEvent
    public static void preview(TickEvent.ClientTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (!started) {
            if (!(mc.screen instanceof TitleScreen) || mc.getOverlay()!=null) return;
            started = true;
            pause = mc.options.pauseOnLostFocus;
            mc.options.pauseOnLostFocus = false;
            mc.getWindow().setWindowed(1280,720);
            mc.createWorldOpenFlows().createFreshLevel(NAME,
                    new LevelSettings(NAME,GameType.CREATIVE,false,Difficulty.PEACEFUL,true,
                            new GameRules(),WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47,false,false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET)
                            .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        var server = mc.getSingleplayerServer();
        if (server==null || mc.player==null || mc.level==null || mc.screen!=null
                || !NAME.equals(server.getWorldData().getLevelName())) return;
        if (!requested) {
            requested = true;
            var id = mc.player.getUUID();
            server.execute(() -> {
                var visitor = server.getPlayerList().getPlayer(id);
                var city = Galaxy.level(server,Bespin.WORLD);
                if (visitor!=null && city!=null) {
                    visitor.teleportTo(city,-4.5,Bespin.STREET,36.5,-172,-10);
                    visitor.resetFallDistance();
                }
            });
        }
        if (mc.level.dimension().location().equals(Bespin.WORLD) && ++ticks>=140) {
            done = true;
            mc.options.pauseOnLostFocus = pause;
            Screenshot.grab(mc.gameDirectory,"bespin-arrival.png",mc.getMainRenderTarget(),message -> {});
        }
    }

    private BespinPreview() {}
}
