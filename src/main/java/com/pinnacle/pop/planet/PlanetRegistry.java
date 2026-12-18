package com.pinnacle.pop.planet;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SandBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Native plants and ground for each world, and the features that lay them down and build landmarks. */
public final class PlanetRegistry {
    private static final String ID = PinnacleOfPower.MODID;
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK,ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM,ID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE,ID);

    /** Ground from other mods that landmarks may cut into and plants may root in. */
    public static final TagKey<Block> TERRAIN = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ID,"planet_terrain"));

    public static final RegistryObject<Block> SUNSPINE = plant("sunspine",MapColor.COLOR_ORANGE,SoundType.AZALEA,0,11);
    public static final RegistryObject<Block> RIME_BLOOM = plant("rime_bloom",MapColor.ICE,SoundType.AMETHYST_CLUSTER,6,11);
    public static final RegistryObject<Block> LANTERN_FERN = plant("lantern_fern",MapColor.PLANT,SoundType.GRASS,8,13);

    public static final RegistryObject<Block> SUNBAKED=finish("sunbaked_plaster",false,0);
    public static final RegistryObject<Block> SALTWORN=finish("saltworn_plaster",false,0);
    public static final RegistryObject<Block> SMOKED=finish("smoked_plaster",false,0);
    public static final RegistryObject<Block> COURT_IRON=finish("court_iron",true,0);
    public static final RegistryObject<Block> FLUTED=finish("fluted_bronze",true,0);
    public static final RegistryObject<Block> MEDALLION=finish("bronze_medallion",true,0);
    public static final RegistryObject<Block> GRILLE=finish("pit_grille",true,0);
    public static final RegistryObject<Block> COURT_LAMP=finish("court_lamp",true,12);
    public static final RegistryObject<Block> WATCH_LIGHT=finish("watch_light",true,10);

    private static RegistryObject<Block> finish(String name,boolean metal,int light) {
        var block=BLOCKS.register(name,()->{
            var properties=BlockBehaviour.Properties.of().mapColor(metal ? MapColor.COLOR_BROWN : MapColor.TERRACOTTA_ORANGE)
                    .strength(metal ? 3f : 1.75f,6f).sound(metal ? SoundType.COPPER : SoundType.STONE)
                    .requiresCorrectToolForDrops().lightLevel(state->light);
            if (light>0 || name.equals("pit_grille") || name.equals("fluted_bronze") || name.equals("bronze_medallion")) properties.noOcclusion();
            return new Block(properties);
        });
        ITEMS.register(name,()->new BlockItem(block.get(),new Item.Properties()));
        return block;
    }

    public static final RegistryObject<Block> ICE_SHARDS = plant("ice_shards",MapColor.ICE,SoundType.GLASS,0,12);

    // Tatooine: wind-rippled dunes, cracked flats and salt pans, and the banded rock the wind cuts into.
    public static final RegistryObject<Block> DUNE_SAND = block("dune_sand",() -> new SandBlock(0xD8B27A,
            BlockBehaviour.Properties.copy(Blocks.SAND).mapColor(MapColor.SAND)));
    public static final RegistryObject<Block> HARDPAN = block("hardpan",() -> new Block(BlockBehaviour.Properties.of()
            .mapColor(MapColor.DIRT).strength(.8F).sound(SoundType.PACKED_MUD)));
    public static final RegistryObject<Block> SALT_CRUST = block("salt_crust",() -> new Block(BlockBehaviour.Properties.of()
            .mapColor(MapColor.QUARTZ).strength(.6F).sound(SoundType.CALCITE)));
    public static final RegistryObject<Block> BANDED_SANDSTONE = block("banded_sandstone",() -> new Block(
            BlockBehaviour.Properties.copy(Blocks.SANDSTONE).mapColor(MapColor.COLOR_ORANGE)));
    public static final RegistryObject<Block> RUST_ROCK = block("rust_rock",() -> new Block(BlockBehaviour.Properties.of()
            .mapColor(MapColor.TERRACOTTA_RED).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
            .strength(1.25F,4.2F).sound(SoundType.DRIPSTONE_BLOCK)));
    public static final RegistryObject<Block> SAND_DRIFT = block("sand_drift",() -> new SnowLayerBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.SAND).replaceable().forceSolidOff().strength(.1F).sound(SoundType.SAND)
            .isViewBlocking((s,l,p) -> s.getValue(SnowLayerBlock.LAYERS) >= 8).pushReaction(PushReaction.DESTROY)));
    public static final RegistryObject<Block> DESERT_PEBBLES = block("desert_pebbles",() -> new Cover(cover(MapColor.SAND,SoundType.GRAVEL)));

    // Hoth: snow the wind has packed hard, old glacier ice and shattered rock.
    public static final RegistryObject<Block> WIND_PACKED_SNOW = block("wind_packed_snow",() -> new Block(BlockBehaviour.Properties.of()
            .mapColor(MapColor.SNOW).strength(.4F).sound(SoundType.SNOW)));
    public static final RegistryObject<Block> GLACIER_ICE = block("glacier_ice",() -> new Block(BlockBehaviour.Properties.of()
            .mapColor(MapColor.ICE).friction(.98F).strength(.6F).sound(SoundType.GLASS)));
    public static final RegistryObject<Block> FROSTBITTEN_ROCK = block("frostbitten_rock",() -> new Block(BlockBehaviour.Properties.of()
            .mapColor(MapColor.DEEPSLATE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
            .strength(2F,6F).sound(SoundType.TUFF)));

    // Endor: needle litter over dark loam, roots that buckle the ground round the giants, and shelf fungus on the bark.
    public static final RegistryObject<Block> FOREST_FLOOR = block("forest_floor",() -> new Block(BlockBehaviour.Properties.of()
            .mapColor(MapColor.PODZOL).strength(.5F).sound(SoundType.ROOTED_DIRT)));
    public static final RegistryObject<Block> FOREST_LOAM = block("forest_loam",() -> new Block(BlockBehaviour.Properties.of()
            .mapColor(MapColor.DIRT).strength(.5F).sound(SoundType.MUD)));
    public static final RegistryObject<Block> ROOT_TANGLE = block("root_tangle",() -> new Block(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BROWN).strength(.9F).sound(SoundType.MANGROVE_ROOTS)));
    public static final RegistryObject<Block> LEAF_LITTER = block("leaf_litter",() -> new Cover(cover(MapColor.COLOR_ORANGE,SoundType.AZALEA_LEAVES)));
    public static final RegistryObject<Block> BRACKET_FUNGUS = block("bracket_fungus",() -> new Bracket(BlockBehaviour.Properties.of()
            .mapColor(MapColor.TERRACOTTA_WHITE).noCollission().instabreak().sound(SoundType.FUNGUS).noOcclusion()
            .pushReaction(PushReaction.DESTROY)));

    private static <B extends Block> RegistryObject<B> block(String name, java.util.function.Supplier<B> make) {
        RegistryObject<B> block = BLOCKS.register(name,make);
        ITEMS.register(name,() -> new BlockItem(block.get(),new Item.Properties()));
        return block;
    }

    private static BlockBehaviour.Properties cover(MapColor color, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(color).replaceable().noCollission().instabreak().sound(sound)
                .noOcclusion().pushReaction(PushReaction.DESTROY);
    }

    /** A flat scatter lying on any solid top: pebbles, fallen leaves. */
    private static final class Cover extends Block {
        private static final VoxelShape SHAPE = box(0,0,0,16,1,16);
        Cover(Properties properties) { super(properties); }

        @Override public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

        @Override public boolean canSurvive(BlockState s, LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP);
        }

        @Override public BlockState updateShape(BlockState s, Direction from, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
            return from == Direction.DOWN && !canSurvive(s,level,pos) ? Blocks.AIR.defaultBlockState() : s;
        }
    }

    /** Shelves of fungus on the side of a trunk. FACING points away from the bark. */
    public static final class Bracket extends HorizontalDirectionalBlock {
        private static final java.util.Map<Direction,VoxelShape> SHAPES = java.util.Map.of(
                Direction.NORTH,box(1,4,9,15,14,16), Direction.SOUTH,box(1,4,0,15,14,7),
                Direction.WEST,box(9,4,1,16,14,15), Direction.EAST,box(0,4,1,7,14,15));

        Bracket(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(FACING); }

        @Override public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPES.get(s.getValue(FACING));
        }

        @Override public boolean canSurvive(BlockState s, LevelReader level, BlockPos pos) {
            var facing = s.getValue(FACING);
            var back = pos.relative(facing.getOpposite());
            return level.getBlockState(back).isFaceSturdy(level,back,facing);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            for (var dir : context.getNearestLookingDirections()) {
                if (!dir.getAxis().isHorizontal()) continue;
                var s = defaultBlockState().setValue(FACING,dir.getOpposite());
                if (s.canSurvive(context.getLevel(),context.getClickedPos())) return s;
            }
            return null;
        }

        @Override public BlockState updateShape(BlockState s, Direction from, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
            return from == s.getValue(FACING).getOpposite() && !canSurvive(s,level,pos) ? Blocks.AIR.defaultBlockState() : s;
        }
    }

    private static RegistryObject<Block> plant(String name, MapColor color, SoundType sound, int light, int height) {
        RegistryObject<Block> block = BLOCKS.register(name,() -> new Plant(BlockBehaviour.Properties.of().mapColor(color).noCollission()
                .instabreak().sound(sound).lightLevel(s -> light).offsetType(BlockBehaviour.OffsetType.XZ)
                .pushReaction(PushReaction.DESTROY),height));
        ITEMS.register(name,() -> new BlockItem(block.get(),new Item.Properties()));
        return block;
    }

    private static final class Plant extends BushBlock {
        private final VoxelShape shape;
        Plant(Properties properties, int height) { super(properties); shape = box(3,0,3,13,height,13); }

        @Override protected boolean mayPlaceOn(BlockState s, BlockGetter level, BlockPos pos) {
            return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.ICE) || s.is(BlockTags.SNOW)
                    || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(TERRAIN);
        }

        @Override public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext context) {
            var offset = s.getOffset(level,pos);
            return shape.move(offset.x,offset.y,offset.z);
        }
    }

    public static void register(IEventBus bus) {
        FEATURES.register("planet_landmark",PlanetLandmark::new);
        FEATURES.register("tatooine_towns", TatooineTowns::new);
        FEATURES.register("planet_ground",PlanetGround::new);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        FEATURES.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey()==CreativeModeTabs.BUILDING_BLOCKS)
                for (var block:java.util.List.of(SUNBAKED,SALTWORN,SMOKED,COURT_IRON,FLUTED,MEDALLION,GRILLE,COURT_LAMP,WATCH_LIGHT))
                    e.accept(block.get());
            if (e.getTabKey() != CreativeModeTabs.NATURAL_BLOCKS) return;
            e.accept(SUNSPINE.get());
            e.accept(RIME_BLOOM.get());
            e.accept(LANTERN_FERN.get());
            e.accept(ICE_SHARDS.get());
            for (var block : java.util.List.of(DUNE_SAND,HARDPAN,SALT_CRUST,BANDED_SANDSTONE,RUST_ROCK,SAND_DRIFT,DESERT_PEBBLES,
                    WIND_PACKED_SNOW,GLACIER_ICE,FROSTBITTEN_ROCK,FOREST_FLOOR,FOREST_LOAM,ROOT_TANGLE,LEAF_LITTER,BRACKET_FUNGUS))
                e.accept(block.get());
        });
    }

    private PlanetRegistry() {}
}
