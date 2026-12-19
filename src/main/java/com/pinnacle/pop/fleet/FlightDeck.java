package com.pinnacle.pop.fleet;

import com.pinnacle.pop.city.HolotableBlock;
import com.pinnacle.pop.city.SlopeBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Objects;

import static net.minecraft.world.level.block.Blocks.*;

/** A walkable pressure deck. Coordinates are ship-local, +Z towards the launch gates. */
public final class FlightDeck {
    public static final BlockPos HELM = at(0,13,6), ENTRY = at(0,14,-6), EXIT = at(-6,14,-8);
    public static final List<BlockPos> BAYS = List.of(
            at(-40,1,34),at(-18,1,34),at(18,1,34),at(40,1,34),
            at(-40,1,62),at(-18,1,62),at(18,1,62),at(40,1,62));
    public static final List<BlockPos> CREW = List.of(
            at(2,14,4),at(-8,11,0),at(8,11,0),
            at(-22,1,22),at(22,1,22),at(-29,1,28),at(29,1,28),
            at(-11,1,46),at(11,1,46),at(-39,1,49),at(39,1,49),
            at(-29,1,56),at(29,1,56),at(-21,1,74),at(21,1,74));

    private static BlockPos at(int x,int y,int z) { return new BlockPos(x,y,z); }

    private static final int W = 107, D = 98, HEIGHT = 26;
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private final Block hull = panel("titanium_panel"), steel = panel("dark_panel"), display = panel("ice_windows");
    private final Block titanium = panel("titanium_slope"), carbon = panel("carbon_slope");
    private final Block strip = panel("deck_light"), console = panel("holotable_console");
    private static final ResourceLocation CRATE = ResourceLocation.fromNamespaceAndPath("star_wars_expansion", "modern_crate_2");
    private final Block crate = ForgeRegistries.BLOCKS.containsKey(CRATE)
            ? ForgeRegistries.BLOCKS.getValue(CRATE) : POLISHED_ANDESITE;
    private static final Block RED = RED_CONCRETE, GOLD = YELLOW_CONCRETE, LAMP = SEA_LANTERN;
    private final BlockState[] plan = new BlockState[W * D * HEIGHT];

    static Block panel(String id) {
        return Objects.requireNonNull(ForgeRegistries.BLOCKS.getValue(ResourceLocation.fromNamespaceAndPath("pinnacleofpower", id)));
    }

    private FlightDeck() {}

    /** Compose detail passes in memory so each block is written and relit only once. */
    public static void build(ServerLevel level, BlockPos origin) {
        FlightDeck deck = new FlightDeck();
        deck.hangars();
        deck.bridge();
        for (int side : new int[]{-1,1}) deck.stairway(side);
        deck.install(level,origin);
    }

    private int index(int x,int y,int z) { return ((z+10)*W + (x+53))*HEIGHT + y; }

    private void block(int x,int y,int z, Block b) {
        plan[index(x,y,z)] = b == AIR ? null : b.defaultBlockState();
    }

    private void fill(int x,int y,int z,int x2,int y2,int z2,Block b) {
        for (int i=Math.min(x,x2);i<=Math.max(x,x2);i++)
            for (int j=y;j<=y2;j++)
                for (int k=z;k<=z2;k++) block(i,j,k,b);
    }

    private void slope(int x,int y,int z,Block material,Direction facing,boolean top) {
        plan[index(x,y,z)] = SlopeBlock.state(material,facing,top);
    }

    private static Direction across(int side) {
        return side>0 ? Direction.EAST : Direction.WEST;
    }

