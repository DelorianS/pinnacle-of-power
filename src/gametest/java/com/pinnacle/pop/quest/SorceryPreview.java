package com.pinnacle.pop.quest;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.mandalore.Mandalore;
import com.pinnacle.pop.power.PowerManager;
import com.pinnacle.pop.power.Powers;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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

/** POP_SORCERY_PREVIEW=1 with -PinstinctTests runClient. Exercise real cast packets in a scratch world. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class SorceryPreview {
    private static final boolean ON = System.getenv("POP_SORCERY_PREVIEW") != null;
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
            mc.createWorldOpenFlows().createFreshLevel("sorcery-preview-" + System.currentTimeMillis(),
                    new LevelSettings("Sorcery preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (time < 0 || mc.player == null || mc.level == null) return;
        if (++waited > 2400) throw new IllegalStateException("Sorcery preview stalled at tick " + time + " on " + mc.screen);
        if (waitingForServer) return;
        // Let the scheduled opening scene run once before replacing the story state.
        // Otherwise on a slow server it can pop over the journal halfway through a capture.
        if (time == 0) {
            if (!(mc.screen instanceof com.pinnacle.pop.client.ChronicleScreen)) return;
            mc.setScreen(null);
        }
        if (time>1 && (!mc.level.dimension().location().equals(Mandalore.WORLD) || mc.screen!=null)) return;
        mc.options.hideGui=!(time>=116 && time<146);
        mc.getToasts().clear();
        switch (++time) {
            case 1 -> server(p -> {
                PowerData.root(p).getCompound("chronicle").putString("stage","LEGACY");
                p.teleportTo(Galaxy.level(p.server,Mandalore.WORLD),.5,81,2.5,180,18);
            });
            case 65 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                server(p -> {
                    PowerData.root(p).getCompound("chronicle").putBoolean("sorcery",true);
                    PowerData.setMaxMana(p,200);
                    p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,1800,0,false,false,false));
                    p.getInventory().selected=8;
                    p.setYBodyRot(180);
                    p.teleportTo(p.serverLevel(),.5,81,2.5,180,-10);
                });
            }
            case 79 -> server(p -> p.setYBodyRot(180));
            case 84 -> cast("frost_nova");
            case 87,90,94,98,104 -> shot("frost-"+time);
            case 106 -> server(PowerManager::cast); // rejected on cooldown
            case 112 -> shot("rejected");
            case 116 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                server(p -> p.teleportTo(p.serverLevel(),.5,81,2.5,180,12));
            }
            case 126 -> cast("chain_lightning");
            case 129,132,137 -> shot("chain-"+time);
            case 146 -> {
                if ("hands".equals(System.getenv("POP_SORCERY_PREVIEW"))) {
                    mc.options.hideGui=false;
                    mc.stop();
                    return;
                }
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(p -> p.teleportTo(p.serverLevel(),.5,81,2.5,180,0));
            }
            case 157 -> cast("blink_step");
            case 161 -> shot("blink");
            case 167 -> cast("voxel_swarm");
            case 173,180,187 -> shot("swarm-"+time);
            case 209 -> server(p -> p.teleportTo(p.serverLevel(),.5,81,2.5,180,28));
            case 220 -> cast("gravity_slam");
            case 225,239,248,254,261 -> shot("slam-"+time);
            case 285 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                server(p -> p.teleportTo(p.serverLevel(),.5,81,2.5,180,5));
            }
            case 301 -> cast("meteor_call");
            case 310 -> server(p -> p.teleportTo(p.serverLevel(),.5,81,2.5,180,-20));
            case 335 -> server(p -> p.teleportTo(p.serverLevel(),.5,81,2.5,180,0));
            case 308,327,332,334,337,341,346,359 -> shot("meteor-"+time);
            case 382 -> server(p -> p.teleportTo(p.serverLevel(),.5,81,2.5,125,5));
            case 400 -> cast("starfall_lance");
            case 411,431,449,475,548 -> shot("starfall-"+time);
            case 591 -> server(p -> p.teleportTo(p.serverLevel(),.5,81,2.5,225,4));
            case 609 -> cast("event_horizon");
            case 620 -> server(p -> p.teleportTo(p.serverLevel(),.5,81,2.5,225,-10));
            case 634,680,754,766,780,798 -> shot("horizon-"+time);
            case 835 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(p -> p.teleportTo(p.serverLevel(),.5,81,2.5,180,16));
            }
            case 851 -> cast("stasis_field");
            case 857,885 -> shot("stasis-"+time);
            case 951 -> cast("voxel_legion");
            case 957,971,995 -> shot("legion-"+time);
            case 1085 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                server(p -> p.teleportTo(p.serverLevel(),.5,81,2.5,180,-12));
            }
            case 1102 -> cast("vampiric_surge");
            case 1107,1124 -> shot("surge-"+time);
            case 1270 -> cast("silver_instinct");
            case 1275,1281,1297 -> shot("instinct-"+time);
            case 1310 -> { mc.options.setCameraType(CameraType.FIRST_PERSON); mc.options.hideGui=false; mc.stop(); }
            default -> {
                // Keep captures close to the server timeline even on a heavily loaded client.
                if (time > 65 && time % 4 == 0) server(p -> {});
            }
        }
    }

    private static void cast(String id) {
        server(p -> {
            var power=Powers.byId(id);
            PowerData.setUnlocked(p,power,true);
            PowerData.setSelected(p,Powers.indexOf(power));
            PowerData.setMana(p,200);
            PowerManager.cast(p);
            if (PowerData.cooldownLeft(p,power)==0)
                throw new IllegalStateException("Preview cast failed for "+id+" at "+p.position());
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
        Screenshot.grab(mc.gameDirectory, "sorcery-" + name + ".png", mc.getMainRenderTarget(), c -> {});
    }

    private SorceryPreview() {}
}
