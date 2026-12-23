package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.bounty.BountyActor;
import com.pinnacle.pop.fleet.CloneCrew;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.racing.Pod;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Locale;

/** Datapad typography and close-range identification without overhead placards. */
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

    @SubscribeEvent public static void label(RenderNameTagEvent event) {
        var actor = event.getEntity();
        if (!actor.hasCustomName()) return;
        // Old saves still carry CustomNameVisible. Some renderers also use that flag
        // to select officer armor and pod pilots, so only suppress the text pass.
        if (actor instanceof Pod && actor.isCustomNameVisible()
                || actor instanceof Mob && (actor.isCustomNameVisible() || civilian(actor))
                && PinnacleOfPower.MODID.equals(actor.getType().builtInRegistryHolder().key().location().getNamespace())) {
            event.setResult(Event.Result.DENY);
        }
    }

    private static boolean civilian(Entity actor) {
        return actor instanceof Inhabitant local && local.kind.citizen()
                || actor instanceof CloneCrew || actor instanceof BountyActor broker && broker.broker();
    }

    @SubscribeEvent public static void identify(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.options.hideGui || mc.options.renderDebug
                || !mc.player.isAlive() || mc.player.isSpectator() || mc.player.isPassenger()
                || !(mc.hitResult instanceof EntityHitResult hit)) return;
        var actor = hit.getEntity();
        if (!civilian(actor) || !actor.hasCustomName() || !actor.isAlive() || actor.isInvisibleTo(mc.player)
                || hit.getLocation().distanceToSqr(mc.player.getEyePosition()) > 16) return;
        int width = event.getWindow().getGuiScaledWidth();
        int height = event.getWindow().getGuiScaledHeight();
        String name = ChatFormatting.stripFormatting(actor.getCustomName().getString());
        if (name == null || name.isBlank()) return;
        event.getGuiGraphics().drawCenteredString(mc.font, mc.font.plainSubstrByWidth(name, width - 16),
                width / 2, height - 84, 0xFFE1DBCC);
    }

    private Wayfinder() {}
}
