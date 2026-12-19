package com.pinnacle.pop.naboo;

import com.pinnacle.pop.planet.PlanetMaterials;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;

/** The lower city. The two banks share a waterline, promenade and processional axis,
 * but have separate street plans. Used by both the chunk and distant terrain generators. */
final class Theed {
    private static final BlockState STONE = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
    private static final BlockState ASHLAR = Blocks.CUT_SANDSTONE.defaultBlockState();
    private static final BlockState CARVED = Blocks.CHISELED_SANDSTONE.defaultBlockState();
    private static final BlockState ROSE = Blocks.WHITE_TERRACOTTA.defaultBlockState();
    private static final BlockState CLAY = Blocks.TERRACOTTA.defaultBlockState();
    private static final BlockState MARBLE = Blocks.SMOOTH_QUARTZ.defaultBlockState();
    private static final BlockState SHAFT = Blocks.QUARTZ_PILLAR.defaultBlockState();
    private static final BlockState LEDGE = Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
    private static final BlockState GOLD = Blocks.WAXED_CUT_COPPER.defaultBlockState();
    private static final BlockState COPPER = Blocks.OXIDIZED_COPPER.defaultBlockState();
    private static final BlockState TEAL = Blocks.OXIDIZED_CUT_COPPER.defaultBlockState();
    private static final BlockState RIB = Blocks.DARK_PRISMARINE.defaultBlockState();
    private static final BlockState LIGHT = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
    private static final BlockState GLASS = Blocks.CYAN_STAINED_GLASS.defaultBlockState();
    private static final BlockState HEDGE = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
    private static final BlockState CYPRESS = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
    private static final BlockState[] FLOWERS = {Blocks.POPPY.defaultBlockState(), Blocks.PINK_TULIP.defaultBlockState(),
            Blocks.DANDELION.defaultBlockState(), Blocks.ALLIUM.defaultBlockState()};
    private static final int QUAY = 65;
    private final BlockState[] blocks;

    Theed(BlockState[] blocks) { this.blocks=blocks; }

    // Feather the lake into the existing valley. Keep the three falls and viaduct intact.
    static int basin(int x, int z, int ground) {
        if (z<74 || z>257 || Math.abs(x)>172) return ground;
        double shore = 221+9*Math.sin(.046*x)+4*Math.cos(.11*x);
        double margin = Math.min(Math.min(z-74,shore-z+22),166-Math.abs(x)+5*Math.sin(z*.12));
        if (margin<=0) return ground;
        double t = Math.min(1,margin/14);
        int bed = 56+(int)Math.round(2*Math.sin(.08*x+.03*z)+Math.cos(z*.13));
        return (int)Math.round(Mth.lerp(t*t*(3-2*t),ground,bed));
    }

    private void put(int y, BlockState s) { blocks[y-NabooColumn.MIN]=s; }
    private void fill(int y0,int y1, BlockState s) {
        if (y0<=y1) Arrays.fill(blocks,y0-NabooColumn.MIN,y1-NabooColumn.MIN+1,s);
    }

