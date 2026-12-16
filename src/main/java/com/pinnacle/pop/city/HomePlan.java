package com.pinnacle.pop.city;

import java.util.ArrayList;
import java.util.List;

/**
 * The floor plans of the apartments beside the Skyport, as a pure function of position. The generator, the upgrade for
 * existing worlds, the protection rules and the offline preview all read the same plan. Blocks are written as
 * block-state strings so that nothing here needs a running game. U and V are measured from the centre of the tower lot.
 */
public final class HomePlan {
    public static final int X = 96, Z = 96;
    /** Lower Works service deck, the gallery lobby and the two penthouse decks. All are floor blocks. */
    static final int WORKS = -15, LOBBY = 84, CROWN = 142, ROOF = 167;
    static final int[] DECKS = {148, 157};
    static final int HALF = 21;

    public enum Tier { CHEAP, LUXURY }

    /** @param lot signed Z of the tower; {@code su} and {@code sv} pick the corner or side of it. */
    public record Unit(int id, Tier tier, int number, int lot, int floor, int su, int sv) {
        public int doorX() { return X + (tier == Tier.CHEAP ? 4*su : 0); }
        public int doorY() { return floor + 1; }
        public int doorZ() { return lot + sv*(tier == Tier.CHEAP ? 2 : 5); }
    }

    /** Beds and storage own block entities, so they are placed once the building stands instead of by the generator. */
    record Fitting(int u, int v, int y, String state) {}

    public static final List<Unit> UNITS = units();

    private static final String ID = "pinnacleofpower:", AIR = "minecraft:air";
    private static final String DARK = ID+"dark_panel", SILVER = ID+"titanium_panel", GOLD = ID+"gold_panel",
            AMBER = ID+"amber_windows", CYAN = ID+"cyan_sign", LIFT = ID+"transit_pad",
            TERMINAL = ID+"residence_terminal", WHITE = ID+"pale_panel", FLOOR = ID+"pale_floor",
            GLOW = ID+"glow_panel", WORN = ID+"worn_panel", RIBBED = ID+"corrugated_panel",
            CONCRETE = "minecraft:light_gray_concrete", STONE = "minecraft:polished_andesite";

    private static List<Unit> units() {
        var out = new ArrayList<Unit>();
        for (int lot : new int[]{Z, -Z}) for (int sv : new int[]{-1, 1}) for (int su : new int[]{1, -1})
            out.add(new Unit(out.size(), Tier.CHEAP, out.size()+1, lot, WORKS, su, sv));
        for (int deck : DECKS) for (int sv : new int[]{-1, 1})
            out.add(new Unit(out.size(), Tier.LUXURY, out.size()-7, -Z, deck, 0, sv));
        return List.copyOf(out);
    }

    /** Signed Z of the apartment lot under a world column, or 0. */
    public static int lot(int x, int z) {
        if (Math.abs(x-X) > HALF) return 0;
        return Math.abs(z-Z) <= HALF ? Z : Math.abs(z+Z) <= HALF ? -Z : 0;
    }

    static boolean level(int lot, int y) {
        return y >= WORKS && y <= WORKS+6 || y >= LOBBY-1 && y <= LOBBY+8 || lot < 0 && y >= CROWN && y <= ROOF;
    }

    private static int octagon(int a, int b) { return Math.max(Math.max(a,b), (a+b)*7/10); }
    private static int circle(int u, int v) { return (int) Math.sqrt(u*u+v*v); }
    /** A rounded square: long flat window walls that curve into each other. */
    private static int curve(int u, int v) {
        int a = Math.abs(u), b = Math.abs(v);
        return (int) (Math.cbrt(a*a*a+b*b*b) + 1e-9);
    }

    /** The block this plan puts here, or null where the original tower stays. */
    static String at(int lot, int u, int v, int y) {
        if (!level(lot,y)) return null;
        return y <= WORKS+6 ? works(u,v,y) : y <= LOBBY+8 ? lobby(lot,u,v,y) : crown(u,v,y);
    }

    /** Structure and rooms. Only an owner may change blocks here, and only inside their own rooms. */
    static boolean covers(int lot, int u, int v, int y) {
        if (!level(lot,y)) return false;
        return y <= WORKS+6 ? octagon(Math.abs(u),Math.abs(v)) <= 18 || at(lot,u,v,y) != null : at(lot,u,v,y) != null;
    }

