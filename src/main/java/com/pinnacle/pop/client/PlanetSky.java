package com.pinnacle.pop.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.pinnacle.pop.planet.PlanetProfile;
import com.pinnacle.pop.story.StorySite;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** Celestial companions in the sky pass, before mountains, transparent windows and clouds. */
@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class PlanetSky {
    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("pinnacleofpower","textures/environment/"+name+".png");
    }
    private static final boolean STANDALONE=!net.minecraftforge.fml.ModList.get().isLoaded("swplanets");
    private static final ResourceLocation COMPANION=texture("twin_sun");
    private static final ResourceLocation CHALK=texture("chalk_moon"), ICE=texture("ice_moon"),
            EMBER=texture("ember_moon"), JADE=texture("jade_moon"),
            YAVIN=texture("yavin"), GIANT=texture("banded_giant"), AMBER=texture("amber_giant");

    @SubscribeEvent public static void sky(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_SKY) return;
        var mc=Minecraft.getInstance();
        var world=PlanetProfile.of(mc.level);
        var camera=event.getCamera();
        var id=mc.level.dimension().location();
        boolean vault=id.equals(StorySite.VAULT), eclipse=id.equals(StorySite.ECLIPSE);
        boolean furnace=id.equals(StorySite.MUSTAFAR);
        if (world==null && !vault && !eclipse && !furnace || world==PlanetProfile.KAMINO || world==PlanetProfile.VENUS || camera.getFluidInCamera()!=FogType.NONE
                || camera.getEntity() instanceof LivingEntity e && (e.hasEffect(MobEffects.BLINDNESS)
                || e.hasEffect(MobEffects.DARKNESS))) return;
        var level=mc.level;
        float part=event.getPartialTick(), light=level.getSkyDarken(part);
        float opacity=(.93f-.5f*light)*(1-.85f*level.getRainLevel(part));
        float drift=8*Mth.sin(level.getTimeOfDay(part)*Mth.TWO_PI);
        var sky=event.getPoseStack();
        float start=RenderSystem.getShaderFogStart(),end=RenderSystem.getShaderFogEnd();
        try {
            RenderSystem.setShaderFogStart(4096);
            RenderSystem.setShaderFogEnd(8192);
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            if (vault) {
                body(sky,GIANT,137,22,23,-28,.91f);
                body(sky,ICE,210,13,8,17,.88f);
                rings(sky,.6f);
                return;
            }
            if (eclipse || furnace) {
                body(sky,eclipse ? EMBER : AMBER,eclipse ? 90 : 154,16,eclipse ? 48 : 24,25,.93f);
                return;
            }
            switch (world) {
                case GEONOSIS -> rings(sky,opacity);
                case YAVIN -> {
                    body(sky,YAVIN,199+drift,32,23,-16,.94f-.44f*level.getRainLevel(part));
                    body(sky,CHALK,164+drift,29,3,-9,opacity);
                    body(sky,ICE,229+drift,40,1.7f,-12,opacity);
                }
                case ENDOR -> body(sky,GIANT,201+drift,27,23,-21,opacity);
                case DATHOMIR -> {
                    body(sky,JADE,158+drift,29,13,12,opacity);
                    body(sky,EMBER,181+drift,19,4,-12,opacity);
                }
                case MORABAND -> body(sky,EMBER,204+drift,25,15,18,opacity);
                case MANDALORE -> body(sky,CHALK,156+drift,23,9,-8,opacity);
                case ILUM -> body(sky,ICE,202+drift,31,12,-28,opacity);
                case BESPIN -> body(sky,ICE,162+drift,18,6,26,opacity);
                case NABOO -> {
                    body(sky,CHALK,204+drift,26,6,12,opacity);
                    body(sky,ICE,218+drift,33,2.4f,-17,opacity);
                }
                case TATOOINE -> {
                    // With the expansion installed TwinSuns already separates its two native suns.
                    if (STANDALONE) {
                        sky.pushPose();
                        sky.mulPose(Axis.YP.rotationDegrees(-90));
                        sky.mulPose(Axis.XP.rotationDegrees(level.getTimeOfDay(part)*360-7));
                        sky.mulPose(Axis.ZP.rotationDegrees(12));
                        body(sky,COMPANION,0,90,14,0,1-level.getRainLevel(part));
                        sky.popPose();
                    }
                    body(sky,CHALK,152+drift,22,5,25,opacity*.82f);
                    body(sky,ICE,165+drift,28,2.8f,20,opacity*.76f);
                }
                case HOTH -> body(sky,CHALK,212+drift,16,7,-10,opacity);
                case MUSTAFAR -> body(sky,AMBER,199+drift,29,20,20,opacity);
                case CORUSCANT -> body(sky,ICE,121+drift,39,6,19,opacity*.8f);
                case MOON, MERCURY, MARS, GLACIO -> debris(sky,level.getGameTime(),part,world);
                default -> {} // Leave the storm ceiling and Ad Astra's own celestial maps alone.
            }
        } finally {
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.setShaderFogStart(start);
            RenderSystem.setShaderFogEnd(end);
        }
    }

    private static void body(PoseStack pose,ResourceLocation image,float bearing,float altitude,
                             float radius,float tilt,float alpha) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(bearing));
        pose.mulPose(Axis.XP.rotationDegrees(-altitude));
        pose.translate(0,0,95);
        pose.mulPose(Axis.ZP.rotationDegrees(tilt));
        float r=95*(float)Math.tan(radius*Mth.DEG_TO_RAD);
        Matrix4f m=pose.last().pose();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0,image);
        var b=Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
        b.vertex(m,-r,-r,0).uv(1,1).color(1f,1f,1f,alpha).endVertex();
        b.vertex(m,-r,r,0).uv(1,0).color(1f,1f,1f,alpha).endVertex();
        b.vertex(m,r,r,0).uv(0,0).color(1f,1f,1f,alpha).endVertex();
        b.vertex(m,r,-r,0).uv(0,1).color(1f,1f,1f,alpha).endVertex();
        BufferUploader.drawWithShader(b.end());
        pose.popPose();
    }

    // A short train of sunlit fragments. No explosion, server entity or gameplay hit.
    private static void debris(PoseStack sky,long ticks,float partial,PlanetProfile surface) {
        long period=surface==PlanetProfile.MERCURY ? 380 : 690;
        float age=(ticks%period)+partial;
        if (age>75) return;
        sky.pushPose();
        sky.mulPose(Axis.YP.rotationDegrees((ticks/period*137+surface.ordinal()*29)%360));
        sky.mulPose(Axis.XP.rotationDegrees(-36));
        sky.mulPose(Axis.ZP.rotationDegrees(-22));
        var m=sky.last().pose();
        var b=Tesselator.getInstance().getBuilder();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        for (int i=0;i<4;i++) {
            float u=(age-i*6)/57;
            if (u<=0 || u>=1) continue;
            float x=125*u-62, y=i*1.3f;
            float a=Mth.sin(u*Mth.PI)*(i==0?.94f:.51f);
            float size=i==0?.16f:.08f;
            b.vertex(m,x-17,y,90).color(.42f,.7f,1f,0f).endVertex();
            b.vertex(m,x-17,y+size,90).color(.42f,.7f,1f,0f).endVertex();
            b.vertex(m,x,y+size,90).color(1f,.96f,.81f,a).endVertex();
            b.vertex(m,x,y-size,90).color(1f,.96f,.81f,a).endVertex();
        }
        BufferUploader.drawWithShader(b.end());
        sky.popPose();
    }

    // Project concentric orbital bands from a point below the equator. Opposite ends meet the horizon.
    private static void rings(PoseStack pose,float opacity) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(24));
        pose.mulPose(Axis.ZP.rotationDegrees(19));
        Matrix4f m=pose.last().pose();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var b=Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        for (int j=0;j<42;j++) {
            if (j==6 || j==7 || j==29 || j==30 || j==35) continue;
            float band=.43f+.21f*Mth.sin(j*1.7f)+.14f*Mth.sin(j*.43f);
            float a=opacity*band*Math.min(1,Math.min(j+1,42-j)/5f);
            for (int i=0;i<48;i++) {
                float t=i*Mth.PI/48;
                ringPoint(b,m,t,j,a);
                ringPoint(b,m,t,j+1,a);
                ringPoint(b,m,t+Mth.PI/48,j+1,a);
                ringPoint(b,m,t+Mth.PI/48,j,a);
            }
        }
        BufferUploader.drawWithShader(b.end());
        pose.popPose();
    }

    private static void ringPoint(BufferBuilder b,Matrix4f m,float t,int j,float alpha) {
        float height=(.43f+.0065f*j)*Mth.sin(t);
        float side=Mth.sqrt(1-height*height);
        b.vertex(m,90*side*Mth.cos(t),90*height,-90*side*Mth.sin(t))
                .color(1f,.81f,.62f,alpha*Mth.sin(t)).endVertex();
    }
}
