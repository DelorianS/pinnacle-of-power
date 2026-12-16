package com.pinnacle.pop.city;

import com.pinnacle.pop.smuggling.Ports;
import com.pinnacle.pop.smuggling.SmugglingRegistry;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;

/** Cross sections of Galactic City. All distances are in blocks, with Y 84 as the civic datum. */
final class CityColumn {
    static final int MIN = -64, DEPTH = 384;
    static final int PORTAL_X = 96;
    static final int PORTAL_Z = -240;
    static final int PORTAL_RADIUS = 114;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState DARK = Coruscant.DARK.get().defaultBlockState();
    private static final BlockState SILVER = Coruscant.TITANIUM.get().defaultBlockState();
    private static final BlockState GOLD = Coruscant.GOLD.get().defaultBlockState();
    private static final BlockState AMBER = Coruscant.AMBER.get().defaultBlockState();
    private static final BlockState ICE = Coruscant.ICE.get().defaultBlockState();
    private static final BlockState NIGHT = Coruscant.NIGHT.get().defaultBlockState();
    private static final BlockState CYAN = Coruscant.CYAN.get().defaultBlockState();
    private static final BlockState ROSE = Coruscant.ROSE.get().defaultBlockState();
    private static final BlockState EMBER = Coruscant.EMBER.get().defaultBlockState();
    private static final BlockState WHITE = Blocks.SMOOTH_QUARTZ.defaultBlockState();
    private static final BlockState SAND = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
    private static final BlockState BRONZE = Blocks.CUT_COPPER.defaultBlockState();
    private static final BlockState SLATE = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState SMOKE = Blocks.CYAN_TERRACOTTA.defaultBlockState();
    private static final BlockState FOOT = Blocks.DEEPSLATE_TILES.defaultBlockState();
    private static final BlockState LAMP = Blocks.SEA_LANTERN.defaultBlockState();
    private static final BlockState RED = Blocks.RED_CONCRETE.defaultBlockState();
    private static final BlockState STONE = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState GREEN = Blocks.MOSS_BLOCK.defaultBlockState();

    private static final BlockState GLASS = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
    private static final BlockState FLUTED = Blocks.QUARTZ_PILLAR.defaultBlockState();
    private static final BlockState CUT = Blocks.CUT_SANDSTONE.defaultBlockState();
    private static final BlockState COPPER = Blocks.WAXED_CUT_COPPER.defaultBlockState();
    private final boolean legacy, homes;

    CityColumn() { this(false); }
    CityColumn(boolean legacy) { this(legacy,!legacy); }
    /** {@code homes} adds the apartments. Upgrades compare against the towers as they were without them. */
    CityColumn(boolean legacy, boolean homes) { this.legacy = legacy; this.homes = homes; }

    private final BlockState[] blocks = new BlockState[DEPTH];
    private int x, z;

    private void set(int y, BlockState state) {
        if (y >= MIN && y < MIN + blocks.length) blocks[y - MIN] = state;
    }

    private void fill(int bottom, int top, BlockState state) {
        int lo = Math.max(MIN, bottom);
        int hi = Math.min(MIN + blocks.length - 1, top);
        if (hi >= lo) Arrays.fill(blocks, lo - MIN, hi - MIN + 1, state);
    }

    static int hash(int a, int b) {
        int v = a * 0x6a09e667 + b * 0x3c6ef373 + 0x510e527f;
        v = (v ^ (v >>> 16)) * 0x7feb352d;
        v = (v ^ (v >>> 15)) * 0x846ca68b;
        return (v ^ (v >>> 16)) & 0x7fffffff;
    }

    static int district(int x, int z) { return hash(Math.floorDiv(x,192),Math.floorDiv(z,192)) % 3; }

    private static int octagon(int a, int b) {
        return Math.max(Math.max(a,b), (a+b)*7/10);
    }

    private static int radius(int a, int b) { return (int)Math.sqrt(a*a+b*b); }

    BlockState[] build(int wx, int wz) { return build(wx,wz,true); }

    BlockState[] build(int wx, int wz, boolean market) { return build(wx,wz,market,true); }

    /** Only columns outside the solid lower blocks can differ between the bare and furnished streets. */
    static boolean street(int x, int z) {
        return Math.max(Math.abs(Math.floorMod(x+24,48)-24),Math.abs(Math.floorMod(z+24,48)-24)) >= 19;
    }

    BlockState[] build(int wx, int wz, boolean market, boolean lived) {
        Arrays.fill(blocks,AIR);
        x = wx;
        z = wz;
        int i = Math.floorDiv(x+24,48), j = Math.floorDiv(z+24,48);
        int u = x-i*48, v = z-j*48;
        int a = Math.abs(u), b = Math.abs(v);
        int edge = Math.max(a,b), line = Math.min(a,b);
        int lot = hash(i,j);
        boolean capitol = i >= -1 && i <= 5 && Math.abs(j) <= 1;
        int px = x - PORTAL_X, pz = z - PORTAL_Z;
        if (Math.abs(px)<=PORTAL_RADIUS && Math.abs(pz)<=PORTAL_RADIUS
                && px*px+pz*pz<=PORTAL_RADIUS*PORTAL_RADIUS) {
            portal(px, pz, Math.hypot(px,pz));
            return blocks;
        }
        streets(edge,line,lot);
        if (lived) undercity(i,j,u,v,edge,line,lot);
        if (capitol) {
            if (i <= 1) senate();
            else if (i >= 3) {
                if (legacy) legacyTemple();
                else temple();
            }
            else {
                port();
                lift(Math.abs(u), Math.abs(Math.abs(z)-26));
            }
        } else {
            towers(i,j,u,v,lot);
            if (lived) festoon(i,j,u,v,edge,line);
            lift(Math.abs(u-20),b);
        }
        if (market && Math.abs(x-96)<=13 && Math.abs(z)>=35 && Math.abs(z)<=56)
            bazaar(Math.abs(x-96), Math.abs(z));
        int tower = homes ? HomePlan.lot(x,z) : 0;
        if (tower != 0) apartments(tower);
        return blocks;
    }

    private void apartments(int lot) {
        int dx = x-HomePlan.X, dz = z-lot;
        for (int y = HomePlan.WORKS; y <= HomePlan.ROOF; y++) {
            String plan = HomePlan.at(lot,dx,dz,y);
            if (plan != null) set(y,Furnishings.state(plan));
        }
    }

    private void lift(int a, int b) {
        if (a>1 || b>1) return;
        for (int y : new int[]{-58,-15,84}) {
            set(y,a+b==0 ? Coruscant.LIFT.get().defaultBlockState() : GOLD);
            fill(y+1,y+4,AIR);
            if (a==1 && b==1) {
                fill(y+1,y+3,DARK);
                set(y+3,CYAN);
            }
        }
    }

    private void streets(int edge, int line, int lot) {
        set(MIN,Blocks.BEDROCK.defaultBlockState());
        fill(-63,-59,FOOT);
        set(-58,edge == 20 ? GOLD : edge == 24 && line%6 < 3 ? STONE : edge < 19 ? SLATE : DARK);
        int r = octagon(edge,line);
        if (r <= 19) {
            fill(-57,-15, r < 18 ? FOOT : DARK);
            for (int y = -54; y < -19; y += 6) {
                fill(y,y+1,line%6 == 0 ? SMOKE : (lot + y + line/3)%4 == 0 ? AMBER : NIGHT);
                if (line%12 < 2 && r == 19) set(y+2,ROSE);
            }
            fill(-19,-17,SLATE);
            set(-16,serviceDeck(edge,line));
        }
        if (r == 20 && line%6 == 0) {
            fill(-57, -15, STONE);
            set(-52,AMBER);
        }
        if (r <= 21) {
            set(-51,line%9 == 1 ? AMBER : DARK);
            fill(-18,-16,DARK);
            set(-15,r == 21 ? GOLD : SLATE);
        }
        // Lower service decks, overhead rails and footbridges. Tall open slots between them
        // allow a ship to descend from the daylight plazas to the street grid.
        if (line <= 4 && edge >= 16) {
            fill(-19,-17,line == 4 ? SMOKE : DARK);
            set(-16,line == 3 ? AMBER : SLATE);
            set(-15,line == 3 ? GOLD : STONE);
            if (line == 4) set(-14, edge%6 == 0 ? LAMP : DARK);
        }
        if (line >= 20 && line <= 21 && edge >= 21) {
            fill(-57,14,DARK);
            for (int y = -53; y <= 14; y += 9) set(y,ICE);
        }
        if (edge == 21 || edge == 22) {
            set(11,SLATE);
            set(12,edge == 22 ? GOLD : DARK);
            set(13,edge == 22 ? AMBER : STONE);
        }
    }

