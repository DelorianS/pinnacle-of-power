package com.pinnacle.pop.bounty;

import com.pinnacle.pop.city.Coruscant;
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
            "Capital concourse",Coruscant.CITY,96,-31,LEGENDARY,3200);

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

    public String planet() { return world.equals(WORLD) ? "Tatooine" : world.equals(Naboo.WORLD) ? "Naboo" : "Coruscant"; }
    public String kind() { return species==null ? "Human" : switch(species) {
        case KESH_COURIER -> "Kesh";
        case SELN_SURVEYOR -> "Seln";
        case VEYR_NAVIGATOR -> "Veyr";
        case VELI_GUIDE -> "Veli";
        default -> species.id;
    }; }
    public int closeRange() { return hard ? 5 : 8; }
    public int sight() { return hard ? 32 : 23; }
    public int bindTicks() { return hard ? 50 : 30; }
    public int minutes() { return hard ? 24 : 12; }
    public static String issuer(boolean hard) { return hard ? "Jabba's palace" : "Gingar"; }
    public static int deskX(boolean hard) { return hard ? EISLEY : EISLEY-16; }
    public static int deskZ(boolean hard) { return hard ? COURT_Z-6 : LATITUDE+25; }
}
