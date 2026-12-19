package com.pinnacle.pop.planet;

import java.util.Random;

/**
 * Landmark geometry. Free of Minecraft types, so tools/preview_planets.py can draw every shape without the game.
 * Coordinates are relative to the landmark's centre. Nothing may reach further than {@link #REACH} blocks sideways,
 * which keeps every write inside the chunks a feature is allowed to touch.
 */
public final class Shapes {
    public static final int REACH = 15;

    /** Every material a landmark can ask for. PlanetLandmark maps these to block states. */
    public enum Part {
        AIR, ROCK, ROCK_BAND, SAND, BONE_X, BONE_Y, BONE_Z, MUD, MUD_TRIM, BEAM_X, BEAM_Z, POST, AWNING, AWNING_STRIPE,
        WATER, LANTERN, LOOT, HULL, HULL_DARK, RUST, GRATE, ORE, SUNSPINE,
        ICE, DEEP_ICE, SNOW, GLIMMER, PANE, BEACON, RIME,
        LOG_X, LOG_Y, LOG_Z, WOOD, MOSS, MOSS_CARPET, STONE, MOSSY, STEM, CAP, CAP_GLOW, LANTERN_FERN,
        BOARDS, RAIL, CANOPY, THATCH, BASALT, BLACKSTONE, MAGMA, CRUST, CORE
    }

    /** Landmarks with the radius of ground they need, and how uneven that ground may be. */
    public enum Kind {
        STONE_ARCH(12,9), WIND_FINS(9,6), COLOSSUS_BONES(12,4), WIND_TOWER(6,2), ORE_BARGE(12,4),
        ICE_ARCH(12,9), PRESSURE_RIDGE(10,6), CREVASSE(11,5), ICE_GROTTO(9,4), RELAY_POST(6,3),
        FALLEN_GIANT(11,4), HOLLOW_STUMP(9,4), STONE_CIRCLE(9,3), FUNGUS_GROVE(8,5), MOSS_BOULDERS(5,5),
        ICE_CATHEDRAL(14,11), FOREST_LODGE(13,5), BASALT_PIPES(13,82), FUMAROLE(10,48);

        public final int radius, unevenness;
        Kind(int radius, int unevenness) { this.radius = radius; this.unevenness = unevenness; }
    }

    public interface Canvas {
        /** Height of the first free block above the terrain, relative to the centre. */
        int ground(int x, int z);
        void set(int x, int y, int z, Part part);
    }

    private interface Skin { Part at(int x, int y, int z); }

    private final Canvas out;
    private final Random rng;
    private final int grain;

    private Shapes(Canvas out, Random rng) { this.out = out; this.rng = rng; grain = rng.nextInt(); }

    public static void build(Kind kind, Canvas out, Random rng) {
        var s = new Shapes(out,rng);
        switch (kind) {
            case STONE_ARCH -> s.arch(s.strata());
            case WIND_FINS -> s.windFins();
            case COLOSSUS_BONES -> s.bones();
            case WIND_TOWER -> s.windTower();
            case ORE_BARGE -> s.barge();
            case ICE_ARCH -> s.arch(s.glacial());
            case PRESSURE_RIDGE -> s.pressureRidge();
            case CREVASSE -> s.crevasse();
            case ICE_GROTTO -> s.grotto();
            case RELAY_POST -> s.relayPost();
            case FALLEN_GIANT -> s.fallenGiant();
            case HOLLOW_STUMP -> s.hollowStump();
            case STONE_CIRCLE -> s.stoneCircle();
            case FUNGUS_GROVE -> s.fungusGrove();
            case MOSS_BOULDERS -> s.boulders();
            case ICE_CATHEDRAL -> s.iceCathedral();
            case FOREST_LODGE -> s.forestLodge();
            case BASALT_PIPES -> s.basaltPipes();
            case FUMAROLE -> s.fumarole();
        }
    }

    // ---- shared tools

    private void set(int x, int y, int z, Part part) {
        if (Math.abs(x) <= REACH && Math.abs(z) <= REACH) out.set(x,y,z,part);
    }

    private int ground(int x, int z) {
        return out.ground(Math.max(-REACH,Math.min(REACH,x)),Math.max(-REACH,Math.min(REACH,z)));
    }

    private double range(double low, double high) { return low + rng.nextDouble()*(high-low); }

    /** Stable per-block noise in 0..1, so overlapping spheres agree about every block. */
    private double noise(int x, int y, int z) {
        int h = grain ^ x*0x9E3779B1 ^ y*0x85EBCA77 ^ z*0xC2B2AE3D;
        h = (h^h>>>15)*0x2C1B3C6D;
        h = (h^h>>>12)*0x297A2D39;
        return ((h^h>>>15)&0xFFFF)/65536.0;
    }

