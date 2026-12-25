package com.pinnacle.pop.net;

import com.pinnacle.pop.combat.Momentum;
import com.pinnacle.pop.entity.Rancor;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public enum Maneuver {
    KICK, RIFT, LOCK, CANCEL_SLING, TOGGLE, GRIP_NEAR, GRIP_FAR, GRIP_THROW, SABER_THROW,
    HEAVY, VAULT, LUNGE, DIVE, ROLL_LEFT, ROLL_RIGHT, RETREAT, FINISH, STRIKE_KICK, PUSH_KICK, BACKSPIN, VENT, SNIPE,
    RANCOR_REACH, RANCOR_STOMP;

    static void encode(Maneuver action, FriendlyByteBuf buf) { buf.writeEnum(action); }
    static Maneuver decode(FriendlyByteBuf buf) { return buf.readEnum(Maneuver.class); }

    static void handle(Maneuver action, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var player = ctx.getSender();
            if (player != null && player.isAlive() && !player.isSpectator() && !com.pinnacle.pop.law.Police.detained(player)) {
                if (action == RANCOR_REACH || action == RANCOR_STOMP) {
                    if (player.getVehicle() instanceof Rancor rancor)
                        rancor.riderAttack(player, action == RANCOR_REACH ? Rancor.Attack.REACH : Rancor.Attack.STOMP);
                }
                else if (action == VENT) com.pinnacle.pop.item.BlasterItem.vent(player);
                else if (action == SNIPE) com.pinnacle.pop.item.BlasterItem.snipe(player);
                else if (action == SABER_THROW) com.pinnacle.pop.entity.ReturningSaber.press(player);
                else if (action == GRIP_THROW) com.pinnacle.pop.power.Powers.FORCE_CHOKE.fling(player);
                else if (action == GRIP_NEAR || action == GRIP_FAR) com.pinnacle.pop.power.Powers.FORCE_CHOKE.adjust(player,action == GRIP_NEAR);
                else if (action == TOGGLE) com.pinnacle.pop.item.SaberItem.toggle(player);
                else if (action == CANCEL_SLING) com.pinnacle.pop.power.Powers.FORCE_SLING.cancel(player);
                else if (player.isPassenger()) return;
                else if (action == KICK) {
                    if (!com.pinnacle.pop.trials.JediTrials.leap(player)) Momentum.kick(player);
                }
                else if (action == RIFT) Momentum.release(player);
                else if (action == LOCK) {
                    if (!com.pinnacle.pop.combat.BladeFlurry.press(player)) com.pinnacle.pop.combat.BladeBind.press(player);
                }
                else if (com.pinnacle.pop.compat.Compat.epicFight()) com.pinnacle.pop.compat.SaberFlow.press(player, action);
            }
        });
        ctx.setPacketHandled(true);
    }
}
