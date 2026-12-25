package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.entity.Starship;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.registries.ForgeRegistries;

/** Fly the inventory mesh. tools/fighterkit.py assigns the material and moving-part indices. */
final class FighterModel {
    static void draw(Starship ship, PoseStack pose, MultiBufferSource buffers, int light,
                     float wear, float power, float pulse, float partial, boolean inside) {
        var item = ForgeRegistries.ITEMS.getValue(ship.model().item);
        var model = Minecraft.getInstance().getItemRenderer().getItemModelShaper().getItemModel(item);
        var out = buffers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        float fold = (float)(1 - Mth.smoothstep(Mth.clamp((power - .21f) / .6f, 0, 1)));
        float retract = (float)Mth.smoothstep(Mth.clamp((power - .24f) / .42f, 0, 1));
        float charge = ship.jumpTicks() == 0 ? 0 : (Starship.JUMP_TICKS - ship.jumpTicks() + partial) / Starship.JUMP_TICKS;
        pose.pushPose();
        int part = 0;
        origin(pose);
        for (var face : model.getQuads(null, null, RandomSource.create(0))) {
            int group = face.getTintIndex();
            if (inside && (group == 1 || group == 4)) continue;
            if (group == 9 && retract == 1) continue;
            // Baked faces for each moving assembly are contiguous in the generated mesh.
            int next = group >= 5 && group <= 9 ? group : 0;
            if (part != next) {
                pose.popPose();
                pose.pushPose();
                part = next;
                if (part == 9) {
                    // Telescope the landing struts into the belly.
                    pose.translate(0, .9f * retract, 0);
                    pose.scale(1, 1 - .9f * retract, 1);
                } else if (part != 0) foil(pose, part - 5, fold);
                origin(pose);
            }
            float shade = wear;
            int brightness = light;
            if (group == 2 || group == 3) {
                shade = group == 2 ? 1 : .38f + .62f * pulse;
                brightness = LightTexture.FULL_BRIGHT;
            } else if (group >= 10 && group < 26) {
                // Two wavefronts race from the lower coupling to the crown over the actual jump countdown.
                int step = Math.abs(group - 18);
                shade = .12f + .88f * Mth.clamp(charge * 10 - step, 0, 1);
                brightness = LightTexture.FULL_BRIGHT;
            }
            out.putBulkData(pose.last(), face, shade, shade, shade, brightness, OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
    }

    private static void origin(PoseStack pose) {
        pose.translate(-8, -6, -8);
        pose.scale(16, 16, 16);
    }

    /** The baked vanes are fully deployed. Nest them above and below the fixed wings at idle. */
    private static void foil(PoseStack pose, int index, float fold) {
        int side = index < 2 ? -1 : 1, vertical = (index & 1) == 0 ? -1 : 1;
        pose.translate(side * 2.335, 1.56 + vertical * .17 * fold, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(-side * vertical * 17.5f * fold));
        pose.translate(-side * 2.335, -1.56, 0);
    }

    private FighterModel() {}
}
