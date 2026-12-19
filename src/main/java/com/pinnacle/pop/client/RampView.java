package com.pinnacle.pop.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import com.pinnacle.pop.fleet.FleetCommand;
import com.pinnacle.pop.net.RampTransit;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL30;

/** Keep the sight line through the door while the new chunk meshes reach the GPU. */
@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class RampView {
    private static RampTransit transit;
    private static TextureTarget frame;
    private static long start;
    private static boolean entered,projected;

    public static void begin(RampTransit packet) {
        clear();
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || mc.screen!=null ||
                mc.level.dimension().location().equals(FleetCommand.DECK)==packet.destination().equals(FleetCommand.DECK)) return;
        var main=mc.getMainRenderTarget();
        if(main.width<=0 || main.height<=0) return;
        int read=GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw=GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            frame=new TextureTarget(main.width,main.height,false,Minecraft.ON_OSX);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,main.frameBufferId);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,frame.frameBufferId);
            GL30.glBlitFramebuffer(0,0,main.width,main.height,0,0,main.width,main.height,
                    GL30.GL_COLOR_BUFFER_BIT,GL30.GL_NEAREST);
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,read);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,draw);
        }
        transit=packet;
        start=Util.getMillis();
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void opening(ScreenEvent.Opening e) {
        if(transit==null || entered) return;
        var level=Minecraft.getInstance().level;
        if(level==null || Util.getMillis()-start>1500) {clear(); return;}
        // setLevel first forces one frame on the old level. The receiving screen comes
        // after the level switch. Don't release held keys or replace any other screen.
        if(e.getNewScreen() instanceof ProgressScreen) e.setCanceled(true);
        else if(e.getNewScreen() instanceof ReceivingLevelScreen && level.dimension().location().equals(transit.destination())) {
            entered=true;
            e.setCanceled(true);
        } else clear();
    }

    @SubscribeEvent public static void pier(RenderLevelStageEvent e) {
        if(!entered || transit==null || transit.destination().equals(FleetCommand.DECK)
                || e.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        var mc=Minecraft.getInstance();
        if(mc.level==null || !mc.level.dimension().location().equals(transit.destination())
                || !transit.threshold().closerToCenterThan(e.getCamera().getPosition(),16)) return;
        LandingScene.pier(e,transit);
        projected=true;
    }

    @SubscribeEvent public static void render(TickEvent.RenderTickEvent e) {
        if(transit==null || e.phase!=TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        long elapsed=Util.getMillis()-start;
        if(mc.level==null || mc.screen!=null || elapsed>1800 ||
                entered && !mc.level.dimension().location().equals(transit.destination())) {clear();return;}
        if(projected) return;
        if(entered && transit.destination().equals(FleetCommand.DECK) && deckReady(mc)) {clear();return;}
        // The forced tick can precede the position packet. Reuse the last complete
        // frame without relying on the HUD projection or the framebuffer alpha channel.
        var main=mc.getMainRenderTarget();
        int read=GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw=GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,frame.frameBufferId);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,main.frameBufferId);
            GL30.glBlitFramebuffer(0,0,frame.width,frame.height,0,0,main.width,main.height,
                    GL30.GL_COLOR_BUFFER_BIT,GL30.GL_NEAREST);
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,read);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,draw);
        }
    }
    private static boolean deckReady(Minecraft mc) {
        var at=transit.threshold();
        if(mc.player==null || !mc.player.blockPosition().closerThan(at,12) || !LandingScene.open()) return false;
        // The door is just below a section boundary. Wait for both sides of
        // the centre aisle, including the upper sections that contain the ceiling.
        for(int i=0;i<8;i++) {
            var pos=at.offset((i&1)*12,(i&2)*3,(i&4)*3);
            if(!mc.level.hasChunkAt(pos) || !mc.levelRenderer.isChunkCompiled(pos)) return false;
        }
        return true;
    }
    static boolean crossing() {return transit!=null;}
    private static void clear() {
        if(frame!=null) frame.destroyBuffers();
        frame=null;
        transit=null;
        projected=false;
        entered=false;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {clear();}
}
