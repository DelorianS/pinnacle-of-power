package com.pinnacle.pop.exile;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class ExileTests {
    @GameTest(template = "arena", batch = "architecture", timeoutTicks = 500)
    public static void shrineApproaches(GameTestHelper h) {
        for (var key : List.of(ExileWorlds.MORABAND, ExileWorlds.DATHOMIR)) {
            var level = h.getLevel().getServer().getLevel(key);
            h.assertTrue(level != null, "Missing " + key);
            var at = ExileWorlds.shrine(key);
            h.assertTrue(ExileWorlds.landing(key).equals(at.south(40)), "Bad route in " + key);
            for (int z = -4; z <= 42; z++) {
                int radius = z > 4 ? 2 : 4;
                for (int x = -radius; x <= radius; x++) {
                    var p = at.offset(x, 0, z);
                    h.assertTrue(level.getBlockState(p.below()).isSolidRender(level, p.below())
                            && level.isEmptyBlock(p) && level.isEmptyBlock(p.above()), "Blocked at " + p + " in " + key);
                }
            }
            var seal = key == ExileWorlds.DATHOMIR ? Blocks.VERDANT_FROGLIGHT : Blocks.SHROOMLIGHT;
            h.assertTrue(level.getBlockState(at.below()).is(seal), "Wrong shrine for " + key);
            var generator = level.getChunkSource().getGenerator();
            var random = level.getChunkSource().randomState();
            for (int x = -15; x < 17; x += 3) {
                for (int z = -16; z <= 41; z += 5) {
                    int y = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                    h.assertTrue(level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) == y,
                            "Height mismatch at " + x + ", " + z + " in " + key);
                }
            }
        }
        h.succeed();
    }
}
