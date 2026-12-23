package com.pinnacle.pop.city;

import com.pinnacle.pop.bespin.Bespin;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.util.RandomSource;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/** Public turbolifts share the same X/Z on all three decks. The residents' lift links the penthouses to their lobby. The next stop must still be intact. */
final class TransitPad extends Block {
    private static final BooleanProperty OPEN=BooleanProperty.create("open");

    TransitPad() {
        super(Properties.of().mapColor(MapColor.COLOR_CYAN).strength(4,8).sound(SoundType.METAL)
                .noOcclusion().isSuffocating((s,l,p)->!s.getValue(OPEN)).isViewBlocking((s,l,p)->!s.getValue(OPEN))
                .lightLevel(s -> 13).emissiveRendering((s,l,p) -> true));
        registerDefaultState(defaultBlockState().setValue(OPEN,false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(OPEN);
    }
    // Keep a collision floor for bystanders even as the platform passes through.
    @Override public RenderShape getRenderShape(BlockState state) {
        return state.getValue(OPEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }
    static void retract(ServerLevel level, BlockPos pos) {
        var state=level.getBlockState(pos);
        if (!state.is(Coruscant.LIFT.get())) return;
        if (!state.getValue(OPEN)) level.setBlock(pos,state.setValue(OPEN,true),2);
        level.scheduleTick(pos,state.getBlock(),6);
    }
    static void close(ServerLevel level, BlockPos pos) {
        var state=level.getBlockState(pos);
        if (state.is(Coruscant.LIFT.get()) && state.getValue(OPEN)) level.setBlock(pos,state.setValue(OPEN,false),2);
    }
    @Override public void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {
        if (level.getEntitiesOfClass(LiftCar.class,new net.minecraft.world.phys.AABB(pos).inflate(0,3,0)).isEmpty())
            close(level,pos);
        else level.scheduleTick(pos,this,6);
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        boolean bespin = Bespin.WORLD.equals(level.dimension().location());
        boolean eclipse=com.pinnacle.pop.story.StorySite.ECLIPSE.equals(level.dimension().location());
        if ((!bespin && !eclipse && !level.dimension().location().equals(Coruscant.CITY)) || player.isPassenger()) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (!bespin && pos.equals(new BlockPos(HomePlan.X+5,HomePlan.LOBBY,5-HomePlan.Z))) {
            BlockPos center=pos.offset(-5,0,-5);
            if (level.getBlockState(center).is(Coruscant.TITANIUM.get())) {
                server.setBlockAndUpdate(center,defaultBlockState());
                server.setBlockAndUpdate(pos,Coruscant.GOLD.get().defaultBlockState());
            }
            p.displayClientMessage(Component.literal("Residents’ lift • center of the lobby"),true);
            return InteractionResult.CONSUME;
        }
        if (!p.blockPosition().below().equals(pos)) {
            p.displayClientMessage(Component.literal("Stand on the lift • Use to ride • Sneak to reverse"),true);
            return InteractionResult.CONSUME;
        }
        boolean up=bespin || pos.getX()==HomePlan.X && pos.getZ()==-HomePlan.Z;
        BlockPos next=nextStop(level,pos,up==p.isShiftKeyDown());
        var dest=net.minecraft.world.phys.Vec3.atBottomCenterOf(next.above());
        if (next.equals(pos) || !level.getWorldBorder().isWithinBounds(next)
                || !level.noCollision(p,p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(dest))
                || !LiftCar.board(server,pos,next,p))
            p.displayClientMessage(Component.translatable("city.pinnacleofpower.closed"),true);
        return InteractionResult.CONSUME;
    }

    private BlockPos nextStop(Level level, BlockPos pos, boolean down) {
        // Each shaft stays in one chunk. Cycle intact stops, sneaking to reverse.
        int height = level.getHeight(), min = level.getMinBuildHeight();
        var cursor = pos.mutable();
        for (int i=1; i<height; i++) {
            cursor.setY(min + Math.floorMod(pos.getY()-min+(down ? -i : i),height));
            if (level.getBlockState(cursor).is(this)) return cursor.immutable();
        }
        return pos;
    }
}
