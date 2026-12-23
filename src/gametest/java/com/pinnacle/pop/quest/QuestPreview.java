package com.pinnacle.pop.quest;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.OpenPlayerIdPacket;
import com.pinnacle.pop.power.PowerData;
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
    private static int time = -1, waited;
    private static volatile boolean waitingForServer;

    @SubscribeEvent public static void previewTick(TickEvent.ClientTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        if (time < 0 && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            time = 0;
            mc.getWindow().setWindowed(1280, 720);
            mc.createWorldOpenFlows().createFreshLevel("quest-preview-" + System.currentTimeMillis(),
                    new LevelSettings("Quest preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (time < 0 || mc.player == null || mc.level == null) return;
        if (++waited > 2400) throw new IllegalStateException("Quest preview stalled at tick " + time + " on " + mc.screen);
        if (waitingForServer) return;
        // Let the scheduled opening scene run once before replacing the story state.
        // Otherwise on a slow server it can pop over the journal halfway through a capture.
        if (time == 0) {
            if (!(mc.screen instanceof com.pinnacle.pop.client.ChronicleScreen)) return;
            mc.setScreen(null);
        }
        if (time == 97 && (mc.screen==null || !mc.screen.getClass().getSimpleName().equals("DatapadScreen"))) return;
        if (time >= 113 && time < 280 && !(mc.screen instanceof com.pinnacle.pop.client.QuestScreen)) return;
        switch (++time) {
            case 40 -> server(p -> {
                // Set up a Knight after the Peaceful rescue.
                var story = PowerData.root(p).getCompound("chronicle");
                story.putString("stage", "LIGHT");
                story.putInt("echoes", 3);
                story.putBoolean("rescue", true);
                var trials = new net.minecraft.nbt.CompoundTag();
                trials.putString("stage", "DEFENCE");
                PowerData.root(p).put("jedi_trials", trials);
                Quests.refresh(p);
                for (var q : Route.JEDI.beats) if (q != Quest.STORM_OVER_KAMINO) Quests.claim(p, q);
                Quests.complete(p, Quest.FACE_ON_FILE);
                for (int i = 0; i < 4; i++) Quests.record(p, Deed.BATTLE_DROID);
            });
            case 78 -> {
                mc.options.guiScale().set(0);
                mc.resizeDisplay();
                Network.CH.sendToServer(new OpenPlayerIdPacket(-1));
            }
            case 98 -> shot("id");
            // Use the datapad shortcut for the second entry.
            case 100 -> key(GLFW.GLFW_KEY_2);
            case 114 -> shot("vigil");
            case 118 -> key(GLFW.GLFW_KEY_UP);
            case 125 -> shot("jedi");
            case 129 -> key(GLFW.GLFW_KEY_F);
            case 146 -> server(p -> {
                PowerData.root(p).getCompound("chronicle").putString("stage","HUNTER");
                PowerData.root(p).getCompound("hunter_ledger").putInt("wins",2);
                Quests.refresh(p);
                Quests.claim(p,Quest.SIGN_THE_LEDGER);
                Quests.claim(p,Quest.FIRST_FEE);
            });
            case 164 -> key(GLFW.GLFW_KEY_E);
            case 176 -> shot("hunter");
            case 181 -> server(p -> {
                PowerData.root(p).getCompound("chronicle").putString("stage","SITH");
                Quests.refresh(p);
                Quests.claim(p,Quest.ASHFALL);
                Quests.record(p,Deed.CHOKE);
                Quests.record(p,Deed.CRUSH);
            });
            case 199 -> key(GLFW.GLFW_KEY_E);
            case 211 -> shot("sith");
            case 215 -> key(GLFW.GLFW_KEY_E);
            case 221 -> shot("world");
            case 222 -> mc.screen.mouseClicked(mc.screen.width / 15 + 20, mc.screen.height - 12, 0);
            case 227 -> shot("overview");
            case 230 -> { key(GLFW.GLFW_KEY_E); key(GLFW.GLFW_KEY_E); }
            case 236 -> shot("done");
            case 240 -> server(p -> {
                PowerData.root(p).getCompound("chronicle").putString("stage","MASTER");
                Quests.refresh(p);
                Quests.claim(p,Quest.LAST_VIGIL);
            });
            case 246 -> { for (int i=0; i<6; i++) key(GLFW.GLFW_KEY_Q); }
            case 252 -> shot("gear");
            case 254 -> { for (int i=0;i<5;i++) key(GLFW.GLFW_KEY_DOWN); }
            case 257 -> shot("crown");
            case 258 -> { mc.options.guiScale().set(2); mc.resizeDisplay(); key(GLFW.GLFW_KEY_E); }
            case 265 -> shot("scale2");
            case 268 -> { mc.options.guiScale().set(4); mc.resizeDisplay(); }
            case 272 -> key(GLFW.GLFW_KEY_Q);
            case 276 -> shot("gear-small");
            case 278 -> key(GLFW.GLFW_KEY_E);
            case 280 -> { key(GLFW.GLFW_KEY_F); mc.options.guiScale().set(0); mc.resizeDisplay(); mc.setScreen(null); }
            case 292 -> shot("hud");
            // Facing west and south of the arena, so the arrow should point right and read about 100m
            case 300 -> server(p -> {
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                p.teleportTo(com.pinnacle.pop.space.Galaxy.level(p.server, Quest.PETRANAKI_SANDS.place.world()), .5, 130, 100.5, 90, 10);
                Quests.track(p, Quest.PETRANAKI_SANDS);
            });
            case 420 -> shot("arrow");
            case 426 -> mc.stop();
            default -> { }
        }
    }

    private static void key(int code) { Minecraft.getInstance().screen.keyPressed(code, 0, 0); }

    private static void server(Consumer<ServerPlayer> action) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        waitingForServer = true;
        server.execute(() -> {
            action.accept(server.getPlayerList().getPlayers().get(0));
            waitingForServer = false;
        });
    }

    private static void shot(String name) {
        var mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, "quest-" + name + ".png", mc.getMainRenderTarget(), c -> {});
    }

    private QuestPreview() {}
}
