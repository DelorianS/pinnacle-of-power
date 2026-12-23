package com.pinnacle.pop.story;

import com.pinnacle.pop.bounty.Bounties;
import com.pinnacle.pop.exile.ExileWorlds;
import com.pinnacle.pop.bounty.Contract;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.trials.JediTrials;
import net.minecraft.world.Difficulty;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.smuggling.Smuggling;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

import static com.pinnacle.pop.story.Campaign.*;

/** A read-only cue. Travel, choices and their validation stay in Campaign. */
public record StoryGuide(String title, String task) {
    static final StoryGuide NONE = new StoryGuide("", "");

    static StoryGuide current(ServerPlayer p) {
        if (data(p).contains("course")) {
            var target=net.minecraft.resources.ResourceLocation.tryParse(data(p).getString("course"));
            if (target!=null && !at(p,target))
                return new StoryGuide("Flight plan  /  "+target.getPath().replace('_',' '),"Climb above the roofs • Story → Engage hyperdrive");
        }
        if (tombVisit(p)) {
            if (p.level().getDifficulty()==Difficulty.PEACEFUL)
                return new StoryGuide("The Rule of Two","The spirit sleeps in Peaceful. Open Story to return.");
            if (data(p).getBoolean("baneDefeated"))
                return new StoryGuide("The silent tomb","Resume your journey or touch the rune for a rematch");
            return new StoryGuide("The Rule of Two","North past the gate to 0, 83, -27. Sneak and use the rune empty-handed.");
        }
        var step = stage(p);
        if (Starlight.eligible(p)) {
            if (!Starlight.ending(p).isEmpty()) return NONE;
            if (Starlight.begun(p) || Starlight.practiced(p) || Starlight.quiet(p))
                return new StoryGuide(Starlight.mission(p).title,Starlight.task(p));
        }
        if (needsEscort(step)) {
            if (Bounties.current(p)!=null) return hunt(p);
            if (Smuggling.carrying(p)) return new StoryGuide("Sealed manifest",Smuggling.guide(p).task());
        }
        return switch (step) {
            case CALL -> {
                if (!at(p,TatooineTowns.WORLD) || data(p).getBoolean("arrival"))
                    yield new StoryGuide("Twin Suns", "Chart Tatooine • Fly to Mos Eisley");
                int page = bookmark(p);
                yield new StoryGuide("Twin Suns   " + (page+1) + "/3", switch (page) {
                    case 1 -> "Turn over Jori’s docking token";
                    case 2 -> "Choose the Jedi or run away";
                    default -> "Hear why Irin came for you";
                });
            }
            case RUNAWAY -> new StoryGuide("Berth Seven", "Choose a life with Ves");
            case INITIATE, PADAWAN -> at(p,TrialGenerator.ILUM) ? NONE :
                    new StoryGuide("Jedi trials", "Open Story and chart Ilum");
            case WITCH, LEGACY -> sorcery(p) ? NONE : p.level().dimension()==ExileWorlds.DATHOMIR
                    ? new StoryGuide("Veil tree",Visions.directions(p))
                    : step==Stage.WITCH ? new StoryGuide("Veil tree","Return to Dathomir") : NONE;
            case HUNTER -> hunt(p);
            case SMUGGLER -> {
                int count=jobs(p);
                if (count>=3) yield NONE;
                var freight=Smuggling.guide(p);
                String task=freight.task();
                if (!at(p,freight.world()))
                    task="Pilot your Wayfarer to Naboo and find the Theed fixer";
                yield new StoryGuide("Deliveries   "+count+"/3",task);
            }
            case KNIGHT -> {
                var mission=Shatterpoint.mission(p);
                if (mission!=null) yield new StoryGuide(mission.title,Shatterpoint.task(p,mission));
                yield new StoryGuide("The Ashen Gate",
                    p.level().dimension()!=ExileWorlds.MORABAND ? "Chart Moraband with Jori’s token"
                    : echoes(p)<3 ? Visions.directions(p)
                    : Visions.hearSpirits(p) ? "Open Story to answer the spirits" : "Return to the spirits at X 0 Z 0");
            }
            case LIGHT -> {
                if (defended(p)) yield new StoryGuide("The last vigil",at(p,TrialGenerator.ILUM)
                        ? "Hold Sneak for 4 seconds at X 160 Z -26" : "Return to the council on Ilum");
                if (!at(p,TrialGenerator.KAMINO)) yield new StoryGuide("The distress call","Answer Kamino");
                if (p.level().getDifficulty()==Difficulty.PEACEFUL)
                    yield new StoryGuide("Evacuation",Visions.directions(p));
                yield JediTrials.inBattle(p) ? NONE : new StoryGuide("Hold the line","Use the south font at X 0 Z 26");
            }
            case SITH -> {
                Quest next=sithLesson(p);
                yield next==null ? NONE : new StoryGuide(next.title, next==Quest.NO_MASTERS
                        ? "Hunt a duelist or take one post in /campaigns separatists"
                        : next.objective+(next.need>1 ? "   "+Quests.progress(p,next)+"/"+next.need : ""));
            }
            case MASTER -> finished(p,Quest.LINE_OF_BATTLE) ? NONE :
                    new StoryGuide("Line of battle","Win in orbit with /venator board or answer Sera in Story.");
        };
    }

    static boolean finished(ServerPlayer p,Quest q) { return Quests.progress(p,q)>=q.need; }

    static Quest sithLesson(ServerPlayer p) {
        for (var q : java.util.List.of(Quest.SILENCE,Quest.IRON_GRIP,Quest.STORM_CALLER,Quest.NO_MASTERS))
            if (!finished(p,q)) return q;
        return null;
    }

    private static StoryGuide hunt(ServerPlayer p) {
        var contract=Bounties.current(p);
        if (contract!=null) {
            if (Bounties.returning(p)) return new StoryGuide("Proof secured","Return to "+Contract.issuer(contract.hard)
                    +" on Tatooine at "+Contract.deskX(contract.hard)+", "+Contract.deskZ(contract.hard));
            return new StoryGuide(contract.kill ? "Eliminate" : "Capture alive",
                    contract.name+" on "+contract.planet()+" at "+contract.x+", "+contract.z);
        }
        if (finished(p,Quest.LIVING_PROOF)) return NONE;
        int count=jobs(p);
        boolean palace=count>=3;
        String task=palace ? "Take a live file at Jabba’s palace" : "Find Gingar in the cantina";
        return new StoryGuide(palace ? "Living proof" : "Guild files   "+count+"/3",at(p,TatooineTowns.WORLD)
                ? task+" at "+Contract.deskX(palace)+", "+Contract.deskZ(palace) : "Chart Mos Eisley");
    }

    static void sync(ServerPlayer p, Session s) {
        var guide = data(p).getBoolean("hideGuide") ? NONE : current(p);
        if (guide.equals(s.sentGuide)) return;
        Network.CH.send(PacketDistributor.PLAYER.with(() -> p), guide);
        s.sentGuide = guide;
    }

    public static void register(SimpleChannel channel, int id) {
        channel.registerMessage(id, StoryGuide.class, (m,b) -> b.writeUtf(m.title).writeUtf(m.task),
                StoryGuide::read, (m,ctx) -> {
                    var context = ctx.get();
                    context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                            com.pinnacle.pop.client.StoryHud.receive(m)));
                    context.setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private static StoryGuide read(FriendlyByteBuf b) { return new StoryGuide(b.readUtf(), b.readUtf()); }
}
