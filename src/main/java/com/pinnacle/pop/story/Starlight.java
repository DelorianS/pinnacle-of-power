package com.pinnacle.pop.story;

import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.exile.ExileWorlds;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.trials.Gathering;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;

import java.util.List;

import static com.pinnacle.pop.story.Campaign.*;
import static com.pinnacle.pop.story.Starlight.Beat.*;
import static com.pinnacle.pop.story.Starlight.Kind.*;

/** The two final campaigns share a chart, never a position or a decision belonging to another player.
 * Saves name a beat, so inserting another encounter does not reinterpret an existing save. */
public final class Starlight {
    enum Kind { LINK, PULSE, DUEL, CHOICE, RUN, GUARD, CORE }
    enum Beat {
        CONTACT(112,85,0,LINK,"Meet the Alderaanian convoy"),
        BOMB(132,85,0,PULSE,"Disarm the charge"),
        MARKSMAN(151,85,0,DUEL,"Silence the assassin"),
        AID(151,85,0,CHOICE,"Give Sera your evacuation order"),
        WEST_RUIN(-10,6,LINK,"Read the first stone"),
        EAST_RUIN(10,6,RUN,"Carry the oath across the courtyard"),
        DESERTER(0,0,DUEL,"Face Daren Vos"),
        WARBLADE(0,0,CHOICE,"Settle the fate of the warblade"),
        BOARDERS(0,12,DUEL,"Repel the Praxis boarding party"),
        BULKHEAD(0,-9,GUARD,"Hold the failing bulkhead"),
        BREACH(0,-9,CHOICE,"Give Rook the order"),

        RYN(0,81,0,DUEL,"Defeat Acolyte Ryn"),
        APPRENTICE(0,81,0,CHOICE,"Decide Ryn’s fate"),
        CALL(0,81,0,CHOICE,"Answer Sera’s transmission"),
        PATROL(0,15,DUEL,"Break the Praxis patrol"),
        WEST_FURNACE(-16,0,PULSE,"Vent the west furnace"),
        EAST_FURNACE(16,0,RUN,"Cross the molten trench"),
        LEVIATHAN(0,0,DUEL,"Break Leviathan’s shield"),
        FOUNDRY(0,-16,CHOICE,"Read the mainframe"),
        MASTER(0,12,DUEL,"Hold the hangar against Irin"),
        POD(0,12,CHOICE,"Choose Irin’s fate"),
        USURPER(0,-9,DUEL,"Overthrow Vaelis"),

        MEMORY(-16,0,PULSE,"Tune the blue seal"),
        DEBT(16,0,RUN,"Carry the spark to the amber seal"),
        NAME(0,-16,GUARD,"Ground the violet seal"),
        ASCENDANT(0,0,DUEL,"I  •  Break Vaelis’s guard"),
        STORM(0,0,DUEL,"II  •  Evade the Force storm"),
        OVERLOAD(0,0,DUEL,"III  •  Stop the overload"),
        FRIENDS(0,0,DUEL,"Face Sera and Daren"),
        HEART(0,0,CORE,"Attune the heart"),
        LEGACY(0,0,CHOICE,"Choose what survives");

        final BlockPos pos;
        final Kind kind;
        final String objective;
        Beat(int x,int z,Kind kind,String label) { this(x,97,z,kind,label); }
        Beat(int x,int y,int z,Kind kind,String label) {
            pos=new BlockPos(x,y,z);
            this.kind=kind;
            objective=label;
        }
    }

