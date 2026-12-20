package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.Starship;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** The item and exterior share one model. The opaque glazing is replaced by the cabin from a seat. */
final class TernModel {
    static final ResourceLocation HULL = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "item/tern_shuttle");
    static final ResourceLocation CABIN = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "entity/tern_cabin");

    static void draw(Starship ship, PoseStack pose, MultiBufferSource buffers, int light, float wear, float pulse, boolean inside) {
        pose.pushPose();
        pose.translate(-6, -4.4, -6);
        pose.scale(12, 12, 12);
        mesh(HULL, pose, buffers, light, wear, pulse, inside, false);
        if (inside) mesh(CABIN, pose, buffers, LightTexture.pack(13, LightTexture.sky(light)), 1, 0, true,
                ship.getControllingPassenger() == Minecraft.getInstance().getCameraEntity() && ship.aisle < 1.1f);
        pose.popPose();
        if (inside) instruments(ship, pose, buffers);
    }

    private static void mesh(ResourceLocation id, PoseStack pose, MultiBufferSource buffers, int light,
                             float wear, float pulse, boolean inside, boolean pilot) {
        var model = Minecraft.getInstance().getModelManager().getModel(id);
        var out = buffers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        for (var face : model.getQuads(null, null, RandomSource.create(0))) {
            // Material ids are assigned by tools/gen_tern.py.
            int material = face.getTintIndex();
            if (inside && material == 1 || pilot && material == 4) continue;
            float shade = material == 3 ? .6f + .4f * pulse : material == 2 ? 1 : wear;
            out.putBulkData(pose.last(), face, shade, shade, shade,
                    material == 2 || material == 3 ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY);
        }
    }

    private static void instruments(Starship ship, PoseStack pose, MultiBufferSource buffers) {
        var font = Minecraft.getInstance().font;
        long speed = Math.round(ship.position().distanceTo(new Vec3(ship.xo, ship.yo, ship.zo)) * 20);
        pose.pushPose();
        pose.translate(0, 1.785, 3.441);
        pose.scale(-.0075f, -.0075f, .0075f);
        String[] data = {speed + " m/s", "Y " + Mth.floor(ship.getY()), (ship.driveStatus() & 127) + "%"};
        for (int i = 0; i < data.length; i++) {
            String text = data[i];
            font.drawInBatch(text, (i - 1) * 48 - font.width(text) / 2f, 0, i == 2 ? 0xffffbf61 : 0xff86faff,
                    false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
    }

    private TernModel() {}
}
