package com.pinnacle.pop.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.pinnacle.pop.Config;
import com.pinnacle.pop.entity.Starship;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import com.pinnacle.pop.fleet.FleetCommand;
import com.pinnacle.pop.net.FlightTransit;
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

/** Keep the view through the ramp or cockpit while the new chunk meshes reach the GPU. */
@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class TransitView {
    private static FlightTransit transit, runway;
    private static TextureTarget frame;
    private static long start, fade;
    private static boolean entered,projected;

    public static void begin(FlightTransit packet) {
        clear();
        if(packet.kind()==FlightTransit.Kind.ORBIT) PlanetView.depart();
        runway=null;
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || mc.screen!=null || mc.getOverlay()!=null) return;
        var here=mc.level.dimension().location();
        if(packet.kind()==FlightTransit.Kind.RAMP) {
            if(here.equals(FleetCommand.DECK)==packet.destination().equals(FleetCommand.DECK)) return;
        } else if(!Config.FLIGHT_TRANSITIONS.get() || here.equals(packet.destination())) return;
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
            if(transit.kind()==FlightTransit.Kind.PAD) runway=transit;
            e.setCanceled(true);
        } else clear();
    }

    @SubscribeEvent public static void pier(RenderLevelStageEvent e) {
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        var mc=Minecraft.getInstance();
        if(runway!=null) {
            // On first arrival the pier is still being assembled in batches. It is visual only.
            var ground=runway.threshold().below(47);
            boolean aboard=mc.player!=null && mc.player.getVehicle() instanceof Starship;
            if(mc.level==null || !mc.level.dimension().location().equals(runway.destination())
                    || Util.getMillis()-start>30000 || aboard && !ground.closerToCenterThan(e.getCamera().getPosition(),100)
                    || mc.level.hasChunkAt(ground) && !mc.level.isEmptyBlock(ground) && mc.levelRenderer.isChunkCompiled(ground))
                runway=null;
            else if(aboard) LandingScene.pier(e,runway);
        }
        if(!entered || transit==null || transit.kind()!=FlightTransit.Kind.RAMP || transit.destination().equals(FleetCommand.DECK)) return;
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
        if(transit.kind()!=FlightTransit.Kind.RAMP && entered) {
            // A projected surface can take over once the passenger link is ready,
            // with a hard limit for empty dimensions, slow servers and alternate renderers.
            if(fade==0 && (elapsed>=1150 || ready(mc))) fade=Util.getMillis();
            if(fade!=0) {
                float t=(Util.getMillis()-fade)/230f;
                if(t>=1) clear();
                else dissolve(mc,1-t*t*(3-2*t));
                return;
            }
        }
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
    private static boolean ready(Minecraft mc) {
        if(transit.kind()==FlightTransit.Kind.PASSAGE) {
            var feet=transit.threshold();
            return mc.player!=null && feet.closerToCenterThan(mc.player.position(),12)
                    && mc.level.hasChunkAt(feet) && mc.levelRenderer.isChunkCompiled(feet.below());
        }
        if(mc.player==null || !(mc.player.getVehicle() instanceof Starship ship)
                || !transit.threshold().closerToCenterThan(ship.position(),64)) return false;
        if(PlanetView.visible(transit.destination())) return true;
        if(!mc.level.hasChunkAt(ship.blockPosition())) return false;
        if(transit.kind()==FlightTransit.Kind.ORBIT)
            return com.pinnacle.pop.space.OrbitalTerrain.of(transit.destination())==null || Util.getMillis()-start>=380;
        return runway!=null || mc.levelRenderer.countRenderedChunks()>=8;
    }

    private static void dissolve(Minecraft mc,float opacity) {
        var target=mc.getMainRenderTarget();
        RenderSystem.enableBlend();
        GL30.glBlendColor(0,0,0,opacity);
        RenderSystem.blendFunc(GL30.GL_CONSTANT_ALPHA,GL30.GL_ONE_MINUS_CONSTANT_ALPHA);
        try {
            frame.blitToScreen(target.width,target.height,false);
        } finally {
            RenderSystem.defaultBlendFunc();
            GL30.glBlendColor(0,0,0,0);
            RenderSystem.disableBlend();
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
        fade=0;
        transit=null;
        projected=false;
        entered=false;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {clear(); runway=null;}
}
