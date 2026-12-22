package com.pinnacle.pop.planet;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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
        return near(pos, EDGE + BLEND + margin) || court(pos,margin) || campAt(pos, margin) != null;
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

    private static final int CAMP_RADIUS = 16;
    private static final BlockPos[] CAMPS = {
            new BlockPos(-1784, 0, 1032), new BlockPos(-2296, 0, 904), new BlockPos(-1400, 0, 744)
    };

    private static BlockPos campAt(BlockPos pos, int margin) {
        int reach = CAMP_RADIUS + BLEND + margin;
        for (var center : CAMPS)
            if (Math.abs(pos.getX()-center.getX()) <= reach && Math.abs(pos.getZ()-center.getZ()) <= reach)
                return center;
        return null;
    }

    /** Immutable templates. Each feature writes only the slice in its own chunk. */
    private static final class Plans {
        static final TownPlan.Column[][] COURT = read("desert_court", COURT_X_RADIUS, COURT_Z_RADIUS, CELLAR);
        static final TownPlan.Column[][] CAMP = read("tusken_camp", CAMP_RADIUS, CAMP_RADIUS, 1);

        static TownPlan.Column[][] read(String name, int rx, int rz, int cellar) {
            var plan = new TownPlan.Column[2*rx+1][2*rz+1];
            try (var stream = Plans.class.getResourceAsStream("/data/pinnacleofpower/structures/"+name+".nbt")) {
                if (stream == null) throw new IllegalStateException("Missing " + name);
                var root=net.minecraft.nbt.NbtIo.readCompressed(stream);
                var size=root.getList("size",3);
                if (size.getInt(0)!=plan.length || size.getInt(1)>42+cellar || size.getInt(2)!=plan[0].length)
                    throw new IllegalStateException("Unexpected "+name+" template bounds: "+size);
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
                    plan[x][z].set(pos.getInt(1)-cellar,palette[cell.getInt("state")]);
                }
                return plan;
            } catch (java.io.IOException ex) {
                throw new java.io.UncheckedIOException(ex);
            }
        }
    }

    /** The standalone Twin Suns flat layers end at Y=100. Reuse the town feature's roof plans. */
    public static BlockState[] skyline(BlockState[] out,int x,int z) {
        java.util.Arrays.fill(out,Blocks.AIR.defaultBlockState());
        int floor=100+64;
        out[floor]=Blocks.SAND.defaultBlockState();
        int dx=x-EISLEY,dz=z-LATITUDE;
        TownPlan.Column column=null;
        if(Math.abs(dx)<=COURT_X_RADIUS && Math.abs(z-COURT_Z)<=COURT_Z_RADIUS)
            column=Plans.COURT[dx+COURT_X_RADIUS][z-COURT_Z+COURT_Z_RADIUS];
        else if(Math.abs(dz)<=EDGE) {
            boolean eisley=x<(EISLEY+ESPA)/2;
            dx=x-(eisley?EISLEY:ESPA);
            if(Math.hypot(Math.max(0,Math.abs(dx)-48),Math.max(0,Math.abs(dz)-48))<=EDGE-48)
                column=(eisley?TownPlan.Eisley.PLAN:TownPlan.Espa.PLAN).column(dx,dz);
        }
        if(column==null) for(var camp:CAMPS) {
            int a=x-camp.getX(),b=z-camp.getZ();
            if(Math.abs(a)<=CAMP_RADIUS && Math.abs(b)<=CAMP_RADIUS)
                column=Plans.CAMP[a+CAMP_RADIUS][b+CAMP_RADIUS];
        }
        if(column!=null) {
            out[floor+column.bottom-1]=Blocks.SANDSTONE.defaultBlockState();
            for(int y=column.bottom;y<=column.top;y++)
                out[floor+y]=column.get(y,y<0 ? Blocks.SANDSTONE.defaultBlockState() : out[floor+y]);
        }
        return out;
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c) {
        if (!reserved(c.origin(), 15) || !(c.level() instanceof WorldGenRegion region)
                || !region.getLevel().dimension().location().equals(WORLD)) return false;
        var camp = campAt(c.origin(), 15);
        boolean palace=court(c.origin(),15);
        int town = camp != null ? camp.getX() : c.origin().getX() < (EISLEY + ESPA) / 2 ? EISLEY : ESPA;
        int centerZ = camp != null ? camp.getZ() : palace ? COURT_Z : LATITUDE;
        var plan = palace || camp != null ? null : town == EISLEY ? TownPlan.Eisley.PLAN : TownPlan.Espa.PLAN;
        var chunk = region.getCenter();
        // A single noise sample shared by every slice, independent of which chunks already exist.
        var source = region.getLevel().getChunkSource();
        int street = palace ? courtFloor(region.getLevel()) : c.chunkGenerator().getBaseHeight(town, centerZ, Heightmap.Types.WORLD_SURFACE_WG,
                region.getLevel(), source.randomState()) - 1;
        street = Mth.clamp(street, region.getMinBuildHeight() + 12, region.getMaxBuildHeight() - 45);
        var pos = new BlockPos.MutableBlockPos();
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                int dx = x - town, dz = z - centerZ;
                double distance = camp != null
                        ? Math.hypot(Math.max(0, Math.abs(dx)-CAMP_RADIUS), Math.max(0, Math.abs(dz)-CAMP_RADIUS))
                        : palace ? Math.hypot(Math.max(0,Math.abs(dx)-COURT_X_RADIUS),Math.max(0,Math.abs(dz)-COURT_Z_RADIUS))-5
                        : Math.hypot(Math.max(0, Math.abs(dx) - 48), Math.max(0, Math.abs(dz) - 48)) - (EDGE - 48);
                if (distance >= BLEND) continue;
                int top = region.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                double t = Math.max(0, distance / BLEND);
                int ground = (int)Math.round(Mth.lerp(t*t*(3-2*t), street, top));
                if (distance > 0 && ground == top) continue;
                TownPlan.Column column = null;
                if (distance <= 0) {
                    if (camp != null) column = Plans.CAMP[dx+CAMP_RADIUS][dz+CAMP_RADIUS];
                    else if (!palace) column = plan.column(dx, dz);
                    else if (Math.abs(dx)<=COURT_X_RADIUS && Math.abs(dz)<=COURT_Z_RADIUS)
                        column = Plans.COURT[dx+COURT_X_RADIUS][dz+COURT_Z_RADIUS];
                }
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
        if (camp != null && region.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL
                && region.getLevel().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)) {
            var home = camp.atY(street + 1);
            for (var offset : SENTRIES) {
                var at = home.offset(offset);
                if (!chunk.equals(new net.minecraft.world.level.ChunkPos(at))) continue;
                var raider = com.pinnacle.pop.registry.ModEntities.TUSKEN.get().create(region.getLevel());
                if (raider == null) continue;
                raider.moveTo(at.getX()+.5, at.getY(), at.getZ()+.5, 0, 0);
                raider.setPersistenceRequired();
                raider.guard(home);
                region.addFreshEntity(raider);
            }
        }
        return true;
    }

    private static final BlockPos[] SENTRIES = {
            new BlockPos(-2,0,8), new BlockPos(2,0,8), new BlockPos(-4,0,2),
            new BlockPos(4,0,2), new BlockPos(0,0,-2)
    };
}