    void build(int x, int z, int ground) {
        int a=Math.abs(x);
        if (a>126 || z<88 || z>178) return;
        if (a>=14 && a<=86 && Math.abs(z-96)<=4) {
            descent(x,Math.abs(z-96),ground);
            return;
        }
        int edge = 124-Math.max(0,Math.abs(z-127)-33);
        if (a<14 && z<=110) waterGate(a,z);
        if (a<12) {
            if (Math.abs(z-132)<=3 || Math.abs(z-159)<=3)
                crossing(x<0, a, Math.min(Math.abs(z-132),Math.abs(z-159)));
            return;
        }
        if (z>166) {
            if (z==167 && a<115 && a>=17 && Math.abs(a-44)>4) {
                int drape=Math.floorMod(a+3,12)-3;
                if (Math.abs(drape)<=2) {
                    put(64,RIB);
                    put(65,HEDGE);
                    if (Math.abs(drape)==2) put(63,HEDGE);
                    if (drape==0) put(66,HEDGE);
                }
            }
            jetty(a,z);
            return;
        }
        if (a>edge) return;
        boolean wall = a==12 || a==edge || z==166 || z==88;
        fill(ground+1,63,wall ? PlanetMaterials.QUAY.defaultBlockState() : STONE);
        put(64,wall ? CARVED : ASHLAR);
        boolean line = z==130 || z==134 || a==84 || a==92 || a==15 || z==157 || z==163;
        put(65,wall ? MARBLE : line ? TEAL : (a%6==0 || z%6==0) ? ASHLAR : STONE);
        if (wall) {
            if (a==12 && (Math.abs(z-132)<=2 || Math.abs(z-159)<=2)) return;
            if (z==166 && Math.abs(a-44)<=3) return;
            int along = z==166 || z==88 ? a : z;
            railing(along);
            return;
        }

        // Tall rear skyline, with framed views down the lanes between the waterfront buildings.
        if (z>=105 && z<=129) {
            if (x<0) {
                pavilion(x+106,z-117,10,20,true);
                hall(x+65,z-117,15,9,3,true);
                campanile(x+32,z-117,34);
            } else {
                hall(x-106,z-117,9,9,3,false);
                campanile(x-67,z-117,40);
                pavilion(x-36,z-117,11,22,false);
            }
        }
        if (z>=135 && z<=156) {
            if (x<0) {
                hall(x+106,z-145,9,9,2,false);
                pavilion(x+67,z-145,9,14,false);
                campanile(x+26,z-145,23);
            } else {
                pavilion(x-106,z-145,9,16,true);
                hall(x-56,z-145,15,9,2,true);
                pavilion(x-26,z-145,7,11,false);
            }
        }
        if (a>=80 && a<=96 && z>=107 && z<=154 && Math.abs(z-132)>4) {
            garden(Math.abs(a-88)-6,z);
            if (a==81 && z%9==0) lamp();
        }
        if (z>=161 && z<=165 && Math.abs(a-44)>4 && a>15 && a<=114) {
            int dx=Math.floorMod(a+3,12)-3;
            if (Math.abs(dx)<=2) planter(dx,z-164);
        }
        if (z>=138 && z<=153 && (a==17 || a==18)) {
            if (z%7==0 && a==17) lamp();
            else if (a==17) put(66,HEDGE);
        }
        if (x<0 && z>=139 && z<=151 && (Math.abs(a-42)<=1 || Math.abs(a-50)<=1)) {
            stall(a,z);
        }
    }

    // The original landing drum becomes a recessed waterfall framed by a great pointed arch.
    private void waterGate(int a,int z) {
        double r=Math.hypot(a,z-96);
        if (r>13.8) return;
        int arch=104-a*a/3;
        if (a<=7 && z>=93) {
            fill(60,62,Blocks.WATER.defaultBlockState());
            fill(63,arch,Blocks.AIR.defaultBlockState());
            if (z==93 && a<=4) {
                fill(63,97-a*a/3,Blocks.WATER.defaultBlockState());
                put(98-a*a/3,LIGHT);
            }
            if (z==93 && a==5) {
                for (int y=65;y<=92;y+=7) put(y,LIGHT);
            }
            if (r>=10.6 && r<=12.9) {
                fill(arch+1,arch+2,MARBLE);
                put(arch+3,TEAL);
            }
        }
        if (r>=10.5 && r<=12.5) {
            for (int y=107;y<=117;y++) {
                int bay=Math.floorMod(a+2,5)-2;
                put(y,y==107 || y==117 ? CARVED : Math.abs(bay)==2 ? SHAFT :
                        y>=110 && y<116-Math.abs(bay) ? (r<11.5 ? LIGHT : GLASS) : ROSE);
            }
        }
        if (r>12 && r<=13.8) {
            if (a>=8 && (a==8 || a==11)) {
                fill(63,105,SHAFT);
                for (int y=66;y<=104;y+=10) put(y,TEAL);
            }
            put(105,ASHLAR);
            put(106,TEAL);
            put(107,HEDGE);
            put(118,MARBLE);
            put(119,RIB);
        }
    }

