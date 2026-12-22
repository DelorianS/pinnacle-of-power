package com.pinnacle.pop.mixin;

import com.pinnacle.pop.construction.AxiomPlans;
import com.pinnacle.pop.construction.NanoDroids;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.moulberry.axiom.AxiomServer",remap=false)
abstract class AxiomAccessMixin {
    // Keep Axiom's handshake and restrictions. Native mutation permissions always
    // fail closed. Only the two construction packets enter our separate build queue.
    @Inject(method="canUseAxiom(Lnet/minecraft/server/level/ServerPlayer;Lcom/moulberry/axiom/restrictions/AxiomPermission;)Z",
            at=@At("HEAD"),cancellable=true,require=1)
    private static void pinnacle$restrict(ServerPlayer p,@Coerce Object permission,CallbackInfoReturnable<Boolean> ci) {
        if (!NanoDroids.equipped(p) || !AxiomPlans.readOnly(permission)) ci.setReturnValue(false);
    }
}
