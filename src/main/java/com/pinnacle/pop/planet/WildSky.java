package com.pinnacle.pop.planet;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Timetable and flight paths for scenery too large to be an entity. Everything is a pure function of
 * world time, so everyone on a server watches the same animal and nothing is saved, ticked or sent. */
public final class WildSky {
    private static long mix(long a,long b,long c) {
        long h=a*0x9E3779B97F4A7C15L ^ b*0xC2B2AE3D27D4EB4FL ^ c*0x165667B19E3779F9L;
        h=(h^h>>>30)*0xBF58476D1CE4E5B9L;
        h=(h^h>>>27)*0x94D049BB133111EBL;
        return h^h>>>31;
    }

    /** A stable value in [0,1) for one slot of a schedule. */
    public static float roll(long a,long b,long c) { return (mix(a,b,c)>>>40)/(float)(1<<24); }

    private static float smooth(float t) { t=Mth.clamp(t,0,1); return t*t*(3-2*t); }

    // ---------------------------------------------------------------- Bespin: beldon herds beyond the docks

    public static final int HERDS=6, HERD=5;
    private static final double LANE=690, DRIFT=.11;
    private static final double[][] PLACES={{0,0,0,1},{-34,9,13,.62},{31,-8,-15,.56},{52,7,11,.33},{-56,-6,-9,.29}};

    public record Drifter(Vec3 at,float yaw,float scale,float phase) {}

    /** Herds circle Cloud City past the ends of the piers. The bull leads and calves keep to the flanks. */
    public static Drifter beldon(int herd,int slot,double time) {
        var place=PLACES[slot];
        double angle=herd*Mth.TWO_PI/HERDS+(time*DRIFT+place[0])/LANE;
        float phase=herd*1.7f+slot*2.3f;
        double r=LANE+place[2]+4*Math.sin(time*.0011+phase);
        double y=219+7*Math.sin(herd*2.1)+place[1]+3.5*Math.sin(time*.0047+phase);
        return new Drifter(new Vec3(r*Math.cos(angle),y,r*Math.sin(angle)),(float)-angle,(float)place[3],phase);
    }

    // ---------------------------------------------------------------- Kamino: an aiwha pod circling the station

    public static final int POD=3, POD_PERIOD=1500, POD_FLIGHT=430;
    public static final double SEA=69.9;

    /** Ticks since this animal left the sea, or a negative value while the pod is under water. */
    public static double podAge(double time,int slot) {
        double age=time%POD_PERIOD-260-slot*23;
        return age>=0 && age<=POD_FLIGHT ? age : -1;
    }

    public static Vec3 aiwha(double time,int slot) {
        long run=(long)Math.floor(time/POD_PERIOD);
        double age=time-run*(double)POD_PERIOD-260-slot*23, u=age/POD_FLIGHT;
        double way=roll(run,7,1)<.5f ? 1 : -1;
        // The outer towers reach 113 blocks from the centre. Leave room for a wing.
        double radius=138+(slot==0 ? 0 : slot==1 ? 14 : -11);
        double angle=roll(run,7,2)*Mth.TWO_PI+way*age*.52/138;
        // Climb hard out of the swell, cruise level with the decks, then fold and dive.
        double lift=Math.pow(Math.max(0,Math.sin(Mth.clamp(u,0,1)*Math.PI)),.62);
        double out=u<0 ? u*60 : u>1 ? (1-u)*60 : 0;
        double y=SEA-5+(33+4*slot)*lift+out+1.8*Math.sin(age*.043+slot)*lift;
        return new Vec3(radius*Math.cos(angle),y,radius*Math.sin(angle));
    }

    // ---------------------------------------------------------------- Tatooine: a krayt dragon in open dunes

