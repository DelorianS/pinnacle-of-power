package com.pinnacle.pop;

import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.naboo.NabooColumn;
import com.pinnacle.pop.planet.Shapes;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.EnumSet;
import java.util.Random;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class SceneryTests {
    @GameTest(template="arena",batch="architecture")
    public static void upperTheed(GameTestHelper h) {
        var c = new NabooColumn();
        var level = Galaxy.level(h.getLevel().getServer(), Naboo.WORLD);
        int floor = NabooColumn.PLATEAU_Y - 1 - NabooColumn.MIN;
        // Load the two halves in opposite orders on opposite banks. The windows, architraves
        // and eaves must agree with the column preview on both sides of each chunk seam.
        for (int side : new int[]{1,-1}) {
            int x = 69 * side;
            for (int dx : new int[]{-5,-6,-4,-7}) {
                int wx = x + dx * side, z = -58;
                level.getChunk(wx >> 4, z >> 4);
                var col = c.build(wx,z);
                for (int y = 1; y <= 12; y++) {
                    var pos = new BlockPos(wx,123+y,z);
                    h.assertTrue(!col[floor+y].isAir() && col[floor+y] == level.getBlockState(pos),
                            "Broken canal facade at " + pos);
                }
            }
            for (int z = -89; z < 21; z++) {
                var water = c.build(side*88,z);
                h.assertTrue(water[floor-1].is(Blocks.WATER), "Broken canal at "+z);
            }
        }
        for (int z = -87; z <= -37; z++) {
            var avenue = c.build(0,z);
            h.assertTrue(!avenue[floor].isAir() && avenue[floor+1].isAir() && avenue[floor+2].isAir(),
                    "Blocked promenade at "+z);
        }
        for (int x = -6; x <= 6; x++) {
            var gate = c.build(x,74);
            h.assertTrue(gate[floor+20].is(Blocks.SMOOTH_QUARTZ) && gate[floor+3].isAir(),
                    "Missing gate lintel or blocked passage at "+x);
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="architecture")
    public static void royalQuays(GameTestHelper h) {
        var c=new NabooColumn();
        for (int sign : new int[]{-1,1}) {
            int last=123, stairs=0;
            for (int x=14;x<=88;x++) {
                var blocks=c.build(x*sign,96);
                int y=blocks.length-1;
                while (blocks[y].isAir()) y--;
                int top=y+NabooColumn.MIN;
                h.assertTrue(top<=last && top>=last-1,"Broken descent at x="+x*sign);
                if (blocks[y].is(Blocks.SMOOTH_SANDSTONE_STAIRS)) {
                    h.assertTrue(blocks[y].getValue(StairBlock.FACING)==(sign>0 ? Direction.WEST : Direction.EAST),
                            "Stairs face downhill");
                    stairs++;
                }
                last=top;
            }
            h.assertTrue(stairs==58 && last==65,"Both stairways reach the quays");
            for (int z=96;z<=164;z++) {
                var blocks=c.build(sign*88,z);
                h.assertTrue(!blocks[65-NabooColumn.MIN].isAir() && blocks[66-NabooColumn.MIN].isAir()
                        && blocks[67-NabooColumn.MIN].isAir(),"Blocked avenue at "+z);
            }
        }
        for (int x=-4;x<=3;x++) {
            var step=c.build(106+x,111);
            h.assertTrue(step[70+x-NabooColumn.MIN].is(Blocks.SMOOTH_SANDSTONE_STAIRS)
                    && step[71+x-NabooColumn.MIN].isAir() && step[72+x-NabooColumn.MIN].isAir(),
                    "Blocked library steps");
        }
        for (int z=109;z<=185;z++) {
            var blocks=c.build(0,z);
            h.assertTrue(blocks[62-NabooColumn.MIN].is(Blocks.WATER) && blocks[63-NabooColumn.MIN].isAir()
                    && blocks[64-NabooColumn.MIN].isAir(),"Blocked canal at "+z);
        }
        var level=Galaxy.level(h.getLevel().getServer(),Naboo.WORLD);
        for (var pt : new int[][]{{67,117},{-67,145},{0,159},{44,178}}) {
            var type=Heightmap.Types.WORLD_SURFACE;
            int x=pt[0],z=pt[1];
            var source=level.getChunkSource();
            level.getChunk(x>>4,z>>4);
            int y=source.getGenerator().getBaseHeight(x,z,type,level,source.randomState());
            h.assertTrue(level.getHeight(type,x,z)==y,"Theed heightmap at "+x+","+z);
            h.assertTrue(level.getBlockState(new BlockPos(x,y-1,z))==c.build(x,z)[y-1-NabooColumn.MIN],
                    "Distant and nearby skylines differ");
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="architecture")
    public static void scenery(GameTestHelper h) {
        var placed=h.getLevel().registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        for (String path : new String[]{"hoth/ice_cathedral","endor/forest_lodge","mustafar/basalt_pipes","mustafar/fumarole"}) {
            h.assertTrue(placed.containsKey(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,path)),path);
        }
        for (var kind : EnumSet.of(Shapes.Kind.ICE_CATHEDRAL, Shapes.Kind.FOREST_LODGE,
                Shapes.Kind.BASALT_PIPES, Shapes.Kind.FUMAROLE)) {
            for (int seed=0;seed<8;seed++) {
                var parts=EnumSet.noneOf(Shapes.Part.class);
                Shapes.build(kind,new Shapes.Canvas() {
                    public int ground(int x,int z) { return Math.floorDiv(x+z,10); }
                    public void set(int x,int y,int z,Shapes.Part part) {
                        if (Math.abs(x)>Shapes.REACH || Math.abs(z)>Shapes.REACH || y>=32 || y< -24)
                            throw new AssertionError(kind+" outside placement bounds");
                        parts.add(part);
                    }
                },new Random(seed));
                h.assertTrue(parts.contains(switch (kind) {
                    case ICE_CATHEDRAL -> Shapes.Part.DEEP_ICE;
                    case FOREST_LODGE -> Shapes.Part.LOOT;
                    case BASALT_PIPES -> Shapes.Part.BASALT;
                    default -> Shapes.Part.MAGMA;
                }),"Missing signature material in "+kind);
            }
        }
        h.succeed();
    }
}
