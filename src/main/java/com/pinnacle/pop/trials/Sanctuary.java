package com.pinnacle.pop.trials;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;

import static com.pinnacle.pop.trials.TrialBlocks.*;

/** The floor rosettes, window tracery and lantern ribs share a twelve-fold compass. */
final class Sanctuary {
    static final BlockPos RING = new BlockPos(160, 96, 14);
    static final BlockPos BENCH = new BlockPos(160, 96, 26);
    static final BlockPos ENTRY = BENCH.south(2);
    static final BlockPos COUNCIL = new BlockPos(160, 96, -24);
    static final BlockPos SEAL = COUNCIL.north(2);

    static boolean fill(BlockState[] col, int x, int z) {
        if (x < 120 || x > 200 || z < -60 || z > 62) return false;
        Ilum.fill(col, x, z);
        int u = x - 160;
        boolean council = z < -5;
        int v = z - (council ? -24 : 14);
        double r = Math.sqrt(u*u + v*v);
        boolean gallery = Math.abs(u) <= 6 && Math.abs(z+5) <= 10;
        if (r > 22 && !gallery) return true;

        int floor = 95 + 64;
        BlockState ash = INK.get().defaultBlockState(), snow = IVORY.get().defaultBlockState();
        Arrays.fill(col, 85+64, floor, ash);
        Arrays.fill(col, floor, floor+40, Blocks.AIR.defaultBlockState());
        double a = Math.atan2(v, u), arc = Math.abs(Math.sin(6*a)), ray = Math.abs(Math.cos(6*a));
        double radius = council ? 16.5 : 18.5;
        boolean passage = Math.abs(u) <= 5 && Math.abs(z+5) <= 10;
        var trim = council ? WINE : INK;
        var tile = ((x + 2*z) % 7 == 0) ? VEIN : IVORY;
        if (r > radius - 2) tile = RAIL;
        if (r > radius) tile = INK;
        if (r <= 13) {
            if (r > 12.45 || (r > 9.75 && r < 10.4)) tile = GILT;
            else if (r > 10.4 && r < 11.6) tile = arc < .25 ? STAR : trim;
            else if (r < 9.2 && r > 4.2 && arc < .72 * (9.2-r)/5) tile = arc < .23 ? GILT : trim;
            else if (r < 4.1) tile = r >= 3.25 ? GILT : r < .7 ? CREST : ray < .4 ? GILT : trim;
        }
        if (passage) tile = Math.abs(u) == 5 ? STAR : Math.abs(u) == 4 ? GILT : Math.abs(u) == 3 ? trim : IVORY;
        col[floor] = tile.get().defaultBlockState();
        if (gallery && Math.abs(z+5) < 5) {
            if (Math.abs(u) == 6) Arrays.fill(col, floor+1, floor+10, Blocks.TINTED_GLASS.defaultBlockState());
            if (Math.abs(u) == 5 && z % 4 == -1) Arrays.fill(col, floor+1, floor+10, RAIL.get().defaultBlockState());
            col[floor+10] = (Math.abs(u)==3 ? STAR : RAIL).get().defaultBlockState();
            col[floor+11] = ash;
        }
        if (r <= radius + 1) {
            int roof = (council ? 16 : 13) + (int)(8 * Math.sqrt(Math.max(0,1-r*r/(radius*radius))));
            if (r >= radius-1 && !passage) {
                for (int y = 1; y <= roof; y++) {
                    if (arc < .32 || y < 2 || y > roof - 3 - (1-arc)*4) {
                        col[floor+y] = (y == 2 || y == roof-2 ? GILT : y < 3 || y > roof-3 ? RAIL :
                                (y-4)%5 == 0 && arc < .2 ? CREST : IVORY).get().defaultBlockState();
                    } else col[floor+y] = Blocks.GLASS.defaultBlockState();
                }
            }
            if (r >= radius-3 && r < radius-1 && arc < .47 && !passage) {
                for (int y=1; y<roof; y++) {
                    col[floor+y] = (y==3 || y==roof-4 ? GILT : y<3 || y>=roof-3 ? INK :
                            arc<.19 && y>=5 && y<roof-5 ? STAR : RAIL).get().defaultBlockState();
                }
            }
            if (passage && r > radius-2 && Math.abs(u)==5) {
                Arrays.fill(col, floor+1, floor+11, RAIL.get().defaultBlockState());
                col[floor+4] = CREST.get().defaultBlockState();
            }
            if (passage && r > radius-2) Arrays.fill(col, floor+10, floor+roof, snow);
            boolean spoke = arc < .23 && r>3;
            var cap = r<3 ? STAR : r<4.1 || Math.abs(r-10.3)<.55 ? GILT : spoke ? RAIL : IVORY;
            col[floor+roof] = cap.get().defaultBlockState();
            col[floor+roof+1] = ash;
            if (spoke) col[floor+roof-1] = GILT.get().defaultBlockState();
            // Pendant ring and recessed wall lights leave a clear ten-block training volume.
            if (r > 11.5 && r < 12.5 && arc < .28) {
                Arrays.fill(col, floor+12, floor+roof, Blocks.CHAIN.defaultBlockState());
                col[floor+11] = STAR.get().defaultBlockState();
                col[floor+10] = GILT.get().defaultBlockState();
            }
            if (council && r > 8 && r < 10.5 && arc < .69 && !(v>0 && Math.abs(u)<4)) {
                col[floor+1] = r > 9.3 ? RAIL.get().defaultBlockState() : Blocks.RED_SANDSTONE_SLAB.defaultBlockState();
                if (r > 9.3) {
                    col[floor+2] = WINE.get().defaultBlockState();
                    col[floor+3] = (arc < .25 ? CREST : GILT).get().defaultBlockState();
                }
            }
        } else if (r > 21 && !gallery) col[floor+1] = Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState();
        if (u == 0 && (z == BENCH.getZ() || z == SEAL.getZ())) col[floor+1] = FONT.get().defaultBlockState();
        return true;
    }

    private Sanctuary() {}
}
