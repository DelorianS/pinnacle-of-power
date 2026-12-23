package com.pinnacle.pop.yavin;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.space.ArrivalChunks;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class YavinTests {
    @GameTest(template="arena", batch="yavin")
    public static void massassiBasin(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var moon=Galaxy.level(server,Yavin.WORLD);
        var orbit=Galaxy.level(server,Yavin.ORBIT);
        var chart=Galaxy.destination(server,Yavin.WORLD);
        h.assertTrue(chart!=null && chart.system().equals(Yavin.SYSTEM)
                && chart.equals(Galaxy.destination(server,Yavin.ORBIT)), "Both routes must be on the Yavin chart");
        h.assertTrue(Galaxy.boundary(moon,288)==orbit && Galaxy.boundary(orbit,48)==moon, "Two-way orbital flight");
        h.assertTrue(Yavin.CLEARING.equals(ArrivalChunks.fixed(moon,h.getLevel().dimension().location()))
                && ArrivalChunks.fixed(moon,Yavin.ORBIT)==null, "Only a direct jump uses the clearing");
        h.assertTrue(moon.getBlockState(Yavin.CLEARING.below()).is(Blocks.GRASS_BLOCK)
                && moon.isEmptyBlock(Yavin.CLEARING) && moon.canSeeSky(Yavin.CLEARING), "Open landing site");
        h.assertTrue(moon.getBlockState(Yavin.SEAL).is(Blocks.LODESTONE), "Summoning stone missing");
        for(int x=-19;x<=19;x++) for(int z=-19;z<=19;z++) {
            if(x*x+z*z>19*19) continue;
            var feet=BlockPos.containing(Yavin.HEART).offset(x,0,z);
            h.assertTrue(moon.getBlockState(feet.below()).isCollisionShapeFullBlock(moon,feet.below()),
                    "Broken arena floor at "+feet);
            for(int y=0;y<=2;y++) h.assertTrue(moon.getBlockState(feet.above(y)).getCollisionShape(moon,feet.above(y)).isEmpty(),
                    "Blocked boss lane at "+feet);
        }
        h.succeed();
    }
}
