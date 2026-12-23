package com.pinnacle.pop.city;

import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pinnacleofpower")
@PrefixGameTestTemplate(false)
public class ElevatorTests {
    @GameTest(template="arena",batch="lifts")
    public static void shafts(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var city=Galaxy.level(server,Coruscant.CITY);
        var sky=Galaxy.level(server,Bespin.WORLD);
        var eclipse=Galaxy.level(server,com.pinnacle.pop.story.StorySite.ECLIPSE);
        var hatch=new BlockPos(0,112,26);
        h.assertTrue(eclipse.getBlockState(hatch).is(Coruscant.LIFT.get())
                && eclipse.getBlockState(hatch.below(16)).is(Coruscant.LIFT.get())
                && LiftShaft.prepare(eclipse,hatch,hatch.below(16)),"Eclipse hatch links both decks");
        for (var top:new BlockPos[]{new BlockPos(96,84,26),new BlockPos(20,121,240),new BlockPos(96,157,-96),new BlockPos(8,223,31)}) {
            var level=top.getY()==223 ? sky : city;
            var bottom=top.atY(top.getY()==223 ? 192 : top.getY()==157 ? 84 : -58);
            h.assertTrue(level.getBlockState(top).is(Coruscant.LIFT.get()) && level.getBlockState(bottom).is(Coruscant.LIFT.get()),"Stops "+top);
            var test=top.below(5);
            var old=level.getBlockState(test);
            level.setBlock(test,Blocks.DIAMOND_BLOCK.defaultBlockState(),2);
            h.assertTrue(!LiftShaft.prepare(level,top,bottom) && level.getBlockState(test).is(Blocks.DIAMOND_BLOCK),"Protect edits");
            level.setBlock(test,old,2);
            h.assertTrue(LiftShaft.prepare(level,top,bottom) && LiftShaft.prepare(level,bottom,top),"Reversible shaft "+top);
            for (int y=bottom.getY()+1;y<top.getY();y++) {
                var cell=level.getBlockState(top.atY(y));
                h.assertTrue(cell.isAir() || cell.is(Coruscant.LIFT.get()),"Clear cabin at "+y);
            }
            double last=top.getY()+1;
            for (int tick=0;tick<=LiftCar.duration(top.getY()-bottom.getY());tick++) {
                double now=LiftCar.height(top.getY(),bottom.getY(),tick);
                h.assertTrue(now<=last && last-now<.76,"No instant movement");
                last=now;
            }
            h.assertTrue(last==bottom.getY()+1,"Flush with dock");
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="lifts")
    public static void pass(GameTestHelper h) {
        var column=new net.minecraft.world.level.block.state.BlockState[384];
        for (int i=0;i<=180;i++) {
            int x=Math.min(160,i), z=48-Math.max(0,i-160);
            TrialGenerator.column(column,x,z,false);
            h.assertTrue(column[159].isSolid() && column[160].isAir() && column[161].isAir(),"Footpath "+x+","+z);
        }
        h.succeed();
    }
}