    private void ellipsoid(double cx, double cy, double cz, double rx, double ry, double rz, Skin skin) {
        for (int x=(int)Math.floor(cx-rx); x<=Math.ceil(cx+rx); x++)
            for (int y=(int)Math.floor(cy-ry); y<=Math.ceil(cy+ry); y++)
                for (int z=(int)Math.floor(cz-rz); z<=Math.ceil(cz+rz); z++) {
                    double a=(x-cx)/rx, b=(y-cy)/ry, c=(z-cz)/rz;
                    if (a*a+b*b+c*c <= 1 - .22*noise(x,y,z)) set(x,y,z,skin.at(x,y,z));
                }
    }

    private void ball(double x, double y, double z, double r, Skin skin) { ellipsoid(x,y,z,r,r,r,skin); }

    private static Skin only(Part part) { return (x,y,z) -> part; }

    private Skin strata() {
        int offset = rng.nextInt(7);
        return (x,y,z) -> Math.floorMod(y+offset+(noise(x>>2,0,z>>2)>.6?1:0),7) < 2 ? Part.ROCK_BAND : Part.ROCK;
    }

    private Skin glacial() {
        return (x,y,z) -> noise(x>>1,y>>1,z>>1) > .72 ? Part.DEEP_ICE : Part.ICE;
    }

    // ---- desert

    private void arch(Skin skin) {
        double yaw = range(0,Math.PI), span = range(7.5,10.5), height = range(8,13), lean = range(-2,2);
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        double left = ground((int)Math.round(-span*cos),(int)Math.round(-span*sin));
        double right = ground((int)Math.round(span*cos),(int)Math.round(span*sin));
        for (int i=0; i<=64; i++) {
            double a = Math.PI*i/64, along = Math.cos(a)*span, side = Math.sin(a)*lean;
            double rise = Math.pow(Math.sin(a),.72), foot = Math.abs(Math.cos(a));
            double base = left + (right-left)*(along/span+1)/2;
            double x = along*cos-side*sin, z = along*sin+side*cos, y = base + rise*height - .5;
            ball(x,y,z,1.55+1.75*foot*foot,skin);
            if (rise < .34) for (double down=y; down>base-4; down--) ball(x,down,z,3.1,skin);
        }
        if (skin.at(0,0,0) == Part.ICE || skin.at(0,0,0) == Part.DEEP_ICE) {
            // Icicles under the crown.
            for (int i=0; i<9; i++) {
                double at = range(-.6,.6)*span, y0 = height*Math.pow(Math.sqrt(1-at*at/span/span),.72);
                int n = 1+rng.nextInt(3), mid = (int)Math.round((left+right)/2+y0-2);
                for (int k=0; k<n; k++) set((int)Math.round(at*cos),mid-k,(int)Math.round(at*sin),Part.DEEP_ICE);
            }
        }
    }

    /** Parallel ridges carved by one prevailing wind, narrow at the waist and blunt at the upwind end. */
    private void windFins() {
        Skin skin = strata();
        double yaw = Math.PI*.22 + range(-.16,.16), cos = Math.cos(yaw), sin = Math.sin(yaw);
        int count = 3+rng.nextInt(3);
        for (int i=0; i<count; i++) {
            double side = (i-(count-1)/2.0)*4.3+range(-.7,.7), start = range(-3,3);
            double length = range(3.8,6.6), height = range(3.2,7.2), width = range(1.3,2);
            for (double t=-1; t<=1; t+=.09) {
                double along = start+t*length, x = along*cos-side*sin, z = along*sin+side*cos;
                int base = ground((int)Math.round(x),(int)Math.round(z));
                double crest = height*Math.pow(1-Math.pow((t+1)/2,1.7),.6);
                for (double y=-2; y<=crest; y+=.7) {
                    double waist = .72+.42*Math.min(1,Math.abs(y-height*.3)/(height*.34));
                    ball(x,base+y,z,Math.max(.75,width*waist*(1-.35*(t+1)/2)),skin);
                }
            }
        }
    }

