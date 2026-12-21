package com.pinnacle.pop.compat;

import com.pinnacle.pop.entity.Starship.Hull;
import com.pinnacle.pop.registry.SpaceRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** The expansion owns its items. Only redirect an intentional placement, never spawn a second vehicle. */
@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class ExpansionShips {
    public static Hull hull(ItemStack item) {
        if (item.isEmpty()) return null;
        var id=ForgeRegistries.ITEMS.getKey(item.getItem());
        if (id==null || !id.getNamespace().equals("star_wars_expansion")) return null;
        return switch (id.getPath()) {
            case "x_wing_item" -> Hull.XWING;
            case "tie_fighter_item" -> Hull.TIE;
            case "snowspeeder_item" -> Hull.SNOWSPEEDER;
            default -> null;
        };
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void deploy(PlayerInteractEvent.RightClickBlock event) {
        var hull=hull(event.getItemStack());
        var pilot=event.getEntity();
        if (hull==null || pilot.isSecondaryUseActive() || pilot.isSpectator() || event.getUseItem()==Event.Result.DENY) return;
        var ctx=new UseOnContext(pilot,event.getHand(),event.getHitVec());
        event.setCanceled(true);
        event.setCancellationResult(pilot.mayUseItemAt(event.getPos().relative(ctx.getClickedFace()),ctx.getClickedFace(),event.getItemStack())
                ? SpaceRegistry.deploy(ctx,hull) : InteractionResult.FAIL);
    }

    @SubscribeEvent public static void hint(ItemTooltipEvent event) {
        if (hull(event.getItemStack())!=null) {
            event.getToolTip().add(Component.literal("§bPlace • Pinnacle flight + hangar"));
            event.getToolTip().add(Component.literal("§7Sneak-place • Expansion controls"));
        }
    }
}
