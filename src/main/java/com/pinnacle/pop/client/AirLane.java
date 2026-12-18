package com.pinnacle.pop.client;

import net.minecraft.world.phys.Vec3;

/** One stream of speeders above a street. Positions depend only on world time, so drawing and sound agree. */
record AirLane(boolean east, int road, int lane, int seed, int sign, double across, double height,
               double speed, int spacing) {
    // The last lane runs through the gate walls of the lower levels.
    private static final int[] HEIGHT = {41,68,99,130,148,172,193,215,236,263,-37};
    private static final int[] SPACING = {61,83,46,47,51,49,68,94,105,126,57};
    static final int COUNT = HEIGHT.length;

    /** Returns null where traffic is kept away from the civic precinct. */
    static AirLane of(int road, int lane, boolean east) {
        int center = road*48+24, seed = road*71 + lane*37 + (east ? 41 : 0);
        double height = HEIGHT[lane] + (east ? 0 : 9) + Math.floorMod(seed,5);
        // Reserve the big ceremonial precincts. Traffic crosses above the roofs or below the plazas.
        if (height > 0) {
            // Keep speeders out of the capital strip, boarding stairs and approach.
            if (height>=142) {
                if (!east && center>=22 && center<=120) return null;
                if (east && center>=-330 && center<=90 && height<=197+.64*Math.max(0,center+205)) return null;
            }
            if (east && Math.abs(center)<72 && height<225) return null;
            if (east && center>=-356 && center<=-124 && height<136) return null;
            if (!east && center>-72 && center<264
                    && (Math.abs(center-96)==24 ? height<100 : height<225)) return null;
        }
        int sign = (seed & 1) == 0 ? 1 : -1;
        return new AirLane(east,road,lane,seed,sign,center+sign*1.4,height,
                sign*(.46 + .09*Math.floorMod(seed,7)),SPACING[lane]);
    }

    int id(long n) { return (int)(n*739+seed*271) & 0x7fffffff; }

    double along(long n, double time) { return n*spacing + time*speed + seed*11.0 + id(n)%23; }

    /** The first vehicle that can be within range of a coordinate along the lane. */
    long first(double along, double time, double range) {
        return (long)Math.floor((along - time*speed - seed*11.0 - range)/spacing) - 1;
    }

    Vec3 position(long n, double time) {
        double a = along(n,time), y = height + .32*Math.sin(time*.052+id(n));
        return east ? new Vec3(a,y,across) : new Vec3(across,y,a);
    }

    /** Blocks per second. */
    Vec3 velocity() { return east ? new Vec3(speed*20,0,0) : new Vec3(0,0,speed*20); }
}
