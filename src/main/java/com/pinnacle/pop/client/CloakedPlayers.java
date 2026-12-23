package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/** Players hidden by Shadow Cloak. The synced invisibility flag ends the effect early when they strike. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class CloakedPlayers {
    private static final Map<Integer,Long> UNTIL=new HashMap<>();

    public static void hide(int id,int ticks) {
        var level=Minecraft.getInstance().level;
        if (level!=null) UNTIL.put(id,level.getGameTime()+ticks);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void render(RenderPlayerEvent.Pre e) {
        var p=e.getEntity();
        Long until=UNTIL.get(p.getId());
        // A short grace covers the invisibility flag arriving after the effect packet.
        if (until!=null && p.level().getGameTime()<until && p.isInvisible()) e.setCanceled(true);
    }

    private CloakedPlayers() {}
}
