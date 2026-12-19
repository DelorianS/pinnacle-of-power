package com.pinnacle.pop.planet;

import com.mojang.serialization.Codec;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.planet.Shapes.Kind;
import com.pinnacle.pop.planet.Shapes.Part;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

import java.util.Random;

/**
 * Places one {@link Shapes} landmark while a chunk is being generated. Nothing here runs on chunks that already exist:
 * features fire once, at generation, and Minecraft discards writes that spill into finished neighbours.
 */
public final class PlanetLandmark extends Feature<PlanetLandmark.Config> {
    public record Config(Kind kind) implements FeatureConfiguration {
        static final Codec<Config> CODEC = Codec.STRING.xmap(Kind::valueOf,Kind::name).fieldOf("kind")
                .xmap(Config::new,Config::kind).codec();
    }

    private static final ResourceLocation FOREST = ResourceLocation.fromNamespaceAndPath("swplanets","endor_trees");

    public PlanetLandmark() { super(Config.CODEC); }

    @Override public boolean place(FeaturePlaceContext<Config> c) {
        var level = c.level();
        var kind = c.config().kind();
        var at = c.origin();
        int base = ground(level,at.getX(),at.getZ());
        if (base < level.getMinBuildHeight()+24 || base > level.getMaxBuildHeight()-32) return false;
        // Draw once from the world random whatever happens next, so a rejected site cannot shift its neighbours.
        long seed = c.random().nextLong();
        if (level.getLevel().dimension().location().equals(TatooineTowns.WORLD)
                && (TatooineTowns.reserved(at, kind.radius) || TatooineTowns.airfield(at,kind.radius))) return false;
        if (!fits(level,kind,at.getX(),base,at.getZ())) return false;

        // Shapes overlap their own strokes. Collect first so each block is written once.
        var plan = new Long2ObjectLinkedOpenHashMap<Part>();
        Shapes.build(kind,new Shapes.Canvas() {
            @Override public int ground(int x, int z) {
                return PlanetLandmark.ground(level,at.getX()+x,at.getZ()+z)-base;
            }
            @Override public void set(int x, int y, int z, Part part) {
                plan.put(BlockPos.asLong(at.getX()+x,base+y,at.getZ()+z),part);
            }
        },new Random(seed));

        var pos = new BlockPos.MutableBlockPos();
        // Plants, carpets and lanterns go in last, once whatever they stand on exists.
        for (int pass=0; pass<2; pass++) for (var entry : plan.long2ObjectEntrySet()) {
            if (resting(entry.getValue()) != (pass == 1)) continue;
            pos.set(entry.getLongKey());
            if (level.isOutsideBuildHeight(pos) || !yields(level.getBlockState(pos))) continue;
            var state = state(entry.getValue());
            if (pass == 1 && !state.canSurvive(level,pos)) continue;
            level.setBlock(pos,state,Block.UPDATE_CLIENTS);
            if (entry.getValue() == Part.LOOT)
                RandomizableContainerBlockEntity.setLootTable(level,c.random(),pos,loot(kind));
            // Grass under solid blocks turns to dirt, as it would have by the time anyone arrives.
            else if (state.canOcclude() && level.getBlockState(pos.move(Direction.DOWN)).is(Blocks.GRASS_BLOCK))
                level.setBlock(pos,Blocks.DIRT.defaultBlockState(),Block.UPDATE_CLIENTS);
        }
        return true;
    }

