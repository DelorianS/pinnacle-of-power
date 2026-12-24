package com.pinnacle.pop.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.planet.ColumnPlan;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;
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

/** Bounded locations on the Starlight chart. Each sky has its own clock and biome. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID, bus=Mod.EventBusSubscriber.Bus.MOD)
public final class StorySite extends FlatLevelSource {
    public static final ResourceLocation TYTHON=id("tython"), MUSTAFAR=id("mustafar"),
            ECLIPSE=id("eclipse"), VAULT=id("starlight_vault");
    private static final int MIN=-64, HEIGHT=384, DECK=96, REACH=56;
    private static final Codec<StorySite> CODEC=RecordCodecBuilder.create(instance -> instance.group(
            FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(StorySite::settings),
            Codec.STRING.fieldOf("site").forGetter(g -> g.site)
    ).apply(instance, StorySite::new));
    private final String site;
    private final java.util.function.Supplier<ColumnPlan> plan;

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,name);
    }

    @SubscribeEvent public static void register(RegisterEvent e) {
        e.register(Registries.CHUNK_GENERATOR,id("story_site"),() -> CODEC);
    }

    private StorySite(FlatLevelGeneratorSettings settings,String site) {
        super(settings);
        if (!java.util.Set.of(TYTHON,MUSTAFAR,ECLIPSE,VAULT).contains(id(site)))
            throw new IllegalArgumentException("Unknown Starlight destination "+site);
        this.site=site;
        plan=com.google.common.base.Suppliers.memoize(() -> new ColumnPlan(site,REACH));
    }

    /** Shared with distant terrain workers. The caller owns the scratch array. */
    public BlockState[] column(BlockState[] out,int x,int z) {
        Arrays.fill(out,AIR.defaultBlockState());
        plan.get().apply(out,x,z,DECK-MIN);
        if ("eclipse".equals(site)) HangarLift.column(out,x,z);
        return out;
    }

    @Override protected Codec<? extends ChunkGenerator> codec() { return CODEC; }
    @Override public int getMinY() { return MIN; }
    @Override public int getGenDepth() { return HEIGHT; }
    @Override public int getSeaLevel() { return MIN; }
    @Override public int getSpawnHeight(LevelHeightAccessor level) { return DECK + 1; }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender,
            RandomState random, StructureManager structures, ChunkAccess chunk) {
        var pos=chunk.getPos();
        if (pos.getMaxBlockX() < -REACH || pos.getMinBlockX() > REACH
                || pos.getMaxBlockZ() < -REACH || pos.getMinBlockZ() > REACH)
            return CompletableFuture.completedFuture(chunk);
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