    public static final int WAKE=110, BREACH=156, SETTLE=70;
    public static final double KRAYT_LENGTH=47, SPAN=48;
    private static final int CELL=160, WATCH=2400;
    private static final double RISE=17, DEPTH=-15, SPEED=.74;
    private static final double TABLE_START=-90, TABLE_STEP=.5;
    private static final double[] ARC=new double[520];
    static {
        for (int i=1;i<ARC.length;i++) {
            double a=TABLE_START+(i-1)*TABLE_STEP;
            ARC[i]=ARC[i-1]+Math.hypot(TABLE_STEP,height(a+TABLE_STEP)-height(a));
        }
    }

    public record Hunt(double x,double z,double dx,double dz,long start) {}

    /** The hunt for one dune cell at this time, or null while that stretch of desert is still. */
    public static Hunt krayt(int cellX,int cellZ,long time) {
        long shift=(long)(roll(cellX,cellZ,3)*WATCH), watch=Math.floorDiv(time+shift,(long)WATCH);
        if (roll(cellX*31L+cellZ,watch,5)>.3f) return null;
        long start=watch*WATCH-shift+WAKE;
        if (time<start-WAKE || time>start+BREACH+SETTLE) return null;
        double heading=roll(cellX,cellZ^watch,11)*Mth.TWO_PI;
        return new Hunt((cellX+.15+.7*roll(cellX,watch,17))*CELL,(cellZ+.15+.7*roll(watch,cellZ,19))*CELL,
                Math.cos(heading),Math.sin(heading),start);
    }

    public static int cell(double at) { return Mth.floor(at/CELL); }

    private static double height(double d) {
        double k=(d-SPAN/2)/(SPAN/2);
        // Eases into the level run underground. A plain maximum would put a kink in the spine.
        double y=RISE*(1-k*k), above=y-DEPTH;
        return DEPTH+(above+Math.sqrt(above*above+16))/2;
    }

    /** Length of the arch above the sand. */
    public static final double ARCH=ARC[(int)((SPAN-TABLE_START)/TABLE_STEP)]-ARC[(int)(-TABLE_START/TABLE_STEP)];
    /** Ticks after the breach at which the snout goes back under. */
    public static final double DIVE=ARCH/SPEED;

    /** Distance along the arch that the snout has covered. Zero is where it breaks the sand. */
    public static double snout(double age) { return age*SPEED; }

    /** A point on the arch: x runs along the heading, y above the dunes. The spine follows this one curve. */
    public static Vec3 arch(double arc) {
        double want=arc+ARC[(int)(-TABLE_START/TABLE_STEP)];
        int lo=0, hi=ARC.length-1;
        while (hi-lo>1) { int m=(lo+hi)>>>1; if (ARC[m]<=want) lo=m; else hi=m; }
        double t=Mth.clamp((want-ARC[lo])/(ARC[hi]-ARC[lo]),0,1), d=TABLE_START+(lo+t)*TABLE_STEP;
        return new Vec3(d,height(d),0);
    }

    // ---------------------------------------------------------------- Geonosis: the rings shed

    private static final int SEASON=8400, SHOWER=1700;
    public static final int FALL=260, FALL_FLIGHT=52;

    /** Strength of the ring storm, easing in and out. Zero for most of the time. */
    public static float ringfall(double time) {
        double t=time%SEASON-1200;
        return smooth((float)(t/240))*smooth((float)((SHOWER-t)/300));
    }

    /** Bearing in radians of the fragment that reaches the ground in this slot, or NaN. */
    public static double impact(long slot) {
        return ringfall(slot*(double)FALL+FALL_FLIGHT)>.45f && roll(slot,23,1)<.72f ? roll(slot,23,2)*Mth.TWO_PI : Double.NaN;
    }

    // ---------------------------------------------------------------- Mustafar: a volcano on the horizon

    public static final int ERUPTION=3000, BLAST=880;

    /** 0 while the mountain smokes, rising sharply to 1 and then dying away. */
    public static float eruption(double time) {
        double t=time%ERUPTION-420;
        return t<0 || t>BLAST ? 0 : smooth((float)(t/26))*smooth((float)((BLAST-t)/520));
    }

    public static long blastStart(long time) { return time-time%ERUPTION+420; }

    private WildSky() {}
}