    /** The apartment whose rooms contain this cell, excluding shared walls, floors and doors. */
    static Unit room(int lot, int u, int v, int y) {
        if (lot == 0 || v == 0) return null;
        int a = Math.abs(u), b = Math.abs(v);
        for (Unit unit : UNITS) {
            if (unit.lot != lot || Integer.signum(v) != unit.sv || y <= unit.floor) continue;
            if (unit.tier == Tier.CHEAP) {
                if (y <= WORKS+5 && Integer.signum(u) == unit.su && b >= 3 && octagon(a,b) <= 16) return unit;
            } else if (y <= unit.floor+7 && curve(u,v) <= 20 && circle(u,v) >= 6) return unit;
        }
        return null;
    }

    public static Unit roomAt(int x, int y, int z) {
        int lot = lot(x,z);
        return lot == 0 ? null : room(lot,x-X,z-lot,y);
    }

    private static List<int[]> terminals;

    /** World positions of every listing terminal in the plan. */
    static synchronized List<int[]> terminals() {
        if (terminals != null) return terminals;
        var out = new ArrayList<int[]>();
        for (int lot : new int[]{Z,-Z}) for (int u=-HALF; u<=HALF; u++) for (int v=-HALF; v<=HALF; v++)
            for (int y=WORKS; y<=ROOF; y++) if (TERMINAL.equals(at(lot,u,v,y))) out.add(new int[]{X+u,y,lot+v});
        return terminals = List.copyOf(out);
    }

    static Unit doorAt(int x, int y, int z) {
        for (Unit unit : UNITS)
            if (x == unit.doorX() && z == unit.doorZ() && (y == unit.doorY() || y == unit.doorY()+1)) return unit;
        return null;
    }

    /** Residents' lift: gallery lobby, lower penthouses, upper penthouses. Null when this is a public turbolift. */
    static int[] nextLift(int x, int y, int z) {
        int u = x-X, v = z+Z;
        if (y == LOBBY && u == 5 && v == 5) return new int[]{X, DECKS[0], -Z};
        if (u != 0 || v != 0) return null;
        if (y == DECKS[0]) return new int[]{X, DECKS[1], -Z};
        return y == DECKS[1] ? new int[]{X+5, LOBBY, 5-Z} : null;
    }

    private static String facing(String block, String way) { return ID+block+"[facing="+way+"]"; }
    private static String styled(String block, String way, int style) { return ID+block+"[facing="+way+",style="+style+"]"; }

    private static String door(int sv, boolean top) {
        return "minecraft:iron_door[facing="+(sv > 0 ? "south" : "north")+",half="+(top ? "upper" : "lower")
                +",hinge=left,open=false,powered=false]";
    }

    // ---- Lower Works: four flats around a corridor inside each podium. ----

    private static String works(int u, int v, int y) {
        int a = Math.abs(u), b = Math.abs(v), r = octagon(a,b), h = y-WORKS;
        if (b <= 1 && a <= 19) {
            if (a == 19) return b == 0 && h >= 1 && h <= 4 ? AIR : null;
            if (h == 0) return b == 0 ? STONE : DARK;
            if (h <= 4) return AIR;
            return h == 5 && b == 0 && a%5 == 4 ? AMBER : DARK;
        }
        if (r > 18) return null;
        boolean strip = Math.min(a,b) >= 5 && (h == 3 || h == 4);
        if (r == 18) return strip ? ID+"haze_window" : null;
        if (h == 0) {
            int grit = CityColumn.hash(u*13+5,v*29-7);
            return grit%11 == 0 ? "minecraft:cracked_deepslate_tiles" : grit%5 == 0 ? "minecraft:polished_deepslate" : "minecraft:deepslate_tiles";
        }
        if (h == 6) return DARK;
        if (r == 17) {
            if (!strip) return h <= 2 ? WORN : RIBBED;
            return h == 3 && (a*3+b)%7 == 2 ? (a%2 == 0 ? "minecraft:potted_dead_bush" : "minecraft:potted_fern") : AIR;
        }
        if (b == 2) {
            if (a == 4 && h <= 2) return door(v > 0 ? 1 : -1, h == 2);
            if (a == 6 && h == 2) return TERMINAL;
            return h <= 2 ? WORN : RIBBED;
        }
        if (a == 0) return h <= 2 ? WORN : RIBBED;
        return flat(a,b,h,u > 0 ? "east" : "west",u > 0 ? "west" : "east",
                v > 0 ? "south" : "north",v > 0 ? "north" : "south");
    }

