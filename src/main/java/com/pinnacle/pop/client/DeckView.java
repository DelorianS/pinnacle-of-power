package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.fleet.FleetFrame.Contact;
import com.pinnacle.pop.net.FleetPacket.View;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.Locale;

/** The walkable deck is in a separate dimension. Project the berth's orbit through the bridge. */
final class DeckView {
    private static final RenderType SKY = RenderType.entityTranslucentEmissive(
            ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"textures/environment/meridian_sky.png"));
    // Visible glass intervals, relative to the centre of the helm. Leave the steel mullions solid.
    private static final float[] PANES = {-12.5f,-11.5f,-10.5f,-5.5f,-4.5f,4.5f,5.5f,10.5f,11.5f,12.5f};
    private static BlockPos origin;
    private static ResourceLocation surface;
    private static Contact carrier;
    private static String location, telemetry;
    static RenderType globe;

    static void clear() {
        origin=null;
        surface=null;
        globe=null;
    }

    static String name(ResourceLocation id) {
        return id.equals(Galaxy.HOME) ? "EARTH" : GalaxyScreen.name("planet",id).getString().toUpperCase(Locale.ROOT);
    }

    static String position(Contact ship) {
        var p=ship.pos();
        int heading=Math.floorMod(Math.round(ship.yaw())+180,360);
        return "X "+Mth.floor(p.x)+"   Y "+Mth.floor(p.y)+"   Z "+Mth.floor(p.z)+"    HDG "+heading+"\u00b0";
    }

    static void receive(View view) {
        origin=BlockPos.of(view.berth());
        carrier=view.frame().find(0);
        if(!view.planet().equals(surface)) {
            surface=view.planet();
            var image=GalaxyScreen.image(surface);
            globe=image==null ? null : RenderType.entityTranslucentEmissive(image);
            location=name(surface)+"  /  ORBIT";
        }
        telemetry=position(carrier);
    }

    // The centre of the bridge is enclosed by the floor and blast screen.
    // Keep the side stairwells open and cull only models on the hangar floor.
    static boolean hiddenHangar(net.minecraft.world.entity.Entity entity,double x,double y,double z) {
        if(origin==null || !entity.level().dimension().location().equals(com.pinnacle.pop.fleet.FleetCommand.DECK)) return false;
        if(Minecraft.getInstance().screen instanceof FleetScreen) return true;
        double depth=z-origin.getZ();
        return y>=origin.getY()+14 && y<origin.getY()+22 && Math.abs(x-origin.getX()-.5)<10
                && depth>=-9 && depth<10 && entity.getY()<origin.getY()+8
                && entity.getZ()>=origin.getZ()+18 && entity.getZ()<origin.getZ()+86;
    }

    static void hud(Minecraft mc,GuiGraphics g,int width) {
        if(origin==null || mc.screen!=null) return;
        var p=mc.player.position();
        double z=p.z-origin.getZ(), y=p.y-origin.getY();
        boolean bow=z>354 && z<401;
        if(Math.abs(p.x-origin.getX())>21 || !bow && (z< -10 || z>12 || y<13 || y>22)) return;
        String label=(bow?"BOW":"BRIDGE")+"    "+location;
        int w=Math.min(width-16,Math.max(mc.font.width(label),mc.font.width(telemetry))+14);
        g.fill(8,8,8+w,35,0xb4081422);
        g.fill(8,8,10,35,0xff55e1d4);
        g.drawString(mc.font,mc.font.plainSubstrByWidth(label,w-14),15,12,0xff79e5d8);
        g.drawString(mc.font,mc.font.plainSubstrByWidth(telemetry,w-14),15,23,0xffe5f2ff);
    }

    static void bridge(RenderLevelStageEvent event,MultiBufferSource.BufferSource buffers) {
        if(origin==null) return;
        var camera=event.getCamera();
        var eye=camera.getPosition();
        float x=(float)(eye.x-origin.getX()-.5), y=(float)(eye.y-origin.getY()), z=(float)(eye.z-origin.getZ());
        if(z< -15 || z>=9.97f || Math.abs(x)>24 || y<12 || y>23) return;
        if(!event.getFrustum().isVisible(new net.minecraft.world.phys.AABB(-12,15,9.9,13,20,10).move(origin))) return;
        var ps=new PoseStack();
        ps.mulPose(Axis.YP.rotationDegrees(180));
        ps.mulPose(new org.joml.Quaternionf(camera.rotation()).conjugate());
        ps.translate(-x,-y,-z);
        var m=ps.last().pose();
        // Project from the actual eye point. Moving along the bridge reveals a different
        // section of the same sky through each pane, even in a third-person view.
        float depth=10-z;
        float yaw=(float)Math.toRadians(carrier.yaw());
        float pitch=(float)Math.toRadians(carrier.pitch());
        float skyWidth=50+depth*3;
        layer(m,buffers,SKY,9.985f,x*.6f+Mth.sin(yaw)*depth*.45f,17+(y-16)*.3f,skyWidth,skyWidth*.5f);
        if(globe!=null) {
            float scale=depth*Mth.clamp(.49f+(205-(float)carrier.pos().y)*.00045f,.32f,.6f);
            layer(m,buffers,globe,9.97f,x+depth*(.16f+.15f*Mth.sin(yaw)),
                    y+depth*(.055f+.18f*Mth.sin(pitch)),scale,scale);
        }
    }

    private static void layer(Matrix4f m,MultiBufferSource.BufferSource buffers,RenderType type,
                              float z,float cx,float cy,float w,float h) {
        float base=cy-h/2, top=cy+h/2, bottom=Math.max(15,base), high=Math.min(20,top);
        if(bottom>=high) return;
        var out=buffers.getBuffer(type);
        for(int i=0;i<PANES.length;i+=2) {
            float left=Math.min(cx+w/2,PANES[i+1]), right=Math.max(cx-w/2,PANES[i]);
            if(left<=right) continue;
            float u=.5f+(cx-left)/w, u1=.5f+(cx-right)/w, v=(top-high)/h, v1=(top-bottom)/h;
            CapitalSky.vertex(out,m,left,high,z,u,v,0xffffff);
            CapitalSky.vertex(out,m,left,bottom,z,u,v1,0xffffff);
            CapitalSky.vertex(out,m,right,bottom,z,u1,v1,0xffffff);
            CapitalSky.vertex(out,m,right,high,z,u1,v,0xffffff);
        }
        buffers.endBatch(type);
    }
}
