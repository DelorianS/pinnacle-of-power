package com.pinnacle.pop.space;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.net.SurfaceScan;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class OrbitTests {
    @GameTest(template="arena",batch="inbound")
    public static void groundTruth(GameTestHelper h) {
        for(var planet:OrbitalTerrain.values()) {
            if(planet==OrbitalTerrain.DUNES && net.minecraftforge.fml.ModList.get().isLoaded("swplanets")) continue;
            var level=Galaxy.level(h.getLevel().getServer(),planet.world);
            h.assertTrue(Galaxy.surface(planet.orbit).equals(planet.world),"Wrong orbit "+planet);
            h.assertTrue(planet.entry()==level.getMaxBuildHeight()-48,"Altitude seam "+planet);
            var source=level.getChunkSource();
            var columns=planet.columns();
            for(int[] at:new int[][]{{0,0},{192,0},{119,-254},{-831,327},{49,592},{3345,-1024}}) {
                int x=at[0],z=at[1];
                var column=source.getGenerator().getBaseColumn(x,z,level,source.randomState());
                int sample=planet.sample(columns,x,z),expected=0;
                for(int y=level.getMaxBuildHeight()-1;y>=level.getMinBuildHeight();y--) {
                    var state=column.getBlock(y);
                    if(state.isAir()) continue;
                    expected=OrbitalTerrain.pack(y+1,state);
                    break;
                }
                h.assertTrue(sample==expected,"Surface mismatch "+planet+" at "+x+","+z);
            }
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="inbound")
    public static void liveSurvey(GameTestHelper h) {
        var level=h.getLevel();
        var at=h.absolutePos(new BlockPos(2,2,2)).atY(level.getMaxBuildHeight()-3);
        var before=level.getBlockState(at);
        var beacon=Blocks.SEA_LANTERN.defaultBlockState();
        try {
            level.setBlock(at,beacon,2);
            var scan=SurfaceScan.capture(level,at,true,BlockPos.ZERO);
            int value=scan.sample(at.getX(),at.getZ());
            h.assertTrue(value==OrbitalTerrain.pack(at.getY()+1,beacon)
                    && OrbitalTerrain.height(value)==at.getY()+1,"Player edits must beat the generated surface");
            h.assertTrue(scan.sample(at.getX()+32,at.getZ())==0 && scan.sample(at.getX(),at.getZ()-33)==0,
                    "No wrapping at survey edges");
        } finally {
            level.setBlock(at,before,2);
        }
        h.succeed();
    }
}
