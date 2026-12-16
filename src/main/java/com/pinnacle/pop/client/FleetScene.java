package com.pinnacle.pop.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.pinnacle.pop.fleet.FleetFrame;
import com.pinnacle.pop.fleet.FleetFrame.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;
import static com.pinnacle.pop.fleet.FleetFrame.*;

/** The bridge has its own far plane, independent of terrain distance and shader fog. */
final class FleetScene {
    private static final RenderType SKY=material("environment/meridian_sky");
    private RenderType globe;
    private ResourceLocation surface;
    void orbit(ResourceLocation id) {
        if(id.equals(surface)) return;
        surface=id;
        var image=GalaxyScreen.image(id);
        globe=image==null ? null : RenderType.entityTranslucentEmissive(image);
    }
    private static final RenderType LIGHT=material("fx/radial_glow");
    private static RenderType material(String path) {
        return RenderType.entityTranslucentEmissive(ResourceLocation.fromNamespaceAndPath("pinnacleofpower","textures/"+path+".png"));
    }
    private record Effect(Flash event,int start) {}
    record Marker(Contact c,float x,float y,int distance,boolean visible){}
    private final List<Effect> rays=new ArrayList<>();
    final List<Marker> markers=new ArrayList<>();
    FleetFrame frame,previous;
    float received;
    private Vec3 right,up,eye;
    private float time;

    void accept(FleetFrame f,float now) {
        previous=frame==null?f:frame;
        frame=f;
        received=now;
        for(var e:f.flashes()) rays.add(new Effect(e,f.time()));
        rays.removeIf(ray->frame.time()-ray.start>35);
    }
    private Contact interpolate(Contact next,float t) {
        var old=previous.find(next.id());
        if(old==null || next.pos().distanceToSqr(old.pos())>90*90) return next;
        return new Contact(next.id(),next.kind(),old.pos().lerp(next.pos(),t),Mth.rotLerp(t,old.yaw(),next.yaw()),
                Mth.lerp(t,old.pitch(),next.pitch()),Mth.lerp(t,old.bank(),next.bank()),Mth.lerp(t,old.speed(),next.speed()),next.health());
    }

    void draw(int width,int height,float now,int mode,float azimuth,float elevation,float zoom,float jump) {
        float t=Mth.clamp((now-received)/2f,0,1);
        Contact ship=interpolate(frame.find(frame.seat()),t);
        boolean cap=ship.kind()==FLAGSHIP;
        float yaw=ship.yaw()+azimuth;
        float pitch=ship.pitch()+elevation;
        Vec3 focus=ship.pos().add(0,cap?34:2,0);
        double distance=(cap?535:27)*zoom;
        if(mode==1) {
            eye=cap?ship.local(18,69,-139):ship.local(0,2,4);
            pitch=ship.pitch()+(cap?7:0);
            yaw=ship.yaw();
        } else {
            if(mode==2) {pitch=69;distance=1550*zoom;focus=frame.find(0).pos().add(Vec3.directionFromRotation(0,yaw).scale(290));}
            eye=focus.subtract(Vec3.directionFromRotation(pitch,yaw).scale(distance));
        }
        var ps=new PoseStack();
        ps.mulPose(Axis.XP.rotationDegrees(pitch));
        ps.mulPose(Axis.YP.rotationDegrees(180+yaw));
        right=Vec3.directionFromRotation(0,yaw+90);
        up=Vec3.directionFromRotation(pitch-90,yaw);
        float boost=Mth.clamp((Math.abs(ship.speed())/(cap?3.6f:10)-1)/.68f,0,1);
        var proj=new Matrix4f().perspective((54+13*jump*jump+boost*5*Minecraft.getInstance().options.fovEffectScale().get().floatValue())*Mth.DEG_TO_RAD,(float)width/height,.22f,22000);
        var view=new Matrix4f(proj).mul(ps.last().pose());
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var stack=RenderSystem.getModelViewStack();
        float near=RenderSystem.getShaderFogStart(),far=RenderSystem.getShaderFogEnd();
        RenderSystem.backupProjectionMatrix();
        stack.pushPose();
        try {
            stack.setIdentity();RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(proj,VertexSorting.DISTANCE_TO_ORIGIN);
            RenderSystem.setShaderFogStart(19500);RenderSystem.setShaderFogEnd(21800);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.clear(256,Minecraft.ON_OSX);
            sky(ps,buffers);
            ships(ps,buffers,t,eye,1,jump);
            buffers.endBatch();
            if(jump>0) {
                Vec3 center=ship.pos().subtract(eye);
                float radius=(float)Math.max(480,center.length()*1.25);
                Hyperspace.draw(ps,buffers,center,ship.yaw(),ship.pitch(),radius,18500,jump);
            }
        } finally {
            stack.popPose();RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.setShaderFogStart(near);RenderSystem.setShaderFogEnd(far);
            RenderSystem.clear(256,Minecraft.ON_OSX);
        }
        markers.clear();
        for(var s:frame.ships()) {
            if(s.id()==ship.id() || s.kind()<CRUISER && mode!=2) continue;
            Vec3 p=interpolate(s,t).pos().subtract(eye);
            var v=view.transform(new Vector4f((float)p.x,(float)p.y,(float)p.z,1));
            float x=v.x/Math.max(1,Math.abs(v.w)),y=-v.y/Math.max(1,Math.abs(v.w));
            boolean visible=v.w>0 && Math.abs(x)<.96 && Math.abs(y)<.84;
            if(!visible) {
                float f=Math.max(.001f,Math.max(Math.abs(x)/.94f,Math.abs(y)/.76f));
                x/=f;y/=f;
                if(v.w<0 && Math.abs(x)+Math.abs(y)<.5f)y=.76f;
            }
            markers.add(new Marker(s,(x+1)*width*.5f,(y+1)*height*.5f,(int)ship.pos().distanceTo(s.pos()),visible));
        }
    }

