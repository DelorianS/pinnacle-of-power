package com.pinnacle.pop.bounty;

import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.geonosis.Geonosis;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.mandalore.Mandalore;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.naboo.Naboo;
import net.minecraft.resources.ResourceLocation;

import static com.pinnacle.pop.bounty.BountyRarity.*;
import static com.pinnacle.pop.planet.TatooineTowns.*;

/** Board and server share immutable dossiers. The save contains the signed job ID, never a client price. */
public enum Contract {
    VALE("Nira Vale","A slicer copied the docking ledger. Bring her back for questioning.",null,1,false,false,false,
            "East freight lane",WORLD,EISLEY+42,LATITUDE+8,COMMON,500),
    REED("Tol Reed","The courier sold out a caravan. Recover the route codes alive.",Species.KESH_COURIER,3,false,false,true,
            "Southern gate",WORLD,EISLEY+2,LATITUDE+59,RARE,825),
    VESS("Vess Tano","The mechanic stripped three skiffs. The owners want a confession.",Species.SELN_SURVEYOR,4,false,false,false,
            "West workshops",WORLD,EISLEY-49,LATITUDE+49,UNCOMMON,625),
    RENN("Odo Renn","A dockside gunrunner has a price on his head. Confirm the kill.",null,0,false,true,true,
            "Northern flats",WORLD,EISLEY,LATITUDE-60,UNCOMMON,650),
    SIV("Siv Orra","This raider burned the water convoy. End the raids.",Species.VELI_GUIDE,5,false,true,true,
            "East outskirts",WORLD,EISLEY+60,LATITUDE-16,RARE,850),
    KOR("Dax Kor","A lookout for the wreckers. He bolts when cornered.",Species.KESH_COURIER,1,false,true,false,
            "West freight road",WORLD,EISLEY-58,LATITUDE+8,COMMON,475),

    IRIS("Iris Vant","The auctioneer hid a stolen navicomputer. Jabba wants its location.",null,3,true,false,true,
            "Mos Espa souk",WORLD,ESPA+3,LATITUDE+33,RARE,1650),
    ORUN("Orun Nesh","An informant is about to testify in Theed. Extract them quietly.",Species.VEYR_NAVIGATOR,1,true,false,false,
            "Theed promenade",Naboo.WORLD,0,48,EPIC,2250),
    TALA("Tala Kes","The accountant knows every front company. Deliver her alive.",Species.VELI_GUIDE,2,true,false,true,
            "Capital concourse",Coruscant.CITY,96,26,LEGENDARY,3000),
    JOR("Jor Lann","A rival enforcer collects tribute at the market. Take him out.",Species.SELN_SURVEYOR,0,true,true,true,
            "Mos Espa road",WORLD,ESPA-46,LATITUDE+8,RARE,1550),
    VORA("Vora Linn","A syndicate defector is leaving Theed. Expect Royal Security.",null,4,true,true,true,
            "Royal promenade",Naboo.WORLD,0,58,EPIC,2350),
    TEL("Tel Ravik","A double agent in the capital. Survive the Guard and return with proof.",Species.VEYR_NAVIGATOR,2,true,true,true,
            "Capital concourse",Coruscant.CITY,96,-31,LEGENDARY,3200),

    // Append only. Portraits and journal packets use the contract ordinal.
    PAX("Pax Tillo","A skiff has three owners and one forged ignition key. Find its maker.",Species.RODIAN_MECHANIC,2,false,false,false,
            "South workshops",WORLD,EISLEY-25,LATITUDE+46,UNCOMMON,640),
    URO("Uro Bas","A freight thief sold the same water twice. Bring back the manifest.",Species.AQUALISH_STEVEDORE,4,false,false,true,
            "East loading bay",WORLD,EISLEY+51,LATITUDE+23,RARE,845),
    NEK("Nek Vonn","This pirate broadcasts false landing codes to lure in relief ships.",Species.DUROS_PILOT,1,false,true,true,
            "North beacon",WORLD,EISLEY+25,LATITUDE-50,UNCOMMON,645),
    RIK("Rik Seebo","A hired gun rigged the pit crews’ fuel lines before the race.",Species.RODIAN_MECHANIC,4,false,true,true,
            "West hangars",WORLD,EISLEY-45,LATITUDE-26,RARE,840),

