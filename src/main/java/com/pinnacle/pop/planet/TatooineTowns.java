package com.pinnacle.pop.planet;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Ad Astra surface destinations. No new dimensions, chunk tickets or post-load building passes. */
public final class TatooineTowns extends Feature<NoneFeatureConfiguration> {
    public static final ResourceLocation WORLD = ResourceLocation.fromNamespaceAndPath("swplanets", "tatooine");
    public static final ResourceLocation ORBIT = ResourceLocation.fromNamespaceAndPath("swplanets", "tatooine_orbit");
    public static final int EISLEY = -2040, ESPA = -1528, LATITUDE = 1032;
    public static final BlockPos APPROACH = new BlockPos(EISLEY, 0, LATITUDE + 60);
    private static final int EDGE = 72, BLEND = 32;

    public TatooineTowns() { super(NoneFeatureConfiguration.CODEC); }

    static boolean reserved(BlockPos pos, int margin) {
        return near(pos, EDGE + BLEND + margin);
    }

    private static boolean near(BlockPos pos, int radius) {
        return Math.abs(pos.getZ() - LATITUDE) <= radius
                && Math.min(Math.abs(pos.getX() - EISLEY), Math.abs(pos.getX() - ESPA)) <= radius;
    }

    public static boolean inTown(BlockPos pos) {
        return near(pos, EDGE);
    }

    public static boolean street(ServerLevel level, BlockPos floor) {
        var block = level.getBlockState(floor);
        return block.is(Blocks.SAND) || block.is(Blocks.SMOOTH_STONE)
                || ((block.is(PlanetMaterials.OCHRE) || block.is(Blocks.CUT_SANDSTONE))
                && level.getBlockState(floor.below()).is(Blocks.SANDSTONE));
    }

    public static String districtName(int x, int z) {
        int dz = z - LATITUDE;
        if (Math.abs(dz) <= EDGE) {
            if (Math.abs(x - EISLEY) <= EDGE)
                return Math.hypot(x - EISLEY, dz + 20) <= 25 ? "dock" : "eisley";
            if (Math.abs(x - ESPA) <= EDGE) return dz < -10 ? "circuit" : "espa";
        }
        return "dunes";
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c) {
        if (!reserved(c.origin(), 15) || !(c.level() instanceof WorldGenRegion region)
                || !region.getLevel().dimension().location().equals(WORLD)) return false;
        int town = c.origin().getX() < (EISLEY + ESPA) / 2 ? EISLEY : ESPA;
        var plan = town == EISLEY ? TownPlan.Eisley.PLAN : TownPlan.Espa.PLAN;
        var chunk = region.getCenter();
        // A single noise sample shared by every slice, independent of which chunks already exist.
        var source = region.getLevel().getChunkSource();
        int street = c.chunkGenerator().getBaseHeight(town, LATITUDE, Heightmap.Types.WORLD_SURFACE_WG,
                region.getLevel(), source.randomState()) - 1;
        street = Mth.clamp(street, region.getMinBuildHeight() + 12, region.getMaxBuildHeight() - 45);
        var pos = new BlockPos.MutableBlockPos();
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                int dx = x - town, dz = z - LATITUDE;
                double distance = Math.hypot(Math.max(0, Math.abs(dx) - 48), Math.max(0, Math.abs(dz) - 48)) - (EDGE - 48);
                if (distance >= BLEND) continue;
                int top = region.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                double t = Math.max(0, distance / BLEND);
                int ground = (int)Math.round(Mth.lerp(t*t*(3-2*t), street, top));
                if (distance > 0 && ground == top) continue;
                var column = distance <= 0 ? plan.column(dx, dz) : null;
                int floor = column == null ? 0 : column.bottom;
                int roof = column == null ? 0 : column.top;
                // Backfill hollows below the pit as well as grading over sand and rock spires.
                int start = Math.max(region.getMinBuildHeight(), Math.min(top + 1, ground + floor - 1));
                for (int y = start; y <= Math.max(top, ground + roof); y++) {
                    var state = y < ground ? Blocks.SANDSTONE.defaultBlockState()
                            : y == ground ? Blocks.SAND.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    if (column != null && y >= ground + floor && y <= ground + roof)
                        state = column.get(y - ground, state);
                    pos.set(x, y, z);
                    if (region.getBlockState(pos) != state) region.setBlock(pos, state, Block.UPDATE_CLIENTS);
                }
            }
        }
        return true;
    }
}
