package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.planet.PlanetProfile;
import com.pinnacle.pop.planet.WildSky;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.Random;

/** Events on the scale of a planet, painted behind the terrain: Geonosis loses pieces of its rings and
 * a volcano erupts over Mustafar. You see the flash first. The sound has a long way to travel. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class SkyEvents {
    private static final SoundEvent IMPACT=PlanetProfile.sound("ring_impact"), BLAST=PlanetProfile.sound("eruption"),
            RUMBLE=PlanetProfile.sound("eruption_rumble");
    private static final ResourceLocation BILLOW=ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"textures/fx/billow.png");
    private static final int METEOR_SLOT=5, IMPACT_DELAY=66, BLAST_DELAY=70;
    private static final double PEAK=2.42, SLOPE=.62, TALL=.30;

    // ---------------------------------------------------------------- sound

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        var mc=Minecraft.getInstance();
        if (e.phase!=TickEvent.Phase.END || mc.isPaused() || mc.player==null) return;
        var world=PlanetProfile.of(mc.level);
        if (world!=PlanetProfile.GEONOSIS && world!=PlanetProfile.MUSTAFAR) return;
        var level=mc.level;
        long now=level.getGameTime();
        var eye=mc.gameRenderer.getMainCamera().getPosition();
        float open=.25f+.75f*Mth.clamp(level.getBrightness(LightLayer.SKY,BlockPos.containing(eye))/12f,0,1);
        if (world==PlanetProfile.GEONOSIS) {
            long heard=now-WildSky.FALL_FLIGHT-IMPACT_DELAY;
            if (heard<0 || heard%WildSky.FALL!=0) return;
            double bearing=WildSky.impact(heard/WildSky.FALL);
            if (!Double.isNaN(bearing)) report(level,eye,bearing,IMPACT,open,.22f,24);
            return;
        }
        long since=now-WildSky.blastStart(now)-BLAST_DELAY;
        if (since==0) report(level,eye,PEAK,BLAST,open,.36f,56);
        else if (since>0 && since%150==0 && WildSky.eruption(now-BLAST_DELAY)>.25f)
            report(level,eye,PEAK,RUMBLE,open*(.35f+.65f*WildSky.eruption(now-BLAST_DELAY)),.10f,40);
    }

    private static void report(ClientLevel level,Vec3 eye,double bearing,SoundEvent sound,float volume,float shake,int ticks) {
        // Place the source nearby on the right bearing, so the direction is heard without a long fade.
        level.playLocalSound(eye.x+6*Math.cos(bearing),eye.y+2,eye.z+6*Math.sin(bearing),sound,SoundSource.AMBIENT,
                volume,.92f+level.random.nextFloat()*.14f,false);
        PowerFx.shake(eye,shake*volume,ticks,0);
    }

    // ---------------------------------------------------------------- sky

    @SubscribeEvent(priority=EventPriority.LOW) public static void sky(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_SKY) return;
        var mc=Minecraft.getInstance();
        var world=PlanetProfile.of(mc.level);
        if (world!=PlanetProfile.GEONOSIS && world!=PlanetProfile.MUSTAFAR) return;
        var camera=e.getCamera();
        if (camera.getFluidInCamera()!=FogType.NONE || camera.getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) return;
        double time=mc.level.getGameTime()+(double)e.getPartialTick();
        var m=e.getPoseStack().last().pose();
        float start=RenderSystem.getShaderFogStart(), end=RenderSystem.getShaderFogEnd();
        try {
            RenderSystem.setShaderFogStart(4096);
            RenderSystem.setShaderFogEnd(8192);
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.disableCull();
            if (world==PlanetProfile.GEONOSIS) rings(m,time,mc.level.getSkyDarken(e.getPartialTick()));
            else volcano(m,time,!mc.options.hideLightningFlash().get());
        } finally {
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.setShaderFogStart(start);
            RenderSystem.setShaderFogEnd(end);
        }
    }

    /** A direction on the sky dome. Bearing uses the same x/z convention as the sound. */
    private static Vec3 dome(double bearing,double altitude) {
        double c=Math.cos(altitude);
        return new Vec3(c*Math.cos(bearing),Math.sin(altitude),c*Math.sin(bearing));
    }

    private static void additive() { RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE); }

    private static BufferBuilder shapes() {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var b=Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        return b;
    }

    /** The shadow shader keeps faint pixels. The usual textured ones discard them and leave a hard rim round every glow. */
    private static BufferBuilder sprites(ResourceLocation image) {
        if (GlowBatch.OCULUS) RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        else RenderSystem.setShader(GameRenderer::getRendertypeEntityShadowShader);
        RenderSystem.setShaderTexture(0,image);
        var b=Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR_TEX);
        return b;
    }

    private static void point(BufferBuilder b,Matrix4f m,Vec3 v,int rgb,float alpha) {
        b.vertex(m,(float)v.x*90,(float)v.y*90,(float)v.z*90)
                .color(rgb>>16&255,rgb>>8&255,rgb&255,(int)(255*Mth.clamp(alpha,0,1))).endVertex();
    }

    /** A tapering line across the dome from a dark tail to a bright head. */
    private static void streak(BufferBuilder b,Matrix4f m,Vec3 tail,Vec3 head,double width,int rgb,float from,float to) {
        var side=tail.cross(head);
        if (side.lengthSqr()<1e-12) return;
        side=side.normalize().scale(width);
        point(b,m,tail.subtract(side.scale(.25)),rgb,from);
        point(b,m,head.subtract(side),rgb,to);
        point(b,m,head.add(side),rgb,to);
        point(b,m,tail.add(side.scale(.25)),rgb,from);
    }

    private static void sprite(BufferBuilder b,Matrix4f m,Vec3 at,double size,double roll,int rgb,float alpha) {
        if (alpha<.01f) return;
        var right=new Vec3(-at.z,0,at.x).normalize();
        var up=right.cross(at).normalize().scale(-1);
        if (up.y<0) up=up.scale(-1);
        double c=Math.cos(roll)*size, s=Math.sin(roll)*size;
        var a=right.scale(c).add(up.scale(s));
        var d=up.scale(c).subtract(right.scale(s));
        int k=(int)(255*Mth.clamp(alpha,0,1)), r=rgb>>16&255, g=rgb>>8&255, l=rgb&255;
        corner(b,m,at.subtract(a).subtract(d),0,1,r,g,l,k);
        corner(b,m,at.add(a).subtract(d),1,1,r,g,l,k);
        corner(b,m,at.add(a).add(d),1,0,r,g,l,k);
        corner(b,m,at.subtract(a).add(d),0,0,r,g,l,k);
    }

    private static void corner(BufferBuilder b,Matrix4f m,Vec3 v,float u,float t,int r,int g,int l,int a) {
        b.vertex(m,(float)v.x*90,(float)v.y*90,(float)v.z*90).color(r,g,l,a).uv(u,t).endVertex();
    }

    // ---------------------------------------------------------------- Geonosis

    private static void rings(Matrix4f m,double time,float day) {
        long now=(long)time;
        // Fragments arrive along the plane of the rings, so every trail points back to one place.
        var radiant=dome(.62,1.02);
        float shine=1-.42f*day;
        var b=shapes();
        additive();
        for (long slot=now/METEOR_SLOT-9;slot<=now/METEOR_SLOT;slot++) {
            float storm=WildSky.ringfall(slot*(double)METEOR_SLOT);
            if (WildSky.roll(slot,41,1)>.08f+.85f*storm) continue;
            double age=time-slot*METEOR_SLOT, life=16+22*WildSky.roll(slot,41,2), t=age/life;
            if (t<=0 || t>=1) continue;
            double bearing=WildSky.roll(slot,41,3)*Mth.TWO_PI, spread=.16+.95*WildSky.roll(slot,41,4);
            double speed=.30+.55*WildSky.roll(slot,41,5);
            var side=radiant.cross(new Vec3(0,1,0)).normalize();
            var other=side.cross(radiant);
            var away=side.scale(Math.cos(bearing)).add(other.scale(Math.sin(bearing)));
            double at=spread+speed*t, back=Math.max(spread,at-.24*speed*(1.2-t*.4));
            var head=radiant.scale(Math.cos(at)).add(away.scale(Math.sin(at)));
            var tail=radiant.scale(Math.cos(back)).add(away.scale(Math.sin(back)));
            if (head.y<.02) continue;
            float glow=shine*(float)Math.sin(Math.PI*Math.pow(t,.7));
            int hue=WildSky.roll(slot,41,6)<.3f ? 0x8FE0C8 : 0xFFB066;
            streak(b,m,tail,head,.0052,hue,0,.75f*glow);
            streak(b,m,tail.add(head).scale(.5),head,.0022,0xFFF7E6,0,glow);
        }
        long fall=now/WildSky.FALL;
        double bearing=WildSky.impact(fall), age=time-fall*(double)WildSky.FALL;
        boolean strike=!Double.isNaN(bearing);
        double slant=strike && WildSky.roll(fall,23,3)<.5f ? .55 : -.55, t=age/WildSky.FALL_FLIGHT;
        if (strike && t<1) {
            // One large piece comes all the way down, breaking up as it goes.
            for (int piece=0;piece<5;piece++) {
                double p=t-piece*.028;
                if (p<=0) continue;
                double off=piece*.012*p*(piece%2==0 ? 1 : -1);
                var head=fireball(bearing+off,slant,p);
                for (int k=0;k<7;k++) {
                    double u=Math.max(0,p-.055*k), v=Math.max(0,p-.055*(k+1));
                    float fade=(1-k/7f)*(piece==0 ? 1 : .45f), next=(1-(k+1)/7f)*(piece==0 ? 1 : .45f);
                    var a=fireball(bearing+off,slant,v);
                    var c=k==0 ? head : fireball(bearing+off,slant,u);
                    streak(b,m,a,c,(piece==0 ? .012 : .005)*(1-k*.1),0xFF7A2C,.7f*next,.7f*fade);
                    streak(b,m,a,c,(piece==0 ? .0055 : .002)*(1-k*.1),0xFFF1CF,next,fade);
                }
            }
        }
        BufferUploader.drawWithShader(b.end());
        if (!strike) return;
        b=sprites(Decals.GLOW);
        if (t<1) {
            var head=fireball(bearing,slant,t);
            sprite(b,m,head,.10+.05*Math.sin(time*1.9),0,0xFF9A4A,.85f);
            sprite(b,m,head,.032,0,0xFFFFF0,1);
        } else {
            double after=age-WildSky.FALL_FLIGHT;
            // White flash, then a sullen glow that sinks behind the ridge.
            float flash=(float)Math.exp(-after/7), ember=(float)Math.exp(-after/62);
            sprite(b,m,dome(bearing,.02),.95,0,0xFF9048,.95f*flash);
            sprite(b,m,dome(bearing,.02),.30,0,0xFFF4DC,flash);
            sprite(b,m,dome(bearing,.0),.36,0,0xFF5A22,.75f*ember);
        }
        BufferUploader.drawWithShader(b.end());
        double after=age-WildSky.FALL_FLIGHT;
        if (after<3) return;
        // A stalk of red dust climbs over the horizon, billows out and drifts down the wind.
        RenderSystem.defaultBlendFunc();
        b=sprites(BILLOW);
        float lit=.30f+.70f*day;
        float fade=Mth.clamp((float)(WildSky.FALL-WildSky.FALL_FLIGHT-after)/90,0,1);
        for (int i=0;i<108;i++) {
            // Rooted well under the horizon, so the foot dissolves into the haze and the stem never breaks away from it.
            double high=((i*37)%108)/107d, u=Mth.clamp((after-high*34)/110,0,1);
            if (u<=0) continue;
            double grow=1-Math.pow(1-u,2.4), cap=Math.pow(high,3), skirt=Math.exp(-high*5);
            double sideways=(.020+.17*cap+.09*skirt)*grow*Math.sin(i*2.4)+.12*high*u*u;
            double alt=-.20+(.69*high+.06*Math.cos(i*3.7)*cap)*grow;
            float hot=(float)(Math.exp(-after/38)*(1-high*.6))*.6f;
            int dust=mix(0x84502F,0xAE7550,(i%5)/4f);
            sprite(b,m,dome(bearing+sideways,alt),(.052+.105*cap+.05*skirt)*(.45+.55*grow),i*1.9+after*.002*(i%2*2-1),
                    mix(shade(dust,lit),0xFF9A4C,hot),.66f*fade*(float)(Math.min(1,u*6)*Mth.clamp((alt+.23)/.17,0,1)));
        }
        BufferUploader.drawWithShader(b.end());
    }

    private static Vec3 fireball(double bearing,double slant,double t) {
        return dome(bearing+slant*(1-t),.95*(1-t)*(1-.25*t)-.01);
    }

    // ---------------------------------------------------------------- Mustafar

    /** Skyline of the mountain in radians, by position across its base from -1 to 1. */
    private static double ridge(double u) {
        double a=Math.abs(u), cone=TALL*Math.pow(1-a,1.7);
        double rough=.011*Math.sin(u*31+1)+.007*Math.sin(u*67)+.004*Math.sin(u*143+2);
        double shoulder=.055*Math.exp(-Math.pow((u+.42)/.13,2))+.035*Math.exp(-Math.pow((u-.56)/.10,2));
        return Math.max(0,Math.min(cone+shoulder+rough*Math.min(1,a*6)*(1-a),TALL*.84+.05*a+rough*.6));
    }

    private static void volcano(Matrix4f m,double time,boolean flashes) {
        float power=WildSky.eruption(time);
        var fogColor=RenderSystem.getShaderFogColor();
        int haze=(int)(255*fogColor[0])<<16 | (int)(255*fogColor[1])<<8 | (int)(255*fogColor[2]);
        double top=TALL*.86;
        // Everything airborne remembers how hard the mountain was blowing when it left the crater.
        long bolt=(long)time/11;
        float charge=WildSky.eruption(time-45);
        double strike=time-bolt*11d;
        float flash=flashes && WildSky.roll(bolt,61,1)<.46f*charge ? Math.max(0,1-(float)strike/6) : 0;

        additive();
        var b=sprites(Decals.GLOW);
        sprite(b,m,dome(PEAK,top*.6),.85,0,0xFF3C12,.16f+.42f*power);
        BufferUploader.drawWithShader(b.end());

        RenderSystem.defaultBlendFunc();
        b=sprites(BILLOW);
        int count=64;
        double life=540;
        for (int k=0;k<count;k++) {
            // Oldest first, so fresh hot ash is drawn over the cloud above it.
            double cycle=((time/life+(double)k/count)%1+1)%1;
            int order=k;
            plume(b,m,cycle,time,life,order,top,flash);
        }
        BufferUploader.drawWithShader(b.end());

        if (flash>0) {
            b=shapes();
            additive();
            var random=new Random(bolt*7919);
            double alt=top+.12+random.nextDouble()*.2, bearing=PEAK+(random.nextDouble()-.35)*.16;
            var last=dome(bearing,alt);
            for (int i=0;i<9;i++) {
                bearing+=(random.nextDouble()-.5)*.075;
                alt-=.012+random.nextDouble()*.026;
                var next=dome(bearing,alt);
                streak(b,m,last,next,.0075,0xA98BFF,.35f*flash,.35f*flash);
                streak(b,m,last,next,.0024,0xFFFFFF,flash,flash);
                last=next;
            }
            BufferUploader.drawWithShader(b.end());
        }

        // The mountain itself. Its foot dissolves into the haze where the terrain fog begins.
        RenderSystem.defaultBlendFunc();
        b=shapes();
        int steps=120;
        for (int i=0;i<steps;i++) {
            double u=i*2d/steps-1, v=(i+1)*2d/steps-1;
            double hu=ridge(u), hv=ridge(v);
            int lit=mix(0x160E10,0x4A1A0E,.25f*power+.35f*flash);
            // The foot thins to nothing. Fading works against any sky, and there is no hard edge over open air.
            quad(b,m,u,v,hu,hv,hu*.45,hv*.45,lit,mix(lit,haze,.18f),rim(u),rim(v),1,1);
            quad(b,m,u,v,hu*.45,hv*.45,-.02,-.02,mix(lit,haze,.18f),mix(lit,haze,.5f),rim(u),rim(v),1,0);
        }
        BufferUploader.drawWithShader(b.end());

        // Rivers of lava, brighter after a blast, with pulses that run downhill.
        additive();
        b=shapes();
        for (int river=0;river<6;river++) {
            double u=-.055+.022*river, lean=(river-2.5)*.034;
            Vec3 last=null;
            float before=0;
            for (int i=0;i<=22;i++) {
                double s=i/22d, x=u+lean*s*2.6+.012*Math.sin(s*13+river*2)*s;
                double length=.42+.36*WildSky.roll(river,71,1);
                var at=dome(PEAK+x*SLOPE,Math.min(ridge(x),top)*(1-s*length)-.004);
                float pulse=.62f+.38f*(float)Math.sin(s*17-time*.05+river);
                float glow=(.34f+.66f*WildSky.eruption(time-s*120))*pulse*(1-(float)s*.85f);
                if (last!=null) {
                    streak(b,m,last,at,.0085,0xFF3A0C,before*.45f,glow*.45f);
                    streak(b,m,last,at,.0030,0xFFB44A,before,glow);
                }
                last=at;
                before=glow;
            }
        }
        // Lava bombs on ballistic arcs.
        for (int k=0;k<110;k++) {
            double span=46+k%6*9, age=(time+k*17.3)%span, birth=time-age;
            float blow=WildSky.eruption(birth);
            if (blow<.04f) continue;
            long seed=(long)Math.floor((time+k*17.3)/span);
            double aim=(WildSky.roll(k,seed,3)-.5)*.0052, push=(.0065+.0065*WildSky.roll(k,seed,4))*(.45+.55*blow);
            var at=bomb(aim,push,age,top);
            var tail=bomb(aim,push,Math.max(0,age-4.5),top);
            if (at.y<.02) continue;
            float cool=(float)(1-age/span);
            streak(b,m,tail,at,.0042,cool>.55f ? 0xFFC25A : 0xFF5A1C,0,cool);
            streak(b,m,tail,at,.0016,0xFFF0C8,0,cool*cool);
        }
        BufferUploader.drawWithShader(b.end());
        b=sprites(Decals.GLOW);
        float throb=.8f+.2f*(float)Math.sin(time*.31)*(float)Math.sin(time*.173);
        sprite(b,m,dome(PEAK,top),.075+.13*power,0,0xFF5A1C,(.55f+.45f*power)*throb);
        sprite(b,m,dome(PEAK,top+.01),.03+.045*power,0,0xFFE09A,(.35f+.65f*power)*throb);
        BufferUploader.drawWithShader(b.end());
    }

    private static Vec3 bomb(double aim,double push,double age,double top) {
        return dome(PEAK+aim*age,top+push*age-.000155*age*age);
    }

    private static void plume(BufferBuilder b,Matrix4f m,double cycle,double time,double life,int k,double top,float flash) {
        double age=cycle*life;
        float blow=WildSky.eruption(time-age);
        // Quiet mountains still smoke.
        double strength=.22+.78*blow, rise=Math.pow(cycle,.62);
        double alt=top+.62*rise*strength;
        double wander=(.018+.10*rise)*strength*Math.sin(k*2.4+age*.006);
        double bearing=PEAK+wander+.34*cycle*cycle;
        double size=(.026+.175*rise)*(.45+.55*strength);
        float heat=(float)Math.exp(-age/(34+30*blow))*(.35f+.65f*blow);
        int ash=mix(0x2B2022,0x57423E,(float)cycle*.8f+.2f*(k%3));
        int rgb=mix(mix(ash,0xFF6A20,heat),0xD8CCFF,flash*.75f*(float)Math.exp(-Math.pow((cycle-.16)/.14,2)));
        float alpha=(float)(Math.min(1,cycle*26)*Math.pow(1-cycle,1.15))*(.30f+.68f*blow);
        sprite(b,m,dome(bearing,alt),size,k*1.7+age*.0021*(k%2*2-1),rgb,alpha);
    }

    private static float rim(double u) { return Mth.clamp((float)(1-Math.abs(u))*5,0,1); }

    private static void quad(BufferBuilder b,Matrix4f m,double u,double v,double hu,double hv,double lu,double lv,
                             int high,int low,float left,float right,float a,float c) {
        double x=PEAK+u*SLOPE, y=PEAK+v*SLOPE;
        point(b,m,dome(x,hu),high,a*left);
        point(b,m,dome(x,lu),low,c*left);
        point(b,m,dome(y,lv),low,c*right);
        point(b,m,dome(y,hv),high,a*right);
    }

    private static int shade(int rgb,float k) { return mix(0,rgb,k); }

    private static int mix(int a,int b,float t) {
        t=Mth.clamp(t,0,1);
        return (int)Mth.lerp(t,a>>16&255,b>>16&255)<<16 | (int)Mth.lerp(t,a>>8&255,b>>8&255)<<8 | (int)Mth.lerp(t,a&255,b&255);
    }

    private SkyEvents() {}
}
