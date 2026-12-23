package com.pinnacle.pop.story;

import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.bounty.Bounties;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.smuggling.Smuggling;
import com.pinnacle.pop.trials.JediTrials;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;

import java.util.List;

import static com.pinnacle.pop.exile.ExileWorlds.*;
import static com.pinnacle.pop.story.Campaign.*;
import static com.pinnacle.pop.story.Campaign.Stage.*;
import static com.pinnacle.pop.story.Chapters.Action.*;

/** Dialogue is resolved twice, on display and on acceptance. The client never supplies a destination. */
final class Chapters {
    enum Action {
        CLOSE, BACK, NEXT, START, FOLLOW, FLEE, TAKE_CARGO, TAKE_BOUNTY, SEEK_COVEN,
        VISIT_COVEN, VISIT_TOMB, FIND_ESCORT, ACCEPT_ESCORT, ILUM, STORM, RETURN_PORT, EARTH, JOURNAL, QUESTS, RESUME, DARK_OATH, KEEP_OATH, ARCHIVE, FRONT, TESTIMONY, REVIEW, DECODE, BROADCAST, SEAL_LOG, TRUST, DOUBT, TRAINING, COOLING, SPECIALTY, STARLIGHT, FIRST, SECOND, ENGAGE, CANCEL_ROUTE
    }
    record Option(String label,Action action) {}
    record Page(int branch,String scene,String chapter,String speaker,String text,String objective,List<Option> options) {
        StoryWire.Page wire(int token) {
            return new StoryWire.Page(token,scene,chapter,speaker,text,objective,options.stream().map(Option::label).toList());
        }
    }
    static Option choice(String label,Action action) { return new Option(label,action); }
    static final Option CLOSE_BOOK=choice("Back to the world",CLOSE);
    static final Option PORT=choice("Chart Mos Eisley",RETURN_PORT);
    static final Option TASKS=choice("Open quest journal",QUESTS);
    static final Option TRIALS=choice("Open Jedi trials",JOURNAL);

    static Page scene(int branch,String art,String name,String voice,String dialogue,String task,Option... choices) {
        return new Page(branch,art,name,voice,dialogue,task,List.of(choices));
    }
    static Page page(ServerPlayer p,int branch) {
        if (data(p).contains("course") && p.getVehicle() instanceof com.pinnacle.pop.entity.Starship ship
                && ship.getControllingPassenger()==p) {
            var target=net.minecraft.resources.ResourceLocation.tryParse(data(p).getString("course"));
            if (target!=null) return scene(0,"escape","Flight plan","Navicomputer  /  "+target.getPath().replace('_',' '),
                    "Climb clear of the rooftops. Keep the pilot seat through the jump, then bring the ship down at the marked approach.",
                    "Plot locked. Check your clearance before engaging the drive.",
                    choice("Engage hyperdrive",ENGAGE),choice("Clear flight plan",CANCEL_ROUTE),CLOSE_BOOK);
        }
        if (tombVisit(p)) return tomb(p);
        Page story = chapter(p,branch);
        if (Bounties.onContract(p) || Smuggling.carrying(p)) return story;
        if (story.options().stream().anyMatch(o -> o.action()==FIRST || o.action()==SECOND)) return story;
        // Reuse the guarded story passage. Leave the opening choices and the two buried spirits alone.
        if (p.level().dimension()==MORABAND) return story;
        Stage step=stage(p);
        if (needsEscort(step) && branch==2) return training(p);
        if (needsEscort(step) && canVisit(p) && branch==1 && atEscort(p)) {
            return scene(1,"jedi","The forbidden crossing","Jedi Varo  /  Corrupt Jedi",
                    step==HUNTER
                    ? "I saw my name on a Guild puck once. If you have it, leave it here. I can get you past the wards on Moraband. Collect on me and you walk home."
                    : "You know how to slip a cargo past customs. Try that with the dead. I sold the Council’s charts years ago, but I still remember the way. Stay close.",
                    "Varo will escort you to Moraband. His protection ends at the landing. Your work will wait.",
                    choice("Leave with Varo",ACCEPT_ESCORT),choice("Walk away",BACK));
        }
        return switch (step) {
            case CALL, RUNAWAY, KNIGHT -> story;
            default -> {
                var choices = new java.util.ArrayList<>(story.options());
                if (needsEscort(step)) choices.add(choice("Field training  /  "+PowerData.skillPoints(p)+" SP",TRAINING));
                if (canVisit(p)) choices.add(needsEscort(step) ? choice("Moraband  /  Meet Varo in Mos Eisley",FIND_ESCORT)
                        : choice("Moraband  /  Darth Bane’s tomb",VISIT_TOMB));
                yield new Page(story.branch(),story.scene(),story.chapter(),story.speaker(),story.text(),
                        story.objective(),List.copyOf(choices));
            }
        };
    }

