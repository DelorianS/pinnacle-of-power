package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pinnacle.pop.entity.Starship;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;

import java.util.Map;

/** Read the installed rigs without spawning an Expansion mob or changing shared animation bones. */
final class ExpansionHull extends GeoObjectRenderer<GeoAnimatable> {
    private static final Map<Starship.Hull,ExpansionHull> SHIPS=Map.of(
            Starship.Hull.XWING,new ExpansionHull("xwing","xwing",1),
            Starship.Hull.TIE,new ExpansionHull("tie","tie_fighter",.8f),
            Starship.Hull.SNOWSPEEDER,new ExpansionHull("snowspeeder","snowspeeder",1.15f));

    private final float scale;

    private ExpansionHull(String rig,String texture,float scale) {
        super(new GeoModel<>() {
            private final ResourceLocation mesh=id("geo/"+rig+".geo.json");
            private final ResourceLocation skin=id("textures/entities/"+texture+".png");
            private final ResourceLocation clips=id("animations/"+rig+".animation.json");
            public ResourceLocation getModelResource(GeoAnimatable actor) { return mesh; }
            public ResourceLocation getTextureResource(GeoAnimatable actor) { return skin; }
            public ResourceLocation getAnimationResource(GeoAnimatable actor) { return clips; }
        });
        this.scale=scale;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("star_wars_expansion",path);
    }

    static boolean draw(Starship ship,PoseStack pose,MultiBufferSource buffers,int light,float power,float wear) {
        var renderer=SHIPS.get(ship.model());
        var rig=GeckoLibCache.getBakedModels().get(renderer.model.getModelResource(null));
        var skin=renderer.model.getTextureResource(null);
        if (rig==null || Minecraft.getInstance().getResourceManager().getResource(skin).isEmpty()) return false;
        // The expansion canopies are opaque. Keep the pilot's forward view clear.
        if (StarshipRenderer.aboard(ship)) return true;
        var out=buffers.getBuffer(RenderType.entityCutoutNoCull(skin));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(renderer.scale,renderer.scale,renderer.scale);
        float spread=(float)Mth.smoothstep(Mth.clamp((power-.2f)*2,0,1));
        if (ship.model()==Starship.Hull.XWING) pose.translate(0,-.40+.88*spread,0);
        for (var bone:rig.topLevelBones()) renderer.drawPart(pose,bone,out,light,spread,wear);
        return true;
    }

    private void drawPart(PoseStack pose,GeoBone bone,VertexConsumer out,int light,float spread,float wear) {
        pose.pushPose();
        // Rotate about each wing hinge in model space. Shared bones may also be used by native craft.
        int sign=switch (bone.getName()) {
            case "wing","wing4" -> -1;
            case "wing2","wing3" -> 1;
            default -> 0;
        };
        if (sign!=0) {
            double x=bone.getPivotX()/16, y=bone.getPivotY()/16;
            pose.translate(x,y,0);
            pose.mulPose(Axis.ZP.rotationDegrees(sign*30*spread));
            pose.translate(-x,-y,0);
        }
        renderCubesOfBone(pose,bone,out,light,OverlayTexture.NO_OVERLAY,wear,wear,wear,1);
        for (var child:bone.getChildBones()) drawPart(pose,child,out,light,spread,wear);
        pose.popPose();
    }
}