    /** An unnamed giant lying on its back: spine under the sand, ribs curling up from it. */
    private void bones() {
        boolean alongX = rng.nextBoolean();
        int ribs = 5, from = -12;
        double wide = range(5,6.2), tall = range(9.5,12.5);
        Part spine = alongX ? Part.BONE_X : Part.BONE_Z, across = alongX ? Part.BONE_Z : Part.BONE_X;
        int base = ground(0,0);
        for (int a=from; a<=8; a++) {
            boneAt(alongX,a,base-1,0,spine);
            if (a%4 == 0) boneAt(alongX,a,base,0,Part.BONE_Y);
        }
        for (int i=0; i<ribs; i++) {
            int a = from+1+i*4;
            double size = .55+.45*Math.sin(Math.PI*(i+.8)/(ribs+.4));
            for (int s=-1; s<=1; s+=2) {
                // A few ribs have snapped off short.
                double end = rng.nextInt(6) == 0 ? range(1.2,1.7) : 2.55;
                for (double t=.12; t<end; t+=.06) {
                    double out = Math.sin(t)*wide*size, up = (1-Math.cos(t))*tall*size*.55;
                    boneAt(alongX,a+(int)Math.round(up*.2),base-1+(int)Math.round(up),(int)Math.round(s*out),
                            Math.abs(Math.cos(t)) > .72 ? across : Part.BONE_Y);
                }
            }
        }
        // A broad shield-shaped skull with one long nasal crest, jaw buried.
        for (int a=9; a<=14; a++) {
            double t = (a-9)/5.0, half = 3.1-1.7*t;
            int top = (int)Math.round(3.4-2.1*t);
            for (int c=-(int)half; c<=half; c++) for (int y=-1; y<=top-(Math.abs(c)>half-1?1:0); y++) {
                boolean socket = a == 11 && Math.abs(c) == 2 && y == 1 || a == 10 && Math.abs(c) == 2 && y == 1;
                if (!socket) boneAt(alongX,a,base+y,c,spine);
            }
            boneAt(alongX,a,base+top+1,0,spine);
        }
    }

    private void boneAt(boolean alongX, int along, int y, int across, Part part) {
        set(alongX ? along : across,y,alongX ? across : along,part);
    }

    /** A mud-brick wind catcher cooling a cistern: the desert's answer to a well. */
    private void windTower() {
        int base = ground(0,0), height = 11+rng.nextInt(3), side = rng.nextBoolean() ? 1 : -1;
        for (int x=-2; x<=2; x++) for (int z=-2; z<=2; z++) {
            boolean wall = Math.abs(x) == 2 || Math.abs(z) == 2, corner = Math.abs(x) == 2 && Math.abs(z) == 2;
            for (int y=-3; y<=height; y++) {
                boolean shaft = y >= height-4 && y <= height-2 && !corner && (Math.abs(x) == 1 || Math.abs(z) == 1) && wall;
                boolean door = x == 2*side && z == 0 && (y == 0 || y == 1);
                if (wall && !shaft && !door || y < 0 || y == height)
                    set(x,base+y,z,y == height || y == height-5 || y < 1 ? Part.MUD_TRIM : Part.MUD);
                else set(x,base+y,z,Part.AIR);
            }
            if (corner) set(x,base+height+1,z,Part.MUD_TRIM);
        }
        for (int y : new int[]{4,height-5}) for (int k=-1; k<=1; k+=2) {
            set(3,base+y,k,Part.BEAM_X); set(-3,base+y,k,Part.BEAM_X);
            set(k,base+y,3,Part.BEAM_Z); set(k,base+y,-3,Part.BEAM_Z);
        }
        set(-side,base,1,Part.LOOT);
        set(-side,base,-1,Part.LANTERN);
        // Shaded cistern in front of the door.
        for (int x=4; x<=8; x++) for (int z=-2; z<=2; z++) {
            boolean rim = x == 4 || x == 8 || Math.abs(z) == 2, post = (x == 4 || x == 8) && Math.abs(z) == 2;
            for (int y=-3; y<0; y++) set(x*side,base+y,z,rim || y < -2 ? Part.MUD_TRIM : Part.WATER);
            for (int y=0; y<4; y++) set(x*side,base+y,z,post ? Part.POST : Part.AIR);
            set(x*side,base+4,z,z%2 == 0 ? Part.AWNING : Part.AWNING_STRIPE);
        }
        set(3*side,base-1,0,Part.MUD_TRIM);
    }

    /** A flat ore hauler that broke its keel on landing, with its cargo half swallowed by the dune. */
    private void barge() {
        boolean alongX = rng.nextBoolean();
        int base = ground(0,0), snap = -1+rng.nextInt(4);
        for (int a=-12; a<=12; a++) {
            boolean stern = a > snap;
            if (a == snap || a == snap+1) continue;
            // Each half pitches away from the break.
            double lift = stern ? (a-snap)*.16-1.6 : (snap-a)*-.11+.4;
            int half = a < -9 ? 2+(a+12)/2 : 4, floor = base+(int)Math.round(lift);
            for (int c=-half; c<=half; c++) {
                boolean edge = Math.abs(c) == half;
                int top = edge ? 4 : 0;
                for (int y=0; y<=top; y++) {
                    double wear = noise(a,y,c);
                    if (y > 0 && wear < .17 || y == 4 && wear < .42) continue;
                    Part plate = wear > .83 ? Part.RUST : Math.floorMod(a,4) == 0 ? Part.HULL : Part.HULL_DARK;
                    boneAt(alongX,a,floor+y,c,plate);
                }
                if (!edge && y0(a,c)) boneAt(alongX,a,floor+1,c,noise(a,9,c) > .55 ? Part.ORE : Part.SAND);
            }
            if (Math.floorMod(a,4) == 0 && half == 4 && a < 9) for (int c=-3; c<=3; c++)
                if (noise(a,5,c) > .22) boneAt(alongX,a,floor+5,c,Part.GRATE);
        }
        // Wheelhouse on the stern.
        int deck = base+(int)Math.round((10-snap)*.16-1.6);
        for (int a=9; a<=12; a++) for (int c=-2; c<=2; c++) for (int y=1; y<=4; y++) {
            boolean shell = a == 9 || a == 12 || Math.abs(c) == 2 || y == 4;
            boolean gap = a == 9 && c == 0 && y < 3 || a == 12 && y == 2 && Math.abs(c) < 2;
            boneAt(alongX,a,deck+y,c,shell && !gap ? (y == 4 ? Part.HULL : Part.HULL_DARK) : Part.AIR);
        }
        boneAt(alongX,11,deck+1,1,Part.LOOT);
        for (int i=0; i<9; i++) {
            int x = rng.nextInt(23)-11, z = rng.nextInt(23)-11;
            set(x,ground(x,z),z,rng.nextInt(3) == 0 ? Part.RUST : Part.SAND);
        }
    }

