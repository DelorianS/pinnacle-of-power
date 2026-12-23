package com.pinnacle.pop.client;

import java.util.WeakHashMap;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Client-only foot planner. Positions are in rig pixels, with +Z towards the tail.
 * A footprint lives in world space from touchdown through toe-off, including during turns. */
final class GroundStride {
    // Renderers and baked bones are shared between actors. Never retain the key in the value.
    private static final WeakHashMap<LivingEntity,GroundStride> ACTORS = new WeakHashMap<>();
    private final Foot[] feet = new Foot[6];
    private double x, y, z, clock = -100;
    private float cos, sin, units, speed, vx, vz, span, contact, phase, settle;
    float motion, run, beat, sway, compression, angle;

    static GroundStride sample(LivingEntity actor, float partial, float pixelsPerBlock, float cycleLength) {
        GroundStride g = ACTORS.computeIfAbsent(actor, ignored -> new GroundStride());
        partial = Mth.clamp(partial,0,1);
        double now = actor.tickCount + (double)partial;
        if (now == g.clock) return g;
        double x = Mth.lerp(partial,actor.xOld,actor.getX());
        double y = Mth.lerp(partial,actor.yOld,actor.getY());
        double z = Mth.lerp(partial,actor.zOld,actor.getZ());
        float yaw = Mth.rotLerp(partial,actor.yBodyRotO,actor.yBodyRot)*Mth.DEG_TO_RAD;
        g.advance(now,x,y,z,yaw,pixelsPerBlock,cycleLength,
                actor.onGround() && !actor.isPassenger() && !actor.isInWater() && actor.isAlive());
        return g;
    }

    private static float smooth(float t) {
        t = Mth.clamp(t,0,1);
        return t*t*(3-2*t);
    }

    void advance(double now, double px, double py, double pz, float yaw, float density,
                 float cycleLength, boolean grounded) {
        float dt = (float)(now-clock);
        float dx = (float)(px-x), dz = (float)(pz-z);
        float distance = (float)Math.hypot(dx,dz);
        boolean reset = dt<=0 || dt>4 || distance>1.25f*dt || Math.abs(py-y)>1 || units!=density;
        clock=now;
        x=px; y=py; z=pz;
        units=density;
        float nextCos=Mth.cos(yaw), nextSin=Mth.sin(yaw);
        float turn=(float)Math.hypot(nextCos-cos,nextSin-sin);
        cos=nextCos; sin=nextSin;
        if (reset || !grounded) {
            for (Foot foot:feet) if (foot!=null) foot.planted=foot.valid=false;
            speed=vx=vz=motion=run=beat=sway=compression=0;
            phase=.26f;
            span=cycleLength;
            contact=.6f;
            settle=1;
            return;
        }

        // Filter speed for posture, never for distance. Filtering distance causes a slide at stops.
        float response = 1-(float)Math.exp(-dt*.72f);
        // An in-place turn needs short steps too. Ignore tiny idle head-tracking corrections.
        float travel=Math.max(distance,Math.max(0,turn-.018f*dt)*cycleLength*.25f/units);
        speed += (travel/dt-speed)*response;
        if (distance>.00001f) {
            float blend = motion<.04f ? 1 : response;
            vx += (dx/distance-vx)*blend;
            vz += (dz/distance-vz)*blend;
        } else {
            vx*=1-response;
            vz*=1-response;
        }
        motion=smooth(speed/.075f);
        run=smooth((speed-.125f)/.16f);
        contact=.60f-.17f*run;
        span=cycleLength*(.52f+.48f*smooth(speed/.105f)+.50f*run);
        phase=Mth.frac(phase+travel*density/span);
        angle=(phase-contact*.5f)*Mth.TWO_PI;
        beat=Mth.sin(angle)*motion;
        sway=Mth.cos(angle)*motion;
        compression=motion*Mth.lerp(run,beat*beat,sway*sway);
        settle=travel<.01f*dt ? response : 0;
    }

    static final class Foot {
        private double worldX, worldY, worldZ, last = -100;
        private boolean planted, valid;
        float lateral, back, lift, roll;
    }

    Foot foot(LivingEntity actor, int index, float offset, float lateral, float back, float clearance) {
        Foot f=feet[index];
        if (f==null) feet[index]=f=new Foot();
        if (f.last==clock) return f;
        f.last=clock;
        if (motion<.002f) {
            f.planted=f.valid=false;
            f.lateral=f.back=f.roll=f.lift=0;
            return f;
        }
        float t=Mth.frac(phase+offset);
        float flight=Mth.clamp((t-contact)/(1-contact),0,1);
        float arc=Mth.sin(flight*Mth.PI);
        double baseX=x+(cos*lateral+sin*back)/units;
        double baseZ=z+(sin*lateral-cos*back)/units;
        // The toe leaves the ground going backwards, passes the other foot, then brakes before contact.
        float travel=(contact*.5f-t+smooth(flight))*span/units;
        double aimX=baseX+vx*travel, aimZ=baseZ+vz*travel;
        if (t<contact && !f.planted) {
            f.worldX=f.valid ? aimX : Mth.lerp(motion,baseX,aimX);
            f.worldZ=f.valid ? aimZ : Mth.lerp(motion,baseZ,aimZ);
            f.worldY=y;
            // One short collision probe at touchdown, never per frame or while airborne.
            if (actor!=null && actor.onGround()) {
                var hit=actor.level().clip(new ClipContext(new Vec3(f.worldX,y+.51,f.worldZ),
                        new Vec3(f.worldX,y-.51,f.worldZ),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,actor));
                if (hit.getType()==HitResult.Type.BLOCK) f.worldY=hit.getLocation().y;
            }
            f.planted=f.valid=true;
        }
        if (t>=contact) f.planted=false;
        if (f.valid && settle>0) {
            f.worldX+=(aimX-f.worldX)*settle;
            f.worldZ+=(aimZ-f.worldZ)*settle;
        }
        float hold=f.planted ? 1 : 1-smooth(flight*2);
        if (!f.valid || Math.abs(f.worldX-baseX)+Math.abs(f.worldZ-baseZ)>2) hold=0;
        float dx=(float)(Mth.lerp(hold,aimX,f.worldX)-baseX)*units;
        float dz=(float)(Mth.lerp(hold,aimZ,f.worldZ)-baseZ)*units;
        float limit=span*.36f;
        f.lateral=Mth.clamp(dx*cos+dz*sin,-limit,limit);
        f.back=Mth.clamp(dx*sin-dz*cos,-limit,limit);
        f.lift=clearance*(1+.7f*run)*arc*arc*motion
                +Mth.clamp((float)(f.worldY-y)*units,-clearance,clearance)*hold*motion;
        f.roll=motion*arc*(.10f+.34f*Mth.cos(flight*Mth.PI));
        return f;
    }
}