    void outside(PoseStack ps,MultiBufferSource.BufferSource buffers,float now,Vec3 camera,float scale) {
        eye=camera;
        var rotation=Minecraft.getInstance().gameRenderer.getMainCamera().rotation();
        right=new Vec3(new org.joml.Vector3f(-1,0,0).rotate(rotation));
        up=new Vec3(new org.joml.Vector3f(0,1,0).rotate(rotation));
        ships(ps,buffers,Mth.clamp((now-received)/2f,0,1),camera,scale,0);
    }

    private void ships(PoseStack ps,MultiBufferSource.BufferSource buffers,float t,Vec3 camera,float scale,float jump) {
        time=Mth.lerp(t,previous.time(),frame.time());
        ps.pushPose();
        ps.scale(scale,scale,scale);
        for(var s:frame.ships()) {
            var c=interpolate(s,t);
            var p=c.pos().subtract(camera);
            ps.pushPose();
            ps.translate(p.x,p.y,p.z);
            ps.mulPose(Axis.YP.rotationDegrees(-c.yaw()));
            ps.mulPose(Axis.XP.rotationDegrees(c.pitch()));
            ps.mulPose(Axis.ZP.rotationDegrees(c.bank()));
            if(c.kind()==FLAGSHIP) VenatorHull.render(ps,buffers,time+jump*100,Math.max(jump,Math.abs(c.speed())/3.6f),
                    Mth.lerp(t,previous.doors(),frame.doors())/16f);
            else FleetModels.render(c.kind(),ps,buffers,time,Mth.clamp(Math.abs(c.speed())/7,.25f,1));
            ps.popPose();
        }
        var out=buffers.getBuffer(LIGHT);
        var mat=ps.last().pose();
        for(Effect effect:rays) fx(out,mat,effect);
        ps.popPose();
    }

