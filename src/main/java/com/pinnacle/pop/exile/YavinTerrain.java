package com.pinnacle.pop.exile;

import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import java.util.Arrays;
import static net.minecraft.world.level.block.Blocks.*;
import static com.pinnacle.pop.exile.ExileGenerator.noise;

/** The Massassi basin. The flight mesh and full chunks sample the same canopy, rivers and ruins. */
public final class YavinTerrain {
    private static final int FLOOR = 80, WATERLINE = 70;
    private static final class Temple {
        static final BlockState[][] MASSASSI = ExileGenerator.read("yavin/temple",81,89);
    }
    private static final BlockState CROWN = leaves(JUNGLE_LEAVES), FRINGE = leaves(AZALEA_LEAVES);
    private static BlockState leaves(Block block) {
        return block.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
    }

    // A broad, flat clearing south of the temple gives even a freighter room to land.
    private static int edge(int x,int z) {
        int temple=Math.max(Math.abs(x)-40,Math.abs(z-4)-44);
        int field=Math.max(Math.abs(x)-19,Math.abs(z-66)-23);
        return Math.min(temple,field);
    }

    private static int height(int x,int z) {
        int margin=edge(x,z);
        if(margin<=2) return FLOOR;
        double river=Math.abs(noise(x-119,z+310,94)+noise(x,z,23)*.16);
        double ridge=Math.max(0,noise(x+201,z-519,72)+.22);
        double bank=82+noise(x,z,35)*10+noise(x,z,9)*2.5+ridge*ridge*34;
        double bed=Mth.lerp(Mth.clamp((river-.045)*5.8,0,1),62+river*40,bank);
        return FLOOR+(int)Math.round((bed-FLOOR)*Mth.clamp((margin-2)/40.,0,1));
    }

    public static BlockState[] column(BlockState[] out,int x,int z) {
        int h=height(x,z), seed=ExileGenerator.hash(x,z);
        out[0]=BEDROCK.defaultBlockState();
        Arrays.fill(out,1,h-3,STONE.defaultBlockState());
        Arrays.fill(out,h-3,h,DIRT.defaultBlockState());
        Arrays.fill(out,h+1,out.length,AIR.defaultBlockState());
        if(h<=WATERLINE) {
            out[h]=(h==WATERLINE ? SAND : CLAY).defaultBlockState();
            Arrays.fill(out,h+1,WATERLINE+1,WATER.defaultBlockState());
            if(h==WATERLINE-1 && seed%9==0) out[WATERLINE+1]=LILY_PAD.defaultBlockState();
            return out;
        }
        out[h]=GRASS_BLOCK.defaultBlockState();
        if(Math.abs(x)<=40 && z>=-40 && z<=48) {
            var plan=Temple.MASSASSI[(z+40)*81+x+40];
            System.arraycopy(plan,0,out,h,plan.length);
            // The terrain under sparse templates is continuous even in unbuilt corners.
            if(out[h].isAir()) out[h]=GRASS_BLOCK.defaultBlockState();
            return out;
        }
        if(edge(x,z)<=0) {
            int distance=Math.abs(x);
            if(z<65 && distance<=3 && (distance<3 || seed%4!=0))
                out[h]=(seed%7==0?MOSSY_STONE_BRICKS:seed%3==0?ANDESITE:STONE_BRICKS).defaultBlockState();
            else if(distance>=16 && seed%5==0) out[h+1]=FERN.defaultBlockState();
            return out;
        }
        if(noise(x,z,6)>.21) out[h]=(seed%4==0?PODZOL:MOSS_BLOCK).defaultBlockState();
        if(seed%3==0) out[h+1]=(seed%57==0?ORANGE_TULIP:seed%9==0?GRASS:FERN).defaultBlockState();
        tree(out,x,z,h,18,0);
        tree(out,x,z,h,10,117);
        return out;
    }

    /** A canopy extends past its generating cell. Resolve nearby roots in world space at chunk seams. */
    private static void tree(BlockState[] out,int x,int z,int floor,int pitch,int shift) {
        boolean giant=shift==0;
        int r=giant?9:5;
        for(int i=Math.floorDiv(x-r,pitch);i<=Math.floorDiv(x+r,pitch);i++) {
            for(int j=Math.floorDiv(z-r,pitch);j<=Math.floorDiv(z+r,pitch);j++) {
                int n=ExileGenerator.hash(i+shift+51,j-71);
                if(n%7==0 || (!giant && n%3==0)) continue;
                int u=i*pitch+(n%pitch),v=j*pitch+((n>>>9)%pitch);
                int dx=x-u,dz=z-v,d=dx*dx+dz*dz;
                if(d>r*r || edge(u,v)<=r) continue;
                int ground=height(u,v);
                if(ground<=WATERLINE+1) continue;
                int top=ground+(giant?20+(n>>>16)%19:7+(n>>>16)%9);
                int root=Math.abs(dx)+Math.abs(dz);
                if(d==0 || (giant && dx>=0 && dx<=1 && dz>=0 && dz<=1)) {
                    for(int y=floor;y<top;y++) out[y]=JUNGLE_LOG.defaultBlockState();
                } else if(giant && root<5 && (dx==0||dz==0)) {
                    for(int y=floor;y<=ground+8-root*2;y++) out[y]=MANGROVE_WOOD.defaultBlockState();
                }
                int fleck=ExileGenerator.hash(x+shift,z);
                // A high crown, lower shelves and dangling strands break up the silhouette.
                int high=top+2-d/(giant?14:5)-(fleck%7==0?1:0);
                int low=high-2-(fleck%3);
                if(giant && (dx==0||dz==0) && root<7 && top-5>floor)
                    out[top-5]=JUNGLE_WOOD.defaultBlockState();
                if(d>r*r-2*r && fleck%3==0) continue;
                if(d>=9 && fleck%19==0) low-=2+fleck%6;
                for(int y=Math.max(floor+1,low);y<=high;y++)
                    if(out[y].isAir()) out[y]=(giant || n%4!=0)?CROWN:FRINGE;
            }
        }
    }
    private YavinTerrain() {}
}