    private void hangars() {
        for (int z=17;z<=87;z++) for (int x=-53;x<=53;x++) {
            int a=Math.abs(x);
            Block floor = (a%7==1 || z%7==6) ? POLISHED_DEEPSLATE : steel;
            if (a<4) floor = GRAY_CONCRETE;
            if (a==4) floor = RED;
            if (a==5 || a==10 || a==48) floor = z%7==0 ? LAMP : SMOOTH_QUARTZ;
            if (a==7 || a==29) floor = z%6==0 ? LAMP : steel;
            block(x,0,z,floor);
            // A long glazed dorsal slot runs between the two aircraft halls.
            Block roof = a<7 ? BLUE_STAINED_GLASS : (a%8==0 ? steel : hull);
            block(x,23,z,roof);
        }
        fill(-53,1,17,53,22,17,steel);
        fill(-53,1,87,53,22,87,steel);
        for (int s : new int[]{-1,1}) {
            fill(s*53,1,18,s*53,22,86,hull);
            // Splayed skylight reveals and a continuous cove above the outboard gallery.
            for (int z=18;z<=86;z++) {
                slope(s*7,22,z,titanium,across(s),true);
                for (int k=0;k<3;k++) {
                    int x=s*(52-k);
                    fill(x,20+k,z,x,22,z,steel);
                    slope(x,19+k,z,titanium,across(s),true);
                }
            }
            for (int y : new int[]{4,5,14,15,19}) {
                fill(s*53,y,18,s*53,y,86,y==19 ? steel : RED);
                fill(s*11,y,17,s*52,y,17,y==19 ? hull : RED);
            }
            for (int z=20;z+5<87;z+=7) {
                // Service galleries and alternating observation windows.
                for (int y : new int[]{3,12}) {
                    fill(s*52,y,z,s*52,y+2,z+4,steel);
                    fill(s*52,y+1,z,s*52,y+1,z+4,y==12 ? display : hull);
                    block(s*52,y,z+2,LAMP);
                }
                fill(s*51,1,z,s*52,8,z,hull);
                fill(s*51,2,z,s*51,5,z,LAMP);
                fill(s*50,9,z,s*52,10,z+5,steel);
                fill(s*50,11,z,s*50,11,z+5,LIGHT_GRAY_STAINED_GLASS);
                fill(s*48,19,z,s*52,21,z,steel);
                slope(s*47,21,z,titanium,across(s),true);
                for (int a : new int[]{8,19,39,46}) {
                    fill(s*a,21,z,s*a,22,z+4,steel);
                    fill(s*a,20,z,s*a,20,z+4,LAMP);
                }
            }
            for (int z=20;z<=76;z+=14) {
                // Columns demarcate the protected center lane without blocking taxi routes.
                for (int x : new int[]{s*8,s*29}) {
                    fill(x-1,1,z-1,x+1,21,z+1,steel);
                    fill(x-1,1,z-2,x+1,3,z+2,hull);
                    fill(x-1,8,z-1,x+1,10,z+1,RED);
                    for (int edge : new int[]{-1,1}) {
                        fill(x+edge,2,z,x+edge,6,z,LAMP);
                        fill(x,4,z+edge,x,7,z+edge,LAMP);
                        for (int dx=-1;dx<=1;dx++)
                            slope(x+dx,3,z+edge*2,titanium,edge>0 ? Direction.NORTH : Direction.SOUTH,false);
                        for (int dz=-1;dz<=1;dz++) {
                            slope(x+edge*2,1,z+dz,carbon,across(-edge),false);
                            for (int h=0;h<5;h++) {
                                int arm=x+edge*(h+2);
                                fill(arm,16+h,z+dz,arm,20,z+dz,steel);
                                slope(arm,15+h,z+dz,dz==0 ? carbon : titanium,across(-edge),true);
                            }
                        }
                    }
                }
                fill(s*6,21,z-1,s*52,22,z+1,steel);
            }
            // Clear the former inner pylons and crane hook from previously built berths.
            for (int center : new int[]{34,48,62}) {
                for (int x=6; x<=10; x++) for (int z=center-2; z<=center+2; z++) {
                    for (int y=1; y<=15; y++) {
                        int i=index(s*x,y,z);
                        if (plan[i]!=null) plan[i]=AIR.defaultBlockState();
                    }
                }
                fill(s*8,15,center-1,s*9,17,center+1,steel);
                fill(s*6,14,center-1,s*9,14,center+1,steel);
            }
            for (int x=14; x<=16; x++) for (int y=7; y<=13; y++) {
                plan[index(s*x,y,47)]=AIR.defaultBlockState();
            }
            // Maintenance crane suspended between the two pad rows.
            fill(s*11,15,46,s*48,16,48,RED);
            fill(s*11,14,47,s*48,14,47,BLACK_CONCRETE);
            for (int x=13;x<=46;x+=4) {
                fill(s*x,15,46,s*x,16,48,steel);
                block(s*x,14,46,LAMP);
            }
            int hook = s*38;
            fill(hook-1,13,46,hook+1,14,48,steel);
            fill(hook,8,47,hook,12,47,CHAIN);
            fill(hook-1,7,47,hook+1,8,47,GOLD);
            block(hook,7,47,SHROOMLIGHT);
            for (int x : new int[]{s*18,s*40}) gate(x);
            // Regional markings are large enough to read from the opposite gallery.
            stencil(s*29,7,86,s>0 ? new String[]{"01110","10001","10001","11111","10001","10001","10001"}
                    : new String[]{"11110","10001","10001","11110","10001","10001","11110"});
            // Reserve parts and loading carts clear of fighter wingtips.
            for (int z : new int[]{23,44,72}) {
                for (int i=0;i<3;i++) {
                    int x=s*(47+i%2*2), k=z+i/2*3;
                    fill(x,1,k,x+s,2+i%2,k+1,i==2 ? CUT_COPPER : POLISHED_ANDESITE);
                    fill(x,1,k,x,2+i%2,k,steel);
                    block(x,2,k,i%2==0 ? GOLD : SHROOMLIGHT);
                }
            }
        }
        for (int i=0;i<BAYS.size();i++) parking(BAYS.get(i),i+1);
        for (int s : new int[]{-1,1}) flightHall(s);
        gallery();
        fill(-6,1,87,6,21,87,hull);
        fill(-4,2,87,4,20,87,RED);
        fill(-2,3,87,2,19,87,steel);
        for (int i=-1;i<=1;i++) fill(i,5,i==0?86:87,i,16,87,i==0 ? LAMP : display);
    }

