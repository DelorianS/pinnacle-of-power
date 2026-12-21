package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.AshHound;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

final class AshHoundRenderer extends GeoEntityRenderer<AshHound> {
    AshHoundRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = .63f;
    }

    private static final class Model extends DefaultedEntityGeoModel<AshHound> {
        Model() { super(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "ash_hound")); }

        @Override public void setCustomAnimations(AshHound raider, long id, AnimationState<AshHound> state) {
            super.setCustomAnimations(raider, id, state);
            var data = state.getData(DataTickets.ENTITY_MODEL_DATA);
            var head = getAnimationProcessor().getBone("look");
            if (data != null && head != null) {
                head.setRotY(Mth.clamp(data.netHeadYaw(), -32, 32) * Mth.DEG_TO_RAD);
                head.setRotX(Mth.clamp(data.headPitch(), -25, 25) * Mth.DEG_TO_RAD);
            }
        }
    }
}
