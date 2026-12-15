package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.item.JediCloak;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid="pinnacleofpower", value=Dist.CLIENT)
public final class CloakRenderer {
    private static final WeakHashMap<Player, Cloth> worn = new WeakHashMap<>();
    private static final int W=9, H=13;
    private static final float DROP=.112f;

    // Local frame: X across the shoulders, Y down, Z away from the back.
    private static final class Cloth {
        final Vector3f[] now=new Vector3f[W*H], old=new Vector3f[W*H];
        final Vec3[] surface=new Vec3[W*H];
        double x,y,z;
        float yaw;
        Cloth(Player p) {
            x=p.getX(); y=p.getY(); z=p.getZ(); yaw=p.yBodyRot;
            for(int i=0;i<now.length;i++) {
                int row=i/W;
                now[i]=new Vector3f((i%W-4)*(.084f+row*.003f),row*DROP,row*.015f);
                old[i]=new Vector3f(now[i]);
            }
        }

        void tick(Player p) {
            float angle=p.yBodyRot*Mth.DEG_TO_RAD, sin=Mth.sin(angle), cos=Mth.cos(angle);
            float dx=(float)(p.getX()-x), dz=(float)(p.getZ()-z);
            float forward=Mth.clamp(dz*cos-dx*sin,-.18f,.45f);
            float side=Mth.clamp(dx*cos+dz*sin,-.3f,.3f);
            float turn=Mth.clamp(Mth.wrapDegrees(p.yBodyRot-yaw)*.002f,-.11f,.11f);
            float lift=Mth.clamp((float)(p.getY()-y),-.65f,.65f);
            x=p.getX(); y=p.getY(); z=p.getZ(); yaw=p.yBodyRot;
            for (int i=W;i<now.length;i++) {
                var q=now[i]; var prev=old[i];
                float t=(i/W)/12f, u=(i%W-4)*.25f;
                float breeze=Mth.sin(p.tickCount*.17f-t*5+u*2+p.getId());
                float vx=(q.x-prev.x)*.8f+(u*(.336f+.14f*t)-q.x)*.24f+t*(side*.16f+turn+.006f*breeze);
                float vy=(q.y-prev.y)*.8f+.026f+lift*.09f;
                float vz=(q.z-prev.z)*.8f+.005f+forward*.115f+Math.abs(lift)*.032f+.007f*breeze+turn*u*.32f;
                prev.set(q);
                q.add(vx,vy,vz);
            }
            // Alternate length constraints with transverse seams. Top row stays pinned.
            for(int pass=0;pass<5;pass++) for(int i=W;i<now.length;i++) {
                var q=now[i];
                if(i%W!=0) constrain(now[i-1],q,.088f+.003f*(i/W),false);
                constrain(now[i-W],q,DROP,i<2*W);
                q.z=Math.max(q.z,.012f*(i/W)+(p.isCrouching()?.13f:0)*Math.min(1,(i/W)*.25f));
                q.y=Mth.clamp(q.y,0,p.isCrouching()?1.12f:1.35f);
            }
            // Limit accumulated stretch during a sprint or jump, from the pinned row down.
            for(int i=W;i<now.length;i++) {
                if(now[i-W].distance(now[i])>DROP*1.02f)
                    constrain(now[i-W],now[i],DROP*1.02f,true);
            }
        }

        private static void constrain(Vector3f a,Vector3f b,float distance,boolean pinned) {
            float d=a.distance(b);
            if(d<.0001f) return;
            float f=(1-distance/d)*(pinned?1:.5f);
            float x=(b.x-a.x)*f,y=(b.y-a.y)*f,z=(b.z-a.z)*f;
            b.sub(x,y,z);
            if(!pinned) a.add(x,y,z);
        }
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (!e.side.isClient() || e.phase!=TickEvent.Phase.END) return;
        Player p=e.player;
        var viewer=Minecraft.getInstance().player;
        if(viewer==null || viewer.distanceToSqr(p)>64*64 || !(p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof JediCloak)) {
            worn.remove(p);
            return;
        }
        worn.computeIfAbsent(p,Cloth::new).tick(p);
    }

    private record Frame(Vec3 neck, Vec3 across, Vec3 back, Vec3 up) {
        Vec3 at(double x,double y,double z) { return neck.add(across.scale(x)).add(up.scale(y)).add(back.scale(z)); }
    }

