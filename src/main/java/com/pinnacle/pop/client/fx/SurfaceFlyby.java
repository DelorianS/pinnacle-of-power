package com.pinnacle.pop.client.fx;

import com.mojang.math.Axis;
import com.pinnacle.pop.client.FleetModels;
import com.pinnacle.pop.fleet.FleetFrame;
import com.pinnacle.pop.planet.PlanetProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** Local flyovers. Fix the flight path at takeoff, so turning or walking never steers the formation. */
final class SurfaceFlyby {
    private static final SoundEvent JETS=PlanetProfile.sound("flypast");
    private Flight active;
    private int wait;
    private float openAir;

    void reset() {
        active=null;
        wait=0;
        openAir=0;
    }

    void tick(ClientLevel level,PlanetProfile world,Vec3 eye,float exposure) {
        openAir=exposure;
        if (active!=null) {
            if (level.getGameTime()-active.start>211 || active.origin.distanceToSqr(eye)>260*260) active=null;
            return;
        }
        int count=switch (world) {
            case NABOO, MANDALORE -> 3;
            case KESSEL, GEONOSIS, KAMINO, MUSTAFAR, HOTH -> 2;
            case TATOOINE, BESPIN, ENDOR -> 1;
            default -> 0;
        };
        if (count==0 || exposure<.75f) return;
        if (wait==0) wait=50+level.random.nextInt(world==PlanetProfile.TATOOINE ? 135 : 430);
        if (--wait>0) return;
        wait=switch (world) {
            case BESPIN, NABOO, TATOOINE -> 800+level.random.nextInt(1050);
            case ENDOR, HOTH -> 2200+level.random.nextInt(1500);
            default -> 1150+level.random.nextInt(1400);
        };
        var mc=Minecraft.getInstance();
        if (mc.player.isPassenger() || eye.y>level.getMaxBuildHeight()) return;
        var look=mc.gameRenderer.getMainCamera().getLookVector();
        var forward=new Vec3(look.x(),0,look.z()).normalize();
        if (forward.lengthSqr()<.95) return;
        var center=eye.add(forward.scale(48+level.random.nextInt(17)));
        var direction=forward.cross(new Vec3(0,1,0)).scale(level.random.nextBoolean()?1:-1);
        double y=eye.y+26+level.random.nextInt(12);
        // Sample the lane once, leaving room for the wingmen above local towers and the tree canopy.
        for (int i=-108;i<=108;i+=9) for (int offset=-12;offset<=12;offset+=12) {
            var p=BlockPos.containing(center.add(direction.scale(i)).add(forward.scale(offset)));
            if (level.hasChunkAt(p)) y=Math.max(y,level.getHeight(Heightmap.Types.MOTION_BLOCKING,p.getX(),p.getZ())+12);
        }
        if (y>eye.y+80) return;
        boolean drone=world==PlanetProfile.GEONOSIS || world==PlanetProfile.MUSTAFAR;
        active=new Flight(new Vec3(center.x,y,center.z),direction,forward,count,drone,level.getGameTime());
        // The engine sample peaks 2.5 seconds in, as the leader crosses the centre of the lane.
        mc.getSoundManager().playDelayed(new Engine(active),48);
    }

    private record Flight(Vec3 origin,Vec3 along,Vec3 across,int count,boolean drone,long start) {
        Vec3 position(double age,int slot) {
            double s=age-98-(slot==0?0:slot==1?9:14);
            double lane=slot==0?0:slot==1?12:-12;
            return origin.add(along.scale(s*2.45)).add(across.scale(lane+4*Math.sin(.038*s)))
                    .add(0,.0015*s*s+slot*2.5,0);
        }
    }

    void render(RenderLevelStageEvent event,ClientLevel level) {
        if (active==null) return;
        var mc=Minecraft.getInstance();
        var pose=event.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        Vec3 eye=event.getCamera().getPosition();
        var glow=new GlowBatch(buffers,pose.last().pose(),eye);
        double age=level.getGameTime()-active.start+event.getPartialTick();
        for (int slot=0;slot<active.count;slot++) {
            Vec3 p=active.position(age,slot), local=p.subtract(eye);
            if (local.lengthSqr()>220*220 || local.lengthSqr()<100) continue;
            Vec3 tangent=active.position(age+.1,slot).subtract(p).normalize();
            float bank=(float)(.37*Math.sin(.038*(age-98)-slot*.36));
            pose.pushPose();
            pose.translate(local.x,local.y,local.z);
            pose.mulPose(Axis.YP.rotation((float)Math.atan2(tangent.x,tangent.z)));
            pose.mulPose(Axis.XP.rotation(-(float)Math.asin(tangent.y)));
            pose.mulPose(Axis.ZP.rotation(bank));
            FleetModels.render(active.drone?FleetFrame.DRONE:FleetFrame.INTERCEPTOR,pose,buffers,(float)age,.82f);
            pose.popPose();
            if (mc.options.particles().get()==net.minecraft.client.ParticleStatus.MINIMAL) continue;
            glow.begin(true);
            int tint=active.drone?0xFF8760:0x80DCFF;
            for (int k=0;k<10;k++) {
                var trail=active.position(age-(active.drone?1.8:3)-k*.7,slot);
                glow.halo(trail,1.3f+.1f*k,.6f,tint,.53f*(1-k/10f));
            }
            glow.end();
        }
    }

    private final class Engine extends AbstractTickableSoundInstance {
        private final Flight flight;
        Engine(Flight f) {
            super(JETS,SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            flight=f;
            attenuation=Attenuation.NONE;
            delay=0;
            var start=f.position(48,0);
            x=start.x; y=start.y; z=start.z;
            volume=.001f;
        }

        @Override public void tick() {
            var mc=Minecraft.getInstance();
            if (mc.level==null || active!=flight) { stop(); return; }
            double age=mc.level.getGameTime()-flight.start;
            Vec3 p=flight.position(age,0);
            x=p.x; y=p.y; z=p.z;
            var cam=mc.gameRenderer.getMainCamera();
            volume=cam.getFluidInCamera()!=net.minecraft.world.level.material.FogType.NONE ? 0
                    : .54f*openAir*Mth.clamp(1-(float)p.distanceTo(cam.getPosition())/196f,0,1);
        }
    }
}