    /** P runs away from the party wall and Q away from the corridor, so all four flats are mirror images. */
    private static String flat(int p, int q, int h, String east, String west, String south, String north) {
        if (h == 5) {
            if (q == 9) return ID+"air_duct[axis=x]";
            if ((p == 4 || p == 12) && q == 5 || (p == 3 || p == 7) && q == 13) return facing("strip_light","north");
            return p%2 == 0 ? ID+"ceiling_joist[axis=z]" : AIR;
        }
        if (p == 9 && q == 10) return ID+"air_duct[axis=y]";
        // Wall units and sink along the corridor side, facing a shelved island and its stools.
        if (q == 3 && p >= 9) {
            if (h == 1) return styled("worn_counter",south,p == 11 ? 2 : p%3 == 0 ? 3 : p%2);
            if (h == 2 && (p == 10 || p == 13 || p == 15)) return styled("countertop",south,p == 10 ? 2 : p == 13 ? 3 : 0);
            if (h == 3 && (p == 11 || p == 12)) return facing("wall_monitor",south);
            if (h == 4 && p >= 14) return styled("worn_counter",south,0);
        }
        if (q == 7 && p >= 11 && p <= 14) {
            if (h == 1) return p == 11 ? styled("worn_counter",west,3) : styled("worn_counter",south,p == 13 ? 2 : 1);
            if (h == 2 && p != 13) return styled("countertop",north,p == 11 ? 3 : p == 12 ? 1 : 0);
        }
        if (h == 1 && q == 8 && p >= 12 && p <= 14) return facing("bar_stool",north);
        // A plain table under the strip window.
        if (p == 6 && q == 13) {
            if (h == 1) return facing("work_table","north");
            if (h == 2) return styled("countertop",north,3);
        }
        if (h == 1) {
            if (q == 13 && p == 4) return facing("steel_chair",east);
            if (q == 12 && p == 8) return facing("steel_chair",west);
            if (p == 1 && q == 13 || p == 2 && q == 15 || p == 8 && q == 4) return facing("equipment_case",p == 2 ? north : east);
            if (p == 1 && q == 14) return "minecraft:cauldron";
            if (p == 1 && q == 3) return "minecraft:bookshelf";
            if (p >= 11 && p <= 13 && (q == 9 || q == 10)) return "minecraft:light_gray_carpet";
            if (p >= 2 && p <= 3 && q >= 9 && q <= 11) return "minecraft:gray_carpet";
        }
        if (h == 2 && p == 1 && q == 3) return facing("equipment_case",south);
        if (h == 3 && p == 1 && q == 7) return facing("wall_monitor",east);
        return AIR;
    }

    // ---- Gallery level: listing terminals on both towers, and the penthouse lobby. ----

    private static String lobby(int lot, int u, int v, int y) {
        int a = Math.abs(u), b = Math.abs(v), h = y-LOBBY, r = circle(u,v);
        if (a == 3 && b == 11 && h >= 1 && h <= 4) return h == 2 ? TERMINAL : h == 3 ? CYAN : GOLD;
        if (lot > 0 || r > 9) return null;
        if (h == -1) return DARK;
        if (h == 0) {
            if (u == 5 && v == 5) return LIFT;
            return r == 9 || Math.abs(u-5) <= 1 && Math.abs(v-5) <= 1 ? GOLD : Math.min(a,b) == 0 || r == 4 ? SILVER : FLOOR;
        }
        if (h == 8) return SILVER;
        if (h == 7) return r == 6 || r == 2 ? GLOW : WHITE;
        if (Math.min(a,b) <= 2) return AIR;
        if (r == 9) return h == 1 || h == 6 || Math.min(a,b) == 3 ? WHITE : "minecraft:glass";
        if (u == 6 && v == 6) return h <= 4 ? CYAN : AIR;
        if (a == 5 && b == 5 && (u < 0 || v < 0)) return h == 2 ? TERMINAL : h == 1 ? WHITE : h == 3 ? GLOW : AIR;
        if (a == 3 && b == 7 || a == 7 && b == 3) return h == 1 ? "minecraft:moss_block" : h == 2 ? "minecraft:flowering_azalea" : AIR;
        return AIR;
    }

