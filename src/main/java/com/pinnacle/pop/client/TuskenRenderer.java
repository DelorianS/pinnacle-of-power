package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.TuskenRaider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

final class TuskenRenderer extends GeoEntityRenderer<TuskenRaider> {
    TuskenRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = .39f;
    }

    private static final class Model extends DefaultedEntityGeoModel<TuskenRaider> {
        Model() { super(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "tusken_raider")); }

        @Override public void setCustomAnimations(TuskenRaider raider, long id, AnimationState<TuskenRaider> state) {
            super.setCustomAnimations(raider, id, state);
            var data = state.getData(DataTickets.ENTITY_MODEL_DATA);
            var head = getAnimationProcessor().getBone("look");
            if (data != null && head != null) {
                head.setRotY(Mth.clamp(data.netHeadYaw(), -48, 48) * Mth.DEG_TO_RAD);
                head.setRotX(Mth.clamp(data.headPitch(), -25, 25) * Mth.DEG_TO_RAD);
            }
        }
    }
}
