package com.pinnacle.pop.mixin;

import com.pinnacle.pop.construction.NanoDroids;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.moulberry.axiom.AxiomClient",remap=false)
abstract class AxiomClientMixin {
    @Inject(method="isAxiomActive",at=@At("HEAD"),cancellable=true,require=1)
    private static void pinnacle$offhand(CallbackInfoReturnable<Boolean> ci) {
        if (!NanoDroids.equipped(Minecraft.getInstance().player)) ci.setReturnValue(false);
    }

    // Allow builder mode in survival without giving the player creative inventory or flight.
    @ModifyVariable(method="isAxiomActive(Lnet/minecraft/world/level/GameType;)Z",at=@At("HEAD"),argsOnly=true,require=1)
    private static GameType pinnacle$builder(GameType mode) {
        var mc=Minecraft.getInstance();
        return mode==GameType.CREATIVE && mc.gameMode!=null && mc.gameMode.getPlayerMode()==GameType.SURVIVAL
                && NanoDroids.equipped(mc.player) ? GameType.SURVIVAL : mode;
    }
}