    /** Street furniture for the lower levels: traffic bores, wiring, neon and clutter along the walls. */
    private void undercity(int i, int j, int u, int v, int edge, int line, int lot) {
        int grit = hash(x*31+7,z*17-3);
        if (line >= 20 && edge >= 21) {
            // Openings through the gate walls carry the low speeder lanes in both directions.
            fill(-40,-22,AIR);
            set(-41,GOLD);
            set(-21,AMBER);
            return;
        }
        if (edge >= 21 && edge < 24) {
            if (grit%9 == 0) set(-58,Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState());
            else if (grit%29 == 0) set(-58,Blocks.BLACK_CONCRETE.defaultBlockState());
            else if (grit%37 == 0) set(-57,Blocks.MOSS_CARPET.defaultBlockState());
        }
        if (edge != 20 || line > 9 || line%6 == 0) return;
        boolean acrossX = Math.abs(u) > Math.abs(v);
        int face = acrossX ? (u > 0 ? 0 : 1) : v > 0 ? 2 : 3;
        int side = (acrossX ? v : u) > 0 ? 1 : -1;
        if (StreetMarks.lift(i,j,face) && line < 6) return;
        int bay = StreetMarks.bay(i,j,face,side);
        var glow = switch ((bay>>19)%3) { case 0 -> ROSE; case 1 -> CYAN; default -> EMBER; };
        set(-52,cable(acrossX ? net.minecraft.core.Direction.Axis.Z : net.minecraft.core.Direction.Axis.X));
        if (line > 6) {
            if (grit%4 == 0) set(-57,Blocks.MOSS_CARPET.defaultBlockState());
            return;
        }
        boolean painted = StreetMarks.painted(i,j,face,side);
        // Tubes set into the ledge wash the wall below.
        if (line == 3 && (painted || (bay>>21 & 1) == 0)) set(-51,glow);
        if (!painted) clutter((bay>>3)%5,line,glow);
    }

    private static BlockState cable(net.minecraft.core.Direction.Axis axis) {
        return Blocks.CHAIN.defaultBlockState().setValue(net.minecraft.world.level.block.ChainBlock.AXIS,axis);
    }

    private void clutter(int kind, int line, BlockState glow) {
        switch (kind) {
            case 0 -> { // Stacked freight and a catch basin.
                if (line <= 2) fill(-57,line == 1 ? -56 : -57,Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState());
                if (line == 4) set(-57,Blocks.CAULDRON.defaultBlockState());
            }
            case 1 -> { // Vending cabinets.
                if (line == 2 || line == 4) {
                    fill(-57,-54,DARK);
                    fill(-56,-55,glow);
                }
                if (line == 3) set(-57,Blocks.RED_CARPET.defaultBlockState());
            }
            case 2 -> { // Skips with closed lids and a bag that missed.
                if (line >= 2 && line <= 4) {
                    set(-57,Blocks.GRAY_CONCRETE.defaultBlockState());
                    set(-56,Blocks.IRON_TRAPDOOR.defaultBlockState());
                }
                if (line == 5) set(-57,Blocks.BLACK_WOOL.defaultBlockState());
            }
            case 3 -> { // Exposed risers around a corroded tank.
                if (line%2 == 1) fill(-57,-53,Blocks.DEEPSLATE_TILE_WALL.defaultBlockState());
                if (line == 2) {
                    fill(-57,-56,Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState());
                    set(-55,Blocks.IRON_TRAPDOOR.defaultBlockState());
                }
            }
            default -> { // Bedding under a tarpaulin.
                if (line <= 4) set(-54,(line%2 == 0 ? Blocks.BLUE_WOOL : Blocks.CYAN_WOOL).defaultBlockState());
                if (line == 1 || line == 2) set(-57,Blocks.BROWN_CARPET.defaultBlockState());
                if (line == 4) {
                    set(-57,Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState());
                    set(-56,Blocks.SOUL_LANTERN.defaultBlockState());
                }
            }
        }
    }

    /** Lantern strings cross some streets above the service deck. Both halves share the road's hash. */
    private void festoon(int i, int j, int u, int v, int edge, int line) {
        if (line != 8 || edge < 19) return;
        boolean acrossX = Math.abs(u) > Math.abs(v);
        int road = acrossX ? (u > 0 ? i+1 : i) : v > 0 ? j+1 : j;
        if (acrossX ? StreetMarks.reserved(road-1,j) || StreetMarks.reserved(road,j)
                : StreetMarks.reserved(i,road-1) || StreetMarks.reserved(i,road)) return;
        int key = hash(road*2+(acrossX ? 9001 : 9000),(acrossX ? j : i)*2+((acrossX ? v : u) > 0 ? 1 : 0));
        if (key%3 != 0) return;
        set(-8,cable(acrossX ? net.minecraft.core.Direction.Axis.X : net.minecraft.core.Direction.Axis.Z));
        if (edge%2 == 0) set(-9,(edge == 22 ? Blocks.SOUL_LANTERN : Blocks.LANTERN).defaultBlockState()
                .setValue(net.minecraft.world.level.block.LanternBlock.HANGING,true));
    }

    private BlockState serviceDeck(int edge, int line) { return line%5 == 0 || edge == 19 ? DARK : STONE; }

    // The district and height bonus are constant across a 48 x 48 lot.
    private int lastLotX = Integer.MIN_VALUE, lastLotZ, lastHeight;

    private int towerHeight(int i,int j,int region,int lot) {
        if (i==lastLotX && j==lastLotZ) return lastHeight;
        int height = 101 + (lot>>11)%101 + (region == 0 ? 30 : 0);
        if (lot%9 == 0) height = 241 + (lot>>14)%31;
        if (lot%7 == 0) height = 93 + (lot>>4)%29;
        double coreDist = Math.hypot(i * 48 - 96, j * 48);
        double portalDistLot = Math.hypot(i * 48 - PORTAL_X, j * 48 - PORTAL_Z);
        if (coreDist >= 240.0 && portalDistLot >= 155.0) {
            int distBoost = (int) Math.min(92.0, (coreDist - 220.0) * 0.22);
            height += distBoost;
            if (lot % 5 == 0) height += 28;
            if (lot % 11 == 0) height = Math.max(height, 274 + (lot >> 13) % 24);
        }
        lastLotX=i;
        lastLotZ=j;
        lastHeight=Math.min(height,294);
        return lastHeight;
    }

