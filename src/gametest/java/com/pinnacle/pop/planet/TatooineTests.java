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
        for (int x=0;x>=-19;x--) clearance(h,port,x,0,25);
        // The approach ends at the face of the cantina bar.
        var counter=com.pinnacle.pop.city.Furnishings.state("pinnacleofpower:counter").getBlock();
        h.assertTrue(block(port,-20,1,25).is(counter),"Missing cantina counter");
        for (int x=-62;x<=62;x++) clearance(h,market,x,0,-27);
        h.assertTrue(block(port,0,-5,-20).is(Blocks.SMOOTH_STONE), "Berth centre");
        h.assertTrue(block(market,0,0,-27).is(Blocks.WHITE_TERRACOTTA), "Finish line");
        h.succeed();
    }

    @GameTest(template="arena",batch="planet")
    public static void outerDistricts(GameTestHelper h) {
        var town=TownPlan.Eisley.PLAN;
        int cx=TatooineTowns.EISLEY, cz=TatooineTowns.LATITUDE;
        var sample=new BlockState[384];
        int roofs=0;
        for (int x=-152;x<=152;x++) for (int z=-136;z<=72;z++) {
            var column=town.column(x,z);
            if (column==null || column.top<=0 || (Math.abs(x)<=72 && z>=-72)) continue;
            h.assertTrue(TatooineTowns.edgeDistance(true,x,z)<=0,"Clipped building at "+x+", "+z);
            TatooineTowns.skyline(sample,cx+x,cz+z);
            h.assertTrue(sample[164+column.top]==block(town,x,column.top,z),"Missing roof in orbit");
            if (column.top>=5) roofs++;
        }
        h.assertTrue(roofs>8000,"Sparse outskirts "+roofs);
        for (int i=-1;i<=1;i++) {
            for (int z=-45;z>=-135;z--) clearance(h,town,i,0,z);
            for (int x=-149;x<=149;x++) {
                clearance(h,town,x,0,8+i);
                clearance(h,town,x,0,-69+i);
            }
        }
        for (int[] berth:new int[][]{{-110,-21},{108,-97}}) {
            int x=berth[0],z=berth[1];
            h.assertTrue(TatooineTowns.districtName(cx+x,cz+z).equals("dock"),"New dock mapped");
            for (int i=-20;i<=20;i++) {
                int y=Math.min(0,Math.max(-4,Math.abs(i)-16));
                clearance(h,town,x+i,y,z);
                clearance(h,town,x,y,z+i);
            }
            var level=com.pinnacle.pop.space.Galaxy.level(h.getLevel().getServer(),TatooineTowns.WORLD);
            int floor=TatooineTowns.portFloor(level);
            var at=new net.minecraft.core.BlockPos(cx+x,floor-4,cz+z);
            level.getChunkAt(at);
            h.assertTrue(level.getBlockState(at).is(Blocks.YELLOW_TERRACOTTA) && level.isEmptyBlock(at.above(4)),
                    "Landing pad generated in world at "+at);
        }
        h.assertTrue(!TatooineTowns.inTown(new net.minecraft.core.BlockPos(TatooineTowns.ESPA+90,0,cz)),"Mos Espa boundary");
        h.assertTrue(!TatooineTowns.inTown(TatooineTowns.APPROACH.south(32)),"Airfield approach clear");
        h.succeed();
    }
}
