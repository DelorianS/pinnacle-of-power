package com.pinnacle.pop.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.fleet.FleetCommand;
import com.pinnacle.pop.space.IonDrive;
import com.pinnacle.pop.fleet.FleetFrame;
import com.pinnacle.pop.net.FleetPacket;
import com.pinnacle.pop.net.FleetPacket.View;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.registry.Arsenal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;


import java.util.HashMap;
import static com.pinnacle.pop.fleet.FleetFrame.*;
import static org.lwjgl.glfw.GLFW.*;

@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class FleetScreen extends Screen {
    private static final int AQUA=0x83edff, AMBER=0xffca66, RED_INK=0xff7464, INK=0xe3f6ff, MUTED=0x9ebaca;
    private static final HashMap<Long,FleetScene> watchers=new HashMap<>();
    private final FleetScene scene=new FleetScene();
    private int mode, pending, selected=-1, controls, age, lastVolley=-20, lastLaunch=-20;
    private boolean trigger, steering, look, help, clean;
    private float tilt, steer, azimuth=36, elevation=24, zoom=1;
    private float lastX,lastY;

    private FleetScreen(){super(Component.literal("Fleet command"));}
    private static final int HELM=3;
    private net.minecraft.client.CameraType restore;
    static boolean coversDeck(){
        return Minecraft.getInstance().screen instanceof FleetScreen s && s.mode!=HELM;
    }
    static float clock(){
        var mc=Minecraft.getInstance();
        return mc.player==null?0:mc.player.tickCount+mc.getFrameTime();
    }
    public static void receive(View view) {
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null) return;
        if(view.mode()==View.WINDOW) {
            DeckView.receive(view);
            return;
        }
        if(view.mode()==View.OUTSIDE) {
            if(mc.level.dimension().location().equals(view.orbit())) {
                lastWorld=view.orbit();
                watchers.computeIfAbsent(view.berth(),id->new FleetScene()).accept(view.frame(),clock());
            }
            return;
        }
        if(view.mode()==View.CLOSE) {
            if(mc.screen instanceof FleetScreen) mc.setScreen(null);
            return;
        }
        if(view.mode()==View.OPEN && mc.level.dimension().location().equals(FleetCommand.DECK)) {
            var screen=new FleetScreen();
            if(view.frame().seat()!=0){screen.azimuth=0;screen.elevation=11;}
            else {
                screen.restore=mc.options.getCameraType();
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                screen.mode=HELM;
            }
            screen.update(view);
            mc.setScreen(screen);
            mc.getSoundManager().play(new Drive(screen));
        } else if(mc.screen instanceof FleetScreen screen) screen.update(view);
    }

    private static void play(SoundEvent sound,float pitch,float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound,pitch,volume));
    }
    private int charge;
    private net.minecraft.resources.ResourceLocation destinationId;
    private String destination="";
    private void update(View view) {
        DeckView.receive(view);
        var f=view.frame();
        charge=view.charge();
        if(charge==0) scene.orbit(view.planet());
        if(!view.planet().equals(destinationId)) {
            destinationId=view.planet();
            destination=DeckView.name(destinationId);
        }
        if(scene.frame!=null && f.seat()!=scene.frame.seat()) {
            // The pilot is still standing at the hangar console after losing a
            // Kite. Use the flagship cameras instead of looking at the hangar wall.
            mode=0;azimuth=0;elevation=17;zoom=1;
        }
        scene.accept(f,clock());
        for(var e:f.flashes()) switch(e.kind()) {
            case GUN,BLUE -> {
                if(age-lastVolley>=6) {
                    play(Arsenal.SALVO.get(),e.kind()==GUN?.86f:1.35f,e.kind()==GUN?.68f:.27f);
                    lastVolley=age;
                }
            }
            case BARRIER -> play(Arsenal.SHIELD.get(),1,.72f);
            case LIFT -> {if(age-lastLaunch>9){play(Arsenal.LAUNCH.get(),1,.53f);lastLaunch=age;}}
        }
    }
    private static final class Drive extends AbstractTickableSoundInstance {
        final FleetScreen screen;
        Drive(FleetScreen screen) {
            super(Arsenal.ENGINE.get(),SoundSource.PLAYERS,SoundInstance.createUnseededRandom());
            this.screen=screen;
            looping=true;relative=true;volume=.32f;attenuation=Attenuation.NONE;
        }
        @Override public void tick(){
            if(Minecraft.getInstance().screen!=screen){stop();return;}
            var f=screen.scene.frame;
            pitch=(f.seat()==0?.84f:1.31f)+Math.abs(f.find(f.seat()).speed())*.068f;
        }
    }

    // This is still the physical room. Suppress the hotbar, hand and stacked gameplay
    // overlays only while the station owns input. Normal movement/HUD resume on Esc.
    @SubscribeEvent public static void instruments(net.minecraftforge.client.event.RenderGuiEvent.Pre e) {
        if(Minecraft.getInstance().screen instanceof FleetScreen) e.setCanceled(true);
    }
    @SubscribeEvent public static void outline(net.minecraftforge.client.event.RenderHighlightEvent.Block e) {
        var mc=Minecraft.getInstance();
        if(mc.screen instanceof FleetScreen || DeckView.atWindow(mc)
                && (DeckView.projectedPane(e.getTarget().getBlockPos()) || mc.level.getBlockState(e.getTarget().getBlockPos()).is(net.minecraft.world.level.block.Blocks.GLASS)))
            e.setCanceled(true);
    }
    @SubscribeEvent public static void hands(net.minecraftforge.client.event.RenderHandEvent e) {
        if(Minecraft.getInstance().screen instanceof FleetScreen) e.setCanceled(true);
    }
    @SubscribeEvent public static void reset(ClientPlayerNetworkEvent.LoggingOut e){watchers.clear();DeckView.clear();}
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void orbit(RenderLevelStageEvent e) {
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        Hyperspace.shuttle(e);
        if(watchers.isEmpty()) return;
        var mc=Minecraft.getInstance();
        if(mc.level==null || !mc.level.dimension().location().equals(lastWorld)) {watchers.clear();return;}
        float now=clock();
        watchers.values().removeIf(s->now-s.received>42 || now<s.received-2);
        if(watchers.isEmpty()) return;
        var ps=new PoseStack();
        ps.mulPose(Axis.YP.rotationDegrees(180));
        ps.mulPose(new org.joml.Quaternionf(e.getCamera().rotation()).conjugate());
        var buffers=mc.renderBuffers().bufferSource();
        float start=RenderSystem.getShaderFogStart(),end=RenderSystem.getShaderFogEnd();
        try {
            RenderSystem.setShaderFogStart(10000);RenderSystem.setShaderFogEnd(11000);
            for(var scene:watchers.values()) {
                var camera=e.getCamera().getPosition();
                double d=camera.distanceTo(scene.frame.find(0).pos());
                scene.outside(ps,buffers,now,camera,(float)Math.min(1,mc.gameRenderer.getDepthFar()*.39/(d+300)));
            }
            buffers.endBatch();
        } finally {
            RenderSystem.setShaderFogStart(start);RenderSystem.setShaderFogEnd(end);
        }
    }
    private static net.minecraft.resources.ResourceLocation lastWorld;

    @Override public boolean isPauseScreen(){return false;}
    @Override public void removed(){
        if(restore!=null) Minecraft.getInstance().options.setCameraType(restore);
        if(Minecraft.getInstance().getConnection()!=null)
            Network.CH.sendToServer(new FleetPacket(0,EXIT,-1,(byte)0,(byte)0));
    }
    @Override public void tick(){
        age++;
        if(minecraft.player==null || !minecraft.player.isAlive() || !minecraft.player.level().dimension().location().equals(FleetCommand.DECK)
                || clock()-scene.received>100) {onClose();return;}
        if(mode==HELM && !look) {
            var player=minecraft.player;
            player.setYRot(Mth.rotLerp(.26f,player.getYRot(),0));
            player.setXRot(Mth.lerp(.26f,player.getXRot(),-6));
        }
        if(charge>0 && !look && mode==0) {
            azimuth=Mth.rotLerp(.09f,azimuth,0);
            elevation=Mth.lerp(.09f,elevation,9);
        } else if(!look && mode==0 && (controls!=0 || steering || scene.frame.phase()==ACTIVE)) {
            azimuth=Mth.rotLerp(.11f,azimuth,0);
            elevation=Mth.lerp(.11f,elevation,scene.frame.seat()==0?17:9);
        }
        if(!minecraft.isWindowActive()) {controls=0;trigger=steering=look=false;}
        Network.CH.sendToServer(new FleetPacket(controls|(trigger?FIRE:0),pending,selected,
                (byte)(steering?steer*127:0),(byte)(steering?tilt*127:0)));
        pending=0;selected=-1;
    }

    private static int motion(int key) {
        return switch(key) {
            case GLFW_KEY_W->FORWARD;case GLFW_KEY_S->BACK;case GLFW_KEY_A->LEFT;case GLFW_KEY_D->RIGHT;
            case GLFW_KEY_Q->PORT;case GLFW_KEY_E->STARBOARD;case GLFW_KEY_SPACE->UP;
            case GLFW_KEY_LEFT_SHIFT,GLFW_KEY_RIGHT_SHIFT->DOWN;
            case GLFW_KEY_LEFT_CONTROL,GLFW_KEY_RIGHT_CONTROL->AFTERBURNER;
            default->0;
        };
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        controls|=motion(key);
        switch(key) {
            case GLFW_KEY_V->{
                if(charge==0 && scene.frame.seat()==0) minecraft.player.connection.sendCommand("venator controls");
            }
            case GLFW_KEY_M->{
                if(charge==0 && scene.frame.seat()==0)
                    SpaceClient.send(new com.pinnacle.pop.net.ConsoleAction(com.pinnacle.pop.net.ConsoleAction.Kind.CHART));
            }
            case GLFW_KEY_F->pending|=ENGAGE;
            case GLFW_KEY_R->pending|=WING;
            case GLFW_KEY_G->{if(scene.frame.seat()==0)pending|=ORDER;}
            case GLFW_KEY_TAB->pending|=CYCLE;
            case GLFW_KEY_B->pending|=SURGE;
            case GLFW_KEY_H->help=!help;
            case GLFW_KEY_F1->clean=!clean;
            case GLFW_KEY_C->{
                mode=restore==null?(mode+1)%3:mode==HELM?0:mode==0?2:HELM;
                azimuth=0;elevation=scene.frame.seat()==0?23:11;zoom=1;
            }
            default->{if(motion(key)==0) return super.keyPressed(key,scan,mods);}
        }
        return true;
    }
    @Override public boolean keyReleased(int key,int scan,int mods){controls&=~motion(key);return true;}
    private java.util.List<FleetScene.Marker> contacts(){
        return (mode==HELM?DeckView.scene():scene).markers;
    }

    private boolean siegeButton(double x,double y) {
        return !clean && !help && scene.frame.ordnance().windup()>0
                && Math.abs(x-width/2)<=54 && y>=20 && y<=47;
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0) {
            trigger=true;
            if(siegeButton(x,y)) {
                selected=scene.frame.ordnance().siege();
                return true;
            }
            double min=19;
            for(var m:contacts()) if(hostile(m.c().kind()) && m.visible()) {
                double d=Math.hypot(m.x()-x,m.y()-y);
                if(d<min){selected=m.c().id();min=d;}
            }
        }
        if(button==1){steering=true;mouseMoved(x,y);}
        if(button==2) {look=true;lastX=(float)x;lastY=(float)y;}
        return true;
    }
    @Override public void mouseMoved(double x,double y) {
        if(steering) {
            steer=Mth.clamp((float)(x/width-.5)*3,-1,1);
            tilt=Mth.clamp((float)(y/height-.5)*3,-1,1);
        }
        if(look) {
            if(mode==HELM && minecraft.player!=null) {
                var p=minecraft.player;
                p.setYRot(Mth.clamp(Mth.wrapDegrees(p.getYRot())+(float)(x-lastX)*.55f,-105,105));
                p.setXRot(Mth.clamp(p.getXRot()+(float)(y-lastY)*.5f,-65,50));
            } else {
                azimuth+=(float)(x-lastX)*.52f;
                elevation=Mth.clamp(elevation+(float)(y-lastY)*.43f,-74,80);
            }
            lastX=(float)x;lastY=(float)y;
        }
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        if(button==0) trigger=false;
        if(button==1) steering=false;
        if(button==2) look=false;
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double d) {
        zoom=Mth.clamp(zoom*(float)Math.pow(.9,d),.55f,2.4f);
        return true;
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        if(mode!=HELM) {
            g.fill(0,0,width,height,0xff010515);
            g.flush();
        }
        float now=clock();
        // Charge snapshots arrive every other tick. Interpolate against their receipt time.
        float done=charge==0?0:Mth.clamp(1-(charge-Mth.clamp(now-scene.received,0,2))/FleetCommand.CHARGE,0,1);
        if(mode!=HELM) scene.draw(width,height,now,mode,azimuth,elevation,zoom,done);
        if(!clean) BridgeFeedback.edges(g,width,height);
        if(charge>0) {
            if(!clean && done<.95f) {
                int y=height-48;
                g.fill(width/2-98,y-9,width/2+98,y+29,0xcd040d20);
                g.drawCenteredString(font,"HYPERSPACE   /   "+destination,width/2,y-3,AQUA);
                bar(g,width/2-84,y+9,168,done,AQUA);
                g.drawCenteredString(font,"Esc   Abort",width/2,y+16,INK);
            }
            return;
        }
        if(clean) return;
        var f=scene.frame;
        var cap=f.find(0);
        var pilot=f.find(f.seat());
        var mark=f.find(f.target());
        var weapons=f.ordnance();
        int deployed=0,enemies=0,escorts=0,venators=0;
        for(var c:f.ships()) {
            if(c.kind()==INTERCEPTOR) deployed++;
            if(hostile(c.kind())) enemies++;
            if(c.kind()==ESCORT) escorts++;
            if(c.kind()==FLAGSHIP) venators++;
        }
        for(var m:contacts()) {
            boolean lock=m.c().id()==f.target();
            boolean siege=m.c().id()==weapons.siege();
            if(!m.visible() && !lock && !siege) continue;
            if(mode==HELM && !lock && !siege && Math.hypot(m.x()-mx,m.y()-my)>19) continue;
            int col=!hostile(m.c().kind())?AQUA:lock?AMBER:RED_INK;
            int x=(int)m.x(),y=(int)m.y();
            if(siege) {
                for(int i=0;i<5;i++) {
                    g.fill(x-8+i,y-21+i,x-5+i,y-19+i,0xffff5f43);
                    g.fill(x+6-i,y-21+i,x+9-i,y-19+i,0xffff5f43);
                }
            }
            if(lock) {
                int b=m.c().kind()==CRUISER?13:7;
                for(int s:new int[]{-1,1}) for(int q:new int[]{-1,1}){
                    g.fill(x+b*s,y+b*q,x+(b-4)*s,y+(b+1)*q,0xff000000|col);
                    g.fill(x+b*s,y+b*q,x+(b+1)*s,y+(b-4)*q,0xff000000|col);
                }
                if(m.visible()) g.drawCenteredString(font,m.distance()+" m",x,y+b+4,AMBER);
            } else if(mode==HELM) {
                g.fill(x-4,y,x+5,y+1,0xcc000000|col);
                g.fill(x,y-4,x+1,y+5,0xcc000000|col);
            } else g.fill(x-1,y-1,x+2,y+2,0xea000000|col);
        }
        g.fillGradient(0,0,width,73,0xea07101f,0x00081022);
        g.fillGradient(0,height-75,width,height,0x00081022,0xf007101f);
        String name=f.seat()==0?(f.providence()?"PROVIDENCE":"VENATOR")+"   /   01":"KITE   /   0"+f.seat();
        text(g,name,10,9,AQUA);
        if(f.seat()==0) {
            boolean ready=f.phase()==READY || f.phase()==WON;
            String drive=!ready?"Drive locked":deployed>0 || f.launching()?"Recover wing":"M  Hyperdrive";
            if(f.phase()!=ACTIVE) text(g,destination+"   /   "+drive,10,35,INK);
        }
        if(width>=390 && f.phase()!=ACTIVE) text(g,DeckView.position(pilot),10,46,MUTED);
        String status=switch(f.phase()){
            case ACTIVE->"WAVE "+f.wave()+" / 3   ·   "+enemies+" HOSTILE";
            case REFORM->"REGROUP";
            case WON->"SECTOR SECURE";
            case LOST->"HULL BREACH";
            default->"STANDBY";
        };
        right(g,status,9,f.phase()==LOST?RED_INK:INK);
        if(width>390) g.drawCenteredString(font,switch(mode){case HELM->"BRIDGE";case 1->"COCKPIT";case 2->"TACTICAL";default->"CHASE";},width/2,9,MUTED);
        bar(g,10,22,82,cap.health()/5000f,cap.health()<1100?RED_INK:INK);
        bar(g,10,27,82,f.shield()/2000f,AQUA);
        if(f.seat()!=0) bar(g,10,32,82,pilot.health()/280f,AMBER);
        right(g,"WING  "+deployed+" / 8   "+(f.launching()?"OUT":deployed>0?"RTB":"HOME"),22,AQUA);
        if(venators>1) {
            right(g,venators+(f.providence()?" DREADNAUGHTS":" VENATORS"),65,AQUA);
            if(f.seat()==0 && (f.phase()==READY || f.phase()==WON))
                right(g,"G   /   "+orderName(f.order()),81,AQUA);
            int at=width-10;
            for(var c:f.ships()) if(c.kind()==FLAGSHIP && c.id()!=0) {
                bar(g,at-35,75,35,c.health()/5000f,c.health()<1100?RED_INK:AQUA);
                at-=39;
            }
        }
        if(f.phase()==ACTIVE || f.phase()==REFORM) {
            String command=(f.seat()==0?"G   /   ":"")+orderName(f.order())+"    "+escorts+" ESCORTS";
            right(g,command,height-47,AQUA);
        }
        if(mark!=null) {
            boolean cruiser=mark.kind()==CRUISER;
            right(g,(cruiser?"CRUISER":"DRONE")+"   "+mark.health(),35,AMBER);
            bar(g,width-92,46,82,mark.health()/(cruiser?1750f:95f),AMBER);
            if(!inRange(pilot,mark)) {
                boolean far=mark.pos().distanceTo(pilot.pos())>(f.seat()==0?2300:1050);
                right(g,far?"OUT OF RANGE":"TURN TO TARGET",53,RED_INK);
            }
        }
        if(weapons.windup()>0) {
            int x=width/2;
            boolean locked=weapons.siege()==f.target();
            int ticks=weapons.windup();
            boolean braced=f.boost()>385 && f.boost()-385>ticks;
            int tint=braced?AQUA:RED_INK;
            g.fill(x-54,20,x+54,47,siegeButton(mx,my)?0xf0322531:0xdf0f1422);
            g.drawCenteredString(font,"SIEGE BEAM  "+((ticks+19)/20)+"s",x,23,tint);
            bar(g,x-48,33,96,1-ticks/(float)SIEGE_TICKS,tint);
            String cue=braced?"SHIELD BRACED":ticks<=65 && f.boost()==0?"B  Shield surge":
                    locked?"Keep firing":"Click to target";
            g.drawCenteredString(font,cue,x,38,INK);
        }
        if(f.phase()==ACTIVE && (weapons.flight()>0 || mark!=null && mark.kind()==CRUISER)) {
            boolean tracking=weapons.flight()>0;
            String label=tracking?"TORPEDO AWAY":weapons.lock()>0?"TORPEDO LOCK":"HOLD TO LOCK";
            text(g,label,10,40,tracking?AMBER:AQUA);
            bar(g,10,51,82,tracking?(float)weapons.flight()/FLIGHT_TICKS:
                    (float)weapons.lock()/LOCK_TICKS,tracking?AMBER:AQUA);
        }
        boolean idle=f.phase()==READY || f.phase()==WON || f.phase()==LOST;
        if(idle) {
            String call=f.phase()==READY?"F   /   ENGAGE FLEET":"F   /   NEW ENGAGEMENT";
            int half=font.width(call)/2+8;
            g.fill(width/2-half,height-54,width/2+half,height-37,0xce071426);
            g.fill(width/2-half,height-54,width/2+half,height-53,0xffffbe58);
            g.drawCenteredString(font,call,width/2,height-49,AMBER);
        }
        int energy=f.drive()&127;
        boolean firing=(f.drive()&IonDrive.ACTIVE)!=0;
        boolean cooling=(f.drive()&IonDrive.LOCKED)!=0;
        int tint=cooling?AMBER:firing?INK:AQUA;
        text(g,(cooling?"COOL":firing?"BOOST":"CTRL + W")+"  "+energy+"%",10,height-53,tint);
        bar(g,10,height-41,76,energy*.01f,tint);
        text(g,(int)(pilot.speed()*20)+" m/s   ·   Y "+(int)pilot.pos().y,10,height-28,INK);
        right(g,f.boost()==0?"B   SHIELD SURGE":"SURGE   "+((f.boost()+19)/20)+"s",height-28,f.boost()==0?AQUA:MUTED);
        bar(g,width/2-33,height-26,66,f.heat()/100f,f.heat()>=87?RED_INK:AMBER);
        String tips=f.seat()!=0?"R  Wing   Tab  Target   C  View":width>400?"R  Wing   G  Orders   Tab  Target   C  View":"G  Orders   Tab  Target   C  View";
        text(g,tips,10,height-14,MUTED);
        right(g,f.seat()==0 && width>=440?"V  Bridge    H  Controls    Esc  Deck":"H  Controls    Esc  Deck",height-14,MUTED);
        if(steering) {
            int x=width/2,y=height/2;
            g.fill(x-4,y,x+5,y+1,0xcc6be1ff);g.fill(x,y-4,x+1,y+5,0xcc6be1ff);
        }
        if(help) {
            String[] rows={"FLIGHT CONTROL","W / S     Thrust / reverse",
                    "Ctrl + W    Boost     W + S    Brake","A / D     Turn       Q / E     Strafe",
                    "Space / Shift     Rise / dive","Hold right mouse     Steer and pitch",
                    "Left mouse     Target and fire",
                    "Hold on cruiser     Auto torpedoes","Click beam alert     Target cruiser",
                    "Tab     Cycle targets   ·   B     Surge",
                    "R     Launch / recall wing","G     Screen / focus fire / flank",
                    "C     View    Wheel     Zoom","Middle drag     Look around",
                    "F     Engage    V     Landing / crew","F1     Hide display    Esc     Deck"};
            int l=width/2-111,y=height/2-96;
            g.fill(l,y,l+222,y+192,0xef08172b);
            for(int i=0;i<rows.length;i++) text(g,rows[i],l+9,y+8+i*11,i==0?AQUA:INK);
        }
    }
    private void text(GuiGraphics g,String s,int x,int y,int color){g.drawString(font,s,x,y,color);}
    private void right(GuiGraphics g,String s,int y,int color){text(g,s,width-10-font.width(s),y,color);}
    private static void bar(GuiGraphics g,int x,int y,int w,float fill,int color){
        g.fill(x,y,x+w,y+3,0xc233455b);
        g.fill(x,y,x+(int)(w*fill),y+3,0xff000000|color);
    }
}
