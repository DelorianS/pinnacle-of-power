package com.pinnacle.pop.planet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.pinnacle.pop.planet.PlanetRegistry.*;

/**
 * Re-skins the surface of Tatooine, Hoth and Endor one chunk at a time, then scatters what the wind and the forest leave
 * lying on it. The worlds come from another mod with plain vanilla ground; this is what makes them read as places.
 *
 * <p>GROUND runs first, before any structure or landmark, and only swaps natural blocks for natural blocks, so heightmaps
 * and everything built later stay as they were. SCATTER runs late and only touches the open top of that ground.
 * Every choice comes from world-seeded noise or the chunk's own feature random, so a chunk always generates the same.
 */
public final class PlanetGround extends Feature<PlanetGround.Config> {
    public enum World { TATOOINE, HOTH, ENDOR }
    public enum Pass { GROUND, SCATTER }

    public record Config(World world, Pass pass) implements FeatureConfiguration {
        static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap(World::valueOf,World::name).fieldOf("world").forGetter(Config::world),
                Codec.STRING.xmap(Pass::valueOf,Pass::name).fieldOf("pass").forGetter(Config::pass)
        ).apply(i,Config::new));
    }

    private static final Map<World,TagKey<Biome>> BIOMES = Map.of(
            World.TATOOINE,biomes("tatooine"), World.HOTH,biomes("hoth"), World.ENDOR,biomes("endor"));
    private static final Map<Long,SimplexNoise> NOISE = new ConcurrentHashMap<>();
    /** Cut each cliff into layers whose order repeats every few blocks, as wind and time would. */
    private static final int[] SANDSTONE_STRATA = {0,0,1,1,2,1,0,3,1,2,2,0};
    private static final int[] GLACIAL_STRATA = {0,0,1,2,0,0,1,1,2,0};

    public PlanetGround() { super(Config.CODEC); }

    private static TagKey<Biome> biomes(String name) {
        return TagKey.create(Registries.BIOME,ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,name));
    }

    @Override public boolean place(FeaturePlaceContext<Config> c) {
        var job = new Job(c.level(),c.config().world(),c.random(),c.origin().getX() & ~15,c.origin().getZ() & ~15);
        switch (c.config().pass()) {
            case GROUND -> job.ground();
            case SCATTER -> job.scatter();
        }
        return job.changed;
    }

    private static final class Job {
        final WorldGenLevel level;
        final World world;
        final RandomSource random;
        final int x0, z0;
        final long seed;
        final boolean towns;
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        /** Surface heights round the chunk, three blocks beyond each edge: the first free block above the ground. */
        final int[] height = new int[22 * 22];
        boolean changed;

        Job(WorldGenLevel level, World world, RandomSource random, int x0, int z0) {
            this.level = level; this.world = world; this.random = random; this.x0 = x0; this.z0 = z0;
            seed = level.getSeed();
            towns = world == World.TATOOINE && level.getLevel().dimension().location().equals(TatooineTowns.WORLD);
        }

        // ------------------------------------------------------------------ shared

        double noise(int salt, double x, double z, double scale) {
            return NOISE.computeIfAbsent(seed * 31 + salt,s -> new SimplexNoise(new LegacyRandomSource(s)))
                    .getValue(x / scale,z / scale);
        }

        void heights(Heightmap.Types type) {
            for (int dx=-3; dx<19; dx++) for (int dz=-3; dz<19; dz++)
                height[(dx + 3) * 22 + dz + 3] = level.getHeight(type,x0 + dx,z0 + dz);
        }

        int h(int dx, int dz) { return height[(dx + 3) * 22 + dz + 3]; }

        /** Steepest step to a neighbouring column. */
        int slope(int dx, int dz) {
            int y = h(dx,dz);
            return Math.max(Math.max(Math.abs(y - h(dx + 1,dz)),Math.abs(y - h(dx - 1,dz))),
                    Math.max(Math.abs(y - h(dx,dz + 1)),Math.abs(y - h(dx,dz - 1))));
        }

        /** Height range over the 5 by 5 columns round this one. */
        int relief(int dx, int dz) {
            int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
            for (int i=-2; i<=2; i++) for (int j=-2; j<=2; j++) {
                int y = h(dx + i,dz + j);
                low = Math.min(low,y);
                high = Math.max(high,y);
            }
            return high - low;
        }

        /** Lowest neighbour: everything from there up to the top is a face someone can see. */
        int exposedFrom(int dx, int dz) {
            return Math.min(Math.min(h(dx + 1,dz),h(dx - 1,dz)),Math.min(h(dx,dz + 1),h(dx,dz - 1)));
        }

        boolean here(int x, int y, int z) {
            if (towns && TatooineTowns.reserved(pos.set(x,y,z),0)) return false;
            return level.getBiome(pos.set(x,y,z)).is(BIOMES.get(world));
        }

        BlockState get(int x, int y, int z) { return level.getBlockState(pos.set(x,y,z)); }

        void set(int x, int y, int z, BlockState state) {
            level.setBlock(pos.set(x,y,z),state,Block.UPDATE_CLIENTS);
            changed = true;
        }

        void set(int x, int y, int z, Block block) { set(x,y,z,block.defaultBlockState()); }

        /** Replace a run of one block going down from the top, so slopes show the new material on their sides too. */
        void sink(int x, int top, int z, Block from, Block to, int depth) {
            for (int y=top; y>top - depth && get(x,y,z).is(from); y--) set(x,y,z,to);
        }

        /** Wind ripples: long parallel crests across the wind, bent by a slower noise so they wander. */
        double ripple(int x, int z, double wavelength, int salt) {
            double wind = .6 + .5 * noise(salt,x,z,420);
            double across = x * Math.cos(wind) + z * Math.sin(wind);
            return Math.sin(2 * Math.PI * (across / wavelength + .6 * noise(salt + 1,x,z,28)));
        }

        /**
         * Layers piled in the lee of anything standing two or more blocks proud just upwind: deepest against it,
         * tapering over the next few columns downwind.
         */
        int lee(int dx, int dz, int salt, int... depths) {
            double wind = .6 + .5 * noise(salt,x0 + dx,z0 + dz,420);
            int ux = (int) Math.round(-Math.cos(wind)), uz = (int) Math.round(-Math.sin(wind));
            for (int d=1; d<=depths.length; d++)
                if (h(dx + ux * d,dz + uz * d) - h(dx,dz) >= 2) return depths[d - 1];
            return 0;
        }

        /** Layers that soften the foot of each one-block step, so terraced slopes read as ramps. */
        int skirt(int dx, int dz) {
            int y = h(dx,dz), steps = 0;
            for (var dir : Direction.Plane.HORIZONTAL) if (h(dx + dir.getStepX(),dz + dir.getStepZ()) == y + 1) steps++;
            return steps >= 2 ? 4 : steps == 1 ? 2 : 0;
        }

        // ------------------------------------------------------------------ ground

        void ground() {
            heights(Heightmap.Types.OCEAN_FLOOR_WG);
            for (int dx=0; dx<16; dx++) for (int dz=0; dz<16; dz++) {
                int x = x0 + dx, z = z0 + dz, top = h(dx,dz) - 1;
                if (top <= level.getMinBuildHeight() + 4 || !here(x,top,z)) continue;
                switch (world) {
                    case TATOOINE -> tatooine(dx,dz,x,top,z);
                    case HOTH -> hoth(dx,dz,x,top,z);
                    case ENDOR -> endor(dx,dz,x,top,z);
                }
            }
        }

        void tatooine(int dx, int dz, int x, int top, int z) {
            var surface = get(x,top,z);
            int relief = relief(dx,dz);
            if (surface.is(Blocks.SAND)) {
                // Wide flats between the dunes dry into cracked clay; the lowest and flattest of those bleach into salt.
                double pan = noise(1,x,z,70) + .18 * noise(2,x,z,9);
                if (relief == 0 && pan > .6) {
                    set(x,top,z,SALT_CRUST.get());
                    sink(x,top - 1,z,Blocks.SAND,HARDPAN.get(),2);
                } else if (relief <= 1 && pan > .28) {
                    sink(x,top,z,Blocks.SAND,HARDPAN.get(),3);
                } else sink(x,top,z,Blocks.SAND,DUNE_SAND.get(),9);
                return;
            }
            if (!rock(surface)) return;
            double outcrop = noise(3,x,z,24) + .25 * noise(4,x,z,7);
            int shift = (int) Math.round(3 * noise(5,x,z,48));
            if (outcrop > .45) set(x,top,z,RUST_ROCK.get());
            else if (outcrop < -.38 && relief <= 2) {
                // Pockets of blown sand on the rock shelves.
                set(x,top,z,DUNE_SAND.get());
                if (rock(get(x,top - 1,z))) set(x,top - 1,z,DUNE_SAND.get());
            } else if (relief >= 3) set(x,top,z,stratum(x,top + shift,z,SANDSTONE_STRATA,true));
            // Flat rock weathers in two tones rather than taking one stratum per contour.
            else if (noise(20,x,z,16) > 0) set(x,top,z,BANDED_SANDSTONE.get());
            for (int y=top - 1, low=Math.max(exposedFrom(dx,dz),top - 28); y>=low; y--)
                if (rock(get(x,y,z))) set(x,y,z,stratum(x,y + shift,z,SANDSTONE_STRATA,true));
        }

        void hoth(int dx, int dz, int x, int top, int z) {
            var surface = get(x,top,z);
            int slope = slope(dx,dz);
            // Most of the plain is snow the wind has packed hard; in the troughs of a slower wave the old glacier shows through.
            double drift = noise(6,x,z,60) + .22 * noise(7,x,z,11);
            if (surface.is(Blocks.ICE)) {
                Block skin = drift > -.32 ? WIND_PACKED_SNOW.get() : GLACIER_ICE.get();
                sink(x,top,z,Blocks.ICE,skin,6);
                if (skin == WIND_PACKED_SNOW.get()) sink(x,top - 1,z,Blocks.SNOW_BLOCK,skin,3);
            } else if (surface.is(Blocks.SNOW_BLOCK)) {
                if (drift > -.1) sink(x,top,z,Blocks.SNOW_BLOCK,WIND_PACKED_SNOW.get(),4);
            } else if (frozen(surface) && (slope >= 2 || noise(8,x,z,18) > .35)) {
                set(x,top,z,FROSTBITTEN_ROCK.get());
            }
            // Ice cliffs show their layers: rock, blue bands of old ice, compacted snow.
            int shift = (int) Math.round(2 * noise(9,x,z,40));
            for (int y=top - 1, low=Math.max(exposedFrom(dx,dz),top - 28); y>=low; y--) {
                var s = get(x,y,z);
                if (frozen(s) || s.is(Blocks.ICE) || s.is(Blocks.SNOW_BLOCK) || s.is(WIND_PACKED_SNOW.get()) || s.is(GLACIER_ICE.get()))
                    set(x,y,z,stratum(x,y + shift,z,GLACIAL_STRATA,false));
            }
        }

        void endor(int dx, int dz, int x, int top, int z) {
            var surface = get(x,top,z);
            if (!surface.is(Blocks.GRASS_BLOCK) && !surface.is(Blocks.PODZOL) && !surface.is(Blocks.DIRT)) return;
            // Needles carpet nearly everything; sunlit clearings keep their grass and damp hollows go to bare loam.
            double forest = noise(10,x,z,56) + .3 * noise(11,x,z,13);
            int basin = 0;
            for (int i=-1; i<=1; i+=2) basin += level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,x + 8 * i,z)
                    + level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,x,z + 8 * i);
            boolean hollow = top + 1 < basin / 4 - 2 && noise(12,x,z,10) > -.1;
            if (hollow) set(x,top,z,FOREST_LOAM.get());
            else if (forest > -.3) set(x,top,z,FOREST_FLOOR.get());
            if (slope(dx,dz) >= 2 || hollow) sink(x,top - 1,z,Blocks.DIRT,FOREST_LOAM.get(),3);
        }

        BlockState stratum(int x, int y, int z, int[] strata, boolean desert) {
            int layer = strata[Math.floorMod(y,strata.length)];
            if (desert) return switch (layer) {
                case 1 -> BANDED_SANDSTONE.get().defaultBlockState();
                case 2 -> RUST_ROCK.get().defaultBlockState();
                case 3 -> Blocks.SMOOTH_SANDSTONE.defaultBlockState();
                default -> Blocks.SANDSTONE.defaultBlockState();
            };
            return switch (layer) {
                case 1 -> GLACIER_ICE.get().defaultBlockState();
                case 2 -> WIND_PACKED_SNOW.get().defaultBlockState();
                default -> FROSTBITTEN_ROCK.get().defaultBlockState();
            };
        }

        // ------------------------------------------------------------------ scatter

        void scatter() {
            heights(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES);
            for (int dx=0; dx<16; dx++) for (int dz=0; dz<16; dz++) {
                int x = x0 + dx, z = z0 + dz, y = h(dx,dz);
                if (y <= level.getMinBuildHeight() + 4 || !here(x,y,z)) continue;
                switch (world) {
                    case TATOOINE -> dust(dx,dz,x,y,z);
                    case HOTH -> drifts(dx,dz,x,y,z);
                    case ENDOR -> litter(dx,dz,x,y,z);
                }
            }
        }

        void dust(int dx, int dz, int x, int y, int z) {
            if (towns && TatooineTowns.airfield(pos.set(x,y,z),0)) return;
            if (!get(x,y,z).isAir()) return;
            var below = get(x,y - 1,z);
            if (below.is(DUNE_SAND.get())) {
                int pile = Math.max(lee(dx,dz,13,4,2,1),skirt(dx,dz));
                if (pile > 0) { layers(x,y,z,SAND_DRIFT.get(),pile); return; }
                double r = ripple(x,z,7,13);
                if (relief(dx,dz) <= 1 && noise(15,x,z,90) > -.2 && r > .75) { layers(x,y,z,SAND_DRIFT.get(),r > .97 ? 2 : 1); return; }
                // Desert pavement: stretches where the wind has stripped the fines and left the stones.
                double stones = noise(16,x,z,40) > .45 ? .28 : .012;
                if (random.nextDouble() < stones) set(x,y,z,DESERT_PEBBLES.get());
            } else if (below.is(HARDPAN.get())) {
                if (random.nextDouble() < .05) set(x,y,z,DESERT_PEBBLES.get());
            } else if (below.is(RUST_ROCK.get()) || below.is(BANDED_SANDSTONE.get()) || rock(below)) {
                if (random.nextDouble() < .1) set(x,y,z,DESERT_PEBBLES.get());
                else if (slope(dx,dz) <= 2 && lee(dx,dz,13,3,1) > 0) layers(x,y,z,SAND_DRIFT.get(),lee(dx,dz,13,3,1));
            }
        }

        void drifts(int dx, int dz, int x, int y, int z) {
            var at = get(x,y,z);
            boolean dusting = at.is(Blocks.SNOW) && at.getValue(SnowLayerBlock.LAYERS) == 1;
            if (!at.isAir() && !dusting) return;
            var below = get(x,y - 1,z);
            boolean packed = below.is(WIND_PACKED_SNOW.get()), glacier = below.is(GLACIER_ICE.get());
            if (!packed && !glacier && !below.is(Blocks.SNOW_BLOCK) && !below.is(FROSTBITTEN_ROCK.get())) return;
            int pile = Math.max(lee(dx,dz,17,5,3,1),glacier ? 0 : skirt(dx,dz));
            if (pile > 0) { layers(x,y,z,Blocks.SNOW,pile); return; }
            // Sastrugi: low hard ridges the wind carves across the open plain.
            double r = ripple(x,z,5,17);
            if (!glacier && slope(dx,dz) == 0 && r > .7) { layers(x,y,z,Blocks.SNOW,r > .95 ? 2 : 1); return; }
            // Keep the snow's own texture showing between the ridges; the vanilla dusting would hide it.
            if (dusting && (packed || glacier)) set(x,y,z,Blocks.AIR);
            if (glacier && random.nextDouble() < .045) set(x,y,z,ICE_SHARDS.get());
            else if (below.is(FROSTBITTEN_ROCK.get()) && random.nextDouble() < .02) set(x,y,z,ICE_SHARDS.get());
        }

        void litter(int dx, int dz, int x, int y, int z) {
            // Columns with a trunk: walk down it to the ground, then dress the bark and buckle the soil round its foot.
            int ground = y - 1, logs = 0;
            while (logs < 64 && get(x,ground,z).is(BlockTags.LOGS)) { ground--; logs++; }
            if (logs >= 3 && !get(x,ground,z).canBeReplaced()) { trunk(x,ground,z,logs); return; }
            if (logs > 0) {
                // Under a branch: drop through the open air to the floor.
                while (ground > y - 48 && get(x,ground,z).canBeReplaced()) ground--;
                y = ground + 1;
            }
            var below = get(x,y - 1,z);
            // Tree decorators lay vanilla podzol under the pines; fold it into the same floor.
            if (below.is(Blocks.PODZOL)) { set(x,y - 1,z,FOREST_FLOOR.get()); below = get(x,y - 1,z); }
            if (!get(x,y,z).isAir()) return;
            if (below.is(FOREST_FLOOR.get()) || below.is(FOREST_LOAM.get())) {
                double fall = noise(18,x,z,11) + .4 * noise(19,x,z,40);
                if (random.nextDouble() < (fall > .15 ? .5 : .05)) set(x,y,z,LEAF_LITTER.get());
            }
        }

        void trunk(int x, int ground, int z, int logs) {
            // Bracket fungus grows in tiers on the shaded lower trunk.
            int reach = Math.min(logs,14);
            for (var dir : Direction.Plane.HORIZONTAL) {
                int bx = x + dir.getStepX(), bz = z + dir.getStepZ();
                for (int y=ground + 2; y<=ground + reach; y++) {
                    if (random.nextDouble() > .045) continue;
                    for (int tiers=1 + random.nextInt(3); tiers>0 && y<=ground + reach; tiers--, y++)
                        if (get(bx,y,bz).isAir() && get(x,y,z).is(BlockTags.LOGS))
                            set(bx,y,bz,BRACKET_FUNGUS.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,dir));
                }
            }
            // Only the giants heave their roots through the floor, from the outer columns of the trunk.
            int girth = 0;
            for (var dir : Direction.Plane.HORIZONTAL)
                if (get(x + dir.getStepX(),ground + 1,z + dir.getStepZ()).is(BlockTags.LOGS)) girth++;
            if (girth < 2 || girth == 4) return;
            for (int rx=-2; rx<=2; rx++) for (int rz=-2; rz<=2; rz++) {
                int d = Math.max(Math.abs(rx),Math.abs(rz));
                if (d == 0 || random.nextDouble() > (d == 1 ? .45 : .14)) continue;
                int gx = x + rx, gz = z + rz;
                for (int gy=ground + 2; gy>=ground - 3; gy--) {
                    var s = get(gx,gy,gz);
                    if (s.isAir() || s.canBeReplaced() || s.is(BlockTags.LOGS)) continue;
                    if (soil(s)) {
                        set(gx,gy,gz,ROOT_TANGLE.get());
                        // Buttress roots stand proud of the floor beside the trunk.
                        if (d == 1 && random.nextDouble() < .2 && get(gx,gy + 1,gz).canBeReplaced()) set(gx,gy + 1,gz,ROOT_TANGLE.get());
                    }
                    break;
                }
            }
        }

        void layers(int x, int y, int z, Block block, int count) {
            var state = block.defaultBlockState().setValue(SnowLayerBlock.LAYERS,Math.max(1,Math.min(8,count)));
            if (state.canSurvive(level,pos.set(x,y,z))) set(x,y,z,state);
        }

        // ------------------------------------------------------------------ materials

        static boolean rock(BlockState s) {
            return s.is(Blocks.SANDSTONE) || s.is(Blocks.SMOOTH_SANDSTONE) || s.is(Foreign.TATOOINE_STONE);
        }

        static boolean frozen(BlockState s) {
            return s.is(Foreign.PERMAFROST) || s.is(Foreign.GLACIO_STONE);
        }

        static boolean soil(BlockState s) {
            return s.is(BlockTags.DIRT) || s.is(FOREST_FLOOR.get()) || s.is(FOREST_LOAM.get());
        }
    }

    /** Ground blocks of the planet mods, resolved once they are registered; absent mods resolve to a block never generated. */
    private static final class Foreign {
        static final Block TATOOINE_STONE = of("swplanets","tatooine_stone");
        static final Block PERMAFROST = of("ad_astra","permafrost");
        static final Block GLACIO_STONE = of("ad_astra","glacio_stone");

        static Block of(String ns, String path) {
            var id = ResourceLocation.fromNamespaceAndPath(ns,path);
            return BuiltInRegistries.BLOCK.containsKey(id) ? BuiltInRegistries.BLOCK.get(id) : Blocks.STRUCTURE_VOID;
        }
    }
}
