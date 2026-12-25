package com.pinnacle.pop.naboo;

import com.mojang.serialization.Codec;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.smuggling.Ports;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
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

/** Deterministic terrain & Theed Royal Palace chunk generator for Naboo. */
public final class NabooGenerator extends FlatLevelSource {
    public static final Codec<NabooGenerator> CODEC = FlatLevelGeneratorSettings.CODEC.fieldOf("settings")
            .xmap(NabooGenerator::new, NabooGenerator::settings).codec();

    public NabooGenerator(FlatLevelGeneratorSettings settings) {
        super(settings);
    }

    @Override protected Codec<? extends ChunkGenerator> codec() { return CODEC; }
    @Override public int getMinY() { return NabooColumn.MIN; }
    @Override public int getGenDepth() { return NabooColumn.HEIGHT; }
    @Override public int getSeaLevel() { return NabooColumn.SEA_Y; }
    @Override public int getSpawnHeight(LevelHeightAccessor level) { return NabooColumn.PLATEAU_Y; }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender,
            RandomState random, StructureManager structures, ChunkAccess chunk) {
        var world = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        var sea = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        NabooColumn column = new NabooColumn();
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
                    int y = i + NabooColumn.MIN;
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

    /** Populate the Royal Landing Plaza & Palace promenade with Naboo citizens and envoys. */
    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
        Ports.staff(region);
        var chunk = region.getCenter();
        if (Math.abs(chunk.x) <= 6 && Math.abs(chunk.z - (Naboo.LAKE_Z >> 4)) <= 6)
            OtohGunga.populate(region);
        // A small, fixed population. Each resident belongs to one chunk and spawns only once.
        for (int side : new int[]{-1, 1}) {
            for (int z : new int[]{-41, -55, -73, -84}) {
                int x = side * (z == -73 ? 4 : 5);
                if (chunk.x != (x >> 4) || chunk.z != (z >> 4)) continue;
                var citizen = EntityType.VILLAGER.create(region.getLevel());
                if (citizen == null) continue;
                citizen.setVillagerData(citizen.getVillagerData().setProfession(
                        side < 0 ? VillagerProfession.LIBRARIAN : VillagerProfession.CARTOGRAPHER));
                citizen.moveTo(x+.5,124,z+.5,side < 0 ? 0 : 180,0);
                citizen.setPersistenceRequired();
                region.addFreshEntity(citizen);
            }
        }
        // One local per market and arcade, only on the first generation of the chunk.
        if (chunk.z==9 && (chunk.x==-3 || chunk.x==3)) {
            var local = EntityType.VILLAGER.create(region.getLevel());
            if (local!=null) {
                local.moveTo(chunk.x<0 ? -45.5 : 55.5,66,145.5,0,0);
                local.setPersistenceRequired();
                region.addFreshEntity(local);
            }
        }
        if (Math.abs(chunk.x) > 1 || chunk.z < 1 || chunk.z > 6) return;
        for (int z : new int[]{28, 42, 60, 76, 92, 102}) {
            if (Math.floorDiv(z, 16) != chunk.z) continue;
            int x = chunk.x == 0 ? 4 : -4;
            if (Math.floorDiv(x, 16) != chunk.x) continue;
            if (z == 92 || z == 28) {
                Species envoy = z == 92 ? Species.ORRI_BROKER : Species.VELI_GUIDE;
                var mob = envoy.type().create(region.getLevel());
                if (mob != null) {
                    mob.moveTo(x + 0.5, NabooColumn.PLATEAU_Y, z + 0.5, 180, 0);
                    mob.setPersistenceRequired();
                    region.addFreshEntity(mob);
                }
            } else {
                Villager local = EntityType.VILLAGER.create(region.getLevel());
                if (local == null) continue;
                int kind = Math.floorMod(z, 3);
                local.setVillagerData(local.getVillagerData()
                        .setType(VillagerType.PLAINS)
                        .setProfession(kind == 0 ? VillagerProfession.LIBRARIAN
                                : kind == 1 ? VillagerProfession.MASON : VillagerProfession.CARTOGRAPHER));
                local.moveTo(x + 0.5, NabooColumn.PLATEAU_Y, z + 0.5, 180, 0);
                local.setPersistenceRequired();
                region.addFreshEntity(local);
            }
        }
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        var states = new NabooColumn().build(x, z);
        for (int i = states.length - 1; i >= 0; i--) {
            if (type.isOpaque().test(states[i])) return NabooColumn.MIN + i + 1;
        }
        return level.getMinBuildHeight();
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        return new NoiseColumn(NabooColumn.MIN, new NabooColumn().build(x, z));
    }
}
