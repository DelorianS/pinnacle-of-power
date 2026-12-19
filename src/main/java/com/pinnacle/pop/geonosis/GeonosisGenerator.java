package com.pinnacle.pop.geonosis;

import com.mojang.serialization.Codec;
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

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/** Fills Geonosis chunk by chunk from {@link GeonosisColumn}. */
public final class GeonosisGenerator extends FlatLevelSource {
    public static final Codec<GeonosisGenerator> CODEC = FlatLevelGeneratorSettings.CODEC.fieldOf("settings")
            .xmap(GeonosisGenerator::new, GeonosisGenerator::settings).codec();

    public GeonosisGenerator(FlatLevelGeneratorSettings settings) { super(settings); }

    @Override protected Codec<? extends ChunkGenerator> codec() { return CODEC; }
    @Override public int getMinY() { return GeonosisColumn.MIN; }
    @Override public int getGenDepth() { return GeonosisColumn.HEIGHT; }
    @Override public int getSeaLevel() { return GeonosisColumn.MIN; }
    @Override public int getSpawnHeight(LevelHeightAccessor level) { return GeonosisColumn.GROUND_Y + 1; }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender,
            RandomState random, StructureManager structures, ChunkAccess chunk) {
        var world = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        var floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        var column = new GeonosisColumn();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        var sections = chunk.getSections();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                var states = column.build(x + x0, z + z0);
                boolean hitSurface = false, hitFloor = false;
                for (int i = states.length - 1; i >= 0; i--) {
                    BlockState state = states[i];
                    if (state.isAir()) continue;
                    int y = i + GeonosisColumn.MIN;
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
        var states = new GeonosisColumn().build(x, z);
        for (int i = states.length - 1; i >= 0; i--)
            if (type.isOpaque().test(states[i])) return GeonosisColumn.MIN + i + 1;
        return level.getMinBuildHeight();
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        return new NoiseColumn(GeonosisColumn.MIN, new GeonosisColumn().build(x, z).clone());
    }
}
