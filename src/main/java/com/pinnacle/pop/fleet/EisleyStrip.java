package com.pinnacle.pop.fleet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.pinnacle.pop.planet.PlanetRegistry.*;
import static com.pinnacle.pop.fleet.Starport.Cell;
import static com.pinnacle.pop.planet.TatooineTowns.STRIP_BLEND;

/** A paved desert field. Both the distant approach and the installed blocks use this plan. */
final class EisleyStrip {

    static List<Cell> pave(List<Cell> pier) {
        var result = new ArrayList<Cell>();
        for (var cell : pier) {
            var p = cell.pos();
            int x = p.getX(), z = p.getZ();
            if (p.getY() < 0) continue;
            Block block = cell.state().getBlock();
            if (p.getY() == 0) block = surface(x,z,block);
            else {
                // Keep the gate and bay beacons, with open edges for walking out onto the flats.
                if (Math.abs(x)==36 || x==95 && p.getY()==1
                        || Math.abs(z)==56 && p.getY()==1 && block==Blocks.POLISHED_DEEPSLATE_SLAB)
                    continue;
                if (block==Blocks.POLISHED_ANDESITE) block=Blocks.CUT_SANDSTONE;
                else if (block==Blocks.POLISHED_DEEPSLATE) block=Blocks.TERRACOTTA;
                else if (block==Blocks.WAXED_OXIDIZED_COPPER) block=Blocks.WARPED_PLANKS;
                else if (block==Blocks.POLISHED_DEEPSLATE_SLAB) block=Blocks.RED_SANDSTONE_SLAB;
                else if (block==Blocks.SMOOTH_STONE_SLAB) block=Blocks.SMOOTH_SANDSTONE_SLAB;
            }
            result.add(new Cell(p,block.defaultBlockState()));
        }
        result.sort(Comparator.comparingInt(c -> c.pos().getY()));
        return List.copyOf(result);
    }

    private static Block surface(int x,int z,Block old) {
        int a=Math.abs(x), b=Math.abs(z);
        if (x>=31 && x<=43 && b<=4) return old==Blocks.SEA_LANTERN ? old : Blocks.TERRACOTTA;
        if (x>37) {
            if (old==Blocks.CYAN_TERRACOTTA) return Blocks.BROWN_TERRACOTTA; // bay number
            if (old==Blocks.WAXED_OXIDIZED_COPPER) return Blocks.ORANGE_TERRACOTTA;
            if (old==Blocks.POLISHED_DEEPSLATE) return Blocks.TERRACOTTA;
            if (old==Blocks.SEA_LANTERN) return old;
            if (old==Blocks.SMOOTH_STONE) return Blocks.SMOOTH_SANDSTONE;
            return Blocks.CUT_SANDSTONE;
        }
        // Inset approach lights, paired threshold bars and a broken axial stripe.
        if (a==29 && b%8==0 || b==78 && a%6==0) return Blocks.SEA_LANTERN;
        if (a==27 && b<=76 || b==76 && a<27) return Blocks.TERRACOTTA;
        if (a==26 && b<=75 || b==75 && a<26) return Blocks.YELLOW_TERRACOTTA;
        if (a>27 || b>76) {
            double drift = Math.sin(z*.18+x*.13)+Math.sin(z*.07-x*.27);
            if (x<0 || b>56) {
                double wind = Math.max(a-32,b-79)-drift;
                if (wind>2.5) return Blocks.SAND;
                if (wind>0) return DUNE_SAND.get();
            }
            return Blocks.CUT_SANDSTONE;
        }
        if (b>=65 && b<=72 && a>4 && a<24 && a%4<2) return Blocks.WHITE_TERRACOTTA;
        if (a<=1 && b%16<10) return Blocks.WHITE_TERRACOTTA;
        if (a>=18 && a<=24 && (b==52 || b==53 || b==32 || b==33)) return Blocks.WHITE_TERRACOTTA;
        if (a>=20 && a<=24 && Math.abs(b-18+a-20)<2) return Blocks.ORANGE_TERRACOTTA;
        return HARDPAN.get();
    }

    // Distance to the chamfered strip or the adjoining eight-bay apron.
    private static double edge(int x,int z) {
        int a=Math.abs(x), b=Math.abs(z);
        double runway=Math.max(Math.max(a-37,b-81),(a+b-108)*.707);
        double bays=Math.max(Math.max(38-x,x-95),b-56);
        return Math.min(runway,bays);
    }

    static List<BlockPos> shoulders() {
        var result = new ArrayList<BlockPos>();
        for (int x=-37-STRIP_BLEND;x<=95+STRIP_BLEND;x++) for (int z=-81-STRIP_BLEND;z<=81+STRIP_BLEND;z++) {
            double d=edge(x,z);
            if (d>0 && d<STRIP_BLEND) result.add(new BlockPos(x,0,z));
        }
        return List.copyOf(result);
    }

    private static boolean natural(BlockState state) {
        if (state.isAir() || state.is(Blocks.SAND) || state.is(Blocks.SANDSTONE) || state.is(Blocks.STONE)
                || state.is(Blocks.DEAD_BUSH) || state.is(Blocks.CACTUS) || state.is(SUNSPINE.get())
                || state.is(DUNE_SAND.get()) || state.is(HARDPAN.get()) || state.is(SALT_CRUST.get())
                || state.is(BANDED_SANDSTONE.get()) || state.is(RUST_ROCK.get())
                || state.is(SAND_DRIFT.get()) || state.is(DESERT_PEBBLES.get())) return true;
        var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getNamespace().equals("swplanets") && id.getPath().equals("tatooine_stone");
    }

    /** Verify the entire cut before editing. A roof, container or other construction vetoes the column. */
    static void grade(ServerLevel level,BlockPos origin,BlockPos local,BlockState pavement) {
        var p = origin.offset(local);
        // Requests can originate in orbit with no local chunk tickets.
        int top = level.getChunkAt(p).getHeight(Heightmap.Types.WORLD_SURFACE,p.getX() & 15,p.getZ() & 15);
        if (top<=level.getMinBuildHeight()) return;
        int y=p.getY();
        if (pavement==null) {
            double t=Math.max(0,(edge(local.getX(),local.getZ())-2)/(STRIP_BLEND-2));
            y=(int)Math.round(Mth.lerp(t*t*(3-2*t),y,top));
            if (y==top) return;
            pavement=DUNE_SAND.get().defaultBlockState();
        }
        var at=p.mutable();
        int low=Math.min(top,y);
        for (int i=top;i>=low;i--) if (!natural(level.getBlockState(at.setY(i)))) return;
        for (int i=top;i>y;i--) level.setBlock(at.setY(i),Blocks.AIR.defaultBlockState(),Starport.FLAGS);
        for (int i=top+1;i<y;i++) level.setBlock(at.setY(i),Blocks.SANDSTONE.defaultBlockState(),Starport.FLAGS);
        level.setBlock(at.setY(y),pavement,Starport.FLAGS);
    }
}
