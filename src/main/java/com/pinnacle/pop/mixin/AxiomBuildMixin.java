package com.pinnacle.pop.mixin;

import com.pinnacle.pop.construction.AxiomPlans;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"com.moulberry.axiom.packets.AxiomServerboundSetBlock",
        "com.moulberry.axiom.packets.AxiomServerboundSetBuffer"},remap=false)
abstract class AxiomBuildMixin {
    @Inject(method="handle",at=@At("HEAD"),cancellable=true,require=1)
    private void pinnacle$queue(MinecraftServer server,ServerPlayer player,CallbackInfo ci) {
        ci.cancel();
        server.execute(()->AxiomPlans.accept(player,this));
    }
}