    private static final class Epic {
        static Frame frame(Player p,float f) {
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(p,
                    yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.class);
            if(patch==null || !patch.isEpicFightMode() || !patch.getArmature().hasJoint("Chest")) return null;
            var rig=patch.getArmature();
            var matrix=new yesman.epicfight.api.utils.math.OpenMatrix4f().rotateDeg(180,
                    yesman.epicfight.api.utils.math.Vec3f.Y_AXIS).mulBack(patch.getModelMatrix(f))
                    .mulBack(rig.getBoundTransformFor(patch.getClientAnimator().getPose(f),rig.searchJointByName("Chest")));
            Vec3 up=new Vec3(matrix.m10,matrix.m11,matrix.m12).normalize();
            return new Frame(new Vec3(matrix.m30,matrix.m31,matrix.m32).add(up.scale(.39)),
                    new Vec3(matrix.m00,matrix.m01,matrix.m02).normalize(),
                    new Vec3(matrix.m20,matrix.m21,matrix.m22).normalize(),up);
        }
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent e) {
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || worn.isEmpty()) return;
        var mc=Minecraft.getInstance();
        if(mc.level==null) return;
        float f=e.getPartialTick();
        var buffers=mc.renderBuffers().bufferSource();
        var matrix=e.getPoseStack().last().pose();
        for(var p:mc.level.players()) {
            var cloth=worn.get(p);
            if(cloth==null || p.isInvisible() || p.isSpectator() || p.isSleeping()
                    || p==mc.getCameraEntity() && !e.getCamera().isDetached()
                    || !(p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof JediCloak cloak)) continue;
            Vec3 origin=p.getPosition(f).subtract(e.getCamera().getPosition());
            Frame frame=Compat.epicFight()?Epic.frame(p,f):null;
            if(frame==null) {
                float yaw=Mth.rotLerp(f,p.yBodyRotO,p.yBodyRot)*Mth.DEG_TO_RAD;
                frame=new Frame(new Vec3(0,p.isCrouching()?1.24:1.49,0),new Vec3(-Mth.cos(yaw),0,-Mth.sin(yaw)),
                        new Vec3(Mth.sin(yaw),0,-Mth.cos(yaw)),new Vec3(0,1,0));
            }
            frame=new Frame(frame.neck.add(origin),frame.across,frame.back,frame.up);
            var type=RenderType.entityCutoutNoCull(ResourceLocation.fromNamespaceAndPath("pinnacleofpower","textures/entity/"+cloak.fabric+".png"));
            var out=buffers.getBuffer(type);
            int light=LevelRenderer.getLightColor(mc.level,p.blockPosition().above());
            for(int i=0;i<cloth.now.length;i++) {
                var a=cloth.old[i]; var b=cloth.now[i];
                float x=Mth.lerp(f,a.x,b.x),y=Mth.lerp(f,a.y,b.y),z=Mth.lerp(f,a.z,b.z);
                double fold=.017*Math.cos((i%W)*Math.PI);
                // Compress the drape along each seam before the hem reaches the floor.
                if(!p.isFallFlying() && !p.isSwimming() && frame.up.y>.35) {
                    double clearance=frame.at(x,0,.18+fold+z).y-origin.y-.09;
                    y*=Mth.clamp(clearance/(1.35*frame.up.y),.4,1);
                }
                Vec3 pos=frame.at(x,-y,.18+fold+z);
                if(!p.isFallFlying() && !p.isSwimming() && pos.y<origin.y+.055)
                    pos=new Vec3(pos.x,origin.y+.055,pos.z);
                cloth.surface[i]=pos;
                if(i<W || i%W==0) continue;
                var s=cloth.surface;
                quad(out,matrix,light,s[i-W-1],s[i-W],pos,s[i-1],(i%W-1)/8f,(i/W-1)/12f,i%W/8f,(i/W)/12f);
            }
            // Folded hood, shoulder mantle and narrow front lapels.
            quad(out,matrix,light,frame.at(-.34,.018,-.155),frame.at(.34,.018,-.155),
                    frame.at(.34,.018,.19),frame.at(-.34,.018,.19),0,.02f,1,.19f);
            quad(out,matrix,light,frame.at(-.25,.04,.19),frame.at(.25,.04,.19),
                    frame.at(.14,-.21,.285),frame.at(-.14,-.21,.285),0,.02f,1,.2f);
            for(int sign:new int[]{-1,1}) {
                quad(out,matrix,light,frame.at(sign*.245,.02,-.156),frame.at(sign*.12,.02,-.156),
                        frame.at(sign*.06,-.52,-.16),frame.at(sign*.205,-.52,-.16),.35f,0,0,.78f);
            }
            buffers.endBatch(type);
        }
    }

    private static void quad(VertexConsumer out,Matrix4f m,int light,Vec3 a,Vec3 b,Vec3 c,Vec3 d,float u,float v,float r,float t) {
        Vec3 n=d.subtract(a).cross(b.subtract(a)).normalize();
        vertex(out,m,light,a,u,v,n);vertex(out,m,light,b,r,v,n);
        vertex(out,m,light,c,r,t,n);vertex(out,m,light,d,u,t,n);
    }

    private static void vertex(VertexConsumer out,Matrix4f m,int light,Vec3 p,float u,float v,Vec3 n) {
        out.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(255,255,255,255).uv(u,v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal((float)n.x,(float)n.y,(float)n.z).endVertex();
    }
}