    private static Page training(ServerPlayer p) {
        var specialty=FieldTraining.specialty(p);
        boolean hunter=specialty==FieldTraining.BINDERS;
        int points=PowerData.skillPoints(p);
        var options=new java.util.ArrayList<Option>();
        StringBuilder ranks=new StringBuilder();
        for (var skill : List.of(FieldTraining.COOLING,specialty)) {
            int rank=skill.rank(p),cost=rank+1;
            ranks.append("   •   ").append(skill.title).append(" ").append(rank).append("/").append(FieldTraining.MAX);
            if (rank<FieldTraining.MAX && cost<=points)
                options.add(choice(skill.title+"  /  Spend "+cost+" SP",skill==specialty ? SPECIALTY : COOLING));
        }
        options.add(choice(hunter ? "Return to the ledger" : "Back to the docks",BACK));
        return new Page(2,hunter?"hunter":"smuggler","Field training",hunter?"Gingar":"The Freight Fixer",
                "Cooling saves 1 heat per shot per rank. "+(hunter
                ? "Quick binders save 0.2 seconds per rank on a capture."
                : "Masking cuts risk on a match by 60%, 70% or 80%.")
                +" Ranks are permanent and cost 1, 2 and 3 SP.",
                points+" SP"+ranks,List.copyOf(options));
    }

    private static Page tomb(ServerPlayer p) {
        Stage step=stage(p);
        boolean won=data(p).getBoolean("baneDefeated");
        String route=switch (step) {
            case HUNTER -> "the Guild ledger";
            case SMUGGLER -> "the freight run";
            case WITCH -> "the veil tree";
            case INITIATE, PADAWAN -> "the Ilum trials";
            case LIGHT -> defended(p) ? "the last vigil" : "the distress call";
            case SITH -> "Ashfall";
            case MASTER -> "Republic command";
            default -> "free study";
        };
        String voice=needsEscort(step) ? "Varo  /  Private channel" : step==LEGACY ? "The Ashen Gate" : "Jori’s token";
        String message=won ? switch (step) {
            case LEGACY -> "The air goes still. The only sound left in the crypt is your own breathing.";
            case HUNTER -> "You survived a mark with no pulse. Take my name off that puck and I’ll call us even.";
            case SMUGGLER -> "I saw the lights go out from orbit. Whatever you brought out of that tomb, leave it off the manifest.";
            default -> "The brass cools in your hand. Beneath the scar left by the rune you can read the number again. Seven. For a moment you can hear the tools in Jori’s shop.";
        } : switch (step) {
            case LEGACY -> "The dead have left room for one visitor. North of the gate, a rune burns on a sarcophagus.";
            case HUNTER -> "Nobody’s ever collected on this one. Follow the red lights north. Past the gate, the name on the stone is Darth Bane.";
            case SMUGGLER -> "I promised you a way through the wards. There it is. Past the gate, leave your hands empty. Bane knows a thief when he sees one.";
            default -> "The token twists north. Beyond the Ashen Gate, a third voice sounds beneath the stone. It wants a challenger. You can still turn back.";
        };
        return scene(0,"tomb",won ? "The silent tomb" : "The Rule of Two",voice,message,
                StoryGuide.current(p).task(),CLOSE_BOOK,step==LEGACY ? choice("Return to the Overworld",EARTH)
                        : choice("Resume "+route,RESUME),PORT);
    }

