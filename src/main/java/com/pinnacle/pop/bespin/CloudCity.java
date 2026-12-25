package com.pinnacle.pop.bespin;

import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.city.Furnishings;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.Arrays;

import static java.lang.Math.*;
import static net.minecraft.world.level.block.Blocks.*;

/** One reusable vertical slice. All architectural heights are relative to the street paving.
 * Live chunks, height queries and Distant Horizons sample exactly the same geometry. */
public final class CloudCity {
    public static final int MIN = -64, HEIGHT = 512;
    private static final int ZERO = Bespin.STREET - 1 - MIN;
    private static final BlockState AIR_STATE = AIR.defaultBlockState(),
            IVORY = SMOOTH_QUARTZ.defaultBlockState(), PANEL = WHITE_CONCRETE.defaultBlockState(),
            FLUTE = QUARTZ_PILLAR.defaultBlockState(), BLUSH = WHITE_TERRACOTTA.defaultBlockState(),
            RUST = RED_TERRACOTTA.defaultBlockState(), BRONZE = BROWN_TERRACOTTA.defaultBlockState(),
            METAL = SMOOTH_STONE.defaultBlockState(), SHADE = GRAY_CONCRETE.defaultBlockState(),
            COPPER = WAXED_CUT_COPPER.defaultBlockState(), TEAL = WAXED_OXIDIZED_COPPER.defaultBlockState(),
            GLASS = WHITE_STAINED_GLASS.defaultBlockState(), BLUE = LIGHT_BLUE_STAINED_GLASS.defaultBlockState(),
            STRIP = SEA_LANTERN.defaultBlockState(), WARM = OCHRE_FROGLIGHT.defaultBlockState(),
            ROD = END_ROD.defaultBlockState(), SLAB = SMOOTH_QUARTZ_SLAB.defaultBlockState(),
            SOFFIT = SLAB.setValue(SlabBlock.TYPE, SlabType.TOP),
            CAP = POLISHED_BLACKSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP),
            BLOOM = FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true),
            HEDGE = AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true),
            CHAIR = Furnishings.state("pinnacleofpower:bespin_shell_chair"),
            TEA = Furnishings.state("pinnacleofpower:bespin_tea_table"),
            OPAL = Furnishings.state("pinnacleofpower:bespin_opal_lamp"),
            RUG = WHITE_CARPET.defaultBlockState(), PIPING = LIGHT_GRAY_CARPET.defaultBlockState(),
            LIFT = Coruscant.LIFT.get().defaultBlockState();
    private final BlockState[] column = new BlockState[HEIGHT];

    private void put(int y, BlockState material) { column[ZERO+y] = material; }
    private void fill(int bottom, int top, BlockState material) {
        Arrays.fill(column, ZERO+bottom, ZERO+top+1, material);
    }

    private static BlockState seat(int x, int z) {
        Direction back = abs(x) > abs(z) ? x > 0 ? Direction.EAST : Direction.WEST
                : z > 0 ? Direction.SOUTH : Direction.NORTH;
        return SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, back);
    }

    private static BlockState chair(int backX, int backZ) {
        return CHAIR.setValue(BlockStateProperties.HORIZONTAL_FACING,
                seat(backX,backZ).getValue(StairBlock.FACING).getOpposite());
    }

    // A tea setting seen from either end of its long axis. Leave space between
    // the two seats and the table, and crop the rug corners.
    private void salon(int x, int z, int floor) {
        int a = abs(x), b = abs(z);
        if (a>3 || b>2 || a+b>4) return;
        if (a==2 && b==0) put(floor+1,chair(x,0));
        else if (a+b==0) put(floor+1,TEA);
        else put(floor+1,a+b==4 || a==3 || b==2 ? PIPING : RUG);
    }

    public static boolean inBounds(int x, int z) {
        return x >= -606 && x <= 606 && z >= -606 && z <= 606;
    }

    public BlockState[] build(int x, int z) {
        Arrays.fill(column, AIR_STATE);
        int a = min(abs(x),abs(z)), b = max(abs(x),abs(z));
        if (!inBounds(x,z)) return column;
        int r = radius(x,z);
        if (r > 512) {
            dock(a,b);
            return column;
        }
        hull(r,a,b);
        if (r<=61) refinery(r,a,b);
        if (r >= 493) gallery(x,z,r,a);
        else if (r <= 49) rotunda(x,z,r,44);
        else if (a <= 34 && abs(b-420) <= 34 && radius(a,b-420) <= 34)
            precinct(x,z,radius(a,b-420));
        else street(x,z,r);
        return column;
    }

    private static int radius(int x, int z) { return (int)round(sqrt(x*x + z*z)); }

    // A shallow double skin flares out from the gas intake, with recessed luminous service bands.
    private void hull(int r, int a, int b) {
        int bottom = -24 - (int)(118 * pow(1-r/512.0, 2.5));
        int edge = 512-r;
        boolean seam = r%37 < 2 || a%48 == 0 || (b-a)%96 == 0;
        fill(bottom,bottom+2,seam ? BRONZE : r%37 == 2 ? COPPER : METAL);
        fill(-2,-1,PANEL);
        if (edge <= 15) {
            if (edge <= 2 || edge == 15 || a%12 < 2) fill(bottom,-2,BRONZE);
            for (int y = -21; y <= -3; y += 8) {
                if (edge < 6) fill(y,y+2,edge < 2 ? BLUSH : METAL);
                if (edge == 2) fill(y+3,y+5,a%12 < 2 ? SHADE : a%4 == 0 ? STRIP : BLUE);
                if (edge < 3) put(y-1,COPPER);
            }
        }
        if (r <= 57) {
            int foot = r <= 9 ? -277 : -142 - (int)(61 * pow((57-r)/48.0,2));
            fill(foot,bottom, r%10 < 2 ? SHADE : BRONZE);
            if (r <= 12 || r >= 46) {
                for (int y = foot; y < bottom; y += 13) {
                    put(y,METAL);
                    put(y+1,a%3 == 0 ? STRIP : COPPER);
                }
            }
        }
    }

    private void dock(int a, int b) {
        int d = radius(a,b-Bespin.PORT.getZ());
        if (d <= 38) {
            fill(-5, -1, d >= 37 ? BRONZE : METAL);
            put(-3, d == 38 ? STRIP : PANEL);
            if (d < 36) fill(-8+(d/12),-6+(d/12),SHADE);
            put(0, d == 37 || d == 25 && a%6 < 4 ? STRIP : d == 24 || d == 32 ? COPPER
                    : d <= 5 || d == 18 ? IVORY : d < 25 ? PANEL : METAL);
            if (d == 37 && (a > 7 || b > 568)) {
                put(1,SLAB);
                if (a%12==0) { put(1,BRONZE); put(2,ROD); }
            }
        } else if (a <= 7 && b < 568) {
            fill(-4,-1,BRONZE);
            put(0,a == 5 ? STRIP : a >= 6 ? METAL : IVORY);
            if (a == 7) { put(1,GLASS); put(2,SLAB); }
        }
    }

    // Equal angular bays keep each pendant on the centre line as the corridor bends.
    private void gallery(int x, int z, int r, int a) {
        int u = (int)round(atan2(z,x)*160/PI);
        int bay = floorMod(u,4);
        int t = (int)round((atan2(z,x)*160/PI-u)*10);
        int d = r-493;
        boolean gate = a <= 5 || bay == 0 && abs(t) <= 3;
        boolean rib = abs(t) == 5;
        put(0,d == 3 || d == 8 ? BLUSH : d == 15 ? STRIP : IVORY);
        if (a<=10 && d>=12 && d<=16) {
            // Backlit portal pylons above the four bridges.
            int arch = 13-max(0,a-5);
            if (a>=8) {
                fill(1,arch, a==9 ? BLUSH : FLUTE);
                if (d==16 && a==9) fill(2,arch-1,STRIP);
            }
            put(arch,d==16 ? BRONZE : STRIP);
            put(arch+1,IVORY);
            if (a==8 && d==14) { fill(11,16,COPPER); fill(17,18,WARM); put(19,SLAB); }
        }
        if (d > 13) {
            if (d == 19 && a > 7) { put(1,GLASS); put(2,SLAB); }
            return;
        }
        put(9,d==1 || d==10 ? PANEL : d==13 ? BRONZE : IVORY);
        if (d == 0 || d == 12) {
            boolean open = d==0 ? gate : a<=5;
            fill(open ? 6 : 1,8,rib ? FLUTE : d==12 ? GLASS : abs(t)<2 ? PANEL : BLUSH);
            put(8,BRONZE);
            if (open) put(6,IVORY);
        }
        if (d == 1 || d == 11) {
            if (!(d==1 ? gate : a<=5)) put(1,IVORY);
            put(8,IVORY);
            if (rib && a>5 && !(d==1 && gate)) fill(1,8,FLUTE);
        }
        // Coved window heads and a low inset panel carry the curve around the bays.
        if (d==10 || d==2) {
            put(8,seat(d==10 ? x : -x,d==10 ? z : -z).setValue(StairBlock.HALF,Half.TOP));
        }
        if (d==0 && !gate && !rib) {
            put(1,IVORY); put(2,PANEL); put(7,IVORY);
            if (abs(t)==3) fill(3,6,FLUTE);
        }
        if (d==1 && !gate && abs(t)==3) {
            put(3,SOFFIT); put(4,OPAL); put(5,SLAB);
        }
        if (rib && d>=2 && d<=10) {
            put(8,SOFFIT);
            if (d==2 || d==10) put(7,IVORY);
            if (d==2 && a>6) planter(0);
            if (d==5) { put(8,IVORY); put(7,ROD); put(6,OPAL); }
        }
        if (a>7 && bay==2 && abs(t)<=3 && d>=8 && d<=10) {
            if (d==9 && abs(t)==2) put(1,chair(-t*z,t*x));
            else if (d==9 && t==0) put(1,TEA);
            else put(1,abs(t)==3 ? PIPING : RUG);
        } else if (a>7 && bay!=0 && abs(t)<=2 && d==10) put(1,abs(t)==2 ? SLAB : seat(x,z));
        if (a>7 && bay%2==1 && t==0 && d==8) table(0);
    }

    private void table(int y) { put(y+1,ROD); put(y+2,SLAB); }
    private void planter(int y) { put(y+1,BLUSH); put(y+2,HEDGE); put(y+3,BLOOM); }
    private void pendant(int ceiling) {
        put(ceiling,BRONZE); put(ceiling-1,WARM); put(ceiling-2,CAP);
    }

    // A sunburst of glazing over a stepped reflecting pool. Four arched entrances line up with the avenues.
    private void rotunda(int x, int z, int r, int wall) {
        int a = min(abs(x),abs(z)), b = max(abs(x),abs(z));
        boolean grand = wall == 44;
        int eave = grand ? 21 : 14;
        double spoke = atan2(z,x)*16/PI;
        double offset = abs(spoke-rint(spoke));
        boolean rib = offset*r < 6;
        boolean door = a <= 6;
        int d = wall-r;
        put(0, r == wall-4 || r == 12 ? BRONZE : r == 11 || r == wall-5 ? STRIP
                : r == 16 || a == 6 ? BLUSH : rib && r>16 ? PANEL : IVORY);
        if (d < -3) return;
        int roof = eave+(int)round(min(12,max(0,d)*.5));
        put(roof,d < -1 ? RUST : d == 0 ? COPPER : r <= 8 ? BLUE : rib || d < 3 ? IVORY : GLASS);
        if (rib || d < 2) put(roof-1,d<0 ? BRONZE : PANEL);
        if (r == 9 || r == wall-6) {
            put(roof-1,STRIP);
            put(roof,IVORY);
        }
        if (d==0) {
            fill(door ? 11-max(0,a-3) : 1,eave-1,GLASS);
            if (!door) fill(1,2,IVORY);
            fill(eave-4,eave-3,BLUSH);
        }
        if ((d==1 || d==-1 || d==0) && (rib && !door || a==7)) {
            fill(1,eave-1,FLUTE);
            fill(1,2,BLUSH);
            put(eave-3,STRIP);
        }
        if (abs(d)<=2 && a<=7) {
            int h = 11-max(0,a-3);
            fill(h,h+1,IVORY);
            put(h+2,BRONZE);
            if (a==7) fill(1,h,IVORY);
        }
        if (r <= 10) {
            put(0,r%3==0 ? STRIP : TEAL);
            put(1,r==10 ? SLAB : BLUE);
            if (r<=4) {
                put(1,IVORY); put(2,r==4 ? SLAB : IVORY);
                if (r<=2) fill(3,5,r==2 ? STRIP : FLUTE);
            }
            // Four curved blades forming an open, twisting tower of light.
            for (int h=6; h<eave && grand; h++) {
                double angle=(h-6)*.16;
                double span=1.6+4*sin(PI*(h-6)/(eave-6));
                int dx=(int)round(span*cos(angle)), dz=(int)round(span*sin(angle));
                int along = min(abs(x-dx)+abs(z-dz),abs(x+dx)+abs(z+dz));
                int across = min(abs(x+dz)+abs(z-dx),abs(x-dz)+abs(z+dx));
                if (min(along,across)<=1) put(h,r<=2 ? STRIP : h%5==0 ? TEAL : IVORY);
            }
        }
        if (!grand && r<=2) {
            fill(6,10,r==2 ? BLUE : STRIP);
            if (r==0) fill(11,15,ROD);
        }
        if (r == wall-9 && offset*r<3 && !door) {
            fill(eave-4,roof-1,ROD);
            put(eave-4,OPAL);
        }
        if (grand && a >= 11 && a <= 20 && b <= 26) {
            if (b==26 || a==11 && b>=15 || b==15) put(1,SLAB);
            else if (b>=16 && a<20) {
                put(0,TEAL);
                put(1,(a+b)%7==0 ? BLOOM : HEDGE);
                if (a==14 && b==21) { fill(1,6,FLUTE); fill(7,9,BLOOM); }
                int crown = radius(a-14,b-21);
                if (crown<=4) fill(6+crown/2,10-crown/2,crown<3 ? BLOOM : HEDGE);
            }
        }
        if (a>=8 && a<=12 && b==wall-6) put(1,seat(x,z));
        if (a==10 && b==wall-8) table(0);
        if (a==13 && b==wall-6) planter(0);
        if (grand) {
            // The dome frames a floating ring with pendant lights on the radial ribs.
            if (r==15 || r==16) {
                put(23,r==15 ? SOFFIT : IVORY);
                put(24,r==15 ? STRIP : BLUSH);
                if (r==16 && offset<.12) {
                    fill(25,roof-1,ROD);
                    put(22,OPAL);
                }
            }
            // Dedicated lounge islands in the quieter diagonal bays.
            salon(x<0 ? x+23 : x-23,abs(z)-23,0);
            if (a==8 && b==31) put(0,LIFT);
            if (abs(a-8)+abs(b-31)==1) put(0,TEAL);
        }
    }

    // Each cardinal landing has its own civic hall around the same clear crossing.
    private void precinct(int x, int z, int r) {
        int u = abs(x) > abs(z) ? abs(x)-420 : x;
        int v = abs(x) > abs(z) ? z : abs(z)-420;
        rotunda(u,v,r,29);
        int a = abs(u), b = abs(v);
        if (x < -380) {
            // West conservatory: a flowering canopy above the pool and four sunken beds.
            int tree = radius(a-11,b-11);
            if (tree<=4) {
                put(1,tree==4 ? SLAB : HEDGE);
                if (tree==0) fill(2,8,FLUTE);
                fill(7+tree/2,12-tree/2,tree<=2 ? BLOOM : HEDGE);
                if (tree==1) put(7,WARM);
            }
            if (r<=6) {
                if (r<=1) fill(3,13,FLUTE);
                fill(12+r/2,19-r/2,r%3==0 ? HEDGE : BLOOM);
            }
        } else if (x > 380) {
            // East reading galleries: paired stacks with skylights over the aisles.
            if ((a==9 || a==15) && b>=6 && b<=14) {
                fill(1,5,b%4==2 ? FLUTE : BOOKSHELF.defaultBlockState());
                put(6,SLAB);
                if (b%4==2) put(7,ROD);
            }
            if (a==12 && b==10) { put(1,TEA); fill(5,19,ROD); put(4,OPAL); }
            else if (a>=11 && a<=13 && b>=7 && b<=13) put(1,a==12 ? RUG : PIPING);
            if (a==12 && (b==8 || b==12)) put(1,chair(0,v-Integer.signum(v)*10));
            if (r<=3) {
                fill(2,12,r==3 ? BLUE : STRIP);
                fill(13,14,IVORY);
            }
        } else if (z < 0) {
            // North exchange: four copper trading islands, screens and suspended price boards.
            if (a>=7 && a<=16 && b>=9 && b<=15) {
                if (a==7 || a==16 || b==9 || b==15 && a!=11) {
                    put(1,COPPER); put(2,SLAB);
                }
                if (a==7 || a==16) {
                    if (b==9 || b==15) fill(1,8,FLUTE);
                    else fill(6,7,BLUE);
                }
                put(8,b==9 || b==15 ? BRONZE : a%3==1 ? WARM : IVORY);
                if (b==9 && a%3==1) put(3,TEAL);
            }
            if (r<=2) fill(4,15,r==2 ? COPPER : WARM);
            if (r==5 || r==6) { put(8,BRONZE); put(9,WARM); put(10,COPPER); }
        } else {
            // South arrivals: banks of seats and an illuminated flight desk on each side.
            if (a>=11 && a<=15 && (b==7 || b==13)) put(1,seat(0,v-Integer.signum(v)*10));
            salon(u<0 ? u+13 : u-13,b-10,0);
            if (a==13 && b==10) { fill(7,19,ROD); put(6,OPAL); }
            if (a==17 && b==6) planter(0);
            if (a==18 && b%4==0 && b<=4) put(3,OPAL);
            if ((a==18 || a==21) && b==5) { fill(4,7,FLUTE); put(3,IVORY); }
            if (a>=17 && a<=21 && b<=5) put(8,b==5 || a==17 ? BLUSH : IVORY);
            if (a==18 && b<=5) { put(1,b%4==0 ? STRIP : TEAL); put(2,b%4==0 ? IVORY : SLAB); }
            if (a==21 && b<=5) {
                fill(1,6,IVORY);
                fill(3,5,b%3==0 ? BRONZE : BLUE);
                put(6,STRIP);
            }
        }
    }

    private void street(int x, int z, int r) {
        int i = floorDiv(x,56), j = floorDiv(z,56);
        int cx = i*56+28, cz = j*56+28;
        int u = x-cx, v = z-cz;
        int a = min(abs(u),abs(v)), b = max(abs(u),abs(v));
        int centre = radius(cx,cz);
        int seed = (i*73856093) ^ (j*19349663);
        seed = (seed ^ seed>>>15)*0x45d9f3b & 0x7fffffff;
        boolean lot = centre<=457 && centre>50 && !(min(abs(cx),abs(cz))==28 && max(abs(cx),abs(cz))==420);
        put(0, b==24 ? BLUSH : b==25 && a%8<3 ? STRIP : b==23 ? METAL
                : b==28 || r==482 ? PANEL : IVORY);
        if (b>=23) {
            if (a==18 && b==23) {
                fill(1,4,FLUTE);
                fill(5,6,WARM);
                put(7,SLAB);
            }
            if (b==23 && a>=11 && a<=15) put(1,seat(-u,-v));
            if (b==23 && a==16) planter(0);
            return;
        }
        if (!lot || seed%9==0) {
            if (lot) court(a,b,seed);
            else if (r>463 && r<485) {
                int distance = min(abs(x),abs(z));
                if (distance>10 && distance%40>=10 && distance%40<=26) {
                    if (r==468 || r==472) put(1,SLAB);
                    if (r>=469 && r<=471) { put(0,TEAL); put(1,r==470 ? BLOOM : HEDGE); }
                }
            }
            return;
        }
        int style = seed%4;
        int dist = switch (style) {
            case 0 -> max(b,a+b-11);
            case 1 -> max(b,(a+b)*3/4);
            default -> radius(u,v);
        };
        int width = 13 + seed/13%6;
        if (dist > width+3) {
            if (b<=21 && b>=19 && a>4 && a<=19) {
                put(0,TEAL);
                if (b==20 && a%5==1) planter(0);
                else if (b==19) put(1,HEDGE);
            }
            return;
        }
        int levels = 2 + seed/73%5 + (457-centre)/70;
        if (style==3) levels = 2+levels/3;
        if (abs(cx)==84 && abs(cz)==28) levels = 14;
        if (abs(cx)==84 && cz==420) levels = 7;
        tower(u,v,a,b,dist,width,levels,style,seed);
    }

    private void court(int a, int b, int seed) {
        int d = radius(a,b);
        if (d<=12) {
            put(0,d%4==0 ? STRIP : TEAL);
            put(1,d==12 ? SLAB : BLUE);
            if (d<=3) {
                fill(1,4,IVORY);
                if (d==1) fill(5,9,STRIP);
                if (d==0) fill(5,12,COPPER);
            }
        }
        if (b>=14 && b<=20 && a>=6 && a<=18) {
            if (b==14) put(1,SLAB);
            else if (b==20 || a==6 || a==18) put(1,HEDGE);
            else if (a==10 && b==17) { fill(1,5,FLUTE); put(6,STRIP); }
            int d2 = radius(a-10,b-17);
            if (d2<=3) fill(6,10-d2,(seed&1)==0 ? BLOOM : HEDGE);
        }
    }

    // A second destination beneath the central light court, overlooking the intake shaft.
    private void refinery(int r, int a, int b) {
        if (r<=19) {
            if (r==18 || r==19) fill(-117,-4,SHADE);
            if (r==17) for (int h=-105; h<=-13; h+=12) put(h,a%5==0 ? WARM : COPPER);
            if (r==5 || r==10 && a%3==0) fill(-118,-3,r==5 ? BRONZE : STRIP);
            if (r>=18) fill(-30,-20,BLUE);
            return;
        }
        put(-31,r==26 || r==38 ? WARM : a==6 || r%11==0 ? COPPER : METAL);
        put(-15,r%8==0 ? WARM : SHADE);
        if (r==61) fill(-31,-15,BRONZE);
        if (r==20) { put(-30,SHADE); put(-29,GLASS); }
        if (a>=10 && b>=34 && b<=50 && (a%8==0 || a%8==1)) {
            fill(-30,-15,a%8==1 ? SHADE : COPPER);
            fill(-24,-22,WARM);
        }
        if (r>=58 && a%5<2) fill(-30,-15,r==58 ? COPPER : SHADE);
        if (r==23 && a%7==0) { fill(-30,-15,BRONZE); fill(-28,-24,STRIP); }
        if (a==8 && b==31) put(-31,LIFT);
    }

    // Glazed drums alternate with chamfered slab towers. The floor plate projects past
    // the window line and the last storey broadens into a lantern beneath a stepped cap.
    private void tower(int x, int z, int a, int b, int d, int width, int levels, int style, int seed) {
        BlockState accent = switch (seed/7%5) {
            case 0 -> TEAL;
            case 1,2 -> RUST;
            case 3 -> COPPER;
            default -> BLUSH;
        };
        int depth = width-d;
        int top = levels*12;
        boolean rib = a%6==4 || a==b;
        boolean entry = a<=3;
        for (int floor=0; floor<levels; floor++) {
            int y=floor*12;
            boolean lounge = floor==levels-1;
            int inset = floor==0 || lounge ? 0 : style==0 ? 1 : 2;
            int face = depth-inset;
            if (face >= -1) {
                put(y,face<=0 ? BRONZE : face==1 ? PANEL : IVORY);
                if (face<=1 && floor!=0) put(y-1,face==-1 ? SOFFIT : PANEL);
            }
            if (face==-2 && (floor==0 || lounge || floor%3==0)) put(y,SLAB);
            if (face==0) {
                int sill = floor==0 && entry ? 7-max(0,a-2) : 1;
                fill(y+sill,y+11,PANEL);
                if (sill==1 && !rib) {
                    fill(y+2,y+(lounge ? 9 : 6),GLASS);
                    if (!lounge) put(y+7,BLUSH);
                }
                put(y+10,BRONZE);
            }
            if (face==-1 && rib && !(entry && floor==0)) {
                fill(y+1,y+11,FLUTE);
                put(y+1,METAL);
                put(y+9,lounge ? STRIP : accent);
            }
            if (face==-1 && !rib && lounge && a%3==0) fill(y+3,y+8,STRIP);
            if (face==-1 && (!entry || floor>0)) put(y+1,SLAB);
            if (face==-1 && (floor%3==0 || lounge)) {
                put(y+9,accent);
                put(y+10,a%3==0 ? STRIP : BRONZE);
                put(y+11,accent);
            }
            if (floor==0 && abs(face)<=2 && entry) {
                int arch = 7-max(0,a-2);
                put(arch,IVORY);
                put(arch+1,STRIP);
                put(0,IVORY);
            }
            if (face>0) furnish(x,z,a,b,y,width-inset,seed,lounge);
        }
        if (depth>=-2) {
            put(top,depth==-2 ? SLAB : IVORY);
            if (depth>=-1) put(top-1,BRONZE);
        }
        if (depth>=0) {
            int crown = style==0 ? width/2 : style==3 ? width+3 : width;
            int rise = (int)round(crown*sqrt(1-(double)d*d/(width*width)));
            int cap = top+rise;
            fill(max(top,cap-4),cap, rise%7==2 ? accent : rise%7==3 ? METAL : IVORY);
            if (d<=3) fill(cap,top+crown+2,d==3 ? accent : PANEL);
            if (d<=1 && style!=3) fill(top+crown+3,top+crown+9,BRONZE);
            if (d==0 && style!=3) { fill(top+crown+10,top+crown+15,COPPER); put(top+crown+16,ROD); }
        }
    }

    private void furnish(int x, int z, int a, int b, int y, int width, int seed, boolean lounge) {
        int room = lounge ? 0 : (seed/5+y/12)%4;
        BlockState trim = room==1 ? TEAL : room==2 ? COPPER : BLUSH;
        if (b==0) put(y,LIFT);
        else if (b==1 || b==width-4) put(y,trim);
        if (b==2 && a==2) {
            fill(y+1,y+10,FLUTE);
            put(y+2,STRIP);
            put(y+9,trim);
        }
        if (b==3 || b==width-3) put(y+11,a%5==1 ? STRIP : SOFFIT);
        if (lounge) {
            // Keep the central lift and the perimeter walk clear. Each corner
            // has a tea setting beneath its own pool of light.
            int centre = width/2;
            if (b==centre && a==b) { fill(y+6,y+11,ROD); put(y+5,OPAL); }
            if (a>=3) salon(x-Integer.signum(x)*centre,abs(z)-centre,y);
            if (a==2 && b==width-3) planter(y);
            if (b==width-2 && a<=2) put(y+1,seat(x,z));
            if (b==4 && a<=2) put(y,BLUSH);
            if (b==width-1 && a<=3) put(y+8,SOFFIT);
            return;
        }
        if (a==4 && b==6) { put(y+11,ROD); pendant(y+10); }
        if (a<3) return; // keep a clear aisle to each of the four entrances
        if (a==4 && b==width-3) planter(y);
        if (room==0 || y==0 && room==3) {
            // Salon with little cafe tables.
            if (b==8 && a<=6) put(y+1,seat(x,z));
            if (b==6 && a==4) put(y+1,TEA);
            if (b==5 && a==3) put(y+1,chair(-x,-z));
            if (b==7 && a<=5) put(y+1,RUG);
            if (b==8 && a==7) put(y+1,SLAB);
        } else if (room==1) {
            // Conservatory
            if (b>=6 && b<=8 && a>=4) {
                put(y+1,IVORY); put(y+2,HEDGE);
                if (a%3==1) put(y+3,BLOOM);
                if (a==5 && b==7) { fill(y+3,y+5,FLUTE); fill(y+6,y+7,BLOOM); }
                if (a>=4 && a<=6) put(y+6,HEDGE);
            }
        } else if (room==2) {
            // Reading room
            if (b==8 && a<=6) {
                fill(y+1,y+4,BOOKSHELF.defaultBlockState());
                put(y+5,SLAB);
            }
            if (b==6 && a<=5) { put(y+1,a==4 ? FLUTE : SOFFIT); put(y+2,SLAB); }
            if (b==7 && a<=5) put(y+1,PIPING);
            if (b==4 && a==3) put(y+1,seat(-x,-z));
        } else {
            // Exchange counters and recessed luminous displays
            if (b==6) { put(y+1,trim); put(y+2,SLAB); }
            if (b==9 && a<=5) { fill(y+1,y+4,PANEL); put(y+3,STRIP); put(y+4,BLUE); }
            if (b==4 && a==3) put(y+1,seat(-x,-z));
        }
    }
}
