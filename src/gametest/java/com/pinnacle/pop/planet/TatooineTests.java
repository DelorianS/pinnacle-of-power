package com.pinnacle.pop.planet;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public final class TatooineTests {
    private static BlockState block(TownPlan town, int x, int y, int z) {
        var column = town.column(x,z);
        var fill = (y > 0 ? Blocks.AIR : Blocks.SANDSTONE).defaultBlockState();
        return column == null ? fill : column.get(y,fill);
    }

    private static void clearance(GameTestHelper h, TownPlan town, int x, int floor, int z) {
        h.assertTrue(!block(town,x,floor,z).isAir(), "Missing floor at " + x + ", " + z);
        for (int y=floor+1;y<=floor+2;y++)
            h.assertTrue(block(town,x,y,z).isAir(), "Obstruction at " + x + ", " + y + ", " + z);
    }

    @GameTest(template = "arena", batch = "planet")
    public static void townApproaches(GameTestHelper h) {
        var port = TownPlan.Eisley.PLAN;
        var market = TownPlan.Espa.PLAN;
        for (int x=-1;x<=1;x++) {
            for (int z=70;z>=2;z--) clearance(h,port,x,0,z);
            for (int z=1;z>=-41;z--) {
                int step = Math.max(-5,Math.abs(z+20)-21);
                clearance(h,port,x,step,z);
            }
            for (int z=70;z>=-36;z--) clearance(h,market,x,0,z);
        }
        for (int x=0;x>=-20;x--) clearance(h,port,x,0,25);
        for (int x=-62;x<=62;x++) clearance(h,market,x,0,-27);
        h.assertTrue(block(port,0,-5,-20).is(Blocks.SMOOTH_STONE), "Berth centre");
        h.assertTrue(block(market,0,0,-27).is(Blocks.WHITE_TERRACOTTA), "Finish line");
        h.succeed();
    }
}
