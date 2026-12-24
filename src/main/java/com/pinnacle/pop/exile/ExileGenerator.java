package com.pinnacle.pop.exile;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;

import java.io.IOException;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import static net.minecraft.world.level.block.Blocks.*;

/** Read-only shrine columns shared by terrain generation, height queries and distant scenery. */
public final class ExileGenerator extends FlatLevelSource {
    static final Codec<ExileGenerator> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(ExileGenerator::settings),
            Codec.BOOL.fieldOf("forest").forGetter(g -> g.forest),
            Codec.BOOL.optionalFieldOf("mandalore", false).forGetter(g -> g.mandalore),
            Codec.BOOL.optionalFieldOf("yavin", false).forGetter(g -> g.yavin)
    ).apply(instance, ExileGenerator::new));
    private final boolean forest, mandalore, yavin;
    private static final int HEIGHT = 256;
    private static final int FLOOR = 80;

    private ExileGenerator(FlatLevelGeneratorSettings settings, boolean forest, boolean mandalore, boolean yavin) {
        super(settings);
        this.forest = forest;
        this.mandalore = mandalore;
        this.yavin = yavin;
    }

    @Override protected Codec<? extends ChunkGenerator> codec() { return CODEC; }
    @Override public int getMinY() { return 0; }
    @Override public int getGenDepth() { return HEIGHT; }
    @Override public int getSeaLevel() { return yavin ? 70 : 64; }
    @Override public int getSpawnHeight(LevelHeightAccessor level) { return FLOOR + 1; }

    // Initialized only when the first shrine chunk is requested, after block registration.
    private static final class Plans {
        static final BlockState[][] TREE = read("veil_tree", 49, 73);
        static final BlockState[][] GATE = read("ashen_gate", 49, 89);
        static final BlockState[][] COURT = read("mandalore_court", 49, 73);
    }

    static BlockState[][] read(String name, int width, int depth) {
        try (var file = ExileGenerator.class.getResourceAsStream("/data/pinnacleofpower/structures/" + name + ".nbt")) {
            var tag = NbtIo.readCompressed(Objects.requireNonNull(file, name));
            var size = tag.getList("size", 3);
            if (size.getInt(0) != width || size.getInt(2) != depth || size.getInt(1) > HEIGHT - FLOOR)
                throw new IllegalStateException("Incorrect shrine bounds for " + name);
            var entries = tag.getList("palette", 10);
            var palette = new BlockState[entries.size()];
            for (int i = 0; i < palette.length; i++)
                palette[i] = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), entries.getCompound(i));
            var columns = new BlockState[width * depth][size.getInt(1)];
            for (var col : columns) Arrays.fill(col, AIR.defaultBlockState());
            for (var entry : tag.getList("blocks", 10)) {
                var cell = (CompoundTag) entry;
                var pos = cell.getList("pos", 3);
                columns[width * pos.getInt(2) + pos.getInt(0)][pos.getInt(1)] = palette[cell.getInt("state")];
            }
            return columns;
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load " + name, e);
        }
    }

    static int hash(int x, int z) {
        int h = x * 0x632be5ab ^ z * 0x9e3779b9;
        h = (h ^ h >>> 16) * 0x85ebca6b;
        return (h ^ h >>> 13) & Integer.MAX_VALUE;
    }

    static double noise(int x, int z, int scale) {
        int i = Math.floorDiv(x, scale), j = Math.floorDiv(z, scale);
        double u = Math.floorMod(x, scale) / (double) scale, v = Math.floorMod(z, scale) / (double) scale;
        return Mth.lerp2(u*u*(3-2*u), v*v*(3-2*v), hash(i,j), hash(i+1,j), hash(i,j+1), hash(i+1,j+1))
                / 1073741824.0 - 1;
    }

    // Dathomir eases down to the perimeter of the Veil Tree.
    private static int edge(int x, int z) {
        return Math.max(Math.abs(x) - 24, Math.abs(z - 12) - 36);
    }

    private static int surface(int x, int z, int margin, boolean forest) {
        double weathering = 3 * noise(x,z,8) + noise(x,z,3);
        double ridge = noise(x+700,z,41);
        double bed = forest ? 11 * noise(x,z,32) + 27 * Math.max(0, ridge)
                : 9 * noise(x,z,46) + Math.floor(9 * Mth.clamp((ridge-.12)*2, 0, 1)) * 5;
        return FLOOR + (int) ((bed + weathering) * Mth.clamp(margin / 31.0, 0, 1));
    }

    private static void wilds(BlockState[] column, int x, int z, int top, int margin, boolean mandalore) {
        if (mandalore) {
            int strata = (int) (noise(x,z,29)*4);
            for (int y = top - 16; y <= top; y++) {
                int band = Math.floorMod(y + strata, 11);
                column[y] = (band == 0 ? CALCITE : band < 5 ? TUFF : ANDESITE).defaultBlockState();
            }
            return;
        }
        int h = hash(x,z);
        column[top] = (noise(x,z,7) > .35 ? WARPED_NYLIUM : CRIMSON_NYLIUM).defaultBlockState();
        if (h % 7 == 0) column[top+1] = (column[top].is(WARPED_NYLIUM) ? WARPED_ROOTS : CRIMSON_ROOTS).defaultBlockState();
        if (margin < 2) return;
        // One potential giant fungus per cell. Evaluate its base
        // once in world coordinates so crowns remain continuous across chunk boundaries.
        int span = 18;
        int i = Math.floorDiv(x,span), j = Math.floorDiv(z,span);
        int seed = hash(i+123,j-32);
        if (seed % 5 == 0) return;
        int cx = i*span + 6 + (seed & 3), cz = j*span + 6 + ((seed >> 3) & 3);
        int dx = Math.abs(x-cx), dz = Math.abs(z-cz);
        int dist = dx*dx + dz*dz;
        if (dist > 25 || edge(cx,cz) <= 6) return;
        int base = surface(cx,cz,edge(cx,cz),true);
        int cap = base + 9 + seed % 15;
        if (dist <= 1 && top < cap) Arrays.fill(column,top,cap,CRIMSON_STEM.defaultBlockState());
        int y = cap - dist / 10;
        if (y > top) {
            column[y] = NETHER_WART_BLOCK.defaultBlockState();
            column[y-1] = (dist == 4 || h % 11 == 0 ? SHROOMLIGHT : NETHER_WART_BLOCK).defaultBlockState();
        }
    }

    /** Shared with distant terrain workers. The caller owns the scratch array. */
    public BlockState[] column(BlockState[] out, int x, int z) {
        return yavin ? YavinTerrain.column(out,x,z) : column(out, x, z, forest, mandalore);
    }

    public static BlockState[] mandalore(BlockState[] out, int x, int z) {
        return column(out, x, z, false, true);
    }

    private static BlockState[] column(BlockState[] out, int x, int z, boolean forest, boolean mandalore) {
        if (!forest && !mandalore) {
            var gate = Math.abs(x) <= 24 && z >= -40 && z <= 48 ? Plans.GATE[(z + 40) * 49 + x + 24] : null;
            return MorabandTerrain.column(out, x, z, FLOOR, gate);
        }
        int margin = edge(x, z);
        int top = margin <= 0 ? FLOOR : surface(x, z, margin, forest);
        out[0] = BEDROCK.defaultBlockState();
        Arrays.fill(out, 1, top+1, (mandalore ? STONE : BLACKSTONE).defaultBlockState());
        Arrays.fill(out, top+1, HEIGHT, AIR.defaultBlockState());
        if (margin <= 0) {
            var plan = mandalore ? Plans.COURT : Plans.TREE;
            var shrine = plan[(z + 24) * 49 + x + 24];
            System.arraycopy(shrine, 0, out, FLOOR, shrine.length);
        } else wilds(out, x, z, top, margin, mandalore);
        return out;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender,
            RandomState random, StructureManager structures, ChunkAccess chunk) {
        var world = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        var floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        var buffer = new BlockState[HEIGHT];
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        var sections = chunk.getSections();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                var states = column(buffer, x + x0, z + z0);
                boolean hitSurface = false, hitFloor = false;
                for (int y = states.length - 1; y >= 0; y--) {
                    BlockState state = states[y];
                    if (state.isAir()) continue;
                    sections[chunk.getSectionIndex(y)].setBlockState(x, y & 15, z, state, false);
                    if (!hitSurface) { world.update(x, y, z, state); hitSurface = true; }
                    if (!hitFloor && Heightmap.Types.OCEAN_FLOOR_WG.isOpaque().test(state)) { floor.update(x, y, z, state); hitFloor = true; }
                }
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        var states = column(new BlockState[HEIGHT], x, z);
        for (int i = states.length - 1; i >= 0; i--)
            if (type.isOpaque().test(states[i])) return i + 1;
        return level.getMinBuildHeight();
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        return new NoiseColumn(0, column(new BlockState[HEIGHT], x, z));
    }
}
