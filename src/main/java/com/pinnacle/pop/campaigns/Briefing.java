package com.pinnacle.pop.campaigns;

import com.pinnacle.pop.mmo.GalacticFaction;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.story.Campaign;
import com.pinnacle.pop.trials.JediTrials;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public record Briefing(String name, Condition condition, List<Order> orders) {
    public enum Side {
        REPUBLIC("Republic",0x63DFFF), SEPARATISTS("Separatists",0xFF795E);
        public final String label;
        public final int color;
        Side(String label,int color) { this.label=label; this.color=color; }
        Side opposite() { return this==REPUBLIC ? SEPARATISTS : REPUBLIC; }
    }

    public enum Contract {
        REPUBLIC, SEPARATISTS, FREE, LOCKED;
        public boolean allows(Side side) {
            return this==FREE || (side==Side.REPUBLIC ? this==REPUBLIC : this==SEPARATISTS);
        }
    }

    /** The chosen story career wins over a changeable MMO pledge. */
    public static Contract contract(ServerPlayer p) {
        return switch (Campaign.stage(p)) {
            case INITIATE, PADAWAN, KNIGHT, LIGHT, MASTER -> Contract.REPUBLIC;
            case SITH, HUNTER -> Contract.SEPARATISTS;
            case SMUGGLER -> Contract.FREE;
            case WITCH -> Campaign.sorcery(p) ? Contract.FREE : Contract.LOCKED;
            case LEGACY -> {
                var faction=GalacticProfile.pledged(p);
                if (faction==GalacticFaction.SITH_COVENANT || faction==GalacticFaction.BOUNTY_GUILD)
                    yield Contract.SEPARATISTS;
                if (faction==GalacticFaction.CRIMSON_SYNDICATE) yield Contract.FREE;
                if (faction==GalacticFaction.JEDI_ORDER || faction==GalacticFaction.GALACTIC_AUTHORITY
                        || JediTrials.progress(p)>=JediTrials.Stage.STRIKE.ordinal()) yield Contract.REPUBLIC;
                yield Contract.LOCKED;
            }
            default -> Contract.LOCKED;
        };
    }

    public enum Tier {
        PATROL("Patrol",0,540,135,100),
        ASSAULT("Assault",1,480,225,160),
        SIEGE("Siege",3,420,360,230);
        public final String title;
        public final int wins, seconds, credits, xp;
        Tier(String title,int wins,int seconds,int credits,int xp) {
            this.title=title; this.wins=wins; this.seconds=seconds; this.credits=credits; this.xp=xp;
        }
    }

    public enum Condition {
        BARRAGE("Orbital fire","Leave the red strike circles before impact."),
        VANGUARD("Shock troops","Armored gunners hold every position."),
        CROSSFIRE("Crossfire","Sharpshooters cover the approaches."),
        RESERVES("Hot pursuit","Each capture draws a counterattack.");
        public final String title, hint;
        Condition(String title,String hint) { this.title=title; this.hint=hint; }
    }

    public enum Order {
        RELAY("Comms relay","Sneak inside the ring for 3s","Scramble all hostile rifles"),
        BATTERY("Flak battery","Eliminate the gunner in gold","Call in a relief squad"),
        BEACON("Landing zone","Hold the ring for 15s","Restore squad health"),
        BUNKER("Forward post","Clear the garrison","Cut the commander's armor"),
        CELL("Power cell","Sneak to take it, return to HQ","Disable command reinforcements"),
        COMMAND("Command","Defeat the commander",""),
        INTEL("Intel","Sneak to recover the cipher",""),
        HQ("Rally","Return the cell here",""),
        PRAXIS("Praxis","Defeat the Praxis duelist",""),
        JEDI("Jedi","Defeat the Jedi duelist","");
        public final String title, task, perk;
        Order(String title,String task,String perk) { this.title=title; this.task=task; this.perk=perk; }
    }

    private static final String[] PREFIX={"Cinder","Violet","Broken","Phantom","Silent","Iron","Crimson","Hollow","Burning","Midnight"};
    private static final String[] CODE={"Sun","Talon","Veil","Comet","Gauntlet","Spire","Meridian","Crown","Eclipse","Echo"};
    public static Briefing roll(long seed) {
        var random=new Random(seed);
        var orders=new ArrayList<>(List.of(Order.RELAY,Order.BATTERY,Order.BEACON,Order.BUNKER,Order.CELL));
        Collections.shuffle(orders,random);
        var conditions=Condition.values();
        return new Briefing(PREFIX[random.nextInt(PREFIX.length)]+" "+CODE[random.nextInt(CODE.length)],
                conditions[random.nextInt(conditions.length)],List.copyOf(orders.subList(0,3)));
    }
}
