package com.pinnacle.pop.naboo;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.util.Objects;
import java.util.zip.GZIPInputStream;

/** Fixed upper city authored in tools/gen_theed.py. Resolve the palette once and publish
 * immutable columns. Terrain queries, async chunk workers and heightmaps share the same plan. */
final class RoyalQuarter {
    private static final int RADIUS = 152, WIDTH = RADIUS * 2 + 1;
    private static final int PAVING = NabooColumn.PLATEAU_Y - 1 - NabooColumn.MIN;
    private record Cell(int y, BlockState state, Cell next) {}
    private static final Cell[] PLAN = load();

    private static int index(int x, int z) {
        return (z + RADIUS) * WIDTH + x + RADIUS;
    }

    private static Cell[] load() {
        Cell[] plan = new Cell[WIDTH * WIDTH];
        var resource = RoyalQuarter.class.getResourceAsStream("/data/pinnacleofpower/theed.plan.gz");
        try (var data = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Objects.requireNonNull(resource))))) {
            BlockState[] palette = new BlockState[data.readUnsignedShort()];
            for (int i = 0; i < palette.length; i++) {
                palette[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), data.readUTF(), false).blockState();
            }
            for (int count = data.readInt(); count > 0; count--) {
                int x = data.readShort(), y = data.readByte(), z = data.readShort();
                if (Math.abs(x) > RADIUS || Math.abs(z) > RADIUS) throw new IllegalArgumentException("Theed plan out of bounds");
                int slot = index(x, z);
                plan[slot] = new Cell(PAVING + y, palette[data.readUnsignedShort()], plan[slot]);
            }
            return plan;
        } catch (Exception e) {
            throw new IllegalStateException("Invalid Theed plan", e);
        }
    }

    static void apply(BlockState[] column, int x, int z) {
        if (Math.abs(x) > RADIUS || Math.abs(z) > RADIUS) return;
        for (Cell c = PLAN[index(x,z)]; c != null; c = c.next) column[c.y] = c.state;
    }
}
