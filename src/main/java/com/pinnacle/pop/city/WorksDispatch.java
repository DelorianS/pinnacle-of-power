package com.pinnacle.pop.city;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.space.Credits;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The parcel is a manifest, never a droppable or duplicable inventory item. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class WorksDispatch {
    private static final String JOB = "works_destination", FUND = "works_housing", NEXT = "works_next";
    private static final int PAY = 180, MATCH = 120;

    private static net.minecraft.network.chat.MutableComponent line(String key, Object... args) {
        return Component.translatable("homes.pinnacleofpower."+key,args);
    }

    static int fund(Player player) { return Math.max(0,PowerData.root(player).getInt(FUND)); }

    static void spend(Player player, int amount) {
        PowerData.root(player).putInt(FUND,fund(player)-amount);
    }

    static int destination(Player player) { return PowerData.root(player).getInt(JOB); }

    public static void contact(ServerPlayer p) {
        if (!eligible(p) || p.getY() >= 0) return;
        var data = PowerData.root(p);
        if (destination(p) == 0) {
            long wait = data.getLong(NEXT)-p.level().getGameTime();
            if (wait > 0) {
                p.displayClientMessage(line("restock",(wait+19)/20),true);
                return;
            }
            if (!p.isShiftKeyDown()) {
                p.sendSystemMessage(line("offer",PAY,MATCH).withStyle(ChatFormatting.GOLD));
                return;
            }
            // The far tower always requires crossing at least half the district.
            int lot = p.getZ() >= 0 ? -HomePlan.Z : HomePlan.Z;
            data.putInt(JOB,lot);
            p.sendSystemMessage(line(lot < 0 ? "filters" : "coils").withStyle(ChatFormatting.AQUA));
        }
        p.sendSystemMessage(line("route",destination(p)));
    }

    private static boolean eligible(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !(p instanceof FakePlayer)
                && Coruscant.CITY.equals(p.level().dimension().location()) && !Police.detained(p);
    }

    static void deliver(ServerPlayer p, BlockPos terminal) {
        int lot = destination(p);
        if (lot == 0 || !eligible(p) || p.distanceToSqr(terminal.getCenter()) > 64
                || HomePlan.lot(terminal.getX(),terminal.getZ()) != lot
                || !(p.level().getBlockState(terminal).getBlock() instanceof Furnishings.Terminal)) return;
        for (int[] at : HomePlan.terminals()) {
            if (at[0] != terminal.getX() || at[1] != terminal.getY() || at[2] != terminal.getZ()) continue;
            var data = PowerData.root(p);
            data.remove(JOB);
            data.putLong(NEXT,p.level().getGameTime()+1200);
            int match = Math.min(MATCH,Credits.MAX-fund(p));
            data.putInt(FUND,fund(p)+match);
            int paid = Credits.add(p,PAY);
            GalacticLevel.award(p,15);
            p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP,net.minecraft.sounds.SoundSource.PLAYERS,.8f,1.25f);
            p.sendSystemMessage(line(lot < 0 ? "air" : "light",paid,match).withStyle(ChatFormatting.GREEN));
            return;
        }
    }

    static int cancel(ServerPlayer p) {
        if (destination(p) == 0) return 0;
        PowerData.root(p).remove(JOB);
        p.sendSystemMessage(line("cancelled"));
        return 1;
    }

    @SubscribeEvent public static void clone(PlayerEvent.Clone event) {
        var old = PowerData.root(event.getOriginal());
        var data = PowerData.root(event.getEntity());
        data.putInt(FUND,old.getInt(FUND));
        data.putInt(JOB,old.getInt(JOB));
        data.putLong(NEXT,old.getLong(NEXT));
    }

    @SubscribeEvent public static void guide(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)
                || p.tickCount%140 != 0 || !Coruscant.CITY.equals(p.level().dimension().location())) return;
        int lot = destination(p);
        if (lot == 0) return;
        boolean street = p.getY() < -35;
        boolean works = p.getY() < 34;
        BlockPos stop = street ? nearestLift(p) : new BlockPos(HomePlan.X+(works ? 6 : 3),
                works ? HomePlan.WORKS+2 : HomePlan.LOBBY+2,lot-Integer.signum(lot)*(works ? 2 : 11));
        if (stop == null) {
            p.displayClientMessage(line("findLift",lot),true);
            return;
        }
        int distance = (int)Math.hypot(p.getX()-stop.getX(),p.getZ()-stop.getZ());
        p.displayClientMessage(line(street ? "lift" : "drop",stop.getX(),stop.getZ(),distance)
                .withStyle(ChatFormatting.GOLD),true);
    }

    // Street gates cut off the next block. Send the runner up locally before crossing the district.
    private static BlockPos nearestLift(ServerPlayer p) {
        BlockPos best = null;
        int i = Math.floorDiv(p.getBlockX()+24,48), j = Math.floorDiv(p.getBlockZ()+24,48);
        for (int x=i-1; x<=i+1; x++) for (int z=j-1; z<=j+1; z++) {
            var pad = new BlockPos(48*x+20,-58,48*z);
            if (StreetMarks.capitol(x,z)) pad = new BlockPos(96,-58,p.getZ()<0 ? -26 : 26);
            if (p.level().hasChunkAt(pad) && p.level().getBlockState(pad).is(Coruscant.LIFT.get())
                    && (best==null || pad.distSqr(p.blockPosition()) < best.distSqr(p.blockPosition()))) best=pad;
        }
        return best;
    }

    private WorksDispatch() {}
}
