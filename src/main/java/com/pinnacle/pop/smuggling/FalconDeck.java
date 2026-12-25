package com.pinnacle.pop.smuggling;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Random;

/** Coordinates are relative to the central access well. North points to the bow. */
final class FalconDeck {
    static final BlockPos EXIT = new BlockPos(-11,1,0), HELM = new BlockPos(8,1,-14);
    static final BlockPos CHART = new BlockPos(0,1,-11), LOOKOUT = new BlockPos(0,6,0), DRIVE = new BlockPos(0,1,10);
    static final BlockPos[] PANELS = {new BlockPos(-5,0,-2),new BlockPos(6,0,4),new BlockPos(-2,0,8)};
    private static final ResourceLocation CABIN = ResourceLocation.fromNamespaceAndPath("pinnacleofpower","falcon_cabin");
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    static boolean build(ServerLevel level, BlockPos base, boolean expansion) {
        var template = level.getStructureManager().get(CABIN);
        if (template.isEmpty()) return false;

        boolean[] open = new boolean[PANELS.length];
        for (int i=0; i<PANELS.length; i++) {
            var state = level.getBlockState(base.offset(PANELS[i]));
            open[i] = state.is(Blocks.IRON_TRAPDOOR) && state.getValue(TrapDoorBlock.OPEN);
        }
        // Lower corner of tools/gen_falcon_deck.py, including the underfloor recesses.
        BlockPos corner = base.offset(-12,-1,-16);
        var settings = new StructurePlaceSettings().setIgnoreEntities(true).setKnownShape(true);
        if (!template.get().placeInWorld(level,corner,corner,settings,level.random,FLAGS)) return false;
        for (int i=0; i<PANELS.length; i++) {
            if (!open[i]) continue;
            var pos = base.offset(PANELS[i]);
            var state = level.getBlockState(pos);
            if (state.is(Blocks.IRON_TRAPDOOR)) level.setBlock(pos,state.setValue(TrapDoorBlock.OPEN,true),FLAGS);
        }
        if (expansion) furnish(level,base);
        stars(level,base);
        return true;
    }

    /** Optional furnishings are applied only to a freshly placed deck. */
    private static void furnish(ServerLevel level, BlockPos base) {
        for (int x : new int[]{7,9}) {
            fit(level,base.offset(x,1,-12),"modern_chair",Direction.NORTH);
            for (int z : new int[]{-14,-10}) {
                BlockPos console = base.offset(x,1,z);
                if (fit(level,console,z==-14 ? "computer_station" : "control_panel",Direction.SOUTH))
                    level.setBlock(console.above(),Blocks.AIR.defaultBlockState(),FLAGS);
            }
        }
        String[] crates = {"modern_crate", "modern_crate_2", "modern_crate_3", "modern_crate_4"};
        int index = 0;
        for (var pos : BlockPos.betweenClosed(base.offset(4,1,4),base.offset(9,3,9))) {
            if (level.getBlockState(pos).is(Blocks.WAXED_CUT_COPPER))
                fit(level,pos,crates[index++ % crates.length],Direction.NORTH);
        }
    }

    private static boolean fit(ServerLevel level, BlockPos pos, String name, Direction facing) {
        var block = ForgeRegistries.BLOCKS.getValue(ResourceLocation.fromNamespaceAndPath("star_wars_expansion",name));
        if (block == null || block == Blocks.AIR) return false;
        var state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING,facing);
        return level.setBlock(pos,state,FLAGS);
    }

    private static void stars(ServerLevel level, BlockPos base) {
        // Preserve the old cockpit vista on upgrade and extend it around the lookout.
        var rng = new Random(base.asLong());
        var star = Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING,Direction.SOUTH);
        for (int i=0; i<94; i++) {
            int x=8+rng.nextInt(31)-15, y=rng.nextInt(15)-5;
            level.setBlock(base.offset(x,y,-24-rng.nextInt(8)),star,FLAGS);
        }
        for (int i=0; i<140; i++) {
            double angle = rng.nextDouble()*Math.PI*2;
            int x=(int)(22*Math.cos(angle)), z=(int)(22*Math.sin(angle)), y=6+rng.nextInt(22);
            level.setBlock(base.offset(x,y,z),star.setValue(EndRodBlock.FACING,Direction.getNearest(-x,7-y,-z)),FLAGS);
        }
    }
}
