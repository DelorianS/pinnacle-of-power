package com.pinnacle.pop.client;

import com.pinnacle.pop.city.NightTrain;
import net.minecraftforge.common.MinecraftForge;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.client.forgeevent.UpdatePlayerMotionEvent;

/** Epic Fight selects SIT for every vehicle, even those with shouldRiderSit() disabled. */
public final class EpicFightTrainCompat {
    private EpicFightTrainCompat() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(EpicFightTrainCompat::onMotion);
    }

    private static void onMotion(UpdatePlayerMotionEvent.BaseLayer event) {
        var player=event.getPlayerPatch().getOriginal();
        if (event.getMotion()==LivingMotions.SIT && player.getVehicle() instanceof NightTrain)
            event.setMotion(player.walkAnimation.speed()>.04f ? LivingMotions.WALK : LivingMotions.IDLE);
    }
}
