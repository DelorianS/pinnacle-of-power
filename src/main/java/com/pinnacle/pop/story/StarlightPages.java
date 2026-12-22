package com.pinnacle.pop.story;

import com.pinnacle.pop.trials.Gathering;
import net.minecraft.server.level.ServerPlayer;

import static com.pinnacle.pop.story.Campaign.*;
import static com.pinnacle.pop.story.Chapters.*;
import static com.pinnacle.pop.story.Chapters.Action.*;
import static com.pinnacle.pop.story.Starlight.*;
import static com.pinnacle.pop.story.Starlight.Beat.*;

/** Radio lines are also readable in the book if combat or a disconnect interrupts them. */
final class StarlightPages {
    private record Line(String speaker,String words) {}

    static void say(ServerPlayer p,Beat b) {
        var line=line(p,b);
        hint(p,line.speaker+"  §7/  §f"+line.words);
    }

    static Page page(ServerPlayer p,Option home) {
        Beat b=beat(p);
        if (b==null) return epilogue(p,home);
        var m=mission(p);
        var line=line(p,b);
        String art=switch (m) {
            case ECLIPSE, SIEGE -> "fleet";
            case MAGMA -> "forge";
            case OBSIDIAN -> "sith";
            case ALLIANCES -> "master";
            case FALLEN_FRIEND -> "jedi";
            default -> sith(p) ? "ignition" : "vault";
        };
        if (b.kind!=Kind.CHOICE || !present(p,b))
            return scene(0,art,m.title,line.speaker,line.words,task(p),
                    here(p,b) && b.pos.closerToCenterThan(p.position(),60) ? CLOSE_BOOK : choice("Passage to "+m.place.planet(),STARLIGHT),home,TASKS);
        String[] labels=switch(b) {
            case AID -> new String[]{"Send medics to the Rim  /  Field heals","Shield Rook’s ships  /  Fewer boarders"};
            case WARBLADE -> new String[]{"Offer Daren your hand  /  Ally","Break the warblade"};
            case BREACH -> new String[]{"Pull Irin free  /  Storm shelter","Seal the deck  /  Save the gun crews"};
            case APPRENTICE -> new String[]{"Take Ryn as apprentice  /  Cover fire","Execute him  /  Claim his strength"};
            case CALL -> new String[]{"Trace her signal  /  Bypass patrol","Block her  /  Conceal the fleet"};
            case FOUNDRY -> new String[]{"Turn the legion against Vaelis","Drain its reserves into Ashfall"};
            case POD -> new String[]{"Launch Irin’s escape pod","Strike her down"};
            case LEGACY -> sith(p) ? new String[]{"Rival to the Empire","The Hidden Hand"}
                    : new String[]{"Voice of the Council","The Wayseeker"};
            default -> throw new IllegalStateException("Missing decision "+b);
        };
        if (b==WARBLADE && !trusted(p))
            return scene(0,art,m.title,line.speaker,line.words,"Daren slips away. His warblade stays behind.",
                    choice("Shatter the blade",SECOND));
        return scene(0,art,m.title,line.speaker,line.words,b==LEGACY ? "Permanent ending  •  +3 skill points" :
                "Your order will stand.",choice(labels[0],FIRST),choice(labels[1],SECOND));
    }

