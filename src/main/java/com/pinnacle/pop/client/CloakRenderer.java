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
                now[i]=new Vector3f((i%W-4)*(.078f+row*.00175f),row*DROP,row*.015f);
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
                float vx=(q.x-prev.x)*.8f+(u*(.312f+.084f*t)-q.x)*.24f+t*(side*.16f+turn+.006f*breeze);
                float vy=(q.y-prev.y)*.8f+.026f+lift*.036f;
                float vz=(q.z-prev.z)*.76f+.002f+forward*.054f+Math.abs(lift)*.032f+.003f*t*breeze+turn*u*.32f;
                prev.set(q);
                q.add(vx,vy,vz);
            }
            // Alternate length constraints with transverse seams. Top row stays pinned.
            for(int pass=0;pass<5;pass++) for(int i=W;i<now.length;i++) {
                var q=now[i];
                if(i%W!=0) constrain(now[i-1],q,.079f+.00175f*(i/W),false);
                constrain(now[i-W],q,DROP,i<2*W);
                q.z=Math.max(q.z,.012f*(i/W)+(p.isCrouching()?.13f:0)*Math.min(1,(i/W)*.25f));
                q.y=Mth.clamp(q.y,(i/W)*DROP*.46f,p.isCrouching()?1.12f:1.35f);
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
        if(viewer==null || viewer.distanceToSqr(p)>64*64 || RobeScreen.style(p)==null) {
            worn.remove(p);
            return;
        }
        worn.computeIfAbsent(p,Cloth::new).tick(p);
    }

    private record Frame(Vec3 neck, Vec3 across, Vec3 back, Vec3 up) {
        Vec3 at(double x,double y,double z) { return neck.add(across.scale(x)).add(up.scale(y)).add(back.scale(z)); }
    }

    private record Body(Frame chest, Frame head, Frame waist, Frame[] arms, Frame[] cuffs, Frame[] legs, Frame[] shins, Frame grip) {}

    private static final class Epic {
        static Body body(Player p,float f,Vec3 origin) {
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(p,
                    yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.class);
            if(patch==null || !patch.isEpicFightMode()) return null;
            var rig=patch.getArmature();
            var pose=patch.getClientAnimator().getPose(f);
            var root=new yesman.epicfight.api.utils.math.OpenMatrix4f().rotateDeg(180,
                    yesman.epicfight.api.utils.math.Vec3f.Y_AXIS).mulBack(patch.getModelMatrix(f));
            java.util.function.Function<String,Frame> joint=name->{
                if(!rig.hasJoint(name)) return null;
                var m=new yesman.epicfight.api.utils.math.OpenMatrix4f(root)
                        .mulBack(rig.getBoundTransformFor(pose,rig.searchJointByName(name)));
                return new Frame(origin.add(m.m30,m.m31,m.m32),
                        new Vec3(m.m00,m.m01,m.m02).normalize(),
                        new Vec3(m.m20,m.m21,m.m22).normalize(),
                        new Vec3(m.m10,m.m11,m.m12).normalize());
            };
            Frame chest=joint.apply("Chest"),head=joint.apply("Head"),hip=joint.apply("Root");
            if(chest==null || head==null || hip==null) return null;
            var draw=SaberDraw.pose(p,f);
            var grip=draw==null?null:joint.apply(draw.side()>0?"Tool_R":"Tool_L");
            return new Body(new Frame(head.neck,chest.across,chest.back,chest.up),head,hip,
                    new Frame[]{joint.apply("Arm_L"),joint.apply("Arm_R")},
                    new Frame[]{joint.apply("Hand_L"),joint.apply("Hand_R")},
                    new Frame[]{joint.apply("Thigh_L"),joint.apply("Thigh_R")},
                    new Frame[]{joint.apply("Leg_L"),joint.apply("Leg_R")},grip);
        }
    }

    private static Body vanilla(Player p,float f,Vec3 origin) {
        float yaw=Mth.rotLerp(f,p.yBodyRotO,p.yBodyRot)*Mth.DEG_TO_RAD;
        Vec3 up=new Vec3(0,1,0),x=new Vec3(-Mth.cos(yaw),0,-Mth.sin(yaw)),z=new Vec3(Mth.sin(yaw),0,-Mth.cos(yaw));
        Frame chest=new Frame(origin.add(0,p.isCrouching()?1.24:1.49,0),x,z,up);
        Frame waist=new Frame(chest.at(0,-.73,p.isCrouching()?.19:0),x,z,up);
        float h=Mth.rotLerp(f,p.yHeadRotO,p.yHeadRot)*Mth.DEG_TO_RAD;
        Vec3 hx=new Vec3(-Mth.cos(h),0,-Mth.sin(h)),hz=p.getViewVector(f).reverse();
        Frame head=new Frame(chest.neck,hx,hz,hz.cross(hx).normalize());
        Frame[] arms=new Frame[2],legs=new Frame[2],cuffs=new Frame[2];
        for(int i=0;i<2;i++) {
            int sign=i*2-1;
            float stride=sign*Mth.cos(p.walkAnimation.position(f)*.6662f)*p.walkAnimation.speed(f);
            Vec3 down=up.scale(-Mth.cos(stride)).add(z.scale(Mth.sin(stride)));
            var draw=SaberDraw.pose(p,f);
            if(draw!=null && (draw.side()==sign || draw.pass()>0)) {
                double a=draw.pitch(),b=draw.roll();
                down=down.lerp(up.scale(-Math.cos(a)*Math.cos(b)).add(z.scale(Math.sin(a)))
                        .add(x.scale(sign*Math.sin(b)*Math.cos(a))),draw.weight()*(draw.side()==sign?1:draw.pass())).normalize();
            }
            arms[i]=new Frame(chest.at(sign*.375,-.12,0),x,down.cross(x),down);
            cuffs[i]=new Frame(arms[i].at(0,.3,0),x,down.cross(x),down);
            down=up.scale(-Mth.cos(stride)).subtract(z.scale(Mth.sin(stride)));
            legs[i]=new Frame(waist.at(sign*.125,0,0),x,down.cross(x),down);
        }
        return new Body(chest,head,waist,arms,cuffs,legs,null,null);
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent e) {
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc=Minecraft.getInstance();
        if(mc.level==null) return;
        float f=e.getPartialTick();
        var buffers=mc.renderBuffers().bufferSource();
        var view=e.getPoseStack().last().pose();
        for(var p:mc.level.players()) {
            var cloth=worn.get(p);
            var style=RobeScreen.style(p);
            if(p.getVehicle() instanceof com.pinnacle.pop.entity.Starship ship && (ship.isFalcon() || ship.isShuttle())) continue;
            if(mc.player==null || mc.player.distanceToSqr(p)>64*64 || p.isInvisible() || p.isSpectator() || p.isSleeping()
                    || p==mc.getCameraEntity() && !e.getCamera().isDetached()
                    || com.pinnacle.pop.client.fx.VoxelSwarms.isPlayerHidden(p.getId())) continue;
            var belt=RobeScreen.belt(p);
            var draw=SaberDraw.replacesHand(p)?SaberDraw.pose(p,f):null;
            if(draw!=null) belt=SaberDraw.visibleBelt(p,belt);
            if((cloth==null || style==null) && belt.empty() && draw==null) continue;
            Vec3 origin=p.getPosition(f).subtract(e.getCamera().getPosition());
            var matrix=WallFlip.robeMatrix(p,f,origin,view);
            Body body=Compat.epicFight()?Epic.body(p,f,origin):null;
            if(body==null) body=vanilla(p,f,origin);
            if((!belt.empty() || draw!=null) && !p.isSwimming() && !p.isFallFlying()) {
                int light=LevelRenderer.getLightColor(mc.level,p.blockPosition().above());
                int side=SaberDraw.dominant(p);
                boolean bulky=!p.getItemBySlot(EquipmentSlot.LEGS).isEmpty() || !p.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
                double radius=(style!=null && style.cut()!=2?.345:.295)+(bulky?.045:0);
                if(draw!=null) hang(matrix,body,p,f,draw.side(),radius,draw.hilt(),light,draw);
                if(belt.first()!=null && (draw==null || draw.second()))
                    hang(matrix,body,p,f,side,radius,belt.first(),light,null);
                if(belt.second()!=null && (draw==null || !draw.second()))
                    hang(matrix,body,p,f,-side,radius,belt.second(),light,null);
                buffers.endBatch(SaberRenderer.Layers.HILT);
            }
            if(cloth==null || style==null) continue;
            var frame=body.chest;
            boolean armor=!p.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
            var type=RenderType.entityCutoutNoCull(ResourceLocation.fromNamespaceAndPath("pinnacleofpower",
                    "textures/entity/robe_"+style.dye()+"_"+style.motif()+".png"));
            var out=buffers.getBuffer(type);
            int light=LevelRenderer.getLightColor(mc.level,p.blockPosition().above());
            for(int i=0;i<cloth.now.length;i++) {
                var a=cloth.old[i]; var b=cloth.now[i];
                float x=Mth.lerp(f,a.x,b.x),y=Mth.lerp(f,a.y,b.y),z=Mth.lerp(f,a.z,b.z);
                float length=style.hem()==0?1:style.hem()==1?.79f:.63f;
                y*=length; z*=length;
                double fold=(armor?.075:.018)+.011*Math.cos((i%W)*Math.PI+.32*Math.sin((p.tickCount+f)*.13-y*4));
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
            new Tailor(out,matrix,light).sew(body,style,!p.getItemBySlot(EquipmentSlot.HEAD).isEmpty(),armor);
            buffers.endBatch(type);
        }
    }

    private static void hang(Matrix4f view,Body body,Player player,float partial,int side,double radius,
                             com.pinnacle.pop.item.SaberBelt.Hilt hilt,int light,SaberDraw.Pose draw) {
        var ps=new com.mojang.blaze3d.vertex.PoseStack();
        var waist=body.waist;
        var anchor=waist.at(side*radius,.08,-.115);
        float lift=draw==null?0:draw.lift();
        if(lift>0) {
            // The tool socket is at the pommel. Match SaberSockets' palm pivot.
            Vec3 palm=body.grip==null?waist.at(draw.x(),draw.y(),draw.z()):body.grip.at(0,0,-.13);
            anchor=anchor.lerp(palm,SaberDraw.ease(lift*4));
        }
        var x=waist.across;
        var y=waist.up;
        var z=x.cross(y).normalize();
        var basis=new Matrix4f((float)x.x,(float)x.y,(float)x.z,0,
                (float)y.x,(float)y.y,(float)y.z,0,(float)z.x,(float)z.y,(float)z.z,0,
                (float)anchor.x,(float)anchor.y,(float)anchor.z,1);
        ps.last().pose().set(view).mul(basis);
        ps.last().normal().set(ps.last().pose());
        float swing=Mth.sin(player.walkAnimation.position(partial)*.6662f)*player.walkAnimation.speed(partial);
        ps.mulPose(com.mojang.math.Axis.XP.rotation(Mth.lerp(lift,-.27f+side*.16f*swing,-.39f)));
        ps.mulPose(com.mojang.math.Axis.ZP.rotation(side*.09f));
        boolean staff=hilt.design()==com.pinnacle.pop.registry.Sabers.Design.VESPER;
        float size=Mth.lerp(lift,staff?.68f:.84f,1);
        ps.scale(size,size,size);
        ps.translate(0,-.13*lift+(1-lift)*(staff?-.36:hilt.design()==com.pinnacle.pop.registry.Sabers.Design.CINDERWAKE?-.25:-.18),0);
        float blade=draw==null?0:draw.blade();
        SaberRenderer.renderSaber(ps,Minecraft.getInstance().renderBuffers().bufferSource(),hilt.design(),hilt.style(),
                player.tickCount+partial,1,blade,0,hilt.meridian(),light);
        if(blade>0) {
            var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
            buffers.endBatch(SaberRenderer.Layers.SOLID);
            buffers.endBatch(SaberRenderer.Layers.GLOW);
        }
    }

    private record Tailor(VertexConsumer out, Matrix4f m, int light) {
        void panel(Vec3 a,Vec3 b,Vec3 c,Vec3 d,float u,float v,float r,float t) {
            quad(out,m,light,a,b,c,d,u,v,r,t);
        }

        // Flared square sleeves, tunic and waist bindings. Local Y follows the animated bone.
        void wrap(Frame f,double start,double end,double w,double depth,double flare,float v,float t) {
            if(f==null) return;
            for(int side=0;side<4;side++) {
                int i=side<2?1:-1,j=(side==0||side==3)?1:-1;
                panel(f.at(i*w,start,j*depth),f.at(j*w,start,-i*depth),
                        f.at(j*w*flare,end,-i*depth*flare),f.at(i*w*flare,end,j*depth*flare),
                        .105f,v,.225f,t);
            }
            panel(f.at(-w,start,-depth),f.at(w,start,-depth),f.at(w,start,depth),f.at(-w,start,depth),.12f,.1f,.36f,.2f);
        }

        void hood(Frame h,double w) {
            double top=2*w+.008,front=-w-.042;
            // Open face with a projecting brow, lined side panels and a tapered nape.
            panel(h.at(-w,top,front),h.at(w,top,front),h.at(w,top,w),h.at(-w,top,w),.12f,.1f,.36f,.78f);
            panel(h.at(-w,top,w),h.at(w,top,w),h.at(w+.035,-.08,w+.07),h.at(-w-.035,-.08,w+.07),.13f,.08f,.235f,.91f);
            panel(h.at(-w,top,front),h.at(w,top,front),h.at(w,top-.081,front),h.at(-w,top-.081,front),.12f,.9f,.34f,1);
            for(int s:new int[]{-1,1}) {
                Vec3 brow=h.at(s*w,top,front),chin=h.at(s*(w+.035),-.08,-w+.055);
                panel(brow,h.at(s*w,top,w),h.at(s*(w+.035),-.08,w+.07),chin,0,.04f,.23f,.96f);
                panel(brow,h.at(s*(w-.072),top-.076,front),h.at(s*(w-.055),-.065,-w-.036),chin,0,.06f,.14f,.9f);
            }
        }

        void sew(Body body,JediCloak.Style style,boolean helmet,boolean armor) {
            var f=body.chest;
            var belt=body.waist;
            double width=armor?.321:.27, depth=armor?.195:.145;
            if(style.hood()) hood(body.head,helmet?.329:.273);
            else {
                panel(f.at(-.265,.065,depth+.055),f.at(.265,.065,depth+.055),
                        f.at(.14,-.23,depth+.18),f.at(-.14,-.23,depth+.18),0,.02f,1,.2f);
                for(int s:new int[]{-1,1})
                    panel(f.at(s*.265,.065,depth+.055),f.at(s*.14,-.23,depth+.18),
                            f.at(s*.14,-.23,depth),f.at(s*.265,0,0),.1f,.1f,.29f,.4f);
            }
            if(style.cut()!=2) {
                wrap(f,.026,-.53,width,depth,.99,.05f,.64f);
                // Side gussets close the gap between independently twisting chest and hips.
                for(int s:new int[]{-1,1}) {
                    panel(f.at(s*(width+.006),-.15,-depth),f.at(s*(width+.006),-.15,depth),
                            belt.at(s*(width+.02),.13,depth),belt.at(s*(width+.02),.13,-depth),
                            .12f,.22f,.23f,.82f);
                }
                wrap(belt,.36,-.08,width,depth,1.04,.35f,.83f);
                wrap(belt,.17,.045,width+.023,depth+.03,1,.9f,1);
                double front=-depth-.035;
                panel(belt.at(-.072,.18,front),belt.at(.072,.18,front),
                        belt.at(.072,.04,front),belt.at(-.072,.04,front),.36f,.19f,.66f,.5f);
            }
            for(int i=0;i<2;i++) {
                int s=i*2-1;
                // Continuous lapels bridge the animated chest and the pelvis.
                panel(f.at(s*width,.023,depth+.025),f.at(s*.085,.023,depth+.025),
                        f.at(s*.085,.023,-depth-.02),f.at(s*width,.023,-depth-.02),.33f,.05f,0,.28f);
                panel(f.at(s*.085,.023,-depth-.02),f.at(s*width,.023,-depth-.02),
                        belt.at(s*(width+.022),.1,-depth-.032),belt.at(s*.04,.1,-depth-.032),0,.02f,.32f,.87f);
                if(style.cut()==2) continue;
                if(style.cut()==0) {
                    double a=armor?.191:.14;
                    wrap(body.arms[i],-.146,.381,a,a,.98,.12f,.68f);
                    wrap(body.cuffs[i],-.102,.24,a,a,.98,.59f,1);
                }
                Frame leg=body.legs[i];
                if(leg==null) continue;
                // Carry each skirt panel over the knee instead of projecting along the thigh.
                Frame shin=body.shins==null?null:body.shins[i];
                double len=style.hem()==2?.205:.372;
                boolean longHem=style.hem()==0;
                // Matching under-robe stays against the leg when a lunge opens the split panels.
                wrap(leg,-.03,len,.141,.146,1.025,.45f,.82f);
                if(longHem && shin!=null) wrap(shin,-.045,.213,.144,.148,1.04,.62f,.88f);
                Vec3 knee=leg.at(0,len,0);
                Vec3 front=leg.back.scale(.172);
                if(shin!=null) front=front.lerp(shin.back.scale(.172),.45);
                Vec3 outer=knee.add(front).add(belt.across.scale(s*.176));
                Vec3 inner=knee.add(front).add(belt.across.scale(-s*.085));
                Vec3 rear=outer.subtract(front.scale(1.95));
                float mid=longHem?.73f:1;
                panel(belt.at(s*.028,.062,-depth-.036),belt.at(s*(width+.03),.062,-depth-.036),
                        outer,inner,0,.38f,.235f,mid);
                panel(belt.at(s*(width+.03),.062,-depth-.036),belt.at(s*(width+.03),.062,depth+.02),
                        rear,outer,.11f,.38f,.235f,mid);
                if(longHem) {
                    Vec3 drift=(shin==null?leg:shin).up.scale(.242);
                    Vec3 tip=outer.add(drift).add(belt.across.scale(s*.014));
                    panel(inner,outer,tip,inner.add(drift),0,mid,.235f,1);
                    panel(outer,rear,rear.add(drift),tip,.11f,mid,.235f,1);
                }
            }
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
