package com.pinnacle.pop.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Waist-high single-block tactical holotable console with sloped display deck and corner variant.
 */
public final class HolotableBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty CORNER = BooleanProperty.create("corner");
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 9, 15),
            Block.box(0, 9, 0, 16, 14, 16)
    );

    HolotableBlock(Properties properties) {
        super(properties);
        registerDefaultState(state(this, Direction.NORTH, false));
    }

    public static BlockState state(Block block, Direction facing, boolean corner) {
        return block.defaultBlockState()
                .setValue(FACING, facing)
                .setValue(CORNER, corner);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CORNER);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean corner = context.getPlayer() != null && context.getPlayer().isShiftKeyDown();
        return state(this, context.getHorizontalDirection().getOpposite(), corner);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
