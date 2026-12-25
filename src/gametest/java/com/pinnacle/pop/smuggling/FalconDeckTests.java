package com.pinnacle.pop.smuggling;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class FalconDeckTests {
    /** Trace a standing player's clearance without jumping over any furniture. */
    private static Set<BlockPos> walk(ServerLevel level, BlockPos start) {
        var reached = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        queue.add(start);
        while (!queue.isEmpty()) {
            var pos = queue.removeFirst();
            if (reached.contains(pos) || level.isEmptyBlock(pos.below())) continue;
            var bounds = EntityType.PLAYER.getDimensions().makeBoundingBox(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            if (!level.noCollision(bounds)) continue;
            reached.add(pos);
            for (var way : Direction.Plane.HORIZONTAL) queue.add(pos.relative(way));
        }
        return reached;
    }

    @GameTest(template="arena", batch="falcon", timeoutTicks=200)
    public static void walkBothDecks(GameTestHelper h) {
        var level = Galaxy.level(h.getLevel().getServer(),FalconCabin.DECK);
        var base = new BlockPos(1000,80,1000);
        var hatch = base.offset(FalconDeck.PANELS[0]);
        level.setBlock(hatch,Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN,true),18);
        level.setBlock(base.above(),Blocks.DEEPSLATE_TILES.defaultBlockState(),18);
        h.assertTrue(FalconDeck.build(level,base,false),"Place the packaged cabin template");
        h.assertTrue(level.isEmptyBlock(base.above()),"Old fittings cleared");
        h.assertTrue(level.getBlockState(hatch).getValue(TrapDoorBlock.OPEN),"Open hatch retained");
        level.setBlock(hatch,level.getBlockState(hatch).cycle(TrapDoorBlock.OPEN),18);
        var routes = walk(level,base.offset(FalconDeck.EXIT).east());
        for (int[] point : new int[][]{
                {-7,-5},{-10,-5},{-7,6},{-5,5},{6,5},{0,9},{0,-10},{12,0},{0,-2},{8,-13}}) {
            var pos = base.offset(point[0],1,point[1]);
            h.assertTrue(routes.contains(pos),"Walk from the airlock to "+pos.subtract(base));
        }
        for (var panel : FalconDeck.PANELS)
            h.assertTrue(routes.contains(base.offset(panel).above()),"Reach freight hatch "+panel);
        h.assertTrue(level.getBlockState(base.offset(FalconDeck.HELM)).is(Blocks.SEA_LANTERN),"Helm aligned");
        for (int y=1; y<=5; y++) {
            var rung = base.offset(1,y,-2);
            h.assertTrue(level.getBlockState(rung).is(Blocks.LADDER)
                    && level.getBlockState(rung).canSurvive(level,rung),"Supported ladder rung "+y);
        }
        var top = walk(level,base.offset(2,6,-2));
        h.assertTrue(top.contains(base.offset(1,6,1)) && top.contains(base.offset(-1,6,1)),"Walk around lookout");
        routes.addAll(top);
        h.succeedWhen(() -> {
            for (var pos : routes)
                h.assertTrue(level.getBrightness(LightLayer.BLOCK,pos)>0,"Lit walking path at "+pos.subtract(base));
        });
    }
}
