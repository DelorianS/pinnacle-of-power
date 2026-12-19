package com.pinnacle.pop.city;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Low-profile deck and central emitter blocks used across Venator holotables and tactical desks.
 */
public final class HoloDeckBlock extends Block {
    private final VoxelShape shape;

    HoloDeckBlock(Properties properties, int pixelHeight) {
        super(properties);
        this.shape = Block.box(0, 0, 0, 16, pixelHeight, 16);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }
}