    /** A protected crossing above the shuttle pad. The lower side lanes stay open at both ends. */
    private void gallery() {
        for (int z=28; z<=72; z++) {
            for (int x=-6; x<=6; x++) {
                int a = Math.abs(x);
                Block floor = switch (a) {
                    case 3 -> RED;
                    case 4 -> BLACK_CONCRETE;
                    case 5 -> hull;
                    case 6 -> steel;
                    default -> GRAY_CONCRETE;
                };
                block(x,8,z,floor);
                block(x,14,z,a==0 || a==4 ? BLACK_CONCRETE : steel);
                if (a==2 || a==5) block(x,13,z,POLISHED_BLACKSTONE_SLAB);
                if (a==6) {
                    block(x,9,z,GRAY_STAINED_GLASS);
                    block(x,7,z,steel);
                }
                if (a==3 && z%5==0) block(x,7,z,LAMP);
            }
            if (z==28 || z==38 || z==60 || z==72) {
                for (int s : new int[]{-1,1}) {
                    int x=6*s;
                    fill(x,9,z,x,13,z,steel);
                    fill(x,10,z,x,12,z,strip);
                    slope(5*s,13,z,carbon,across(s),true);
                    slope(5*s,9,z,carbon,across(s),false);
                    fill(5*s,7,z,6*s,7,z,steel);
                    block(5*s,8,z,LAMP);
                }
            }
        }
        for (int step=1; step<=8; step++) {
            for (int z : new int[]{19+step,81-step}) {
                Direction up=z<50 ? Direction.SOUTH : Direction.NORTH;
                for (int x=-2; x<=2; x++) {
                    if (step>1) block(x,step-1,z,steel);
                    stair(x,step,z,up,POLISHED_DEEPSLATE_STAIRS);
                }
                for (int s : new int[]{-1,1}) {
                    fill(s*3,1,z,s*3,step,z,steel);
                    block(s*3,step,z,step%3==1 ? LAMP : RED);
                    slope(3*s,step+1,z,carbon,up,false);
                }
            }
        }
    }

