package com.pinnacle.pop.city;

import static java.lang.Math.*;

/**
 * The Temple precinct. Local (0,84,0) is the crystal floor, west is the skyport.
 * Keep the four approaches clear for the heist, and keep this plan independent
 * of the level so terrain, distant chunks and tools/preview_temple.py agree.
 */
final class TemplePlan {
    interface Column {
        void span(int bottom, int top, String material);
        default void put(int y, String material) { span(y,y,material); }
    }

    private static final String MOD="pinnacleofpower:";
    private static final String IVORY=MOD+"temple_travertine", GOLD=MOD+"temple_bronze",
            REED=MOD+"temple_flute", INK=MOD+"midnight_marble", SUN=MOD+"sunstone_marble",
            LIGHT=MOD+"temple_light", STACK=MOD+"archive_light", STAR=MOD+"star_seal",
            SEAL=MOD+"bronze_medallion", WINE=MOD+"oxblood_tile", GLOW=MOD+"votive_lamp",
            SLAB="smooth_quartz_slab", SHADE="polished_blackstone_slab", BEACON="sea_lantern";
    private static final int ROOF=169;
    // Half of the winged flame, from its axis out to the right.
    private static final String[] CREST={
            "*      ", "*    + ", "*   +  ", "*   + +", "*  +  +",
            "*  +  +", "***+  +", "* ++  +", "*  +  +", "*   + +",
            "*  +  +", "* +  + ", "*+  +  ", "* ++   ", "++     "
    };

    private static int oct(int a,int b) { return max(max(a,b),(a+b)*7/10); }
    private static int radius(int x,int z) { return (int) hypot(x,z); }

    static void build(Column c,int x,int z) {
        int a=abs(x), b=abs(z), edge=max(a,b), lane=min(a,b), r=oct(a,b);
        int wall=max(edge,a+b-33);
        if (wall>66 || radius(a-55,b-55)<=10) return;
        if (r>=44) facade(c,edge,lane,wall,r==44);
        else sanctuary(c,x,z,edge,lane,r);
        if (r>44 && wall>44) return;

        c.span(166,168,IVORY);
        c.put(ROOF,r>=43 || lane==6 || r==17 ? GOLD : lane<6 ? SUN : INK);
        if (r==44) c.put(170,SHADE);
        if (r==43 && lane%6==0) c.put(170,GLOW);
        int u=abs(a-24), v=abs(b-24), corner=oct(u,v);
        if (corner<=11) tower(c,corner,min(u,v),abs(u-v),259,false);
        if (r<=15) tower(c,r,lane,edge-lane,309,true);
    }

    private static void facade(Column c,int edge,int lane,int r,boolean inner) {
        boolean gate=lane<=6;
        int bay=abs(lane%8-4);
        boolean pier=bay>=3;
        boolean rib=abs(lane-12)<=1 || abs(lane-31)<=1 || edge-lane<=1;
        if (gate) c.put(84,paving(edge,lane));
        // The stair sweeps around a level entry, with a pair of lantern pylons.
        if (r>60) {
            if (gate) return;
            int step=85+66-r;
            c.span(85,step-1,IVORY);
            c.put(step,lane==7 || lane==12 ? GOLD : SLAB);
            if (lane==8 || lane==11) {
                c.span(step,step+3,INK);
                c.span(step+4,step+6,LIGHT);
                c.put(step+7,GOLD);
            }
            return;
        }
        int lintel=111-2*max(0,lane-2);
        if (!gate) {
            c.span(85,91,INK);
            c.put(92,GOLD);
            c.put(93,IVORY);
            // Tall lights recessed behind the outer colonnade.
            if (r<=58 || pier) {
                c.span(94,110,pier ? IVORY : INK);
                if (!pier && bay<=1) c.span(95+bay,109-bay,LIGHT);
                if (pier && r>=59) {
                    c.span(94,110,REED);
                    c.put(96,GOLD);
                    c.put(109,GOLD);
                }
            }
        } else {
            c.span(lintel,111,INK);
            c.put(lintel,r%5==0 ? GLOW : GOLD);
            if (r%5==0 && lane==6) c.span(85,lintel-1,REED);
        }
        c.span(111,114,INK);
        c.put(112,GOLD);
        c.put(115,IVORY);

        // Each wide limestone sail rises behind a projecting, bronze-edged spine.
        int inset=rib ? 2 : 0;
        int top=min(168,115+(58+inset-r)*4);
        if (r<=58+inset) {
            c.span(116,top,rib ? INK : IVORY);
            if (rib && (lane==12 || lane==31 || edge==lane)) c.span(116,top,REED);
            if (r<=46) {
                c.span(163,165,INK);
                c.put(166,GOLD);
                c.span(167,168,IVORY);
            }
        }
        // Central gate runs all the way up to the terrace.
        if (lane<=10 && r<=60-(lane<8 ? 2 : 0)) {
            int h=min(168,123+(60-r)*4);
            c.span(113,h,lane==8 ? GOLD : lane>=9 ? IVORY : INK);
            if (lane==9) c.span(115,h-1,REED);
            if (lane<=5) {
                int ray=h-5-lane*3;
                c.span(115,ray,lane%2==0 ? LIGHT : GOLD);
                c.put(113+lane,SEAL);
            }
            c.put(h,INK);
            if (lane<=5 && r<58) c.span(h-3,h,lane==5 ? GOLD : lane==0 ? REED : INK);
            // The gate seal is legible from the skyport, even after sundown.
            if (r==58 && lane<=6) {
                c.span(116,130,INK);
                for (int i=0;i<CREST.length;i++) {
                    char pixel=CREST[i].charAt(lane);
                    if (pixel!=' ') c.put(130-i,pixel=='*' ? LIGHT : GOLD);
                }
            }
        }
        if (inner && !gate) {
            c.span(85,126,INK);
            if (bay==0) c.span(89,115,LIGHT);
            c.span(118,120,GOLD);
        }
    }

