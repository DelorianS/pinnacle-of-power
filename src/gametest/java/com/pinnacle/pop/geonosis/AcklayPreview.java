package com.pinnacle.pop.geonosis;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.client.ChronicleScreen;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.util.Reward;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.Quests;
import net.minecraft.network.chat.Component;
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

/** POP_ACKLAY_PREVIEW=1 with -PinstinctTests runClient. Captures the real sand, rig and telegraphs. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class AcklayPreview {
    private static final boolean ON = System.getenv("POP_ACKLAY_PREVIEW") != null;
    private static int time = -1, waited;
    private static volatile boolean pending;
    private static Acklay beast;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        if (time < 0 && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            time = 0;
            mc.getWindow().setWindowed(1280,720);
            mc.createWorldOpenFlows().createFreshLevel("acklay-preview-" + System.currentTimeMillis(),
                    new LevelSettings("Acklay preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (time < 0 || mc.player == null || mc.level == null) return;
        if (++waited > 2400) throw new IllegalStateException("Acklay preview stalled at " + time);
        if (pending) return;
        if (time == 0) {
            if (!(mc.screen instanceof ChronicleScreen)) return;
            mc.setScreen(null);
            mc.options.guiScale().set(4);
            mc.resizeDisplay();
            mc.options.hideGui = true;
        }
        if (time > 1 && (!mc.level.dimension().location().equals(Geonosis.WORLD) || mc.screen != null)) return;
        switch (++time) {
            case 1 -> server(p -> {
                PowerData.root(p).getCompound("chronicle").putString("stage","LEGACY");
                var world = Galaxy.level(p.server,Geonosis.WORLD);
                world.setDayTime(2200);
                p.teleportTo(world,17.5,73,12.5,180,-5);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,1000,4,false,false));
                beast = ModEntities.ACKLAY.get().create(world);
                beast.moveTo(17.5,73,4.5,40,0);
                beast.setYBodyRot(40);
                beast.setYHeadRot(40);
                beast.setNoAi(true);
                world.addFreshEntity(beast);
            });
            case 112 -> shot("portrait");
            case 118 -> pose(Acklay.Move.ROAR,16);
            case 136 -> shot("roar");
            case 150 -> { mc.options.hideGui = false; pose(Acklay.Move.BRACE,14); }
            case 166 -> shot("charge");
            case 175 -> pose(Acklay.Move.RAKE,12);
            case 195 -> shot("rake");
            case 200 -> pose(Acklay.Move.REAR,18);
            case 220 -> shot("rear");
            case 225 -> pose(Acklay.Move.WAVE,10);
            case 245 -> shot("wave");
            case 250 -> server(p -> {
                beast.setHealth(98);
                beast.setNoAi(false);
                beast.begin(Acklay.Move.STALK);
                beast.tick();
                beast.setNoAi(true);
                Quests.claim(p,Quest.PETRANAKI_SANDS);
                Reward.CONTRACT.send(p,"Live capture",Component.literal("Varko   ").append(Reward.paid(850)));
                Reward.RANK.send(p,"Promoted","Marshal   •   Bounty Guild");
                Reward.LOOT.send(p,"Chitin Guard","+2 permanent armor");
            });
            case 271 -> shot("rewards");
            case 275 -> pose(Acklay.Move.STUN,10);
            case 295 -> shot("exposed");
            case 300 -> server(p -> {
                beast.moveTo(17.5,73,6,0,0);
                beast.setNoAi(false);
                beast.begin(Acklay.Move.STALK);
            });
            case 308 -> shot("crawl");
            case 325 -> mc.stop();
        }
    }

    // Park each windup at a known server tick so slower GPUs also capture the intended frame.
    private static void pose(Acklay.Move move, int ticks) {
        server(p -> {
            beast.setNoAi(false);
            beast.face(p);
            beast.begin(move);
            for (int i=0; i<ticks; i++) beast.tick();
            beast.setNoAi(true);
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
        Screenshot.grab(mc.gameDirectory,"acklay-"+name+".png",mc.getMainRenderTarget(),c -> {});
    }
}