    private void flightHall(int s) {
        // Tall clerestory above the glazed service bays. Open cross aisles connect the two rows.
        for (int z=18; z<=85; z++) {
            int x=29*s;
            fill(x,11,z,x,19,z,LIGHT_GRAY_CONCRETE);
            block(x,11,z,steel);
            block(x,18,z,RED);
            if (z%7>=2 && z%7<=5) block(x,15,z,strip);
            for (int offset : new int[]{-1,1}) {
                slope(x+offset,11,z,carbon,across(-offset),true);
                block(x+offset,0,z,z%4==0 ? LAMP : hull);
            }
            for (int center : new int[]{34,62}) {
                int d=Math.abs(z-center);
                if (d>10 || d<2) continue;
                // A three-wide access door at each crew post connects the inner and outer pads.
                int doorway = Math.abs(z-(center-6));
                fill(x,1,z,x,10,z,d==10 ? steel : LIGHT_BLUE_STAINED_GLASS);
                if (doorway<=1) {
                    fill(x,1,z,x,4,z,AIR);
                    block(x,5,z,steel);
                    block(x,6,z,doorway==0 ? LAMP : RED);
                } else if (doorway==2) {
                    fill(x,1,z,x,6,z,steel);
                    fill(x,2,z,x,4,z,strip);
                }
                if (d==10) {
                    for (int edge : new int[]{-1,1}) {
                        fill(x+edge,1,z,x+edge,10,z,steel);
                        fill(x+edge,2,z,x+edge,9,z,strip);
                    }
                }
                block(x,0,z,LAMP);
            }
        }
        // Red keel bands under each transverse girder, with paired work lights.
        for (int z=20; z<=76; z+=14) {
            for (int x=9; x<=49; x++) {
                fill(s*x,18,z-1,s*x,20,z+1,steel);
                block(s*x,19,z-1,x%11==0 ? hull : RED);
                block(s*x,19,z+1,x%11==0 ? hull : RED);
                if (x%11==5 || x%11==6) {
                    fill(s*x,17,z-1,s*x,17,z+1,hull);
                    block(s*x,16,z,LAMP);
                }
            }
        }
        for (int z : new int[]{26,38,60,70}) {
            fill(s*7,1,z,s*7,8,z,steel);
            fill(s*7,2,z,s*7,6,z,strip);
            slope(s*6,6,z,carbon,across(s),true);
            slope(s*8,7,z,carbon,across(-s),true);
        }
        transport(s);
        for (int z : new int[]{22,74}) loadingCart(s,z);
    }

    /** A parked, twin-engine deck tender. The raised tail and swept wings face the maintenance bay. */
    private void transport(int s) {
        int z=48;
        // Two-tone chin and a recessed, sloping canopy with a central windshield mullion.
        for (int a=11; a<=26; a++) {
            int x=a*s;
            int width=a<13 ? 1 : a<23 ? 2 : 1;
            int roof=a<13 ? 3 : a<16 ? 5 : a<23 ? 6 : 5;
            fill(x,2,z-width,x,roof,z+width,SMOOTH_QUARTZ);
            fill(x,roof,z-1,x,roof,z+1,RED);
            if (a<13) {
                for (int j=-1; j<=1; j++) {
                    slope(x,2,z+j,titanium,across(s),true);
                    slope(x,3,z+j,titanium,across(s),false);
                }
                if (a==12) fill(x,3,z-1,x,3,z+1,RED);
            }
            if (a>=13 && a<=15) fill(x,4,z-1,x,5,z+1,BLACK_CONCRETE);
            for (int side : new int[]{-1,1}) {
                int edge=z+side*width;
                Direction inward = side>0 ? Direction.NORTH : Direction.SOUTH;
                if (a>=13 && a<=22) slope(x,2,edge,titanium,inward,true);
                if (a>=13 && a<=15) {
                    block(x,3,edge,RED);
                    slope(x,4,edge,carbon,inward,false);
                    block(x,5,edge,AIR);
                }
                if (a>=16 && a<=21) {
                    block(x,3,edge,steel);
                    block(x,4,edge,a==16 ? RED : a==21 ? steel : GRAY_CONCRETE);
                    if (a==17 || a==20) block(x,4,edge,display);
                    if (a==18 || a==19) block(x,3,edge,POLISHED_BLACKSTONE_SLAB);
                    block(x,5,edge,a%3==0 ? BLACK_CONCRETE : hull);
                    slope(x,6,edge,titanium,side>0 ? Direction.NORTH : Direction.SOUTH,false);
                }
                if (a==14 || a==22) {
                    block(x,1,z+side,BLACK_CONCRETE);
                    slope(x+s,1,z+side,carbon,across(-s),false);
                    slope(x-s,1,z+side,carbon,across(s),false);
                }
            }
        }
        for (int side : new int[]{-1,1}) {
            for (int i=0; i<=5; i++) {
                int x=s*(17+i/2), k=z+side*(3+i);
                int y=5-i/3;
                fill(x,y,k,x+3*s,y,k,SMOOTH_QUARTZ);
                block(x,y,k,RED);
                slope(x-s,y,k,titanium,across(s),false);
                slope(x+4*s,y,k,titanium,across(-s),false);
                if (i==2 || i==5) fill(x,y,k,x+3*s,y,k,RED);
                if (i==5) {
                    fill(x+s,5,k,x+3*s,5,k,RED);
                    slope(x,5,k,titanium,across(s),false);
                    block(x+3*s,6,k,LAMP);
                }
            }
            int k=z+side*2;
            fill(s*19,6,k,s*25,7,k,RED);
            fill(s*20,7,k,s*24,7,k,hull);
            block(s*19,6,k,BLACK_CONCRETE);
            block(s*19,7,k,steel);
            for (int a=20; a<=24; a++) {
                slope(s*a,7,k+side,titanium,side>0 ? Direction.NORTH : Direction.SOUTH,false);
                block(s*a,6,k+side,a==21 || a==24 ? steel : RED);
            }
            block(s*25,6,k,display);
            slope(s*18,6,k,titanium,across(s),false);
            block(s*12,2,z+side,steel);
            block(s*12,3,z+side,LAMP);
            slope(s*12,3,z+side*2,titanium,across(s),false);
        }
        for (int j=-1; j<=1; j++) {
            slope(s*12,4,z+j,carbon,across(s),false);
            slope(s*13,5,z+j,carbon,across(s),false);
            slope(s*15,6,z+j,titanium,across(s),false);
        }
        block(s*13,4,z,steel);
        for (int i=0; i<4; i++) {
            int x=s*(23+i);
            fill(x,6,z,x,6+i,z,RED);
            slope(x,7+i,z,titanium,across(s),false);
        }
        for (int a=12; a<=25; a++) {
            block(s*a,0,z-5,a%2==0 ? RED : SMOOTH_QUARTZ);
            block(s*a,0,z+5,a%2==0 ? RED : SMOOTH_QUARTZ);
        }
    }

