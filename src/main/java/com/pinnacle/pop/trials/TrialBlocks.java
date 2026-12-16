package com.pinnacle.pop.trials;

import com.mojang.serialization.Codec;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

public final class TrialBlocks {
    private static final String ID = PinnacleOfPower.MODID;
    private static final DeferredRegister<Codec<? extends ChunkGenerator>> TERRAIN =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);

    static final RegistryObject<Block> IVORY = stone("alabaster", 0);
    static final RegistryObject<Block> VEIN = stone("veined_alabaster", 0);
    static final RegistryObject<Block> RAIL = stone("bronze_inlay", 0);
    static final RegistryObject<Block> GILT = stone("sun_brass", 0);
    static final RegistryObject<Block> STAR = stone("votive_lamp", 14);
    static final RegistryObject<Block> INK = stone("inkstone", 0);
    static final RegistryObject<Block> WINE = stone("oxblood_tile", 0);
    static final RegistryObject<Block> CREST = stone("star_seal", 8);
    public static final RegistryObject<Block> FONT = BLOCKS.register("attunement_font", FontBlock::new);

    public static final RegistryObject<Item> HOLOCRON = ITEMS.register("trial_holocron", () ->
            new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)) {
                @Override public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
                    if (p instanceof ServerPlayer sp) JediTrials.open(sp);
                    return InteractionResultHolder.sidedSuccess(p.getItemInHand(hand), level.isClientSide);
                }
                @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
                    lines.add(Component.literal("Use to open the Jedi trials").withStyle(net.minecraft.ChatFormatting.GOLD));
                    lines.add(Component.literal("Use /trials to return home.").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });

    private static RegistryObject<Block> stone(String id, int light) {
        var b = BLOCKS.register(id, () -> new Block(Block.Properties.of().strength(2f, 7)
                .sound(SoundType.CALCITE).requiresCorrectToolForDrops().lightLevel(state -> light)));
        ITEMS.register(id, () -> new BlockItem(b.get(), new Item.Properties()));
        return b;
    }

    private static final class FontBlock extends Block {
        private static final VoxelShape SHAPE = box(1, 0, 1, 15, 14, 15);
        FontBlock() { super(Properties.of().strength(-1, 3600000).noOcclusion().sound(SoundType.AMETHYST).lightLevel(s -> 14)); }
        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }
        @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
            if (p instanceof ServerPlayer sp) JediTrials.open(sp);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    private static void tab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(HOLOCRON.get());
        if (e.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS)
            for (var block : BLOCKS.getEntries()) if (block != FONT) e.accept(block.get());
    }

    public static void register(IEventBus bus) {
        TERRAIN.register("expedition", () -> TrialGenerator.CODEC);
        TERRAIN.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener(TrialBlocks::tab);
        Ilum.register(bus);
        Kamino.register(bus);
        TrainingRemote.register(bus);
        ScoutDroid.register(bus);
        MinecraftForge.EVENT_BUS.addListener(Witnesses::greet);
        MinecraftForge.EVENT_BUS.register(new JediTrials());
        MinecraftForge.EVENT_BUS.register(new StormSiege());
    }
}
