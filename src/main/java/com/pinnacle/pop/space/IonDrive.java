package com.pinnacle.pop.space;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The server owns the capacitor. The pilot integrates movement like a vanilla boat. */
public final class IonDrive {
    public static final int FULL = 100, ACTIVE = 128, LOCKED = 256, ORBIT = 512;
    private int energy = FULL, delay;
    private boolean firing, locked;

    public boolean tick(boolean requested) {
        firing = requested && !locked && energy > 0;
        if (firing) {
            energy = Math.max(0, energy - 2);
            delay = 18;
            if (energy == 0) locked = true;
        } else if (delay > 0) delay--;
        else {
            energy = Math.min(FULL,energy+1);
            if (energy >= 40) locked = false;
        }
        return firing;
    }

    public int status() {
        return energy | (firing ? ACTIVE : 0) | (locked ? LOCKED : 0);
    }

    public void save(CompoundTag tag) {
        tag.putInt("IonCharge",energy);
        tag.putInt("IonDelay",delay);
        tag.putBoolean("IonLocked",locked);
    }

    public void load(CompoundTag tag) {
        energy = tag.contains("IonCharge") ? Mth.clamp(tag.getInt("IonCharge"),0,FULL) : FULL;
        delay = Mth.clamp(tag.getInt("IonDelay"),0,18);
        locked = energy == 0 || tag.getBoolean("IonLocked");
        firing = false;
    }

    public static Vec3 velocity(Vec3 v,float yaw,float pitch,float forward,float strafe,boolean lift,
                                boolean braking, boolean heavy,boolean orbit,boolean boost) {
        return velocity(v,yaw,pitch,forward,strafe,lift,braking,heavy,orbit,boost,0);
    }

    public static Vec3 velocity(Vec3 v,float yaw,float pitch,float forward,float strafe,boolean lift,
                                boolean braking,boolean heavy,boolean orbit,boolean boost,float roll) {
        Vec3 nose = Vec3.directionFromRotation(pitch,yaw);
        Vec3 port = Vec3.directionFromRotation(0,yaw-90);
        Vec3 up = new Vec3(0,1,0);
        if (roll != 0) {
            // Rotate local jets before pitching and yawing the ship.
            port = new Vec3(1,0,0).zRot(-roll*Mth.DEG_TO_RAD).xRot(-pitch*Mth.DEG_TO_RAD).yRot(-yaw*Mth.DEG_TO_RAD);
            up = nose.cross(port);
        }
        return velocity(v,nose,port,up,forward,strafe,lift,braking,heavy,orbit,boost);
    }

    public static Vec3 velocity(Vec3 v, org.joml.Quaternionfc attitude, float forward, float strafe, boolean lift,
                                boolean braking, boolean heavy, boolean orbit, boolean boost) {
        return velocity(v,FlightAttitude.rotate(attitude,new Vec3(0,0,1)),FlightAttitude.rotate(attitude,new Vec3(1,0,0)),
                FlightAttitude.rotate(attitude,new Vec3(0,1,0)),forward,strafe,lift,braking,heavy,orbit,boost);
    }

    private static Vec3 velocity(Vec3 v, Vec3 nose, Vec3 port, Vec3 up, float forward, float strafe, boolean lift,
                                 boolean braking, boolean heavy, boolean orbit, boolean boost) {
        double along = v.dot(nose);
        // Back thrust brakes all axes first. Opposing thrust keys hold a precise hover.
        if (braking || forward < 0 && along > .09) {
            return v.lengthSqr() < .0025 ? Vec3.ZERO : v.scale(heavy ? .71 : .61);
        }
        boolean thrust = forward > 0;
        double cruise = (orbit ? 2.34 : 1.78) * (heavy ? .92 : 1);
        double limit = boost && thrust ? (orbit ? 3.78 : 3.18) * (heavy ? .96 : 1) : cruise;
        double damping = heavy ? .075 : .105;
        double drag = thrust ? damping : orbit ? .051 : .093;
        // Vectoring trims lateral slip in a bank, with some inertia retained in vacuum.
        Vec3 slip = v.subtract(nose.scale(along));
        Vec3 next = v.scale(1-drag);
        if (thrust) next = next.subtract(slip.scale(orbit ? .08 : .15));
        double accel = forward < 0 ? .054 : limit*damping;
        if (boost && thrust && along < limit*.8) accel *= 1.45;
        next = next.add(nose.scale(forward*accel)).add(port.scale(strafe*(heavy?.071:.102)))
                .add(up.scale(lift ? (heavy?.115:.15) : 0));
        // Bleed off a boost smoothly. Keep the hard cap below vanilla's velocity packet limit.
        double cap = Math.min(3.8,Math.max(limit,v.length()-.12));
        return next.lengthSqr() > cap*cap ? next.normalize().scale(cap) : next;
    }
}
