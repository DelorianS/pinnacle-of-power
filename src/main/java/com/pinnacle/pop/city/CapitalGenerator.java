package com.pinnacle.pop.city;

import com.mojang.serialization.Codec;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.smuggling.Ports;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.Blocks;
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

/**
 * A flat foundation with the entire city baked into terrain. Both distant and live chunks use
 * the same column function. No neighbouring chunk loads, feature passes or global random state.
 */
public final class CapitalGenerator extends FlatLevelSource {
    static final Codec<CapitalGenerator> CITY_CODEC = FlatLevelGeneratorSettings.CODEC.fieldOf("settings")
            .xmap(CapitalGenerator::new, CapitalGenerator::settings).codec();

    public CapitalGenerator(FlatLevelGeneratorSettings settings) { super(settings); }

    @Override protected Codec<? extends ChunkGenerator> codec() { return CITY_CODEC; }
    @Override public int getMinY() { return -64; }
    @Override public int getGenDepth() { return 384; }
    @Override public int getSeaLevel() { return -63; }
    @Override public int getSpawnHeight(LevelHeightAccessor level) { return 85; }

    @Override public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender,
            RandomState random, StructureManager structures, ChunkAccess chunk) {
        var world = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        var sea = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        CityColumn column = new CityColumn();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        var sections = chunk.getSections();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            var states = column.build(x+x0, z+z0);
            boolean highest = true;
            for (int i = states.length - 1; i >= 0; i--) {
                BlockState state = states[i];
                if (state.isAir()) continue;
                int y = i + CityColumn.MIN;
                sections[chunk.getSectionIndex(y)].setBlockState(x, y & 15, z, state, false);
                // The blueprint uses solid blocks exclusively.
                if (highest) {
                    world.update(x,y,z,state);
                    sea.update(x,y,z,state);
                    highest = false;
                }
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    /** Populate the port desks and the two market arcades, once, during the normal entity generation pass. */
    @Override public void spawnOriginalMobs(WorldGenRegion region) {
        Ports.staff(region);
        var chunk = region.getCenter();
        if ((chunk.x != 5 && chunk.x != 6) || Math.abs(chunk.z)>4) return;
        for (int z : new int[]{-58,-51,-44,-37,37,44,51,58}) {
            if (Math.floorDiv(z,16)!=chunk.z) continue;
            int side = chunk.x == 5 ? -1 : 1;
            int x = 96 + (z%2==0 ? 11 : 3)*side;
            int kind = Math.floorMod(z*side,3);
            if (z%2!=0) {
                Species resident = switch (kind) {
                    case 0 -> Species.KESH_COURIER;
                    case 1 -> Species.ORRI_BROKER;
                    default -> Species.VELI_GUIDE;
                };
                var pedestrian = resident.type().create(region.getLevel());
                if (pedestrian != null) {
                    pedestrian.moveTo(x+.5,85,z+.5,90*side,0);
                    pedestrian.setPersistenceRequired();
                    region.addFreshEntity(pedestrian);
                }
                continue;
            }
            Villager local = EntityType.VILLAGER.create(region.getLevel());
            if (local == null) continue;
            local.setVillagerData(local.getVillagerData().setType(VillagerType.DESERT).setProfession(
                    kind==0 ? VillagerProfession.CARTOGRAPHER : kind==1 ? VillagerProfession.CLERIC : VillagerProfession.MASON));
            local.moveTo(x+.5,85,z+.5,90*side,0);
            local.setPersistenceRequired();
            region.addFreshEntity(local);
        }
    }

    @Override public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        var states = new CityColumn().build(x,z);
        for (int i = states.length - 1; i >= 0; i--)
            if (type.isOpaque().test(states[i])) return CityColumn.MIN + i + 1;
        return level.getMinBuildHeight();
    }

    @Override public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        return new NoiseColumn(CityColumn.MIN, new CityColumn().build(x,z));
    }
}
