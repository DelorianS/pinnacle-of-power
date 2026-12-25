package com.pinnacle.pop.naboo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GlassBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

/** A permeable entrance. Fluids must not replace it even after adjacent water starts flowing. */
final class BubbleGate extends GlassBlock implements LiquidBlockContainer {
    BubbleGate() {
        super(Properties.copy(Blocks.LIGHT_BLUE_STAINED_GLASS).noCollission().lightLevel(s -> 10).strength(2));
    }

    @Override public boolean canPlaceLiquid(BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
        return false;
    }

    @Override public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluid) {
        return false;
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        level.addParticle(ParticleTypes.END_ROD, pos.getX() + random.nextDouble(), pos.getY(),
                pos.getZ() + random.nextDouble(), 0, .027, 0);
    }
}
