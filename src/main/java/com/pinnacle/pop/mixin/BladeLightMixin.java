package com.pinnacle.pop.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.client.fx.LitBuffers;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Bodies near a lit saber are drawn through buffers that add its light. */
@Mixin(EntityRenderDispatcher.class)
abstract class BladeLightMixin {
    // Ship without a refmap: match both dev official and Forge 1.20.1 SRG names.
    @ModifyVariable(method = {
            "render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            "m_114384_(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"
    }, at = @At("HEAD"), argsOnly = true, remap = false, require = 1)
    private MultiBufferSource pinnacle$bladeLight(MultiBufferSource buffers, Entity entity, double x, double y, double z,
                                                  float yaw, float partial, PoseStack pose) {
        Camera camera = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera();
        return LitBuffers.wrap(buffers, entity, pose, camera.getPosition());
    }
}
