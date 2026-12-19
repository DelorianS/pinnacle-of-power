package com.pinnacle.pop.story;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.client.ChronicleScreen;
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

/** Opt-in smoke test. Set POP_STORY_PREVIEW=jedi or witch for a fresh singleplayer throwaway world. */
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
        if (mc.screen instanceof ChronicleScreen screen) {
            if (current!=screen) { current=screen; frame=0; }
            if (++frame==8) screen.keyPressed(GLFW.GLFW_KEY_SPACE,0,0);
            if (frame==16) shot(mc,"page-"+page);
            if (frame>=25 && frame%10==5) {
                boolean witch=ROUTE.equals("witch");
                int key=witch && page==2 ? GLFW.GLFW_KEY_2 : witch && page==3 ? GLFW.GLFW_KEY_3 : GLFW.GLFW_KEY_1;
                screen.keyPressed(key,0,0);
                if (mc.screen!=screen) { page++; frame=0; }
            }
        } else if (mc.screen==null && mc.level.dimension().location().getPath().equals("tatooine") && page==0) {
            if (++frame==30) shot(mc,"gate");
        } else if (mc.screen==null && page>=4 && ++frame==85) {
            shot(mc,"destination");
            System.out.println("STORY destination "+mc.level.dimension()+" "+mc.player.position());
            elapsed=2490;
        }
    }
    private static void shot(Minecraft mc,String name) {
        Screenshot.grab(mc.gameDirectory,"chronicle-"+ROUTE+"-"+name+".png",mc.getMainRenderTarget(),c -> {});
    }
}
