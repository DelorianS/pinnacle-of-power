package com.pinnacle.pop.quest;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.mandalore.Mandalore;
import com.pinnacle.pop.net.CombatCue;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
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

import java.util.function.Consumer;

/** POP_CUE_PREVIEW=1 with -PinstinctTests runClient. Exercise real cast packets in a scratch world. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class CombatCuePreview {
    private static final boolean ON = System.getenv("POP_CUE_PREVIEW") != null;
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
            mc.createWorldOpenFlows().createFreshLevel("cue-preview-" + System.currentTimeMillis(),
                    new LevelSettings("Combat preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (time < 0 || mc.player == null || mc.level == null) return;
        if (++waited > 2400) throw new IllegalStateException("Combat preview stalled at tick " + time + " on " + mc.screen);
        if (waitingForServer) return;
        // Let the scheduled opening scene run once before replacing the story state.
        // Otherwise on a slow server it can pop over the journal halfway through a capture.
        if (time == 0) {
            if (!(mc.screen instanceof com.pinnacle.pop.client.ChronicleScreen)) return;
            mc.setScreen(null);
        }
        if (time>1 && (!mc.level.dimension().location().equals(Mandalore.WORLD) || mc.screen!=null)) return;
        mc.options.hideGui=true;
        mc.getToasts().clear();
        switch (++time) {
            case 1 -> server(p -> {
                PowerData.root(p).getCompound("chronicle").putString("stage","LEGACY");
                p.teleportTo(Galaxy.level(p.server,Mandalore.WORLD),.5,81,2.5,180,18);
            });
            case 65 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(p -> {
                    var world=p.serverLevel();
                    for (int i=-1;i<=1;i++) {
                        Husk target=EntityType.HUSK.create(world);
                        target.moveTo(.5+i*2,81,-1.5+Math.abs(i),0,0);
                        target.setNoAi(true);
                        world.addFreshEntity(target);
                    }
                });
            }
            case 96 -> cast(Technique.SHELTER);
            case 100,104,108,112,116,120 -> shot("ward-"+time);
            case 127 -> cast(Technique.DRAIN);
            case 131,134,137,140 -> shot("drain-"+time);
            case 150 -> cast(Technique.TRACE);
            case 155,159,165 -> shot("scan-"+time);
            case 175 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                server(p -> p.teleportTo(p.serverLevel(),.5,81,2.5,180,-16));
            }
            case 187 -> cast(Technique.FOCUS);
            case 193,198,203 -> shot("focus-"+time);
            case 215 -> server(p -> new com.pinnacle.pop.power.impl.FrostNova().cast(p,p.serverLevel()));
            case 219,222,226 -> shot("frost-"+time);
            case 235 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                server(p -> p.teleportTo(p.serverLevel(),.5,81,2.5,180,8));
            }
            case 245 -> cast(Technique.SHELTER);
            case 250,254,260 -> shot("first-"+time);
            case 270 -> cast(Technique.DRAIN);
            case 276,280 -> shot("return-"+time);
            case 289 -> server(p -> new com.pinnacle.pop.power.impl.StasisField().cast(p,p.serverLevel()));
            case 303 -> shot("stasis");
            case 312 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(p -> p.teleportTo(p.serverLevel(),.5,81,2.5,90,18));
            }
            case 327 -> cast(Technique.TRIAGE);
            case 333,337 -> shot("side-"+time);
            case 349 -> cast(Technique.VEIL);
            case 354 -> shot("veil");
            case 368 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                server(p -> {
                    p.removeAllEffects();
                    p.teleportTo(p.serverLevel(),.5,81,2.5,180,8);
                });
            }
            case 380,382,384,386,388,390 -> server(p -> {
                for (var mob:p.serverLevel().getEntitiesOfClass(Husk.class,p.getBoundingBox().inflate(9)))
                    CombatCue.READ.guard(mob,.45,0xFF5522);
            });
            case 385 -> shot("guard");
            case 401 -> cast(Technique.STAND);
            case 405 -> shot("repulse");
            case 420 -> cast(Technique.SIGNAL);
            case 426 -> shot("rally");
            case 442 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                cast(Technique.BREAKAWAY);
            }
            case 447 -> shot("wake");
            case 463 -> { mc.options.setCameraType(CameraType.FIRST_PERSON); mc.options.hideGui=false; mc.stop(); }
            default -> { }
        }
    }

    private static void cast(Technique art) {
        server(p -> {
            var data=Quests.data(p);
            var tag=new net.minecraft.nbt.CompoundTag();
            tag.putBoolean(art.quest.name(),true);
            data.put("claimed",tag);
            data.remove("fieldArtReady");
            p.setHealth(12);
            if (!Technique.equip(p,art.quest) || !Technique.activate(p))
                throw new IllegalStateException("Could not cast "+art);
        });
    }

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
        Screenshot.grab(mc.gameDirectory, "cue-" + name + ".png", mc.getMainRenderTarget(), c -> {});
    }

    private CombatCuePreview() {}
}
