package com.pinnacle.pop;

import com.pinnacle.pop.client.GalaxyScreen;
import com.pinnacle.pop.client.SpaceClient;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.net.ConsoleAction;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.FlightAttitude;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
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
 * ad_astra:moon, "tern" / "manual" for a shuttle flight, or "fighters" for the six native hulls, and run {@code gradlew -PinstinctTests -PworldMods=<folder> runClient}.
 */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class ShipPreview {
    private static final String TARGET = System.getenv("POP_SHIP_PREVIEW");
    private static final boolean FIGHTERS = "fighters".equals(TARGET);
    private static final Starship.Hull[] LINEUP = {Starship.Hull.Y_WING, Starship.Hull.N1, Starship.Hull.UMBARAN,
            Starship.Hull.Z95, Starship.Hull.ARC_170, Starship.Hull.DELTA_7B};
    private static int fighter, chargeFrame;
    private static final int[] CHARGE_AT = {60, 45, 26, 7};
    private static final boolean MANUAL = "manual".equals(TARGET);
    private static final boolean SHUTTLE = "tern".equals(TARGET) || MANUAL;
    private static int time = -1, elapsed;
    private static double startY, startX, startZ;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (TARGET == null || e.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        if (++elapsed > 3000) { note("preview timeout"); mc.stop(); return; }
        if (time < 0 && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            time = 0;
            mc.createWorldOpenFlows().createFreshLevel("ship-preview-" + System.currentTimeMillis(),
                    new LevelSettings("Ship preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(SHUTTLE || FIGHTERS ? WorldPresets.FLAT : WorldPresets.NORMAL).value().createWorldDimensions());
            return;
        }
        if (time < 0 || mc.player == null || mc.level == null) return;
        Starship ship = mc.player.getVehicle() instanceof Starship s ? s : null;
        if (FIGHTERS) {
            fighters(mc, ship);
            return;
        }
        if (SHUTTLE) {
            tern(mc, ship);
            return;
        }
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

    private static void fighters(Minecraft mc, Starship ship) {
        mc.setWindowActive(true);
        if (mc.screen instanceof com.pinnacle.pop.client.ChronicleScreen
                || mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (mc.screen != null || mc.player.tickCount < 100) return;
        var hull = LINEUP[fighter];
        var look = InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_GRAVE_ACCENT);
        String name = hull.item.getPath();
        if (time == 0) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            note("Boarding " + name);
            server(p -> {
                if (p.getVehicle() instanceof Starship previous) {
                    p.stopRiding();
                    previous.discard();
                }
                var level = p.serverLevel();
                level.setDayTime(2500);
                var made = ModEntities.STARSHIP.get().create(level);
                made.setHull(hull);
                if (hull == LINEUP[0]) {
                    startX = p.getX();
                    startZ = p.getZ();
                }
                made.moveTo(startX, 155, startZ, 0, 0);
                level.addFreshEntity(made);
                p.teleportTo(level, made.getX(), made.getY(), made.getZ(), 0, 0);
                p.startRiding(made, true);
            });
            time++;
            return;
        }
        if (ship == null || ship.model() != hull) return;
        if (time == 92) {
            if (mc.level.dimension().location().equals(com.pinnacle.pop.city.Coruscant.CITY)) {
                time++; // Only report the arrival once, even if several ticks run before shutdown.
                note("finished " + ship.model() + " in " + mc.level.dimension().location());
                mc.options.hideGui = false;
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.stop();
            } else if (chargeFrame < CHARGE_AT.length && ship.jumpTicks() > 0 && ship.jumpTicks() <= CHARGE_AT[chargeFrame]) {
                note("Ring charge " + ship.jumpTicks());
                shot(name + "-charge-" + CHARGE_AT[chargeFrame++]);
            }
            return;
        }
        if (time < 49) {
            mc.player.setXRot(0);
            mc.player.setYRot(0);
        }
        mc.options.keyUp.setDown(time >= 18 && time < 62);
        switch (++time) {
            case 10 -> shot(name + "-cockpit");
            case 11 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 17 -> shot(name + "-idle");
            case 24, 29, 34, 40 -> {
                if (hull == Starship.Hull.ARC_170) shot(name + "-deploy-" + time);
            }
            case 45 -> {
                note(name + " speed " + ship.getDeltaMovement().length() + " power " + ship.power);
                shot(name + "-cruise");
            }
            case 46 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                KeyMapping.set(look, true);
            }
            case 49 -> { mc.player.setYRot(-36); mc.player.setXRot(-21); }
            case 60 -> shot(name + "-front");
            case 62 -> {
                KeyMapping.set(look, false);
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            case 69, 77, 90 -> {
                if (hull == Starship.Hull.ARC_170) shot(name + "-fold-" + time);
            }
            case 92 -> {
                if (fighter + 1 < LINEUP.length) {
                    fighter++;
                    time = 0;
                } else server(p -> {
                    Credits.set(p, 5000);
                    var active = (Starship)p.getVehicle();
                    var error = active.plot(p, com.pinnacle.pop.city.Coruscant.CITY);
                    note(error == null ? "Ring jump started" : error.getString());
                });
            }
            default -> {}
        }
    }

    private static void tern(Minecraft mc, Starship ship) {
        mc.setWindowActive(true);
        var player = mc.player;
        if (mc.screen instanceof com.pinnacle.pop.client.ChronicleScreen) {
            mc.setScreen(null);
            return;
        }
        if (mc.screen != null || !mc.level.dimension().location().getPath().equals("tatooine") || time == 21 && ship == null) return;
        if (time < 20 && player.tickCount < 110) return;
        if (time >= 55 && time < 200) mc.options.keyUp.setDown(true);
        if (++time % 10 == 0 && ship != null) note("Tern " + time + " " + ship.position()
                + " bank " + ship.bank(1) + " pitch " + ship.loop(1) + " view " + player.getYRot());
        if (MANUAL && time > 55 && ship != null) {
            manual(mc, ship);
            return;
        }
        switch (time) {
            case 20 -> {
                mc.options.hideGui = true;
                server(p -> {
                    p.serverLevel().setDayTime(3000);
                    Starship made = ModEntities.STARSHIP.get().create(p.serverLevel());
                    made.setHull(Starship.Hull.TERN);
                    made.moveTo(p.getX(), 150, p.getZ(), 0, 0);
                    p.serverLevel().addFreshEntity(made);
                    p.teleportTo(p.serverLevel(), made.getX(), made.getY(), made.getZ(), 0, 0);
                    p.startRiding(made, true);
                });
            }
            case 55 -> { player.setYRot(0); player.setXRot(0); mc.options.keyUp.setDown(true); }
            case 85 -> shot("tern-bridge");
            case 86 -> KeyMapping.set(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_GRAVE_ACCENT), true);
            case 90 -> { player.setYRot(180); player.setXRot(8); }
            case 103 -> shot("tern-cabin");
            case 105 -> KeyMapping.set(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_GRAVE_ACCENT), false);
            case 112 -> KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_RIGHT));
            case 125 -> shot("tern-roll");
            case 151 -> KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_UP));
            case 176 -> shot("tern-inverted");
            case 200 -> mc.options.keyUp.setDown(false);
            case 203 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 210 -> shot("tern-rear");
            case 211 -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 213 -> KeyMapping.set(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_GRAVE_ACCENT), true);
            case 216 -> { player.setYRot(-36); player.setXRot(-22); }
            case 228 -> shot("tern-front");
            case 231 -> {
                KeyMapping.set(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_GRAVE_ACCENT), false);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.hideGui = false;
            }
            case 242 -> shot("tern-hud");
            case 245 -> {
                mc.options.hideGui = true;
                KeyMapping.set(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_GRAVE_ACCENT), true);
            }
            case 248 -> ship.aisleTarget = 5.5f;
            case 277 -> shot("tern-aisle");
            case 285 -> {
                KeyMapping.set(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_GRAVE_ACCENT), false);
                mc.options.hideGui = false;
                note("finished");
                mc.stop();
            }
            default -> {}
        }
    }

    private static void manual(Minecraft mc, Starship ship) {
        if (time % 5 == 0) note("manual " + time + " active " + ship.manualFlight() + " "
                + FlightAttitude.angles(ship.rotation(1), ship.getYRot()) + " altitude " + ship.getY());
        var keys = InputConstants.Type.KEYSYM;
        switch (time) {
            case 85 -> {
                mc.options.hideGui = false;
                KeyMapping.click(keys.getOrCreate(GLFW.GLFW_KEY_F6));
            }
            case 93, 124 -> KeyMapping.set(keys.getOrCreate(GLFW.GLFW_KEY_UP), true);
            case 108, 139 -> KeyMapping.set(keys.getOrCreate(GLFW.GLFW_KEY_UP), false);
            case 120 -> shot("vertical");
            case 146 -> shot("inverted-hold");
            case 150 -> mc.player.turn(50, -30);
            case 156 -> KeyMapping.set(keys.getOrCreate(GLFW.GLFW_KEY_RIGHT), true);
            case 162 -> KeyMapping.set(keys.getOrCreate(GLFW.GLFW_KEY_RIGHT), false);
            case 175 -> shot("bank-hold");
            case 180 -> KeyMapping.set(keys.getOrCreate(GLFW.GLFW_KEY_GRAVE_ACCENT), true);
            case 183 -> mc.player.turn(620, -30);
            case 190 -> shot("manual-look");
            case 193 -> KeyMapping.set(keys.getOrCreate(GLFW.GLFW_KEY_GRAVE_ACCENT), false);
            case 198 -> {
                mc.options.keyDown.setDown(true);
                KeyMapping.set(keys.getOrCreate(GLFW.GLFW_KEY_LEFT), true);
            }
            case 203 -> {
                KeyMapping.set(keys.getOrCreate(GLFW.GLFW_KEY_LEFT), false);
                mc.options.keyUp.setDown(false);
                mc.options.keyDown.setDown(false);
            }
            case 208 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 218 -> shot("manual-chase");
            case 220 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                KeyMapping.click(keys.getOrCreate(GLFW.GLFW_KEY_F6));
            }
            case 246 -> shot("manual-exit");
            case 253 -> { note("finished"); mc.stop(); }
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