    // ---- Skyline Penthouses: two decks on a rounded crown, two half-deck homes each. ----

    private static String crown(int u, int v, int y) {
        int r = curve(u,v);
        if (r > HALF) return null;
        if (y < DECKS[0]) {
            int reach = switch (y-CROWN) { case 0 -> 10; case 1 -> 13; case 2 -> 16; case 3 -> 18; case 4 -> 19; default -> 20; };
            return r > reach ? null : r < reach ? DARK : (y&1) == 0 ? SILVER : Math.floorMod(u+v,4) == 0 ? AMBER : STONE;
        }
        if (y == ROOF-1) return r == HALF ? GOLD : r%6 == 0 ? STONE : SILVER;
        if (y == ROOF) return r <= 14 ? r == 14 ? AMBER : DARK : null;
        int deck = y >= DECKS[1] ? DECKS[1] : DECKS[0], h = y-deck, c = circle(u,v), a = Math.abs(u), w = Math.abs(v);
        if (h == 0) {
            if (u == 0 && v == 0) return LIFT;
            return r == HALF ? SILVER : c <= 1 || c == 5 ? GOLD : FLOOR;
        }
        if (h == 8) {
            if (r == HALF) return GOLD;
            if (c == 3 || r == 20 && c > 6 || (a == 6 || a == 13 || a == 18) && w%6 == 3 && w < 18) return GLOW;
            return r == 11 || r == 17 ? CONCRETE : "minecraft:white_concrete";
        }
        if (r == HALF) return facade(u,v,a,w,h);
        if (c <= 4) return AIR;
        if (c == 5) {
            if (u == 0 && h <= 2) return door(v > 0 ? 1 : -1,h == 2);
            return a == 2 && w == 5 && h == 2 ? TERMINAL : WHITE;
        }
        if (v == 0) return h == 1 ? CONCRETE : WHITE;
        // Invisible lights keep the rooms as bright as a white interior should be. Anything can be built over them.
        if (h == 3 && (a == 3 || a == 7 || a == 14 || a == 18) && (w == 4 || w == 9 || w == 15) && r < 19) return "minecraft:light[level=15,waterlogged=false]";
        return penthouse(u,w,h,v > 0 ? "south" : "north",v > 0 ? "north" : "south");
    }

    private static String facade(int u, int v, int a, int w, int h) {
        if (h >= 2 && h <= 5) {
            boolean across = w == HALF;
            int along = across ? u : v, m = Math.abs(along);
            int lo = across ? m <= 2 ? -2 : 4 : m <= 6 ? 2 : 8;
            int hi = across ? m <= 2 ? 2 : 8 : m <= 6 ? 6 : 11;
            boolean glass = (across || a == HALF) && (across && m <= 2 || m >= lo && m <= hi);
            if (glass) {
                boolean first, last;
                if (across && m <= 2) { first = along == -2; last = along == 2; }
                else { first = along == (along > 0 ? lo : -hi); last = along == (along > 0 ? hi : -lo); }
                int corner = h == 5 ? first ? 1 : last ? 2 : 0 : h == 2 ? first ? 3 : last ? 4 : 0 : 0;
                return ID+"viewport[axis="+(across ? "x" : "z")+",corner="+corner+"]";
            }
            return CONCRETE;
        }
        return h == 1 ? WHITE : CONCRETE;
    }

