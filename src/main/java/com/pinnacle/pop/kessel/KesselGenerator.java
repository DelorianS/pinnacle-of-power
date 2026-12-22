package com.pinnacle.pop.kessel;

import com.mojang.serialization.Codec;
import com.pinnacle.pop.planet.ColumnPlan;
import com.pinnacle.pop.planet.PlanetRegistry;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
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

import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import static net.minecraft.world.level.block.Blocks.*;

/** The port and the pit share a level shelf. Folded shale ridges rise around it. */
public final class KesselGenerator extends FlatLevelSource {
    public static final Codec<KesselGenerator> CODEC = FlatLevelGeneratorSettings.CODEC.fieldOf("settings")
            .xmap(KesselGenerator::new, KesselGenerator::settings).codec();

    private static final int MIN = -64, HEIGHT = 384;
    private static final SimplexNoise RIDGE = new SimplexNoise(new LegacyRandomSource(852034L));
    private static final SimplexNoise WARP = new SimplexNoise(new LegacyRandomSource(4512854L));

    private static final class Mine {
        static final ColumnPlan PLAN = new ColumnPlan("kessel", 96);
    }

    public static BlockState[] column(BlockState[] out, int x, int z) {
        double edge = Math.min(Math.hypot(x,z)-61, Math.hypot(x,z-79)-18);
        double rough = Mth.clamp(edge/36, 0, 1);
        double fold = WARP.getValue(x/65., z/70.);
        double ridge = 1-Math.abs(RIDGE.getValue(x/154.+.19*fold, z/205.));
        double grit = WARP.getValue(x/11.,z/13.);
        int top = Kessel.RIM + (int)Math.round(rough * (10*fold + 2*grit
                + 4*Math.floor(13*Math.pow(ridge, 6)) - 6));
        out[0] = BEDROCK.defaultBlockState();
        Arrays.fill(out, 1, 24-MIN, DEEPSLATE.defaultBlockState());
        Arrays.fill(out, 24-MIN, top-MIN, TUFF.defaultBlockState());
        Arrays.fill(out, top-MIN+1, HEIGHT, AIR.defaultBlockState());
        int warp = (int)Math.round(6*fold + 1.7*grit);
        for (int y = top-26; y < top; y++) {
            int band = Math.floorMod(y+warp, 15);
            out[y-MIN] = (band<2 ? GRAY_TERRACOTTA : band<6 ? BROWN_TERRACOTTA :
                    band<9 ? PlanetRegistry.RUST_ROCK.get() : band==9 ? TERRACOTTA : DRIPSTONE_BLOCK).defaultBlockState();
        }
        out[top-MIN] = (grit > .48 ? COARSE_DIRT : grit < -.32 ? PlanetRegistry.HARDPAN.get() : PACKED_MUD).defaultBlockState();
        // Narrow deposits also outcrop in the eroded gullies beyond the prison.
        if (edge > 6 && Math.abs(RIDGE.getValue(x/37.,z/37.)) < .05 && grit > .24) {
            int y = top - 3 + (int)(3*grit);
            out[y-MIN] = Kessel.VEIN.get().defaultBlockState();
            out[y-MIN-1] = Kessel.VEIN.get().defaultBlockState();
        }
        Mine.PLAN.apply(out, x, z, Kessel.RIM - MIN);
        return out;
    }

    KesselGenerator(FlatLevelGeneratorSettings settings) { super(settings); }

    @Override protected Codec<? extends ChunkGenerator> codec() { return CODEC; }
    @Override public int getMinY() { return MIN; }
    @Override public int getGenDepth() { return HEIGHT; }
    @Override public int getSeaLevel() { return MIN; }
    @Override public int getSpawnHeight(LevelHeightAccessor level) { return Kessel.RIM + 1; }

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
                for (int i = states.length - 1; i >= 0; i--) {
                    BlockState state = states[i];
                    if (state.isAir()) continue;
                    int y = i + MIN;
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
            if (type.isOpaque().test(states[i])) return MIN + i + 1;
        return level.getMinBuildHeight();
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        return new NoiseColumn(MIN, column(new BlockState[HEIGHT], x, z));
    }
}