    private static Page chapter(ServerPlayer p,int branch) {
        Stage step=stage(p);
        boolean nearPort=at(p,TatooineTowns.WORLD);
        boolean onIce=at(p,TrialGenerator.ILUM);
        boolean onSea=at(p,TrialGenerator.KAMINO);
        boolean onTomb=p.level().dimension()==MORABAND;
        boolean onTree=p.level().dimension()==DATHOMIR;
        Option home=nearPort ? choice("Chart the Overworld",EARTH) : PORT;
        if (step==LEGACY && !onTree) return scene(0,"suns","The buried transmission","A recording from home",
                "The tape still smells of engine oil. Your father's voice breaks through the static. Fly to the south gate at Mos Eisley and reopen Story there to commit to your path. Your saved training stays on file.",
                "Keep free study or enter the campaign permanently.",
                choice("Begin the story on Tatooine",START),choice("Visit Dathomir for Sorcery",VISIT_COVEN),CLOSE_BOOK);
        if (step==CALL) {
            if (!nearPort || data(p).getBoolean("arrival")) return scene(0,"suns","Passage home","Port dispatcher",
                    "Your family is waiting at the south gate. Chart the port, take the pilot seat and use /story fly above the rooftops.",
                    "Return to the gate at Mos Eisley.",choice("Chart Tatooine",START));
            if (branch==0) return scene(0,"suns","I   The falling engine","Master Irin  /  To your parents",
                    "Mara. Jori. That engine weighed three tonnes. I saw your child hold it in the air until every mechanic crawled free. In forty years with the Jedi I have never felt such power in the Force.",
                    "Mos Eisley   /   The last shuttle before dusk",choice("Listen at the doorway",NEXT));
            if (branch==1) return scene(1,"suns","A spare place","Mara  /  Your mother",
                    "We used to set a third cup on the table even before you came to us. We wanted to be ready. If you go with her, we'll still set it out. If you stay, you'll be the one washing it.",
                    "Your father slips a brass docking token into your palm.",choice("Turn the token over",NEXT));
            return scene(2,"jedi","The last boarding call","Jori  /  Your father",
                    "My first ship. Berth seven. The number's nearly worn away. The Jedi can teach you what to do with those hands. Or the night crew can get you past the gate. Either way, you get to choose.",
                    "Irin leads to the Jedi or Sith. Slip away for freight, bounties or the coven. This choice is permanent.",
                    choice("Follow Irin  /  Jedi",FOLLOW),choice("Slip away  /  Runaway",FLEE));
        }
        if (step==RUNAWAY) return scene(0,"escape","II   Berth seven","Ves  /  Night dispatcher",
                "Jori's kid? Keep your head down. A freighter needs a pilot. The Guild needs a tracker. And that green light on the far pad means the women of Dathomir have heard about the engine.",
                "Jori’s token buys one passage. Only the coven teaches Sorcery.",
                choice("Take the freight keys  /  Smuggler",TAKE_CARGO),
                choice("Sign the ledger  /  Bounty hunter",TAKE_BOUNTY),
                choice("Fly to Dathomir  /  Witch",SEEK_COVEN));
        if (step==WITCH || step==LEGACY) {
            if (!sorcery(p)) return scene(0,"witch","Three threads of night","Sister Venn",
                    switch (data(p).getInt("threads")) {
                        case 1 -> "You found the breath that caught in your throat when the engine fell. Now feel the root under your feet. Follow it north to Bone.";
                        case 2 -> "You have the strength to hold the weight. Who gave you the will to lift it? Carry that name to the last thread. Blood.";
                        default -> "We heard the metal scream all the way across the dark. Find the three threads that held it. Breath. Bone. Blood. Kneel where each one touches the ground.";
                    },
                    onTree ? Visions.directions(p) : "Travel to Dathomir. Only its shrine can awaken Sorcery.",
                    onTree ? CLOSE_BOOK : choice("Return to the veil tree",VISIT_COVEN),home);
            return scene(0,"witch","Child of the veil","Sister Venn",
                    data(p).getInt("threadsBonus")==3
                    ? "Three lights followed you home. Look at your fingers. Even now they remember how to catch a falling thing. Take the night with you."
                    : "There. The old root is flowering again. Take a little of its night wherever you go. If anyone asks how you learned to walk between heartbeats, tell them you had good teachers.",
                    "Sorcery awakened  /  Open the skill tree to study new arts.",
                    onTree ? PORT : choice("Visit the veil tree",VISIT_COVEN),onTree ? CLOSE_BOOK : home);
        }
        if (needsEscort(step)) {
            int count=jobs(p);
            boolean hunter=step==HUNTER;
            var guide=StoryGuide.current(p);
            var file=Bounties.current(p);
            if (file!=null || Smuggling.carrying(p)) {
                String text;
                if (file!=null) {
                    text=Bounties.returning(p)
                            ? "Proof is in. The office that signed the file is the only one that can pay you. Bring it home."
                            : file.brief+(file.kill ? " Take the last shot from sixteen blocks out for a long shot bonus."
                            : " Slip in unseen and stay crouched through the bind for a silent capture bonus.");
                } else {
                    text=switch (Smuggling.guide(p).step()) {
                        case PACK -> "The crates still have our seal on them. Pack the hold with /spice before you jump. Watch for the gold band when customs calls.";
                        case FLY -> "The manifest looks clean. When customs calls, tap the freight key as the scanner crosses the gold band. Match it for 50% more XP on delivery.";
                        case INSPECTION -> "That’s customs on the line. Close the book. Tap the freight key when the white line hits the gold band.";
                        case VERDICT -> "They’re checking our papers. Keep the hold sealed until the light turns green.";
                        case DELIVER -> "You’re through. I’ve got a crew waiting to unload. Bring the shipment to the counter before the contract expires.";
                        default -> "Check the manifest with /spice.";
                    };
                }
                return scene(0,file!=null?"hunter":"smuggler",file!=null?file.name:"Sealed manifest",
                        file!=null?"Guild dispatch":"The Freight Fixer",text,guide.task(),CLOSE_BOOK,TASKS);
            }
            boolean finished=hunter ? StoryGuide.finished(p,Quest.LIVING_PROOF) : count>=3;
            String line=hunter ? switch (Math.min(3,count)) {
                case 0 -> "Ves sent word. Jori used to pull people out of wrecks. Let’s see if you can bring one back alive. Find me in the Mos Eisley cantina.";
                case 1 -> "Your first fee reached home. Jori sent the receipt back with one word on it. Again. Two more files and I’ll match that Westar.";
                case 2 -> "One file left. There’s a second Westar in my safe with the same scratch on the grip as yours. Bring me the proof and I’ll turn the key.";
                default -> finished ? "The prisoner talked. We got the crew out before the raid. Jori asked how many made it home. I told him to set out an extra cup for you."
                        : "The second Westar is yours. Jabba wants a witness who can still talk. Take a live file at the palace and bring the target back breathing.";
            } : switch (Math.min(3,count)) {
                case 0 -> "Ves says you can keep an engine in the air. Let’s try it with a ship attached. Deploy the Wayfarer in the open. Fly to Naboo and find me in Theed.";
                case 1 -> "Your father bought back his tools with your first payment. He fixed the transponder on an old Falcon. Two more clean runs and I’ll give you the keys.";
                case 2 -> "Jori stamped a seven into the Falcon’s hatch. One last shipment. Pack it before the jump. Watch for the gold band at customs.";
                default -> "I found a note in the Falcon. ‘Berth seven is yours whenever you need it.’ Signed Jori. Lift a floor hatch and you’ll see what else he left you.";
            };
            return scene(0,hunter?"hunter":"smuggler",finished?"Berth seven, homebound":hunter?"The Guild ledger":"A quiet trade",
                    hunter?"Gingar":"The Freight Fixer",line,finished ? "Take new work or meet Varo, a corrupt Jedi who knows the way to Moraband."
                    : guide.title()+"  •  "+guide.task(),CLOSE_BOOK,home,TASKS);
        }
        if (step==INITIATE || step==PADAWAN) {
            var gathering=com.pinnacle.pop.trials.Gathering.step(p);
            if (onIce && gathering!=com.pinnacle.pop.trials.Gathering.Step.NONE)
                return scene(0,"jedi",gathering.title,"Master Irin",gathering.details,gathering.task,TRIALS,home);
            boolean young=step==INITIATE;
            return scene(0,"jedi",young?"II   The ice remembers":"III   The second chime","Master Irin",
                    young ? "Sera can hear the ice from the landing pad. Daren says it’s just the wind. Walk with them to the blue lens. When you hear the sound of the yard again, tell me what comes after it." :
                    "Your blade has a voice now, Padawan. Learn when to answer. Pass the remote's lessons, meet your scout and take your oath at the northern font.",
                    onIce ? switch (JediTrials.Stage.values()[JediTrials.progress(p)]) {
                        case FOCUS -> "Face the blue lens and hold Sneak.";
                        case KYBER -> "Cross the ice to the north dais. Hold Sneak to draw kyber.";
                        case FORGE -> "Forge your saber with /trials at the dais or the hall bench.";
                        case STRIKE -> p.getX()<90 ? "Follow the lanterns east at Z 48, then north at X 160." : "Land three strikes on the cyan eye in the training ring.";
                        case GUARD -> "Guard two pulses. Follow the eye as it moves.";
                        case RETURN -> "Guard the pulse, then strike on cyan.";
                        case SCOUT -> "Build your scout at the south bench.";
                        default -> "Repeat the three lights at the north font. Leave room for your cloak.";
                    } : "Ilum  /  Follow the blue light.",
                    onIce ? TRIALS : choice("Chart Ilum",ILUM),home);
        }
        if (step==KNIGHT) {
            var mission=Shatterpoint.mission(p);
            if (mission!=null) return Shatterpoint.page(p,mission,home);
            if (Visions.awaiting(p)) {
                if (!Visions.canAnswer(p)) return scene(0,"tomb","A broken echo","Jori’s token",
                        "The brass is warm. Something waits for your answer where the echo sounded.",
                        StoryGuide.current(p).task(),onTomb ? CLOSE_BOOK : choice("Return to Moraband",VISIT_TOMB),home);
                boolean first=echoes(p)==1;
                return scene(0,"tomb",first ? "Fear" : "Grief",first ? "Veyr" : "Ossar",
                        first ? (Shatterpoint.published(p)
                                ? "Every pilot in the Rim heard Irin’s order. Was it justice you wanted, or did you want her to feel as frightened as you were?"
                                : "You kept her secret. Was it your family you were protecting, or the last good thing you believed about Irin?")
                        : com.pinnacle.pop.trials.Gathering.keptShard(p)
                                ? "You chose a shard while a friend hung above the ice. Irin chose a chart. Tell me how you are different."
                                : "You know what it costs to reach for one person. Would you have saved Jori if the chart carried the names of a thousand more?",
                        "Speak into the echo. Your final oath comes at the gate.",
                        choice(first ? "I wanted Jori to know" : "I would reach for him",TRUST),
                        choice(first ? "I wanted her to feel it" : "I would save the chart",DOUBT));
            }
            if (onTomb && Visions.hearSpirits(p)) {
                if (branch==0) return scene(0,"tomb","VIII   The third cup","Veyr  /  First of the buried",
                        data(p).getInt("echoesBonus")==3
                        ? "You let go three times. Would you have let go in the yard at Mos Eisley? Your father was under that engine. Tell me you didn’t know."
                        : "Three tonnes of metal, suspended between your palms. Did Irin ever ask why you caught it? Your father was underneath. You knew exactly whom you could not bear to lose.",
                        "A second voice rises through the stone.",choice("Who else is here?",NEXT));
                return scene(1,"sith","What the dead remember","Ossar  /  Last of the buried",
                        (data(p).getInt("doubts")>=2 ? "You understand the arithmetic now. " : "You still reach for the hand beneath the wreck. ")
                        +"We can give you the power to lift it alone. Or leave us here, and answer the strangers calling from Kamino.",
                        "Final oath  /  Command a Providence fleet as a Sith Lord or earn a Jedi Venator on Kamino.",
                        choice("Take their power  /  Sith",DARK_OATH),choice("Answer the distress call  /  Jedi",KEEP_OATH));
            }
            return scene(0,"tomb","VII   A voice in the static","A signal beneath the storm",
                    Shatterpoint.progress(p)<5 ? "The coordinates on your father’s token have changed. Two voices await you in the valley on Moraband."
                    : Shatterpoint.published(p)
                    ? "Every receiver in the yard is playing Irin’s order. Jori asked me to tell you the number on his token is a heading. Two voices are answering it from Moraband."
                    : "Jori played your message once, then put the tape in the drawer with your first tools. His token has picked up a second signal. Two voices, down in the valley on Moraband.",
                    StoryGuide.current(p).task(),
                    onTomb ? CLOSE_BOOK : choice("Chart Moraband",VISIT_TOMB),home);
        }
        if (step==LIGHT) {
            boolean safe=defended(p);
            boolean rescue=p.level().getDifficulty()==Difficulty.PEACEFUL;
            return scene(0,"jedi",safe?"X   The empty chair":"IX   Hold the storm line","Master Irin",
                    safe ? "The people you saved sent us a list of names. There's a space at the bottom for the one who came back for them. Come to the council seal, and bring that old token." :
                    rescue ? "You left the spirits behind. The garrison has gone quiet. Three emergency lights still burn on the landing platform. Kneel at each beacon to bring the evacuation signal back online." :
                            "Praxis followed a pilot home to Kamino. A red blade just cut the evacuation line. Answer the south font and hold the platform for ninety seconds. The relays can buy us time.",
                    safe ? "Republic Army General  /  One Venator. Kneel at 160, 96, -26 on Ilum for fleet command." :
                    rescue ? (onSea ? Visions.directions(p) : "Kamino  /  Restore the three beacons in Peaceful.") :
                    "Kamino  /  Defeat eight droids. Run through the blue relays to launch up to 30 seconds early.",
                    safe ? (onIce ? CLOSE_BOOK : choice("Return to the council",ILUM)) :
                            (onSea ? (rescue ? CLOSE_BOOK : TRIALS) : choice("Answer Kamino",STORM)),home);
        }
        if (Starlight.begun(p)) return StarlightPages.page(p,home);
        Option chart=choice(step==SITH ? "Blood and Obsidian  /  Meet Ryn" : "Fractured Alliances  /  Join Sera",STARLIGHT);
        if (step==SITH) {
            var lesson=StoryGuide.sithLesson(p);
            if (lesson==null) return scene(0,"sith","No masters","A recording from home",
                    "The last blade goes out. Neither voice calls you back. On the recording, Mara fits two halves of a cup together. ‘Still holds water,’ she says.",
                    "Vaelis has sent a second pupil to take Ashfall from you.",chart,TASKS,home);
            String line=switch (lesson) {
                case SILENCE -> "You chose to hold on. Far away, a cup splits down the middle. Veyr wants to know how little pressure it takes to stop a breath.";
                case IRON_GRIP -> "You took a breath away. Now remember the weight of the engine. Turn those hands inward. Bend the iron.";
                case STORM_CALLER -> "The iron buckled. The storm that broke over this valley is in your hands now. Let it out.";
                default -> "Praxis sells its blades to the Separatists. They can draw a Jedi into the open for you. Take a Separatist contract in /campaigns and defeat a duelist.";
            };
            return scene(0,"sith",lesson==Quest.SILENCE?"A throne of ash":lesson.title,"Ossar",line,
                    lesson.objective+". Train for an advantage, or follow Vaelis to Moraband now.",chart,TASKS,home);
        }
        boolean victory=StoryGuide.finished(p,Quest.LINE_OF_BATTLE);
        return scene(0,"master",victory?"The fourth cup":"XI   A place at the table","Mara  /  A message from home",
                victory ? "Three ships came out of the dark together. The child at my table picked yours out before the beacon lit. She held her cup up to the window. It stayed there when she let go."
                        : "A child came to the shop today. A little one, frightened of the things she can do. I thought you might know what to tell her. I set out a fourth cup.",
                victory ? "Sera needs an escort for the Alderaanian convoy. Your fleet can cover her."
                        : "Win in orbit with /venator board for fleet support or answer Sera now.",
                chart,nearPort ? choice("Visit Ilum",ILUM) : PORT,nearPort ? home : CLOSE_BOOK,TASKS);
    }
    private Chapters() {}
}
