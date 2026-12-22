package com.pinnacle.pop.story;

import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.geonosis.Geonosis;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.trials.Gathering;
import com.pinnacle.pop.trials.JediTrials;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;


import static com.pinnacle.pop.story.Campaign.*;
import static com.pinnacle.pop.story.Chapters.Action.*;
import static com.pinnacle.pop.story.Chapters.*;

/** Jori's token is the key. The coordinates only exist once the three records have been compared. */
public final class Shatterpoint {
    private Shatterpoint() {}
    private static final BlockPos[] SEATS = {new BlockPos(156,96,-31), new BlockPos(164,96,-31),
            new BlockPos(160,96,-33), JediTrials.council()};
    private static final String[] VOICES = {"Master Dova","Master Seli","Master Irin","K4-VEX"};
    public static int progress(ServerPlayer p) { return Mth.clamp(data(p).getInt("inquiry"),0,5); }
    static boolean published(ServerPlayer p) { return data(p).getBoolean("broadcast"); }
    public static boolean resolved(ServerPlayer p) {
        return progress(p)==5 || echoes(p)>0 || data(p).getBoolean("oldValley");
    }
    public static Quest mission(ServerPlayer p) {
        if (stage(p)!=Stage.KNIGHT || resolved(p)) return null;
        if (!ArchiveHeist.done(p)) return Quest.ARCHIVE_HEIST;
        return RedSand.done(p) ? Quest.SHATTERPOINT : Quest.RED_SAND;
    }
    public static BlockPos target(ServerPlayer p,Quest q) {
        return switch (q) {
            case ARCHIVE_HEIST -> ArchiveHeist.target(p);
            case RED_SAND -> RedSand.target(p);
            default -> SEATS[Math.min(progress(p),3)];
        };
    }
    static boolean close(ServerPlayer p) {
        return at(p,TrialGenerator.ILUM) && !p.isPassenger() && p.onGround()
                && target(p,Quest.SHATTERPOINT).closerToCenterThan(p.position(),4);
    }
    public static String task(ServerPlayer p,Quest q) {
        if (q==Quest.ARCHIVE_HEIST) return at(p,Coruscant.CITY) ? ArchiveHeist.task(p) : "Take Sera’s shuttle to Coruscant in /story";
        if (q==Quest.RED_SAND) return at(p,Geonosis.WORLD) ? RedSand.task(p) : "Join Rook on Geonosis in /story";
        if (!at(p,TrialGenerator.ILUM) || p.getX()<100) return "Bring Vex to the Ilum council via /story";
        var point=target(p,q);
        String who=progress(p)<3 ? VOICES[progress(p)] : "Council seal";
        return who+"  •  "+(close(p) ? "Open /story" : "X "+point.getX()+" Z "+point.getZ());
    }
    static void tick(ServerPlayer p,Quest q) {
        if (q==Quest.ARCHIVE_HEIST) {
            if (at(p,Coruscant.CITY)) ArchiveHeist.tick(p);
        } else if (q==Quest.RED_SAND) {
            if (at(p,Geonosis.WORLD)) RedSand.tick(p);
        } else if (at(p,TrialGenerator.ILUM) && p.tickCount%5==0) {
            var seat=target(p,q);
            double a=p.tickCount*.08;
            p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,seat.getX()+.5+.5*Math.sin(a),
                    seat.getY()+2.6,seat.getZ()+.5+.5*Math.cos(a),3,.09,.14,.09,.015);
        }
    }

    static Page page(ServerPlayer p, Quest q, Option home) {
        String cue=task(p,q);
        if (q==Quest.ARCHIVE_HEIST)
            return scene(0,"jedi","IV   The Archive Heist","Sera Korr",ArchiveHeist.dialogue(p),cue,
                    at(p,Coruscant.CITY) ? CLOSE_BOOK : choice("Fly to Coruscant",ARCHIVE),TASKS,home);
        if (q==Quest.RED_SAND)
            return scene(0,"jedi","V   Red Sand","Commander Rook",RedSand.dialogue(p),cue,
                    at(p,Geonosis.WORLD) ? CLOSE_BOOK : choice("Join Rook on Geonosis",FRONT),TASKS,home);
        int n=progress(p);
        final String title="VI   The Shatterpoint";
        if (!close(p)) return scene(0,"jedi",title,"K4-VEX",
                "Praxis is a dark side order from the Unknown Regions. The Separatists pay them in flight logs. One is missing from my memory. Two distress calls, one tug. Ilum has the orders. Who got rescued?",
                cue,!at(p,TrialGenerator.ILUM) || p.getX()<100 ? choice("Return to the Ilum council",ILUM) : CLOSE_BOOK,TASKS,home);
        if (n<3) return scene(0,"jedi",title,VOICES[n],switch(n) {
            case 0 -> "I handled the first call. A fuel line had split in the workshop at berth seven. Your father was still inside. I sent our tug to get him out. Someone countermanded me.";
            case 1 -> "The second pilot had a sealed chart aboard. She was already clear in an escape pod. I checked twice. Yet the tug came home with something from her empty ship.";
            default -> "It was my voice on the second order. I knew you were holding the engine, and I gambled you could hold it a little longer. I never asked you. I’m asking you to hear the rest.";
        }, "Council testimony   "+(n+1)+" / 3",choice(n==2 ? "Take the logs to the seal" : "Record this testimony",TESTIMONY),CLOSE_BOOK);
        if (n==3) return scene(0,"jedi",title,"K4-VEX",
                data(p).getBoolean("review") || Gathering.helped(p)
                    ? (Gathering.helped(p) ? "Daren  /  You hauled me out of that ice. Let me help. " : "Replay  /  ")
                      +"Jori was still in the shop. The pilot was safe. What did the tug bring back from an empty ship?"
                    : "A pilot in a lifeboat. A mechanic under an engine. A sealed compartment. Which one did Irin send the only tug to recover?",
                "Reconstruct the order. A wrong answer replays the evidence.",
                choice("Jori and his mechanics",REVIEW),choice("The sealed chart",DECODE),choice("The stranded pilot",REVIEW));
        return scene(0,"jedi",title,"Master Irin",
                "I saved the chart. It leads to a weapon that can silence the Force across entire systems. Praxis is tracing every pilot who flew that route. Your father deserves the truth. So do those families.",
                "Jori gets a copy either way. Who else should hear it?",
                choice("Broadcast the order",BROADCAST),choice("Keep the log in the family",SEAL_LOG));
    }

    // Campaign.choose recomputes the page and consumes its token before dispatching a reply.
    static void answer(ServerPlayer p,Action action) {
        if (mission(p)!=Quest.SHATTERPOINT || !close(p)) return;
        int n=progress(p);
        if (action==REVIEW && n==3) {
            data(p).putBoolean("review",true);
            open(p,0);
            return;
        }
        if (n<3 ? action!=TESTIMONY : n==3 ? action!=DECODE : action!=BROADCAST && action!=SEAL_LOG) return;
        data(p).putInt("inquiry",n+1);
        p.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.PLAYERS,.8f,.85f+n*.15f);
        if (n==4) {
            data(p).putBoolean("broadcast",action==BROADCAST);
            if (Gathering.helped(p)) {
                PowerData.setSkillPoints(p,PowerData.skillPoints(p)+1);
                PowerManager.sync(p);
                hint(p,"Daren shares his training notes.   §6+1 skill point");
            }
        }
        Quests.refresh(p);
        if (n>=3) open(p,0);
        else hint(p,task(p,Quest.SHATTERPOINT));
    }
}
