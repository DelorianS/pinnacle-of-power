package com.pinnacle.pop.city;

import com.pinnacle.pop.bespin.Bespin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
    TransitPad() {
        super(Properties.of().mapColor(MapColor.COLOR_CYAN).strength(4,8).sound(SoundType.METAL)
                .lightLevel(s -> 13).emissiveRendering((s,l,p) -> true));
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        boolean bespin = Bespin.WORLD.equals(level.dimension().location());
        if ((!bespin && !level.dimension().location().equals(Coruscant.CITY)) || player.isPassenger()) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        BlockPos next = bespin ? cloudStop(level,pos,p.isShiftKeyDown()) : cityStop(pos);
        var dest = net.minecraft.world.phys.Vec3.atBottomCenterOf(next.above());
        if (next.equals(pos) || !level.getBlockState(next).is(this) || !level.getWorldBorder().isWithinBounds(next)
                || !level.noCollision(p,p.getDimensions(p.getPose()).makeBoundingBox(dest))) {
            p.displayClientMessage(Component.translatable("city.pinnacleofpower.closed"),true);
            return InteractionResult.CONSUME;
        }
        flash(server,pos);
        p.connection.teleport(dest.x,dest.y,dest.z,p.getYRot(),p.getXRot());
        p.resetFallDistance();
        flash(server,next);
        if (!bespin && pos.getX()==96 && pos.getZ()==26 && next.getY()<0)
            p.displayClientMessage(Component.literal(next.getY()==-15
                    ? "§bNight Line  §7•  §fUse lift again for trains & shops"
                    : "§bSkyport Central  §7•  §fNight Line  §6◆  §fDexter’s Diner one stop east"),true);
        else p.displayClientMessage(Component.translatable("city.pinnacleofpower.floor",next.getY()+1),true);
        return InteractionResult.CONSUME;
    }

    private static BlockPos cityStop(BlockPos pos) {
        int[] homes = HomePlan.nextLift(pos.getX(),pos.getY(),pos.getZ());
        if (homes != null) return new BlockPos(homes[0],homes[1],homes[2]);
        return pos.atY(switch (pos.getY()) {
            case 84 -> -15;
            case -15 -> -58;
            case -58 -> 84;
            default -> pos.getY();
        });
    }

    private BlockPos cloudStop(Level level, BlockPos pos, boolean down) {
        // Each shaft stays in one chunk. Cycle intact stops, sneaking to reverse.
        int height = level.getHeight(), min = level.getMinBuildHeight();
        var cursor = pos.mutable();
        for (int i=1; i<height; i++) {
            cursor.setY(min + Math.floorMod(pos.getY()-min+(down ? -i : i),height));
            if (level.getBlockState(cursor).is(this)) return cursor.immutable();
        }
        return pos;
    }

    private static void flash(ServerLevel level, BlockPos pad) {
        level.playSound(null,pad,SoundEvents.BEACON_ACTIVATE,SoundSource.BLOCKS,.62f,1.6f);
        level.sendParticles(ParticleTypes.END_ROD,pad.getX()+.5,pad.getY()+1.2,pad.getZ()+.5,18,.4,.25,.4,.12);
    }
}
