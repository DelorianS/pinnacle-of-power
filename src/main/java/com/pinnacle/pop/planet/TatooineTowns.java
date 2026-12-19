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
    public static final int STRIP_Z = LATITUDE + 192, STRIP_BLEND = 18;
    public static final int COURT_Z = LATITUDE - 256;
    private static final int COURT_X_RADIUS = 34, COURT_Z_RADIUS = 29, CELLAR = 4;
    public static final BlockPos APPROACH = new BlockPos(EISLEY, 0, LATITUDE + 60);
    private static final int EDGE = 72, BLEND = 32;

    public TatooineTowns() { super(NoneFeatureConfiguration.CODEC); }

    static boolean reserved(BlockPos pos, int margin) {
        return near(pos, EDGE + BLEND + margin) || court(pos,margin);
    }

    private static boolean court(BlockPos pos,int margin) {
        return Math.abs(pos.getX()-EISLEY)<=COURT_X_RADIUS+5+BLEND+margin
                && Math.abs(pos.getZ()-COURT_Z)<=COURT_Z_RADIUS+5+BLEND+margin;
    }

    public static int courtFloor(ServerLevel level) {
        return groundAt(level,COURT_Z);
    }

    public static int stripFloor(ServerLevel level) {
        return groundAt(level,STRIP_Z);
    }

    static boolean airfield(BlockPos p,int margin) {
        return Math.abs(p.getX()-(EISLEY-8))<=66+STRIP_BLEND+margin
                && Math.abs(p.getZ()-STRIP_Z)<=81+STRIP_BLEND+margin;
    }

    public static int portFloor(ServerLevel level) {
        return groundAt(level,LATITUDE);
    }

    private static int groundAt(ServerLevel level,int z) {
        var source=level.getChunkSource();
        return Mth.clamp(source.getGenerator().getBaseHeight(EISLEY,z,Heightmap.Types.WORLD_SURFACE_WG,
                level,source.randomState())-1,level.getMinBuildHeight()+12,level.getMaxBuildHeight()-45);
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

    /** The validated template is immutable. Each feature writes only the slice in its own chunk. */
    static final class Court {
        private static final TownPlan.Column[][] PLAN=read();

        static TownPlan.Column column(int x,int z) {
            return Math.abs(x)>COURT_X_RADIUS || Math.abs(z)>COURT_Z_RADIUS ? null
                    : PLAN[x+COURT_X_RADIUS][z+COURT_Z_RADIUS];
        }

        private static TownPlan.Column[][] read() {
            var plan=new TownPlan.Column[2*COURT_X_RADIUS+1][2*COURT_Z_RADIUS+1];
            try (var stream=Court.class.getResourceAsStream("/data/pinnacleofpower/structures/desert_court.nbt")) {
                if (stream==null) throw new IllegalStateException("Missing desert court");
                var root=net.minecraft.nbt.NbtIo.readCompressed(stream);
                var size=root.getList("size",3);
                if (size.getInt(0)!=plan.length || size.getInt(1)>42+CELLAR || size.getInt(2)!=plan[0].length)
                    throw new IllegalStateException("Unexpected palace template bounds: "+size);
                var entries=root.getList("palette",10);
                var palette=new net.minecraft.world.level.block.state.BlockState[entries.size()];
                for (int i=0;i<entries.size();i++) {
                    palette[i]=net.minecraft.nbt.NbtUtils.readBlockState(
                            net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(),entries.getCompound(i));
                }
                var blocks=root.getList("blocks",10);
                for (int i=0;i<blocks.size();i++) {
                    var cell=blocks.getCompound(i);
                    var pos=cell.getList("pos",3);
                    int x=pos.getInt(0), z=pos.getInt(2);
                    if (plan[x][z]==null) plan[x][z]=new TownPlan.Column();
                    plan[x][z].set(pos.getInt(1)-CELLAR,palette[cell.getInt("state")]);
                }
                return plan;
            } catch (java.io.IOException ex) {
                throw new java.io.UncheckedIOException(ex);
            }
        }
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c) {
        if (!reserved(c.origin(), 15) || !(c.level() instanceof WorldGenRegion region)
                || !region.getLevel().dimension().location().equals(WORLD)) return false;
        boolean palace=court(c.origin(),15);
        int town = c.origin().getX() < (EISLEY + ESPA) / 2 ? EISLEY : ESPA;
        var plan = palace ? null : town == EISLEY ? TownPlan.Eisley.PLAN : TownPlan.Espa.PLAN;
        var chunk = region.getCenter();
        // A single noise sample shared by every slice, independent of which chunks already exist.
        var source = region.getLevel().getChunkSource();
        int street = palace ? courtFloor(region.getLevel()) : c.chunkGenerator().getBaseHeight(town, LATITUDE, Heightmap.Types.WORLD_SURFACE_WG,
                region.getLevel(), source.randomState()) - 1;
        street = Mth.clamp(street, region.getMinBuildHeight() + 12, region.getMaxBuildHeight() - 45);
        var pos = new BlockPos.MutableBlockPos();
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                int dx = x - town, dz = z - (palace ? COURT_Z : LATITUDE);
                double distance = palace ? Math.hypot(Math.max(0,Math.abs(dx)-COURT_X_RADIUS),Math.max(0,Math.abs(dz)-COURT_Z_RADIUS))-5
                        : Math.hypot(Math.max(0, Math.abs(dx) - 48), Math.max(0, Math.abs(dz) - 48)) - (EDGE - 48);
                if (distance >= BLEND) continue;
                int top = region.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                double t = Math.max(0, distance / BLEND);
                int ground = (int)Math.round(Mth.lerp(t*t*(3-2*t), street, top));
                if (distance > 0 && ground == top) continue;
                var column = distance > 0 ? null : palace ? Court.column(dx,dz) : plan.column(dx, dz);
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