    private static void tower(Column c,int r,int lane,int diagonal,int tip,boolean high) {
        int foot=high ? 12 : 8, lip=high ? 7 : 5;
        int gallery=tip-(high ? 39 : 29);
        boolean seam=lane==0 || diagonal==0;
        int base=174+max(0,foot+2-r)*2;
        c.span(170,base-1,INK);
        c.put(172,GOLD);
        c.put(base,GOLD);
        if (r>foot) return;
        int end=r<=5 ? gallery+1 : 181+(gallery-181)*(foot+1-r)/(foot-4);
        c.span(177,end,seam ? REED : IVORY);
        for (int y=186;y<end-2;y+=19) {
            if (seam) c.put(y,GOLD);
            if (lane==1) c.span(y+1,y+4,LIGHT);
        }
        if (r>lip) return;
        int y=gallery+max(0,r-4);
        c.span(y,gallery+10,INK);
        c.put(y,GOLD);
        c.put(gallery+9,GOLD);
        c.span(gallery+11,gallery+16,seam ? REED : LIGHT);
        c.span(gallery+17,gallery+18,GOLD);
        c.span(gallery+19,gallery+19+lip-r,INK);
        c.put(gallery+20+lip-r,GOLD);
        if (r<=3) c.span(gallery+20,tip-4*r-1,REED);
        if (r==0) c.put(tip,BEACON);
    }

    private static String paving(int edge,int lane) {
        if (lane==6 || lane==3) return INK;
        if (lane==4) return edge%10==0 ? STAR : GOLD;
        if (lane==5) return edge%5==0 ? GLOW : IVORY;
        return edge%10==0 && lane==0 ? SEAL : SUN;
    }

    private static void sanctuary(Column c,int x,int z,int edge,int lane,int r) {
        int circle=radius(x,z);
        boolean spoke=lane==0 || abs(x)==abs(z);
        c.put(84,lane<=6 ? paving(edge,lane) : lane==7 || lane==13 ? GOLD : lane<13 ? INK : IVORY);
        int vault=154-r*r/66;
        c.span(vault,165,IVORY);
        c.put(vault,r%9==0 ? GOLD : r%9==1 ? LIGHT : INK);
        if (spoke || r%9==0) c.put(vault-1,GOLD);
        if (circle<=15) rotunda(c,abs(x),abs(z),circle,spoke,vault);
        if (edge>=12) portico(c,edge,lane,vault);
        if (lane>=14) wing(c,x,z,r);
        if (r==43 && lane>7) {
            c.span(85,104,INK);
            boolean stacks=x>0 && z<0;
            boolean pier=lane%6==0;
            c.span(86,93,pier ? REED : stacks || lane==13 ? "bookshelf" : IVORY);
            c.put(94,GOLD);
            c.span(95,103,pier ? LIGHT : stacks ? STACK : INK);
            if (lane%6==3) c.span(87,101,LIGHT);
            c.put(104,GOLD);
        }
    }