    private record Mission(Quest quest,BlockPos landing,List<Beat> beats) {
        Mission(Quest quest,int z,Beat... steps) { this(quest,new BlockPos(0,97,z),List.of(steps)); }
    }
    private static final List<Mission> JEDI=List.of(
            new Mission(Quest.ALLIANCES,Coruscant.PORT,List.of(CONTACT,BOMB,MARKSMAN,AID)),
            new Mission(Quest.FALLEN_FRIEND,24,WEST_RUIN,EAST_RUIN,DESERTER,WARBLADE),
            new Mission(Quest.SIEGE,HangarLift.APPROACH,List.of(BOARDERS,BULKHEAD,BREACH)),
            new Mission(Quest.MASTER_OF_DAWN,41,MEMORY,DEBT,NAME,ASCENDANT,STORM,OVERLOAD,HEART),
            new Mission(Quest.A_NEW_DAWN,18,LEGACY));
    private static final List<Mission> SITH=List.of(
            new Mission(Quest.OBSIDIAN,ExileWorlds.landing(ExileWorlds.MORABAND),List.of(RYN,APPRENTICE,CALL)),
            new Mission(Quest.MAGMA,29,PATROL,WEST_FURNACE,EAST_FURNACE,LEVIATHAN,FOUNDRY),
            new Mission(Quest.ECLIPSE,HangarLift.APPROACH,List.of(MASTER,POD,USURPER)),
            new Mission(Quest.LORD_OF_ASH,41,MEMORY,DEBT,NAME,FRIENDS,HEART),
            new Mission(Quest.IRON_CROWN,18,LEGACY));
    private static final String KEY="starlight", END="starlightEnding";
    static final String MEDICS="relief", DAREN="redeemed", IRIN="irinAlive", RYN_ALIVE="apprentice",
            TRACE="trace", LEGION="legion";

    private static List<Mission> route(ServerPlayer p) { return sith(p) ? SITH : JEDI; }
    static boolean eligible(ServerPlayer p) { return stage(p)==Stage.MASTER || sith(p); }
    static boolean begun(ServerPlayer p) { return eligible(p) && data(p).contains(KEY); }
    public static String ending(Player p) { return data(p).getString(END); }
    static boolean chose(ServerPlayer p,String key) { return data(p).getBoolean(key); }
    static boolean quiet(ServerPlayer p) { return p.level().getDifficulty()==Difficulty.PEACEFUL; }
    static boolean trusted(ServerPlayer p) {
        // An old save without the Ilum scene can earn Daren’s trust at the ruins.
        return Gathering.helped(p) || !Gathering.keptShard(p) && data(p).getInt("doubts")<2;
    }
    static boolean practiced(ServerPlayer p) {
        return StoryGuide.finished(p,sith(p) ? Quest.NO_MASTERS : Quest.LINE_OF_BATTLE);
    }

    static Beat beat(ServerPlayer p) {
        if (!eligible(p) || !ending(p).isEmpty()) return null;
        String id=data(p).getString(KEY);
        if (!id.isEmpty()) for (Mission m:route(p)) for (Beat b:m.beats) if (b.name().equals(id)) return b;
        return route(p).get(0).beats.get(0);
    }
    private static Mission chapter(ServerPlayer p,Beat step) {
        for (var m:route(p)) if (m.beats.contains(step)) return m;
        throw new IllegalStateException("Invalid Starlight checkpoint: "+step);
    }
    public static Quest mission(ServerPlayer p) {
        Beat b=beat(p);
        return b==null ? null : chapter(p,b).quest;
    }
    /** Progress is monotone even when a patrol was bypassed by tracing the signal. */
    public static int progress(ServerPlayer p,int index) {
        if (!begun(p)) return 0;
        var list=route(p);
        Beat b=beat(p);
        int now=b==null ? list.size() : list.indexOf(chapter(p,b));
        return now>index ? list.get(index).beats.size() : now==index ? list.get(index).beats.indexOf(b) : 0;
    }

