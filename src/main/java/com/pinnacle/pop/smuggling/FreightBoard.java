package com.pinnacle.pop.smuggling;

import com.pinnacle.pop.net.SpicePacket.Offer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Arrays;
import java.util.List;

/** Six shared lots per ten-minute trading period. The price on a booked lot never changes. */
final class FreightBoard extends SavedData {
    static final int PERIOD = 12000;
    private static final String[] NAMES = {"Velvet Comet","Red Horizon","Glass Orchid","Violet Tide",
            "Ghost Lantern","Amber Eclipse","Starling","Twin Moons","Ivory Current","Sable Dawn","Lost Signal"};
    private long shift = -1;
    private final int[] bookings = new int[6], alerts = new int[2];

    static FreightBoard get(MinecraftServer server,long now) {
        var board=server.overworld().getDataStorage().computeIfAbsent(FreightBoard::load,FreightBoard::new,"pop_spice_board");
        if (board.shift!=now/PERIOD) {
            board.shift=now/PERIOD;
            Arrays.fill(board.bookings,0);
            Arrays.fill(board.alerts,0);
            board.setDirty();
        }
        return board;
    }

    private static FreightBoard load(CompoundTag tag) {
        var board=new FreightBoard();
        board.shift=tag.getLong("shift");
        int[] lots=tag.getIntArray("bookings"), heat=tag.getIntArray("alerts");
        System.arraycopy(lots,0,board.bookings,0,Math.min(lots.length,6));
        System.arraycopy(heat,0,board.alerts,0,Math.min(heat.length,2));
        return board;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        tag.putLong("shift",shift);
        tag.putIntArray("bookings",bookings.clone());
        tag.putIntArray("alerts",alerts.clone());
        return tag;
    }

    private int slot(boolean toCapital,int tier) { return (toCapital ? 0 : 3)+tier; }

    /** A runner can claim each listing once, even if they abandon a shipment. */
    private Offer offer(CompoundTag player,boolean toCapital,int tier) {
        int slot=slot(toCapital,tier);
        boolean claimed=player.getLong("shift")==shift && (player.getInt("tickets") & (1<<slot))!=0;
        int seats=claimed ? 0 : Math.max(0,8-2*tier-bookings[slot]);
        int name=Math.floorMod(shift*5+slot*3,NAMES.length);
        int units=3+tier*4+name%3;
        int fee=450+units*86+tier*180+heat(toCapital)*12;
        return new Offer(NAMES[name],units,fee,900-300*tier,seats);
    }

    List<Offer> offers(CompoundTag player,boolean toCapital) {
        return List.of(offer(player,toCapital,0),offer(player,toCapital,1),offer(player,toCapital,2));
    }

    Offer reserve(CompoundTag player,boolean toCapital,int tier) {
        if (tier<0 || tier>=3) return null;
        var offer=offer(player,toCapital,tier);
        if (offer.slots()==0) return null;
        if (player.getLong("shift")!=shift) {
            player.putLong("shift",shift);
            player.putInt("tickets",0);
        }
        int slot=slot(toCapital,tier);
        bookings[slot]++;
        player.putInt("tickets",player.getInt("tickets") | (1<<slot));
        setDirty();
        return offer;
    }

    int heat(boolean toCapital) { return alerts[toCapital ? 0 : 1]; }

    void alert(boolean toCapital) {
        int i=toCapital ? 0 : 1;
        alerts[i]=Math.min(12,alerts[i]+4);
        setDirty();
    }
}