    private static void portico(Column c,int edge,int lane,int vault) {
        // Keep a reading passage between the last two bays.
        int along=min(abs(edge-20),min(abs(edge-30),abs(edge-42)));
        int across=abs(lane-10);
        int d=(int)round(hypot(along,across));
        if (edge<17) return;
        if (d<=3) {
            c.span(85,86,d==3 ? INK : GOLD);
            c.put(87,d==3 ? SHADE : GOLD);
            if (d<=2) {
                c.span(88,vault-1,along==0 || across==0 ? REED : GOLD);
                for (int y:new int[]{88,91,107,110,115}) c.put(y,INK);
                if (along==0 || across==0) {
                    c.span(92,106,LIGHT);
                    c.put(89,SEAL);
                }
            }
            if (d==3 && (along==0 || across==0)) {
                c.put(87,INK);
                c.put(88,GOLD);
                c.put(89,SHADE);
                c.span(109,117,REED);
                c.put(108,"polished_blackstone_slab[type=top]");
                c.put(110,GLOW);
            }
            int h=112+d*2;
            c.span(h,vault,INK);
            c.put(h,GOLD);
            c.put(h+1,REED);
        }
        // High transverse ribs meet the aisle in a double arch.
        if (along<=1 && lane<11) {
            int y=118-lane*lane/10;
            c.span(y,124,INK);
            c.put(y,along==0 ? GOLD : REED);
            if (along==0 && lane<7) c.put(y+1,LIGHT);
        }
        if (across<=1) {
            int h=109+along;
            c.span(h,121,INK);
            c.put(h,GOLD);
            if (across==0) c.put(h+1,LIGHT);
        }
        if ((edge==25 || edge==36) && lane==10) {
            c.span(101,108+along,"chain");
            c.span(96,100,LIGHT);
            c.put(95,GOLD);
            c.put(94,"polished_blackstone_slab[type=top]");
        }
    }

    private static void rotunda(Column c,int a,int b,int circle,boolean spoke,int vault) {
        int ray=min(min(a,b),abs(a-b));
        c.put(84,circle==14 || circle==9 ? GOLD : circle==13 || circle==10 ? INK :
                ray==0 ? (circle==12 ? STAR : GOLD) : ray==1 ? INK : SUN);
        if (circle<=6) {
            int y=85+(6-circle)/2;
            c.span(85,y,INK);
            c.put(y,circle%2==0 ? GOLD : GLOW);
        }
        if (circle<=3) {
            int taper=circle*2+(a+b>circle ? 1 : 0);
            c.span(90+taper,106-taper,circle==0 ? BEACON : "light_blue_stained_glass");
            if (circle==1 && a+b==2) c.span(94,102,"amethyst_block");
            if (circle==2 && spoke) c.put(98,BEACON);
        }
        // A suspended orrery of three nested bronze rings.
        if (circle==6 || circle==10 || circle==14) {
            int y=105+circle;
            c.put(y-1,spoke ? GLOW : "polished_blackstone_slab[type=top]");
            c.put(y,GOLD);
            c.put(y+1,spoke ? LIGHT : INK);
            if (spoke) c.span(y+2,vault-2,"chain");
        }
    }

    private static void wing(Column c,int x,int z,int r) {
        int a=abs(x), b=abs(z), u=a-23, v=b-23, d=radius(u,v);
        if (r>=43) return;
        if (x>0 && z<0) archive(c,a,b);
        else if (x>0) council(c,u,v,d);
        else if (z<0) garden(c,u,v,d);
        else practice(c,u,v,d);
    }

    private static void archive(Column c,int a,int b) {
        // Two banks of four stacks, broken by a cross aisle and bookended by reading stations.
        if (a>36 || b>33) return;
        int row=(b-14)%5;
        c.put(84,row==1 || row==3 ? GOLD : INK);
        if (row==2 && a>=16 && a<=32 && a!=24) {
            boolean end=a==16 || a==23 || a==25 || a==32;
            c.span(85,99,end ? REED : STACK);
            for (int y=85;y<=100;y+=5) c.put(y,end ? GOLD : INK);
            if (end) {
                c.put(87,SEAL);
                c.span(93,98,LIGHT);
            }
            c.put(101,SHADE);
        }
        if (a>=16 && a<=32 && b>=16 && b<=31) {
            c.put(103,INK);
            if (row==2 || a%8==0) {
                c.span(101,102,GOLD);
                if (row!=2) c.put(101,GLOW);
            }
        }
        if (a==34 && row==0 && b<31 && b>=18) {
            c.put(85,MOD+"counter[facing=west,style=3]");
            c.put(86,MOD+"countertop[facing=west,style=2]");
            c.put(84,GLOW);
        }
        if (a==35 && row==0 && b<31 && b>=18)
            c.put(85,MOD+"tulip_chair[facing=west]");
        if (a==33 && row==2) c.put(84,GLOW);
    }

