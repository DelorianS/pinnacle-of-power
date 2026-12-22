package com.pinnacle.pop.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.pinnacle.pop.fleet.FleetCommand;
import com.pinnacle.pop.net.Approach;
import com.pinnacle.pop.net.FlightTransit;
import com.pinnacle.pop.registry.ShipSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import static com.pinnacle.pop.net.Approach.*;

@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class LandingScene {
    private static Approach current;
    private static ClientLevel world;
    private static float received,impact=-100;

    public static void receive(Approach packet) {
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null) return;
        boolean deck=mc.level.dimension().location().equals(FleetCommand.DECK);
        if(!deck && !mc.level.dimension().location().equals(packet.planet())) return;
        int before=current==null || world!=mc.level ? END : current.phase();
        current=packet.phase()==END?null:packet;
        world=mc.level;
        received=FleetScreen.clock();
        if(!deck || before==packet.phase()) return;
        if(packet.phase()==MOORING) impact=received;
        var cue=switch(packet.phase()) {
            case DESCENT -> ShipSounds.HYPERSPACE_ARRIVE;
            case MOORING -> ShipSounds.FALCON_LANDING;
            case LANDED,RELEASE -> ShipSounds.TRANSPORT_DOORS;
            case CLIMB -> ShipSounds.FALCON_TAKEOFF;
            default -> ShipSounds.HYPERSPACE_JUMP;
        };
        mc.player.playSound(cue.get(),.87f,.63f);
    }

    @SubscribeEvent public static void unload(net.minecraftforge.event.level.LevelEvent.Unload e) {
        if(e.getLevel()==world) {
            world=null;
            current=null;
            impact=-100;
        }
    }

    @SubscribeEvent public static void reset(ClientPlayerNetworkEvent.LoggingOut e) {
        current=null;
        world=null;
        impact=-100;
        LandingMesh.close();
    }

    private static boolean fresh() {
        return current!=null && world==Minecraft.getInstance().level && FleetScreen.clock()-received<36;
    }
    static boolean aboard(BlockPos origin) {
        return fresh() && current.berth().equals(origin) && world.dimension().location().equals(FleetCommand.DECK);
    }
    static boolean orbital() { return ticks()>=169; }
    static boolean open() { return fresh() && current.phase()==LANDED; }
    private static float ticks() { return current.time(FleetScreen.clock()-received); }
    private static float day() {
        float angle=(Math.floorMod(current.daylight(),24000)-6000)*Mth.TWO_PI/24000;
        return Mth.clamp(.42f+Mth.cos(angle),0,1);
    }

    static String status() {
        return switch(current.phase()) {
            case MOORING -> "TOUCHDOWN   /   Securing landing gear";
            case LANDED -> "RAMP OPEN   /   Gold hatch aft, left of centre";
            case RELEASE -> "HOLD   /   Clearing the runway";
            default -> (current.phase()==CLIMB?"ASCENT":"APPROACH")+"   /   "+
                    Math.round(pose(ticks()).height())+" m   /   "+
                    Math.round(pose(ticks()).aft())+" m to pad";
        };
    }

    @SubscribeEvent public static void vibration(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        if(!fresh() || !world.dimension().location().equals(FleetCommand.DECK)) return;
        float age=FleetScreen.clock()-impact;
        if(age>=0 && age<14) event.setPitch(event.getPitch()+Mth.sin(age*1.45f)*.72f*(1-age/14)*
                Minecraft.getInstance().options.damageTiltStrength().get().floatValue());
    }

    static void window(boolean bow,boolean hatch,float x,float y,float depth) {
        float ticks=ticks();
        if(orbital()) {
            veil(Mth.clamp((FLIGHT-ticks)/29,0,1),day());
            return;
        }
        var flight=pose(ticks);
        var view=new Matrix4f();
        if(hatch) {
            view.rotateY(Mth.HALF_PI).translate(-23+depth,-10-y+14,x);
        } else {
            // The pressure glass is an inclined forward sight. Keep the touchdown zone in
            // view over the foreshortened bow as the flight path flattens.
            float look=(bow?4:15)+.20f*ticks;
            view.rotateX(look*Mth.DEG_TO_RAD).translate(x,-(bow?10+y-3.6f:32+y-15.62f),(bow?76:-28)-depth);
        }
        var ground=new Matrix4f(view).rotateZ(-flight.bank()*Mth.DEG_TO_RAD)
                .rotateX(-flight.pitch()*Mth.DEG_TO_RAD).translate(0,-flight.height(),-flight.aft());
        RenderSystem.disableCull();
        try {
            new PortPanorama(ground,day()).render(current.planet(),FleetScreen.clock(),hatch);
            LandingMesh.draw(false,ground,day(),current.planet(),current.providence());
            LandingMesh.draw(true,view,day(),current.planet(),current.providence());
            if(ticks>100) {
                float cloud=Mth.clamp((ticks-100)/67,0,1);
                veil(cloud*cloud*(3-2*cloud),day());
            }
        } finally {
            RenderSystem.enableCull();
        }
    }

    private static void veil(float density,float day) {
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var b=Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        int c=(int)(45+day*160);
        for(int i=0;i<4;i++) b.vertex(i<2?-10000:10000,i==1||i==2?10000:-10000,-100).color(c,c+14,c+29,(int)(density*255)).endVertex();
        BufferUploader.drawWithShader(b.end());
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
    }

    // Under the moving vessel. Clip the shadow to the runway, including while crossing its tail.
    private static void wash(Matrix4f ground,Matrix4f hull,Pose f,float clock) {
        if(f.height()<.002f) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var b=Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        int shade=(int)(108*Mth.clamp(1-f.height()/110,0,1));
        for(int z=-77;z<78;z++) {
            float front=z+f.aft(),back=Math.min(80,front+1);
            if(front>=80) break;
            float w=z<10?4+(z+77)*.25f:z<28?20:z<51?20+(z-28)*.56f:z<60?33-(z-51)*2:14;
            for(int step=0;step<4;step++) {
                float radius=w+step*1.25f;
                b.vertex(ground,-radius,1.04f,front).color(3,8,21,shade/4).endVertex();
                b.vertex(ground,radius,1.04f,front).color(3,8,21,shade/4).endVertex();
                b.vertex(ground,radius,1.04f,back).color(3,8,21,shade/4).endVertex();
                b.vertex(ground,-radius,1.04f,back).color(3,8,21,shade/4).endVertex();
            }
        }
        float thrust=Mth.clamp(f.height()/20,0,1);
        for(int side:new int[]{-1,1}) {
            jet(b,hull,8*side,9,77.6f,2.6f,thrust,clock);
            jet(b,hull,15*side,10,64,2.1f,thrust,clock+2);
            jet(b,hull,3*side,8,64,1.3f,thrust,clock+4);
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private static void jet(BufferBuilder b,Matrix4f m,float x,float y,float z,float r,float power,float time) {
        float tail=z+r*power*(6+.32f*Mth.sin(time*.91f));
        for(int i=0;i<16;i++) {
            float a=i*Mth.TWO_PI/16,d=(i+1)*Mth.TWO_PI/16;
            int alpha=(int)(power*177);
            b.vertex(m,x+r*Mth.cos(a),y+r*Mth.sin(a),z).color(152,236,255,alpha).endVertex();
            b.vertex(m,x+r*Mth.cos(d),y+r*Mth.sin(d),z).color(152,236,255,alpha).endVertex();
            b.vertex(m,x+.18f*r*Mth.cos(d),y+.18f*r*Mth.sin(d),tail).color(38,87,255,0).endVertex();
            b.vertex(m,x+.18f*r*Mth.cos(a),y+.18f*r*Mth.sin(a),tail).color(38,87,255,0).endVertex();
        }
    }

    // Fill gaps in the first surface chunks with the same geometry seen through the hatch.
    static void pier(RenderLevelStageEvent e,FlightTransit transfer) {
        var delta=transfer.pier().getCenter().subtract(e.getCamera().getPosition());
        var view=new Matrix4f().rotateY(Mth.PI).rotate(new Quaternionf(e.getCamera().rotation()).conjugate())
                .translate((float)delta.x,(float)delta.y-.5f,(float)delta.z);
        float light=Minecraft.getInstance().level.getSkyDarken(e.getPartialTick());
        RenderSystem.enableDepthTest();
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(2,2);
        RenderSystem.disableCull();
        try {
            LandingMesh.draw(false,view,light,transfer.destination(),transfer.providence());
            if(transfer.kind()==FlightTransit.Kind.RAMP)
                LandingMesh.draw(true,view,light,transfer.destination(),transfer.providence());
        } finally {
            RenderSystem.enableCull();
            RenderSystem.polygonOffset(0,0);
            RenderSystem.disablePolygonOffset();
        }
    }

    @SubscribeEvent public static void exterior(RenderLevelStageEvent e) {
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL || !fresh() || current.phase()==LANDED
                || !world.dimension().location().equals(current.planet())) return;
        var f=pose(ticks());
        var eye=e.getCamera().getPosition();
        var at=current.pier().getCenter().add(0,f.height()-.5,f.aft());
        var ground=new Matrix4f().rotateY(Mth.PI).rotate(new Quaternionf(e.getCamera().rotation()).conjugate())
                .translate((float)(at.x-eye.x),(float)(at.y-eye.y)-f.height(),(float)(at.z-eye.z)-f.aft());
        var matrix=new Matrix4f(ground).translate(0,f.height(),f.aft())
                .rotateX(f.pitch()*Mth.DEG_TO_RAD).rotateZ(f.bank()*Mth.DEG_TO_RAD);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        try {
            // Keep the proxy in front of coincident faces while the block batches are streaming.
            if(f.height()==0) {
                RenderSystem.enablePolygonOffset();
                RenderSystem.polygonOffset(-1,-1);
            }
            try {
                LandingMesh.draw(true,matrix,day(),current.planet(),current.providence());
            } finally {
                if(f.height()==0) {
                    RenderSystem.polygonOffset(0,0);
                    RenderSystem.disablePolygonOffset();
                }
            }
            wash(ground,matrix,f,FleetScreen.clock());
        } finally {
            RenderSystem.enableCull();
        }
    }
}