    private void loadingCart(int s,int z) {
        for (int x=32; x<=38; x++) {
            fill(x*s,2,z,x*s,2,z+2,steel);
            if (x==33 || x==37) {
                block(x*s,1,z,BLACK_CONCRETE);
                block(x*s,1,z+2,BLACK_CONCRETE);
            }
            if (x<36) {
                fill(x*s,3,z,x*s,4,z+2,crate);
                if (x==33) fill(x*s,5,z,x*s,5,z+2,steel);
            }
        }
        fill(37*s,3,z,38*s,3,z+2,RED);
        block(38*s,3,z+1,LAMP);
        slope(37*s,4,z+1,carbon,across(s),false);
    }

    private void gate(int x) {
        fill(x-8,1,86,x+8,16,86,hull);
        fill(x-7,1,86,x+7,14,86,steel);
        fill(x-6,1,86,x+6,11,87,AIR);
        fill(x-6,1,87,x+6,11,87,LIGHT_BLUE_STAINED_GLASS);
        for (int s : new int[]{-1,1}) {
            fill(x+7*s,1,86,x+7*s,10,86,LAMP);
            fill(x+8*s,3,85,x+8*s,10,85,RED);
            for (int i=0;i<3;i++) {
                int edge=x+(6-i)*s;
                fill(edge,10+i,86,edge,11,86,steel);
                slope(edge,9+i,86,titanium,across(s),true);
                slope(edge,10+i,85,carbon,across(s),true);
            }
            for (int z=76;z<=85;z++) block(x+5*s,0,z,z%2==0 ? GOLD : BLACK_CONCRETE);
        }
        fill(x-5,13,86,x+5,13,86,display);
        fill(x-7,16,86,x+7,16,86,RED);
        for (int a=-2;a<=2;a++) block(x+a,14-Math.abs(a),85,LAMP);
    }

    private void stencil(int x,int y,int z,String[] rows) {
        fill(x-3,y-1,z,x+3,y+7,z,RED);
        for (int j=0;j<rows.length;j++) for (int i=0;i<5;i++)
            if (rows[j].charAt(i)=='1') block(x+2-i,y+6-j,z,LAMP);
    }