    /** First free block above the natural terrain, ignoring trees and buildings added since. */
    private static int ground(WorldGenLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,x,z);
        var pos = new BlockPos.MutableBlockPos(x,y,z);
        for (int i=0; i<6 && level.getBlockState(pos).is(Blocks.POWDER_SNOW); i++) pos.move(Direction.UP);
        // Carvers may have opened the surface after the heightmap was taken.
        for (int i=0; i<24 && level.getBlockState(pos.below()).isAir(); i++) pos.move(Direction.DOWN);
        return pos.getY();
    }

    private static boolean fits(WorldGenLevel level, Kind kind, int x, int base, int z) {
        int r = kind.radius, low = base, high = base, blocked = 0, total = 0;
        for (int dx=-r; dx<=r; dx+=Math.max(2,r/3)) for (int dz=-r; dz<=r; dz+=Math.max(2,r/3)) {
            if (dx*dx+dz*dz > r*r*1.3) continue;
            int y = ground(level,x+dx,z+dz);
            low = Math.min(low,y);
            high = Math.max(high,y);
            var above = level.getBlockState(new BlockPos(x+dx,y+1,z+dz));
            if (!above.getFluidState().isEmpty() || !level.getFluidState(new BlockPos(x+dx,y,z+dz)).isEmpty()) return false;
            total++;
            if (!above.isAir() && !above.canBeReplaced() && !(above.getBlock() instanceof LeavesBlock)) blocked++;
        }
        // Forest landmarks may share ground with a trunk or two. Elsewhere any obstacle is a building or another landmark.
        boolean forest = switch (kind) {
            case FALLEN_GIANT, HOLLOW_STUMP, STONE_CIRCLE, FUNGUS_GROVE, MOSS_BOULDERS -> true;
            default -> false;
        };
        return high-low <= kind.unevenness && blocked <= (forest ? total/6 : 0) && !settled(level,x,z,r);
    }

    /** Stay clear of every generated structure except the expansion's own scattered trees. */
    private static boolean settled(WorldGenLevel level, int x, int z, int r) {
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (int cx=x-r>>4; cx<=x+r>>4; cx++) for (int cz=z-r>>4; cz<=z+r>>4; cz++)
            for (var entry : level.getChunk(cx,cz).getAllReferences().entrySet())
                if (!entry.getValue().isEmpty() && !FOREST.equals(structures.getKey(entry.getKey()))) return true;
        return false;
    }

    private static boolean yields(BlockState s) {
        return s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty() || s.getBlock() instanceof LeavesBlock
                || s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.SNOW) || s.is(BlockTags.ICE)
                || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.SANDSTONE) || s.is(Blocks.GRAVEL)
                || s.is(BlockTags.FLOWERS) || s.is(PlanetRegistry.TERRAIN);
    }

    private static boolean resting(Part part) {
        return switch (part) {
            case RIME, LANTERN_FERN, SUNSPINE, MOSS_CARPET, LANTERN -> true;
            default -> false;
        };
    }

    private static ResourceLocation loot(Kind kind) {
        return ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"chests/" + switch (kind) {
            case WIND_TOWER, ORE_BARGE -> "tatooine";
            case RELAY_POST -> "hoth";
            default -> "endor";
        });
    }

    private static BlockState pillar(Block block, Direction.Axis axis) {
        return block.defaultBlockState().setValue(RotatedPillarBlock.AXIS,axis);
    }

    private static BlockState own(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,id)).defaultBlockState();
    }

    private static BlockState state(Part part) {
        return switch (part) {
            case AIR -> Blocks.AIR.defaultBlockState();
            case ROCK -> {
                // The expansion's own stone, so arches match the spires around them.
                var id = ResourceLocation.fromNamespaceAndPath("swplanets","tatooine_stone");
                yield (BuiltInRegistries.BLOCK.containsKey(id) ? BuiltInRegistries.BLOCK.get(id) : Blocks.SMOOTH_SANDSTONE).defaultBlockState();
            }
            case ROCK_BAND -> PlanetMaterials.OCHRE.defaultBlockState();
            case SAND -> Blocks.SANDSTONE.defaultBlockState();
            case BONE_X -> pillar(Blocks.BONE_BLOCK,Direction.Axis.X);
            case BONE_Y -> pillar(Blocks.BONE_BLOCK,Direction.Axis.Y);
            case BONE_Z -> pillar(Blocks.BONE_BLOCK,Direction.Axis.Z);
            case MUD -> Blocks.MUD_BRICKS.defaultBlockState();
            case MUD_TRIM -> Blocks.PACKED_MUD.defaultBlockState();
            case BEAM_X -> pillar(Blocks.STRIPPED_SPRUCE_LOG,Direction.Axis.X);
            case BEAM_Z -> pillar(Blocks.STRIPPED_SPRUCE_LOG,Direction.Axis.Z);
            case POST -> pillar(Blocks.STRIPPED_SPRUCE_LOG,Direction.Axis.Y);
            case AWNING -> Blocks.ORANGE_WOOL.defaultBlockState();
            case AWNING_STRIPE -> Blocks.WHITE_WOOL.defaultBlockState();
            case WATER -> Blocks.WATER.defaultBlockState();
            case LANTERN -> Blocks.LANTERN.defaultBlockState();
            case LOOT -> Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING,Direction.UP);
            case HULL -> own("titanium_panel");
            case HULL_DARK -> own("dark_panel");
            case RUST -> Blocks.WAXED_EXPOSED_CUT_COPPER.defaultBlockState();
            case GRATE -> Blocks.POLISHED_DEEPSLATE_WALL.defaultBlockState();
            case ORE -> Blocks.COPPER_ORE.defaultBlockState();
            case SUNSPINE -> PlanetRegistry.SUNSPINE.get().defaultBlockState();
            case ICE -> Blocks.PACKED_ICE.defaultBlockState();
            case DEEP_ICE -> Blocks.BLUE_ICE.defaultBlockState();
            case SNOW -> PlanetMaterials.SNOW.defaultBlockState();
            case GLIMMER -> Blocks.SEA_LANTERN.defaultBlockState();
            case PANE -> own("ice_windows");
            case BEACON -> own("orange_sign");
            case RIME -> PlanetRegistry.RIME_BLOOM.get().defaultBlockState();
            case BOARDS -> Blocks.SPRUCE_PLANKS.defaultBlockState();
            case CANOPY -> Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
            case THATCH -> Blocks.HAY_BLOCK.defaultBlockState();
            case RAIL -> Blocks.SPRUCE_FENCE.defaultBlockState();
            case BASALT -> Blocks.BASALT.defaultBlockState();
            case BLACKSTONE -> Blocks.BLACKSTONE.defaultBlockState();
            case MAGMA -> Blocks.MAGMA_BLOCK.defaultBlockState();
            case CORE -> Blocks.SHROOMLIGHT.defaultBlockState();
            case CRUST -> Blocks.SMOOTH_BASALT.defaultBlockState();
            case LOG_X -> pillar(PlanetMaterials.REDWOOD,Direction.Axis.X);
            case LOG_Y -> pillar(PlanetMaterials.REDWOOD,Direction.Axis.Y);
            case LOG_Z -> pillar(PlanetMaterials.REDWOOD,Direction.Axis.Z);
            case WOOD -> Blocks.SPRUCE_WOOD.defaultBlockState();
            case MOSS -> Blocks.MOSS_BLOCK.defaultBlockState();
            case MOSS_CARPET -> Blocks.MOSS_CARPET.defaultBlockState();
            case STONE -> Blocks.ANDESITE.defaultBlockState();
            case MOSSY -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            case STEM -> Blocks.MUSHROOM_STEM.defaultBlockState();
            case CAP -> Blocks.BROWN_MUSHROOM_BLOCK.defaultBlockState();
            case CAP_GLOW -> Blocks.SHROOMLIGHT.defaultBlockState();
            case LANTERN_FERN -> PlanetRegistry.LANTERN_FERN.get().defaultBlockState();
        };
    }
}
