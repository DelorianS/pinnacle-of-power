package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.entity.PlasmaBolt;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import team.lodestar.lodestone.registry.client.LodestoneRenderTypeRegistry;
import team.lodestar.lodestone.systems.rendering.VFXBuilders;
import team.lodestar.lodestone.systems.rendering.rendeertype.RenderTypeToken;

public final class BoltRenderer extends EntityRenderer<PlasmaBolt> {
    private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath("pinnacleofpower", "textures/fx/white.png");

    public BoltRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public ResourceLocation getTextureLocation(PlasmaBolt bolt) { return WHITE; }

    // The beam turns edge-on for an incoming shot. Keep the head and a short wake visible.
    public static void trail(PlasmaBolt bolt) {
        Vec3 velocity = bolt.getDeltaMovement();
        var tint = new java.awt.Color(bolt.color());
        for (int i = 0; i < 4; i++) {
            Vec3 at = bolt.position().subtract(velocity.scale(i * .25));
            if (net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(at) < .65) continue;
            com.pinnacle.pop.client.fx.Lode.glow(bolt.level(), at, velocity.scale(.06), tint, tint,
                    .32f + bolt.power() * .13f, 3, .66f);
            com.pinnacle.pop.client.fx.Lode.glow(bolt.level(), at, velocity.scale(.06), java.awt.Color.WHITE, tint,
                    .125f, 2, .94f);
        }
    }

    @Override public void render(PlasmaBolt bolt, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light) {
        Vec3 dir = bolt.getDeltaMovement().normalize();
        if (dir.lengthSqr() < .5) return;
        Vec3 tail = dir.scale(-.92 - bolt.power() * .79);
        var type = LodestoneRenderTypeRegistry.ADDITIVE_TEXTURE.applyAndCache(RenderTypeToken.createCachedToken(WHITE));
        var beam = VFXBuilders.createWorld().replaceBufferSource(buffers).setRenderType(type).setLight(LightTexture.FULL_BRIGHT);
        var pose = ps.last().pose();
        int rgb = bolt.color();
        float size = .056f + .045f * bolt.power();
        beam.setColorRaw((rgb >> 16 & 255)/255f, (rgb >> 8 & 255)/255f, (rgb & 255)/255f);
        beam.setAlpha(.15f).renderBeam(pose, tail.scale(1.54), Vec3.ZERO, size * 3.4f);
        beam.setAlpha(.46f).renderBeam(pose, tail.scale(1.2), Vec3.ZERO, size * 1.62f);
        beam.setAlpha(1).renderBeam(pose, tail, Vec3.ZERO, size);
        beam.setColorRaw(1, 1, 1).renderBeam(pose, tail.scale(.88), Vec3.ZERO, size * .46f);
    }
}
