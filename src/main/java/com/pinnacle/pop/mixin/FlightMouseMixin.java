package com.pinnacle.pop.mixin;

import com.pinnacle.pop.client.ManualFlight;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Use the player's sensitivity and invert setting, before vanilla clamps the head to +/-90 degrees. */
@Mixin(Entity.class)
abstract class FlightMouseMixin {
    @Inject(method={"turn(DD)V", "m_19884_(DD)V"}, at=@At("HEAD"), cancellable=true, remap=false, require=1)
    private void pinnacle$flightMouse(double dx, double dy, CallbackInfo ci) {
        if ((Object)this instanceof LocalPlayer pilot && ManualFlight.turn(pilot, dx, dy)) ci.cancel();
    }
}
