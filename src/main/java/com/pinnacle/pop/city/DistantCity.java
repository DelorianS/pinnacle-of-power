package com.pinnacle.pop.city;

import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.bespin.BespinGenerator;
import com.pinnacle.pop.bespin.CloudCity;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.naboo.NabooColumn;
import com.pinnacle.pop.naboo.NabooGenerator;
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

/** DH's noise-only surface approximation has no height signal here. Supply actual
 * architectural sections for the city alone, without generating Minecraft chunks. */
public final class DistantCity extends DhApiLevelLoadEvent {
    private static final Logger LOG = LoggerFactory.getLogger("pinnacleofpower");

    public static void connect() {
        if (DhApi.getApiMajorVersion() == 7) DhApi.events.bind(DhApiLevelLoadEvent.class,new DistantCity());
    }

    @Override public void onLevelLoad(DhApiEventParam<EventParam> event) {
        var wrapper = event.value.levelWrapper;
        if (!(wrapper.getWrappedMcObject() instanceof ServerLevel level)) return;
        var dim = level.dimension().location();
        var gen = level.getChunkSource().getGenerator();
        boolean coruscant = dim.equals(Coruscant.CITY) && gen instanceof CapitalGenerator;
        boolean naboo = dim.equals(Naboo.WORLD) && gen instanceof NabooGenerator;
        boolean bespin = dim.equals(Bespin.WORLD) && gen instanceof BespinGenerator;
        if (!coruscant && !naboo && !bespin) return;
        var result = DhApi.worldGenOverrides.registerWorldGeneratorOverride(wrapper, new Skyline(wrapper, level, naboo, bespin));
        String name = bespin ? "Bespin" : naboo ? "Naboo" : "Coruscant";
        if (result.success) LOG.info("{} skyline registered with Distant Horizons", name);
        else LOG.warn("Could not register {} skyline: {}", name, result.message);
    }

    private static final class Skyline implements IDhApiWorldGenerator {
        private final IDhApiLevelWrapper wrapper;
        private final IDhApiBiomeWrapper biome;
        private final boolean naboo, bespin;
        private final ConcurrentHashMap<BlockState, IDhApiBlockStateWrapper> palette = new ConcurrentHashMap<>();

        Skyline(IDhApiLevelWrapper wrapper, ServerLevel level, boolean naboo, boolean bespin) {
            this.wrapper = wrapper;
            this.naboo = naboo;
            this.bespin = bespin;
            var source = level.getChunkSource().getGenerator().getBiomeSource();
            biome = DhApi.Delayed.wrapperFactory.getBiomeWrapper(new Object[]{source.possibleBiomes().iterator().next()},wrapper);
        }

        @Override public EDhApiWorldGeneratorReturnType getReturnType() {
            return EDhApiWorldGeneratorReturnType.API_DATA_SOURCES;
        }

        @Override public CompletableFuture<Void> generateLod(int chunkX, int chunkZ, int lodX, int lodZ,
                byte detail, IDhApiFullDataSource data, EDhApiDistantGeneratorMode mode,
                ExecutorService executor, Consumer<IDhApiFullDataSource> done) {
            return CompletableFuture.runAsync(() -> {
                var cloudColumn = bespin ? new CloudCity() : null;
                var cityColumn = naboo || bespin ? null : new CityColumn();
                var nabooColumn = naboo ? new NabooColumn() : null;
                var runs = new ArrayList<DhApiTerrainDataPoint>(64);
                // Consecutive city columns share floors and window bands. Reuse immutable
                // data points by top height, bounded to one column per task and biome.
                var previous = naboo ? null : new DhApiTerrainDataPoint[bespin ? CloudCity.HEIGHT : CityColumn.DEPTH];
                var materials = naboo ? null : new BlockState[previous.length];
                int width = data.getWidthInDataColumns();
                for (int i = 0; i < width; i++) {
                    if (Thread.currentThread().isInterrupted()) return;
                    for (int j = 0; j < width; j++) {
                        int wx = chunkX*16 + (i << detail), wz = chunkZ*16 + (j << detail);
                        var states = bespin ? cloudColumn.build(wx, wz) : naboo ? nabooColumn.build(wx, wz) : cityColumn.build(wx, wz);
                        runs.clear();
                        // The API uses top-down, contiguous runs measured from the bottom of the world.
                        int sky = 15;
                        for (int top = states.length; top > 0;) {
                            BlockState state = states[top-1];
                            int base = top-1;
                            while (base > 0 && states[base-1] == state) base--;
                            int index = top-1;
                            var point = naboo ? null : previous[index];
                            if (point == null || materials[index] != state
                                    || point.bottomYBlockPos != base || point.skyLightLevel != sky) {
                                var material = palette.get(state);
                                if (material == null) material = palette.computeIfAbsent(state, this::material);
                                point = DhApiTerrainDataPoint.create((byte)0,state.getLightEmission(),sky,
                                        base,top,material,biome);
                                if (!naboo) {
                                    previous[index] = point;
                                    materials[index] = state;
                                }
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
