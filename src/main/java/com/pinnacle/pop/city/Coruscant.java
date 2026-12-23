package com.pinnacle.pop.city;

import com.mojang.serialization.Codec;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class Coruscant {
    private static final String ID = PinnacleOfPower.MODID;
    public static final ResourceLocation CITY = ResourceLocation.fromNamespaceAndPath(ID,"coruscant");
    public static final ResourceLocation ORBIT = ResourceLocation.fromNamespaceAndPath(ID,"coruscant_orbit");
    public static final BlockPos PORT = new BlockPos(96,85,0);
    public static final BlockPos PORTAL = new BlockPos(96,84,-240);
    public static final BlockPos PRISON = new BlockPos(96,84,768);
    public static final int UNDERWORLD_CEILING = 27;

    public static boolean prisonFoundation(ServerLevel level,BlockPos pos) {
        var inset=new BlockPos((pos.getX() & ~15)+8,PRISON.getY()-2,(pos.getZ() & ~15)+8);
        return level.hasChunkAt(inset) && level.getBlockState(inset).is(FLUTE.get());
    }
    private static final DeferredRegister<Codec<? extends ChunkGenerator>> GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ID);

    static { Furnishings.declare(BLOCKS,ITEMS); }

    public static final RegistryObject<Block> LIFT = BLOCKS.register("transit_pad", TransitPad::new);
    static final RegistryObject<Block> TITANIUM = panel("titanium_panel", MapColor.METAL, 0);
    static final RegistryObject<Block> DARK = panel("dark_panel", MapColor.COLOR_GRAY, 0);
    static final RegistryObject<Block> DECK_LIGHT = panel("deck_light", MapColor.COLOR_GRAY, 15);
    static final RegistryObject<Block> GOLD = panel("gold_panel", MapColor.TERRACOTTA_YELLOW, 0);
    static final RegistryObject<Block> AMBER = panel("amber_windows", MapColor.COLOR_ORANGE, 9);
    static final RegistryObject<Block> ICE = panel("ice_windows", MapColor.COLOR_LIGHT_BLUE, 8);
    static final RegistryObject<Block> NIGHT = panel("night_windows", MapColor.COLOR_BLUE, 0);
    public static final RegistryObject<Block> CYAN = panel("cyan_sign", MapColor.COLOR_CYAN, 14);
    static final RegistryObject<Block> ROSE = panel("pink_sign", MapColor.COLOR_MAGENTA, 14);
    static final RegistryObject<Block> EMBER = panel("orange_sign", MapColor.COLOR_ORANGE, 14);

    static final RegistryObject<Block> SUNSTONE = panel("sunstone_marble", MapColor.TERRACOTTA_YELLOW, 0);
    static final RegistryObject<Block> MIDNIGHT = panel("midnight_marble", MapColor.COLOR_BLACK, 0);
    static final RegistryObject<Block> TRAVERTINE = panel("temple_travertine", MapColor.SAND, 0);
    static final RegistryObject<Block> BRONZE = panel("temple_bronze", MapColor.TERRACOTTA_ORANGE, 0);
    static final RegistryObject<Block> FLUTE = panel("temple_flute", MapColor.TERRACOTTA_ORANGE, 0);
    static final RegistryObject<Block> TEMPLE_LIGHT = panel("temple_light", MapColor.GOLD, 14);
    static final RegistryObject<Block> ARCHIVE = panel("archive_light", MapColor.COLOR_CYAN, 9);

    static final RegistryObject<Block> BRIDGE_RIB = BLOCKS.register("bridge_rib", com.pinnacle.pop.fleet.BridgeRib::new);
    static final RegistryObject<Block> TITANIUM_SLOPE = slope("titanium_slope", MapColor.METAL, SoundType.METAL);
    static final RegistryObject<Block> CARBON_SLOPE = slope("carbon_slope", MapColor.COLOR_GRAY, SoundType.METAL);
    static final RegistryObject<Block> TEMPLE_SLOPE = slope("sandstone_slope", MapColor.SAND, SoundType.STONE);
    static final RegistryObject<Block> HOLOTABLE_CONSOLE = holoConsole("holotable_console");
    static final RegistryObject<Block> HOLOTABLE_EMITTER = holoDeck("holotable_emitter", MapColor.COLOR_CYAN, 11, 15);
    static final RegistryObject<Block> HOLOTABLE_DECK = holoDeck("holotable_deck", MapColor.COLOR_GRAY, 10, 0);

    private static RegistryObject<Block> slope(String name, MapColor color, SoundType sound) {
        RegistryObject<Block> block = BLOCKS.register(name, () -> new SlopeBlock(BlockBehaviour.Properties.of().mapColor(color)
                .strength(2.5f,6).sound(sound).requiresCorrectToolForDrops().noOcclusion()));
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static RegistryObject<Block> holoConsole(String name) {
        RegistryObject<Block> block = BLOCKS.register(name, () -> new HolotableBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY).strength(2.5f,6).sound(SoundType.METAL).requiresCorrectToolForDrops()
                .noOcclusion().lightLevel(s -> 9).emissiveRendering((s, level, pos) -> true)));
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static RegistryObject<Block> holoDeck(String name, MapColor color, int height, int light) {
        var props = BlockBehaviour.Properties.of().mapColor(color).strength(2.5f,6).sound(SoundType.METAL)
                .requiresCorrectToolForDrops().noOcclusion();
        if (light > 0) props = props.lightLevel(s -> light).emissiveRendering((s, level, pos) -> true);
        var finalProps = props;
        RegistryObject<Block> block = BLOCKS.register(name, () -> new HoloDeckBlock(finalProps, height));
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static RegistryObject<Block> panel(String name, MapColor color, int light) {
        var block = BLOCKS.register(name, () -> new Block(BlockBehaviour.Properties.of().mapColor(color)
                .strength(2.5f,6).sound(SoundType.METAL).requiresCorrectToolForDrops()
                .lightLevel(s -> light).emissiveRendering((s, level, pos) -> light > 0)));
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    public static void register(IEventBus bus) {
        GENERATORS.register("ecumenopolis", () -> CapitalGenerator.CITY_CODEC);
        GENERATORS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
                event.accept(TITANIUM_SLOPE.get());
                event.accept(CARBON_SLOPE.get());
                event.accept(TEMPLE_SLOPE.get());
                for (var finish : java.util.List.of(SUNSTONE, MIDNIGHT, TRAVERTINE, BRONZE, FLUTE, TEMPLE_LIGHT, ARCHIVE))
                    event.accept(finish.get());
                event.accept(HOLOTABLE_CONSOLE.get());
                event.accept(HOLOTABLE_EMITTER.get());
                event.accept(HOLOTABLE_DECK.get());
            }
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) Furnishings.items().forEach(event::accept);
        });
    }

    public static String districtName(int x, int y, int z) {
        if (Math.hypot(x - PORTAL.getX(), z - PORTAL.getZ()) <= 116) return "portal";
        if (y < UNDERWORLD_CEILING) return "depths";
        if (Math.abs(z) < 72 && x >= -72 && x < 264)
            return x < 72 ? "senate" : x < 120 ? "port" : "temple";
        return switch (CityColumn.district(x,z)) {
            case 0 -> "spire";
            case 1 -> "terraces";
            default -> "arcade";
        };
    }

    private Coruscant() {}
}
