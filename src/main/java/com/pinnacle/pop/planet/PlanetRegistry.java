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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.SoundType;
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

/** One native plant per world, and the feature that builds landmarks. */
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
        BLOCKS.register(bus);
        ITEMS.register(bus);
        FEATURES.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.NATURAL_BLOCKS) return;
            e.accept(SUNSPINE.get());
            e.accept(RIME_BLOOM.get());
            e.accept(LANTERN_FERN.get());
        });
    }

    private PlanetRegistry() {}
}