    /** W runs from the party wall towards the skyline. */
    private static String penthouse(int u, int w, int h, String out, String in) {
        int a = Math.abs(u);
        if (a == 10) return (w == 4 || w == 5) && h <= 4 ? AIR : h == 1 ? CONCRETE : h == 5 ? CONCRETE : WHITE;
        if (a < 10) {
            // Built-in counters sweep along the windows and back down both side walls.
            if (w == 20) {
                if (h == 1) return styled("counter",in,a%4 == 0 ? 1 : a%4 == 2 ? 2 : 0);
                if (h == 2) return switch (u) {
                    case -7 -> styled("countertop",in,3);
                    case -4 -> styled("countertop",in,1);
                    case 2 -> styled("countertop",in,2);
                    case 5, 6 -> styled("countertop",in,0);
                    default -> AIR;
                };
            }
            if (a == 9 && w >= 13) {
                String way = u > 0 ? "west" : "east";
                if (h == 1) return styled("counter",way,w%3 == 0 ? 1 : 0);
                if (w == 13 && h <= 5) return styled("counter",way,h == 3 ? 2 : 1);
                if (h == 2 && w == 18) return styled("countertop",way,u > 0 ? 1 : 2);
                if (h == 3 && u > 0 && (w == 15 || w == 17)) return facing("wall_monitor",way);
            }
            if (u == 0 && w == 12) {
                if (h == 1) return facing("pedestal_table","north");
                if (h == 2) return styled("countertop",in,4);
                if (h == 5) return facing("bell_lamp","north");
                if (h == 7) return STONE;
            }
            if (h == 1 && w == 12 && a == 2) return facing("tulip_chair",u > 0 ? "west" : "east");
            if (h == 1 && w == 14 && u == 0) return facing("tulip_chair",in);
            if (a == 9 && w == 8) return h == 1 ? "minecraft:moss_block" : h == 2 ? "minecraft:azalea" : AIR;
            return AIR;
        }
        boolean plant = a == 17 && w == 15;
        if (plant) return h == 1 ? "minecraft:moss_block" : h == 2 ? "minecraft:flowering_azalea" : AIR;
        if (u > 0) { // Lounge
            if (u == 11 && w >= 8 && w <= 12 && h == 1)
                return "minecraft:smooth_quartz_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]";
            if (w == 1 && u >= 12 && u <= 18) {
                if (h == 1) return styled("counter",out,u%3 == 0 ? 1 : 0);
                if (h == 2 && (u == 12 || u == 18)) return styled("countertop",out,u == 12 ? 3 : 4);
                if (h == 3 && u >= 14 && u <= 16) return facing("wall_monitor",out);
            }
            if (h == 1) {
                if (u == 14 && w == 10) return facing("pedestal_table","north");
                if (u == 17 && (w == 8 || w == 12)) return facing("tulip_chair","west");
                if (u >= 12 && u <= 18 && w >= 7 && w <= 13) return "minecraft:light_gray_carpet";
            }
            return h == 2 && u == 14 && w == 10 ? styled("countertop","west",4) : AIR;
        }
        if (u == -11 && (w == 7 || w == 10)) { // Bedroom
            if (h == 1) return styled("counter","west",0);
            if (h == 2) return styled("countertop","west",w == 7 ? 3 : 4);
        }
        if (w == 1 && u <= -16 && u >= -19 && h <= 4) return h == 4 ? CONCRETE : "minecraft:bookshelf";
        if (u == -20 && w >= 2 && w <= 6) {
            if (h == 1) return styled("counter","east",w%2);
            if (h == 2 && w != 4) return w == 2 ? styled("countertop","east",2) : w == 6 ? styled("countertop","east",3) : AIR;
        }
        if (h == 1) {
            if (u == -18 && w == 4) return facing("tulip_chair","west");
            if (u <= -13 && u >= -16 && w >= 7 && w <= 10) return "minecraft:white_carpet";
        }
        return AIR;
    }

    static List<Fitting> fittings(Unit unit) {
        var out = new ArrayList<Fitting>();
        int y = unit.floor+1, su = unit.su, sv = unit.sv;
        if (unit.tier == Tier.CHEAP) {
            String way = sv > 0 ? "south" : "north";
            out.add(new Fitting(su,9*sv,y,bed("gray",way,false)));
            out.add(new Fitting(su,10*sv,y,bed("gray",way,true)));
            for (int q=5; q<=6; q++) out.add(new Fitting(su,q*sv,y,barrel(su > 0 ? "east" : "west")));
        } else {
            for (int w=8; w<=9; w++) {
                out.add(new Fitting(-12,w*sv,y,bed("white","east",false)));
                out.add(new Fitting(-11,w*sv,y,bed("white","east",true)));
            }
            for (int k=0; k<4; k++) out.add(new Fitting(-12-k%2,sv,y+k/2,barrel(sv > 0 ? "south" : "north")));
        }
        return out;
    }

    private static String bed(String color, String way, boolean head) {
        return "minecraft:"+color+"_bed[facing="+way+",occupied=false,part="+(head ? "head" : "foot")+"]";
    }
    private static String barrel(String way) { return "minecraft:barrel[facing="+way+",open=false]"; }

    private HomePlan() {}
}
