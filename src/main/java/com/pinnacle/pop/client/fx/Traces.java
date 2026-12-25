package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.planet.PlanetProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/** The ground remembers who walked on it until the wind fills the prints, and cold air shows every breath. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class Traces {
    private static final int PRINTS=640, LIFE=2400, REACH=30, BREATHS=64;
    private static final RenderType BOOT=print("boot_print"), PAW=print("paw_print");
    private static final Print[] prints=new Print[PRINTS];
    private static final Map<Integer,Step> steps=new HashMap<>();
    private static final Puff[] breath=new Puff[BREATHS];
    private static ClientLevel observed;
    private static int next,exhale;

    private static final class Print {
        double x,y,z;
        float yaw,size,age;
        boolean left,boot,snow;
        int light;
        BlockPos ground;
    }
    private static final class Step { double x,z; boolean left; int seen; }
    private static final class Puff { double x,y,z,vx,vy,vz; int age,life; float size; }

    private static RenderType print(String name) {
        return RenderType.entityTranslucent(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"textures/fx/"+name+".png"));
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        var mc=Minecraft.getInstance();
        if (e.phase!=TickEvent.Phase.END || mc.isPaused()) return;
        if (observed!=mc.level) {
            observed=mc.level;
            steps.clear();
            java.util.Arrays.fill(prints,null);
            java.util.Arrays.fill(breath,null);
        }
        var world=PlanetProfile.of(mc.level);
        if (world==null || mc.player==null) return;
        var level=mc.level;
        long now=level.getGameTime();
        var eye=mc.gameRenderer.getMainCamera().getPosition();
        boolean cold=world.polar() && mc.options.particles().get()!=ParticleStatus.MINIMAL;
        for (var entity:level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity walker) || walker.isInvisible() || walker.isSpectator() || !walker.isAlive()
                    || walker.distanceToSqr(eye)>REACH*REACH) continue;
            walk(level,walker,now);
            if (cold) exhale(level,walker,now);
        }
        if (now%100==0) steps.values().removeIf(step->(int)now-step.seen>100);
        // A light wind takes about a minute to fill a print. A sandstorm needs a few seconds.
        float wind=1+2.2f*PlanetAtmosphere.gust(now)*(world.polar() || world==PlanetProfile.TATOOINE ? 1 : .4f)
                +16*(world.polar() || world==PlanetProfile.TATOOINE ? PlanetAtmosphere.front(level,world) : 0);
        for (int i=0;i<PRINTS;i++) {
            var p=prints[i];
            if (p==null) continue;
            p.age+=wind;
            if (p.age>LIFE || (now+i)%40==0 && (!level.hasChunkAt(p.ground) || !soft(level.getBlockState(p.ground)))) prints[i]=null;
        }
        for (int i=0;i<BREATHS;i++) {
            var p=breath[i];
            if (p==null) continue;
            if (++p.age>=p.life) { breath[i]=null; continue; }
            float gust=PlanetAtmosphere.exposure*PlanetAtmosphere.gust(now);
            p.vx=p.vx*.88-.006*gust;
            p.vy=p.vy*.88+.0011;
            p.vz=p.vz*.88+.0035*gust;
            p.x+=p.vx; p.y+=p.vy; p.z+=p.vz;
        }
    }

    private static boolean soft(BlockState state) {
        var sound=state.getSoundType();
        return sound==SoundType.SAND || sound==SoundType.SNOW || sound==SoundType.POWDER_SNOW || sound==SoundType.SOUL_SAND;
    }

    private static void walk(ClientLevel level,LivingEntity walker,long now) {
        if (!walker.onGround() || walker.isPassenger() || walker.isInWater()) return;
        var last=steps.get(walker.getId());
        if (last==null) {
            last=new Step();
            last.x=walker.getX();
            last.z=walker.getZ();
            steps.put(walker.getId(),last);
        }
        last.seen=(int)now;
        boolean boot=walker.getBbHeight()>1.25f && walker.getBbWidth()<1;
        double dx=walker.getX()-last.x, dz=walker.getZ()-last.z, moved=dx*dx+dz*dz;
        double stride=(boot ? .74 : .52)*Mth.clamp(walker.getBbWidth()/.6f,.7f,2)*(walker.isSprinting() ? 1.6 : 1);
        if (moved<stride*stride) return;
        last.x=walker.getX();
        last.z=walker.getZ();
        // A teleport is not a step.
        if (moved>16) return;
        last.left=!last.left;
        double length=Math.sqrt(moved), fx=dx/length, fz=dz/length;
        double apart=walker.getBbWidth()*(boot ? .20 : .34)*(last.left ? 1 : -1);
        double x=walker.getX()+fz*apart, z=walker.getZ()-fx*apart, y=walker.getY();
        float size=(boot ? .17f : .13f)*Mth.clamp(walker.getBbWidth()/.6f,.75f,2.4f);
        var ground=footing(level,x,y,z);
        // Leave no print hanging over an edge or half inside the next step up.
        if (ground==null || !level(ground,footing(level,x+fx*size*1.6,y,z+fz*size*1.6))
                || !level(ground,footing(level,x-fx*size*1.6,y,z-fz*size*1.6))) return;
        var p=new Print();
        p.x=x; p.y=ground.top; p.z=z;
        p.yaw=(float)Math.atan2(fx,fz);
        p.size=size;
        p.left=last.left;
        p.boot=boot;
        p.snow=level.getBlockState(ground.block).getSoundType()!=SoundType.SAND;
        p.ground=ground.block;
        p.light=LevelRenderer.getLightColor(level,BlockPos.containing(x,y+.2,z));
        prints[next]=p;
        next=(next+1)%PRINTS;
    }

    private record Footing(BlockPos block,double top) {}

    private static boolean level(Footing a,Footing b) { return b!=null && Math.abs(a.top-b.top)<.01; }

    private static Footing footing(ClientLevel level,double x,double y,double z) {
        // Feet sink one layer into loose snow and drifts. Press the print into the visible surface.
        var pos=BlockPos.containing(x,y+.02,z);
        var state=level.getBlockState(pos);
        if (state.getBlock() instanceof SnowLayerBlock)
            return soft(state) ? new Footing(pos,pos.getY()+state.getValue(SnowLayerBlock.LAYERS)/8d) : null;
        if (!state.isAir()) return null;
        pos=pos.below();
        state=level.getBlockState(pos);
        return soft(state) && state.isCollisionShapeFullBlock(level,pos) && Math.abs(pos.getY()+1-y)<.05
                ? new Footing(pos,pos.getY()+1) : null;
    }

    private static void exhale(ClientLevel level,LivingEntity body,long now) {
        if (!(body instanceof Player || body instanceof Inhabitant || body instanceof Villager) || body.isUnderWater()) return;
        // Running hard shortens the breath. Everyone keeps their own rhythm.
        int rate=body.isSprinting() ? 26 : 62;
        long beat=(now+body.getId()*17L)%rate;
        if (beat>5) return;
        var look=body.getViewVector(1);
        double drop=body instanceof Player ? .16 : .10;
        double x=body.getX()+look.x*.34, y=body.getEyeY()-drop+look.y*.3, z=body.getZ()+look.z*.34;
        var p=new Puff();
        var r=level.random;
        double push=body.isSprinting() ? .085 : .055;
        var motion=body.getDeltaMovement();
        p.x=x; p.y=y; p.z=z;
        p.vx=look.x*push+motion.x*.7+(r.nextDouble()-.5)*.022;
        p.vy=look.y*push-.006+(r.nextDouble()-.5)*.020;
        p.vz=look.z*push+motion.z*.7+(r.nextDouble()-.5)*.022;
        p.life=20+r.nextInt(16);
        p.size=.045f+.03f*r.nextFloat();
        breath[exhale]=p;
        exhale=(exhale+1)%BREATHS;
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || observed==null) return;
        var mc=Minecraft.getInstance();
        if (mc.level!=observed) return;
        var eye=e.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        var matrix=e.getPoseStack().last().pose();
        for (int kind=0;kind<2;kind++) {
            var type=kind==0 ? BOOT : PAW;
            VertexConsumer out=null;
            for (var p:prints) {
                if (p==null || p.boot!=(kind==0)) continue;
                double far=eye.distanceToSqr(p.x,p.y,p.z);
                if (far>REACH*REACH) continue;
                float alpha=Math.min(1,(LIFE-p.age)/(LIFE*.6f))*Mth.clamp((float)(REACH*REACH-far)/260,0,1);
                if (out==null) out=buffers.getBuffer(type);
                stamp(out,matrix,p,eye,alpha*(p.snow ? .62f : .74f));
            }
            if (out!=null) buffers.endBatch(type);
        }
        var batch=new GlowBatch(buffers,matrix,eye);
        batch.beginBillows();
        float day=.30f+.70f*mc.level.getSkyDarken(e.getPartialTick());
        int tint=(int)(232*day)<<16 | (int)(242*day)<<8 | (int)(250*day);
        for (var p:breath) {
            if (p==null) continue;
            float t=(p.age+e.getPartialTick())/p.life;
            double k=e.getPartialTick()-1;
            batch.puff(p.x+p.vx*k,p.y+p.vy*k,p.z+p.vz*k,p.size+.26f*t,p.size*900+t*(p.size>.06f ? .9 : -.9),tint,.42f*Math.min(1,t*5)*(1-t));
        }
        batch.end();
    }

    private static void stamp(VertexConsumer out,Matrix4f m,Print p,Vec3 eye,float alpha) {
        float s=Mth.sin(p.yaw), c=Mth.cos(p.yaw), w=p.size, l=p.boot ? p.size*2 : p.size;
        float x=(float)(p.x-eye.x), y=(float)(p.y-eye.y)+.011f, z=(float)(p.z-eye.z);
        // Prints in snow keep a cold blue shadow. Sand ones are warm.
        int r=p.snow ? 92 : 104, g=p.snow ? 116 : 74, b=p.snow ? 150 : 44, a=(int)(255*alpha);
        for (int i=0;i<4;i++) {
            float u=i==0 || i==3 ? -1 : 1, v=i<2 ? 1 : -1;
            // Clockwise from above in this order, matching the upward normal.
            float px=u*w*c+v*l*s, pz=-u*w*s+v*l*c;
            out.vertex(m,x+px,y,z+pz).color(r,g,b,a).uv((u*(p.left ? 1 : -1)+1)/2,(1-v)/2)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(p.light).normal(0,1,0).endVertex();
        }
    }

    private Traces() {}
}
