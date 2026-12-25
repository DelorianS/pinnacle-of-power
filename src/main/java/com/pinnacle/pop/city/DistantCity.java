package com.pinnacle.pop.city;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiDistantGeneratorMode;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGenerationStep;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGeneratorReturnType;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBiomeWrapper;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBlockStateWrapper;
import com.seibel.distanthorizons.api.interfaces.override.worldGenerator.IDhApiWorldGenerator;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiLevelLoadEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiEventParam;
import com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint;
import com.seibel.distanthorizons.api.objects.data.IDhApiFullDataSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

/** Native DH terrain for the mod's procedural worlds. Never requests live chunks. */
public final class DistantCity extends DhApiLevelLoadEvent {
    private static final Logger LOG = LoggerFactory.getLogger("pinnacleofpower");

    public static void connect() {
        if (DhApi.getApiMajorVersion() == 7) DhApi.events.bind(DhApiLevelLoadEvent.class,new DistantCity());
    }

    @Override public void onLevelLoad(DhApiEventParam<EventParam> event) {
        var wrapper = event.value.levelWrapper;
        if (!(wrapper.getWrappedMcObject() instanceof ServerLevel level)) return;
        var dim = level.dimension().location();
        var columns = PlanetColumns.of(level);
        if (columns == null) return;
        var result = DhApi.worldGenOverrides.registerWorldGeneratorOverride(wrapper, new Skyline(wrapper, level, columns));
        if (result.success) LOG.info("Distant Horizons terrain registered for {}", dim);
        else LOG.warn("Could not register distant terrain for {}: {}", dim, result.message);
    }

    private static final class Skyline implements IDhApiWorldGenerator {
        private final IDhApiLevelWrapper wrapper;
        private final IDhApiBiomeWrapper biome;
        private final PlanetColumns columns;
        private final ConcurrentHashMap<BlockState, IDhApiBlockStateWrapper> palette = new ConcurrentHashMap<>();

        Skyline(IDhApiLevelWrapper wrapper, ServerLevel level, PlanetColumns columns) {
            this.wrapper = wrapper;
            this.columns = columns;
            var source = level.getChunkSource().getGenerator().getBiomeSource();
            biome = DhApi.Delayed.wrapperFactory.getBiomeWrapper(new Object[]{source.possibleBiomes().iterator().next()},wrapper);
        }

        @Override public EDhApiWorldGeneratorReturnType getReturnType() {
            return EDhApiWorldGeneratorReturnType.API_DATA_SOURCES;
        }

        // Let DH request 2x2 and 4x4 cells in its outer rings. Near sections stay at block detail.
        @Override public byte getLargestDataDetailLevel() { return 2; }

        @Override public CompletableFuture<Void> generateLod(int chunkX, int chunkZ, int lodX, int lodZ,
                byte detail, IDhApiFullDataSource data, EDhApiDistantGeneratorMode mode,
                ExecutorService executor, Consumer<IDhApiFullDataSource> done) {
            return CompletableFuture.runAsync(() -> {
                var sampler = columns.factory().get();
                var runs = new ArrayList<DhApiTerrainDataPoint>(64);
                var previous = new DhApiTerrainDataPoint[columns.height()];
                var materials = new BlockState[columns.height()];
                // Detail sets horizontal spacing only. DH validates all vertical runs as block-sized.
                var empty = DhApiTerrainDataPoint.create((byte)0,0,15,0,columns.height(),
                        DhApi.Delayed.wrapperFactory.getAirBlockStateWrapper(),biome);
                int width = data.getWidthInDataColumns();
                for (int i = 0; i < width; i++) {
                    if (Thread.currentThread().isInterrupted())
                        throw new java.util.concurrent.CancellationException("Interrupted DH terrain generation");
                    int wx = PlanetColumns.sample(chunkX,i,detail);
                    for (int j = 0; j < width; j++) {
                        int wz = PlanetColumns.sample(chunkZ,j,detail);
                        var states = sampler.at(wx,wz);
                        runs.clear();
                        if (states == null) {
                            runs.add(empty);
                            data.setApiDataPointColumn(i,j,EDhApiWorldGenerationStep.FEATURES,runs);
                            continue;
                        }
                        // The API uses top-down, contiguous runs measured from the bottom of the world.
                        int sky = 15;
                        for (int top = states.length; top > 0;) {
                            BlockState state = states[top-1];
                            int base = top-1;
                            while (base > 0 && states[base-1] == state) base--;
                            int index = top-1;
                            var point = previous[index];
                            if (point == null || materials[index] != state
                                    || point.bottomYBlockPos != base || point.skyLightLevel != sky) {
                                var material = palette.get(state);
                                if (material == null) material = palette.computeIfAbsent(state, this::material);
                                point = DhApiTerrainDataPoint.create((byte)0,state.getLightEmission(),sky,
                                        base,top,material,biome);
                                previous[index] = point;
                                materials[index] = state;
                            }
                            runs.add(point);
                            if (!state.isAir()) sky = 9;
                            top = base;
                        }
                        data.setApiDataPointColumn(i,j,EDhApiWorldGenerationStep.FEATURES,runs);
                    }
                }
                done.accept(data);
            },executor);
        }

        private IDhApiBlockStateWrapper material(BlockState state) {
            return state.isAir() ? DhApi.Delayed.wrapperFactory.getAirBlockStateWrapper()
                    : DhApi.Delayed.wrapperFactory.getBlockStateWrapper(new Object[]{state},wrapper);
        }

        @Override public void preGeneratorTaskStart() {}
        @Override public void close() { palette.clear(); }
    }
}
