package com.pinnacle.pop.racing;

import com.pinnacle.pop.planet.TatooineTowns;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Distances along the centreline, starting eastbound at the chequered stripe. Positive lane is left. */
public final class Circuit {
    public static final int X = TatooineTowns.ESPA, Z = TatooineTowns.LATITUDE - 27;
    private static final double BEND = Math.PI*17;
    public static final double HALF = 96+BEND, LAP = 2*HALF;
    public static final int LAPS = 3;
    public static final int[] PADS = {26, 121, 173, 266};
    public static final int[] LANES = {3, -3, 3, -3};

    public record Point(double x, double z, float yaw) {
        public Vec3 world(double y) { return new Vec3(X+x+.5, y, Z+z+.5); }
    }

    public static Point point(double distance, double lane) {
        double d = (distance+LAP)%LAP;
        boolean back = d >= HALF;
        if (back) d -= HALF;
        double x, z, angle;
        if (d<48) { x=d; z=-lane; angle=0; }
        else if (d<48+BEND) {
            angle=(d-48)/17;
            x=48+(17-lane)*Math.sin(angle);
            z=-17+(17-lane)*Math.cos(angle);
        } else { x=HALF-d; z=-34+lane; angle=Math.PI; }
        return new Point(back ? -x : x, back ? -34-z : z,
                Mth.wrapDegrees((float)(-90-Math.toDegrees(angle)-(back ? 180 : 0))));
    }

    public static final class Drive {
        public double distance, lane, speed;
        public int boost, drag, gate;
        public final int engine, steering, capacitor;

        public Drive(double lane, int engine, int steering, int capacitor) {
            this.lane=lane;
            this.engine=engine;
            this.steering=steering;
            this.capacitor=capacitor;
        }

        public int target() { return gate%PADS.length; }
        public double ahead() { return (gate/PADS.length)*LAP+PADS[target()]-distance; }

        public void step(float throttle, float turn, double limit) {
            lane=Mth.clamp(lane+turn*(.26+.05*steering),-5.2,5.2);
            double cap=limit+.065*engine+(boost>0 ? .58 : 0);
            if (drag>0 || Math.abs(lane)>4.95) cap*=.55;
            double change=throttle<0 ? .16 : throttle==0 ? .05 : .065;
            speed+=Mth.clamp((throttle>0 ? cap : 0)-speed,-change,change);
            distance+=speed;
            if (boost>0) boost--;
            if (drag>0) drag--;
            if (ahead()<=0) {
                double offset=lane*Integer.signum(LANES[target()]);
                if (offset>=1.5) boost=22+4*capacitor;
                else if (offset<=-1.5) { drag=16; boost=0; }
                gate++;
            }
        }
    }
    private Circuit() {}
}