    private boolean y0(int a, int c) { return noise(a>>1,7,c>>1) > .45 && a > -10 && a < 8; }

    // ---- ice

    /** Floes shoved over each other along a wandering fault. */
    private void pressureRidge() {
        double yaw = range(0,Math.PI), cos = Math.cos(yaw), sin = Math.sin(yaw), phase = range(0,6);
        for (double along=-9; along<=9; along+=2.3) {
            double side = 1.8*Math.sin(along*.35+phase);
            double cx = along*cos-side*sin, cz = along*sin+side*cos;
            double dir = yaw+range(-.5,.5)+(rng.nextBoolean() ? Math.PI/2 : -Math.PI/2);
            double pitch = range(.55,1.15), long_ = range(3.4,6.4)*(1-Math.abs(along)/24), half = range(1.5,2.6);
            int base = ground((int)Math.round(cx),(int)Math.round(cz));
            double dx = Math.cos(dir), dz = Math.sin(dir);
            for (double u=-2.6; u<=long_; u+=.45) for (double v=-half; v<=half; v+=.45) {
                double flat = u*Math.cos(pitch), up = u*Math.sin(pitch);
                int x = (int)Math.round(cx+flat*dx-v*dz), z = (int)Math.round(cz+flat*dz+v*dx);
                int y = base+(int)Math.round(up);
                if (u > long_-.9 && noise(x,y,z) > .55) continue;
                set(x,y,z,u > long_*.55 ? Part.DEEP_ICE : Part.ICE);
                set(x,y-1,z,Part.ICE);
                if (noise(x,y,z) > .62 && u < long_-1) set(x,y+1,z,Part.SNOW);
            }
        }
    }

    /** A blue split in the glacier with a floor you can walk and snow bridges across it. */
    private void crevasse() {
        double yaw = range(0,Math.PI), cos = Math.cos(yaw), sin = Math.sin(yaw), phase = range(0,6);
        int depth = 11+rng.nextInt(5), bridge = rng.nextInt(7)-3;
        for (int x=-13; x<=13; x++) for (int z=-13; z<=13; z++) {
            double along = x*cos+z*sin, side = -x*sin+z*cos+1.7*Math.sin(along*.33+phase);
            double taper = 1-along*along/156;
            if (taper <= 0) continue;
            int top = ground(x,z), floor = -(int)Math.round(depth*Math.min(1,taper*1.5));
            for (int y=Math.max(top,4); y>=floor-1; y--) {
                double half = 2.7*Math.sqrt(taper)*(.45+.55*(y-floor)/(double)Math.max(1,top-floor))+.35*noise(x>>1,y>>1,z>>1);
                double d = Math.abs(side);
                if (d > half+1.6 || y >= top && d > half) continue;
                if (y < floor) set(x,y,z,Part.DEEP_ICE);
                else if (d <= half) {
                    boolean span = y < top && y >= top-2 && Math.abs(along-bridge) < 1.7;
                    set(x,y,z,span ? Part.SNOW : Part.AIR);
                } else if (y < top-1) set(x,y,z,noise(x>>1,y>>1,z>>1) > .5 ? Part.DEEP_ICE : Part.ICE);
            }
            if (Math.abs(side) < .7 && noise(x,0,z) > .72 && taper > .3) set(x,floor,z,Part.RIME);
        }
    }

