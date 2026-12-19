package com.pinnacle.pop.exile;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.client.ChronicleScreen;
import com.pinnacle.pop.power.PowerData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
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

import static com.pinnacle.pop.exile.BaneSpirit.Move.*;

/** POP_BANE_PREVIEW=1 with -PinstinctTests runClient. Uses a fresh world in the test checkout. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class BanePreview {
    private static final boolean ON = System.getenv("POP_BANE_PREVIEW")!=null;
    private static volatile boolean pending;
    private static int time=-1, waited;
    private static BaneSpirit spirit;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (!ON || event.phase!=TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        mc.options.pauseOnLostFocus=false;
        mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        if (time<0 && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            time=0;
            mc.getWindow().setWindowed(1152,648);
            mc.createWorldOpenFlows().createFreshLevel("bane-"+System.currentTimeMillis(),
                    new LevelSettings("The Rule of Two",GameType.SURVIVAL,false,Difficulty.NORMAL,true,
                            new GameRules(),WorldDataConfiguration.DEFAULT),new WorldOptions(77,false,false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (time<0 || mc.player==null || mc.level==null) return;
        if (++waited>2200) throw new IllegalStateException("Bane preview stalled at "+time);
        if (pending) return;
        if (time==0) {
            if (!(mc.screen instanceof ChronicleScreen)) return;
            mc.setScreen(null);
            mc.options.guiScale().set(3);
            mc.resizeDisplay();
            mc.options.hideGui=true;
        }
        if (time>1 && (mc.level.dimension()!=ExileWorlds.MORABAND || mc.screen!=null)) return;
        switch (++time) {
            case 1 -> server(p -> {
                PowerData.root(p).getCompound("chronicle").putString("stage","HUNTER");
                p.teleportTo(p.server.getLevel(ExileWorlds.MORABAND),.5,82,-24.5,180,-23);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,1200,4,false,false));
            });
            case 60 -> server(p -> {
                if (!BaneTomb.challenge(p)) throw new IllegalStateException("Cannot awaken Bane");
                spirit=p.serverLevel().getEntitiesOfClass(BaneSpirit.class,BaneTomb.CRYPT).get(0);
                for (int i=0;i<36;i++) spirit.tick();
                spirit.setNoAi(true);
                p.teleportTo(p.serverLevel(),.5,81,-20.5,180,-23);
            });
            case 92 -> shot("rise");
            case 96 -> server(p -> {
                spirit.moveTo(.5,81,-22.1);
                p.teleportTo(p.serverLevel(),.5,81,-18.5,180,2);
            });
            case 100 -> pose(BRAND,14);
            case 125 -> shot("portrait");
            case 129 -> {
                mc.options.hideGui=false;
                mc.gui.getChat().clearMessages(false);
                server(p -> {
                    spirit.moveTo(5.5,81,-26.5);
                    p.teleportTo(p.serverLevel(),5.5,81,-20.5,180,5);
                });
            }
            case 134 -> pose(STORM,16);
            case 151 -> shot("warning");
            case 155 -> pose(STORM,22);
            case 170 -> shot("storm");
            case 174 -> pose(MASTER,26);
            case 190 -> shot("master");
            case 195 -> {
                mc.options.hideGui=true;
                server(p -> {
                    spirit.discard();
                    var stand=new ArmorStand(p.serverLevel(),5.5,81,-23.5);
                    stand.setItemSlot(EquipmentSlot.HEAD,new ItemStack(BaneRelics.HELMET.get()));
                    p.serverLevel().addFreshEntity(stand);
                });
            }
            case 215 -> shot("helmet");
            case 235 -> mc.stop();
        }
    }

    private static void pose(BaneSpirit.Move move,int ticks) {
        server(p -> {
            spirit.setNoAi(false);
            spirit.begin(move);
            for (int i=0;i<ticks;i++) spirit.tick();
            spirit.setNoAi(true);
        });
    }

    private static void server(Consumer<ServerPlayer> action) {
        var server=Minecraft.getInstance().getSingleplayerServer();
        pending=true;
        server.execute(() -> {
            action.accept(server.getPlayerList().getPlayers().get(0));
            pending=false;
        });
    }

    private static void shot(String name) {
        var mc=Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory,"bane-"+name+".png",mc.getMainRenderTarget(),c -> {});
    }
}
