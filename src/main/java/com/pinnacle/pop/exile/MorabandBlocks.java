package com.pinnacle.pop.exile;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Supplier;

/** Windblown valley sediment, exposed strata and the stonework of the Ashen Gate. */
public final class MorabandBlocks {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, PinnacleOfPower.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PinnacleOfPower.MODID);

    static final RegistryObject<Block> DUST = block("moraband_dust", () -> new Block(Block.Properties.of()
            .mapColor(MapColor.TERRACOTTA_ORANGE).strength(.6f).sound(SoundType.SAND)));
    static final RegistryObject<Block> SHALE = stone("moraband_shale", MapColor.TERRACOTTA_RED, 0);
    static final RegistryObject<Block> CINDER = stone("cinderstone", MapColor.TERRACOTTA_BROWN, 0);
    static final RegistryObject<Block> ASHLAR = stone("sunbaked_ashlar", MapColor.TERRACOTTA_ORANGE, 0);
    static final RegistryObject<Block> BASALT = stone("tomb_basalt", MapColor.TERRACOTTA_BLACK, 0);
    static final RegistryObject<Block> FRIEZE = stone("sith_frieze", MapColor.COLOR_BROWN, 0);
    static final RegistryObject<Block> RUNE = stone("sith_runelight", MapColor.COLOR_RED, 10);
    static final RegistryObject<Block> SUN = stone("captive_sunlight", MapColor.GOLD, 15);
    static final RegistryObject<Block> LAMP = block("sentinel_lamp", SentinelLamp::new);

    private static RegistryObject<Block> stone(String name, MapColor color, int light) {
        return block(name, () -> new Block(Block.Properties.of().mapColor(color).strength(1.8f, 6f)
                .sound(SoundType.STONE).requiresCorrectToolForDrops().lightLevel(s -> light)));
    }

    private static RegistryObject<Block> block(String name, Supplier<Block> factory) {
        var block = BLOCKS.register(name, factory);
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static final class SentinelLamp extends Block {
        private static final VoxelShape SHAPE = Shapes.or(box(1, 0, 1, 15, 3, 15),
                box(3, 3, 3, 13, 13, 13), box(5, 13, 5, 11, 16, 11));

        SentinelLamp() {
            super(Properties.of().mapColor(MapColor.GOLD).strength(1.5f).sound(SoundType.LANTERN)
                    .noOcclusion().requiresCorrectToolForDrops().lightLevel(s -> 15));
        }

        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (level.isEmptyBlock(pos.above())) {
                level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + .5, pos.getY() + 1.02,
                        pos.getZ() + .5, (random.nextDouble() - .5) * .02, .025, (random.nextDouble() - .5) * .02);
            }
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS)
                ITEMS.getEntries().forEach(item -> event.accept(item.get()));
        });
    }

    private MorabandBlocks() {}
}