    private static Line line(ServerPlayer p,Beat b) {
        boolean publicLog=Shatterpoint.published(p), sealed=!publicLog && Shatterpoint.progress(p)>=5;
        boolean doubt=data(p).getInt("doubts")>=2;
        return switch (b) {
            case CONTACT -> new Line("Sera Korr",publicLog
                    ? "Alderaan heard the tug recording. Their medics will fly with us if we get them to the Senate alive. One of the dockhands who heard it marked a bomb on our route."
                    : sealed ? "Jori got the only copy. I understand. Now I have to ask the Alderaanian delegation to trust us without it. Get their medics through the Senate approach."
                    : "Alderaan is sending hospital ships. Their pilots asked for two Jedi to walk them through the port. Just like the old days. Shall we?");
            case BOMB -> new Line("Sera Korr",publicLog ? "The dockhand already cut the timer. Lift the last contact on gold."
                    : "There’s a second heartbeat under the road. Hold the contact down. Release on each gold flash to cut the wires.");
            case MARKSMAN -> new Line("Commander Rook","Sniper on the east approach! I’ve got the delegation under cover. You take the shot.");
            case AID -> new Line("Sera Korr","Every pilot signed. Rook wants the ships behind his line. The Rim has nine hospitals with no power. I have one flight plan to file. Let me put your name on it.");
            case WEST_RUIN -> new Line("Commander Rook","My men sleep in their helmets. Are we keeping the peace or just keeping score? Daren left his helmet on the bridge. Vaelis offered him a way to end the war. Find the warblade on Tython before he does.");
            case EAST_RUIN -> new Line("First inscription","One hand to carry the blade. Run the light to the other stone. If it goes dark, return to the first.");
            case DESERTER -> new Line("Daren Vos",Gathering.helped(p) ? "‘One hand to catch the fallen.’ You did it on Ilum. I need to know you’d do it for a deserter. Draw."
                    : Gathering.keptShard(p) ? "Your hand closed on a shard. Mine closed on ice. Tell me again how a Jedi chooses what to save."
                    : "They gave me thirty men and a ridge. We still hold the ridge. Do you know how many men I have?");
            case WARBLADE -> new Line("Daren Vos",trusted(p) ? "Vaelis said the Vault could stop the war. I saw what he meant when I held the blade. A whole city reaching for the Force and finding nothing. I can’t go back to my command. Can I come with you?"
                    : "You win. Tell them the deserter died here. For once, leave something in the snow.");
            case BOARDERS -> new Line("Commander Rook",chose(p,MEDICS) ? "The hospitals are lit again. We took the Eclipse above Coruscant. Praxis is boarding with Separatist droids. Their captain just read the names of my pilots over the hangar speakers."
                    : "We took the Eclipse above Coruscant. Your pilots sealed one airlock. The captain of Praxis is cutting through the other with a squad of Separatist droids. Keep them off the bridge.");
            case BULKHEAD -> new Line("Master Irin","Put your hands against the door. Feel it bend? Just like the engine at home. Hold between surges. Jump when the ring closes.");
            case BREACH -> new Line("Master Irin",doubt ? "You told the dead you’d save the chart. Now I’m the one under the engine. Seal me in and give the gun crews a way out."
                    : "The tractor can pull me out or catch the gun deck. I chose for your family once. I won’t choose for theirs. The chart is in Rook’s hands.");
            case RYN -> new Line("Acolyte Ryn","Vaelis promised me Ashfall when I brought him your hands. I asked what he promised you. He laughed.");
            case APPRENTICE -> new Line("Ryn","I know which furnaces feed his flagship. Let me show you. Or take what’s left of my strength and go alone.");
            case CALL -> new Line("Sera Korr",publicLog ? "You trusted a whole galaxy with that recording. Trust me with ten seconds. Come in. I’ve kept a lane open past the patrols."
                    : "I haven’t put your name on the surrender order. There’s still time. Say something. Please.");
            case PATROL -> new Line("Vex","We slipped past the fleet. Praxis still has your flight log. Their guard on the south bridge just asked Vaelis what your head is worth.");
            case WEST_FURNACE -> new Line("Vex",chose(p,TRACE) ? "I used Sera’s own code. We slipped through. She’ll know who did it. Vent the west furnace first."
                    : "The bridge is clear. Vent the west furnace on gold. I’m reading a second set of orders buried under the steel quotas.");
            case EAST_FURNACE -> new Line("Vex","East valve! Cross before the pressure returns. If it locks, restart at the west light.");
            case LEVIATHAN -> new Line("Vex","Siege unit Leviathan is on the casting floor. Force it out of its shield or hit it when the vents open.");
            case FOUNDRY -> new Line("Vaelis  /  Sealed order","‘Line the Eclipse in void-steel. At ignition the apprentice becomes the conductor. Transfer the life of the vessel to me.’ Below it, an empty box for your signature.");
            case MASTER -> new Line("Master Irin","Rook has the bridge surrounded. Don’t make me ask his men to do this. You used to turn your wrist too soon. Have you learned?");
            case POD -> new Line("Master Irin",doubt ? "You wanted me to know what it felt like under that engine. I do. The pod is right there. My hand won’t reach the switch."
                    : "There’s a child waiting for me at your mother’s table. If you’re going to do this, tell her I missed the shuttle.");
            case USURPER -> new Line("Darth Vaelis",chose(p,LEGION) ? "My own guard have turned their weapons on me. Clever. Come to the bridge. Let’s see who they follow when you fall."
                    : "You burned an army for the charge in your blade. I would have burned you for less. Come to the bridge.");
            case MEMORY -> new Line("Vex",sith(p) ? "The Eclipse is yours, my lord. The dead man’s chart leads to a ring in Wild Space. Three seals. One pulse to silence the Force in billions of lives. Who sets its course now?"
                    : "The chart is open. Vaelis is inside the ring. One pulse and billions lose the Force. Approach the blue seal. It’s answering the little brass token from home.");
            case DEBT -> new Line("Jori  /  Berth Seven","Don’t run with a live power cell, kid. Unless, of course, it’s already counting down.");
            case NAME -> new Line("The third seal",doubt ? "Fear. Grief. You gave the dead both names. How long can you hold them now?"
                    : "The last seal speaks in your own voice. Hold between the surges. Let the red wave pass beneath your feet.");
            case ASCENDANT -> new Line("Vaelis  /  Ascendant of Ash","Listen to all those people calling for help. Every hour. Every world. I can make it quiet.");
            case STORM -> new Line("Sera Korr",chose(p,IRIN) ? "Irin’s holding the storm back. Get out of the red circles while she can still stand!"
                    : "Rook’s gunners have an angle on the core. Move when you see red. We’ll keep him here.");
            case OVERLOAD -> new Line("Commander Rook","He’s tied his pulse to the heart. Remember the bulkhead? Jump the red wave, then get back in close. I’ll count you in.");
            case FRIENDS -> new Line("Daren Vos",Gathering.helped(p) ? "I remember your hand on Ilum. I owe you a head start. After that I stand with Sera."
                    : "We trained for this in pairs. You taught Sera how to switch places without dropping her guard. Remember?");
            case HEART -> new Line("Vex",sith(p) ? "Both blades are down. I’ve turned the emitter away from the inhabited systems. The pulse is yours. Kneel at the heart to light the beacon."
                    : "His heartbeat stopped. The ring is still counting. Hold Jori’s token to the heart. Give the light a way back out.");
            case LEGACY -> new Line(sith(p) ? "Vex" : "Sera Korr",sith(p)
                    ? "A crimson beacon crosses Wild Space. Coruscant calls itself an Empire now. Broadcast our challenge or erase the coordinates? I’ve saved room for one last order."
                    : "The ring went dark. For one awful second I couldn’t feel you. Then I could feel everyone. There’s a chair waiting at the Council. Or a ship, if you’d rather come with us.");
        };
    }

