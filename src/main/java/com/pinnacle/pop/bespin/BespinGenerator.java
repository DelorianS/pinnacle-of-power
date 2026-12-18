package com.pinnacle.pop.bespin;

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

/** Generate only the requested chunk. Even the largest spires never write across chunk borders. */
public final class BespinGenerator extends FlatLevelSource {
    public static final Codec<BespinGenerator> CODEC = FlatLevelGeneratorSettings.CODEC.fieldOf("settings")
            .xmap(BespinGenerator::new, BespinGenerator::settings).codec();

    public BespinGenerator(FlatLevelGeneratorSettings settings) {
        super(settings);
    }

    @Override protected Codec<? extends ChunkGenerator> codec() { return CODEC; }
    @Override public int getMinY() { return CloudCity.MIN; }
    @Override public int getGenDepth() { return CloudCity.HEIGHT; }
    @Override public int getSeaLevel() { return -63; }
    @Override public int getSpawnHeight(LevelHeightAccessor level) { return Bespin.STREET; }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender,
            RandomState random, StructureManager structures, ChunkAccess chunk) {
        if (Math.abs(chunk.getPos().x) > 38 || Math.abs(chunk.getPos().z) > 38) return CompletableFuture.completedFuture(chunk);
        var world = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        var sea = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        CloudCity column = new CloudCity();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        var sections = chunk.getSections();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                var states = column.build(x + x0, z + z0);
                boolean hitSurface = false;
                boolean hitFloor = false;
                for (int i = states.length - 1; i >= 0; i--) {
                    BlockState state = states[i];
                    if (state.isAir()) continue;
                    int y = i + CloudCity.MIN;
                    sections[chunk.getSectionIndex(y)].setBlockState(x, y & 15, z, state, false);
                    if (!hitSurface) {
                        world.update(x, y, z, state);
                        hitSurface = true;
                    }
                    if (!hitFloor && Heightmap.Types.OCEAN_FLOOR_WG.isOpaque().test(state)) {
                        sea.update(x, y, z, state);
                        hitFloor = true;
                    }
                }
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        var states = new CloudCity().build(x, z);
        for (int i = states.length - 1; i >= 0; i--) {
            if (type.isOpaque().test(states[i])) return CloudCity.MIN + i + 1;
        }
        return level.getMinBuildHeight();
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        return new NoiseColumn(CloudCity.MIN, new CloudCity().build(x, z));
    }
}