    private void towers(int i, int j, int u, int v, int lot) {
        int a = Math.abs(u), b = Math.abs(v), r = octagon(a,b);
        int line = Math.min(a,b), edge = Math.max(a,b);
        int region = district(i*48,j*48);
        BlockState metal = switch (lot % 7) {
            case 0 -> GOLD;
            case 1,2 -> STONE;
            case 3 -> SMOKE;
            case 4 -> region == 1 ? BRONZE : WHITE;
            default -> SILVER;
        };
        BlockState neon = switch ((lot/7)%3) { case 0 -> ROSE; case 1 -> CYAN; default -> EMBER; };
        int podium = 31 + (lot>>9)%39;
        if (r <= 18) {
            fill(-14,podium,DARK);
            if (r >= 17) {
                for (int y=-12; y < podium-3; y+=5) {
                    fill(y,y+2,line%6 < 2 ? metal : windows(lot,y,line));
                    if (y % 3 == 0) set(y+3,SMOKE);
                }
                if (line == 7 || line == 8) fill(-14,podium,metal);
            }
            fill(podium-2,podium-1,metal);
            set(podium,r > 16 || line%9 == 0 ? DARK : STONE);
        }
        if (r == 19 && edge == 19 && line < 11) {
            fill(-14,podium,line%5 == 0 ? SMOKE : AIR);
            for (int y = -8; y < podium; y+=15) {
                set(y,line == 0 ? LAMP : metal);
                set(y+1,DARK);
            }
            // Hanging signs on recessed retail fronts.
            if (line >= 4 && line <= 6) {
                fill(17,31,DARK);
                if (line == 5) fill(18,30,neon);
            }
        }
        if (r <= 20 && r > 18) {
            set(podium-1,DARK);
            set(podium,r == 20 && line%7 == 0 ? ICE : metal);
        }

        int form = (lot>>5)%8;
        int height = towerHeight(i,j,region,lot);
        // Frame the ceremonial vista with paired needle towers beyond the two landmarks.
        if (i >= -1 && i <= 5 && Math.abs(j) == 2) {
            height = (i%2 == 0 ? 142 : 238) + (lot>>6)%24;
            form = (i%2 == 0 ? 2 : 0);
        }
        if ((i == -2 || i == 6) && Math.abs(j) <= 1) {
            height = j == 0 ? 157 : 259;
            form = j == 0 ? 1 : 0;
        }

        int dx = u - ((lot>>7)%5 - 2), dz = v - ((lot>>15)%5 - 2);
        if ((lot & 8) == 0) { int swap=dx; dx=dz; dz=swap; }
        // Twin masts, tapered drums, chamfered slabs, fluted and stepped office blocks.
        if (form == 3) {
            tower(dx+(dx<0 ? 9 : -9),dz,podium,dx<0 ? height : height-17,7,1,lot,metal,neon);
            if (Math.abs(dz) <= 2 && Math.abs(dx) <= 8) bridge(height-26,Math.abs(dz),dx);
        } else {
            int width = 10 + (lot>>2)%6;
            tower(dx,dz,podium,height,width,form,lot,metal,neon);
        }
        // Outboard antenna stacks and lift shafts against the podium.
        if (a >= 11 && a <= 14 && b >= 11 && b <= 14) {
            int cap = podium+6+hash(i+Integer.signum(u),j+Integer.signum(v))%25;
            fill(podium+1,cap, a == 11 || b == 11 ? DARK : metal);
            set(cap-3,ICE);
            set(cap,DARK);
        }

        // A lit public gallery runs through each otherwise closed office tower.
        if (line <= 3) {
            bridge(84,line,edge);
            if (line < 3) fill(85,90,AIR);
            if (edge<=12) {
                if (line==3) {
                    fill(85,90,edge%6<2 ? metal : NIGHT);
                    if (edge==9) fill(86,89,neon);
                }
                if (!legacy && line==2) set(90,SlopeBlock.state(Coruscant.CARBON_SLOPE.get(),
                        a>b ? (v>0 ? Direction.SOUTH : Direction.NORTH) : (u>0 ? Direction.EAST : Direction.WEST),true));
                set(91,line==1 && edge%4<2 ? ICE : DARK);
                set(92,metal);
            }
            if (edge >= 9 && ((a>b ? j : i)&3) == 1 && line <= 2) {
                bridge(121,line,edge);
                if (edge == 10 && line == 2) fill(podium,118,SILVER);
                if (edge >= 22 && (a>b ? i>=-2 && i<=6 && Math.abs(j)<=1 : Math.abs(j)<=2 && i>=-1 && i<=5)) {
                    if (line==2) fill(85,118,DARK);
                    if (edge==24 || edge==23) set(122,line==0 ? LAMP : SILVER);
                }
            }
        }
    }

    private BlockState windows(int lot, int floor, int bay) {
        int n = hash(lot + floor,bay/3);
        if (n%5 < 2) return NIGHT;
        return ((lot & 1) == 0) ^ (n%7 == 0) ? AMBER : ICE;
    }

    private void bridge(int y, int side, int along) {
        int width = y == 84 ? 3 : 2;
        fill(y-3,y-1,side == width ? SILVER : DARK);
        set(y,side == width-1 ? GOLD : STONE);
        if (side == width) {
            set(y-2,along%8 < 2 ? AMBER : DARK);
            set(y+1,along%7 == 0 ? LAMP : SMOKE);
        }
    }

    // Reuse a cross section for adjacent columns in the same tower. Each chunk
    // or DH task owns its own builder, so the cache never crosses worker threads.
    private final byte[] widths = new byte[DEPTH];
    private final boolean[] terraces = new boolean[DEPTH];
    private int lastRise, lastWidth, lastForm, lastPeriod;

    private void prepareTower(int rise, int width, int form, int period) {
        if (lastRise==rise && lastWidth==width && lastForm==form && lastPeriod==period) return;
        lastRise=rise;
        lastWidth=width;
        lastForm=form;
        lastPeriod=period;
        for (int t=1; t<=rise; t++) {
            int w = switch (form) {
                case 0 -> width - (width-3)*t*t/(rise*rise);
                case 1 -> width - (t*3/rise) + (rise-t<12 ? 2 : 0);
                case 2,4 -> width - (t*3/rise)*2;
                case 5 -> width - (t*4/rise);
                case 6 -> width - (t*6/rise);
                default -> width - (t*2/rise)*3;
            };
            boolean terrace = t%(period*5) < 2 || rise-t < 3;
            if (terrace) w++;
            widths[t]=(byte)w;
            terraces[t]=terrace;
        }
    }

    private void tower(int dx, int dz, int base, int top, int width, int form, int lot,
                       BlockState metal, BlockState neon) {
        int a = Math.abs(dx), b = Math.abs(dz);
        int r = switch (form) {
            case 0,1 -> radius(a,b);
            case 2 -> Math.max(a,b*3/2);
            case 4 -> octagon(a*3/2,b);
            case 5 -> Math.max(a,b);
            case 6 -> octagon(a,b) + (Math.min(a,b)<3 ? 2 : 0);
            default -> octagon(a,b);
        };
        // Include the extra terrace/rib block and the projecting crown of round towers.
        if (r > width + (form==1 ? 3 : 2)) return;
        int span = Math.max(a,b), bay = Math.min(a,b);
        boolean rib = switch (form) {
            case 0,1 -> bay <= 1 || Math.abs(a-b)<=1;
            case 4,6 -> bay%4 == 0;
            default -> bay == 0 || bay%7 == 4 || a == b;
        };
        int period = 4 + lot%3;
        int rise = top-base;
        prepareTower(rise,width,form,period);
        for (int y = base+1; y<=top; y++) {
            int t = y-base;
            int w = widths[t];
            int floor = t%period;
            boolean terrace = terraces[t];
            if (r > w+1) continue;
            if (r == w+1) {
                if (rib && form!=1) set(y, t%23==0 ? GOLD : metal);
                continue;
            }
            if (r < w-1) {
                // Closed shells with structural floor plates.
                if (floor == 0 || y==top || r < 2) set(y,SLATE);
                continue;
            }
            BlockState wall = floor == 0 ? metal : DARK;
            if (terrace) wall = t%5 == 0 ? GOLD : metal;
            else if (rib) wall = metal;
            else if (floor == 1 || floor == 2) wall = windows(lot,t/period,bay);
            else if (floor == 3 && period>4) wall = SMOKE;
            if (form == 0 && top-y<10) wall = rib ? GOLD : DARK;
            if (r == w && (form == 5 || form == 4) && bay == 2 && top-y > 8 && t%29 < 20) wall = neon;
            set(y,wall);
        }
        // Crown, navigation light and distinct communications arrays.
        if (r <= 3) {
            int cap = top + (form==0 ? 19 : 5);
            fill(top+1,cap,r == 3 ? metal : DARK);
            set(cap-2,AMBER);
            set(cap,GOLD);
            if (span <= 1) {
                int antenna = cap + 3 + ((lot>>4)%17);
                fill(cap+1,antenna,SMOKE);
                if (span == 0) {
                    fill(antenna+1,antenna+4,SILVER);
                    set(antenna+5,EMBER);
                }
            }
        }
        if (form != 0 && a == 4 && b == 0) {
            fill(top+1,top+7,metal);
            set(top+8,ICE);
        }
    }

