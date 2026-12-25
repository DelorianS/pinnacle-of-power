package com.pinnacle.pop.client.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.levelgen.Heightmap;

/** Ground height as a client can know it. Servers only send WORLD_SURFACE and MOTION_BLOCKING. Asking for
 * MOTION_BLOCKING_NO_LEAVES here compiles and runs, but always reports the bottom of the world. */
final class ClientGround {
    /** First free block above the ground, looking down through foliage. The bottom of the world if unloaded. */
    static int height(ClientLevel level,int x,int z) {
        int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z), bottom=level.getMinBuildHeight();
        if (y<=bottom) return bottom;
        var chunk=level.getChunk(x>>4,z>>4);
        var pos=new BlockPos.MutableBlockPos(x,y-1,z);
        if (!chunk.getBlockState(pos).is(BlockTags.LEAVES)) return y;
        while (--y>bottom) {
            var s=chunk.getBlockState(pos.setY(y-1));
            if (!s.is(BlockTags.LEAVES) && (s.blocksMotion() || !s.getFluidState().isEmpty())) return y;
        }
        return bottom;
    }

    private ClientGround() {}
}
