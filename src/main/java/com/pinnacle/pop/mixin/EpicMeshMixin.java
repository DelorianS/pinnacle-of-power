package com.pinnacle.pop.mixin;

import com.pinnacle.pop.client.fx.LitBuffers;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** On cards with compute shaders Epic Fight skips vertex buffers. Lit bodies take its ordinary path, which can be coloured. */
@Pseudo
@Mixin(targets = "yesman.epicfight.api.client.model.SkinnedMesh", remap = false)
abstract class EpicMeshMixin {
    @Redirect(method = "draw(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/RenderType;Lyesman/epicfight/api/client/model/Mesh$DrawingFunction;IFFFFILyesman/epicfight/api/model/Armature;[Lyesman/epicfight/api/utils/math/OpenMatrix4f;)V",
            at = @At(value = "FIELD", target = "Lyesman/epicfight/config/ClientConfig;activateComputeShader:Z"), remap = false, require = 0)
    private boolean pinnacle$litOnCpu(PoseStack pose, MultiBufferSource buffers) {
        return !(buffers instanceof LitBuffers) && yesman.epicfight.config.ClientConfig.activateComputeShader;
    }
}