    private void plaza(int a, int b, int r) {
        int lane = Math.min(a,b);
        int edge = Math.max(a,b);
        if (r < 60 || lane <= 6 || edge <= 67) {
            if (r <= 48 || lane <= 4 || (a%16 < 6 && b%16 < 6)) {
                fill(-14,78,DARK);
                for (int y = -10; y < 77; y+=7) set(y, lane%7 < 3 ? AMBER : NIGHT);
            }
            fill(79,82,SLATE);
            set(80,lane%5 == 0 ? DARK : ICE);
            set(83,GOLD);
            set(84,lane==5 || r==61 || r==62 ? GOLD : lane==0 || r%12==0 ? SILVER :
                    (lane/4 + edge/4)%2==0 ? STONE : SMOKE);
            if (lane == 6 && edge%9 == 1) set(84,LAMP);
            if (edge == 67 && lane>6) set(85,lane%9==0 ? ICE : DARK);
        }
        if (edge>67 && lane<=3) bridge(84,lane,edge);
        if (edge>=67 && Math.abs(lane-48)<=3) {
            bridge(84,Math.abs(lane-48),edge);
            if (Math.abs(lane-48)<3) set(85,AIR);
        }
        // Satellite towers around the corners of each civic precinct.
        int turret = radius(a-55,b-55);
        if (turret <= 10) {
            int h = 128+hash(Math.floorDiv(x+72,144), Integer.signum(z))%42;
            fill(85,h-25,SMOKE);
            for (int y = 90; y < h-26; y+=5) set(y,windows(a/3,y,b));
            fill(h-25,h-22,SILVER);
            if (turret <= 7) fill(h-21,h-9,DARK);
            if (turret <= 4) fill(h-8,h,GOLD);
            if (turret <= 1) {
                fill(h+1,h+12,SILVER);
                set(h+13,EMBER);
            }
        }
    }

