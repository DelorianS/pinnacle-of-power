package com.pinnacle.pop.client;

import com.pinnacle.pop.fleet.FieldClone;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class FieldCloneRenderer extends MobRenderer<FieldClone,CloneCrewRenderer.CrewModel<FieldClone>> {
    private static final ResourceLocation BLUE=CloneCrewRenderer.uniform("bridge");
    private static final ResourceLocation GOLD=CloneCrewRenderer.uniform("marshal");

    public FieldCloneRenderer(EntityRendererProvider.Context context) {
        super(context,new CloneCrewRenderer.CrewModel<>(),.39f);
    }

    @Override public ResourceLocation getTextureLocation(FieldClone trooper) {
        return trooper.slot()<2 ? BLUE : GOLD;
    }
}
