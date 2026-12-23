package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.holonet.HoloFeed;
import com.pinnacle.pop.holonet.LivingForce;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class HoloScreen extends DatapadPage {
    private static final int GOLD=0xFFFFCD7B,ICE=0xFF8BEAFF,PALE=0xFFD2EAF4;
    private static HoloFeed feed;
    private Button projection;
    private int page,left,top,w,h;
    private HoloScreen() { super(Component.literal("Galactic HoloNet")); }

    public static void accept(HoloFeed message) {
        var mc=Minecraft.getInstance();
        if (mc.level==null || !mc.level.dimension().location().equals(message.world())) return;
        var old=feed;
        feed=message;
        if (message.open()) mc.setScreen(new HoloScreen());
        else if (mc.screen instanceof HoloScreen screen && old!=null) {
            var current=old.cards().get(screen.page);
            screen.page=Math.max(0,feed.cards().indexOf(current));
            if (old.sensitive()!=feed.sensitive()) screen.rebuildWidgets();
        }
    }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e) { feed=null; }
    @Override public boolean isPauseScreen() { return false; }
    private Button button(String title,int x,int size,Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(title),b->action.run())
                .bounds(left+x,top+h-24,size,18).build(HoloButton::new));
    }
    @Override protected void init() {
        w=Math.min(416,width-20);
        h=Math.min(240,height-18);
        left=(width-w)/2;
        top=(height-h)/2;
        addRenderableWidget(Button.builder(Component.literal("Dockwire"),b->{
            exitToWorld();
            minecraft.player.connection.sendCommand("dockwire");
        }).bounds(left+w/2-32,top+5,64,18).build(HoloButton::new));
        button("‹  Prev",7,42,()->step(-1));
        button("Next  ›",51,42,()->step(1));
        projection=button("Project",96,57,()->{
            exitToWorld();
            minecraft.player.connection.sendCommand("holonet project");
        });
        projection.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                Component.literal("Toggle your live hologram three blocks ahead for up to 30 seconds.")));
        updateCast();
        if (feed.sensitive()) button("Meditate",w-124,61,()->{
            exitToWorld();
            minecraft.player.connection.sendCommand("meditate");
        });
        button(fromDatapad()?"Back":"Close",w-60,53,this::onClose);
    }
    @Override public void tick() {
        if (minecraft.player!=null && minecraft.player.tickCount%5==0) updateCast();
    }
    private void updateCast() {
        boolean active=!minecraft.level.getEntitiesOfClass(com.pinnacle.pop.holonet.Holocast.class,
                minecraft.player.getBoundingBox().inflate(25),c->c.owner()==minecraft.player).isEmpty();
        projection.setMessage(Component.literal(active?"End cast":"Project"));
    }
    private void step(int n) { page=Math.floorMod(page+n,feed.cards().size()); }
    @Override public boolean mouseScrolled(double x,double y,double delta) { step(delta>0?-1:1);return true; }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (key==GLFW.GLFW_KEY_LEFT || key==GLFW.GLFW_KEY_RIGHT) {
            step(key==GLFW.GLFW_KEY_LEFT?-1:1);
            return true;
        }
        return super.keyPressed(key,scan,mods);
    }
    private static String fit(Font font,String text,int width) {
        return font.width(text)<=width?text:font.plainSubstrByWidth(text,width-10)+"…";
    }
    /** Project a rotating latitude grid onto the reader. The bright point is the current carrier. */
    private void globe(GuiGraphics g,int cx,int cy,double time,int tone) {
        int radius=31;
        for (int y=-radius;y<=radius;y++) {
            int r=(int)Math.sqrt(radius*radius-y*y);
            if (y%5==0) g.fill(cx-r,cy+y,cx+r+1,cy+y+1,0x604FAACE);
            for (int j=0;j<6;j++) {
                double a=j*Math.PI/6+time*.014;
                int x=(int)(Math.cos(a)*r);
                g.fill(cx+x,cy+y,cx+x+1,cy+y+1,0x9854B4CE);
            }
            g.fill(cx-r,cy+y,cx-r+1,cy+y+1,tone);
            g.fill(cx+r,cy+y,cx+r+1,cy+y+1,tone);
        }
        for (int i=0;i<86;i++) {
            double a=i*Math.PI/43+time*.034;
            int x=cx+(int)(Math.cos(a)*41), y=cy+(int)(Math.sin(a)*11-Math.cos(a)*14);
            if (i==0) g.fill(x-2,y-2,x+3,y+3,GOLD);
            else g.fill(x,y,x+1,y+1,0xB0F4C476);
        }
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        if (feed==null || minecraft.level==null) return;
        var card=feed.cards().get(page);
        int r=left+w,b=top+h;
        long clock=minecraft.level.getGameTime();
        int accent=card.wanted()?0xFFFF876B:ICE;
        g.fillGradient(0,0,width,height,0xC5030913,0xF3040A13);
        g.fillGradient(left,top,r,b,0xFF0D273B,0xFF06111D);
        g.fill(left,top,r,top+1,accent);
        g.fill(left,top+30,r,top+31,0xFF245674);
        g.drawString(font,Wayfinder.type("HoloNet"),left+11,top+11,GOLD);
        if (w>=388) g.drawString(font,NightTrainRenderer.script("Galactic"),left+80,top+11,ICE);
        String channel="LIVE   "+(page+1)+" / "+feed.cards().size();
        g.drawString(font,channel,r-11-font.width(channel),top+11,PALE);
        int y=top+42;
        g.drawString(font,card.source(),left+13,y,accent);
        if (card.tick()>0) {
            long age=Math.max(0,clock-card.tick())/20;
            String when=age<60?"BREAKING":age/60+" min ago";
            g.drawString(font,when,r-font.width(when)-12,y,GOLD);
        }
        boolean compact=h<204;
        int line=b-(compact?30:53);
        int inset=compact?68:103;
        float time=clock%24000+partial;
        if (card.face().isEmpty() && !compact && page!=0) {
            globe(g,left+56,y+54,time,accent);
        } else {
            int x=left+9+inset/2,foot=line-18;
            String subject=card.face().isEmpty()?minecraft.player.getScoreboardName():card.face();
            float turn=Math.max(-65,Math.min(65,(mx-x)*.35f))+9*(float)Math.sin(time*.04);
            HologramRenderer.portrait(g,subject,x,foot,foot-y-17,time,turn,false);
            g.drawCenteredString(font,fit(font,card.face().isEmpty()?"MY SIGNAL":subject,inset-5),x,line-11,accent);
        }
        int text=left+13+inset;
        float scale=Math.min(1.42f,Math.max(1,(r-text-12f)/Math.max(1,font.width(card.title()))));
        g.pose().pushPose();
        g.pose().translate(text,y+17,0);
        g.pose().scale(scale,scale,1);
        g.drawString(font,fit(font,card.title(),(int)((r-text-12)/scale)),0,0,0xFFFFFFFF);
        g.pose().popPose();
        int space=r-text-12;
        var body=Component.literal(card.body());
        float zoom=1;
        while (zoom>.65f && zoom*font.wordWrapHeight(body,(int)(space/zoom))>line-y-36) zoom-=.05f;
        g.pose().pushPose();
        g.pose().translate(text,y+34,0);
        g.pose().scale(zoom,zoom,1);
        g.drawWordWrap(font,body,0,0,(int)(space/zoom),PALE);
        g.pose().popPose();
        if (compact) {
            super.render(g,mx,my,partial);
            return;
        }
        g.fill(left+8,line,r-8,line+21,0xFF0E293C);
        int sweep=(int)(clock%(w-18));
        g.fill(left+8+sweep,line,left+10+sweep,line+1,accent);
        var next=feed.cards().get((page+1)%feed.cards().size());
        g.drawString(font,fit(font,"NEXT   /   "+next.title(),w-30),left+14,line+7,GOLD);
        super.render(g,mx,my,partial);
    }

    private static boolean tuned(Minecraft mc) {
        return feed!=null && mc.level!=null && mc.level.dimension().location().equals(feed.world());
    }
    private static boolean aiming(Minecraft mc,BlockPos pos) {
        var point=Vec3.atCenterOf(pos);
        var delta=point.subtract(mc.player.getEyePosition());
        double along=delta.dot(mc.player.getLookAngle());
        if (along<.5 || along>7 || delta.lengthSqr()-along*along>.85) return false;
        return mc.hitResult==null || mc.hitResult.getLocation().distanceToSqr(mc.player.getEyePosition())>=along*along-.1
                || mc.hitResult.getType()==net.minecraft.world.phys.HitResult.Type.MISS;
    }
    @SubscribeEvent public static void use(InputEvent.InteractionKeyMappingTriggered e) {
        var mc=Minecraft.getInstance();
        if (!e.isUseItem() || !tuned(mc) || mc.player==null || !mc.player.isShiftKeyDown()) return;
        for (var at:feed.relays()) if (aiming(mc,at)) {
            e.setSwingHand(false);
            e.setCanceled(true);
            mc.player.connection.sendCommand("holonet");
            return;
        }
    }

    @SubscribeEvent public static void relays(RenderLevelStageEvent event) {
        var mc=Minecraft.getInstance();
        if (mc.screen!=null || event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || !tuned(mc) || mc.player==null) return;
        var eye=event.getCamera().getPosition();
        var pose=event.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        long t=mc.level.getGameTime();
        boolean drew=false;
        for (var at:feed.relays()) {
            if (!at.closerToCenterThan(eye,30)) continue;
            var card=feed.cards().get((int)(t/120%Math.min(6,feed.cards().size())));
            var dir=Vec3.atCenterOf(at).subtract(eye);
            pose.pushPose();
            pose.translate(dir.x,dir.y,dir.z);
            pose.mulPose(event.getCamera().rotation());
            pose.scale(-.019f,-.019f,-.019f);
            var g=new GuiGraphics(mc,buffers);
            g.pose().mulPoseMatrix(pose.last().pose());
            int accent=card.wanted()?0xFFFF8061:ICE;
            g.fill(-91,-29,91,29,0xDF041322);
            g.fill(-91,-29,91,-28,accent);
            g.fill(-91,28,-91+(int)(t%120*182/120),29,GOLD);
            for (int i=-26;i<28;i+=4) g.fill(-91,i,91,i+1,0x1800BFFF);
            int scan=(int)(t%56)-28;
            g.fill(-91,scan,91,scan+1,0x45009AFF);
            // Camera rotation looks down local -Z. The inverted Z scale brings ink in front of the glass.
            g.pose().translate(0,0,1);
            var logo=NightTrainRenderer.script(card.wanted()?"WANTED":"HOLONET");
            mc.font.drawInBatch(logo,-mc.font.width(logo)*.5f,-23,accent,false,g.pose().last().pose(),buffers,
                    Font.DisplayMode.NORMAL,0,net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
            if (!card.face().isEmpty()) {
                float time=t%24000+event.getPartialTick();
                HologramRenderer.portrait(g,card.face(),-69,23,45,time,32*(float)Math.sin(time*.035),true);
            }
            int offset=card.face().isEmpty()?0:20;
            g.drawCenteredString(mc.font,fit(mc.font,card.title(),174-2*offset),offset,-6,0xFFFFFFFF);
            g.drawCenteredString(mc.font,dir.lengthSqr()<49?"Sneak + use   /   Open":card.source(),offset,12,GOLD);
            g.flush();
            pose.popPose();
            drew=true;
        }
        if (drew) buffers.endBatch();
    }
    @SubscribeEvent public static void distortion(ViewportEvent.ComputeFov e) {
        var mc=Minecraft.getInstance();
        if (!e.usedConfiguredFov() || !tuned(mc) || !feed.sensitive() || mc.player==null || !LivingForce.tomb(mc.player)) return;
        double strength=mc.options.screenEffectScale().get()*.003*(1+feed.shadow());
        e.setFOV(e.getFOV()*(1+strength*Math.sin((mc.level.getGameTime()+e.getPartialTick())*.073)));
    }
}
