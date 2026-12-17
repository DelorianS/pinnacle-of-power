package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.bounty.BountyActor;
import com.pinnacle.pop.life.Species;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

final class BountyRenderer extends MobRenderer<BountyActor,CitizenModel<BountyActor>> {
    private final Map<Species,CitizenModel<BountyActor>> rigs=new HashMap<>();
    private final Map<Species,ResourceLocation[]> skins=new HashMap<>();

    BountyRenderer(EntityRendererProvider.Context context) {
        super(context,new CitizenModel<>(null),.4f);
        rigs.put(null,model);
        addLayer(new ItemInHandLayer<>(this,context.getItemInHandRenderer()));
    }

    @Override public ResourceLocation getTextureLocation(BountyActor actor) {
        return skins.computeIfAbsent(actor.species(),k->{
            var set=new ResourceLocation[6];
            for (int i=0;i<6;i++) set[i]=ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,
                    "textures/entity/"+(k==null ? "human" : k.id)+(i==0 ? "" : "_"+i)+".png");
            return set;
        })[actor.skin()];
    }

    @Override protected void scale(BountyActor actor,PoseStack pose,float partial) {
        float scale=actor.species()==null ? 1 : actor.species().scale;
        pose.scale(scale,scale,scale);
    }

    @Override public void render(BountyActor actor,float yaw,float tick,PoseStack pose,MultiBufferSource buffer,int light) {
        model=rigs.computeIfAbsent(actor.species(),CitizenModel::new);
        super.render(actor,yaw,tick,pose,buffer,light);
    }
}
