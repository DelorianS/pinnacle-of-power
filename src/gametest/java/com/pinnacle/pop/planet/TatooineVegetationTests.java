package com.pinnacle.pop.planet;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class TatooineVegetationTests {
    @GameTest(template = "arena")
    public static void floatingScrub(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = helper.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(base, Blocks.SAND.defaultBlockState(), 18);
        level.setBlock(base.above(), Blocks.DEAD_BUSH.defaultBlockState(), 18);
        level.setBlock(base.above(2), Blocks.AIR.defaultBlockState(), 18);
        level.setBlock(base.above(3), PlanetRegistry.SUNSPINE.get().defaultBlockState(), 18);
        level.setBlock(base.above(4), Blocks.DEAD_BUSH.defaultBlockState(), 18);
        level.setBlock(base.above(5), Blocks.CACTUS.defaultBlockState(), 18);
        level.setBlock(base.above(6), Blocks.CACTUS.defaultBlockState(), 18);
        var pebbles = PlanetRegistry.DESERT_PEBBLES.get().defaultBlockState();
        var shelf = base.getX() % 16 == 0 ? base.east() : base.west();
        level.setBlock(shelf, Blocks.SANDSTONE.defaultBlockState(), 18);
        level.setBlock(shelf.above(), pebbles, 18);
        level.setBlock(base.above(7), pebbles, 18);
        TatooineVegetation.repair(level, level.getChunkAt(base));
        helper.assertTrue(level.getBlockState(shelf.above()).is(pebbles.getBlock()), "Supported pebbles removed");
        helper.assertTrue(level.getBlockState(base.above()).is(Blocks.DEAD_BUSH), "Supported bush removed");
        for (int i = 3; i <= 7; i++)
            helper.assertTrue(level.isEmptyBlock(base.above(i)), "Floating cover left at height " + i);
        helper.succeed();
    }
}