    /** A snow-backed dome hiding a lit hall of ice columns. */
    private void grotto() {
        int base = ground(0,0);
        double door = range(0,Math.PI*2);
        for (int x=-9; x<=9; x++) for (int z=-9; z<=9; z++) for (int y=-2; y<=8; y++) {
            double d = Math.sqrt(x*x+z*z+1.5*y*y)+.8*noise(x>>1,y>>1,z>>1);
            if (d > 9.2) continue;
            boolean shell = d > 7 || y < 0;
            double way = Math.abs(-x*Math.sin(door)+z*Math.cos(door)), ahead = x*Math.cos(door)+z*Math.sin(door);
            if (shell && y >= 0 && y < 4 && way < 2-y*.25 && ahead > 0) shell = false;
            if (!shell) set(x,base+y,z,Part.AIR);
            else if (y >= 0 && d > 8.2 && noise(x,y,z) > .25) set(x,base+y,z,Part.SNOW);
            else set(x,base+y,z,y == -1 && d < 7 && noise(x,3,z) > .9 ? Part.GLIMMER : noise(x,y,z) > .6 ? Part.DEEP_ICE : Part.ICE);
        }
        for (int i=0; i<6; i++) {
            double a = door+Math.PI*(.4+i*.24), r = range(3,5);
            int x = (int)Math.round(Math.cos(a)*r), z = (int)Math.round(Math.sin(a)*r), n = 1+rng.nextInt(3);
            for (int y=0; y<n; y++) set(x,base+y,z,Part.DEEP_ICE);
            for (int y=3+rng.nextInt(2); y<6; y++) set(x,base+y,z,Part.DEEP_ICE);
        }
        for (int i=0; i<10; i++) {
            int x = rng.nextInt(9)-4, z = rng.nextInt(9)-4;
            if (x*x+z*z < 20 && x*x+z*z > 2) set(x,base,z,Part.RIME);
        }
        // Lamps sit above an opaque layer, so they cannot melt the natural ice below.
        set(0,base,0,Part.DEEP_ICE);
        set(0,base+1,0,Part.RIME);
    }

    /** An abandoned survey cabin drifted in to the eaves, its signal mast still blinking. */
    private void relayPost() {
        int base = ground(0,0), side = rng.nextBoolean() ? 1 : -1;
        for (int x=-4; x<=4; x++) for (int z=-3; z<=3; z++) for (int y=-2; y<=4; y++) {
            boolean wall = Math.abs(x) == 4 || Math.abs(z) == 3, corner = Math.abs(x) == 4 && Math.abs(z) == 3;
            if (corner && y == 4) continue;
            boolean door = z == 3*side && x == 0 && (y == 0 || y == 1);
            boolean window = y == 2 && (Math.abs(z) == 3 && Math.abs(x) == 2 || Math.abs(x) == 4 && z == 0);
            if (door || !wall && y >= 0 && y < 4) set(x,base+y,z,Part.AIR);
            else if (window) set(x,base+y,z,Part.PANE);
            else set(x,base+y,z,y == 4 || y < 0 || corner ? Part.HULL_DARK : Part.HULL);
        }
        for (int x=-7; x<=7; x++) for (int z=4; z<=8; z++) {
            int drift = (int)Math.round(5.2-(z-4)*1.15-Math.abs(x)*.34+noise(x>>1,0,z>>1));
            for (int y=ground(x,-z*side)-base; y<drift; y++) set(x,base+y,-z*side,Part.SNOW);
        }
        for (int x=-4; x<=4; x++) for (int z=-3; z<=3; z++)
            if (noise(x,8,z) > .3 && (Math.abs(x) < 4 || Math.abs(z) < 3)) set(x,base+5,z,Part.SNOW);
        for (int y=5; y<=15; y++) set(3,base+y,0,Part.GRATE);
        for (int k=-2; k<=2; k++) {
            if (k != 0) { set(3+k,base+9,0,Part.GRATE); if (Math.abs(k) < 2) set(3,base+12,k,Part.GRATE); }
        }
        // Three plates tuned like petals rather than a dish.
        for (int k=-1; k<=1; k++) { set(5,base+9+k,0,Part.HULL); set(1,base+9+k,0,Part.HULL); }
        set(3,base+16,0,Part.BEACON);
        set(-3,base,-2*side,Part.LOOT);
        set(-3,base,2*side,Part.LANTERN);
        for (int z=-1; z<=1; z++) set(2,base,z,z == 0 ? Part.PANE : Part.HULL_DARK);
    }

    // ---- forest

