package com.pinnacle.pop.mandalore;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.mandalore.MandaloreSpirit.Move;
import com.pinnacle.pop.client.ChronicleScreen;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.Quests;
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
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import com.mojang.blaze3d.platform.NativeImage;

/** POP_MANDALORE_PREVIEW=1 with -PinstinctTests runClient. Captures the oath court, rig and telegraphs. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class MandalorePreview {
    private static final boolean REEL = System.getenv("POP_MANDALORE_REEL") != null;
    private static final boolean ON = REEL || System.getenv("POP_MANDALORE_PREVIEW") != null;
    private static int time = -1, waited;
    private static volatile boolean pending;
    private static MandaloreSpirit spirit;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        if (time < 0 && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            time = 0;
            mc.getWindow().setWindowed(REEL ? 640 : 1280,REEL ? 360 : 720);
            mc.createWorldOpenFlows().createFreshLevel("mandalore-preview-" + System.currentTimeMillis(),
                    new LevelSettings("Mandalore preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (time < 0 || mc.player == null || mc.level == null) return;
        if (++waited > (REEL ? 6000 : 2400)) throw new IllegalStateException("Mandalore preview stalled at " + time);
        if (pending) return;
        if (time == 0) {
            if (!(mc.screen instanceof ChronicleScreen)) return;
            mc.setScreen(null);
            mc.options.guiScale().set(4);
            mc.resizeDisplay();
            mc.options.hideGui = true;
        }
        if (time > 1 && (!mc.level.dimension().location().equals(Mandalore.WORLD) || mc.screen != null && time < 340)) return;
        if (REEL && time>=104) {
            if (time==104) {
                server(p -> {
                    spirit.face();
                    p.teleportTo(p.serverLevel(),-1.5,81,.5,-158,-3);
                });
            }
            time++;
            return;
        }
        switch (++time) {
            case 1 -> server(p -> {
                PowerData.root(p).getCompound("chronicle").putString("stage","LEGACY");
                var world = Galaxy.level(p.server,Mandalore.WORLD);
                p.teleportTo(world,.5,81,17.5,180,-6);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,1000,4,false,false));
            });
            case 95 -> shot("court");
            case 103 -> server(p -> {
                p.teleportTo(.5,81,.5);
                for (int i=0;i<4;i++) {
                    var point = Mandalore.seal(i).point();
                    p.moveTo(point.x,point.y,point.z,180,0);
                    p.setShiftKeyDown(true);
                    p.setOnGround(true);
                    for (int j=0;j<60;j++) Mandalore.ritual(p);
                }
                p.setShiftKeyDown(false);
                if (!Mandalore.challenge(p)) throw new IllegalStateException("Cannot begin duel");
                spirit = p.serverLevel().getEntitiesOfClass(MandaloreSpirit.class,p.getBoundingBox().inflate(16)).get(0);
                spirit.setNoAi(true);
                spirit.moveTo(.5,81,-3.5,-14,0);
                spirit.setYBodyRot(-14);
                spirit.setYHeadRot(-14);
                spirit.begin(MandaloreSpirit.Move.HUNT);
                p.teleportTo(p.serverLevel(),.5,81,.5,180,4);
            });
            case 123 -> server(p -> p.teleportTo(p.serverLevel(),1.5,81,.5,166,5));
            case 136 -> shot("revival");
            case 140 -> server(p -> {
                spirit.moveTo(.5,81,-7.5,0,0);
                p.teleportTo(p.serverLevel(),.5,81,.5,180,7);
            });
            case 150 -> { mc.options.hideGui = false; mc.gui.getChat().clearMessages(false); pose(MandaloreSpirit.Move.AIM,14); }
            case 170 -> shot("rush");
            case 175 -> pose(MandaloreSpirit.Move.GUARD,18);
            case 191 -> shot("guard");
            case 195 -> pose(MandaloreSpirit.Move.CLEAVE,10);
            case 211 -> shot("cleave");
            case 215 -> pose(MandaloreSpirit.Move.LIFT,18);
            case 230 -> shot("lift");
            case 235 -> pose(MandaloreSpirit.Move.WAVE,10);
            case 247 -> shot("shockwave");
            case 250 -> server(p -> spirit.setHealth(80));
            case 252 -> pose(MandaloreSpirit.Move.FURY,12);
            case 255 -> shot("wave");
            case 260 -> server(p -> {
                spirit.setNoAi(false);
                spirit.begin(MandaloreSpirit.Move.HUNT);
            });
            case 288 -> shot("fight");
            case 297 -> {
                mc.options.hideGui = true;
                server(p -> {
                    spirit.setNoAi(true);
                    spirit.moveTo(.5,81,-3.5,-14,0);
                    spirit.setYBodyRot(-14);
                    spirit.setYHeadRot(-14);
                    spirit.begin(MandaloreSpirit.Move.HUNT);
                    p.teleportTo(p.serverLevel(),1.5,81,.5,166,5);
                });
            }
            case 314 -> shot("portrait");
            case 318 -> server(p -> p.teleportTo(p.serverLevel(),-3,81,-6.5,-48,7));
            case 333 -> shot("cape");
            case 339 -> mc.options.hideGui = false;
            case 340 -> server(p -> {
                spirit.discard();
                Quests.track(p,Quest.ULTIMATE_DUEL);
                Quests.open(p);
            });
            case 360 -> shot("journal");
            case 370 -> mc.stop();
        }
    }

    // Frame-step the client rig only. Never let screen capture stalls advance the
    // server's fight and skip a contact frame. POP_MANDALORE_REEL=1 in the test client.
    private static final Move[] REEL_MOVES = {Move.RISE, Move.GUARD, Move.COUNTER, Move.RECOVER,
            Move.CLEAVE, Move.RECOVER, Move.LIFT, Move.WAVE, Move.RECOVER, Move.VOLLEY,
            Move.RECOVER, Move.GUARD, Move.EXPOSED, Move.FURY, Move.LIFT, Move.WAVE};
    private static int frame, index, age;

    @SubscribeEvent public static void reel(TickEvent.RenderTickEvent event) {
        if (!REEL || time<181 || spirit==null) return;
        var mc = Minecraft.getInstance();
        if (mc.level==null || mc.screen!=null || index>=REEL_MOVES.length) return;
        if (!(mc.level.getEntity(spirit.getId()) instanceof MandaloreSpirit actor)) return;
        Move move = REEL_MOVES[index];
        if (event.phase==TickEvent.Phase.START) {
            actor.setAction(move,age);
            return;
        }
        var folder = mc.gameDirectory.toPath().resolve("screenshots/mandalore-reel");
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget());
             var small = new NativeImage(960,540,false)) {
            if (frame==0) Files.createDirectories(folder);
            image.resizeSubRectTo(0,0,image.getWidth(),image.getHeight(),small);
            small.writeToFile(folder.resolve((frame++)+".png"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (++age>=move.ticks) {
            age=0;
            if (++index==REEL_MOVES.length) mc.stop();
        }
    }

    // Park each windup at a known server tick so slower GPUs also capture the intended frame.
    private static void pose(MandaloreSpirit.Move move, int ticks) {
        server(p -> {
            spirit.setNoAi(false);
            spirit.face();
            spirit.begin(move);
            for (int i=0; i<ticks; i++) spirit.tick();
            spirit.setNoAi(true);
        });
    }

    private static void server(Consumer<ServerPlayer> action) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        pending = true;
        server.execute(() -> {
            action.accept(server.getPlayerList().getPlayers().get(0));
            pending = false;
        });
    }

    private static void shot(String name) {
        var mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory,"mandalore-"+name+".png",mc.getMainRenderTarget(),c -> {});
    }
}
