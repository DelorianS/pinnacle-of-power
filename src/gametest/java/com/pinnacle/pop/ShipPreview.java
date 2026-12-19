package com.pinnacle.pop;

import com.pinnacle.pop.client.GalaxyScreen;
import com.pinnacle.pop.client.SpaceClient;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.net.ConsoleAction;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Credits;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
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

import java.util.function.Consumer;

/**
 * Scripted client flight that writes screenshots to run/screenshots. Set POP_SHIP_PREVIEW to a world id, such as
 * ad_astra:moon, and run {@code gradlew -PinstinctTests -PworldMods=<folder> runClient}.
 */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class ShipPreview {
    private static final String TARGET = System.getenv("POP_SHIP_PREVIEW");
    private static int time = -1;
    private static double startY, startX, startZ;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (TARGET == null || e.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        if (time < 0 && mc.screen instanceof TitleScreen) {
            time = 0;
            mc.createWorldOpenFlows().createFreshLevel("ship-preview-" + System.currentTimeMillis(),
                    new LevelSettings("Ship preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions());
            return;
        }
        if (time < 0 || mc.player == null || mc.level == null) return;
        Starship ship = mc.player.getVehicle() instanceof Starship s ? s : null;
        switch (++time) {
            case 60 -> server(p -> {
                p.serverLevel().setDayTime(3000);
                Credits.set(p, 5000);
                Starship made = ModEntities.STARSHIP.get().create(p.serverLevel());
                made.moveTo(p.getX(), p.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                        p.getBlockX(), p.getBlockZ()) + 1, p.getZ(), 0, 0);
                p.serverLevel().addFreshEntity(made);
                p.teleportTo(p.serverLevel(), made.getX() + 5, made.getY() + 2.5, made.getZ() + 5.5, 138, 20);
                p.getAbilities().mayfly = p.getAbilities().flying = true;
                p.onUpdateAbilities();
            });
            case 120 -> mc.options.hideGui = true;
            case 130 -> shot("1-front");
            case 135 -> server(p -> p.teleportTo(p.serverLevel(), p.getX(), p.getY() + 1.5, p.getZ() - 10, 48, 28));
            case 160 -> shot("2-rear");
            case 162 -> {
                mc.options.hideGui = false;
                server(p -> {
                    p.getAbilities().mayfly = p.getAbilities().flying = false;
                    p.onUpdateAbilities();
                    p.serverLevel().getEntitiesOfClass(Starship.class, p.getBoundingBox().inflate(30)).forEach(s -> p.startRiding(s, true));
                });
            }
            case 180 -> {
                note("boarded " + (ship != null));
                startY = mc.player.getY(); startX = mc.player.getX(); startZ = mc.player.getZ();
                mc.options.keyJump.setDown(true);
            }
            case 240 -> { mc.options.keyJump.setDown(false); mc.options.keyUp.setDown(true); mc.player.setXRot(4); note("climb " + (mc.player.getY() - startY)); }
            case 300 -> shot("3-cockpit");
            case 305 -> { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); mc.player.setYRot(mc.player.getYRot() + 100); }
            case 318 -> shot("4-banking");
            case 340 -> {
                mc.options.keyUp.setDown(false);
                note("travelled " + Math.hypot(mc.player.getX() - startX, mc.player.getZ() - startZ));
                SpaceClient.send(new ConsoleAction(ConsoleAction.Kind.MAP));
            }
            case 360 -> { if (mc.screen instanceof GalaxyScreen map) map.select(new ResourceLocation(TARGET)); }
            case 370 -> { note("screen " + mc.screen); shot("5-map"); }
            case 372 -> { for (int i = 0; i < 6; i++) if (mc.screen != null) mc.screen.mouseScrolled(mc.getWindow().getGuiScaledWidth() * .35, mc.getWindow().getGuiScaledHeight() / 2d, -1); }
            case 380 -> shot("6-map-wide");
            case 382 -> SpaceClient.send(new ConsoleAction(ConsoleAction.Kind.EXCHANGE));
            case 400 -> shot("7-exchange");
            case 402 -> {
                mc.setScreen(null);
                SpaceClient.send(new ConsoleAction(ConsoleAction.Kind.LAUNCH, new ResourceLocation(TARGET), 0));
            }
            case 455 -> shot("8-jump");
            case 640 -> {
                note("arrived " + mc.level.dimension().location() + " aboard " + (ship != null) + " y " + mc.player.getY() + " credits " + SpaceClient.balance());
                mc.player.setXRot(18);
            }
            case 650 -> shot("9-arrival");
            case 655 -> { mc.options.keyUp.setDown(true); mc.player.setXRot(60); }
            case 860 -> {
                mc.options.keyUp.setDown(false);
                note("descended to " + mc.player.getY() + " health " + mc.player.getHealth() + " ground " + (ship != null && ship.onGround()));
                shot("10-landed");
            }
            case 880 -> { note("finished"); mc.stop(); }
            default -> {}
        }
    }

    private static void server(Consumer<ServerPlayer> action) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().get(0)));
    }

    private static void shot(String name) {
        var mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, "ship-" + name + ".png", mc.getMainRenderTarget(), c -> {});
    }

    private static void note(String text) { org.slf4j.LoggerFactory.getLogger("ShipPreview").info("SHIP {}", text); }

    private ShipPreview() {}
}