    private void fallenGiant() {
        boolean alongX = rng.nextBoolean();
        int base = ground(0,0), flare = rng.nextBoolean() ? 1 : -1, hole = rng.nextInt(9)-4;
        Part log = alongX ? Part.LOG_X : Part.LOG_Z;
        for (int a=-12; a<=12; a++) {
            double swell = a*flare > 8 ? (a*flare-8)*.5 : 0, r = 3.5-.05*(a*flare+12)*.4+swell;
            double bow = 2.2+.25*Math.sin(a*.4);
            for (int c=-6; c<=6; c++) for (int y=-2; y<=9; y++) {
                double d = Math.hypot(c,y-bow), rough = .45*noise(a,y,c);
                if (d > r-rough) continue;
                if (Math.abs(a) == 12 && noise(a,y,c) > .55) continue;
                boolean hollow = d < r-1.35-swell*.6;
                boolean broken = y > 4 && Math.abs(a-hole) < 2.4;
                Part part = hollow || broken ? Part.AIR : swell > 0 ? Part.WOOD : log;
                boneAt(alongX,a,base+y,c,y < 0 ? Part.WOOD : part);
                if (part == log && d > r-1.2 && y > bow+1.6 && noise(a,50,c) > .42) {
                    boneAt(alongX,a,base+y,c,Part.MOSS);
                    if (noise(a,51,c) > .86 && y >= bow+2.4) boneAt(alongX,a,base+y+1,c,Part.LANTERN_FERN);
                }
            }
        }
        // Torn roots fanning out from the butt.
        for (int i=0; i<7; i++) {
            double angle = Math.PI*i/6, bend = range(-.2,.2);
            for (double t=2; t<6.2; t+=.5)
                boneAt(alongX,flare*(12+(int)(t*.3)),base+2+(int)Math.round(Math.sin(angle+bend*t)*t),
                        (int)Math.round(Math.cos(angle+bend*t)*t),Part.WOOD);
        }
    }

    /** The stump of a tree older than the forest, dry inside, with roots arching clear of the ground. */
    private void hollowStump() {
        int base = ground(0,0), door = rng.nextInt(4);
        for (int x=-5; x<=5; x++) for (int z=-5; z<=5; z++) {
            double d = Math.hypot(x,z);
            int top = 5+(int)Math.round(3.4*noise(x>>1,0,z>>1));
            for (int y=-3; y<=top; y++) {
                double r = 4.6+Math.max(0,1.2-y*.6);
                if (d > r) continue;
                boolean inside = d < 3.3 && y >= 0;
                boolean way = y >= 0 && y < 3 && d >= 3.3 && switch (door) {
                    case 0 -> z == 0 && x > 0; case 1 -> x == 0 && z > 0; case 2 -> z == 0 && x < 0; default -> x == 0 && z < 0;
                };
                set(x,base+y,z,inside || way ? Part.AIR : y == -1 && d < 3.3 ? Part.MOSS : y == top && noise(x,2,z) > .5 ? Part.MOSS : Part.LOG_Y);
            }
            // Planks of fallen bark roof over half the hollow.
            if (d < 4 && x+z > -2) set(x,base+5,z,Part.WOOD);
        }
        int n = 6+rng.nextInt(2);
        double turn = door*Math.PI/2+Math.PI/n;
        for (int i=0; i<n; i++) {
            double a = turn+Math.PI*2*i/n, reach = range(9,12.5), lift = range(2.4,4.6);
            for (double t=0; t<=1; t+=.035) {
                double r = 4+t*(reach-4), y = 2.4*(1-t)+lift*Math.sin(Math.PI*t)-2*t*t;
                int x = (int)Math.round(Math.cos(a+t*.3)*r), z = (int)Math.round(Math.sin(a+t*.3)*r);
                int foot = t > .6 ? ground(x,z) : base;
                ball(x,foot+y,z,1.35-.5*t,only(Part.WOOD));
                if (noise(x,60,z) > .6) set(x,foot+(int)Math.round(y+1.6),z,Part.MOSS_CARPET);
            }
        }
        set(-1,base,-1,Part.LOOT);
        set(1,base,-1,Part.LANTERN);
        set(-1,base,1,Part.LANTERN_FERN);
    }

    /** Seven leaning stones around a spring-green hollow. Nobody remembers who set them. */
    private void stoneCircle() {
        double turn = range(0,6);
        for (int x=-7; x<=7; x++) for (int z=-7; z<=7; z++)
            if (Math.hypot(x,z) < 6.6+noise(x,0,z)) set(x,ground(x,z)-1,z,noise(x,1,z) > .8 ? Part.MOSSY : Part.MOSS);
        for (int i=0; i<7; i++) {
            double a = turn+Math.PI*2*i/7, h = 3+rng.nextInt(4), lean = range(-.16,.2);
            int cx = (int)Math.round(Math.cos(a)*8), cz = (int)Math.round(Math.sin(a)*8), base = ground(cx,cz);
            for (int y=-2; y<=h; y++) {
                double r = y == h ? .6 : 1.15;
                ellipsoid(cx+Math.cos(a)*lean*y,base+y,cz+Math.sin(a)*lean*y,r,.9,r,
                        (x,b,z) -> noise(x,b,z) > .45 ? Part.MOSSY : Part.STONE);
            }
        }
        int mid = ground(0,0);
        for (int x=-1; x<=1; x++) for (int z=-1; z<=1; z++) set(x,mid,z,x == 0 && z == 0 ? Part.MOSSY : Part.STONE);
        set(0,mid+1,0,Part.LANTERN_FERN);
        for (int i=0; i<8; i++) {
            int x = rng.nextInt(11)-5, z = rng.nextInt(11)-5;
            if (Math.hypot(x,z) > 2 && Math.hypot(x,z) < 6) set(x,ground(x,z),z,Part.LANTERN_FERN);
        }
    }