    private void parking(BlockPos bay,int id) {
        int x=bay.getX(), z=bay.getZ();
        for (int i=-8;i<=8;i++) for (int j=-10;j<=10;j++) {
            int a=Math.abs(i),b=Math.abs(j);
            if (a+b>15) continue;
            boolean edge=a==8 || b==10 || a+b==15;
            Block t = a<3 ? steel : (b==6 || b==7 ? POLISHED_ANDESITE : hull);
            if (edge) t = a==0 || b==0 || a+b==15 ? LAMP : (a+b)%2==0 ? SMOOTH_QUARTZ : RED;
            else if (a==6) t = (b%5==0 ? LAMP : SMOOTH_QUARTZ);
            else if (a<=2 && j==8-a) t = LAMP;
            else if (b==4 && a==3) t = LAMP;
            block(x+i,0,z+j,t);
        }
        // Flush pad number bars, with a recessed taxi line in front of each nose.
        for (int i=0;i<1+(id-1)%4;i++) block(x-3+i*2,0,z-8,SMOOTH_QUARTZ);
        for (int j=11;j<=13;j++) block(x,0,z+j,j==12 ? LAMP : GOLD);
    }

    private final Block pale=panel("pale_floor"), duct=panel("air_duct"), joist=panel("ceiling_joist");
    private final Block monitor=panel("wall_monitor"), chair=panel("steel_chair");

    private void bridge() {
        fill(-20,13,-10,20,13,4,steel);
        fill(-13,13,5,13,13,17,steel);
        fill(-20,22,-10,20,22,17,hull);
        fill(-20,14,-10,20,21,-10,steel);
        fill(-20,14,-9,20,21,-9,hull);
        fill(-12,14,17,12,22,17,AIR);
        // Explicit air clears the tall desks, suspended markers and ribs of earlier decks.
        for (int z=-8;z<=9;z++) {
            int width=z<5 ? 19 : 12;
            for (int x=-width;x<=width;x++) {
                for (int y=14;y<=21;y++) plan[index(x,y,z)]=AIR.defaultBlockState();
                int a=Math.abs(x);
                block(x,13,z,a<2 ? pale : a==2 || a==11 ? steel : hull);
                block(x,21,z,a==2 || a==11 ? strip : z%5==0 ? steel : GRAY_CONCRETE);
            }
        }
        // The live view fills the pressure screen. Slanted ribs in front occlude it in depth.
        fill(-12,14,10,12,21,10,hull);
        fill(-12,15,10,12,19,10,BARRIER);
        fill(-12,14,9,12,14,9,hull);
        fill(-12,20,9,12,20,9,hull);
        for (int z=-8;z<=8;z+=4) {
            for (int x=-4;x<=4;x++) {
                section(x,20,z,joist.defaultBlockState().setValue(RotatedPillarBlock.AXIS,Direction.Axis.X));
            }
        }
        for (int side : new int[]{-1,1}) {
            bridgeWing(side);
            operationsPit(side);
            BridgeRib.place(side,this);
            block(side,13,6,strip);
            for(int x=3;x<=10;x++) {
                block(side*x,13,6,x==5 || x==9 ? LAMP : hull);
                if(x==3 || x==6 || x==10) block(side*x,12,5,strip);
            }
        }
        // Recessed egress hatch and its red release. Leave the front of both controls unobstructed.
        fill(-4,14,-9,3,19,-9,steel);
        fill(-3,14,-9,2,18,-9,GRAY_CONCRETE);
        fill(-1,14,-9,0,18,-9,BLACK_CONCRETE);
        fill(-3,16,-9,2,16,-9,RED);
        fill(-3,19,-9,2,19,-9,LAMP);
        fill(-7,14,-8,-5,16,-8,steel);
        block(-6,16,-8,SHROOMLIGHT);
        block(EXIT.getX(),EXIT.getY(),EXIT.getZ(),REDSTONE_BLOCK);

        block(HELM.getX(),HELM.getY(),HELM.getZ(),LAMP);
    }

