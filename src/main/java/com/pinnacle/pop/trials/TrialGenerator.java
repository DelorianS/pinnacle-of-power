package com.pinnacle.pop.trials;

import com.pinnacle.pop.yavin.Yavin;
import com.pinnacle.pop.bespin.Bespin;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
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

public final class TrialGenerator extends FlatLevelSource {
    public static final ResourceLocation ILUM = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "ilum");
    public static final ResourceLocation KAMINO = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "kamino");
    public static final java.util.Map<ResourceLocation, ResourceLocation> ORBITS = java.util.Map.of(
            Yavin.WORLD, Yavin.ORBIT, Bespin.WORLD, Bespin.ORBIT, ILUM, ILUM.withSuffix("_orbit"), KAMINO, KAMINO.withSuffix("_orbit"));
    static final Codec<TrialGenerator> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(TrialGenerator::settings),
            Codec.BOOL.fieldOf("ocean").forGetter(g -> g.ocean)
    ).apply(instance, TrialGenerator::new));
    private final boolean ocean;

    public TrialGenerator(FlatLevelGeneratorSettings settings, boolean ocean) {
        super(settings);
        this.ocean = ocean;
    }

    public static boolean isSite(Level level) {
        return ILUM.equals(level.dimension().location()) || KAMINO.equals(level.dimension().location());
    }

    /** Shared with distant terrain workers. The caller owns the scratch array. */
    public BlockState[] fill(BlockState[] states, int x, int z) {
        return column(states, x, z, ocean);
    }

    public static BlockState[] column(BlockState[] states, int x, int z, boolean ocean) {
        if (ocean) {
            java.util.Arrays.fill(states, Blocks.AIR.defaultBlockState());
            Kamino.fill(states, x, z);
        }
        else {
            glacier(states,x,z);
            EastWalk.carve(states,x,z);
        }
        return states;
    }

    static void glacier(BlockState[] states,int x,int z) {
        java.util.Arrays.fill(states, Blocks.AIR.defaultBlockState());
        if (!Sanctuary.fill(states,x,z)) Ilum.fill(states,x,z);
    }

    @Override protected Codec<? extends ChunkGenerator> codec() { return CODEC; }
    @Override public void spawnOriginalMobs(net.minecraft.server.level.WorldGenRegion region) {
        if (!ocean) Witnesses.place(region);
    }

    @Override public int getMinY() { return -64; }
    @Override public int getGenDepth() { return 384; }
    @Override public int getSeaLevel() { return ocean ? 69 : 62; }
    @Override public int getSpawnHeight(LevelHeightAccessor level) { return 96; }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender,
            RandomState random, StructureManager structures, ChunkAccess chunk) {
        var world = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        var sea = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        BlockState[] column = new BlockState[384];
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        var sections = chunk.getSections();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                var states = fill(column, x + x0, z + z0);
                boolean hitSurface = false;
                boolean hitFloor = false;
                for (int i = states.length - 1; i >= 0; i--) {
                    BlockState state = states[i];
                    if (state.isAir()) continue;
                    int y = i - 64;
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
        var states = fill(new BlockState[384], x, z);
        for (int i = states.length - 1; i >= 0; i--) {
            if (type.isOpaque().test(states[i])) return i - 64 + 1;
        }
        return level.getMinBuildHeight();
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        return new NoiseColumn(-64, fill(new BlockState[384], x, z));
    }
}
