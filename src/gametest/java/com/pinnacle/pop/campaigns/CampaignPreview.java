package com.pinnacle.pop.campaigns;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.client.CampaignScreen;
import com.pinnacle.pop.geonosis.Geonosis;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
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

/** Opt-in local capture in a new world. Set POP_CAMPAIGN_PREVIEW=1 for a dev client run. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class CampaignPreview {
    private static final boolean ENABLED="1".equals(System.getenv("POP_CAMPAIGN_PREVIEW"));
    private static int step=-1,wait;
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (!ENABLED || event.phase!=TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        mc.options.pauseOnLostFocus=false;
        mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        if (step<0 && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            step=0;
            mc.getWindow().setWindowed(1280,720);
            mc.createWorldOpenFlows().createFreshLevel("front-"+System.currentTimeMillis(),
                    new LevelSettings("Front preview",GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47,false,false),
                    access->access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (step<0 || mc.level==null || mc.player==null) return;
        if (++wait>1600) { mc.stop(); return; }
        if (step==0 && !(mc.screen instanceof com.pinnacle.pop.client.ChronicleScreen)) return;
        if (step==2 && !mc.level.dimension().location().equals(Geonosis.WORLD)) return;
        if (step==64 && !(mc.screen instanceof CampaignScreen)) return;
        switch (++step) {
            case 1 -> {
                mc.setScreen(null);
                var server=mc.getSingleplayerServer();
                server.execute(()->{
                    var p=server.getPlayerList().getPlayers().get(0);
                    var tag=PowerData.root(p).getCompound("chronicle");
                    tag.putString("stage","SMUGGLER");
                    PowerData.root(p).put("chronicle",tag);
                    Campaigns.history(p).putInt("wins",4);
                    Campaigns.history(p).putInt("best",90);
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                            com.pinnacle.pop.registry.Arsenal.E11_BLASTER.get().getDefaultInstance());
                    p.teleportTo(Galaxy.level(server,Geonosis.WORLD),.5,73,152.5,180,0);
                });
            }
            case 60 -> mc.player.connection.sendCommand("campaigns");
            case 75 -> capture(mc,"brief");
            case 85 -> mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER,0,0);
            case 115 -> capture(mc,"landing");
            case 165 -> {
                var current=CampaignScreen.current();
                if (current==null) return;
                var pos=current.marks().get(0).at();
                mc.player.setYRot((float)Math.toDegrees(Math.atan2(mc.player.getX()-pos.getX(),pos.getZ()-mc.player.getZ())));
                mc.player.setXRot(0);
                mc.options.keyUp.setDown(true);
            }
            case 260 -> mc.options.keyUp.setDown(false);
            case 280 -> capture(mc,"battle");
            case 306 -> mc.player.connection.sendCommand("campaigns");
            case 330 -> capture(mc,"live");
            case 340 -> {
                mc.setScreen(null);
                mc.player.connection.sendCommand("campaigns leave");
            }
            case 385 -> mc.player.connection.sendCommand("campaigns separatists 2");
            case 440 -> {
                var current=CampaignScreen.current();
                if (current==null) return;
                var pos=current.marks().get(0).at();
                mc.player.setYRot((float)Math.toDegrees(Math.atan2(mc.player.getX()-pos.getX(),pos.getZ()-mc.player.getZ())));
                mc.options.keyUp.setDown(true);
            }
            case 545 -> mc.options.keyUp.setDown(false);
            case 580 -> capture(mc,"separatists");
            case 600 -> mc.stop();
        }
    }

    private static void capture(Minecraft mc,String name) {
        Screenshot.grab(mc.gameDirectory,"campaign-"+name+".png",mc.getMainRenderTarget(),c->{});
    }
}