    private void senate() {
        int a = Math.abs(x), b = Math.abs(z), r = radius(a,b);
        int lane = Math.min(a,b);
        plaza(a,b,r);
        if (r > 60) return;
        double polar = Math.atan2(b,a);
        double strut = Math.abs(Math.sin(16*polar));
        boolean door = lane <= 5;
        boolean rib = strut < .29;
        boolean pier = Math.abs(Math.sin(8*polar)) < .22;
        if (r>=45) {
            // Stepped colonnade, four entrances and a cantilevered equatorial gallery.
            if (r<=54 && !door) {
                fill(85,109,rib ? SILVER : DARK);
                if (!rib) {
                    fill(88,95,NIGHT);
                    set(97,AMBER);
                }
            }
            if (r>=55 && r<=58 && rib && !door) {
                fill(85,103,SILVER);
                set(86,GOLD);
                set(99,GOLD);
            }
            if (r<=58 && !door) fill(85,85+(58-r)/3,STONE);
            fill(101,102,DARK);
            fill(103,104,SILVER);
            if (r<=57) {
                fill(105,108,rib ? GOLD : NIGHT);
                set(106,rib ? SILVER : AMBER);
                set(109,DARK);
            }
            if (r<=58) set(110,SILVER);
        } else {
            // Senate floor. Cut aisles into the gallery steps and float delegate boxes above them.
            int tier = Math.max(0,(r-10)/4);
            int floor = 84 + tier*2;
            if (lane<=4) floor = 84;
            fill(84,floor,r%4 == 2 ? GOLD : DARK);
            if (lane==5 && r>=10) set(floor,LAMP);
            if (r>=14 && r%4==2 && lane>5) {
                set(floor-1,AMBER);
                set(floor,r%8==2 ? GOLD : SILVER);
            }
            if (r<10) set(84,r==8 || r==3 ? AMBER : SILVER);
            if (r<=3) {
                fill(85,88,DARK);
                set(87,CYAN);
                set(89,GOLD);
            }
            if (r>=14 && r%4<=1 && lane>5 && Math.abs(Math.cos(12*polar)) < .72) {
                set(floor+1,RED);
                if (r%4==1) set(floor+2,RED);
            }
            if (r>=41 && rib) fill(door ? 101 : floor+1,115,SILVER);
            if (r>=37 && lane>5) {
                for (int y=104; y<=119; y+=6) {
                    if (Math.abs(Math.sin(16*polar))>.48 && r>=39+(int)(Math.abs(Math.cos(16*polar))*3)) {
                        set(y,DARK);
                        set(y+1,GOLD);
                        set(y+2,r<=40 ? LAMP : RED);
                    }
                }
            }
        }
        if (r <= 57) {
            int roof = 111 + (int)(35 * Math.sqrt(1 - (a*a+b*b)/(58.0*58)));
            // Concentric seams follow the curvature. Inset ribs taper into the oculus.
            if (r==57) fill(110,roof-2,AMBER);
            fill(roof-4,roof-3,DARK);
            if (r%9==1 || r==7) set(roof-4,AMBER);
            set(roof-2,pier ? AMBER : STONE);
            fill(roof-1,roof, r%13==0 ? STONE : r%13==1 ? SILVER : WHITE);
            if (r>15 && strut < .10) set(roof,SILVER);
            if (r==48 || r==47 || r==20) set(roof,GOLD);
            // A lip on the downhill edge of each step rounds the Senate dome.
            if (!legacy && r>15 && r<56 && !pier) {
                int m = Math.max(a,b);
                int inner = 111 + (int)(35 * Math.sqrt(1 - (a*a+b*b-2*m+1)/(58.0*58)));
                if (inner>roof) set(roof+1,SlopeBlock.state(Coruscant.TITANIUM_SLOPE.get(),inward(x,z),false));
            }
            if (r<=11) {
                fill(roof-4,146,r>=9 ? GOLD : r>=7 ? DARK : Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
                if (r==8) set(147,ICE);
            }
        }
        // Buttresses rise through the lower lip of the dome.
        if (r>=48 && r<60 && pier && !door) {
            int h = 126-(r-48)*2;
            fill(98,h,strut < .24 ? SILVER : STONE);
            set(h,GOLD);
        }
    }

    private static Direction inward(int dx,int dz) {
        return Math.abs(dx)>Math.abs(dz) ? (dx>0 ? Direction.WEST : Direction.EAST)
                : (dz>0 ? Direction.NORTH : Direction.SOUTH);
    }

    private void temple() {
        int a=Math.abs(x-192), b=Math.abs(z), lane=Math.min(a,b), edge=Math.max(a,b);
        int r=octagon(a,b);
        plaza(a,b,r);
        if (r>66 || radius(a-55,b-55)<=10) return;
        var rise=SlopeBlock.state(Coruscant.TEMPLE_SLOPE.get(),inward(x-192,z),false);
        // Four level approaches cut through the sloping plinth. Keep the port crossing at Y 84.
        if (r>58) {
            if (lane<=6) {
                set(84,lane==6 ? GOLD : lane==5 && r%3==0 ? LAMP : WHITE);
            } else {
                int y=85+66-r;
                fill(85,y-1,lane==8 ? GOLD : CUT);
                set(y,r==edge ? rise : SAND);
                if (lane==7 || lane==11) {
                    fill(y,y+3,SAND);
                    set(y+2,r%3==0 ? AMBER : GOLD);
                    set(y+4,rise);
                }
            }
            return;
        }

        // Deep ribs frame warm window galleries along the tapering walls.
        int cornice=Math.min(167,125+3*(58-r));
        boolean rib=lane%8<=1 || Math.abs(a-b)<=1;
        if (r>=44) {
            int lintel=111-Math.max(0,lane-2)*2;
            int base=lane<=6 ? lintel : 85;
            set(84,lane==6 ? GOLD : lane==5 && r%3==0 ? LAMP : WHITE);
            fill(base,cornice,rib ? CUT : SAND);
            if (lane<=6) {
                set(base,r%4==1 ? LAMP : GOLD);
                set(base+1,DARK);
            }
            for (int y=96;y<cornice-2;y+=9) {
                if (y<=base) continue;
                set(y,rib ? COPPER : DARK);
                fill(y+1,y+3,rib ? FLUTED : AMBER);
                set(y+4,rib ? GOLD : CUT);
            }
            if (lane==7 || lane==10) {
                fill(85,115,FLUTED);
                set(89,GOLD);
                set(109,AMBER);
            }
            set(cornice-1,r%3==0 ? AMBER : COPPER);
            set(cornice,GOLD);
            if (r>44) {
                set(cornice+1,r==edge ? rise : SAND);
                if (rib) fill(cornice+1,cornice+3,CUT);
            }
        } else {
            sanctuary(a,b,r,lane,edge);
        }

        if (r<=44) {
            fill(166,168,r==44 ? GOLD : SAND);
            set(169,r==44 ? rise : lane==5 || r%10==1 ? GOLD : CUT);
            if (r==43 && lane>5) set(170,lane%5==0 ? LAMP : Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState());
            int dx=a-24,dz=b-24;
            int corner=octagon(Math.abs(dx),Math.abs(dz));
            if (corner<=10) spire(corner,x>192 ? dx : -dx,z>0 ? dz : -dz,252,false);
            if (r<=15) spire(r,x-192,z,302,true);
        }
    }

    private void sanctuary(int a,int b,int r,int lane,int edge) {
        int circle=radius(a,b);
        boolean spoke=lane==0 || a==b;
        set(84,lane==6 || circle==10 || circle==18 || circle==38 ? GOLD :
                spoke || circle==11 ? CUT : WHITE);
        if (lane==5 && edge%4==1 || circle==19 && lane%4==1) set(84,LAMP);

        // Coffered dome, concentric light wells and pendants over the aisles.
        int vault=155-r*r/65;
        fill(vault,165,SAND);
        set(vault,spoke || r%9==1 ? GOLD : r%9==2 ? AMBER : CUT);
        if (r%9==0 || spoke) set(vault-1,COPPER);
        if (lane==0 && (edge==16 || edge==32)) {
            fill(vault-12,vault-1,Blocks.CHAIN.defaultBlockState());
            fill(vault-15,vault-13,LAMP);
            set(vault-16,GOLD);
        }

        // Porticos with splayed bases and branching capitals.
        int along=edge<25 ? 18 : 33;
        int post=Math.max(Math.abs(lane-10),Math.abs(edge-along));
        if (post<=4) {
            if (post<=2) {
                fill(85,vault,post==2 && (lane==10 || edge==18 || edge==33) ? FLUTED : CUT);
                set(89,GOLD);
                set(90,AMBER);
                set(108,COPPER);
            } else if (post==3) {
                fill(85,86,SAND);
                int dx=(a>=b ? a-along : a-10)*Integer.signum(x-192);
                int dz=(b>=a ? b-along : b-10)*Integer.signum(z);
                set(87,Math.abs(dx)==Math.abs(dz) ? Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState()
                        : SlopeBlock.state(Coruscant.TEMPLE_SLOPE.get(),inward(dx,dz),false));
            }
            fill(114+post*2,vault,CUT);
            set(114+post*2,GOLD);
            set(115+post*2,AMBER);
        }
        if (lane==10 && edge==25) {
            fill(99,vault-1,Blocks.CHAIN.defaultBlockState());
            fill(95,98,LAMP);
            set(94,GOLD);
        }
        // Shelved reading bays and inset benches line the outer ambulatory.
        if (r>=40 && lane>=9) {
            if (r==43) {
                fill(85,104,CUT);
                for (int y=86;y<103;y+=5) {
                    fill(y,y+3,lane%6==0 ? FLUTED : Blocks.BOOKSHELF.defaultBlockState());
                    set(y+4,lane%6==0 ? LAMP : COPPER);
                }
                set(105,GOLD);
            }
            if (r==40 && lane%9>=3) set(85,Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
        }
        // Four reflecting gardens with flowering canopies and illuminated glass pools.
        int pool=radius(a-20,b-20);
        if (pool<=6) {
            set(84,pool==6 ? GOLD : pool<=2 ? GREEN : GLASS);
            if (pool>2 && pool<6) set(83,pool==4 ? LAMP : ICE);
            if (pool==0) fill(85,93,Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
            if (pool==1 && (a==19 || b==19)) set(85,Blocks.FLOWERING_AZALEA.defaultBlockState());
            if (pool<=4) {
                var leaf=Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT,true);
                fill(pool==0 ? 94 : 91+pool/2,96-pool/2,leaf);
                if (pool==3 && (a==20 || b==20)) set(91,Blocks.SHROOMLIGHT.defaultBlockState());
            }
        }

        // A faceted, suspended crystal above the low circular dais.
        if (circle<=6) {
            fill(85,85+(6-circle)/2,circle%2==0 ? GOLD : CUT);
            if (circle<=3) {
                set(85+(6-circle)/2,LAMP);
                int inset=circle*2+(a+b>circle ? 1 : 0);
                fill(90+inset,106-inset,circle==0 ? LAMP : GLASS);
                if (circle==1 && a+b==2) fill(94,102,Blocks.AMETHYST_BLOCK.defaultBlockState());
                if (circle==2 && spoke) set(98,LAMP);
            }
        }
    }

    private void spire(int r,int dx,int dz,int tip,boolean central) {
        int width=central ? 12 : 7;
        int line=Math.min(Math.abs(dx),Math.abs(dz));
        boolean flute=line==0 || Math.abs(dx)==Math.abs(dz);
        Direction face=inward(dx,dz);
        var slope=SlopeBlock.state(Coruscant.TEMPLE_SLOPE.get(),face,false);
        // Tapered plinth, shaft and a projecting lantern room below the finial.
        fill(170,172,GOLD);
        if (r>width) {
            int y=173+width+3-r;
            fill(173,y-1,CUT);
            set(y,slope);
            return;
        }
        int gallery=tip-35;
        for (int y=173;y<gallery;y++) {
            int w=width-(width-4)*(y-173)/(gallery-173);
            if (r>w+1) continue;
            if (r==w+1) {
                if (flute) set(y,GOLD);
                else if (blocks[y-1-MIN]!=AIR && blocks[y-1-MIN]!=slope) set(y,slope);
            } else set(y,(y-173)%16<2 ? AMBER : flute ? FLUTED : CUT);
        }
        int lip=width-1;
        if (r<=lip) {
            int base=gallery+Math.max(0,r-4);
            fill(base,gallery+6,GOLD);
            if (r>4) set(base-1,SlopeBlock.state(Coruscant.TEMPLE_SLOPE.get(),face,true));
            fill(gallery+7,gallery+16,flute ? CUT : AMBER);
            set(gallery+11,flute ? GOLD : DARK);
            fill(gallery+17,gallery+18,GOLD);
            int cap=gallery+19+lip-r;
            fill(gallery+19,cap-1,SAND);
            set(cap,slope);
        }
        if (r<=2) fill(tip-12,tip-r*3,GOLD);
        if (r==0) {
            fill(tip+1,tip+6,COPPER);
            set(tip+7,LAMP);
        }
    }

    // Kept as the exact pre-expansion blueprint for checking existing saves.
    private void legacyTemple() {
        int a = Math.abs(x-192), b = Math.abs(z), edge = Math.max(a,b), lane = Math.min(a,b);
        int r = octagon(a,b);
        plaza(a,b,r);
        if (r>61) return;
        // Broad stairs interrupted by the open processional axis to the inner sanctuary.
        if (r>49) {
            if (lane>5) {
                int stair = 85 + (61-r);
                fill(85,stair,SAND);
                set(stair,lane==7 || lane%12==0 ? GOLD : SILVER);
            }
            if (lane>=7 && lane<=9 && r<57) {
                fill(85,106,STONE);
                set(105,AMBER);
                set(107,GOLD);
            }
            return;
        }
        int roof = 145;
        int h = Math.min(roof, 103 + (49-r)*3);
        if (lane>5 && r>=32) {
            boolean rib = lane%7 <= 1 || Math.abs(a-b) < 2;
            fill(85,h,rib ? GOLD : SAND);
            for (int y=101; y<h-1; y+=6) {
                set(y,rib ? BRONZE : DARK);
                set(y+1,rib ? GOLD : AMBER);
            }
            if (rib) fill(h+1,h+3,STONE);
        } else {
            set(84,r%8==0 || lane==5 ? GOLD : WHITE);
            if (lane==4 && edge%5==0) set(84,LAMP);
            if (r<30 && r%10==8 && lane>6) set(84,AMBER);
            if ((lane>=7 && lane<=9 && (edge%8 < 3 || r==49) && edge>11) || (r==30 && lane>6)) {
                fill(85,Math.min(h,133),SAND);
                set(88,GOLD);
                set(100,AMBER);
            }
            if (r<=6) {
                fill(85,85+(6-r)/2,GOLD);
                if (r<=1) {
                    fill(89,95,LAMP);
                    set(96,Blocks.DIAMOND_BLOCK.defaultBlockState());
                } else if (r==2) fill(88,94,Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
            }
            if (r>=32) {
                fill(101,h,SAND);
                if (lane==4) set(101,AMBER);
                if (lane==0 && r%4==2) fill(103,h-2,GOLD);
            }
            else {
                int vault = 134 - r/3;
                fill(vault,h,STONE);
                set(vault,r%8 == 2 || lane==0 ? AMBER : SAND);
            }
        }
        set(h,r%6 == 0 ? GOLD : SAND);
        if (r<=36) {
            fill(143,145,DARK);
            set(144,AMBER);
            set(146,GOLD);
            if (r<34) fill(147,149,SAND);
            if (r<29) set(150,SILVER);
        }
        int corner = octagon(Math.abs(a-20),Math.abs(b-20));
        if (corner<=8) pinnacle(corner,218, false);
        if (r<=12) pinnacle(r,253,true);
    }

    private void pinnacle(int r, int tip, boolean central) {
        int width = central ? 8 : 5;
        fill(147,154,GOLD);
        for (int y=155; y<=tip; y++) {
            int w = width - (y-155)*(width-1)/(tip-155);
            int band = tip-y;
            if (band>=16 && band<=26) w+=2;
            if (r>w) continue;
            set(y,band<9 || band==16 || band==26 || band%22==3 ? GOLD
                    : band>16 && band<26 ? (y%3==0 ? DARK : AMBER) : r==w ? STONE : SAND);
        }
        if (r==0) {
            fill(tip+1,tip+6,GOLD);
            set(tip+7,AMBER);
        }
    }

    private void bazaar(int a,int b) {
        int slot=b%7;
        if (slot==0) {
            // Suspension cables meet the original pillars on both sides.
            if (a<8) {
                int height=a<4?91:92;
                set(height,Blocks.CHAIN.defaultBlockState().setValue(
                        net.minecraft.world.level.block.ChainBlock.AXIS,net.minecraft.core.Direction.Axis.X));
                if (a==4) fill(91,92,GOLD);
                if (a==2 || a==6) {
                    set(height,DARK);
                    set(height-1,Blocks.LANTERN.defaultBlockState().setValue(
                            net.minecraft.world.level.block.LanternBlock.HANGING,true));
                }
            }
            return;
        }
        int vendor=(b/7+(x<96?1:0)+(z<0?2:0))%4;
        BlockState sign=switch(vendor) {case 0 -> ROSE; case 1 -> CYAN; case 2 -> EMBER; default -> ICE;};
        if(a==3 && slot==3) set(84,LAMP);
        if(a==1 && (slot==1 || slot==6)) set(84,BRONZE);
        if(a<6) return;
        var fabric=switch(vendor) {
            case 0 -> Blocks.MAGENTA_WOOL;
            case 1 -> Blocks.CYAN_WOOL;
            case 2 -> Blocks.RED_WOOL;
            default -> Blocks.BLUE_WOOL;
        };
        if(a<=12) {
            int roof=89+(a-6)/3;
            var stripe=(slot==2 || slot==5 ? Blocks.YELLOW_WOOL : fabric).defaultBlockState();
            set(roof,stripe);
            if(a==6 && slot%3!=2) set(88,stripe);
            if(a==8 || a==11) set(roof+1,stripe);
            if(a==7 && slot==1) {
                fill(86,88,sign);
                set(89,GOLD);
            }
            if(a==8 && slot==4) set(88,Blocks.SHROOMLIGHT.defaultBlockState());
        }
        if(a==13) {
            fill(85,90,Blocks.DARK_OAK_PLANKS.defaultBlockState());
            set(89,sign);
        }
        if(slot<2 || slot>5) return;
        if(a==9 || a==13) {
            boolean alternate=(slot+a/3)%2==0;
            var stock=switch(vendor) {
                case 0 -> alternate ? Blocks.AMETHYST_BLOCK : Blocks.PURPLE_GLAZED_TERRACOTTA;
                case 1 -> alternate ? Blocks.CUT_COPPER : Blocks.POLISHED_BASALT;
                case 2 -> alternate ? Blocks.MELON : Blocks.PUMPKIN;
                default -> alternate ? Blocks.BOOKSHELF : Blocks.BLUE_GLAZED_TERRACOTTA;
            };
            set(85,slot==3?sign:Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState());
            if(a==13 || slot!=3) set(86,stock.defaultBlockState());
            if(a==13) set(88,stock.defaultBlockState());
        }
    }

    /** North arcade. Recessed counter, tinted screens and a cyan winged crest over the entrance. */
    private void customsOffice(int side,int depth) {
        int a=Math.abs(side);
        if (a>4 || depth < -2 || depth>3) return;
        if (depth==-2) {
            fill(85,91,DARK);
            fill(87,89,a==3 ? CYAN : a==4 ? SILVER : NIGHT);
            set(90,ICE);
            return;
        }
        set(84,a==3 ? SILVER : a==2 ? DARK : STONE);
        if (depth==3) {
            if (a<=2) set(84,a==2 ? LAMP : GOLD);
            return;
        }
        if (depth<=0) {
            if (a==4) {
                fill(85,90,SILVER);
                fill(87,88,depth==0 ? CYAN : ICE);
            }
            if (depth==0 && a<4) {
                set(85,DARK);
                if (side== -1) set(85,SmugglingRegistry.CUSTOMS.get().defaultBlockState());
                if (a==3) fill(86,88,SILVER);
                if (side==1 || side==2) fill(86,87,GLASS);
                if (side==0) fill(86,89,DARK);
            }
        }
        if (depth==1 && a==4) {
            fill(85,90,DARK);
            fill(86,89,CYAN);
        }
        if (depth==2 && a==4) return;
        // A swept canopy joins the upper arcade, with light boxes above the desk and on its outer corners.
        set(89,depth==0 && a==1 || depth==2 && a==3 ? LAMP : DARK);
        set(90,depth==2 && (a==0 || a==2) ? CYAN : SILVER);
        set(91,depth==2 && a==1 ? CYAN : DARK);
        if (depth==2) {
            set(92,SlopeBlock.state(Coruscant.TITANIUM_SLOPE.get(),Direction.NORTH,false));
            if (a==0) set(91,GOLD);
        } else {
            set(92,SLATE);
            if (side==3 && depth==0) {
                fill(93,96,CYAN);
                set(97,SILVER);
                set(98,EMBER);
            }
        }
    }

    /** South arcade. A freight counter in the lee of a patchwork sail and two stacks of sealed crates. */
    private void freightStall(int side,int depth) {
        int a=Math.abs(side);
        if (a>3 || depth < -2 || depth>2) return;
        if (depth==-2) {
            fill(85,89,SLATE);
            fill(86,87,side<0 ? AMBER : NIGHT);
            if (a==2) fill(86,89,COPPER);
            return;
        }
        if (depth==2) {
            if (side==2) set(84,ROSE);
            return;
        }
        if (a==3) {
            fill(85,89,DARK);
            if (depth==1) fill(86,88,side<0 ? ROSE : COPPER);
        } else if (depth==0 && a<2) {
            set(85,side==0 ? SmugglingRegistry.BROKER.get().defaultBlockState() : COPPER);
        } else if (a==2 && (side>0 || depth<=0)) {
            set(85,Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState());
            set(86,depth==0 ? COPPER : SLATE);
            if (depth== -1) set(87,AMBER);
        }
        if (depth==1 && a==2) set(88,LAMP);
        int roof=depth== -1 ? 90 : 89;
        set(roof,a==2 ? Blocks.ORANGE_WOOL.defaultBlockState() : Blocks.PURPLE_WOOL.defaultBlockState());
        if (depth==0) set(90,DARK);
        if (depth==1 && a<=1) set(90,ROSE);
    }

    private void port() {
        int a = Math.abs(x-96), b = Math.abs(z);
        int r = radius(a,b);
        if (r < 23 || (a>=18 && b<=6) || a<=6) {
            if (r<=16) {
                fill(-14,81,DARK);
                for (int y=-8; y<=78; y+=8) set(y, a%3==0 ? SILVER : ICE);
            }
            fill(79,83,DARK);
            set(81,AMBER);
            set(84,r==15 || r==16 || r==21 ? GOLD : r==14 || r==20 ? DARK :
                    (a==6 && b<10 || b==8 && a<6) ? WHITE : a%6==0 || b%6==0 ? SILVER : STONE);
            if (r==18 && (a%5==1 || b%5==1)) set(84,LAMP);
            if (r==22 && a>6 && b>6) set(85,SMOKE);
        }
        if (b<=6 && a>=17) set(84,b==5 ? GOLD : SILVER);
        if (a<=6 && b>=19) {
            bridge(84,Math.min(a,3),b);
            set(85,a==6 ? DARK : AIR);
        }
        // Twin terminal arcades, planters and navigation beacons.
        if (b>=27 && b<=65 && a<=19) {
            fill(-14,82,SLATE);
            for (int y=-10; y<80; y+=5) set(y,(a+b)%9<4 ? AMBER : NIGHT);
            set(83,GOLD);
            set(84,a==4 ? GOLD : STONE);
            if (a >= 8 && b>=32 && b<=60) {
                if (a>=14 || b%7==0) {
                    fill(85,92,SMOKE);
                    if (a==14 && b%7!=0) {
                        fill(87,90,NIGHT);
                        set(91,x<96 ? CYAN : ROSE);
                    }
                }
                if (a<=9 && b%7==0) fill(85,92,SILVER);
                set(93,DARK);
                set(94,GOLD);
                if (a>=13) fill(95,98,SILVER);
                if (!legacy) {
                    Direction side = x>96 ? Direction.EAST : Direction.WEST;
                    if (a==8 && b%7!=0 && (b<35 || b>56))
                        set(92,SlopeBlock.state(Coruscant.CARBON_SLOPE.get(),side,true));
                    if (a>=9 && a<=12) {
                        fill(95,85+a,SILVER);
                        set(86+a,SlopeBlock.state(Coruscant.TITANIUM_SLOPE.get(),side,false));
                    }
                }
                if (a==12 && b%7>=2 && b%7<=5) {
                    fill(85,86,DARK);
                    set(87,AMBER);
                }
            }
            if (a>=5 && a<=6 && b%12>=4 && b%12<=8) {
                set(85,GOLD);
                set(86,GREEN);
                if (b%12==6) set(87,Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT,true));
            }
            if (a>=18) set(85,b%8==0 ? LAMP : SMOKE);
            if (a==9 && b%7==1 && b>31 && b<60) {
                fill(87,91,x<96 ? CYAN : EMBER);
                set(92,GOLD);
            }
        }
        if (!legacy && b>=27 && b<=32) {
            if (z<0) customsOffice(x-Ports.CORUSCANT_CUSTOMS.getX()-1,z-Ports.CORUSCANT_CUSTOMS.getZ());
            else freightStall(x-Ports.CORUSCANT_BROKER.getX(),Ports.CORUSCANT_BROKER.getZ()-z);
        }
        if (a>=13 && a<=15 && b>=12 && b<=14) {
            fill(85,88,DARK);
            fill(89,94,SILVER);
            set(95,AMBER);
            if (a==14 && b==13) {
                fill(96,101,GOLD);
                set(102,EMBER);
            }
        }
    }

    /** Grand Docking Portal centered at (96, 84, -240): open abyss, cantilevered landing pads, hangar bays and radial terraces. */
    private void portal(int dx, int dz, double dist) {
        int r = (int) Math.round(dist);
        double angle = Math.atan2(dz, dx);
        set(MIN, Blocks.BEDROCK.defaultBlockState());
        fill(-63, -59, FOOT);

        double cardSin = Math.abs(Math.sin(2.0 * angle));
        double diagCos = Math.abs(Math.cos(2.0 * angle));
        double pierCos = Math.abs(Math.cos(4.0 * angle));
        double spokeSin = Math.abs(Math.sin(8.0 * angle));

        if (dist < 54.0) {
            // A. Open abyss & glowing amber core floor
            if (dist < 18.0) {
                BlockState core = dist < 4.5 ? LAMP
                        : dist < 8.5 ? (r % 2 == 0 ? GOLD : AMBER)
                        : dist < 12.5 ? (Math.abs(dx) <= 1 || Math.abs(dz) <= 1 ? EMBER : AMBER)
                        : dist < 16.0 ? (r == 14 ? GOLD : LAMP)
                        : (r == 17 ? GOLD : SLATE);
                set(-58, core);
            } else {
                boolean cross = Math.abs(dx) <= 1 || Math.abs(dz) <= 1;
                BlockState apron = (r == 20 || r == 36 || r == 51) ? GOLD
                        : r == 52 ? ((Math.abs(dx) + Math.abs(dz)) % 3 == 0 ? LAMP : AMBER)
                        : cross ? WHITE
                        : (r / 4) % 2 == 0 ? SLATE : STONE;
                set(-58, apron);
            }

            // 8 Vertical glowing structural ribs protruding slightly into the shaft between hangar bays
            if (dist >= 52.5 && pierCos < 0.085) {
                portalRib(-58, 84, dist);
            }

            // Cantilevered ship docking & holding pads at 3 staggered tiers
            if (dist >= 39.0) {
                if (cardSin < 0.24) {
                    cantileverPad(62, dist, cardSin);
                    cantileverPad(-15, dist, cardSin);
                }
                if (diagCos < 0.24) {
                    cantileverPad(26, dist, diagCos);
                }
            }
            return;
        }

        if (dist < 68.0) {
            // B. Tiered cylindrical shaft wall & recessed hangar bays
            fill(-58, 83, DARK);
            if (dist < 56.5) {
                if (pierCos < 0.085) {
                    portalRib(-58, 83, dist);
                } else {
                    int sect = Math.floorMod((int) Math.round(angle * 32.0), 5);
                    for (int y = -58; y < 84; y++) {
                        int mod = Math.floorMod(y + 58, 10);
                        if (mod == 0) {
                            set(y, y % 20 == 0 ? SILVER : SLATE);
                        } else if ((mod >= 2 && mod <= 4) || mod == 6 || mod == 7) {
                            if (sect == 0) {
                                set(y, SILVER);
                            } else if (y < 28) {
                                set(y, (y + sect) % 4 == 0 ? GOLD : (y % 5 == 0 ? EMBER : AMBER));
                            } else {
                                set(y, (y + sect) % 4 == 0 ? CYAN : (sect % 2 == 0 ? ICE : NIGHT));
                            }
                        }
                    }
                }
            }

            // Recessed hangar bays behind each cantilevered pad
            if (cardSin < 0.20) {
                recessedBay(62, dist, cardSin, false);
                recessedBay(-15, dist, cardSin, true);
            }
            if (diagCos < 0.20) {
                recessedBay(26, dist, diagCos, true);
            }

            // Access corridor at abyss floor connecting N/S Rim turbolifts (Y=-58) out into the open pit
            if (Math.abs(dx) <= 2 && dist <= 61.5) {
                set(-58, STONE);
                fill(-57, -54, AIR);
                set(-53, Math.abs(dx) == 0 ? LAMP : SILVER);
            }

            // C. Rim Promenade & 16 bright rim floodlights
            fill(79, 83, DARK);
            set(83, GOLD);
            set(84, (r == 54 || r == 55) ? GOLD : (r == 67 ? DARK : (r % 4 == 0 ? SILVER : STONE)));
            if (dist >= 54.5 && dist <= 57.5 && spokeSin < 0.09 && !(Math.abs(dx) <= 4 && dz > 0)) {
                set(85, r == 55 ? LAMP : SILVER);
                set(86, dist < 56.2 ? LAMP : DARK);
                set(87, dist < 56.0 ? WHITE : SILVER);
                if (dist < 56.0) set(88, ICE);
            }

            // Public turbolifts on South (dx=0, dz=+60) and North (dx=0, dz=-60) rim
            lift(Math.abs(dx), Math.abs(Math.abs(dz) - 60));
            return;
        }

        // D. Radial terraced amphitheater & rim landing pads (68.0 <= dist <= 114.0)
        // Outer perimeter bedrock/wall support down to -58
        if (Math.abs(dx) <= 6 && dz > 0) {
            // South Ceremonial Skyway Connector linking seamlessly to Republic Skyport at x=96
            fill(-58, 82, DARK);
            set(83, GOLD);
            set(84, Math.abs(dx) == 6 ? GOLD : Math.abs(dx) <= 1 ? SILVER : STONE);
            if (Math.abs(dx) == 5 && dz % 6 == 0) set(85, LAMP);
            return;
        }

        if (dist <= 86.0 && cardSin < 0.22) {
            // 4 Cardinal Rim Landing Aprons at Y=84
            fill(-58, 82, DARK);
            set(83, GOLD);
            boolean border = dist >= 84.5 || cardSin >= 0.19;
            boolean marking = dist >= 73.0 && dist <= 81.0 && (Math.abs(dx) <= 1 || Math.abs(dz) <= 1 || r == 77);
            set(84, border ? GOLD : marking ? WHITE : ((dx + dz) % 4 == 0 ? STONE : SLATE));
            if (dist >= 84.0 && cardSin >= 0.195) set(85, LAMP);
            return;
        }

        // Radial avenue canyons cut down to Y=84 between the 16 terraced sectors
        if (spokeSin < 0.075) {
            fill(-58, 83, DARK);
            set(84, r % 6 == 0 ? AMBER : (spokeSin < 0.025 ? CYAN : SLATE));
            return;
        }

        // 4 rising concentric terrace tiers
        int topY = dist < 80.0 ? 94 : dist < 92.0 ? 106 : dist < 104.0 ? 118 : 130;
        fill(-58, topY - 1, DARK);
        boolean canyonEdge = spokeSin < 0.115;
        boolean stepFace = r == 68 || r == 69 || r == 80 || r == 81 || r == 92 || r == 93 || r == 104 || r == 105 || r >= 113;
        for (int y = 85; y < topY; y++) {
            int dy = y - 84;
            int floorMod = dy % 4;
            if (floorMod == 0) {
                set(y, SILVER);
            } else if (canyonEdge || stepFace) {
                if (canyonEdge && (dy == 2 || y == topY - 1)) {
                    set(y, r % 5 == 0 ? LAMP : CYAN);
                } else if (floorMod == 1 || floorMod == 2) {
                    int h = hash(dx + y, dz - y);
                    set(y, h % 5 == 0 ? NIGHT : (h % 3 == 0 ? AMBER : ICE));
                } else {
                    set(y, SLATE);
                }
            }
        }
        set(topY, stepFace ? SILVER : ((r % 3 == 0) ? STONE : SLATE));
        if (canyonEdge && r % 4 == 0) set(topY, CYAN);
        if (!stepFace && !canyonEdge && r % 5 == 0 && Math.floorMod(dx + dz, 4) == 0) {
            set(topY + 1, SMOKE);
            set(topY + 2, (r + dx) % 7 == 0 ? AMBER : SILVER);
        }
    }

    private void portalRib(int y0, int y1, double dist) {
        boolean inner = dist < 53.6;
        for (int y = y0; y <= y1; y++) {
            if (inner) {
                set(y, Math.floorMod(y, 4) == 0 ? LAMP : (Math.floorMod(y, 2) == 0 ? GOLD : AMBER));
            } else {
                set(y, Math.floorMod(y, 8) == 0 ? AMBER : (Math.floorMod(y, 3) == 0 ? SILVER : DARK));
            }
        }
    }

    private void cantileverPad(int py, double dist, double sectorSin) {
        boolean outer = dist <= 40.5;
        boolean edge = sectorSin >= 0.20;
        boolean marking = dist >= 44.0 && dist <= 49.0 && sectorSin < 0.08;
        set(py, outer || edge ? GOLD : marking ? WHITE : (Math.round(dist) % 3 == 0 ? SLATE : STONE));
        if (dist <= 41.2 && sectorSin >= 0.195) set(py + 1, LAMP);

        // Tapered cantilever support truss beneath deck (py-1 down to py-5)
        for (int d = 1; d <= 5; d++) {
            double minR = 39.0 + d * 2.5;
            if (dist < minR) continue;
            BlockState strut = (d == 1 && dist < 42.5) || d == 5 ? AMBER
                    : (sectorSin < 0.05 || sectorSin >= 0.19 ? SILVER : DARK);
            set(py - d, strut);
        }
    }

    private void recessedBay(int py, double dist, double sectorSin, boolean warm) {
        fill(py + 1, py + 10, AIR);
        set(py, dist >= 65.5 ? DARK : (sectorSin >= 0.16 ? GOLD : STONE));
        set(py + 11, sectorSin < 0.05 ? LAMP : DARK);
        if (dist >= 65.5) {
            fill(py + 1, py + 10, SILVER);
            set(py + 4, warm ? AMBER : CYAN);
            set(py + 7, warm ? EMBER : ICE);
        } else if (dist <= 55.2 && sectorSin >= 0.16) {
            // Threshold portal frame lights
            fill(py + 1, py + 10, SILVER);
            set(py + 5, warm ? AMBER : CYAN);
        }
    }
}
