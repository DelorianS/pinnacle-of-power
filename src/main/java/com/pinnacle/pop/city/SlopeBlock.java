package com.pinnacle.pop.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The facing points to the tall edge. Eight collision slices approximate the planar mesh. */
public final class SlopeBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape[] SHAPES = new VoxelShape[8];

    static {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (boolean top : new boolean[]{false, true}) {
                VoxelShape shape = Shapes.empty();
                for (int i = 0; i < 16; i += 2) {
                    int lo = top ? i : 0, hi = top ? 16 : 16-i;
                    int start = dir.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 14-i : i;
                    shape = Shapes.or(shape, dir.getAxis() == Direction.Axis.X
                            ? Block.box(start, lo, 0, start+2, hi, 16)
                            : Block.box(0, lo, start, 16, hi, start+2));
                }
                SHAPES[index(dir, top)] = shape;
            }
        }
    }

    private static int index(Direction dir, boolean top) {
        return dir.get2DDataValue() + (top ? 4 : 0);
    }

    SlopeBlock(Properties properties) {
        super(properties);
        registerDefaultState(state(this, Direction.NORTH, false));
    }

    public static BlockState state(Block material, Direction facing, boolean top) {
        return material.defaultBlockState().setValue(FACING, facing)
                .setValue(BlockStateProperties.HALF, top ? Half.TOP : Half.BOTTOM);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, BlockStateProperties.HALF);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        boolean top = face == Direction.DOWN || (face != Direction.UP
                && context.getClickLocation().y - context.getClickedPos().getY() > .5);
        return state(this, context.getHorizontalDirection(), top);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[index(state.getValue(FACING), state.getValue(BlockStateProperties.HALF) == Half.TOP)];
    }
}
