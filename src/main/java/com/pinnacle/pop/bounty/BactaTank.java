package com.pinnacle.pop.bounty;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** Same two-half placement, removal and creative drop handling as tall plants. */
public final class BactaTank extends DoublePlantBlock {
    private static final VoxelShape SIDES=Shapes.or(box(0,0,0,2,16,16),box(14,0,0,16,16,16));

    public BactaTank() {
        super(Properties.of().strength(2.5f).sound(SoundType.METAL).noOcclusion()
                .pushReaction(PushReaction.BLOCK).lightLevel(state->10));
    }

    @Override public boolean canSurvive(BlockState state,LevelReader level,BlockPos pos) {
        if (state.getValue(HALF)==DoubleBlockHalf.UPPER) {
            var below=level.getBlockState(pos.below());
            return below.is(this) && below.getValue(HALF)==DoubleBlockHalf.LOWER;
        }
        return level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP);
    }

    @Override public VoxelShape getCollisionShape(BlockState state,BlockGetter level,
                                                  BlockPos pos,CollisionContext context) {
        return SIDES;
    }

    @Override public void appendHoverText(ItemStack stack,BlockGetter level,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.translatable("bacta.pinnacleofpower.help"));
    }
}
