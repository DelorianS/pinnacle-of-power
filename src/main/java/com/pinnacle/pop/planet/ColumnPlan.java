package com.pinnacle.pop.planet;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.util.Objects;
import java.util.zip.GZIPInputStream;

/** Run-length encoded plans from tools/buildkit/plan.py, resolved once after block registration.
 * One immutable palette and column index shared by chunk workers and terrain queries. */
public final class ColumnPlan {
    private final int reach, width;
    private final BlockState[] palette;
    private final int[][] runs;

    public ColumnPlan(String name, int reach) {
        this.reach = reach;
        width = 2 * reach + 1;
        runs = new int[width * width][];
        var resource = ColumnPlan.class.getResourceAsStream("/data/pinnacleofpower/" + name + ".plan.gz");
        try (var data = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Objects.requireNonNull(resource))))) {
            palette = new BlockState[data.readUnsignedShort()];
            for (int i = 0; i < palette.length; i++)
                palette[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), data.readUTF(), false).blockState();
            for (int columns = data.readInt(); columns > 0; columns--) {
                int x = data.readShort(), z = data.readShort(), count = data.readUnsignedShort();
                if (Math.abs(x) > reach || Math.abs(z) > reach) throw new IllegalArgumentException("Column plan out of bounds");
                int[] column = new int[count * 3];
                for (int i = 0; i < column.length; i += 3) {
                    column[i] = data.readShort();
                    column[i + 1] = data.readUnsignedShort();
                    column[i + 2] = data.readUnsignedShort();
                    if (column[i + 2] >= palette.length) throw new IllegalArgumentException("Column plan block out of range");
                }
                runs[(z + reach) * width + x + reach] = column;
            }
        } catch (Exception e) {
            throw new IllegalStateException("Invalid column plan " + name, e);
        }
    }

    private boolean covers(int x, int z) { return Math.abs(x) <= reach && Math.abs(z) <= reach; }

    /** Writes this column of the plan over the terrain; floor is the index of the reference level in the column array. */
    public void apply(BlockState[] column, int x, int z, int floor) {
        if (!covers(x, z)) return;
        int[] columnRuns = runs[(z + reach) * width + x + reach];
        if (columnRuns == null) return;
        for (int i = 0; i < columnRuns.length; i += 3) {
            var state = palette[columnRuns[i + 2]];
            for (int y = floor + columnRuns[i], end = y + columnRuns[i + 1]; y < end; y++)
                if (y >= 0 && y < column.length) column[y] = state;
        }
    }

    /** True where the plan has built something in this column, so the terrain must not dress it. */
    public boolean built(int x, int z) {
        return covers(x, z) && runs[(z + reach) * width + x + reach] != null;
    }
}
