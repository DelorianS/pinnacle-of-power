package com.pinnacle.pop.story;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.client.ChronicleScreen;
import com.pinnacle.pop.client.SpiceScreen;
import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.net.SpicePacket;
import java.util.List;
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
import org.lwjgl.glfw.GLFW;

/** Opt-in smoke test. Set POP_STORY_PREVIEW=jedi, witch or smuggler for a fresh singleplayer throwaway world. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class ChroniclePreview {
    private static final String ROUTE=System.getenv("POP_STORY_PREVIEW");
    private static int elapsed,frame,page;
    private static ChronicleScreen current;

    @SubscribeEvent public static void preview(TickEvent.ClientTickEvent e) {
        if (ROUTE==null || e.phase!=TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        mc.options.pauseOnLostFocus=false;
        if (elapsed==0 && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            elapsed=1;
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            mc.getWindow().setWindowed(1280,720);
            mc.createWorldOpenFlows().createFreshLevel("chronicle-"+System.currentTimeMillis(),
                    new LevelSettings("Chronicle",GameType.SURVIVAL,false,Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47,false,false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (elapsed==0) return;
        if (++elapsed>2500) { mc.stop(); return; }
        if (mc.player==null || mc.level==null) return;
        if (elapsed%80==0) System.out.println("STORY preview "+page+" "+mc.screen+" "+mc.level.dimension()+" "+mc.player.position());
        if (ROUTE.equals("relics")) {
            com.pinnacle.pop.relic.SpoilsPreview.tick(mc);
            return;
        }
        boolean runner=ROUTE.equals("smuggler");
        if (mc.screen instanceof ChronicleScreen screen) {
            if (current!=screen) { current=screen; frame=0; }
            if (++frame==8) screen.keyPressed(GLFW.GLFW_KEY_SPACE,0,0);
            if (runner && page==3 && frame==10) {
                var server=mc.getSingleplayerServer();
                var id=mc.player.getUUID();
                if (server!=null) server.execute(() -> {
                    var player=server.getPlayerList().getPlayer(id);
                    if (player!=null) GalacticLevel.award(player,65);
                });
            }
            if (frame==16) shot(mc,"page-"+page);
            if (frame>=25 && frame%10==5) {
                boolean witch=ROUTE.equals("witch");
                int key=witch && page==2 ? GLFW.GLFW_KEY_2 : witch && page==3 ? GLFW.GLFW_KEY_3 : GLFW.GLFW_KEY_1;
                if (runner) key=switch(page) {
                    case 2,5 -> GLFW.GLFW_KEY_2;
                    case 4 -> GLFW.GLFW_KEY_4;
                    default -> GLFW.GLFW_KEY_1;
                };
                screen.keyPressed(key,0,0);
                if (mc.screen!=screen) { page++; frame=0; }
            }
        } else if (mc.screen==null && mc.level.dimension().location().getPath().equals("tatooine") && page==0) {
            if (++frame==30) shot(mc,"gate");
        } else if (runner && mc.screen==null && page>=8) {
            // Synthetic manifest for layout checks. Server timing and rewards run in SpiceTests.
            if (++frame==40) SpiceScreen.scan(new SpicePacket.View(1,SpicePacket.Place.REMOTE,true,
                    "Coruscant","","",650,0,0,0,0,0,List.of(),new SpicePacket.Offer("Test",3,500,120,1),
                    false,false,List.of(53,16,37,8),SpicePacket.Stash.BOTANICAL,SpicePacket.SCAN_TICKS,45,""));
            if (frame==65 || frame==94) shot(mc,"scan-"+frame);
            if (frame==110) elapsed=2490;
        } else if (!runner && mc.screen==null && page>=4 && ++frame==85) {
            shot(mc,"destination");
            System.out.println("STORY destination "+mc.level.dimension()+" "+mc.player.position());
            elapsed=2490;
        }
    }
    private static void shot(Minecraft mc,String name) {
        Screenshot.grab(mc.gameDirectory,"chronicle-"+ROUTE+"-"+name+".png",mc.getMainRenderTarget(),c -> {});
    }
}