    private static void council(Column c,int u,int v,int d) {
        int a=abs(u), b=abs(v);
        if (d>11) return;
        c.put(84,d==9 || d==4 ? GOLD : d<=3 || d==10 ? INK : WINE);
        // A low, backlit rotunda. Leave west, north and diagonal access from the nave.
        if (d>=10 && (u>0 || b>2) && (v>0 || a>2) && (u>=0 || v>=0 || abs(a-b)>3)) {
            c.span(85,96,INK);
            if (d==10) {
                c.put(86,GOLD);
                c.span(87,93,(a+b)%3==0 ? REED : MOD+"haze_window");
                c.put(94,GOLD);
            }
        }
        int y=100-d*d/24;
        c.span(y,102,IVORY);
        c.put(y,d==3 || d==8 ? GOLD : d==2 || d==9 ? GLOW : INK);
        if (d==0) c.put(85,MOD+"holotable_emitter");
        if (d==1) c.put(85,MOD+"holotable_deck");
        if (d==2) c.put(85,MOD+"holotable_console[facing="+facing(u,v)+"]");
        if (a==7 && b==0 || b==7 && a==0 || a==6 && b==3 || a==3 && b==6) {
            c.put(85,MOD+"bespin_shell_chair[facing="+facing(u,v)+"]");
            c.put(84,GOLD);
        }
        if (d==5 && (a==0 || b==0 || a==b)) c.put(84,GLOW);
    }

    private static String facing(int u,int v) {
        return abs(u)>abs(v) ? (u>0 ? "west" : "east") : (v>0 ? "north" : "south");
    }

    private static void garden(Column c,int u,int v,int d) {
        int a=abs(u), b=abs(v);
        if (d<=8) {
            c.put(84,d==8 ? GOLD : d<=2 ? "moss_block" : "light_blue_stained_glass");
            if (d>2 && d<8) {
                c.put(83,d==6 ? BEACON : INK);
                if (a==0 || b==0) c.put(84,IVORY);
            }
            if (d<=1) c.span(85,88,"dark_oak_log");
            if (d==0) c.span(88,97,"dark_oak_log");
            if ((a==0 || b==0) && d>=1 && d<=4)
                c.span(88+d,90+d,"dark_oak_log");
            if (d==2 && a==b) c.put(85,"flowering_azalea");
            int crown=min(radius(a-4,b),radius(a,b-4));
            if (crown<=3) {
                c.span(93+crown/2,97-crown,"azalea_leaves[persistent=true]");
                if (crown==0) c.put(92,"shroomlight");
            }
            if (d<=5) c.span(96+d/3,102-d,"flowering_azalea_leaves[persistent=true]");
        }
        if (d==9 && (a==b || min(a,b)==3)) {
            c.put(85,INK);
            c.put(86,GLOW);
            c.put(87,SHADE);
        }
        if (d==10 && min(a,b)<=2)
            c.put(85,"smooth_quartz_stairs[facing="+facing(-u,-v)+"]");
    }

    private static void practice(Column c,int u,int v,int d) {
        int a=abs(u), b=abs(v);
        if (d<=9) {
            c.put(84,d==9 || d==6 ? GOLD : d==0 ? STAR :
                    a==0 || b==0 || a==b ? INK : SUN);
            if (d==8 && (a==0 || b==0 || a==b)) c.put(84,GLOW);
        }
        // Three freestanding training posts with bronze strike pads and side arms.
        if (u>=6 && u<=8 && (b==0 || b==5)) {
            c.put(85,SHADE);
            c.put(87,GOLD);
            if (u==7) {
                c.span(85,89,REED);
                c.put(87,SEAL);
                c.put(89,GLOW);
                c.put(90,SHADE);
            }
        }
        if (v==9 && a<=5) {
            c.put(85,INK);
            if (a%3==1) c.put(86,MOD+"equipment_case[facing=north]");
            if (a==5) {
                c.span(86,93,REED);
                c.span(88,92,LIGHT);
            }
        }
    }

    private TemplePlan() {}
}