    private static Page epilogue(ServerPlayer p,Option home) {
        String title=ending(p);
        String letter=switch (title) {
            case "Voice of the Council" -> "Your first motion passes by one vote. From now on a distress call goes to every tug in range. No one at that table can bury it again.";
            case "The Wayseeker" -> "Sera takes first watch. Vex plots a course past the last light on the chart. Your first students are already asleep in the cargo nets.";
            case "Rival to the Empire" -> "The Eclipse broadcasts your challenge on every Imperial frequency. By dawn a dozen systems have answered with the coordinates of their garrisons.";
            default -> "Vex deletes the last heading. Beyond the Rim a fleet kneels to a ruler whose name the Empire has struck from every map.";
        };
        String witness=sith(p) ? (chose(p,IRIN) ? " Irin’s pod reaches Berth Seven." : " Irin’s shuttle never comes.")
                + (chose(p,RYN_ALIVE) ? " Ryn takes his place at your right hand." : " Your apprentice’s chair stays empty.")
                : (chose(p,DAREN) ? " Daren teaches the youngest to catch one another." : " A helmet arrives from Tython, full of snow.")
                + (chose(p,IRIN) ? " Irin comes home for tea." : " Rook sets out Irin’s cup.");
        return scene(0,sith(p)?"ignition":"vault",title,"Epilogue  /  Berth Seven",letter+witness,
                "Your title is recorded. The galaxy remains open.",home,sith(p) ? choice("Overworld",EARTH) : choice("Visit Ilum",ILUM),TASKS);
    }
    private StarlightPages() {}
}
