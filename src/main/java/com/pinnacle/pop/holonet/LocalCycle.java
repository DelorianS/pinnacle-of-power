package com.pinnacle.pop.holonet;

import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.planet.TatooineTowns;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Locale;

/** One clock drives the listings, visions, performers and shop prices, even after a time skip. */
public enum LocalCycle {
    RUSH(0,"Shift change","Extra passengers on the Night Line. Keep the centre doors clear."),
    BUSK(3400,"Platform sessions","A touring duo plays outside Dexter’s Diner. Follow the chimes."),
    RAID(9200,"Watch sweep","Inspectors are boarding the Night Line platforms. Active warrants remain in force."),
    MARKET(12800,"After-hours bazaar","Night Line counters cut their asking prices. Look for the gold lights."),
    LAST(21600,"Last orders","The late stalls are packing up. Regular counters stay open."),
    CARAVAN(0,"Water run","Water carriers are walking the south approach into Mos Eisley."),
    STORM(5900,"Sand front","Visibility falling across the Dune Sea. Take cover indoors."),
    BRAWL(11800,"Trouble at the cantina","Two haulers are settling a docking dispute by the east door in Mos Eisley."),
    RETURN(16500,"Outbound caravan","The water train returns to the south gate under cover of night."),
    COURT(0,"Royal procession","The royal household walks the landing avenue in Theed."),
    CONCERT(6400,"Music by the water","Catch the afternoon recital on the Theed port promenade."),
    FESTIVAL(12300,"Festival of lanterns","Theed lights its evening lanterns. Musicians play until curfew."),
    CURFEW(19900,"Palace curfew","The procession has retired. Only the port watch remains."),
    SHIFT(0,"First bell","A fresh ore crew files in from the rim. Keep the lift approach clear."),
    ALARM(8700,"Lockdown drill","Red lamps at the rim. Wardens are testing the sirens at the blue gate."),
    TRANSFER(10100,"Prisoner convoy","A guarded detail is moving from the landing apron to the mine gate."),
    NIGHT(15900,"Graveyard shift","The second ore crew returns to the landing apron.");

    public final int start;
    public final String title,detail;
    LocalCycle(int start,String title,String detail) { this.start=start;this.title=title;this.detail=detail; }

    private static final List<LocalCycle> CITY=List.of(RUSH,BUSK,RAID,MARKET,LAST),
            SANDS=List.of(CARAVAN,STORM,BRAWL,RETURN), THEED=List.of(COURT,CONCERT,FESTIVAL,CURFEW),
            PIT=List.of(SHIFT,ALARM,TRANSFER,NIGHT);

    public static List<LocalCycle> schedule(ResourceLocation id) {
        if (id.equals(Coruscant.CITY)) return CITY;
        if (id.equals(TatooineTowns.WORLD)) return SANDS;
        if (id.equals(Naboo.WORLD)) return THEED;
        if (id.equals(Kessel.WORLD)) return PIT;
        return List.of();
    }

    public static LocalCycle at(Level level,int ahead) {
        return at(level.dimension().location(),level.getDayTime(),ahead);
    }
    public static LocalCycle at(ResourceLocation id,long time,int ahead) {
        var list=schedule(id);
        if (list.isEmpty()) return null;
        int slot=0,day=Math.floorMod(time,24000);
        while (slot+1<list.size() && list.get(slot+1).start<=day) slot++;
        return list.get(Math.floorMod(slot+ahead,list.size()));
    }
    public String hour() {
        return String.format(Locale.ROOT,"%02d:%02d",(6+start/1000)%24,start%1000*60/1000);
    }
}
