package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.BattleDroid;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class DroidRenderer extends HumanoidMobRenderer<BattleDroid, DroidModel<BattleDroid>> {
    static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "textures/entity/b1_battle_droid.png");

    public DroidRenderer(EntityRendererProvider.Context context) {
        super(context, new DroidModel<>(context.bakeLayer(DroidModel.LAYER)), .35f);
    }

    @Override public ResourceLocation getTextureLocation(BattleDroid droid) { return TEXTURE; }
}