    /** The red release retracts into the port-side bulkhead, clear of the engineering access. */
    static void ramp(ServerLevel deck,BlockPos origin,boolean open) {
        var steel=panel("dark_panel");
        var strip=panel("deck_light");
        for(int x=-2;x<=2;x++) {
            int a=Math.abs(x);
            var base=origin.offset(-6+x,13,-8);
            deck.setBlock(base.offset(0,5,-1),steel.defaultBlockState(),QUIET);
            for(int y=1;y<=4;y++) {
                Block block;
                if(a==2) block=y==2 || y==3 ? strip : steel;
                else if(y==4) block=open ? (a==0 ? LAMP : panel("gold_panel")) : RED;
                else if(open) block=AIR;
                else block=x!=0 ? steel : y==1 ? REDSTONE_BLOCK : y==3 ? SHROOMLIGHT : steel;
                deck.setBlock(base.above(y),block.defaultBlockState(),QUIET);
                if(a<2 && y<4)
                    deck.setBlock(base.offset(0,y,-1),(open?CYAN_CONCRETE:panel("titanium_panel")).defaultBlockState(),QUIET);
            }
            if(a<2) {
                deck.setBlock(base,(a==0?BLACK_CONCRETE:open?GOLD:RED).defaultBlockState(),QUIET);
                if(a==1) {
                    deck.setBlock(base.south(),strip.defaultBlockState(),QUIET);
                    deck.setBlock(base.south(2),steel.defaultBlockState(),QUIET);
                }
            }
        }
    }

    public static boolean isDropTable(BlockPos pos) {
        return pos.getY()==14 && pos.getX()>=7 && pos.getX()<=11 && pos.getZ()>=-7 && pos.getZ()<=-6;
    }

    void section(int x,int y,int z,BlockState state) {
        plan[index(x,y,z)]=state;
    }

