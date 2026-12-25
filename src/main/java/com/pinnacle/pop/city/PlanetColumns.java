package com.pinnacle.pop.city;

import com.pinnacle.pop.bespin.BespinGenerator;
import com.pinnacle.pop.bespin.CloudCity;
import com.pinnacle.pop.exile.ExileGenerator;
import com.pinnacle.pop.geonosis.GeonosisColumn;
import com.pinnacle.pop.geonosis.GeonosisGenerator;
import com.pinnacle.pop.kessel.KesselGenerator;
import com.pinnacle.pop.naboo.NabooColumn;
import com.pinnacle.pop.naboo.NabooGenerator;
import com.pinnacle.pop.space.OrbitalTerrain.Columns;
import com.pinnacle.pop.story.StorySite;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.LayerConfiguration;

import java.util.function.Supplier;

/** Only deterministic, single-biome generators. Each worker owns its own mutable column. */
record PlanetColumns(int height, Supplier<Columns> factory) {
    static PlanetColumns of(ServerLevel level) {
        var dim = level.dimension().location();
        var generator = level.getChunkSource().getGenerator();
        if (!dim.getNamespace().equals("pinnacleofpower") || generator.getBiomeSource().possibleBiomes().size()!=1)
            return null;
        int height = level.getHeight();
        // A vanilla flat generator reports minY 0 even in our -64 orbits. With no terrain,
        // one full-height air run is correct regardless of that offset.
        if (dim.getPath().endsWith("_orbit") && generator.getClass()==FlatLevelSource.class
                && emptyOrbit((FlatLevelSource) generator))
            return new PlanetColumns(height, () -> (x,z) -> null);
        if (generator.getMinY()!=level.getMinBuildHeight() || generator.getGenDepth()!=height) return null;
        if (generator instanceof CapitalGenerator) return new PlanetColumns(height, () -> new CityColumn()::build);
        if (generator instanceof NabooGenerator) return new PlanetColumns(height, () -> new NabooColumn()::build);
        if (generator instanceof BespinGenerator) return new PlanetColumns(height, () -> {
            var city = new CloudCity();
            // Null is a known empty column. Avoid clearing and scanning 512 cells beyond the docks.
            return (x,z) -> CloudCity.inBounds(x,z) ? city.build(x,z) : null;
        });
        // The orbital height map skips buried strata. DH also sees cliffs from the side.
        if (generator instanceof GeonosisGenerator) return new PlanetColumns(height, () -> new GeonosisColumn()::build);
        if (generator instanceof KesselGenerator) return buffered(height, KesselGenerator::column);
        if (generator instanceof TrialGenerator trials) return buffered(height, trials::fill);
        if (generator instanceof ExileGenerator exile) return buffered(height, exile::column);
        if (generator instanceof StorySite site) return buffered(height, site::column);
        return null;
    }

    static boolean emptyOrbit(FlatLevelSource flat) {
        var settings = flat.settings();
        if (!settings.getBiome().is(Biomes.THE_VOID)
                || settings.structureOverrides().filter(s -> s.size()==0).isEmpty()
                || settings.getLayersInfo().stream().anyMatch(layer -> !layer.getBlockState().isAir())) return false;
        // Flat worlds implement non-solid layers as features. Reject decorations, lakes
        // and datapack additions while accepting the vanilla air fill.
        var generation = flat.getBiomeGenerationSettings(settings.getBiome());
        for (var step : generation.features()) {
            for (var placed : step) {
                var configured = placed.value().feature().value();
                if (configured.feature()!=Feature.FILL_LAYER
                        || !(configured.config() instanceof LayerConfiguration layer) || !layer.state.isAir()) return false;
            }
        }
        return true;
    }

    private interface Fill {
        BlockState[] build(BlockState[] buffer, int x, int z);
    }

    private static PlanetColumns buffered(int height, Fill fill) {
        return new PlanetColumns(height, () -> {
            var buffer = new BlockState[height];
            return (x,z) -> fill.build(buffer,x,z);
        });
    }

    // DH passes the minimum chunk corner even for negative section coordinates.
    static int sample(int chunk, int column, int detail) {
        return chunk * 16 + (column << detail) + ((1 << detail) / 2);
    }
}
