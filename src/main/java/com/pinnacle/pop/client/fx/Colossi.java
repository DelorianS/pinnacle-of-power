package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.planet.PlanetProfile;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.planet.WildSky;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** Giant wildlife as scenery: beldons off Cloud City, aiwhas round the Kamino platforms, a krayt in the dunes.
 * Nothing here can be hit, ridden or hurt, and no terrain changes. {@link WildSky} decides where and when. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class Colossi {
    private static final SoundEvent SONG=PlanetProfile.sound("beldon_song"), CALL=PlanetProfile.sound("aiwha_call"),
            SPLASH=PlanetProfile.sound("aiwha_splash"), ROAR=PlanetProfile.sound("krayt_roar"),
            BURROW=PlanetProfile.sound("krayt_burrow"), BURST=PlanetProfile.sound("sand_burst");
    private static final RenderType DUNE=sand(PinnacleOfPower.MODID,"dune_sand"), SAND=sand("minecraft","sand");
    private static final int DUST=0xF2D9AC, SPRAY=0xEAF6FC;
    private static final Loft mound=new Loft();

    private static RenderType sand(String mod,String name) {
        return RenderType.entityCutoutNoCull(ResourceLocation.fromNamespaceAndPath(mod,"textures/block/"+name+".png"));
    }

    /** Ground sampled once along the whole route when the hunt is picked up. */
    private static final int BEHIND=84, AHEAD=120;
    record Swim(WildSky.Hunt hunt,Vec3 breach,float yaw,float[] ground,RenderType skin) {
        double y(double d) {
            double at=Mth.clamp(d+BEHIND,0,ground.length-1.001);
            int i=(int)at;
            return Mth.lerp(at-i,ground[i],ground[i+1]);
        }
        Vec3 at(double d,double side) {
            return new Vec3(breach.x+hunt.dx()*d-hunt.dz()*side,y(d),breach.z+hunt.dz()*d+hunt.dx()*side);
        }
    }

    private static ClientLevel observed;
    static Swim swim;
    private static long refused=Long.MIN_VALUE;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        var mc=Minecraft.getInstance();
        if (e.phase!=TickEvent.Phase.END || mc.isPaused()) return;
        if (observed!=mc.level) {
            observed=mc.level;
            swim=null;
            refused=Long.MIN_VALUE;
        }
        var world=PlanetProfile.of(mc.level);
        if (world==null || mc.player==null) return;
        var level=mc.level;
        var eye=mc.gameRenderer.getMainCamera().getPosition();
        long now=level.getGameTime();
        switch (world) {
            case BESPIN -> song(level,eye,now);
            case KAMINO -> pod(level,eye,now);
            case TATOOINE -> hunt(level,eye,now);
            default -> {}
        }
    }

    /** Under a roof the giants are heard through the walls. */
    private static float open(ClientLevel level,Vec3 eye) {
        return .35f+.65f*Mth.clamp(level.getBrightness(LightLayer.SKY,BlockPos.containing(eye))/12f,0,1);
    }

    private static void song(ClientLevel level,Vec3 eye,long now) {
        if (now%430!=0) return;
        for (int herd=0;herd<WildSky.HERDS;herd++) {
            // The bull calls and a calf answers.
            int slot=WildSky.roll(now/430,herd,2)<.6f ? 0 : 3;
            var singer=WildSky.beldon(herd,slot,now).at();
            if (singer.distanceToSqr(eye)>200*200) continue;
            level.playLocalSound(singer.x,singer.y,singer.z,SONG,SoundSource.AMBIENT,14*open(level,eye),
                    slot==0 ? .82f : 1.35f,true);
        }
    }

    private static void pod(ClientLevel level,Vec3 eye,long now) {
        for (int slot=0;slot<WildSky.POD;slot++) {
            double age=WildSky.podAge(now,slot);
            if (age<0) continue;
            var p=WildSky.aiwha(now,slot);
            if (p.distanceToSqr(eye)>190*190) continue;
            double before=WildSky.aiwha(now-1,slot).y;
            if ((before<WildSky.SEA)!=(p.y<WildSky.SEA))
                level.playLocalSound(p.x,p.y,p.z,SPLASH,SoundSource.AMBIENT,11*open(level,eye),.86f+.1f*slot,true);
            if (age==74+slot*61 || slot==0 && age==262)
                level.playLocalSound(p.x,p.y,p.z,CALL,SoundSource.AMBIENT,12*open(level,eye),.88f+.13f*slot,true);
        }
    }

    // ---------------------------------------------------------------- krayt

    private static void hunt(ClientLevel level,Vec3 eye,long now) {
        if (swim!=null) {
            long age=now-swim.hunt.start();
            if (age>WildSky.BREACH+WildSky.SETTLE || age<-WildSky.WAKE || swim.breach.distanceToSqr(eye)>260*260) {
                swim=null;
                return;
            }
            var p=swim.breach;
            float loud=open(level,eye);
            if (age==-WildSky.WAKE+2) {
                var from=swim.at(-40,0);
                level.playLocalSound(from.x,from.y,from.z,BURROW,SoundSource.AMBIENT,9*loud,1,false);
            }
            if (age==0) {
                level.playLocalSound(p.x,p.y,p.z,BURST,SoundSource.AMBIENT,10*loud,1,true);
                quake(p,eye,.5f,30);
            }
            if (age==20) level.playLocalSound(p.x,p.y+16,p.z,ROAR,SoundSource.AMBIENT,13*loud,1,true);
            if (age==(int)WildSky.DIVE) {
                var exit=swim.at(WildSky.SPAN,0);
                level.playLocalSound(exit.x,exit.y,exit.z,BURST,SoundSource.AMBIENT,10*loud,.8f,true);
                quake(exit,eye,.6f,36);
            }
            return;
        }
        if (now%10!=0 || PlanetAtmosphere.front(level,PlanetProfile.TATOOINE)>.5f) return;
        int cx=WildSky.cell(eye.x), cz=WildSky.cell(eye.z);
        for (int i=cx-1;i<=cx+1;i++) for (int j=cz-1;j<=cz+1;j++) {
            var hunt=WildSky.krayt(i,j,now);
            // Join at the start of the wake, never halfway through a leap.
            if (hunt==null || now>hunt.start()-WildSky.WAKE+20 || hunt.start()*31+i*7L+j==refused) continue;
            // Close enough to feel, never close enough to pass through the camera.
            double along=(eye.x-hunt.x())*hunt.dx()+(eye.z-hunt.z())*hunt.dz(), k=Mth.clamp(along,-8,WildSky.SPAN+8);
            double gap=Math.hypot(hunt.x()+hunt.dx()*k-eye.x,hunt.z()+hunt.dz()*k-eye.z);
            if (gap<18 || gap>130) continue;
            swim=scout(level,hunt);
            if (swim!=null) return;
            refused=hunt.start()*31+i*7L+j;
        }
    }

    private static void quake(Vec3 at,Vec3 eye,float power,int ticks) {
        float felt=power*Mth.clamp(1-(float)at.distanceTo(eye)/170,0,1);
        if (felt>.02f) PowerFx.shake(eye,felt,ticks,0);
    }

    /** Only loose, fairly level sand well away from settlements will do. */
    static Swim scout(ClientLevel level,WildSky.Hunt hunt) {
        var ground=new float[BEHIND+AHEAD+1];
        var pos=new BlockPos.MutableBlockPos();
        float last=Float.NaN;
        Block loose=null;
        for (int i=0;i<ground.length;i++) {
            int d=i-BEHIND, x=Mth.floor(hunt.x()+hunt.dx()*d), z=Mth.floor(hunt.z()+hunt.dz()*d);
            boolean arch=d>=-6 && d<=WildSky.SPAN+6;
            int y=ClientGround.height(level,x,z);
            pos.set(x,y-1,z);
            // Clients answer yes to hasChunkAt even for chunks they never received.
            if (y<=level.getMinBuildHeight()) {
                if (arch || Float.isNaN(last)) return null;
                ground[i]=last;
                continue;
            }
            if (arch && (i%4==0) && (TatooineTowns.reserved(pos,24) || TatooineTowns.airfield(pos,24))) return null;
            var s=level.getBlockState(pos);
            if (arch && !s.is(BlockTags.SAND) && s.getSoundType()!=SoundType.SAND) return null;
            if (d==0) loose=s.getBlock();
            last=ground[i]=y;
        }
        double base=ground[BEHIND];
        for (int d=-4;d<=WildSky.SPAN+4;d++) if (Math.abs(ground[BEHIND+d]-base)>6) return null;
        // Even out single-block steps so the wake glides.
        var even=new float[ground.length];
        for (int i=0;i<even.length;i++) {
            float sum=0;
            for (int k=-3;k<=3;k++) sum+=ground[Mth.clamp(i+k,0,ground.length-1)];
            even[i]=sum/7;
        }
        double low=Math.min(base,ground[BEHIND+(int)WildSky.SPAN]);
        return new Swim(hunt,new Vec3(hunt.x(),low,hunt.z()),(float)-Math.atan2(hunt.dz(),hunt.dx()),even,
                loose==Blocks.SAND ? SAND : DUNE);
    }

    // ---------------------------------------------------------------- drawing

    private static boolean blind(Camera camera) {
        return camera.getEntity() instanceof LivingEntity e && (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS));
    }

    /** Ahead of the Bespin cloud decks, so vapour veils whatever hangs below them. */
    @SubscribeEvent(priority=EventPriority.HIGH) public static void draw(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc=Minecraft.getInstance();
        var world=PlanetProfile.of(mc.level);
        if (world==null || blind(e.getCamera())) return;
        double time=mc.level.getGameTime()+(double)e.getPartialTick();
        switch (world) {
            case BESPIN -> herds(e,mc,time);
            case KAMINO -> pods(e,mc,time);
            case TATOOINE -> { if (swim!=null) dragon(e,mc,time-swim.hunt.start()); }
            default -> {}
        }
    }

    private static void herds(RenderLevelStageEvent e,Minecraft mc,double time) {
        var eye=e.getCamera().getPosition();
        var pose=e.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        int range=Math.min(300,mc.options.getEffectiveRenderDistance()*16+16);
        boolean any=false;
        for (int herd=0;herd<WildSky.HERDS;herd++) for (int slot=0;slot<WildSky.HERD;slot++) {
            var beast=WildSky.beldon(herd,slot,time);
            var p=beast.at();
            if (p.distanceToSqr(eye)>range*range) continue;
            double w=20*beast.scale();
            if (!e.getFrustum().isVisible(new AABB(p.x-w,p.y-48*beast.scale(),p.z-w,p.x+w,p.y+16*beast.scale(),p.z+w))) continue;
            pose.pushPose();
            pose.translate(p.x-eye.x,p.y-eye.y,p.z-eye.z);
            pose.mulPose(Axis.YP.rotation(beast.yaw()));
            pose.mulPose(Axis.XP.rotation(.05f*Mth.sin((float)(time*.013%Mth.TWO_PI)+beast.phase())));
            pose.scale(beast.scale(),beast.scale(),beast.scale());
            Beasts.beldon(pose,buffers,beast,time);
            pose.popPose();
            any=true;
        }
        if (any) Beasts.flush(buffers);
    }

    private static void pods(RenderLevelStageEvent e,Minecraft mc,double time) {
        var eye=e.getCamera().getPosition();
        var pose=e.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        boolean any=false;
        for (int slot=0;slot<WildSky.POD;slot++) {
            if (WildSky.podAge(time,slot)<0) continue;
            var p=WildSky.aiwha(time,slot);
            if (p.distanceToSqr(eye)>190*190 || !e.getFrustum().isVisible(AABB.ofSize(p,24,18,24))) continue;
            var ahead=WildSky.aiwha(time+2,slot).subtract(WildSky.aiwha(time-2,slot));
            float climb=(float)Math.atan2(ahead.y,ahead.horizontalDistance());
            // Leans into the turn around the station.
            float turn=(float)Math.signum(ahead.x*-p.z+ahead.z*p.x);
            pose.pushPose();
            pose.translate(p.x-eye.x,p.y-eye.y,p.z-eye.z);
            pose.mulPose(Axis.YP.rotation((float)Math.atan2(ahead.x,ahead.z)));
            pose.mulPose(Axis.XP.rotation(-climb));
            pose.mulPose(Axis.ZP.rotation(turn*(.17f+.09f*Mth.sin((float)(time*.02%Mth.TWO_PI)+slot))));
            float size=slot==0 ? 1.25f : slot==1 ? .95f : .72f;
            pose.scale(size,size,size);
            Beasts.aiwha(pose,buffers,time,slot*1.9f,Mth.clamp(climb*1.6f+.35f,0,1));
            pose.popPose();
            any=true;
        }
        if (any) Beasts.flush(buffers);
    }

    /** Spray writes no depth, so the sea would be painted over it in the usual pass. Wait for the water and the surf. */
    @SubscribeEvent(priority=EventPriority.LOW) public static void spray(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc=Minecraft.getInstance();
        if (PlanetProfile.of(mc.level)!=PlanetProfile.KAMINO || blind(e.getCamera()) || e.getCamera().getFluidInCamera()!=FogType.NONE
                || mc.options.particles().get()==ParticleStatus.MINIMAL) return;
        double time=mc.level.getGameTime()+(double)e.getPartialTick();
        var eye=e.getCamera().getPosition();
        var pose=e.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        float day=mc.level.getSkyDarken(e.getPartialTick());
        int tint=shade(SPRAY,.80f+.20f*day);
        var batch=new GlowBatch(buffers,pose.last().pose(),eye);
        batch.beginBillows();
        long run=(long)Math.floor(time/WildSky.POD_PERIOD);
        for (int slot=0;slot<WildSky.POD;slot++) {
            // Exit and entry are fixed by the path. Find the two crossings from its symmetric lift.
            double begin=run*WildSky.POD_PERIOD+260+slot*23;
            double local=time-begin;
            if (local<-5 || local>WildSky.POD_FLIGHT+90) continue;
            for (int half=0;half<2;half++) {
                double cross=crossing(begin,slot,half==0), age=time-cross;
                if (age<-6 || age>78) continue;
                var at=WildSky.aiwha(cross,slot);
                if (at.distanceToSqr(eye)<170*170) splash(batch,new Vec3(at.x,WildSky.SEA,at.z),age,slot==0 ? 1.2 : .85,tint);
            }
            // Water streams from the wings for a few seconds after it leaves the sea.
            double wet=time-crossing(begin,slot,true);
            if (wet>0 && wet<74) for (int i=0;i<18;i++) {
                double drop=(wet*.055+i*.618)%1;
                var from=WildSky.aiwha(time-drop*16,slot);
                double side=((i*7)%18-8.5)*.62;
                batch.puff(from.x+side*from.z/138,from.y-1-13*drop*drop,from.z-side*from.x/138,.5+1.5*drop,i*2.4,tint,
                        (float)(.42*(1-drop)*(1-wet/74)));
            }
        }
        batch.end();
        // Individual drops thrown clear of the mist.
        batch.begin(true);
        for (int slot=0;slot<WildSky.POD;slot++) {
            double begin=run*WildSky.POD_PERIOD+260+slot*23;
            for (int half=0;half<2;half++) {
                double cross=crossing(begin,slot,half==0), age=time-cross;
                if (age<0 || age>46) continue;
                var at=WildSky.aiwha(cross,slot);
                if (at.distanceToSqr(eye)<120*120) for (int i=0;i<70;i++) {
                    double t=age-(i%6), a=i*2.39996, out=.10+.24*((i*31)%70)/70d, up=.42+.62*((i*17)%70)/70d;
                    double y=up*t-.024*t*t;
                    if (t<=0 || y<0) continue;
                    double vy=(up-.048*t)*1.1;
                    batch.streak(at.x+Math.cos(a)*(1.5+out*t),WildSky.SEA+y,at.z+Math.sin(a)*(1.5+out*t),
                            Math.cos(a)*out,vy,Math.sin(a)*out,.17f,tint,.9f);
                }
            }
        }
        batch.end();
    }

    private static double crossing(double begin,int slot,boolean rising) {
        double a=begin+(rising ? 0 : WildSky.POD_FLIGHT/2d), b=a+WildSky.POD_FLIGHT/2d;
        for (int i=0;i<13;i++) {
            double m=(a+b)/2;
            if ((WildSky.aiwha(m,slot).y<WildSky.SEA)==rising) a=m; else b=m;
        }
        return a;
    }

    private static void splash(GlowBatch batch,Vec3 at,double age,double size,int tint) {
        for (int i=0;i<96;i++) {
            // A tight column goes up first. The crown opens round it and falls back as mist.
            boolean column=i%3==0;
            double born=(i%16)*.7-4, t=(age-born)/(column ? 44+i%5*5 : 34+i%7*6);
            if (t<=0 || t>=1) continue;
            double a=i*2.39996, throwing=(.35+.65*((i*37)%96)/96d)*size;
            double out=(column ? 1+3.5*t : 3+12*t)*throwing, up=(column ? 19 : 9.5)*throwing*4*t*(1-t);
            batch.puff(at.x+out*Math.cos(a),at.y+1+up,at.z+out*Math.sin(a),(1.7+4.8*t)*size,a+age*.02,tint,
                    (float)Math.pow(1-t,1.2)*(column ? .62f : .46f));
        }
    }

    private static int shade(int rgb,float k) {
        return (int)((rgb>>16)*k)<<16 | (int)((rgb>>8&255)*k)<<8 | (int)((rgb&255)*k);
    }

    private static void dragon(RenderLevelStageEvent e,Minecraft mc,double age) {
        var eye=e.getCamera().getPosition();
        var pose=e.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        var p=swim.breach;
        if (age>-6 && age<WildSky.BREACH) {
            pose.pushPose();
            pose.translate(p.x-eye.x,p.y-eye.y,p.z-eye.z);
            pose.mulPose(Axis.YP.rotation(swim.yaw));
            Beasts.krayt(pose,buffers,age);
            pose.popPose();
            Beasts.flush(buffers);
        }
        if (age<0) wake(e,buffers,age*.72,Mth.clamp((float)(WildSky.WAKE+age)/16,0,1));
        else if (age>WildSky.DIVE) {
            double d=WildSky.SPAN+(age-WildSky.DIVE)*.62;
            wake(e,buffers,d,Mth.clamp((float)(WildSky.BREACH+WildSky.SETTLE-age)/70,0,1)*Mth.clamp((float)(age-WildSky.DIVE)/14,0,1));
        }
    }

    /** Dust writes no depth either. Drawn any earlier, the clouds behind it would be painted over the top. */
    @SubscribeEvent public static void dust(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        var mc=Minecraft.getInstance();
        if (swim==null || PlanetProfile.of(mc.level)!=PlanetProfile.TATOOINE || blind(e.getCamera())
                || mc.options.particles().get()==ParticleStatus.MINIMAL) return;
        double age=mc.level.getGameTime()+(double)e.getPartialTick()-swim.hunt.start();
        var eye=e.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        var p=swim.breach;
        float day=mc.level.getSkyDarken(e.getPartialTick());
        int tint=shade(DUST,.16f+.84f*day);
        // By now the camera rotation is on the model-view stack too. Take it off, since the puffs need the pose to face the viewer.
        var view=e.getPoseStack().last().pose();
        var stack=RenderSystem.getModelViewStack();
        stack.pushPose();
        stack.mulPoseMatrix(new Matrix4f(view).invert());
        RenderSystem.applyModelViewMatrix();
        var batch=new GlowBatch(buffers,view,eye);
        batch.beginBillows();
        double through=WildSky.KRAYT_LENGTH/.74;
        burst(batch,swim.at(0,0),age,through,tint);
        burst(batch,swim.at(WildSky.SPAN,0),age-WildSky.DIVE,through,tint);
        // Dust torn up along the furrow, thrown sideways and left hanging behind the hump.
        trail(batch,age,-WildSky.WAKE,0,0,.72,tint);
        trail(batch,age,WildSky.DIVE,WildSky.BREACH+WildSky.SETTLE-30,WildSky.SPAN,.62,tint);
        // Sand pours off its back while it is in the air.
        if (age>4 && age<WildSky.BREACH) for (int i=0;i<70;i++) {
            // Uneven spacing and timing, or the falling sand lines up in rows.
            double drop=(age*(.022+.02*WildSky.roll(i,1,83))+WildSky.roll(i,2,83))%1;
            double arc=WildSky.snout(age-drop*26)-5-41*WildSky.roll(i,3,83);
            var a=WildSky.arch(arc);
            if (arc<0 || arc>WildSky.ARCH || a.y<2) continue;
            var q=swim.at(a.x,(WildSky.roll(i,4,83)-.5)*5.6);
            double y=Math.max(p.y+.5,p.y+a.y-2-20*drop*drop);
            batch.puff(q.x,y,q.z,.7+1.9*drop,i*1.7,tint,(float)(.62*(1-drop)));
        }
        batch.end();
        stack.popPose();
        RenderSystem.applyModelViewMatrix();
    }

    /** A column of sand that keeps climbing for as long as the body slides through the hole. */
    private static void burst(GlowBatch batch,Vec3 at,double age,double lasting,int tint) {
        if (age<-10 || age>lasting+80) return;
        for (int i=0;i<110;i++) {
            // Half of it goes up at once. The rest follows the flanks.
            double born=i%2==0 ? -4+i*.09 : i/110d*lasting, life=52+i%7*7, t=(age-born)/life;
            if (t<=0 || t>=1) continue;
            double a=i*2.39996, force=.35+.65*((i*29)%110)/110d;
            double rise=(i%2==0 ? 23 : 10)*force, out=2.5+(i%2==0 ? 13 : 18)*Math.sqrt(t)*force;
            double y=at.y+rise*(2.6*t-2.1*t*t)+.6;
            batch.puff(at.x+out*Math.cos(a)+5*t*t,y,at.z+out*Math.sin(a)+3*t*t,2.2+7.4*Math.sqrt(t),a+age*.008*(i%2*2-1),
                    tint,(float)(.86*Math.min(1,t*9)*Math.pow(1-t,1.3)));
        }
    }

    private static void trail(GlowBatch batch,double age,double from,double until,double origin,double speed,int tint) {
        for (int i=0;i<60;i++) {
            double born=from+(until-from)*i/60, t=(age-born)/46;
            if (t<=0 || t>=1) continue;
            double d=origin+(born-(origin==0 ? 0 : from))*speed, side=(i%2*2-1)*(1.6+5*t);
            var p=swim.at(d,side);
            batch.puff(p.x,p.y+.6+2.6*t,p.z,1.2+2.9*t,i*2.1,tint,(float)(.6*Math.min(1,t*8)*(1-t)));
        }
    }

    /** The bow wave of something enormous just under the surface. */
    private static void wake(RenderLevelStageEvent e,net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers,double nose,float strength) {
        if (strength<.02f) return;
        var eye=e.getCamera().getPosition();
        int rows=25, cols=13;
        mound.begin(rows,cols,false);
        for (int r=0;r<rows;r++) {
            double s=r/(rows-1d), d=nose+4-30*s;
            double crest=2.3*strength*Math.min(1,s*6)*Math.pow(1-s,.8)*(1+.12*Math.sin(d*1.1));
            for (int c=0;c<cols;c++) {
                double u=c/(cols-1d)*2-1, wide=(2.4+3.4*Math.sqrt(s))*u;
                var p=swim.at(d,wide);
                // Splits into a furrow with raised banks behind the hump.
                double shape=Math.pow(Math.cos(u*Math.PI/2),1.3)*(1-s)+s*Math.pow(Math.sin(Math.abs(u)*Math.PI),2);
                mound.set(r,c,p.x-eye.x,p.y-eye.y-.35+crest*shape,p.z-eye.z);
            }
        }
        mound.smooth().draw(buffers.getBuffer(swim.skin),e.getPoseStack().last(),0,0,6,15,LightTexture.pack(0,15));
        buffers.endBatch(swim.skin);
    }

    private Colossi() {}
}