    private void fungusGrove() {
        int n = 4+rng.nextInt(3);
        double turn = range(0,6);
        for (int i=0; i<n; i++) {
            double a = turn+i*2.4, r = i == 0 ? 0 : 3+i*.95;
            int x = (int)Math.round(Math.cos(a)*r), z = (int)Math.round(Math.sin(a)*r), base = ground(x,z);
            int tall = i == 0 ? 8+rng.nextInt(3) : 3+rng.nextInt(4), cap = i == 0 ? 4 : 2+rng.nextInt(2);
            for (int y=-1; y<tall; y++) set(x,base+y,z,Part.STEM);
            for (int cx=-cap; cx<=cap; cx++) for (int cz=-cap; cz<=cap; cz++) {
                double d = Math.hypot(cx,cz);
                if (d > cap+.35) continue;
                // Shallow parasol with a drooping rim and a lit throat.
                int y = base+tall-(d > cap-.65 ? 1 : 0);
                set(x+cx,y,z+cz,Part.CAP);
                if (d < cap*.5) set(x+cx,y+1,z+cz,Part.CAP);
                if (d > .5 && d < 1.2) set(x+cx,y-1,z+cz,Part.CAP_GLOW);
            }
        }
    }

    private void boulders() {
        int n = 2+rng.nextInt(3);
        for (int i=0; i<n; i++) {
            double x = range(-3.5,3.5), z = range(-3.5,3.5), r = range(1.2,i == 0 ? 3.2 : 2.1);
            int base = ground((int)Math.round(x),(int)Math.round(z));
            ellipsoid(x,base+r*.25,z,r,r*.8,r*range(.8,1.15),
                    (a,b,c) -> b > base+r*.5 ? (noise(a,b,c) > .3 ? Part.MOSS : Part.MOSSY) : noise(a,b,c) > .5 ? Part.MOSSY : Part.STONE);
        }
    }

    /** Leaning blue seracs. Wind scours one face and deposits a lip of snow on the other. */
    private void iceCathedral() {
        double yaw=range(0,Math.PI*2), u=Math.cos(yaw), v=Math.sin(yaw);
        for (int i=-2;i<=2;i++) {
            double along=4*i, lean=range(-2,2), spread=range(2,5);
            int cx=(int)Math.round(u*along-v*lean), cz=(int)Math.round(v*along+u*lean);
            int height=24-6*Math.abs(i)+rng.nextInt(5);
            int base=ground(cx,cz);
            for (int x=cx-7;x<=cx+7;x++) for (int z=cz-7;z<=cz+7;z++) {
                double a=(x-cx)*u+(z-cz)*v, b=(z-cz)*u-(x-cx)*v;
                if (Math.abs(a)>4 || Math.abs(b)>7) continue;
                int foot=Math.min(base-1,ground(x,z)-1);
                int last=foot-1;
                for (int y=foot;y<=base+height;y++) {
                    double t=Math.max(0,(y-base)/(double)height);
                    double facet=Math.abs(a)*1.25+Math.abs(b-t*spread);
                    double width=4.6-2*t-2.5*Math.pow(t,5);
                    if (facet>width || t>.82 && a>(1-t)*13) continue;
                    boolean vein=Math.floorMod(y+(int)Math.round(b*.6),8)==0;
                    set(x,y,z,facet<width*.45 && vein ? Part.GLIMMER :
                            vein || a<-.7 ? Part.DEEP_ICE : Part.ICE);
                    last=y;
                }
                if (last>=foot && b>0 && noise(x,0,z)<.82) set(x,last+1,z,Part.SNOW);
            }
        }
    }

