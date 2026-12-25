package com.pinnacle.pop.entity;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.client.ChronicleScreen;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.function.Consumer;

/** POP_RANCOR_PREVIEW=1 with -PinstinctTests runClient. Writes screenshots/rancor-*.png and exits. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class RancorPreview {
    private static final boolean ON = "1".equals(System.getenv("POP_RANCOR_PREVIEW"));
    private static final String WORLD = "Rancor " + System.currentTimeMillis();
    private static final String[] VIEWS = {"side", "front", "rear", "rider", "dismount"};
    private static final int LENGTH = 110;
    private static boolean started;
    private static int age, wait, frame = -1, captured = -1, mountId, serverTick, stopWalking;
    private static ArmorStand tripod;
    private static Mob target;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (!started) {
            if (mc.getOverlay() != null || !(mc.screen instanceof TitleScreen || mc.screen instanceof AccessibilityOnboardingScreen)) return;
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(6);
            mc.getWindow().setWindowed(1152, 648);
            mc.getTutorial().setStep(TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel(WORLD,
                    new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47, false, false), a -> a.registryOrThrow(Registries.WORLD_PRESET)
                            .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (++age > 7200) throw new IllegalStateException("Rancor preview stalled at " + frame + " on " + mc.screen);
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null || mc.level == null || !WORLD.equals(server.getWorldData().getLevelName())) return;
        if (mc.screen instanceof ChronicleScreen || mc.screen instanceof PauseScreen) mc.setScreen(null);
        if (mc.screen != null) return;
        if (age == stopWalking) mc.options.keyUp.setDown(false);
        // Do not feed several attacks to one server tick during world generation.
        if (serverTick == server.getTickCount()) return;
        serverTick = server.getTickCount();
        if (++wait == 40) server(p -> {
            p.teleportTo(p.server.overworld(), 96.5, -60, 96.5, 0, 0);
            p.setGameMode(GameType.SURVIVAL);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.serverLevel().setDayTime(4500);
        });
        if (wait == 90) server(p -> {
            var world = p.serverLevel();
            var beast = ModEntities.RANCOR.get().create(world);
            beast.moveTo(p.getX(), p.getY(), p.getZ(), 0, 0);
            beast.tame(p);
            world.addFreshEntity(beast);
            if (!p.startRiding(beast)) throw new IllegalStateException("Mount refused rider");
        });
        if (frame < 0) {
            if (wait < 130 || !(mc.player.getVehicle() instanceof Rancor mount)) return;
            mountId = mount.getId();
            tripod = new ArmorStand(mc.level, 0, 0, 0);
            mc.gui.getChat().clearMessages(false);
        }
        int view = ++frame / LENGTH, t = frame % LENGTH;
        mc.player.setYRot(0);
        mc.player.setXRot(view == 3 ? 31 : 18);
        if (t == 0) {
            mc.options.hideGui = view < 2 || view == 4;
            mc.options.setCameraType(view == 3 ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
            System.out.println("RANCOR " + VIEWS[view] + " at " + mc.player.position());
        }
        if (view == 4) {
            if (t == 3) KeyMapping.click(mc.options.keyAttack.getKey());
            if (t == 9 || t == 14) mc.options.keyShift.setDown(t == 9);
            if (t == 40) {
                System.out.println("RANCOR dismounted=" + !mc.player.isPassenger() + " at " + mc.player.position());
                mc.stop();
            }
            return;
        }
        if (view != 1 && t == 2) {
            mc.options.keyUp.setDown(true);
            stopWalking = age + 15;
        }
        if (view == 1 && t == 1) server(p -> {
            var mount = p.getVehicle();
            var other = ModEntities.RANCOR.get().create(p.serverLevel());
            other.moveTo(mount.getX() - 5.5, mount.getY(), mount.getZ(), -20, 0);
            other.tame(p);
            other.setNoAi(true);
            p.serverLevel().addFreshEntity(other);
        });
        if (view != 1 && (t == 24 || t == 62)) server(p -> {
            var mount = p.getVehicle();
            if (target != null) target.discard();
            target = EntityType.HUSK.create(p.serverLevel());
            target.moveTo(mount.getX(), mount.getY(), mount.getZ() + (t == 24 ? 4.4 : 2.9), 180, 0);
            target.setNoAi(true);
            p.serverLevel().addFreshEntity(target);
        });
        if (t == 33 || t == 38 || t == 67) {
            // Ask for a stomp during the reach as well as after recovery.
            if (view < 2) server(p -> {
                var move = t == 33 ? Rancor.Attack.REACH : Rancor.Attack.STOMP;
                boolean accepted = ((Rancor)p.getVehicle()).riderAttack(p, move);
                System.out.println("RANCOR " + move + " at " + t + " accepted=" + accepted);
            });
            else KeyMapping.click((t == 33 ? mc.options.keyAttack : mc.options.keyUse).getKey());
        }
        // Change weapons during windup. The next use click should still stomp, without opening the scope.
        if (view == 3 && (t == 40 || t == 94)) server(p -> p.setItemInHand(InteractionHand.MAIN_HAND,
                t == 40 ? Arsenal.DLT19X_SNIPER.get().getDefaultInstance() : ItemStack.EMPTY));
        if (view != 1 && t == 105) server(p -> target.discard());
    }

    // Redirect the view only during rendering so mounted movement still reads the player's input.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void camera(ViewportEvent.ComputeCameraAngles e) {
        if (!ON || frame < 0 || frame / LENGTH == 2 || frame / LENGTH == 3) return;
        var level = Minecraft.getInstance().level;
        if (level == null || !(level.getEntity(mountId) instanceof Rancor mount)) return;
        var at = mount.getPosition((float)e.getPartialTick());
        boolean front = frame / LENGTH == 1;
        tripod.moveTo(at.x + (front ? 3.4 : 6.4), at.y + 1.6, at.z + (front ? 8 : 1.6), 0, 0);
        e.getCamera().setup(level, tripod, false, false, 1);
        e.setYaw(front ? 154 : 90);
        e.setPitch(4);
    }

    // Name each rendered frame after the synced attack clock, including both sides of impact.
    @SubscribeEvent public static void rendered(TickEvent.RenderTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END || frame < 0 || captured == frame) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(mountId) instanceof Rancor mount)) return;
        captured = frame;
        int t = frame % LENGTH;
        var move = mount.attack();
        boolean contact = move != Rancor.Attack.NONE && Math.abs(mount.elapsed() - move.impact) <= 3;
        if (!contact && t % 4 != 0) return;
        var name = String.format("rancor-%s-%03d-%s-%02d.png", VIEWS[frame / LENGTH], t, move, mount.elapsed());
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), c -> {});
    }

    private static void server(Consumer<ServerPlayer> action) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(id)));
    }
}