    LIO("Lio Kett","A pilot diverted a full tanker of tibanna. Recover the flight log.",Species.DUROS_PILOT,0,true,false,true,
            "Cloud City docks",Bespin.WORLD,0,536,EPIC,2320),
    TEK("Tek Ralo","A mechanic cut the lift cables. The miners need his access codes.",Species.RODIAN_MECHANIC,0,true,false,true,
            "Mine checkpoint",Kessel.WORLD,0,59,EPIC,2290),
    BRAK("Brak Oss","A pit boss sells prisoners to the arena. Shut down his operation.",Species.AQUALISH_STEVEDORE,0,true,true,true,
            "Arena approach",Geonosis.WORLD,0,129,EPIC,2350),
    YEN("Yen Daro","A raider follows the clan transports home. Stop the next ambush.",Species.DUROS_PILOT,2,true,true,true,
            "Clan approach",Mandalore.WORLD,0,23,EPIC,2310),

    SAI("Sai Venn","A runaway Jedi holds the clan records. Slip behind his saber guard.",Species.DUROS_PILOT,3,true,false,true,
            "Oath road",Mandalore.WORLD,0,26,LEGENDARY,3200),
    GOR("Gor Vesh","The mine warden knows every escape route. Avoid his bursts.",Species.AQUALISH_STEVEDORE,1,true,false,true,
            "Rim gate",Kessel.WORLD,0,57,LEGENDARY,3180),
    KIVA("Kiva Rell","A fallen Jedi hunts the arena survivors. Bait her parry, then fire.",Species.RODIAN_MECHANIC,3,true,true,true,
            "Arena road",Geonosis.WORLD,0,125,LEGENDARY,3200),
    ODAN("Odan Rusk","A corsair seized the tibanna docks. Break sight between bursts.",Species.AQUALISH_STEVEDORE,5,true,true,true,
            "Tibanna bridge",Bespin.WORLD,0,530,LEGENDARY,3150);

    public final String name,brief,site;
    public final Species species;
    public final BountyRarity rarity;
    public final int skin,x,z,price;
    public final boolean hard,kill,armed;
    public final ResourceLocation world;

    Contract(String name,String brief,Species species,int skin,boolean hard,boolean kill,boolean armed,
             String site,ResourceLocation world,int x,int z,BountyRarity rarity,int price) {
        this.name=name;
        this.brief=brief;
        this.species=species;
        this.skin=skin;
        this.hard=hard;
        this.kill=kill;
        this.armed=armed;
        this.site=site;
        this.world=world;
        this.x=x;
        this.z=z;
        this.rarity=rarity;
        this.price=price;
    }

    public String planet() {
        if (world.equals(WORLD)) return "Tatooine";
        if (world.equals(Naboo.WORLD)) return "Naboo";
        if (world.equals(Coruscant.CITY)) return "Coruscant";
        if (world.equals(Bespin.WORLD)) return "Bespin";
        if (world.equals(Kessel.WORLD)) return "Kessel";
        if (world.equals(Mandalore.WORLD)) return "Mandalore";
        if (world.equals(Geonosis.WORLD)) return "Geonosis";
        throw new IllegalStateException("Unknown destination "+world);
    }

    public boolean legendary() { return rarity==LEGENDARY; }
    public boolean jedi() { return this==SAI || this==KIVA; }
    public boolean heavy() { return this==GOR || this==ODAN; }
    public String role() {
        if (jedi()) return "Jedi duelist";
        if (heavy()) return "Heavy gunner";
        if (legendary()) return "Sharpshooter";
        return armed ? "Armed" : "Runner";
    }

    public String kind() { return species==null ? "Human" : switch(species) {
        case RODIAN_MECHANIC -> "Rodian";
        case DUROS_PILOT -> "Duros";
        case AQUALISH_STEVEDORE -> "Aqualish";
        case KESH_COURIER -> "Kesh";
        case SELN_SURVEYOR -> "Seln";
        case VEYR_NAVIGATOR -> "Veyr";
        case VELI_GUIDE -> "Veli";
        default -> species.id;
    }; }
    public int closeRange() { return legendary() ? 4 : hard ? 5 : 8; }
    public int sight() { return hard ? 32 : 23; }
    public int bindTicks() { return legendary() ? 65 : hard ? 50 : 30; }
    public int minutes() { return hard ? 24 : 12; }
    public static String issuer(boolean hard) { return hard ? "Jabba's palace" : "Gingar"; }
    public static int deskX(boolean hard) { return hard ? EISLEY : EISLEY-16; }
    public static int deskZ(boolean hard) { return hard ? COURT_Z-6 : LATITUDE+25; }
}