    public static BlockPos target(ServerPlayer p) { return StarlightEncounter.waypoint(p,beat(p)); }
    static boolean here(ServerPlayer p,Beat b) {
        return !tombVisit(p) && at(p,chapter(p,b).quest.place.world());
    }
    static boolean present(ServerPlayer p,Beat b) {
        return here(p,b) && b.pos.closerToCenterThan(p.position(),5)
                && !p.isPassenger() && !p.isSleeping() && p.isAlive() && !p.isSpectator();
    }
    public static String task(ServerPlayer p) {
        Beat b=beat(p);
        if (b==null) return "";
        if (!begun(p) || !here(p,b)) return "Open Story  •  "+mission(p).place.planet()+"  /  "+b.objective;
        if (HangarLift.onRoof(p)) return "Flight deck  •  Take the lift at X 0 Z 26 down to the hangar";
        if (b.kind==RUN && !target(p).equals(b.pos)) return "Relight the spark  •  "+target(p).getX()+", "+target(p).getZ();
        String instruction=switch(b.kind) {
            case CHOICE -> "Open Story";
            case DUEL -> quiet(p) ? "Release Sneak on gold" :
                    b==LEVIATHAN ? "Use the Force or wait for the vent" :
                    b==OVERLOAD ? "Jump the wave" : b==STORM ? "Dodge red circles" : "Fight";
            case RUN -> "Run to the light";
            case LINK -> "Hold Sneak";
            case PULSE -> "Hold Sneak, release on gold";
            case GUARD -> "Hold Sneak, jump the red wave";
            case CORE -> sith(p) ? "Hold Sneak to ignite" : "Hold Sneak to purify";
        };
        return b.objective+"  •  "+instruction+"  •  "+b.pos.getX()+", "+b.pos.getZ();
    }

    static void travel(ServerPlayer p) {
        Beat b=beat(p);
        if (b==null || tombVisit(p)) return;
        var m=chapter(p,b);
        if (!passage(p,m.quest.place.world(),m.landing)) return;
        data(p).putString(KEY,b.name());
        Quests.refresh(p);
        Quests.track(p,m.quest);
        title(p,m.quest.title,m.quest.place.planet()+"  /  "+b.objective);
        StarlightPages.say(p,b);
    }

    static void decide(ServerPlayer p,boolean first) {
        Beat b=beat(p);
        if (!begun(p) || b==null || b.kind!=CHOICE || !present(p,b)) return;
        String key=switch (b) {
            case AID -> MEDICS;
            case WARBLADE -> DAREN;
            case BREACH, POD -> IRIN;
            case APPRENTICE -> RYN_ALIVE;
            case CALL -> TRACE;
            case FOUNDRY -> LEGION;
            default -> "";
        };
        if (b==LEGACY) {
            String name=sith(p) ? first ? "Rival to the Empire" : "The Hidden Hand"
                    : first ? "Voice of the Council" : "The Wayseeker";
            StarlightEncounter.clear(p);
            data(p).putString(END,name);
            com.pinnacle.pop.holonet.HoloNet.vault(p,name);
            PowerData.setSkillPoints(p,PowerData.skillPoints(p)+3);
            PowerManager.sync(p);
            GalacticProfile.syncIdentity(p);
            Quests.refresh(p);
            title(p,name,"Starlight  /  +3 skill points");
            StarlightEncounter.finish(p);
            open(p,0);
            return;
        }
        if (b==WARBLADE && !trusted(p)) first=false;
        data(p).putBoolean(key,first);
        if (b==AID) com.pinnacle.pop.holonet.HoloNet.convoy(p,first);
        advance(p,b);
        if (beat(p).kind==CHOICE || !here(p,beat(p))) open(p,0);
    }

    static void advance(ServerPlayer p,Beat old) {
        if (old!=beat(p) || old==LEGACY || !begun(p) || !here(p,old)) return;
        StarlightEncounter.clear(p);
        var m=chapter(p,old);
        int index=m.beats.indexOf(old)+1;
        boolean next=index==m.beats.size();
        Beat b=next ? route(p).get(route(p).indexOf(m)+1).beats.get(0) : m.beats.get(index);
        if (b==PATROL && chose(p,TRACE)) b=WEST_FURNACE;
        data(p).putString(KEY,b.name());
        Quests.refresh(p);
        if (next && Quests.tracked(p)==m.quest) Quests.track(p,mission(p));
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.8f,next?.75f:1.3f);
        if (old==USURPER) title(p,"Dark Lord of the Sith","The Eclipse answers to you");
        if (old==HEART) {
            title(p,sith(p) ? "Ignition" : "Daybreak","The Starlight Vault");
            StarlightEncounter.finish(p);
        }
        StarlightPages.say(p,b);
        if (b.kind==CHOICE || next) hint(p,"Open /story   •   "+mission(p).title);
    }
    private static void title(ServerPlayer p,String title,String line) {
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(line)));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal((sith(p) ? "§c":"§b")+title)));
    }
    private Starlight() {}
}
