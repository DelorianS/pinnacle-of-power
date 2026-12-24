package com.pinnacle.pop.city;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/** Fittings for Coruscant apartments and Cloud City. Owners can take them up and move them; see tools/gen_apartments.py and tools/gen_bespin_fittings.py. */
public final class Furnishings {
    private static final List<RegistryObject<Item>> ITEMS = new ArrayList<>();
    private static final Map<String, BlockState> PALETTE = new ConcurrentHashMap<>();

    static void declare(DeferredRegister<Block> blocks, DeferredRegister<Item> items) {
        for (String name : List.of("pale_panel", "pale_floor", "worn_panel", "corrugated_panel"))
            add(blocks,items,name,() -> new Block(solid(0)));
        add(blocks,items,"glow_panel",() -> new Block(solid(14).emissiveRendering((s,l,p) -> true)));
        add(blocks,items,"haze_window",() -> new GlassBlock(glass().lightLevel(s -> 11).emissiveRendering((s,l,p) -> true)));
        add(blocks,items,"viewport",Viewport::new);
        for (String name : List.of("counter", "worn_counter"))
            add(blocks,items,name,() -> new Styled(loose(0),Block.box(0,0,0,16,16,16)));
        add(blocks,items,"countertop",() -> new Top(loose(0),Block.box(2,0,3,14,11,13)));
        var shell = Shapes.or(Block.box(1,0,2,15,8,14),Block.box(2,8,11,14,16,15),
                Block.box(0,5,3,2,11,14),Block.box(14,5,3,16,11,14));
        add(blocks,items,"bespin_shell_chair",() -> new Faced(loose(0),shell));
        add(blocks,items,"bespin_tea_table",() -> new Faced(loose(0),Shapes.or(
                Block.box(3,0,3,13,9,13),Block.box(0,9,0,16,11,16),Block.box(2,11,4,14,14,12))));
        add(blocks,items,"bespin_opal_lamp",() -> new Faced(loose(14),Block.box(2,0,2,14,16,14)));
        var seat = Shapes.or(Block.box(3,0,3,13,9,13),Block.box(2,9,12,14,24,15));
        add(blocks,items,"tulip_chair",() -> new Faced(loose(0),seat));
        add(blocks,items,"steel_chair",() -> new Faced(loose(0),Shapes.or(Block.box(3,0,3,13,9,13),Block.box(3,9,12,13,17,13))));
        add(blocks,items,"bar_stool",() -> new Faced(loose(0),Block.box(3,0,3,13,12,13)));
        add(blocks,items,"pedestal_table",() -> new Faced(loose(0),Shapes.or(Block.box(-4,0,-4,20,12,20),Block.box(-12,12,-12,28,16,28))));
        add(blocks,items,"work_table",() -> new Faced(loose(0),Block.box(-15,0,0,31,16,16)));
        add(blocks,items,"bell_lamp",() -> new Faced(loose(15),Block.box(1,0,1,15,16,15)));
        add(blocks,items,"strip_light",() -> new Faced(loose(12),Block.box(1,12,5,15,16,11)));
        add(blocks,items,"wall_monitor",() -> new Faced(loose(6),Block.box(1,1,14,15,15,16)));
        add(blocks,items,"equipment_case",() -> new Faced(loose(0),Block.box(1,0,3,15,9,13)));
        for (String name : List.of("air_duct", "ceiling_joist"))
            add(blocks,items,name,() -> new RotatedPillarBlock(loose(0)));
        for (String mark : List.of("coupler", "rootlight", "skyport", "noodle", "curio"))
            add(blocks,items,mark+"_beacon",() -> new Block(loose(12)));
        add(blocks,items,"route_lamp",() -> new Block(solid(9)));
        add(blocks,items,"dispatch_scope",() -> new Block(loose(8)));
        add(blocks,items,"exhaust_rotor",() -> new Block(solid(3)));
        add(blocks,items,"coolant_bundle",() -> new RotatedPillarBlock(loose(0)));
        add(blocks,items,"flux_spool",() -> new RotatedPillarBlock(loose(10)));
        add(blocks,items,"bazaar_lantern",() -> new Block(loose(14)) {
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                return Block.box(1,0,1,15,16,15);
            }
        });
        blocks.register("residence_terminal", Terminal::new);
        // Fixed ship fittings live only in the Falcon template.
        blocks.register("falcon_tile", () -> new Block(solid(0)));
        blocks.register("falcon_bulkhead", () -> new Block(solid(0)));
        blocks.register("falcon_sill", () -> new Faced(loose(0), arch(false)));
        blocks.register("falcon_cove", () -> new Faced(loose(0), arch(true)));
        blocks.register("falcon_banquette", () -> new Faced(loose(0), Shapes.or(
                Block.box(0,0,0,16,8,16), Block.box(0,8,9,16,20,16))));
        blocks.register("falcon_game_table", () -> new Block(loose(6)) {
            private final VoxelShape table = Shapes.or(Block.box(2,0,2,14,11,14), Block.box(-5,11,-5,21,15,21));
            @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                return table;
            }
        });
    }

    /** Quarter of a pressure door, matching the steps in gen_falcon_fittings.py. */
    private static VoxelShape arch(boolean upper) {
        int[] depths = {14,10,8,6,5,3,2,1};
        VoxelShape corner = Shapes.empty();
        for (int i=0; i<depths.length; i++) {
            int y = upper ? 14-2*i : 2*i;
            corner = Shapes.or(corner, Block.box(0,y,16-depths[i],16,y+2,16));
        }
        return corner;
    }

    private static void add(DeferredRegister<Block> blocks, DeferredRegister<Item> items, String name, Supplier<Block> make) {
        var block = blocks.register(name,make);
        ITEMS.add(items.register(name,() -> new BlockItem(block.get(),new Item.Properties())));
    }

    static List<Item> items() { return ITEMS.stream().map(RegistryObject::get).toList(); }

    /** Parsed plans are shared by the generator threads. */
    public static BlockState state(String plan) {
        return PALETTE.computeIfAbsent(plan, text -> {
            try {
                return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(),text,false).blockState();
            } catch (CommandSyntaxException bad) {
                throw new IllegalArgumentException("Apartment plan block "+text,bad);
            }
        });
    }

    private static BlockBehaviour.Properties solid(int light) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(2,6).sound(SoundType.METAL).lightLevel(s -> light);
    }
    private static BlockBehaviour.Properties loose(int light) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(1,3).sound(SoundType.METAL).lightLevel(s -> light).noOcclusion();
    }
    private static BlockBehaviour.Properties glass() {
        return BlockBehaviour.Properties.of().strength(.6f,6).sound(SoundType.GLASS).noOcclusion()
                .isValidSpawn((s,l,p,t) -> false).isRedstoneConductor((s,l,p) -> false)
                .isSuffocating((s,l,p) -> false).isViewBlocking((s,l,p) -> false);
    }

    /** Furniture whose front faces north in its model. */
    static class Faced extends HorizontalDirectionalBlock {
        private final VoxelShape[] shapes = new VoxelShape[4];

        Faced(Properties properties, VoxelShape north) {
            super(properties);
            for (Direction way : Direction.Plane.HORIZONTAL) shapes[way.get2DDataValue()] = turn(north,way);
            registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH));
        }

        private static VoxelShape turn(VoxelShape north, Direction way) {
            VoxelShape[] out = {Shapes.empty()};
            north.forAllBoxes((x0,y0,z0,x1,y1,z1) -> out[0] = Shapes.or(out[0], switch (way) {
                case EAST -> Shapes.create(1-z1,y0,x0,1-z0,y1,x1);
                case SOUTH -> Shapes.create(1-x1,y0,1-z1,1-x0,y1,1-z0);
                case WEST -> Shapes.create(z0,y0,1-x1,z1,y1,1-x0);
                default -> Shapes.create(x0,y0,z0,x1,y1,z1);
            }));
            return out[0];
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING,context.getHorizontalDirection().getOpposite());
        }
        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return shapes[state.getValue(FACING).get2DDataValue()];
        }
        @Override public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) { return true; }
    }

    /** Sneak and use an empty hand to change the fitting. */
    static class Styled extends Faced {
        static final IntegerProperty STYLE = IntegerProperty.create("style",0,3);
        Styled(Properties properties, VoxelShape north) { super(properties,north); }
        IntegerProperty style() { return STYLE; }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING,style()); }
        @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (!player.isShiftKeyDown() || !player.getItemInHand(hand).isEmpty() || !player.mayBuild()) return InteractionResult.PASS;
            if (!level.isClientSide) level.setBlock(pos,state.cycle(style()),3);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    static final class Top extends Styled {
        static final IntegerProperty ITEMS = IntegerProperty.create("style",0,4);
        Top(Properties properties, VoxelShape north) { super(properties,north); }
        @Override IntegerProperty style() { return ITEMS; }
    }

    /** One pane of a large window. The corner variants carry a rounded piece of the frame. */
    static final class Viewport extends AbstractGlassBlock {
        static final IntegerProperty CORNER = IntegerProperty.create("corner",0,4);
        private static final VoxelShape ALONG_X = Block.box(0,0,5,16,16,11), ALONG_Z = Block.box(5,0,0,11,16,16);

        Viewport() {
            super(glass());
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS,Direction.Axis.X).setValue(CORNER,0));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BlockStateProperties.HORIZONTAL_AXIS,CORNER);
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS,context.getHorizontalDirection().getClockWise().getAxis());
        }
        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return state.getValue(BlockStateProperties.HORIZONTAL_AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z;
        }
    }

    /** Public listing screen. */
    static final class Terminal extends Block {
        Terminal() {
            super(Properties.of().mapColor(MapColor.COLOR_CYAN).strength(4,8).sound(SoundType.METAL).lightLevel(s -> 8));
        }
        @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (player instanceof ServerPlayer p) {
                WorksDispatch.deliver(p,pos);
                Homes.open(p,Homes.nearest(pos));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    private Furnishings() {}
}
