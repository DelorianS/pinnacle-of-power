package com.pinnacle.pop.quest;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.OpenPlayerIdPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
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
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/**
 * Clicks through the quest menu in a scratch world and writes run/screenshots/quest-*.png, then quits.
 * Set POP_QUEST_PREVIEW=1 and run {@code gradlew -PinstinctTests runClient}.
 */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class QuestPreview {
    private static final boolean ON = System.getenv("POP_QUEST_PREVIEW") != null;
    private static int time = -1;

    @SubscribeEvent public static void previewTick(TickEvent.ClientTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        if (time < 0 && mc.screen instanceof TitleScreen) {
            time = 0;
            mc.getWindow().setWindowed(1280, 720);
            mc.createWorldOpenFlows().createFreshLevel("quest-preview-" + System.currentTimeMillis(),
                    new LevelSettings("Quest preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (time < 0 || mc.player == null || mc.level == null) return;
        switch (++time) {
            case 40 -> server(p -> {
                Quests.complete(p, Quest.FACE_ON_FILE);
                Quests.complete(p, Quest.CALL_OF_KYBER);
                for (int i = 0; i < 4; i++) Quests.record(p, Deed.BATTLE_DROID);
            });
            case 50 -> Network.CH.sendToServer(new OpenPlayerIdPacket(-1));
            case 70 -> shot("id");
            // Through the real button, so its hit box is checked too
            case 72 -> clickCard(mc, 82, 161);
            case 90 -> shot("menu");
            case 91 -> key(GLFW.GLFW_KEY_F);
            case 92 -> { key(GLFW.GLFW_KEY_DOWN); key(GLFW.GLFW_KEY_DOWN); key(GLFW.GLFW_KEY_DOWN); key(GLFW.GLFW_KEY_DOWN); }
            case 96 -> shot("ready");
            case 110 -> { key(GLFW.GLFW_KEY_E); key(GLFW.GLFW_KEY_E); }
            case 116 -> { key(GLFW.GLFW_KEY_DOWN); key(GLFW.GLFW_KEY_DOWN); key(GLFW.GLFW_KEY_DOWN); key(GLFW.GLFW_KEY_F); }
            case 126 -> shot("world");
            case 128 -> mc.screen.mouseClicked(mc.screen.width / 15 + 20, mc.screen.height - 12, 0);
            case 134 -> shot("overview");
            case 136 -> { key(GLFW.GLFW_KEY_E); key(GLFW.GLFW_KEY_E); }
            case 142 -> shot("done");
            case 144 -> { mc.options.guiScale().set(2); mc.resizeDisplay(); key(GLFW.GLFW_KEY_Q); key(GLFW.GLFW_KEY_Q); key(GLFW.GLFW_KEY_Q); key(GLFW.GLFW_KEY_Q); }
            case 150 -> shot("scale2");
            case 152 -> { mc.options.guiScale().set(4); mc.resizeDisplay(); }
            case 158 -> shot("scale4");
            case 160 -> { mc.options.guiScale().set(0); mc.resizeDisplay(); mc.setScreen(null); }
            case 166 -> shot("hud");
            // Facing west and south of the arena, so the arrow should point right and read about 100m
            case 170 -> server(p -> {
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                p.teleportTo(com.pinnacle.pop.space.Galaxy.level(p.server, Quest.PETRANAKI_SANDS.place.world()), .5, 130, 100.5, 90, 10);
                Quests.track(p, Quest.PETRANAKI_SANDS);
            });
            case 300 -> shot("arrow");
            case 304 -> mc.stop();
            default -> { }
        }
    }

    private static void clickCard(Minecraft mc, int x, int y) {
        int w = mc.screen.width, h = mc.screen.height;
        float s = Math.min(1f, Math.min((w - 24f) / 340, (h - 34f) / 196));
        mc.screen.mouseClicked((w - 340 * s) / 2 + x * s, (h - 196 * s) / 2 + y * s, 0);
    }

    private static void key(int code) { Minecraft.getInstance().screen.keyPressed(code, 0, 0); }

    private static void server(Consumer<ServerPlayer> action) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().get(0)));
    }

    private static void shot(String name) {
        var mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, "quest-" + name + ".png", mc.getMainRenderTarget(), c -> {});
    }

    private QuestPreview() {}
}
