package com.pinnacle.pop.geonosis;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.util.Objects;
import java.util.zip.GZIPInputStream;

/**
 * The Petranaki arena and the massif it is cut into, authored and drawn in tools/gen_geonosis.py. Each column is a list
 * of runs (first y, length, block) measured from the arena floor. Loaded once and shared read-only by every chunk worker.
 */
final class ArenaPlan {
    /** The plan covers |x| and |z| up to this, centred on the middle of the arena floor. */
    static final int REACH = 128;
    private static final int WIDTH = REACH * 2 + 1;
    private static BlockState[] palette;
    private static final int[][] RUNS = load();

    private static int[][] load() {
        int[][] runs = new int[WIDTH * WIDTH][];
        var resource = ArenaPlan.class.getResourceAsStream("/data/pinnacleofpower/geonosis_arena.plan.gz");
        try (var data = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Objects.requireNonNull(resource))))) {
            palette = new BlockState[data.readUnsignedShort()];
            for (int i = 0; i < palette.length; i++)
                palette[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), data.readUTF(), false).blockState();
            for (int columns = data.readInt(); columns > 0; columns--) {
                int x = data.readShort(), z = data.readShort(), count = data.readUnsignedShort();
                if (Math.abs(x) > REACH || Math.abs(z) > REACH) throw new IllegalArgumentException("Arena plan out of bounds");
                int[] column = new int[count * 3];
                for (int i = 0; i < column.length; i += 3) {
                    column[i] = data.readShort();
                    column[i + 1] = data.readUnsignedShort();
                    column[i + 2] = data.readUnsignedShort();
                    if (column[i + 2] >= palette.length) throw new IllegalArgumentException("Arena plan block out of range");
                }
                runs[(z + REACH) * WIDTH + x + REACH] = column;
            }
            return runs;
        } catch (Exception e) {
            throw new IllegalStateException("Invalid Geonosis arena plan", e);
        }
    }

    static boolean covers(int x, int z) { return Math.abs(x) <= REACH && Math.abs(z) <= REACH; }

    /** Writes this column of the plan over the terrain; floor is the index of the arena floor in the column array. */
    static void apply(BlockState[] column, int x, int z, int floor) {
        if (!covers(x, z)) return;
        int[] runs = RUNS[(z + REACH) * WIDTH + x + REACH];
        if (runs == null) return;
        for (int i = 0; i < runs.length; i += 3) {
            var state = palette[runs[i + 2]];
            for (int y = floor + runs[i], end = y + runs[i + 1]; y < end; y++)
                if (y >= 0 && y < column.length) column[y] = state;
        }
    }

    /** True where the plan has built something in this column, so the terrain must not dress it. */
    static boolean built(int x, int z) {
        return covers(x, z) && RUNS[(z + REACH) * WIDTH + x + REACH] != null;
    }

    private ArenaPlan() {}
}
