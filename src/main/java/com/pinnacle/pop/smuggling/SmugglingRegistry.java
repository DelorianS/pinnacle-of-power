package com.pinnacle.pop.smuggling;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Public fixtures at published coordinates. Player-placed copies cannot open a station. */
public final class SmugglingRegistry {
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,PinnacleOfPower.MODID);
    public static final RegistryObject<Block> CUSTOMS=BLOCKS.register("customs_console",Terminal::new);
    public static final RegistryObject<Block> BROKER=BLOCKS.register("freight_console",Terminal::new);

    public static final RegistryObject<Block> SPICE_CASE=BLOCKS.register("spice_case",() ->
            new Block(BlockBehaviour.Properties.of().strength(-1,3600000).sound(SoundType.METAL)
                    .lightLevel(s -> 6).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

    public static void register(IEventBus bus) { BLOCKS.register(bus); }

    private static final class Terminal extends Block {
        Terminal() {
            super(BlockBehaviour.Properties.of().strength(-1,3600000).sound(SoundType.METAL)
                    .lightLevel(s -> 12).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
        }

        @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player p,
                                               InteractionHand hand, BlockHitResult hit) {
            if (p instanceof ServerPlayer sp) Smuggling.open(sp);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    private SmugglingRegistry() {}
}
