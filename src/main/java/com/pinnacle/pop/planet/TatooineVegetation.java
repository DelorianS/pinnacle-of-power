package com.pinnacle.pop.planet;

import com.pinnacle.pop.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;

/** Remove plants and loose pebbles stranded above terrain cuts, including in older chunks. */
@Mod.EventBusSubscriber(modid = "pinnacleofpower")
public final class TatooineVegetation {
    @SubscribeEvent public static void onLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !level.dimension().location().equals(TatooineTowns.WORLD)
                || !(event.getChunk() instanceof LevelChunk chunk)) return;
        // Wait for promotion to a full chunk before editing. Never load it back for cleanup.
        var pos = chunk.getPos();
        level.getServer().execute(() -> Scheduler.later(1, () -> {
            if (level.getChunkSource().getChunkNow(pos.x, pos.z) == chunk) repair(level, chunk);
        }));
    }

    static void repair(ServerLevel level, LevelChunk chunk) {
        var cover = new ArrayList<BlockPos>();
        chunk.findBlocks(state -> state.getBlock() instanceof BushBlock || state.is(Blocks.CACTUS)
                        || state.is(PlanetRegistry.DESERT_PEBBLES.get()),
                (pos, state) -> cover.add(pos.immutable()));
        // Process the base first so a floating cactus or tall plant loses the entire stack.
        cover.sort(Comparator.comparingInt(BlockPos::getY));
        for (var pos : cover) {
            if (chunk.getBlockState(pos.below()).isAir())
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }
}