    private void descent(int x,int side,int ground) {
        int n=Math.abs(x)-17;
        int steps=n<0 ? 0 : Math.min(58,n/15*12+Math.min(12,n%15));
        int y=123-steps;
        boolean stair=n>=0 && steps<58 && n%15<12;
        if (n<0) fill(124,127,Blocks.AIR.defaultBlockState());
        // Pier at each landing, with arched openings under the stair flights.
        int bay=Math.floorMod(n,15);
        int under = bay>=12 || n<0 ? ground+1 : y-4-(int)(8*Math.pow((bay-6)/6.0,2));
        fill(Math.max(ground+1,under),y-1,side==4 ? PlanetMaterials.QUAY.defaultBlockState() : STONE);
        if (stair) put(y-1,Blocks.SMOOTH_SANDSTONE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING,x>0 ? Direction.WEST : Direction.EAST));
        else put(y,side==3 ? TEAL : MARBLE);
        if (side==4) {
            put(y,ASHLAR);
            put(y+1,LEDGE);
            if (bay==13) {
                fill(y+1,y+3,SHAFT);
                put(y+4,LIGHT);
                put(y+5,TEAL);
            }
        }
    }

    private void crossing(boolean bridgeEast,int a,int side) {
        int rise=Math.min(4,(12-a)/2);
        int y=QUAY+rise;
        fill(y-2-a*a/22,y-1,ASHLAR);
        put(y,side==2 ? TEAL : MARBLE);
        if (a>=5 && a%2==1 && side<3) put(y+1,Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING,bridgeEast ? Direction.EAST : Direction.WEST));
        if (side==3) {
            put(y+1,STONE);
            put(y+2,a%5==0 ? Blocks.LANTERN.defaultBlockState() : LEDGE);
        }
    }

    private void railing(int along) {
        if (along%12==0) lamp();
        else if (along%3==0) put(66,CARVED);
        else put(66,LEDGE);
    }

    private void lamp() {
        put(66,CARVED);
        fill(67,68,SHAFT);
        put(69,LIGHT);
        put(70,RIB);
    }

    private void jetty(int a,int z) {
        int side=Math.abs(a-44);
        if (side>3) return;
        int y=Math.max(63,65-(z-166)/2);
        put(y,Blocks.SPRUCE_PLANKS.defaultBlockState());
        if (side==3 && (z-166)%4==0) {
            fill(56,y+1,Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            put(y+2,Blocks.LANTERN.defaultBlockState());
        }
    }

    private void garden(int dx,int z) {
        if (Math.abs(dx)>1) return;
        int dz=Math.floorMod(z+2,9)-2;
        put(65,Blocks.GRASS_BLOCK.defaultBlockState());
        if (dx==0 && dz==0) {
            fill(66,71,Blocks.SPRUCE_LOG.defaultBlockState());
            fill(72,77,CYPRESS);
        } else if (Math.abs(dx)+Math.abs(dz)==1) fill(68,74,CYPRESS);
        else put(66,HEDGE);
    }

    private void planter(int x,int z) {
        if (Math.abs(z)>1) return;
        if (Math.abs(x)==2 || z!=0) put(66,LEDGE);
        else {
            put(66,Blocks.MOSS_BLOCK.defaultBlockState());
            put(67,FLOWERS[Math.floorMod(x+1,4)]);
        }
    }

    private void stall(int a,int z) {
        int k=Math.floorMod(z-139,8);
        if (k>4) return;
        put(66,k==2 ? Blocks.MELON.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState());
        if ((k==0 || k==4) && a%8==2) fill(67,68,Blocks.OAK_FENCE.defaultBlockState());
        put(69,k%2==0 ? Blocks.WHITE_WOOL.defaultBlockState() : a<46 ? Blocks.RED_WOOL.defaultBlockState() : Blocks.YELLOW_WOOL.defaultBlockState());
    }

    // A double skin leaves the galleries in shade. The upper arcade is glazed,
    // the lower one is open and the pilasters stand proud of both.
    private void arcade(int y,int h,int offset,int depth,BlockState wall,boolean open) {
        int arch=h-2-(offset==2 ? 2 : offset==1 ? 1 : 0);
        if (depth==0 && offset>=3) {
            put(y+1,CARVED);
            fill(y+2,y+h-2,SHAFT);
            put(y+h-1,GOLD);
        } else if (depth==1) {
            if (!open) {
                put(y+1,ASHLAR);
                fill(y+2,y+arch,offset>=3 ? wall : GLASS);
            }
            if (offset>=3) fill(y+1,y+arch,wall);
            fill(y+arch+1,y+h-1,wall);
        } else if (depth==0) put(y+arch+1,MARBLE);
        if (depth<=1) put(y+h,depth==0 ? CARVED : STONE);
    }

    private void hall(int x,int z,int rx,int rz,int floors,boolean rose) {
        int inset=Math.min(rx-Math.abs(x),rz-Math.abs(z));
        if (inset < -1) return;
        int along = rx-Math.abs(x) < rz-Math.abs(z) ? z : x;
        int bay=Math.abs(Math.floorMod(along+3,6)-3);
        int eaves=65+8*floors;
        if (inset==-1) {
            for (int y=73; y<=eaves; y+=8) put(y,LEDGE);
            if (bay<=1) {
                put(73,ASHLAR);
                put(74,HEDGE);
            }
            return;
        }
        for (int i=0; i<floors; i++) {
            int y=65+i*8;
            if (inset<=1) arcade(y,8,bay,inset,rose ? ROSE : STONE,i==0);
            else {
                if (inset==2 && bay==3) put(y+7,LIGHT);
                put(y+8,inset==2 ? MARBLE : STONE);
            }
        }
        if (inset==2 && bay<=1) {
            put(66,Blocks.BOOKSHELF.defaultBlockState());
            put(67,Blocks.BOOKSHELF.defaultBlockState());
        }
        // Two flights share a broad landing on each upper floor. Cut the floor
        // above the last three treads so the player clears it without crouching.
        for (int i=0; i<floors-1; i++) {
            boolean east=i==0;
            if (x< -4 || x>3 || z< -6+3*i || z> -5+3*i) continue;
            int step=east ? x+5 : 4-x;
            int y=65+i*8;
            if (step>=5) put(y+8,Blocks.AIR.defaultBlockState());
            put(y+step,Blocks.SMOOTH_SANDSTONE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING,east ? Direction.EAST : Direction.WEST));
            if (step>1) put(y+step-1,ASHLAR);
        }
        if (inset==2 && bay<=1 && Math.abs(z)==rz-2) {
            for (int i=1;i<floors;i++) fill(66+i*8,68+i*8,Blocks.BOOKSHELF.defaultBlockState());
        }
        // A hipped tile roof with a copper belvedere and glazed clerestory.
        int y=eaves+1+inset/2;
        fill(eaves+1,y,rose ? CLAY : TEAL);
        if (inset%2==0) put(y+1,rose ? Blocks.BRICK_SLAB.defaultBlockState() : Blocks.OXIDIZED_CUT_COPPER_SLAB.defaultBlockState());
        if (Math.abs(x)<=5 && Math.abs(z)<=3) {
            int rim=Math.max(Math.abs(x)-2,Math.abs(z));
            fill(y+1,eaves+6,ASHLAR);
            if (rim==3) fill(eaves+7,eaves+9,bay%2==0 ? SHAFT : GLASS);
            if (rim==0) put(eaves+9,LIGHT);
            fill(eaves+10,eaves+12-Math.max(0,rim-1),rim==3 ? RIB : COPPER);
        }
    }

    private void pavilion(int x,int z,int radius,int height,boolean bronze) {
        double r=Math.sqrt(x*x+z*z);
        if (r>radius+1.3) return;
        int eaves=65+height;
        int sectors=radius>=10 ? 12 : 8;
        double turn=Math.atan2(z,x)*sectors/(2*Math.PI);
        double phase=Math.abs(turn-Math.rint(turn));
        int bay=(int)Math.round(phase*7);
        int inset=(int)Math.floor(radius+.55-r);
        if (inset>=0 && inset<=1) {
            int band=height>=16 ? 9 : height;
            arcade(65,band,bay,inset,bronze ? ROSE : ASHLAR,true);
            if (band<height) arcade(65+band,height-band,bay,inset,STONE,false);
        }
        if (inset>=2) {
            if (Math.abs(r-radius*.62)<.6 || Math.abs(r-2)<.6) put(65,TEAL);
            if (r<1) {
                put(65,LIGHT);
                fill(eaves-1,eaves+(int)Math.round(radius*.78),Blocks.CHAIN.defaultBlockState());
                put(eaves-2,LIGHT);
                put(eaves-3,RIB);
            }
            if (r>=1 && r<2 && height>=16) {
                put(64,TEAL);
                put(65,Blocks.WATER.defaultBlockState());
            }
            if (inset==2 && bay==3) put(eaves-1,LIGHT);
        }
        if (r>=radius-1.6) {
            put(eaves-1,GOLD);
            put(eaves,MARBLE);
        }
        if (r<=radius+.8) {
            int h=(int)Math.round(radius*.78*Math.sqrt(1-Math.pow(r/(radius+.8),2)));
            int inside=(int)Math.round(radius*.78*Math.sqrt(Math.max(0,1-Math.pow((r+1.3)/(radius+.8),2))));
            fill(eaves+inside,eaves+h,phase>.42 ? RIB : bronze ? Blocks.WAXED_WEATHERED_COPPER.defaultBlockState() : COPPER);
        }
        if (r<=1.5) {
            int cap=eaves+(int)Math.round(radius*.78);
            fill(cap,cap+2,r==0 ? LIGHT : CARVED);
            put(cap+3,RIB);
            if (r==0) put(cap+4,Blocks.LIGHTNING_ROD.defaultBlockState());
        }
    }

    /** Three steps between each flat corner. The last turn opens onto the bell gallery. */
    private void spiral(int x,int z,int deck) {
        int offset;
        Direction facing;
        if (z==-2 && x<2) { offset=x+2; facing=Direction.EAST; }
        else if (x==2 && z<2) { offset=z+2; facing=Direction.SOUTH; }
        else if (z==2 && x> -2) { offset=2-x; facing=Direction.WEST; }
        else { offset=2-z; facing=Direction.NORTH; }
        int start=switch (facing) {
            case EAST -> 0;
            case SOUTH -> 3;
            case WEST -> 6;
            default -> 9;
        };
        for (int y=65+start+offset; y<=deck; y+=12) {
            if (y>=deck-3) fill(deck-1,deck,Blocks.AIR.defaultBlockState());
            put(y,offset==0 ? MARBLE : Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,facing));
        }
    }

    private void campanile(int x,int z,int height) {
        int a=Math.abs(x), b=Math.abs(z), r=Math.max(a,b), bay=Math.min(a,b);
        if (r>6) return;
        int crown=65+height;
        if (r<=4) {
            for (int y=66;y<=crown;y++) {
                int band=(y-66)%10;
                if (r<4) {
                    if (r==3 && (band==3 || band==4) && bay==0 && y>73) put(y,LIGHT);
                    continue;
                }
                if (bay<=1 && y<72-bay) continue;
                boolean slit=bay<=1 && band>=2 && band<=7-bay;
                put(y,band==9 ? MARBLE : bay==4 ? SHAFT : slit ? GLASS : ROSE);
            }
        }
        if (r==5 && bay==4) fill(66,crown,SHAFT);
        if (r==5 && bay<=2) {
            for (int y=75;y<crown-3;y+=10) {
                put(y,ASHLAR);
                put(y+1,bay==2 ? CARVED : HEDGE);
            }
        }
        if (r<=6) {
            put(crown,CARVED);
            put(crown+1,MARBLE);
            if (r<=1) fill(66,crown,SHAFT);
            if (r==2) spiral(x,z,crown+1);
            if (r==5) arcade(crown+1,9,Math.min(3,bay),0,STONE,true);
            if (r==4) arcade(crown+1,9,Math.min(3,bay),1,STONE,true);
            if (r==0) {
                fill(crown+7,crown+9,Blocks.CHAIN.defaultBlockState());
                fill(crown+5,crown+6,LIGHT);
            }
            if (r<=1) put(crown+4,GOLD);
            put(crown+10,MARBLE);
            int tip=crown+11+(int)Math.round((6-r)*1.55);
            fill(crown+11,tip,bay==r ? RIB : TEAL);
            if (r==0) {
                put(tip+1,LIGHT);
                put(tip+2,Blocks.LIGHTNING_ROD.defaultBlockState());
            }
        }
    }
}
