package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.entity.ExarKun;
import com.pinnacle.pop.entity.ExarKun.Move;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.object.Color;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

public final class ExarKunRenderer extends GeoEntityRenderer<ExarKun> {
    public ExarKunRenderer(EntityRendererProvider.Context context) {
        super(context,new Spirit(context.getResourceManager()));
        shadowRadius=0;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override public boolean shouldRender(ExarKun kun, Frustum frustum, double x,double y,double z) {
        return kun.distanceToSqr(x,y,z)<=44*44 || super.shouldRender(kun,frustum,x,y,z);
    }

    @Override protected float getDeathMaxRotation(ExarKun kun) { return 0; }

    @Override public RenderType getRenderType(ExarKun kun,ResourceLocation texture,MultiBufferSource buffers,float f) {
        return RenderType.entityTranslucent(texture);
    }

    @Override public Color getRenderColor(ExarKun kun,float f,int light) {
        float alpha=kun.isAlive()? switch(kun.move()) {
            case RISE -> (kun.frame()+f)/14;
            case FALL -> 1-(kun.frame()+f)/20;
            default -> 1;
        } : 1-(kun.deathTime+f)/20;
        return Color.ofRGBA(245,246,255,(int)(240*Mth.clamp(alpha,0,1)));
    }

    private static final class Actor {
        final Map<String,DuelClips.Pose> snapshots=new HashMap<>();
        final ArrayDeque<Edge> trail=new ArrayDeque<>();
        Move move;
        float age, time, gait, upper, lower, blend;
        int last;
    }

    private static final class Spirit extends DefaultedEntityGeoModel<ExarKun> {
        final Map<ExarKun,Actor> actors=new WeakHashMap<>();
        final Map<String,DuelClips.Clip> clips;

        Spirit(ResourceManager resources) {
            super(ResourceLocation.fromNamespaceAndPath("pinnacleofpower","exar_kun"));
            clips=DuelClips.load(resources,getAnimationResource(null));
        }

        @Override public void setCustomAnimations(ExarKun kun,long id,AnimationState<ExarKun> state) {
            super.setCustomAnimations(kun,id,state);
            var actor=actors.computeIfAbsent(kun,k->new Actor());
            var rig=getAnimationProcessor();
            float f=state.getPartialTick(),age=kun.tickCount+f,dt=Math.max(0,age-actor.age);
            Move action=kun.isAlive()?kun.move():Move.FALL;
            int tick=kun.isAlive()?kun.frame():kun.deathTime;
            // Blend from the last visible pose on interruption; don't retime the hit.
            if(actor.move!=action || tick<actor.last || dt>5) {
                actor.snapshots.values().forEach(DuelClips.Pose::freeze);
                actor.blend=actor.move==null || dt>5 || kun.isNoAi()?0:3;
                actor.move=action;
                actor.time=tick+f;
                actor.trail.clear();
            } else actor.time=Mth.clamp(actor.time+dt,tick,tick+1);
            if(kun.isNoAi() && kun.isAlive()) actor.time=tick;
            actor.last=tick;
            actor.age=age;
            float u=actor.blend==0?1:Math.min(1,actor.time/actor.blend);
            float speed=(float)Math.hypot(kun.getX()-kun.xo,kun.getZ()-kun.zo);
            actor.gait=Mth.lerp(Math.min(1,dt*.42f),actor.gait,Mth.clamp(speed*5,0,1));
            var clip=clips.get("animation.exar_kun."+action.name().toLowerCase(Locale.ROOT));
            var walk=action==Move.IDLE?clips.get("animation.exar_kun.walk"):null;
            float time=walk==null?actor.time:age%60;
            for(var joint:clip.joints().values()) {
                var sample=actor.snapshots.computeIfAbsent(joint.name(),j->new DuelClips.Pose());
                var moving=walk==null?null:walk.joints().get(joint.name());
                sample.apply(rig.getBone(joint.name()),moving==null?joint:moving,
                        moving==null?null:joint,actor.gait,time,u*u*(3-2*u));
            }
            // Inertia travels from the clasp to the embroidered edge of the train.
            float turn=actor.snapshots.get("body").y;
            actor.upper=Mth.lerp(1-(float)Math.exp(-dt*.63),actor.upper,turn);
            actor.lower=Mth.lerp(1-(float)Math.exp(-dt*.25),actor.lower,actor.upper);
            float lag=Mth.clamp(actor.lower-turn,-.64f,.64f);
            for(int i=-2;i<=2;i++) {
                float wind=age*.16f+.87f*i;
                var panel=rig.getBone("cape"+i);
                var hem=rig.getBone("hem"+i);
                panel.setRotX(panel.getRotX()+.047f*Mth.sin(wind));
                hem.setRotX(hem.getRotX()+(.075f+.015f*kun.phase())*Mth.sin(wind-1.27f));
                hem.setRotZ(hem.getRotZ()+.42f*lag);
            }
            var hair=rig.getBone("tail");
            hair.setRotZ(hair.getRotZ()-.54f*lag+.036f*Mth.sin(age*.19f));
            var head=rig.getBone("head");
            head.setRotX(head.getRotX()+.16f*Mth.sin(Mth.PI*Mth.clamp((kun.hurtTime-f)/10,0,1)));
            ((GeoBone)rig.getBone("staff")).setTrackingMatrices(true);
        }
    }

    private record Edge(Vec3 grip, Vec3 axis, float age) {}

    @Override public void render(ExarKun kun,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        super.render(kun,yaw,partial,pose,buffers,LightTexture.pack(Math.max(11,LightTexture.block(light)),LightTexture.sky(light)));
        if(!kun.isAlive() || kun.isInvisible()) return;
        var model=(Spirit)getGeoModel();
        var actor=model.actors.get(kun);
        if(actor!=null && kun.move()!=Move.FALL) {
            var socket=((GeoBone)model.getAnimationProcessor().getBone("staff")).getLocalSpaceMatrix();
            var origin=kun.getPosition(partial);
            var grip=origin.add(new Vec3(socket.getTranslation(new Vector3f())));
            var shaft=new Vec3(socket.transformDirection(new Vector3f(1,0,0))).normalize();
            float age=kun.tickCount+partial;
            var h=actor.trail;
            while(!h.isEmpty() && age-h.getFirst().age>2.35f) h.removeFirst();
            var current=new Edge(grip,shaft,age);
            var eye=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            var ink=new ArenaInk(pose,buffers,Vec3.ZERO);
            for(int side=-1;side<=1;side+=2) {
                Vec3 across=shaft.cross(eye.subtract(grip)).normalize();
                Vec3 a=grip.subtract(origin).add(shaft.scale(side*.47));
                Vec3 b=a.add(shaft.scale(side*1.52));
                for(int i=1;i<=4;i++) {
                    var w=across.scale(.038+i*.026);
                    quad(ink,a.subtract(w),b.subtract(w),b.add(w),a.add(w),0x268fff,42-i*6);
                }
                Edge previous=null;
                for(var edge:h) {
                    if(previous!=null) stroke(ink,origin,previous,edge,side,age);
                    previous=edge;
                }
                if(previous!=null) stroke(ink,origin,previous,current,side,age);
            }
            if(h.isEmpty() || age-h.getLast().age>=.2f) h.addLast(current);
        }
        KunSigils.render(kun,partial,pose,buffers);
    }

    // Both ribbons sample the actual armature, including partial tick interpolation and turns.
    private static void stroke(ArenaInk ink,Vec3 origin,Edge a,Edge b,int side,float age) {
        Vec3 x=a.grip.subtract(origin),y=b.grip.subtract(origin);
        Vec3 p=x.add(a.axis.scale(side*2)),q=y.add(b.axis.scale(side*2));
        double speed=p.distanceTo(q)/Math.max(.1,b.age-a.age);
        int alpha=(int)(95*Math.min(1,speed*1.35)*Math.max(0,1-(age-a.age)/2.35));
        if(alpha<=2 || p.distanceToSqr(q)>8) return;
        quad(ink,p,q,y.add(b.axis.scale(side*.5)),x.add(a.axis.scale(side*.5)),0x217ffe,alpha);
        quad(ink,p,q,y.add(b.axis.scale(side*1.93)),x.add(a.axis.scale(side*1.93)),0x93eaff,alpha+15);
    }

    private static void quad(ArenaInk ink,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int rgb,int alpha) {
        vertex(ink,a,rgb,alpha);
        vertex(ink,b,rgb,alpha);
        vertex(ink,c,rgb,alpha);
        vertex(ink,d,rgb,alpha);
    }

    private static void vertex(ArenaInk ink,Vec3 p,int rgb,int alpha) {
        ink.buffer().vertex(ink.transform().pose(),(float)p.x,(float)p.y,(float)p.z)
                .color(rgb>>16,rgb>>8&255,rgb&255,alpha).uv(.5f,.5f)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(ink.transform().normal(),0,1,0).endVertex();
    }
}
