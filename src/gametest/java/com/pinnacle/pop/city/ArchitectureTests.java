package com.pinnacle.pop.city;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class ArchitectureTests {
    @GameTest(template="arena", batch="architecture")
    public static void skyline(GameTestHelper h) {
        var city = new CityColumn();
        var seen = java.util.EnumSet.noneOf(TowerPlan.Form.class);
        int low = 0, high = 0;
        // Far enough out to catch a distance bonus that pushes every roof to the world ceiling.
        for (int i=-40; i<-24; i++) for (int j=20; j<36; j++) {
            var plan = TowerPlan.at(i,j,CityColumn.hash(i,j));
            if (plan.top() < 135) low++;
            if (plan.top() >= 248) high++;
            if (!seen.add(plan.form())) continue;
            int highest = CityColumn.MIN;
            for (int u=-24; u<24; u++) for (int v=-24; v<24; v++) {
                var column = city.build(i*48+u,j*48+v);
                if (u == 0 || v == 0) {
                    h.assertTrue(!column[84-CityColumn.MIN].isAir(), "Missing gallery floor in "+plan);
                    h.assertTrue(column[85-CityColumn.MIN].isAir() && column[86-CityColumn.MIN].isAir(),
                            "Blocked gallery in "+plan);
                }
                int y = CityColumn.MIN+column.length-1;
                while (y > 84 && column[y-CityColumn.MIN].isAir()) y--;
                if (Math.abs(u) >= 21 || Math.abs(v) >= 21)
                    h.assertTrue(y <= 122, "Tower intrudes on a speeder lane in "+plan);
                // Exclude the public upper bridges and their supports from the roof measurement.
                if (y > 122 || Math.max(Math.abs(u),Math.abs(v)) < 9) highest = Math.max(highest,y);
            }
            h.assertTrue(highest == plan.top() && highest < 319, "Unexpected peak "+highest+" for "+plan);
        }
        h.assertTrue(low >= 64 && high >= 12 && high < 48, "Lost skyline contrast across 256 lots");
        var expected=java.util.EnumSet.allOf(TowerPlan.Form.class);
        expected.remove(TowerPlan.Form.RESIDENCE); // Only on the two designated precinct lots.
        expected.removeAll(seen);
        h.assertTrue(expected.isEmpty(), "Missing tower profiles "+expected);
        h.succeed();
    }

    @GameTest(template="arena", batch="architecture")
    public static void towerCacheIsolation(GameTestHelper h) {
        var shared = new CityColumn();
        for (int lot=-16; lot<=16; lot++) for (int dz=-17; dz<=17; dz+=2) {
            int x = lot*48+7, z = 720+dz;
            h.assertTrue(java.util.Arrays.equals(shared.build(x,z),new CityColumn().build(x,z)),
                    "Tower geometry depends on column order at "+x+","+z);
        }
        h.succeed();
    }

    @GameTest(template="arena", batch="architecture")
    public static void temple(GameTestHelper h) {
        var city = new CityColumn();
        int lights = 0;
        for (int x=-66; x<=66; x++) for (int z=-66; z<=66; z++) {
            var column = city.build(192+x,z);
            int lane = Math.min(Math.abs(x),Math.abs(z)), edge = Math.max(Math.abs(x),Math.abs(z));
            if (lane<=5 && edge>=7) {
                h.assertTrue(!column[84-CityColumn.MIN].isAir(), "Missing approach floor");
                for (int y=85; y<=89; y++)
                    h.assertTrue(column[y-CityColumn.MIN].isAir(), "Obstruction on temple approach");
            }
            if (column[309-CityColumn.MIN].is(Blocks.SEA_LANTERN)
                    || column[259-CityColumn.MIN].is(Blocks.SEA_LANTERN)) lights++;
        }
        h.assertTrue(lights==5,"One finial light per spire");
        h.assertTrue(city.build(192+40,12)[90-CityColumn.MIN].isAir(),"Expanded reading gallery");
        h.assertTrue(city.build(192+43,13)[89-CityColumn.MIN].is(Blocks.BOOKSHELF),"Archive shelves");
        for (var block : java.util.List.of(Coruscant.CARBON_SLOPE, Coruscant.TITANIUM_SLOPE, Coruscant.TEMPLE_SLOPE)) {
            h.assertTrue(h.getLevel().getRecipeManager().byKey(block.getId()).isPresent(),"Missing slope recipe");
            for (var direction : Direction.Plane.HORIZONTAL) for (boolean top : new boolean[]{false,true}) {
                var state = SlopeBlock.state(block.get(),direction,top);
                var shape = state.getCollisionShape(h.getLevel(),BlockPos.ZERO);
                double x = .5 + direction.getStepX()*.45, z = .5 + direction.getStepZ()*.45;
                double y = top ? .2 : .8;
                h.assertTrue(shape.toAabbs().stream().anyMatch(b -> b.contains(x,y,z)), "Missing tall edge");
                h.assertTrue(shape.toAabbs().stream().noneMatch(b -> b.contains(1-x,y,1-z)), "Reversed slope");
            }
        }
        h.succeed();
    }

    @GameTest(template="arena", batch="architecture", timeoutTicks=300)
    public static void preserveEdits(GameTestHelper h) {
        var level = Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var chunk = level.getChunk(12,0);
        var old = new CityColumn(true);
        var cursor = new BlockPos.MutableBlockPos();
        for (int x=192; x<208; x++) for (int z=0; z<16; z++) {
            var states = old.build(x,z);
            for (int y=83; y<=309; y++) {
                var state = states[y-CityColumn.MIN];
                if (chunk.getBlockState(cursor.set(x,y,z))!=state) level.setBlock(cursor,state,18);
            }
        }
        var edit = new BlockPos(207,200,15);
        var tip = new BlockPos(192,309,0);
        level.setBlock(edit,Blocks.EMERALD_BLOCK.defaultBlockState(),18);
        UnderlevelUpgrade.retrofit(level,chunk,true);
        h.assertTrue(level.isEmptyBlock(tip) && level.getBlockState(edit).is(Blocks.EMERALD_BLOCK),"Edited chunk changed");
        level.setBlock(edit,Blocks.AIR.defaultBlockState(),18);
        UnderlevelUpgrade.retrofit(level,chunk,true);
        h.assertTrue(level.getBlockState(tip).is(Blocks.SEA_LANTERN),"Untouched temple did not upgrade");
        h.succeed();
    }
}