    /** An old living lookout with buttress roots, a winding stair and a thatched gallery. */
    private void forestLodge() {
        int top=23+rng.nextInt(4);
        for (int i=0;i<8;i++) {
            double yaw=i*Math.PI/4+range(-.18,.18), u=Math.cos(yaw), v=Math.sin(yaw);
            double length=range(5,8);
            for (double d=2;d<length;d+=.6) {
                int x=(int)Math.round(u*d), z=(int)Math.round(v*d);
                double t=d/length;
                int y=top-7+(i%3)*2+(int)(t*t*3);
                ball(x,y,z,1.25-t*.55,only(Part.WOOD));
                if (d+1>=length) {
                    ellipsoid(x,y+1,z,4.5,2.7,4.5,only(Part.CANOPY));
                    for (int k=0;k<4;k++) set(x,y-k,z,k==3 ? Part.CAP_GLOW : Part.CANOPY);
                }
                if (d>4) {
                    int base=ground(x,z);
                    for (int j=base-1;j<=base+1;j++) set(x,j,z,Part.WOOD);
                    set(x,base+2,z,Part.MOSS);
                }
            }
        }
        for (int x=-6;x<=6;x++) for (int z=-6;z<=6;z++) {
            double d=Math.sqrt(x*x+z*z);
            if (d<2.5) {
                for (int y=ground(x,z)-1;y<top;y++) set(x,y,z,Part.LOG_Y);
                continue;
            }
            if (d>6.5) continue;
            if (d<5.7) {
                set(x,10,z,Part.BOARDS);
                if (d>4.8 && (x==0 || z==0)) {
                    for (int y=ground(x,z);y<=14;y++) set(x,y,z,Part.POST);
                    set(x,15,z,Part.CAP_GLOW);
                } else if (d>4.8 && z<=2) set(x,11,z,Part.RAIL);
            }
            int ridge=15+(int)((6.5-d)*.76);
            set(x,ridge,z,Part.THATCH);
            if (d>5.9) set(x,ridge-1,z,Part.THATCH);
            if (noise(x,ridge,z)>.64) set(x,ridge+1,z,Part.MOSS_CARPET);
        }
        ellipsoid(0,top,0,6,4,6,only(Part.CANOPY));
        // Three sides of a square spiral. Leave two blocks of headroom through the deck.
        for (int i=0;i<23;i++) {
            int x=i<7 ? -3 : i<14 ? i-10 : 4;
            int z=i<7 ? i-3 : i<14 ? 4 : 18-i;
            int y=Math.max(-1,i/2-1);
            for (int w=0;w<2;w++) {
                int a=x+(i<7 ? -w : i>=14 ? w : 0), b=z+(i>=7 && i<14 ? w : 0);
                if (w==0 || i%6==0) {
                    int support=i<6 || i%6==0 ? ground(a,b)-1 : y-1;
                    for (int j=support;j<y;j++) set(a,j,b,Part.WOOD);
                }
                set(a,y,b,Part.BOARDS);
                for (int j=1;j<=3;j++) set(a,y+j,b,Part.AIR);
            }
        }
        set(-4,11,1,Part.LOOT);
        set(-4,11,-1,Part.LANTERN);
    }

    /** Fractured columnar basalt along a curved fault, cooling from the tips inwards. */
    private void basaltPipes() {
        double yaw=range(0,Math.PI*2), u=Math.cos(yaw), v=Math.sin(yaw);
        for (int i=-5;i<=5;i++) {
            double along=i*1.9, side=3*Math.sin(i*.58);
            int cx=(int)Math.round(along*u-side*v), cz=(int)Math.round(along*v+side*u);
            int high=18-3*Math.abs(i)+rng.nextInt(6);
            int rim=ground(cx,cz)+high;
            for (int dx=-2;dx<=2;dx++) for (int dz=-2;dz<=2;dz++) {
                int x=cx+dx, z=cz+dz, d=Math.abs(dx)+Math.abs(dz);
                if (d>3) continue;
                int base=ground(x,z);
                // These slopes can rise by fifty blocks in a single chunk. Root each column
                // locally, but keep the characteristic flat steps on the crest.
                int cap=Math.max(base+2,Math.min(base+high+3,rim))-(d>=3 ? 3 : 0);
                boolean seam=noise(x,0,z)>.71;
                for (int y=base-1;y<=cap;y++) {
                    boolean hot=seam && y<base+high*.45 && y<cap-2;
                    set(x,y,z,hot ? (y==base || (y-base)%4==3 ? Part.CORE : Part.MAGMA) :
                            y==cap ? Part.CRUST : d==3 ? Part.BLACKSTONE : Part.BASALT);
                }
            }
        }
    }

    /** A luminous, solid lava plug and nested broken rims. No scheduled fluid ticks. */
    private void fumarole() {
        double radius=range(6,9), yaw=range(0,6);
        for (int x=-10;x<=10;x++) for (int z=-10;z<=10;z++) {
            double r=Math.sqrt(x*x+z*z), a=Math.atan2(z,x);
            double d=r/(radius+.7*Math.sin(5*a+yaw)+.5*Math.cos(3*a));
            if (d>1) continue;
            double ring=Math.max(0,1-Math.abs(d-.4)*1.7);
            int base=ground(x,z);
            int lip=(int)Math.round(ring*(6+2*Math.sin(a+yaw)+2*noise(x,0,z)));
            // Keep the glowing throat exposed even on the uphill side.
            int top=base+(d<.28 ? 3 : lip);
            for (int y=base-1;y<=top;y++) {
                boolean crack=Math.sin(a*7+yaw)>.91 && d<.87;
                set(x,y,z,d<.28 || crack && y==top ? (noise(x,y,z)<.35 ? Part.CORE : Part.MAGMA)
                        : y==top ? Part.CRUST : d<.59 ? Part.BASALT : Part.BLACKSTONE);
            }
        }
    }
}
