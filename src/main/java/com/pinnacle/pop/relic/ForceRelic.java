package com.pinnacle.pop.relic;

import com.pinnacle.pop.quest.Quest;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;

import static com.pinnacle.pop.relic.ForceRelic.Stat.*;

/** Names are save keys, ordinals are only used on the wire. */
public enum ForceRelic {
    WELL("Wellspring",1,VITALITY,1,"Recover 20% more mana from natural regeneration."),
    IRON("Iron Vow",1,ARMOR,1,"Take 8% less damage from hostile mobs."),
    HAWK("Hawk Lens",1,AGILITY,1,"Your blaster bolts deal 10% more damage."),
    EDGE("Kyber Edge",1,POWER,1,"Lit saber strikes deal 10% more damage."),
    TIDE("Rising Tide",1,STABILITY,1,"Each hostile defeat restores 5 mana."),
    STILL("Still Water",1,VITALITY,2,"Stand still on solid ground for 3s to restore 2 mana each second."),

    OPENING("First Light",3,AGILITY,2,"Deal 20% more damage to a hostile at full health."),
    HUNGER("Hungry Star",5,POWER,2,"Defeating a hostile heals half a heart."),
    BULWARK("Siege Glass",7,ARMOR,2,"Take 25% less damage from blaster bolts."),
    HORIZON("Far Horizon",9,STABILITY,2,"Blaster hits from 16+ blocks deal 20% more damage."),
    EMBER("Cinder Heart",11,VITALITY,2,"Below half health, deal 18% more damage to hostiles."),
    SWITCH("Crosscurrent",13,AGILITY,3,"Alternate blaster and lit saber hits on one hostile within 5s for +30% damage and 4 mana."),

    SURGE("Storm Relay",15,POWER,3,"Every third hit on the same hostile within 4s of the last deals 35% more damage."),
    VEIL("Hollow Moon",18,STABILITY,2,"At full health, the first hostile hit deals 30% less damage."),
    REPLY("Riposte",21,AGILITY,3,"Perfect guard primes your next lit saber hit for +45% damage within 4s."),
    SINGULARITY("Void Crystal",24,POWER,3,"Deal 22% more damage to hostiles, but take 15% more damage from them."),
    COMET("Comet Wake",28,STABILITY,2,"A hostile defeat grants Speed II for 4s."),
    SECOND("Second Sun",32,VITALITY,4,"Survive a lethal hostile hit at one heart and gain Resistance II for 4s. Recharges in 90s."),

    CHIME("Ilum Chime",Quest.CALL_OF_KYBER,STABILITY,2,"A perfect guard restores 12 mana."),
    CHAIN("Broken Collar",Quest.PRISON_BREAK,ARMOR,2,"Defeating a hostile removes slowness and weakness and grants Resistance I for 3s."),
    MARK("Guild Cipher",Quest.FIRST_CONTRACT,AGILITY,2,"Hits on hostiles below 30% health deal 25% more damage."),
    CARAPACE("Amber Carapace",Quest.CHITIN_GUARD,ARMOR,2,"Taking a hostile hit grants 2 absorption hearts for 6s. Recharges in 30s."),
    MANDATE("Mandalore’s Oath",Quest.ULTIMATE_DUEL,POWER,3,"A perfect guard primes your next blaster hit for +50% damage within 5s."),
    VAULT("Starlight Prism",Quest.MASTER_OF_DAWN,VITALITY,4,"Three hostile defeats within 12s restore 3 hearts and 25 mana. Then the count resets."),

    WATCH("Sentinel Stone",0,ARMOR,2,"At less than half health, take 15% less damage from hostiles."),
    DAWN("Dawn Shard",0,POWER,2,"At full health, deal 12% more damage to hostiles."),
    WIND("Wind Pearl",0,AGILITY,1,"A perfect guard grants Speed II for 4s."),
    BANE("Bane’s Hunger",0,VITALITY,4,"Below half health, defeating a hostile restores 2 hearts and 10 mana."),
    MANDO("Taung War Drum",0,POWER,4,"A blaster kill primes your next lit saber hit for +60% damage within 8s."),
    ACKLAY("Petranaki Spine",0,STABILITY,3,"A hostile melee hit primes your next strike against that attacker for +40% damage within 5s."),
    LIFELINE("Bell of the Lost",Quest.LOST_FREQUENCY,STABILITY,2,"When wounded, a perfect guard restores 1 heart and 6 mana. Recharges in 12s."),
    CHORUS("Sixteen Voices",Quest.QUIET_MANIFEST,VITALITY,3,"Defeat a hostile within 6s of a perfect guard to gain 2 absorption hearts for 8s. Consumes the echo.");

    public enum Stat {
        VITALITY(Attributes.MAX_HEALTH,2,"+1 heart",0xFFFF958F),
        ARMOR(Attributes.ARMOR,1,"+1 armor",0xFFFFCA77),
        AGILITY(Attributes.MOVEMENT_SPEED,.025,"+2.5% speed",0xFF75E5DB),
        POWER(Attributes.ATTACK_DAMAGE,.5,"+0.5 attack",0xFFCAA0FF),
        STABILITY(Attributes.KNOCKBACK_RESISTANCE,.05,"+5% knockback resist",0xFF8ACBFF);
        final Attribute attribute;
        final double value;
        public final String label;
        public final int color;
        Stat(Attribute attribute,double value,String label,int color) {
            this.attribute=attribute;this.value=value;this.label=label;this.color=color;
        }
    }

    public final String title,effect;
    public final Stat stat;
    public final int level,cost;
    public final Quest quest;
    public static final ForceRelic[] ALL=values();
    ForceRelic(String title,int level,Stat stat,int cost,String effect) {
        this(title,level,null,stat,cost,effect);
    }
    ForceRelic(String title,Quest quest,Stat stat,int cost,String effect) {
        this(title,0,quest,stat,cost,effect);
    }
    ForceRelic(String title,int level,Quest quest,Stat stat,int cost,String effect) {
        this.title=title;this.level=level;this.quest=quest;this.stat=stat;this.cost=cost;this.effect=effect;
    }
    public boolean bossDrop() { return level==0 && quest==null; }
    public String source() {
        if (bossDrop()) return switch(this) {
            case BANE -> "Darth Bane  •  7% signature drop";
            case MANDO -> "Mandalore the Ultimate  •  7% signature drop";
            case ACKLAY -> "Acklay  •  7% signature drop";
            default -> "Boss loot  •  60% for one ordinary relic";
        };
        if (this==VAULT) return "Complete Master of the Dawn or Lord of the Ash";
        return quest==null?"Galactic level "+level:"Complete "+quest.title;
    }
    public int bit() { return 1<<ordinal(); }
    public boolean in(int mask) { return (mask & bit())!=0; }
    public static int slots(int level) { return level>=50?15:3+Math.min(11,level/4); }
    public static int focus(int level) { return 3+level/5; }
    public static int spent(int mask) {
        int sum=0;
        for (var r:ALL) if (r.in(mask)) sum+=r.cost;
        return sum;
    }
}