    private void facing(int x,int y,int z,Block block,Direction front) {
        section(x,y,z,block.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING,front));
    }

    private void desk(int x,int y,int z,Direction facing,boolean corner) {
        plan[index(x,y,z)]=HolotableBlock.state(console,facing,corner);
    }

    private void bridgeWing(int s) {
        fill(s*20,14,-9,s*20,21,17,steel);
        fill(s*20,15,-8,s*20,16,3,hull);
        for (int z=-8;z<=9;z++) {
            // Service conduits with collars, set into the shoulders of the roof.
            for (int i : new int[]{5,6,12}) {
                int y=i==12 ? 19 : 20;
                plan[index(s*i,y,z)]=z%5==0 ? steel.defaultBlockState()
                        : duct.defaultBlockState().setValue(RotatedPillarBlock.AXIS,Direction.Axis.Z);
            }
            block(12*s,20,z,hull);
            if (z<4) {
                slope(18*s,20,z,titanium,across(s),true);
                block(19*s,20,z,steel);
                block(19*s,16,z,z%4==0 ? strip : display);
                block(19*s,15,z,steel);
                if (z%4==0) fill(19*s,17,z,19*s,19,z,hull);
            } else {
                slope(11*s,19,z,titanium,across(s),true);
                slope(12*s,18,z,titanium,across(s),true);
                block(11*s,20,z,hull);
            }
        }
        for (int i=3;i<=11;i++) {
            desk(i*s,14,8,Direction.NORTH,i==3 || i==11);
            if (i==4 || i==7 || i==10) facing(i*s,15,8,monitor,Direction.NORTH);
        }
        // A short plotting table opposite the recessed exit hatch.
        if (s>0) {
            for (int x=7;x<=11;x++) {
                desk(x,14,-6,Direction.SOUTH,x==7 || x==11);
                block(x,13,-5,x==9 ? strip : steel);
                fill(x,14,-9,x,19,-9,steel);
                block(x,18,-9,x==9 ? strip : hull);
                if(x==7 || x==11) {
                    fill(x,15,-8,x,18,-8,hull);
                    block(x,16,-8,strip);
                } else if(x==9) {
                    block(x,16,-9,display);
                } else {
                    facing(x,16,-8,monitor,Direction.SOUTH);
                }
                block(x,14,-7,x==9 ? panel("holotable_emitter") : panel("holotable_deck"));
            }
        } else {
            for (int z=-6;z<=0;z++) desk(-16,14,z,Direction.EAST,z==-6 || z==0);
            for (int z=-6;z<=0;z+=3) facing(-15,14,z,chair,Direction.WEST);
            fill(-17,14,-6,-17,14,0,POLISHED_DEEPSLATE_SLAB);
        }
    }

    private void operationsPit(int s) {
        // Three blocks below the axial walkway, with stairs down from the aft crosswalk.
        fill(s*3,10,-4,s*10,10,4,POLISHED_DEEPSLATE);
        for (int z=-4;z<=4;z++) {
            for (int x=3;x<=10;x++) {
                // Clear the previous seating layout as well as the old solid floor.
                for (int y=11;y<=13;y++) section(s*x,y,z,AIR.defaultBlockState());
                block(s*x,10,z,x==5 || x==8 ? steel : GRAY_CONCRETE);
            }
            for (int wall : new int[]{2,11}) {
                int sign=wall==2 ? -1 : 1;
                int x=s*wall;
                fill(x,10,z,x,12,z,steel);
                block(x,12,z,z%3==0 ? steel : display);
                if (z==-4 || z==4 || (wall==2 && z==s)) continue;
                desk(x-sign*s,11,z,across(-sign*s),Math.abs(z)==3);
                if (Math.floorMod(z+s,3)==0) facing(x-2*sign*s,11,z,chair,across(sign*s));
                if (z%3==0) facing(x-sign*s,12,z,monitor,across(-sign*s));
            }
        }
        for (int z : new int[]{-5,5}) {
            fill(s*3,10,z,s*10,12,z,steel);
            for (int x=3;x<=10;x++) {
                block(x*s,12,z,x==4 || x==7 || x==8 ? display : steel);
                if (z>0) {
                    block(x*s,13,z,steel);
                    if (x%3!=0) facing(x*s,12,4,monitor,Direction.NORTH);
                }
            }
        }
        for (int i=0;i<3;i++) {
            for (int x=6;x<=7;x++) {
                fill(x*s,11,-4+i,x*s,12-i,-4+i,steel);
                stair(x*s,13-i,-4+i,Direction.NORTH,POLISHED_ANDESITE_STAIRS);
            }
        }
        if (s>0) {
            for (int x=5;x<=8;x++) desk(x,11,4,Direction.NORTH,x==5 || x==8);
        } else {
            for (int z=1;z<=3;z++) desk(-6,11,z,Direction.WEST,z!=2);
        }
    }

    private void stair(int x,int y,int z,Direction facing,Block material) {
        plan[index(x,y,z)] = material.defaultBlockState().setValue(StairBlock.FACING,facing);
    }

    private void stairway(int s) {
        int x=s*16;
        fill(x-2,1,17,x+2,19,17,AIR);
        for (int i=0;i<=12;i++) {
            int z=5+i, y=13-i;
            fill(x-2,y-1,z,x+2,y-1,z,steel);
            for (int dx=-2;dx<=2;dx++) stair(x+dx,y,z,Direction.NORTH,
                    Math.abs(dx)==2 ? POLISHED_DEEPSLATE_STAIRS : SMOOTH_QUARTZ_STAIRS);
            for (int side : new int[]{-1,1}) {
                int wall=x+3*side;
                fill(wall,y-1,z,wall,21,z,steel);
                block(wall,y+1,z,RED);
                block(wall,y+2,z,i%3==0 ? LAMP : hull);
                block(wall,y+3,z,display);
            }
            fill(x-2,y+6,z,x+2,y+6,z,steel);
            for (int dx=-2;dx<=2;dx++)
                if (Math.abs(dx)==2 || i%3!=0) slope(x+dx,y+5,z,Math.abs(dx)==2 ? titanium : carbon,Direction.SOUTH,true);
            if (i%3==0) fill(x-1,y+6,z,x+1,y+6,z,LAMP);
        }
        fill(x-3,17,4,x+3,19,4,steel);
        fill(x-2,18,4,x+2,18,4,RED);
        block(x-2,17,4,LAMP);
        block(x+2,17,4,LAMP);
        fill(x-3,5,18,x+3,7,18,steel);
        fill(x-2,6,18,x+2,6,18,RED);
        block(x-2,5,18,LAMP);
        block(x+2,5,18,LAMP);
    }

    private void install(ServerLevel level,BlockPos origin) {
        var pos=new BlockPos.MutableBlockPos();
        for (int z=-10;z<=87;z++) for (int x=-53;x<=53;x++) {
            for (int y=0;y<HEIGHT;y++) {
                BlockState state=plan[index(x,y,z)];
                if (state!=null) level.setBlock(pos.setWithOffset(origin,x,y,z),state,QUIET);
            }
        }
        // Remove the seven old placards when refitting an existing berth.
        for(BlockPos old:List.of(at(-6,15,-7),at(1,15,5),at(-1,15,5),at(16,17,3),at(-16,17,3),at(16,5,19),at(-16,5,19)))
            level.setBlock(origin.offset(old),AIR.defaultBlockState(),QUIET);
        new ShipInterior(level,origin).build();
    }
}
