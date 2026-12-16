package com.pinnacle.pop.mixin;

import com.pinnacle.pop.entity.Starship;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla vehicle updates carry absolute coordinates but no dimension or vehicle id.
 * During a jump, queued departure updates can reach the replacement ship after remount.
 * The integrated server exempts its owner from the normal speed check, so a stale packet
 * can sweep thousands of blocks of collisions before vanilla corrects the position.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class WayfarerMovementMixin {
    @Unique private int pinnacle$lastCorrectionTick = -1;

    // This project ships without a refmap. Include both the development and Forge 1.20.1 names.
    @Inject(method={"handleMoveVehicle", "m_5659_"}, at=@At("HEAD"), cancellable=true, remap=false, require=1)
    private void pinnacle$checkWayfarerMove(ServerboundMoveVehiclePacket packet, CallbackInfo ci) {
        var handler = (ServerGamePacketListenerImpl)(Object)this;
        var player = handler.player;
        // On the network thread let vanilla enqueue the packet for the server thread.
        if (!player.server.isSameThread() || !(player.getVehicle() instanceof Starship ship)
                || ship.getControllingPassenger() != player) return;
        // Leave malformed packets to vanilla's disconnect path.
        if (!Double.isFinite(packet.getX()) || !Double.isFinite(packet.getY()) || !Double.isFinite(packet.getZ())
                || !Float.isFinite(packet.getXRot()) || !Float.isFinite(packet.getYRot())) return;

        // Normal powered flight is under three blocks per tick. Compare consecutive
        // positions, not distance accumulated over a whole tick during network catch-up.
        if (ship.distanceToSqr(packet.getX(),packet.getY(),packet.getZ()) <= 10*10) return;
        ci.cancel();
        int tick = player.server.getTickCount();
        if (tick != pinnacle$lastCorrectionTick) {
            pinnacle$lastCorrectionTick = tick;
            handler.send(new ClientboundMoveVehiclePacket(ship));
        }
    }
}