    private void sky(PoseStack ps,MultiBufferSource.BufferSource buffers) {
        var mat=ps.last().pose();
        var sky=buffers.getBuffer(SKY);
        for(int y=0;y<24;y++) for(int x=0;x<56;x++) {
            skyVertex(sky,mat,x,y);
            skyVertex(sky,mat,x,y+1);
            skyVertex(sky,mat,x+1,y+1);
            skyVertex(sky,mat,x+1,y);
        }
        buffers.endBatch(SKY);
        if(globe==null) return;
        var planet=buffers.getBuffer(globe);
        Vec3 center=new Vec3(2400,-4500,5100);
        Vec3 a=new Vec3(-1,0,0).cross(center).normalize().scale(3510);
        Vec3 b=a.cross(center).normalize().scale(3510);
        quad(planet,mat,center,b,a,0xffffff,255);
        buffers.endBatch(globe);
    }
    private static void skyVertex(VertexConsumer out,Matrix4f mat,int x,int y) {
        float u=x/56f,v=y/24f;
        var p=Vec3.directionFromRotation(180*(v-.5f),360*(u-.5f)).scale(14800);
        vertex(out,mat,p,u,v,0xffffff,255);
    }
    private void fx(VertexConsumer out,Matrix4f mat,Effect r) {
        Flash e=r.event;
        float age=time-r.start+1;
        if(age<0 || e.kind()==LIFT) return;
        Vec3 a=e.from().subtract(eye),b=e.to().subtract(eye);
        if(e.kind()<=BLUE) {
            int color=e.kind()==RED?0xff4026:e.kind()==BLUE?0x59edff:0x26adff;
            float life=Mth.clamp((float)a.distanceTo(b)/120,3,11);
            if(age>life+4) return;
            if(age<=life) {
                Vec3 head=a.lerp(b,age/life),tail=a.lerp(b,Math.max(0,(age-1.65)/life));
                Vec3 side=tail.cross(head).normalize().scale(e.kind()==GUN?6.2:3.9);
                Vec3 center=head.add(tail).scale(.5),half=head.subtract(tail).scale(.5);
                quad(out,mat,center,side,half,color,85);
                quad(out,mat,center,side.scale(.65),half,color,255);
                quad(out,mat,center,side.scale(.37),half,0xffffff,248);
                glint(out,mat,head,side.length()*2,color,.9f);
            } else glint(out,mat,b,14,color,1-(age-life)/4);
            if(age<3) glint(out,mat,a,13,color,1-age/3);
        } else {
            boolean big=e.kind()==SHATTER, shield=e.kind()==BARRIER;
            float t=age/(big?31:17);
            if(t>=1) return;
            int color=shield?0x43dfff:0xff8436;
            double radius=big?160:shield?290:26;
            for(int i=0;i<(big?48:24);i++) {
                double angle=i*2.4;
                double d=radius*Math.sqrt(t)*(shield?1:.34+.66*(i%7)/6);
                Vec3 pt=b.add(right.scale(Math.sin(angle)*d)).add(up.scale(Math.cos(angle)*d*(shield?.42:1)));
                glint(out,mat,pt,(1-t)*(big?15:shield?9:4),color,1-t);
            }
            glint(out,mat,b,(1-t)*radius*.76,color,1-t);
        }
    }
    private void glint(VertexConsumer out,Matrix4f mat,Vec3 p,double size,int rgb,float a) {
        size*=2.4;
        quad(out,mat,p,right.scale(size*2.6),up.scale(size*.09),rgb,(int)(a*121));
        quad(out,mat,p,right.scale(size*.65),up.scale(size*.65),rgb,(int)(a*96));
        quad(out,mat,p,right.scale(size*.24),up.scale(size*.24),0xfff8d6,(int)(a*255));
    }
    private static void quad(VertexConsumer out,Matrix4f mat,Vec3 p,Vec3 x,Vec3 y,int rgb,int alpha) {
        vertex(out,mat,p.subtract(x).add(y),0,0,rgb,alpha);
        vertex(out,mat,p.subtract(x).subtract(y),0,1,rgb,alpha);
        vertex(out,mat,p.add(x).subtract(y),1,1,rgb,alpha);
        vertex(out,mat,p.add(x).add(y),1,0,rgb,alpha);
    }
    private static void vertex(VertexConsumer out,Matrix4f mat,Vec3 p,float u,float v,int rgb,int a) {
        out.vertex(mat,(float)p.x,(float)p.y,(float)p.z).color(rgb>>16&255,rgb>>8&255,rgb&255,a)
                .uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0,1,0).endVertex();
    }
}
