package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.bounty.BountyActor;
import com.pinnacle.pop.fleet.CloneCrew;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.Locale;

/** Depth-tested placards for the cast. Retain vanilla labels for players, pets and vehicles. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class Wayfinder {
    private static final ResourceLocation FACE = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "wayfinder");

    enum Seal {
        SUN(0xFFFFCA76), CRYSTAL(0xFF8EEBFF), ECLIPSE(0xFFFF8874),
        SIGHT(0xFFFFAC88), LEAF(0xFF8EF0BC), WING(0xFFC0B4FF);

        final int color;
        final Component glyph;
        Seal(int color) {
            this.color = color;
            glyph = type(Character.toString(0xE010 + ordinal()));
        }
    }

    static Component type(String value) {
        return Component.literal(value.toUpperCase(Locale.ROOT)).withStyle(s -> s.withFont(FACE));
    }

    private static Seal insignia(Entity actor, String name) {
        if (actor instanceof BountyActor) return Seal.SIGHT;
        if (actor instanceof CloneCrew) return Seal.WING;
        if (actor.isCurrentlyGlowing() && actor.isNoGravity()) return Seal.ECLIPSE;
        if (actor.level().dimension().location().equals(TrialGenerator.ILUM) || name.startsWith("Master "))
            return Seal.CRYSTAL;
        return switch (((Inhabitant) actor).kind) {
            case ITHORIAN_BOTANIST -> Seal.LEAF;
            case KESH_COURIER, VEYR_NAVIGATOR -> Seal.WING;
            default -> Seal.SUN;
        };
    }

    @SubscribeEvent public static void label(RenderNameTagEvent e) {
        var actor = e.getEntity();
        if (e.getResult() == Event.Result.DENY || !actor.hasCustomName()
                || !(actor instanceof Inhabitant local && local.kind.citizen()
                || actor instanceof BountyActor || actor instanceof CloneCrew)) return;
        var mc = Minecraft.getInstance();
        boolean focused = mc.crosshairPickEntity == actor;
        boolean show = actor.isCustomNameVisible() || focused || e.getResult() == Event.Result.ALLOW;
        e.setResult(Event.Result.DENY);
        if (!show || !Minecraft.renderNames() || mc.player == null || actor.isInvisibleTo(mc.player)
                || actor.isVehicle() || !actor.isAlive()) return;
        double distance = mc.getEntityRenderDispatcher().distanceToSqr(actor);
        if (distance > 32*32) return;
        String name = ChatFormatting.stripFormatting(e.getContent().getString());
        if (name == null || name.isBlank()) return;
        var seal = insignia(actor, name);
        var label = type(name);
        var font = mc.font;
        float half = (font.width(label) + 24) * .5f;
        float scale = Math.min(.021f, 1.02f / half);
        var pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(0, actor.getBbHeight() + .69, 0);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(-scale, -scale, scale);
        var matrix = pose.last().pose();
        var buffers = e.getMultiBufferSource();
        var bg = buffers.getBuffer(RenderType.textBackground());
        // Clipped corners, a split rail and a separate illuminated insignia.
        band(bg, matrix, -half, half, -7, 7, 0xD0091524);
        band(bg, matrix, -half+2, half-2, -8, -7, 0xCB091524);
        band(bg, matrix, -half+2, -half+15, 7, 8, seal.color);
        band(bg, matrix, -half+17, half-2, 7, 8, focused ? seal.color : 0xA867879A);
        band(bg, matrix, -half+15, -half+16, -4, 4, 0xAC67879A);
        pose.translate(0, 0, -.35);
        font.drawInBatch(seal.glyph, -half+3, -4, seal.color, false, matrix, buffers,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        font.drawInBatch(label, -half+20, -4, focused ? seal.color : 0xFFF3F6EF, false, matrix, buffers,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static void band(VertexConsumer out, Matrix4f m, float x, float r, int y, int b, int color) {
        out.vertex(m,x,y,0).color(color).uv2(LightTexture.FULL_BRIGHT).endVertex();
        out.vertex(m,x,b,0).color(color).uv2(LightTexture.FULL_BRIGHT).endVertex();
        out.vertex(m,r,b,0).color(color).uv2(LightTexture.FULL_BRIGHT).endVertex();
        out.vertex(m,r,y,0).color(color).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }
    private Wayfinder() {}
}
