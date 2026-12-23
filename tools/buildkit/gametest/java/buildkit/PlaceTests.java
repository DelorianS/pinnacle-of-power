package buildkit;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.File;
import java.nio.file.*;
import java.util.*;

/** Places every design under build/buildkit in a real world and lists each block the game changed, dropped or refused. */
@GameTestHolder("buildkit")
@PrefixGameTestTemplate(false)
public class PlaceTests {
    @GameTest(template="empty", timeoutTicks=400)
    public static void place(GameTestHelper h) throws Exception {
        var root = Path.of(System.getProperty("buildkit.designs"));
        var files = new ArrayList<File>();
        try (var walk = Files.walk(root,2)) { walk.filter(p -> p.toString().endsWith(".nbt")).sorted().forEach(p -> files.add(p.toFile())); }
        h.assertTrue(!files.isEmpty(),"No designs in "+root);
        var level = h.getLevel();
        var report = new ArrayList<String>();
        var placed = new LinkedHashMap<File, BlockPos>();
        var at = h.absolutePos(BlockPos.ZERO).atY(200).east(64); // open sky, clear of terrain
        for (var file : files) {
            var tag = NbtIo.readCompressed(file);
            var template = new StructureTemplate();
            template.load(BuiltInRegistries.BLOCK.asLookup(),tag);
            // Long designs can cross the edge of the prepared spawn area. Finish generating
            // the footprint and its neighbor-update margin before lighting the first block.
            for (int x=(at.getX()-1)>>4; x<=(at.getX()+template.getSize().getX())>>4; x++)
                for (int z=(at.getZ()-1)>>4; z<=(at.getZ()+template.getSize().getZ())>>4; z++)
                    level.getChunk(x,z);
            template.placeInWorld(level,at,at,new StructurePlaceSettings(),RandomSource.create(1),3);
            placed.put(file,at);
            compare(level,at,tag,file,"on placing",report);
            at = at.offset(template.getSize().getX()+16,0,0);
        }
        h.runAfterDelay(100,() -> {
            try {
                for (var e : placed.entrySet()) compare(level,e.getValue(),NbtIo.readCompressed(e.getKey()),e.getKey(),"after 5 seconds",report);
                report.add(files.size()+" design(s) placed, "+report.size()+" difference(s)");
                Files.write(root.resolve("verify.txt"),report);
            } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
            h.assertTrue(report.size() == 1,report.get(0));
            h.succeed();
        });
    }

    private static void compare(net.minecraft.server.level.ServerLevel level, BlockPos at, CompoundTag tag, File file, String when, List<String> report) {
        var palette = tag.getList("palette",10);
        for (var item : tag.getList("blocks",10)) {
            var c = (CompoundTag) item;
            var want = palette.getCompound(c.getInt("state"));
            var p = c.getList("pos",3);
            BlockState got = level.getBlockState(at.offset(p.getInt(0),p.getInt(1),p.getInt(2)));
            var bad = new StringJoiner(", ");
            String id = BuiltInRegistries.BLOCK.getKey(got.getBlock()).toString();
            if (!id.equals(want.getString("Name"))) bad.add("became "+id);
            else {
                var props = want.getCompound("Properties");
                for (String k : props.getAllKeys()) {
                    var property = got.getBlock().getStateDefinition().getProperty(k);
                    if (property == null) bad.add("has no property "+k);
                    else if (!name(got,property).equals(props.getString(k))) bad.add(k+" "+props.getString(k)+" became "+name(got,property));
                }
            }
            if (bad.length() > 0) report.add(file.getName()+" "+when+": "+want.getString("Name")+" at "+p.getInt(0)+" "+p.getInt(1)+" "+p.getInt(2)+" "+bad);
        }
    }
    private static <T extends Comparable<T>> String name(BlockState s, net.minecraft.world.level.block.state.properties.Property<T> p) { return p.getName(s.getValue(p)); }
}
