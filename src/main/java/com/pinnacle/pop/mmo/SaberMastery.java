package com.pinnacle.pop.mmo;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.item.SaberItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/** One player modifier for both hands. The attack attribute also drives Epic Fight's normal cuts. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class SaberMastery {
    private static final UUID SPEED = UUID.fromString("f6471dae-ee16-4dec-b769-cdd5bacebfd0");
    public static final int STEP = 4;

    public static int percent(int level) {
        return Math.min(GalacticLevel.MAX, Math.max(0,level)) / 10 * STEP;
    }

    @SubscribeEvent public static void equipped(LivingEquipmentChangeEvent e) {
        if (e.getSlot()==EquipmentSlot.MAINHAND && e.getEntity() instanceof ServerPlayer p) refresh(p);
    }

    // XP awards and ignition can change without switching inventory slots.
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase==TickEvent.Phase.END && e.player instanceof ServerPlayer p) refresh(p);
    }

    static void refresh(ServerPlayer p) {
        var speed=p.getAttribute(Attributes.ATTACK_SPEED);
        if (speed==null) return;
        var old=speed.getModifier(SPEED);
        int bonus=SaberItem.lit(p.getMainHandItem()) ? percent(GalacticLevel.at(GalacticLevel.total(p)).level()) : 0;
        if (old!=null) {
            if (old.getAmount()==bonus/100d) return;
            speed.removeModifier(SPEED);
        }
        if (bonus>0) speed.addTransientModifier(new AttributeModifier(SPEED,"Saber mastery",bonus/100d,
                AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    private SaberMastery() {}
}
