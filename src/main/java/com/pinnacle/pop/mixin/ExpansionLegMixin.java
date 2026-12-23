package com.pinnacle.pop.mixin;

import com.pinnacle.pop.client.AlienLegs;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"net.mcreator.starwarsexpansion.client.model.Modeljarjar",
        "net.mcreator.starwarsexpansion.client.model.Modelgungansoldier",
        "net.mcreator.starwarsexpansion.client.model.Modelbibfortuna"},remap=false)
abstract class ExpansionLegMixin {
    @Shadow(remap=false) @Final public ModelPart leftLeg;
    @Shadow(remap=false) @Final public ModelPart rightLeg;

    @Inject(method={"setupAnim","m_6973_"},at=@At("RETURN"),remap=false,require=0)
    private void pinnacle$plant(Entity actor,float stride,float amount,float age,float yaw,float pitch,CallbackInfo ci) {
        if (actor instanceof LivingEntity living) AlienLegs.vanilla(living,age,leftLeg,rightLeg);
    }
}
