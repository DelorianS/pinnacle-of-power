package com.pinnacle.pop.city;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Objects;

/** Pedestrian level. Everything here ends below the low speeder lanes and the Works. */
final class Underworld {
    static final int HEIGHT = 16;
    private static final int BASE = NightLine.FLOOR - CityColumn.MIN;
    private static final int WEST = -24, NORTH = 3, WIDTH = 240, DEPTH = 40;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private static final class Concourse {
        static final BlockState[][][] LINE = read("underworld/neon/night_bazaar", WIDTH, DEPTH, HEIGHT);
    }

    private static final class Courts {
        static final BlockState[][][][] PLANS = courts("underworld/neon/");
    }

    // Original structures are only read while checking a pre-refit save.
    private static final class Previous {
        static final BlockState[][][] LINE = read("underworld/night_bazaar", WIDTH, DEPTH, HEIGHT);
        static final BlockState[][][][] PLANS = courts("underworld/");
    }

    private static BlockState[][][][] courts(String directory) {
        return Arrays.stream(new String[]{"compressor","exchange","nursery"})
                .map(name -> read(directory+name,41,41,15)).toArray(BlockState[][][][]::new);
    }

    private static BlockState material(CompoundTag entry) {
        // All optional finishes are single, inert blocks. Resolve only once per palette entry.
        if (entry.contains("ProfileBlock")) {
            var key = ResourceLocation.tryParse(entry.getString("ProfileBlock"));
            if (key!=null) {
                var block = BuiltInRegistries.BLOCK.getOptional(key);
                if (block.isPresent()) {
                    var state = block.get().defaultBlockState();
                    if (!state.isAir() && !state.hasBlockEntity()) return state;
                }
            }
        }
        return NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),entry);
    }

    /** A missing template cell means open air, including space cut out of a previously solid tower. */
    static BlockState[][][] read(String name, int width, int depth, int height) {
        String file = "/data/pinnacleofpower/structures/"+name+".nbt";
        var plan = new BlockState[width][depth][height];
        try (var in = Objects.requireNonNull(Underworld.class.getResourceAsStream(file),file)) {
            var tag = NbtIo.readCompressed(in);
            var size = tag.getList("size",3);
            if (size.getInt(0)!=width || size.getInt(1)!=height || size.getInt(2)!=depth)
                throw new IllegalStateException("Unexpected structure dimensions in "+file);
            var palette = tag.getList("palette",10).stream().map(t -> material((CompoundTag)t)).toList();
            for (var row : plan) for (var column : row) Arrays.fill(column,AIR);
            for (var raw : tag.getList("blocks",10)) {
                var cell = (CompoundTag)raw;
                var pos = cell.getList("pos",3);
                plan[pos.getInt(0)][pos.getInt(2)][pos.getInt(1)] = palette.get(cell.getInt("state"));
            }
            return plan;
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    static boolean concourse(int x,int z) {
        return x>=WEST && x<WEST+WIDTH && z>=NORTH && z<NORTH+DEPTH;
    }

    static boolean court(int i,int j) {
        // Leave the civic foundations and portal rim intact. Use different hash bits from tower profiles.
        return (CityColumn.hash(i,j)>>9 & 7)<3 && !StreetMarks.reserved(i,j);
    }

    static void build(BlockState[] column,int x,int z,int i,int j,int u,int v,int edge,int line,int lot) {
        build(column,x,z,i,j,u,v,edge,line,lot,false);
    }

    static void build(BlockState[] column,int x,int z,int i,int j,int u,int v,int edge,int line,int lot,boolean previous) {
        if (concourse(x,z)) {
            System.arraycopy((previous ? Previous.LINE : Concourse.LINE)[x-WEST][z-NORTH],0,column,BASE,HEIGHT);
        } else if (edge<=20 && court(i,j)) {
            // Keep the street lift and its corner lights, with an unobstructed approach from the square.
            if (u>=19 && Math.abs(v)<=1) return;
            var cells = (previous ? Previous.PLANS : Courts.PLANS)[lot>>9 & 7][u+20][v+20];
            System.arraycopy(cells,0,column,BASE,cells.length);
        } else if (line>=20 && line<=21 && edge>=21 && !StreetMarks.portal(i,j)) {
            // Open the former solid checkpoints at intersections. Alternate low and tall trusses.
            int lintel = 7+(lot>>13 & 3);
            Arrays.fill(column,BASE+1,BASE+lintel,AIR);
            column[BASE+lintel] = edge==23 ? Coruscant.DECK_LIGHT.get().defaultBlockState()
                    : line==20 ? Blocks.WAXED_CUT_COPPER.defaultBlockState() : Coruscant.TITANIUM.get().defaultBlockState();
        }
    }

    private Underworld() {}
}
