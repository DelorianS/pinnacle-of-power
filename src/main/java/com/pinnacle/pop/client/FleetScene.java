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
        if(frame!=null && (f.time()<frame.time() || f.time()-frame.time()>10)) {
            rays.clear();
            frame=null;
        }
        previous=frame==null?f:frame;
        frame=f;
        received=now;
        for(var e:f.flashes()) rays.add(new Effect(e,f.time()));
        rays.removeIf(ray->frame.time()-ray.start>35);
        if(rays.size()>320) rays.subList(0,rays.size()-320).clear();
    }
    private Contact interpolate(Contact next,float t) {
        var old=previous.find(next.id());
        if(old==null || old.kind()!=next.kind() || next.pos().distanceToSqr(old.pos())>90*90) return next;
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
            eye=cap?ship.local(frame.providence()?0:18,frame.providence()?73:69,-139):ship.local(0,2,4);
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
            ships(ps,buffers,t,eye,1,jump,false);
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
            if(s.id()==ship.id() || !hostile(s.kind()) && mode!=2) continue;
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

    void window(MultiBufferSource.BufferSource buffers,float now,float jump,boolean bow,
                float x,float y,float depth) {
        float t=Mth.clamp((now-received)/2f,0,1);
        Contact cap=interpolate(frame.find(0),t);
        eye=bow ? cap.local(x,23+y-3,251-depth) : cap.local((frame.providence()?0:18)+x,(frame.providence()?73:69)+y-16.62,-139-depth);
        right=cap.local(-1,0,0).subtract(cap.pos());
        up=cap.local(0,1,0).subtract(cap.pos());
        var ps=new PoseStack();
        ps.mulPose(Axis.YP.rotationDegrees(180));
        ps.mulPose(Axis.ZP.rotationDegrees(-cap.bank()));
        ps.mulPose(Axis.XP.rotationDegrees(-cap.pitch()));
        ps.mulPose(Axis.YP.rotationDegrees(cap.yaw()));
        sky(ps,buffers);
        ships(ps,buffers,t,eye,1,jump,true);
        buffers.endBatch();
        if(jump>0) Hyperspace.draw(ps,buffers,cap.pos().subtract(eye),cap.yaw(),cap.pitch(),540,18500,jump);
    }

    // Project a contact through the same opening used by the 3D pass, then
    // through the player's actual camera. No selectable targets behind a pillar.
    void glassContacts(Matrix4f projection,float now,float depth,float x,float y,
                       float bottom,float top,float[] panes) {
        var windowNormal=up.cross(right);
        var window=Minecraft.getInstance().getWindow();
        float t=Mth.clamp((now-received)/2f,0,1);
        for(var s:frame.ships()) {
            if(!hostile(s.kind())) continue;
            var point=interpolate(s,t).pos().subtract(eye);
            double d=point.dot(windowNormal);
            if(d<=depth) continue;
            float dx=(float)(-point.dot(right)*depth/d), dy=(float)(point.dot(up)*depth/d);
            if(y+dy<=bottom || y+dy>=top) continue;
            boolean visible=false;
            for(int i=0;i<panes.length;i+=2)
                if(x+dx>=panes[i] && x+dx<=panes[i+1]) {visible=true;break;}
            if(!visible) continue;
            float fraction=1-.48f/depth;
            if(fraction>0 && com.pinnacle.pop.fleet.BridgeRib.blocksMarker(x+dx*fraction,y+dy*fraction)) continue;
            var screen=projection.transform(new Vector4f(x+dx,y+dy,0,1));
            if(screen.w<=0 || Math.abs(screen.x)>screen.w || Math.abs(screen.y)>screen.w) continue;
            markers.add(new Marker(s,(1+screen.x/screen.w)*window.getGuiScaledWidth()*.5f,
                    (1-screen.y/screen.w)*window.getGuiScaledHeight()*.5f,
                    (int)s.pos().distanceTo(frame.find(0).pos()),true));
        }
    }

    void outside(PoseStack ps,MultiBufferSource.BufferSource buffers,float now,Vec3 camera,float scale) {
        eye=camera;
        var rotation=Minecraft.getInstance().gameRenderer.getMainCamera().rotation();
        right=new Vec3(new org.joml.Vector3f(-1,0,0).rotate(rotation));
        up=new Vec3(new org.joml.Vector3f(0,1,0).rotate(rotation));
        ships(ps,buffers,Mth.clamp((now-received)/2f,0,1),camera,scale,0,false);
    }

    private void ships(PoseStack ps,MultiBufferSource.BufferSource buffers,float t,Vec3 camera,float scale,float jump,boolean window) {
        time=Mth.lerp(t,previous.time(),frame.time());
        if(window && (FleetScreen.clock()-received>6 || previous.time()==frame.time())) rays.clear();
        ps.pushPose();
        ps.scale(scale,scale,scale);
        var normal=window?up.cross(right):Vec3.ZERO;
        for(var s:frame.ships()) {
            var c=interpolate(s,t);
            var p=c.pos().subtract(camera);
            if(window && c.kind()!=FLAGSHIP && p.dot(normal)<-(c.kind()==CRUISER || c.kind()==ESCORT?190:25)) continue;
            ps.pushPose();
            ps.translate(p.x,p.y,p.z);
            ps.mulPose(Axis.YP.rotationDegrees(-c.yaw()));
            ps.mulPose(Axis.XP.rotationDegrees(c.pitch()));
            ps.mulPose(Axis.ZP.rotationDegrees(c.bank()));
            if(c.kind()==FLAGSHIP && frame.providence())
                ProvidenceHull.render(ps,buffers,time+jump*100,Math.max(jump,Math.abs(c.speed())/3.6f),
                        c.id()==0?Mth.lerp(t,previous.doors(),frame.doors())/16f:0);
            else if(c.kind()==FLAGSHIP) VenatorHull.render(ps,buffers,time+jump*100,Math.max(jump,Math.abs(c.speed())/3.6f),
                    c.id()==0?Mth.lerp(t,previous.doors(),frame.doors())/16f:0);
            else FleetModels.render(c.kind(),ps,buffers,time,Mth.clamp(Math.abs(c.speed())/7,.25f,1),p.lengthSqr());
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
        // A fixed orbital horizon, shared by the tactical cameras and both observation decks.
        Vec3 center=new Vec3(2350,-2080,6000);
        Vec3 a=new Vec3(-1,0,0).cross(center).normalize().scale(3510);
        Vec3 b=a.cross(center).normalize().scale(3510);
        quad(planet,mat,center,b,a,0xc9d5ec,255);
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
                Vec3 head=a.lerp(b,age/life),tail=a.lerp(b,Math.max(0,(age-2.2)/life));
                Vec3 side=tail.cross(head).normalize().scale(e.kind()==GUN?10:6.6);
                Vec3 center=head.add(tail).scale(.5),half=head.subtract(tail).scale(.5);
                quad(out,mat,center,side.scale(1.9),half,color,89);
                quad(out,mat,center,side,half,color,173);
                quad(out,mat,center,side.scale(.65),half,color,255);
                quad(out,mat,center,side.scale(.34),half,0xfff8e1,248);
                glint(out,mat,head,side.length()*2.6,color,.97f);
            } else glint(out,mat,b,14,color,1-(age-life)/4);
            if(age<3) glint(out,mat,a,13,color,1-age/3);
        } else if(e.kind()==IMPACT) {
            // Propagate a curved ripple away from the real contact point after the bolt arrives.
            float travel=Mth.clamp((float)a.distanceTo(b)/120,3,11);
            float phase=(age-travel)/12;
            if(phase<0 || phase>=1) return;
            Vec3 normal=a.subtract(b).normalize();
            Vec3 tangent=normal.cross(Math.abs(normal.y)>.95?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
            Vec3 across=tangent.cross(normal);
            boolean shield=frame.shield()>0;
            float fade=(1-phase)*(1-phase);
            double radius=(shield?120:48)*Math.sqrt(phase);
            int tint=shield?0x46cfff:0xff6323;
            glint(out,mat,b,27*fade,tint,fade);
            for(int i=0;i<36;i++) {
                float angle=i*Mth.TWO_PI/36;
                var radial=tangent.scale(Mth.cos(angle)).add(across.scale(Mth.sin(angle)));
                var rim=b.add(radial.scale(radius)).subtract(normal.scale(radius*radius/350));
                quad(out,mat,rim,radial.cross(normal).scale(radius*.39),radial.scale(6*fade),tint,(int)(227*fade));
                if(i%5==0) glint(out,mat,rim.add(normal.scale(phase*(12+i))),2,tint,fade);
            }
        } else {
            boolean big=e.kind()==SHATTER, shield=e.kind()==BARRIER;
            float t=age/(big?31:17);
            if(t>=1) return;
            int color=shield?0x43dfff:0xff8436;
            double radius=big?160:shield?290:26;
            for(int i=0;i<(big?48:24);i++) {
                double angle=i*2.4;
                double d=radius*Math.sqrt(t)*(shield?1:.34+.66*(i%7)/6);
                double y=2*Mth.frac(i*.618034f)-1;
                double spread=d*Math.sqrt(1-y*y);
                Vec3 pt=b.add(Math.sin(angle)*spread,y*d*(shield?.42:1),Math.cos(angle)*spread);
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
