package com.pinnacle.pop.mixin;

import com.pinnacle.pop.client.TwinSuns;
import earth.terrarium.adastra.client.dimension.PlanetRenderer;
import earth.terrarium.adastra.client.dimension.SkyRenderable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Ad Astra is optional, and its renderers load from JSON in no fixed order, so the sky is corrected where it is read. */
@Pseudo
@Mixin(targets="earth.terrarium.adastra.client.dimension.PlanetRenderer", remap=false)
abstract class TwinSunsMixin {
    @Inject(method="skyRenderables",at=@At("RETURN"),cancellable=true,remap=false)
    private void pinnacle$twinSuns(CallbackInfoReturnable<List<SkyRenderable>> result) {
        result.setReturnValue(TwinSuns.part((PlanetRenderer)(Object)this,result.getReturnValue()));
    }
}
