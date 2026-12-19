package buildkit;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.File;
import java.util.*;

/**
 * Lets the game generate part of a world and saves what a player could see of it as a structure file, so buildkit can
 * draw real generator output. Asked for with -Psurvey=dimension:x0:z0:x1:z1[;...]; each region lands in
 * build/buildkitSurvey/&lt;name&gt;.nbt. Does nothing when no survey is asked for.
 */
@GameTestHolder("buildkit")
@PrefixGameTestTemplate(false)
public class SurveyTests {
    @GameTest(template="empty", timeoutTicks=12000)
    public static void survey(GameTestHelper h) throws Exception {
        String ask = System.getProperty("buildkit.survey", "");
        if (ask.isBlank()) { h.succeed(); return; }
        var out = new File(new File(System.getProperty("buildkit.designs")).getParentFile(), "buildkitSurvey");
        out.mkdirs();
        int n = 0;
        for (String job : ask.split(";")) {
            String[] p = job.split(":");
            var id = ResourceLocation.fromNamespaceAndPath(p[0], p[1]);
            var level = h.getLevel().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, id));
            h.assertTrue(level != null, "No dimension " + id);
            int x0 = Integer.parseInt(p[2]), z0 = Integer.parseInt(p[3]), x1 = Integer.parseInt(p[4]), z1 = Integer.parseInt(p[5]);
            for (int cx = x0 >> 4; cx <= x1 >> 4; cx++)
                for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) level.getChunk(cx, cz, ChunkStatus.FULL, true);
            int w = x1 - x0 + 1, d = z1 - z0 + 1;
            int[] top = new int[w * d];
            for (int x = 0; x < w; x++) for (int z = 0; z < d; z++)
                top[x * d + z] = level.getHeight(Heightmap.Types.WORLD_SURFACE, x0 + x, z0 + z) - 1;
            var palette = new LinkedHashMap<BlockState, Integer>();
            var blocks = new ListTag();
            int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
            var cells = new ArrayList<int[]>();
            var pos = new BlockPos.MutableBlockPos();
            for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
                int low = top[x * d + z];
                for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int i = x + o[0], k = z + o[1];
                    if (i >= 0 && i < w && k >= 0 && k < d) low = Math.min(low, top[i * d + k]);
                }
                // Skin of the ground, plus everything under overhangs and in tunnels down to the floor of the arena.
                for (int y = top[x * d + z]; y >= Math.min(low - 3, top[x * d + z] - 3); y--) {
                    var s = level.getBlockState(pos.set(x0 + x, y, z0 + z));
                    if (s.isAir()) continue;
                    cells.add(new int[]{x, y, z, palette.computeIfAbsent(s, k -> palette.size())});
                    minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                }
                for (int y = top[x * d + z] - 4; y > Math.min(low - 3, top[x * d + z] - 3) - 60 && y > level.getMinBuildHeight(); y--) {
                    var s = level.getBlockState(pos.set(x0 + x, y, z0 + z));
                    if (s.isAir() || !exposed(level, pos)) continue;
                    cells.add(new int[]{x, y, z, palette.computeIfAbsent(s, k -> palette.size())});
                    minY = Math.min(minY, y);
                }
            }
            for (int[] c : cells) {
                var b = new CompoundTag();
                var at = new ListTag();
                at.add(IntTag.valueOf(c[0])); at.add(IntTag.valueOf(c[1] - minY)); at.add(IntTag.valueOf(c[2]));
                b.put("pos", at); b.putInt("state", c[3]);
                blocks.add(b);
            }
            var states = new ListTag();
            for (var s : palette.keySet()) states.add(NbtUtils.writeBlockState(s));
            var root = new CompoundTag();
            var size = new ListTag();
            size.add(IntTag.valueOf(w)); size.add(IntTag.valueOf(maxY - minY + 1)); size.add(IntTag.valueOf(d));
            root.put("size", size); root.put("palette", states); root.put("blocks", blocks); root.put("entities", new ListTag());
            root.putInt("DataVersion", 3465);
            String name = (p.length > 6 ? p[6] : p[1] + "_" + n);
            NbtIo.writeCompressed(root, new File(out, name + ".nbt"));
            java.nio.file.Files.writeString(new File(out, name + ".txt").toPath(), x0 + " " + minY + " " + z0 + "\n");
            n++;
        }
        h.succeed();
    }

    private static boolean exposed(net.minecraft.server.level.ServerLevel level, BlockPos p) {
        for (var dir : net.minecraft.core.Direction.values()) if (!level.getBlockState(p.relative(dir)).canOcclude()) return true;
        return false;
    }
}
