package com.pinnacle.pop.holonet;

import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import static com.pinnacle.pop.holonet.Dockwire.*;
import static com.pinnacle.pop.mmo.GalacticFaction.*;

/** A public concession runs for a trading day. A pilot's sealed consignment keeps its signed quote. */
final class Manifest extends SavedData {
    private final CompoundTag concessions;
    Manifest(CompoundTag tag) { concessions=tag.getCompound("markets"); }
    @Override public CompoundTag save(CompoundTag tag) {
        tag.put("markets",concessions.copy());
        return tag;
    }
    static Manifest get(net.minecraft.server.level.ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Manifest::new,
                ()->new Manifest(new CompoundTag()),"pop_concessions");
    }
    static void publish(ServerPlayer p,Port port,boolean crimson) {
        var market=get(p.serverLevel());
        var tag=market.concessions;
        if (tag.getLong(port.name())>day(p)) return;
        tag.putLong(port.name(),day(p)+1);
        tag.putBoolean(port.name()+"Crimson",crimson);
        market.setDirty();
        HoloNet.file(p.serverLevel(),p.getScoreboardName(),port.title+" berth reopened",
                crimson?"Crimson takes the berth":"The union holds the line",
                p.getScoreboardName()+" cleared "+port.market().name()+". "+
                (crimson?"Crimson buyers have secured the next shift. Their contacts get 22% off local goods."
                        :"A union charter cuts the local shelf price by 12% for everyone until the next trading day."));
    }
    static boolean contact(ServerPlayer p,boolean crimson) {
        return GalacticProfile.reputation(p,crimson?CRIMSON_SYNDICATE:GALACTIC_AUTHORITY)>=35;
    }
    static String terms(ServerPlayer p,Port port) {
        var tag=get(p.serverLevel()).concessions;
        if (tag.getLong(port.name())<=day(p)) return "Union cuts local stock 12% for all. Crimson cuts 22% for contacts with standing 35.";
        return tag.getBoolean(port.name()+"Crimson")?"Crimson already controls this shift.":"The union already holds this shift.";
    }
    static int discount(ServerPlayer p) {
        var port=Port.here(p.level());
        if (port==null || com.pinnacle.pop.city.NightLine.shop(p)!=null) return 0;
        var tag=get(p.serverLevel()).concessions;
        if (tag.getLong(port.name())<=day(p)) return 0;
        return tag.getBoolean(port.name()+"Crimson") ? contact(p,true)?22:0 : 12;
    }
    record Quote(Port from,Port to,int cost,int pay,boolean crimson) {
        String summary() {
            return (crimson?"Unmarked ":"")+from.goods+" • "+from.title+" → "+to.title+
                    ". Load for "+cost+" cr. Buyer pays "+pay+" cr on arrival, before travel costs.";
        }
    }

    static Quote quote(ServerPlayer p,Port origin,boolean crimson) {
        if (origin==null || !atDock(p,origin) || cargo(p)!=null || data(p).getLong("shipped"+origin.name())>day(p)
                || crimson && !contact(p,true)) return null;
        var ports=Port.values();
        long index=day(p)+origin.ordinal()*3L+(crimson?2:0);
        for (int i=0;i<ports.length;i++) {
            var target=ports[Math.floorMod(index+i+1,ports.length)];
            if (target==origin || Galaxy.destination(p.server,target.world)==null) continue;
            int cost=(crimson?185:70)+Math.floorMod(index*13,6)*10;
            int fee=(crimson?435:320)+Math.floorMod(index*17,5)*20;
            if (!crimson && contact(p,false)) fee+=45;
            if (Shipmates.present(p,Shipmates.Mate.NIX)) fee+=Shipmates.loyal(p)?75:35;
            return new Quote(origin,target,cost,cost+fee,crimson);
        }
        return null;
    }
    static Quote cargo(ServerPlayer p) {
        var tag=data(p).getCompound("cargo");
        var from=Port.read(tag.getString("from"));
        var to=Port.read(tag.getString("to"));
        if (from==null || to==null) return null;
        return new Quote(from,to,tag.getInt("cost"),tag.getInt("pay"),tag.getBoolean("crimson"));
    }
    static void load(ServerPlayer p,Quote signed) {
        if (signed==null || !signed.equals(quote(p,signed.from,signed.crimson))) {
            message(p,"Quote changed. Reopen freight for current terms.");return;
        }
        if (!Credits.spend(p,signed.cost)) { message(p,"Insufficient credits. No cargo loaded.");return; }
        var tag=new CompoundTag();
        tag.putString("from",signed.from.name());
        tag.putString("to",signed.to.name());
        tag.putInt("cost",signed.cost);
        tag.putInt("pay",signed.pay);
        tag.putBoolean("crimson",signed.crimson);
        data(p).put("cargo",tag);
        data(p).putLong("shipped"+signed.from.name(),day(p)+1);
        message(p,"Cargo sealed. Fly to "+signed.to.market().name()+" and open Dockwire on foot.");
    }
    static void unload(ServerPlayer p) {
        var q=cargo(p);
        if (q==null || !atDock(p,q.to)) return;
        if (q.pay>Credits.MAX-Credits.get(p)) { message(p,"Make room in your account first.");return; }
        data(p).remove("cargo");
        data(p).putInt("runs",data(p).getInt("runs")+1);
        Credits.add(p,q.pay);
        GalacticLevel.award(p,40);
        GalacticProfile.addReputation(p,q.crimson?CRIMSON_SYNDICATE:GALACTIC_AUTHORITY,25,"Cargo delivered");
        Shipmates.bond(p,q.crimson);
        Quests.refresh(p);
        message(p,q.to.market().name()+" • Cargo received. +"+q.pay+" cr • +40 XP");
    }
}
