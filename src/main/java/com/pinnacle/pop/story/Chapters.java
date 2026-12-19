package com.pinnacle.pop.story;

import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.space.Galaxy;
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
        VISIT_COVEN, VISIT_TOMB, FIND_ESCORT, ACCEPT_ESCORT, ILUM, STORM, RETURN_PORT, EARTH, JOURNAL, DARK_OATH, KEEP_OATH
    }
    record Option(String label,Action action) {}
    record Page(int branch,String scene,String chapter,String speaker,String text,String objective,List<Option> options) {
        StoryWire.Page wire(int token) {
            return new StoryWire.Page(token,scene,chapter,speaker,text,objective,options.stream().map(Option::label).toList());
        }
    }
    private static Option choice(String label,Action action) { return new Option(label,action); }
    private static final Option CLOSE_BOOK=choice("Back to the world",CLOSE);
    private static final Option PORT=choice("Passage to Mos Eisley",RETURN_PORT);
    private static final Option TRIALS=choice("Open Jedi trials",JOURNAL);

    private static Page scene(int branch,String art,String name,String voice,String dialogue,String task,Option... choices) {
        return new Page(branch,art,name,voice,dialogue,task,List.of(choices));
    }
    static Page page(ServerPlayer p,int branch) {
        Page story = chapter(p,branch);
        // Reuse the guarded story passage. Leave the opening choices and the two buried spirits alone.
        if (p.level().dimension()==MORABAND) return story;
        Stage step=stage(p);
        if (needsEscort(step) && branch==1 && atEscort(p)) {
            return scene(1,"jedi","The forbidden crossing","Jedi Varo  /  Corrupt Jedi",
                    step==HUNTER
                    ? "I saw my name on a Guild puck once. If you have it, leave it here. I can get you past the wards on Moraband. Collect on me and you walk home."
                    : "You know how to slip a cargo past customs. Try that with the dead. I sold the Council’s charts years ago, but I still remember the way. Stay close.",
                    "Varo will escort you to Moraband. His protection ends at the landing.",
                    choice("Leave with Varo",ACCEPT_ESCORT),choice("Walk away",BACK));
        }
        return switch (step) {
            case CALL, RUNAWAY, KNIGHT, SITH -> story;
            default -> {
                var choices = new java.util.ArrayList<>(story.options());
                choices.add(needsEscort(step) ? choice("Moraband  /  Meet Varo in Mos Eisley",FIND_ESCORT)
                        : choice("Moraband  /  Darth Bane’s tomb",VISIT_TOMB));
                yield new Page(story.branch(),story.scene(),story.chapter(),story.speaker(),story.text(),
                        story.objective(),List.copyOf(choices));
            }
        };
    }

    private static Page chapter(ServerPlayer p,int branch) {
        Stage step=stage(p);
        boolean nearPort=at(p,TatooineTowns.WORLD);
        boolean onIce=at(p,TrialGenerator.ILUM);
        boolean onSea=at(p,TrialGenerator.KAMINO);
        boolean onTomb=p.level().dimension()==MORABAND;
        boolean onTree=p.level().dimension()==DATHOMIR;
        Option home=nearPort ? choice("Book passage to the Overworld",EARTH) : PORT;
        if (step==LEGACY && onTomb) return scene(0,"tomb","The Rule of Two","The Ashen Gate",
                "North of the gate, a rune burns on a sarcophagus. The dead have left room for one visitor.",
                "Sneak and use the rune with an empty hand to challenge Darth Bane.",
                CLOSE_BOOK,choice("Return to the Overworld",EARTH));
        if (step==LEGACY && !onTree) return scene(0,"suns","The buried transmission","A recording from home",
                "The tape still smells of engine oil. Your father's voice breaks through the static. Starting this story takes you to Tatooine and ties Force access to your path. Your saved training stays on file.",
                "Keep free study or enter the campaign permanently.",
                choice("Begin the story on Tatooine",START),choice("Visit Dathomir for Sorcery",VISIT_COVEN),CLOSE_BOOK);
        if (step==CALL) {
            if (!nearPort || data(p).getBoolean("arrival")) return scene(0,"suns","Passage home","Port dispatcher",
                    "Your family is waiting at the south gate. There's room on the next shuttle if you travel on foot.",
                    "Return to the gate at Mos Eisley.",choice("Land on Tatooine",START));
            if (branch==0) return scene(0,"suns","I   The falling engine","Master Irin  /  To your parents",
                    "Mara. Jori. That engine weighed three tonnes. I saw your child hold it in the air until every mechanic crawled free. In forty years with the Jedi I have never felt such power in the Force.",
                    "Mos Eisley   /   The last shuttle before dusk",choice("Listen at the doorway",NEXT));
            if (branch==1) return scene(1,"suns","A spare place","Mara  /  Your mother",
                    "We used to set a third cup on the table even before you came to us. We wanted to be ready. If you go with her, we'll still set it out. If you stay, you'll be the one washing it.",
                    "Your father slips a brass docking token into your palm.",choice("Turn the token over",NEXT));
            return scene(2,"jedi","The last boarding call","Jori  /  Your father",
                    "My first ship. Berth seven. The number's nearly worn away. The Jedi can teach you what to do with those hands. Or the night crew can get you past the gate. Either way, you get to choose.",
                    "Irin leads to the Jedi or Sith. Slip away to join the Guild. This choice is permanent.",
                    choice("Board with Irin  /  Jedi",FOLLOW),choice("Slip away  /  Runaway",FLEE));
        }
        if (step==RUNAWAY) return scene(0,"escape","II   Berth seven","Ves  /  Night dispatcher",
                "Jori's kid? Keep your head down. A freighter needs a pilot. The Guild needs a tracker. And that green light on the far pad means the women of Dathomir have heard about the engine.",
                "Choose one life. Only the coven teaches Sorcery.",
                choice("Take the freight keys  /  Smuggler",TAKE_CARGO),
                choice("Sign the ledger  /  Bounty hunter",TAKE_BOUNTY),
                choice("Fly to Dathomir  /  Witch",SEEK_COVEN));
        if (step==WITCH || step==LEGACY) {
            if (!sorcery(p)) return scene(0,"witch","Three threads of night","Sister Venn",
                    "We heard the metal scream all the way across the dark. Find the three threads that held it. Breath. Bone. Blood. Kneel where each one touches the ground and draw it into your hands.",
                    onTree ? Visions.directions(p) : "Travel to Dathomir. Only its shrine can awaken Sorcery.",
                    onTree ? CLOSE_BOOK : choice("Return to the veil tree",VISIT_COVEN),home);
            return scene(0,"witch","Child of the veil","Sister Venn",
                    "There. The old root is flowering again. Take a little of its night wherever you go. If anyone asks how you learned to walk between heartbeats, tell them you had good teachers.",
                    "Sorcery awakened  /  Open the skill tree to study new arts.",
                    onTree ? PORT : choice("Visit the veil tree",VISIT_COVEN),onTree ? CLOSE_BOOK : home);
        }
        if (step==SMUGGLER || step==HUNTER) {
            int count=jobs(p);
            boolean hunter=step==HUNTER;
            String line=hunter ? "Gingar keeps a stool in the Mos Eisley cantina. Ask for a live file if you can. Dead men can't tell you who paid for the hit." :
                    "Deploy your Wayfarer in the open. Pilot it to Naboo with the galaxy map. Find the Freight Fixer in Theed, pack the shipment and deliver it to Coruscant. Be polite at customs.";
            if (hunter && count==1) line="Your first fee reached home. Your father sent the receipt back with one word on it. Again. Two more files and the Guild will match that Westar.";
            if (hunter && count==2) line="One file left. There's a second Westar in my safe with the same scratch on the grip as yours. Bring me the proof and I'll turn the key.";
            if (count>=3) line=hunter ? "Two Westars, one for each hand. Gingar says you're ready for the palace files now. Read the small print twice." :
                    "The Falcon is yours. Lift a floor hatch, hide your cargo and let the inspectors argue about the paintwork.";
            return scene(0,hunter?"hunter":"smuggler",hunter?"The Guild ledger":"A quiet trade",hunter?"Gingar":"The Freight Fixer",line,
                    Math.min(3,count)+" / 3   "+(hunter?"Guild contracts  •  Cantina X -2056 Z 1057":"Deliveries  •  Theed -6, 124, 44  •  /spice"),
                    CLOSE_BOOK,home);
        }
        if (step==INITIATE || step==PADAWAN) {
            boolean young=step==INITIATE;
            return scene(0,"jedi",young?"II   The ice remembers":"III   The second chime","Master Irin",
                    young ? "Do you remember the sound that engine made? Listen for its opposite. In the quiet under Ilum there's a crystal that knows your voice. Find it and build your own blade." :
                    "Your blade has a voice now, Padawan. Learn when to answer. Pass the remote's lessons, meet your scout and take your oath at the northern font.",
                    young ? "Force Push  /  Seek the blue lens, draw kyber and forge a saber." :
                            "Force Pull  /  Strike, guard, return. Then face the council.",
                    onIce ? TRIALS : choice("Passage to Ilum",ILUM),home);
        }
        if (step==KNIGHT) {
            if (onTomb && Visions.hearSpirits(p)) {
                if (branch==0) return scene(0,"tomb","V   The third cup","Veyr  /  First of the buried",
                        "Three tonnes of metal, suspended between your palms. Did Irin ever ask why you caught it? Your father was underneath. You knew exactly whom you could not bear to lose.",
                        "A second voice rises through the stone.",choice("Who else is here?",NEXT));
                return scene(1,"sith","What the dead remember","Ossar  /  Last of the buried",
                        "Let the Order teach you to let go. We can teach you to hold on. Take our names and our lightning. Or leave us here, and go to the strangers calling for help across the sea.",
                        "Final oath  /  Sith arts or Republic command. Only a Jedi can command Venators.",
                        choice("Take their power  /  Sith",DARK_OATH),choice("Answer the distress call  /  Jedi",KEEP_OATH));
            }
            return scene(0,"tomb","IV   A voice in the static","A signal beneath the storm",
                    "Knight. The Council is listening to Kamino, but something older is listening to you. The coordinates on your father's token have changed. Two voices await you in the valley on Moraband.",
                    onTomb ? Visions.directions(p) : "Force Sling  /  Seek the spirits at the Ashen Gate.",
                    onTomb ? CLOSE_BOOK : choice("Chart Moraband",VISIT_TOMB),home);
        }
        if (step==LIGHT) {
            boolean safe=defended(p);
            boolean rescue=p.level().getDifficulty()==Difficulty.PEACEFUL;
            return scene(0,"jedi",safe?"VII   The empty chair":"VI   Hold the storm line","Master Irin",
                    safe ? "The people you saved sent us a list of names. There's a space at the bottom for the one who came back for them. Come to the council seal, and bring that old token." :
                    rescue ? "The garrison has gone quiet. Three emergency lights still burn on the landing platform. Kneel at each beacon to bring the evacuation signal back online." :
                            "The sea has taken the lower levels. The last transport needs ninety seconds. Answer the south font on Kamino and hold the platform until every seat is filled.",
                    safe ? "Republic Army General  /  One Venator. Kneel at 160, 96, -26 on Ilum for fleet command." :
                    rescue ? (onSea ? Visions.directions(p) : "Kamino  /  Restore the three beacons in Peaceful.") :
                    "Kamino  /  Eight droids. Ninety seconds. Stay on the platform.",
                    safe ? (onIce ? CLOSE_BOOK : choice("Return to the council",ILUM)) :
                            (onSea ? (rescue ? CLOSE_BOOK : TRIALS) : choice("Answer Kamino",STORM)),home);
        }
        if (step==SITH) return scene(0,"sith","A throne of ash","Ossar",
                "The valley falls silent. For the first time since the engine fell, nothing stands between your anger and the sky. Far away, a cup splits down the middle.",
                "Sith Lord  /  Wield Ashfall. Open Quests → Sith to master Choke, Crush and Lightning.",
                onTomb ? CLOSE_BOOK : choice("Return to Moraband",VISIT_TOMB),home);
        return scene(0,"master","VIII   A place at the table","Mara  /  A message from home",
                "A child came to the shop today. A little one, frightened of the things she can do. I thought you might know what to tell her. I set out a fourth cup.",
                "Jedi Master  /  Daybreak, Aegis, Force Restrain and Emerald Lightning. Board in orbit with /venator board. G commands three Venators.",
                nearPort ? choice("Visit Ilum",ILUM) : PORT,nearPort ? home : CLOSE_BOOK);
    }
    private Chapters() {}
}
