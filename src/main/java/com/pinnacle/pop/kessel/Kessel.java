package com.pinnacle.pop.kessel;

import com.mojang.serialization.Codec;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** The two relays and the cut are authored in tools/gen_kessel.py, relative to the rim. */
public final class Kessel {
    private static final String ID = PinnacleOfPower.MODID;
    public static final ResourceLocation WORLD = ResourceLocation.fromNamespaceAndPath(ID, "kessel");
    public static final ResourceLocation ORBIT = ResourceLocation.fromNamespaceAndPath(ID, "kessel_orbit");
    static final int RIM = 88, FLOOR = RIM - 35;
    public static final BlockPos PORT = new BlockPos(0, RIM + 1, 79);
    public static final BlockPos WEST = new BlockPos(-15, FLOOR + 2, -31);
    public static final BlockPos EAST = new BlockPos(15, FLOOR + 2, -31);
    public static final BlockPos FACE = new BlockPos(0, FLOOR + 1, -49);
    public static final BlockPos GATE = new BlockPos(0, RIM + 1, 56);

    private static final DeferredRegister<Codec<? extends ChunkGenerator>> GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ID);

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ID);
    static final RegistryObject<SoundEvent> CALL = SOUNDS.register("miner_call", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ID, "miner_call")));
    static final RegistryObject<SoundEvent> SIREN = SOUNDS.register("shift_alarm", () ->
            SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ID, "shift_alarm")));

    static final RegistryObject<Block> VEIN = BLOCKS.register("spice_vein", () ->
            new Block(BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_COPPER_ORE).lightLevel(s -> 6)));
    static final RegistryObject<Block> LOCK = BLOCKS.register("shift_lock", () ->
            new Block(BlockBehaviour.Properties.copy(Blocks.BEDROCK).lightLevel(s -> 9).noLootTable()));
    static final RegistryObject<Item> SPICE = ITEMS.register("raw_spice", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PHRIK = ITEMS.register("phrik", Phrik::new);

    public static void register(IEventBus bus) {
        GENERATORS.register("kessel", () -> KesselGenerator.CODEC);
        GENERATORS.register(bus);
        BLOCKS.register(bus);
        SOUNDS.register(bus);
        ITEMS.register("spice_vein", () -> new BlockItem(VEIN.get(), new Item.Properties()));
        ITEMS.register(bus);
        bus.addListener(Kessel::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            e.accept(SPICE.get());
            e.accept(PHRIK.get());
        }
        if (e.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) e.accept(VEIN.get());
    }

    private Kessel() {}
}
