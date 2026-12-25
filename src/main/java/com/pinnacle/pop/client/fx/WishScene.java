package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.client.SaberRenderer;
import com.pinnacle.pop.client.WishScreen;
import com.pinnacle.pop.client.compat.FirstPersonCompat;
import com.pinnacle.pop.item.JetpackItem;
import com.pinnacle.pop.wish.Prism;
import com.pinnacle.pop.wish.WishWire;
import com.pinnacle.pop.wish.Wishes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static java.lang.Math.*;

/** One world-space performance shared by everyone in the rotunda. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class WishScene {
    private static final ResourceLocation CORNER=ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"item/prism_corner");
    private static final ResourceLocation HARNESS=ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"item/prism_harness");
    private static final Map<UUID,WishWire.Wardrobe> worn=new HashMap<>();
    private static final Map<UUID,Integer> equipped=new HashMap<>();
    private static int clock;
    private static final Vec3 TIP=Vec3.atCenterOf(Wishes.TIP);
    private static final int[] STOPS={0,14,30,76,90,200};
    private static final int[] BAND={0xFF5BEAC7,0xFF6EB7EE,0xFFFFD677,0xFFEC8C5D,0xFFCA5367};
    private static final int ICE=0x5DEBFF, GOLD=0xFFC361;
    private static final double TAU=2*PI;
    private static WishScene show;
    private final WishWire.Reveal cue;
    private final Prism.Finish finish;
    private final ItemStack key=new ItemStack(Prism.HOLOCRON.get());
    private final Vec3 center,front,right,hand;
    private final float yaw,size;
    private int age;

    @Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Assets {
        @SubscribeEvent public static void extra(ModelEvent.RegisterAdditional e) {
            e.register(CORNER);
            e.register(HARNESS);
        }
        @SubscribeEvent public static void colors(RegisterColorHandlersEvent.Item e) {
            for (var k:Prism.Kind.values()) e.register((s,i)->Prism.Finish.of(s).tint(i),k.item());
        }
    }

    private WishScene(WishWire.Reveal packet) {
        cue=packet;
        // Account for transit once. Later world-time corrections must never rewind the burst.
        age=(int)Mth.clamp(Minecraft.getInstance().level.getGameTime()-packet.start(),0L,6L);
        finish=Prism.Finish.of(cue.reward());
        var delta=cue.origin().subtract(TIP).multiply(1,0,1);
        double distance=delta.length();
        front=distance>.01 ? delta.normalize() : new Vec3(0,0,1);
        right=new Vec3(front.z,0,-front.x);
        hand=cue.origin().add(0,1.32,0).subtract(front.scale(.83));
        center=hand.lerp(TIP,.61).add(0,.2+1.48*ease(distance,4,11),0);
        yaw=(float)atan2(front.x,front.z);
        size=(float)Mth.clamp(distance/12,.32,1.15);
    }

    public static void open(long ticket) { Minecraft.getInstance().setScreen(new WishScreen(ticket)); }
    public static void start(WishWire.Reveal packet) {
        if (Minecraft.getInstance().level!=null) show=new WishScene(packet);
    }
    @SubscribeEvent public static void advance(TickEvent.ClientTickEvent e) {
        if (e.phase!=TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        if (!mc.isPaused()) clock++;
        if (show!=null && (mc.level==null || !mc.level.dimension().location().equals(Coruscant.CITY)
                || !mc.isPaused() && ++show.age>=Wishes.END)) show=null;
    }
    public static void dress(WishWire.Wardrobe update) {
        var id=update.owner();
        var prev=worn.get(id);
        if (update.sabers().isEmpty()) equipped.remove(id);
        else if (prev==null || !ItemStack.matches(prev.sabers(),update.sabers())) equipped.put(id,clock);
        if (update.mask().isEmpty() && update.sabers().isEmpty() && update.droid().isEmpty()) worn.remove(id);
        else worn.put(id,update);
    }
    @SubscribeEvent public static void quit(ClientPlayerNetworkEvent.LoggingOut e) {
        show=null;
        worn.clear();
        equipped.clear();
    }

    private static float ease(double t,double from,double to) {
        float u=(float)Mth.clamp((t-from)/(to-from),0,1);
        return u*u*(3-2*u);
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent e) {
        boolean solid=e.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES;
        if (!solid && e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.player==null || show==null && worn.isEmpty()) return;
        var ps=e.getPoseStack();
        var cam=e.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        float f=e.getPartialTick();
        if (solid && !worn.isEmpty()) for (Player player:mc.level.players()) {
            var kit=worn.get(player.getUUID());
            if (kit==null || !player.isAlive() || player.isSpectator() || player.isInvisibleTo(mc.player)
                    || player.distanceToSqr(cam)>48*48 || player==e.getCamera().getEntity() && !e.getCamera().isDetached()) continue;
            probe(ps,buffers,player,kit.droid(),cam,f);
        }
        if (show==null) return;
        float t=show.age+f;
        if (cam.distanceToSqr(TIP)>64*64) return;
        if (solid) show.actors(ps,buffers,cam,t);
        else show.light(new GlowBatch(buffers,ps.last().pose(),cam),t);
    }

    private static void model(PoseStack ps,MultiBufferSource out,ItemStack item,ResourceLocation part,float scale) {
        if (scale<.001f) return;
        var mc=Minecraft.getInstance();
        var renderer=mc.getItemRenderer();
        var model=part==null ? renderer.getModel(item,mc.level,null,0) : mc.getModelManager().getModel(part);
        ps.pushPose();
        ps.scale(scale,scale,scale);
        renderer.render(item,ItemDisplayContext.NONE,false,ps,out,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,model);
        ps.popPose();
    }
    private static void at(PoseStack ps,Vec3 point,Vec3 cam,float yaw) {
        ps.pushPose();
        ps.translate(point.x-cam.x,point.y-cam.y,point.z-cam.z);
        ps.mulPose(Axis.YP.rotation(yaw));
    }

    private static WishWire.Wardrobe gear(LivingEntity entity) {
        if (!(entity instanceof Player p) || worn.isEmpty() || !p.isAlive() || p.isSpectator() || p.isInvisible()
                || FirstPersonCompat.shouldHideInFirstPerson(p)) return null;
        return worn.get(p.getUUID());
    }

    public static ItemStack mask(LivingEntity entity) {
        var gear=gear(entity);
        return gear==null ? ItemStack.EMPTY : gear.mask();
    }

    public static ItemStack sabers(LivingEntity entity) {
        var gear=gear(entity);
        if (gear==null || entity.isFallFlying() || entity.isSleeping()) return ItemStack.EMPTY;
        var chest=entity.getItemBySlot(EquipmentSlot.CHEST);
        return chest.getItem() instanceof JetpackItem || chest.is(Items.ELYTRA) ? ItemStack.EMPTY : gear.sabers();
    }

    /** Called inside the head joint, with the origin at the neck and forward along -Z. */
    public static void mask(PoseStack ps,MultiBufferSource out,ItemStack item,boolean helmet) {
        ps.pushPose();
        ps.translate(0,-.25,helmet ? -.38 : -.325);
        ps.mulPose(Axis.XP.rotationDegrees(180));
        model(ps,out,item,null,helmet ? .75f : .68f);
        ps.popPose();
    }

    /** Torso-local pose shared by the vanilla player and Epic Fight. */
    public static void harness(PoseStack ps,MultiBufferSource out,ItemStack item,LivingEntity entity,float f) {
        ps.pushPose();
        ps.translate(0,.14,entity.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? .37 : .43);
        ps.mulPose(Axis.ZP.rotationDegrees(180));
        float elapsed=clock-equipped.getOrDefault(entity.getUUID(),clock-20)+f;
        projectedPair(ps,out,item,1.87f,entity.tickCount+f,elapsed);
        ps.popPose();
    }

    // The emitter positions and angles match sabers() in tools/gen_prism.py.
    private static void projectedPair(PoseStack ps,MultiBufferSource out,ItemStack item,float scale,float t,float elapsed) {
        if (scale<.001f) return;
        ps.pushPose();
        ps.scale(scale,scale,scale);
        model(ps,out,item,HARNESS,1);
        var g=Prism.Finish.of(item).grade();
        for (int s=-1;s<=1;s+=2) {
            ps.pushPose();
            ps.translate(0,0,s*.62/16);
            ps.mulPose(Axis.ZP.rotationDegrees(-s*45));
            ps.translate(0,-2.48/16,0);
            float delay=s<0 ? 0 : 2;
            SaberRenderer.projection(ps,out,g.light,g.color,t,.77f*ease(elapsed,delay,delay+6));
            ps.popPose();
        }
        ps.popPose();
    }

    private static void probe(PoseStack ps,MultiBufferSource out,Player p,ItemStack item,Vec3 cam,float f) {
        if (item.isEmpty()) return;
        float t=p.tickCount+f;
        float body=-Mth.rotLerp(f,p.yBodyRotO,p.yBodyRot)*Mth.DEG_TO_RAD;
        double a=t*.046+Prism.Finish.of(item).pattern();
        // Patrol outside the shoulder line. The optic leads the hull into each sweep.
        double sweep=sin(a);
        double x=1.08+.09*cos(2*a);
        double z=.12+sweep*.53-p.walkAnimation.speed(f)*.4;
        var origin=p.getPosition(f).add(x*cos(body)+z*sin(body),p.getBbHeight()-.03+.105*sin(a*2.3),z*cos(body)-x*sin(body));
        at(ps,origin,cam,body+(float)(-.33+.64*cos(a+.37)));
        ps.mulPose(Axis.ZP.rotationDegrees((float)(5*sin(a+.2))));
        ps.mulPose(Axis.XP.rotationDegrees((float)(7+8*sin(a*1.6))));
        model(ps,out,item,null,.55f);
        ps.popPose();
    }

    private Vec3 focus(float t) {
        float gather=ease(t,0,26),returning=ease(t,122,Wishes.END);
        var pos=hand.lerp(center,gather).lerp(hand,returning);
        return pos.add(0,size*(.44*sin(PI*gather)+.08*sin(t*.16)-.22*ease(t,25,32)*(1-ease(t,32,39))),0);
    }

    private void actors(PoseStack ps,MultiBufferSource out,Vec3 cam,float t) {
        at(ps,focus(t),cam,yaw);
        if (t<Wishes.REVEAL) {
            float orbit=ease(t,31,56)*(1-ease(t,69,83));
            float spin=.024f*t+Mth.TWO_PI*ease(t,23,79);
            float scale=size*(.5f+1.3f*ease(t,0,24))*(1-ease(t,75,84));
            ps.mulPose(Axis.YP.rotation(spin));
            ps.mulPose(Axis.XP.rotation(.28f+.6f*orbit));
            if (t<31) model(ps,out,key,null,scale);
            else for (int i=0;i<8;i++) {
                ps.pushPose();
                ps.mulPose(Axis.YP.rotationDegrees(i*90+(i>=4?45*orbit:0)));
                if (i>=4) ps.mulPose(Axis.XP.rotationDegrees(180));
                ps.translate(size*orbit*1.22,size*orbit*.88,size*orbit*1.22);
                ps.mulPose(Axis.YP.rotation(orbit*2.3f));
                model(ps,out,key,CORNER,scale);
                ps.popPose();
            }
        } else {
            float open=ease(t,84,95);
            float zoom=open+.19f*(1-ease(t,95,103))*open;
            ps.mulPose(Axis.YP.rotation((open-1)*Mth.TWO_PI+.35f*Mth.sin((t-96)*.079f)));
            ps.mulPose(Axis.XP.rotationDegrees(14));
            float scale=size*2.65f*zoom*(1-ease(t,122,Wishes.END));
            if (cue.reward().is(Prism.Kind.SABERS.item())) projectedPair(ps,out,cue.reward(),scale,t,t-89);
            else model(ps,out,cue.reward(),null,scale);
        }
        ps.popPose();
    }

    private Vec3 radial(Vec3 at,double angle,double radius,double tilt) {
        return at.add(right.scale(cos(angle)*radius)).add(0,sin(angle)*radius*cos(tilt),0)
                .add(front.scale(sin(angle)*radius*sin(tilt)));
    }

    private void circle(GlowBatch batch,Vec3 at,double radius,double tilt,float alpha,int color) {
        if (alpha<.01f) return;
        var path=new ArrayList<Vec3>(81);
        for (int i=0;i<=80;i++) path.add(radial(at,i*TAU/80,radius,tilt));
        batch.arc(path,.024f*size,alpha,color);
    }

    /** Each feather grows from the outer seal, then folds back from the tips in reverse order. */
    private void crest(GlowBatch b,Vec3 at,float t,int hue) {
        for (int i=0;i<8;i++) {
            float spread=ease(t,82+i*1.15,95+i*1.15)*(1-ease(t,123-i,136-i));
            if (spread<=0) continue;
            double a=.76-i*.182;
            double lift=sin((t-i*1.8)*.16)*.12;
            for(int s:new int[]{-1,1}) {
                var base=radial(at,s>0?a:PI-a,2.08*size,0);
                var points=new ArrayList<Vec3>(18);
                for(int j=0;j<=16;j++) {
                    double u=j/16.*spread;
                    double reach=u*(3.5-i*.21);
                    double y=u*(.27-i*.14)+(1.75-.12*i)*u*u*u+lift*u;
                    points.add(base.add(right.scale(s*reach*size)).add(0,y*size,0)
                            .add(front.scale(-size*u*u*.88)));
                }
                b.arc(points,.062f*size,.93f*spread,i%3==0?GOLD:hue);
                var tip=points.get(16);
                var root=points.get(3).add(0,-.18*size,0);
                b.arc(List.of(root,points.get(9).add(0,-.17*size,0),tip),.025f*size,.87f*spread,hue);
            }
        }
    }

    private void light(GlowBatch b,float t) {
        Vec3 at=focus(t);
        float rise=ease(t,5,31), gather=ease(t,25,55)*(1-ease(t,69,84));
        float settle=ease(t,83,94)*(1-ease(t,120,138));
        float pulse=1-ease(abs(t-Wishes.REVEAL),0,10);
        int hue=t<80 ? ICE : finish.grade().color;
        float alpha=rise*(1-ease(t,124,144));
        double r=size*(1.18+1.14*gather+.85*settle-.97*pulse);
        b.begin(false);
        if (t>=82) crest(b,at,t,hue);
        // A helix winds down from the actual suspended tip and closes on the offering.
        for (int k=0;k<3;k++) {
            var path=new ArrayList<Vec3>(41);
            for (int i=0;i<=40;i++) {
                double u=i/40.;
                double a=t*.123+k*TAU/3+u*TAU;
                double radius=size*sin(PI*u)*(.34+.86*gather);
                path.add(TIP.lerp(at,u).add(radius*cos(a),0,radius*sin(a)));
            }
            b.arc(path,.045f*size,rise*(1-ease(t,74,85)),k==1?GOLD:ICE);
        }
        circle(b,at,r,0,alpha,hue);
        circle(b,at,r*1.09,0,alpha*.55f,GOLD);
        for(int s:new int[]{-1,1}) circle(b,at,r*1.22,s*(1.18+.32*sin(t*.095)),gather,s==1?ICE:GOLD);
        // Compass points rotate independently of the corner shells.
        for (int i=0;i<16;i++) {
            double a=TAU*i/16+t*.016+ease(t,55,82)*PI;
            Vec3 outer=radial(at,a,r*(i%4==0?1.29:1.17),0);
            b.arc(List.of(radial(at,a-.055,r*1.045,0),outer,radial(at,a+.055,r*1.045,0)),
                    .023f*size,alpha,i%4==0?GOLD:hue);
        }
        if (t>80 && t<107) {
            float burst=ease(t,80,105);
            circle(b,at,size*(.2+6*burst),.65,1-burst,hue);
            for (int i=0;i<36;i++) {
                double a=i*TAU/36, distance=size*(2.9+sin(i*71)*1.1)*burst;
                b.arc(List.of(radial(at,a,distance*burst,0),radial(at,a,distance,0)),
                        size*.042f,1-burst,i%3==0?GOLD:hue);
            }
        }
        b.end();
        b.begin(true);
        b.halo(at,size*(1.9f+gather+2*pulse),hue,.67f*alpha);
        b.halo(at,size*.45f,size*9,hue,.72f*(pulse+gather));
        b.halo(at,size*1.65f,size*8,hue,.4f*(pulse+gather));
        b.halo(at,size*5*pulse,size*.27f,0xFFFFF9,pulse);
        b.halo(at,size*.38f,size*5*pulse,hue,pulse);
        b.halo(TIP,1.7f,ICE,rise*(1-ease(t,76,90)));
        for (int i=0;i<108;i++) {
            double u=Mth.frac(i*.618+t*.009), a=i*2.4+t*.044;
            var pos=radial(at,a,r*(.68+1.2*u),sin(i*42)*.9);
            float glow=(float)(sin(u*PI)*alpha);
            float d=size*(i%7==0?.16f:.07f);
            b.halo(pos,d,i%3==0?GOLD:hue,glow);
            if (i%7==0) b.halo(pos,d*.25f,d*1.6f,0xFFFFFF,glow);
        }
        b.end();
    }

    @SubscribeEvent public static void banner(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if (show==null || mc.player==null || mc.options.hideGui || mc.screen!=null
                || !show.cue.owner().equals(mc.player.getUUID())) return;
        float t=show.age+mc.getFrameTime();
        if (t<88 || t>=Wishes.END) return;
        var f=show.finish;
        var g=event.getGuiGraphics();
        int x=g.guiWidth()/2, y=g.guiHeight()-108+(int)(18*(1-ease(t,88,96)+ease(t,136,146)));
        int accent=0xFF000000|f.grade().color;
        g.fillGradient(x-117,y,x+117,y+39,0xEC0A0F1F,0xE61A2336);
        g.fill(x-117,y,x+117,y+1,accent);
        g.drawCenteredString(mc.font,f.grade().title+"   /   "+show.cue.reward().getHoverName().getString(),x,y+5,accent);
        g.drawCenteredString(mc.font,f.condition()+"    "+f.number()+"    #"+f.stamp(),x,y+17,0xFFFFF2D7);
        for(int i=0;i<5;i++) {
            g.fill(x-100+STOPS[i],y+30,x-101+STOPS[i+1],y+32,BAND[i]);
        }
        int marker=x-100+Math.round(200*f.wear());
        g.fill(marker-1,y+28,marker+1,y+35,0xFFFFFFFF);
    }
}
