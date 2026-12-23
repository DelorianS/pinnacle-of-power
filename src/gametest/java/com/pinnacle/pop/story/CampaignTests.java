package com.pinnacle.pop.story;

import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.item.BlasterItem;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.entity.PlasmaBolt;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.mmo.GalacticEvents;
import com.pinnacle.pop.net.SyncPacket;
import com.pinnacle.pop.power.ForcePath;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.exile.ExileWorlds;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.Powers;
import com.pinnacle.pop.power.SkillTree;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.QuestPacket;
import com.pinnacle.pop.quest.Deed;
import com.pinnacle.pop.quest.Quests.Status;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.trials.TrialGenerator;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static com.pinnacle.pop.story.Campaign.*;
import static com.pinnacle.pop.story.Campaign.Stage.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class CampaignTests {
    static ServerPlayer actor(ServerLevel level,Stage initial) {
        var p=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),"Traveller")) {
            @Override public boolean hasDisconnected() { return false; }
        };
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND),p) {
            @Override public void send(Packet<?> packet) {}
        };
        data(p).putString("stage",initial.name());
        level.addNewPlayer(p);
        return p;
    }
    static void discard(ServerPlayer p) {
        clear(p);
        p.serverLevel().removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
    }
    private static void kneel(ServerPlayer p,BlockPos at,int ticks) {
        p.moveTo(Vec3.atBottomCenterOf(at));
        p.setShiftKeyDown(true);
        p.setOnGround(true);
        for (int i=0;i<ticks;i++) Visions.tick(p,stage(p),visuals(p));
    }
    private static void answer(ServerPlayer p,int index) { choose(p,visuals(p).token,index); }

    @GameTest(template="arena",batch="chronicle")
    public static void twinSuns(GameTestHelper h) {
        var l=Galaxy.level(h.getLevel().getServer(),TatooineTowns.WORLD);
        h.assertTrue(l!=null,"Tatooine must exist even without the expansion");
        var gate=portPosition(l);
        h.assertTrue(l.isEmptyBlock(gate) && l.isEmptyBlock(gate.above()) && l.getBlockState(gate.below()).isSolid(),
                "Safe ground at arrival");
        h.assertTrue(!l.isEmptyBlock(gate.offset(0,13,-8)),"Mos Eisley gateway generated");
        var p=actor(l,CALL);
        try {
            p.moveTo(Vec3.atBottomCenterOf(gate));
            open(p,0);
            var wire=visuals(p).page.wire(7);
            var b=new FriendlyByteBuf(Unpooled.buffer());
            try {
                wire.encode(b);
                h.assertTrue(wire.equals(StoryWire.Page.decode(b)),"Opening scene round trip");
            } finally { b.release(); }
            h.assertTrue(StoryGuide.current(p).title().contains("1/3"),"Opening cue");
            answer(p,0);
            int oldToken=visuals(p).token;
            clear(p);
            open(p,0);
            h.assertTrue(visuals(p).page.branch()==1 && StoryGuide.current(p).title().contains("2/3"),
                    "Return to the token after closing the conversation");
            choose(p,oldToken,0);
            h.assertTrue(bookmark(p)==1,"Bookmarks do not restore old choice tokens");
            answer(p,0);
            clear(p);
            open(p,0);
            h.assertTrue(visuals(p).page.branch()==2 && StoryGuide.current(p).title().contains("3/3"),
                    "Closing at the final choice does not select a career");
            answer(p,1);
            h.assertTrue(bookmark(p)==0 && StoryGuide.current(p).title().equals("Berth Seven"),
                    "Leaving the opening clears its bookmark and changes the cue");
            h.assertTrue(stage(p)==RUNAWAY && !canTrain(p),"Runaway");
            int token=visuals(p).token;
            choose(p,token,0);
            choose(p,token,1);
            h.assertTrue(stage(p)==SMUGGLER && p.getInventory().countItem(SpaceRegistry.STARSHIP.get())==1,
                    "Replaying a choice cannot change career or duplicate the ship");
            h.assertTrue(GalacticLevel.total(p)==35,"Only the career choice pays XP");
        } finally { discard(p); }
        h.succeed();
    }

    @GameTest(template="arena",batch="chronicle")
    public static void threeThreads(GameTestHelper h) {
        var l=h.getLevel().getServer().getLevel(ExileWorlds.DATHOMIR);
        var p=actor(l,WITCH);
        var copy=actor(l,LEGACY);
        try {
            var tree=ExileWorlds.shrine(ExileWorlds.DATHOMIR);
            kneel(p,tree,40);
            h.assertTrue(!sorcery(p),"Cannot skip to the last thread");
            kneel(p,tree.south(28),40);
            kneel(p,tree.south(14),40);
            h.assertTrue(!sorcery(p),"Two incomplete threads");
            kneel(p,tree,80);
            h.assertTrue(sorcery(p) && PowerData.skillPoints(p)==4,"Initiation happens once");
            h.assertTrue(GalacticLevel.total(p)==90,"Each thread grants XP once");
            Campaign.clone(new PlayerEvent.Clone(copy,p,true));
            data(p).remove("sorcery");
            h.assertTrue(sorcery(copy) && stage(copy)==WITCH,"Death keeps a deep copy");
            var saved=new CompoundTag();
            copy.saveWithoutId(saved);
            PowerData.root(copy).remove("chronicle");
            copy.load(saved);
            h.assertTrue(sorcery(copy) && stage(copy)==WITCH,"Reload restores Witch path");
        } finally { discard(p); discard(copy); }
        h.succeed();
    }

    @GameTest(template="arena",batch="chronicle")
    public static void tombPassage(GameTestHelper h) {
        var visitor=actor(h.getLevel(),LEGACY);
        try {
            for (Stage step:Stage.values()) {
                data(visitor).putString("stage",step.name());
                var choices=Chapters.page(visitor,0).options();
                long routes=choices.stream().filter(opt -> opt.action()==Chapters.Action.VISIT_TOMB).count();
                h.assertTrue(routes==(step==LEGACY || step==LIGHT || step==MASTER || step==SITH ? 1 : 0),"Moraband passage for "+step);
                h.assertTrue(stage(visitor)==step,"Reading the invitation preserves "+step);
            }
        } finally { discard(visitor); }
        h.succeed();
    }

    static void flyCourse(GameTestHelper h,ServerPlayer p,ServerLevel target,BlockPos gate) {
        var start=p.serverLevel();
        h.assertTrue(start!=target && data(p).getString("course").equals(target.dimension().location().toString())
                && !fly(p),"Charting cannot move a pedestrian");
        var ship=com.pinnacle.pop.registry.ModEntities.STARSHIP.get().create(start);
        ship.moveTo(p.getX(),285,p.getZ(),0,0);
        start.addFreshEntity(ship);
        h.assertTrue(p.startRiding(ship,true),"Pilot takes the seat");
        open(p,0);
        h.assertTrue(visuals(p).page.options().get(0).action()==Chapters.Action.ENGAGE,"Pilot can engage from Story");
        answer(p,0);
        h.assertTrue(ship.jumpTicks()==com.pinnacle.pop.entity.Starship.JUMP_TICKS,"Pilot engages course");
        for (int i=1;i<com.pinnacle.pop.entity.Starship.JUMP_TICKS;i++) ship.tick();
        h.assertTrue(p.level()==start && ship.jumpTicks()==1,"Full countdown required");
        ship.tick();
        h.assertTrue(p.level()==target && p.getVehicle()!=null && !data(p).contains("course"),"Ship and pilot arrive together");
        var next=p.getVehicle();
        p.stopRiding();
        next.discard();
        p.moveTo(Vec3.atBottomCenterOf(gate));
        p.setOnGround(true);
    }

    @GameTest(template="arena",batch="chronicle")
    public static void liftRide(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),com.pinnacle.pop.city.Coruscant.CITY);
        var p=actor(level,Stage.LEGACY);
        var pad=new BlockPos(96,84,-26);
        try {
            p.moveTo(Vec3.atBottomCenterOf(pad.above()));
            var hit=new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pad),net.minecraft.core.Direction.UP,pad,false);
            level.getBlockState(pad).use(level,p,InteractionHand.MAIN_HAND,hit);
            var car=p.getVehicle();
            h.assertTrue(car instanceof com.pinnacle.pop.city.LiftCar && p.getY()==85,"Board at the actual dock");
            var saved=new net.minecraft.nbt.CompoundTag();
            h.assertTrue(car.save(saved) && saved.getInt("Destination")==-15,"Save the occupied car");
            car.discard();
            saved.putLong("Elapsed",108);
            var restored=com.pinnacle.pop.registry.ModEntities.LIFT_CAR.get().create(level);
            restored.load(saved);
            level.addFreshEntity(restored);
            p.startRiding(restored,true);
            restored.tick();
            h.assertTrue(Math.abs(restored.getY()-35.5)<.01,"Resume halfway after reconnect");
            restored.discard();
        } finally { discard(p); }
        h.succeed();
    }

    @GameTest(template="arena",batch="chronicle")
    public static void recorder(GameTestHelper h) {
        var p=actor(h.getLevel(),CALL);
        try {
            p.moveTo(0,100,0,0,0);
            int start=Credits.get(p);
            data(p).putInt("watch",0);
            for (int i=0;i<18000;i++) {
                int cue=(i-FirstWatch.FIRST)/FirstWatch.INTERVAL;
                p.setOnGround(true);
                p.setShiftKeyDown(cue==2 || cue==5);
                FirstWatch.tick(p);
            }
            h.assertTrue(data(p).getInt("played")==6 && data(p).getInt("recovered")>=2,
                    "Recorder offers six playable fragments in fifteen minutes");
            h.assertTrue(Credits.get(p)>=start+50,"Pay for recovered fragments");
            int paid=Credits.get(p);
            for (int i=0;i<400;i++) FirstWatch.tick(p);
            h.assertTrue(Credits.get(p)==paid,"No repeat payout");
        } finally { discard(p); }
        h.succeed();
    }

    @GameTest(template="arena",batch="chronicle")
    public static void corruptJediPassage(GameTestHelper h) {
        var port=Galaxy.level(h.getLevel().getServer(),TatooineTowns.WORLD);
        var gate=portPosition(port);
        for (Stage step:new Stage[]{HUNTER,SMUGGLER}) {
            var p=actor(h.getLevel(),step);
            try {
                p.setOnGround(true);
                open(p,0);
                h.assertTrue(visuals(p).page.options().stream().noneMatch(o->o.action()==Chapters.Action.FIND_ESCORT),
                        "Varo requires an established career");
                data(p).putBoolean("veteran",true);
                open(p,0);
                var options=visuals(p).page.options();
                int meet=options.size()-1;
                h.assertTrue(options.get(meet).action()==Chapters.Action.FIND_ESCORT,"Find Varo");
                answer(p,meet);
                flyCourse(h,p,port,gate);
                h.assertTrue(p.level()==port && atEscort(p),"Meet at Mos Eisley before crossing");
                p.tickCount+=30;
                open(p,0);
                answer(p,meet);
                h.assertTrue(visuals(p).page.options().get(0).action()==Chapters.Action.ACCEPT_ESCORT,"Escort offered");
                p.moveTo(Vec3.atBottomCenterOf(gate.south(15)));
                answer(p,0);
                h.assertTrue(p.level()==port && visuals(p).page.branch()==0,"Stale acceptance rejected");
                p.moveTo(Vec3.atBottomCenterOf(gate));
                answer(p,meet);
                p.setOnGround(true);
                answer(p,0);
                flyCourse(h,p,p.server.getLevel(ExileWorlds.MORABAND),ExileWorlds.landing(ExileWorlds.MORABAND));
                h.assertTrue(p.level().dimension()==ExileWorlds.MORABAND && stage(p)==step,"Escorted crossing for "+step);
                Visions.tick(p,step,visuals(p));
                h.assertTrue(visuals(p).actors!=null,"Varo accompanies the player");
                p.tickCount+=410;
                Visions.tick(p,step,visuals(p));
                h.assertTrue(visuals(p).actors==null,"Varo leaves the landing");
                h.assertTrue(Chapters.page(p,0).options().stream().anyMatch(o -> o.action()==Chapters.Action.RETURN_PORT),"Free return");
                open(p,0);
                h.assertTrue(visuals(p).page.scene().equals("tomb") && tombVisit(p),"Pause the career during the tomb visit");
                answer(p,1);
                h.assertTrue(!tombVisit(p) && stage(p)==step && jobs(p)==0 && !visuals(p).page.scene().equals("tomb"),
                        "Resuming restores the same career without adding jobs");
                h.assertTrue(GalacticLevel.total(p)==0,"No XP for shuttling or rereading a page");
            } finally { discard(p); }
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="chronicle")
    public static void twoOaths(GameTestHelper h) {
        var l=h.getLevel().getServer().getLevel(ExileWorlds.MORABAND);
        for (int choice=0;choice<2;choice++) {
            var p=actor(l,INITIATE);
            try {
                var trial=new CompoundTag();
                PowerData.root(p).put("jedi_trials",trial);
                var altar=ExileWorlds.shrine(ExileWorlds.MORABAND);
                kneel(p,altar.south(28),40);
                h.assertTrue(!data(p).contains("echoes"),"No early audience");
                trial.putString("stage","STRIKE");
                advance(p);
                h.assertTrue(stage(p)==PADAWAN,"Forging makes a Padawan");
                trial.putString("stage","DEFENCE");
                advance(p);
                h.assertTrue(stage(p)==KNIGHT && !mayDefend(p),"A newly sworn Knight must still face the gate");
                kneel(p,altar.south(28),40);
                h.assertTrue(echoes(p)==0 && !canVisit(p) && Shatterpoint.mission(p)==Quest.ARCHIVE_HEIST
                        && Quests.status(p,Quest.CHART_MORABAND)==Status.LOCKED,"No early echo or chart at knighthood");
                data(p).putInt("archiveHeist",ArchiveHeist.STEPS);
                data(p).putInt("redSand",RedSand.STEPS);
                data(p).putInt("inquiry",5);
                h.assertTrue(StoryGuide.current(p).task().contains("28"),"First echo on arrival");
                for (int z:new int[]{28,14,0}) {
                    kneel(p,altar.south(z),40);
                    if (z!=0) {
                        int count=echoes(p);
                        kneel(p,altar.south(z-14),40);
                        h.assertTrue(echoes(p)==count && waitingForEcho(p),"Must answer before the next echo");
                        p.moveTo(Vec3.atBottomCenterOf(altar.south(z)));
                        answer(p,choice);
                    }
                }
                Quests.refresh(p);
                h.assertTrue(Quests.status(p,Quest.RED_ECHOES)==Status.READY &&
                        Quests.status(p,Quest.ANSWER_KAMINO)==Status.ACTIVE && Quests.status(p,Quest.ASHFALL)==Status.ACTIVE,"The gate opens after three echoes");
                h.assertTrue(StoryGuide.current(p).task().contains("spirits"),"The audience follows the third echo");
                answer(p,0);
                p.moveTo(Vec3.atBottomCenterOf(altar.south(12)));
                answer(p,choice);
                h.assertTrue(stage(p)==KNIGHT,"A stale choice away from the shrine is invalid");
                p.moveTo(Vec3.atBottomCenterOf(altar));
                open(p,0);
                answer(p,0);
                answer(p,choice);
                h.assertTrue(stage(p)==(choice==0?SITH:LIGHT),"Separate moral choices");
                h.assertTrue(Quests.status(p,choice==0?Quest.ASHFALL:Quest.ANSWER_KAMINO)==Status.READY && venators(p)==0,
                        "Choosing an oath does not award a fleet");
                if (choice==0) {
                    h.assertTrue(Quests.status(p,Quest.STORM_OVER_KAMINO)==Status.CLOSED &&
                            Quests.status(p,Quest.ASHFALL)==Status.READY,"Sith branch replaces Kamino");
                    h.assertTrue(StoryGuide.sithLesson(p)==Quest.SILENCE,"First lesson follows the oath");
                    Quests.record(p,Deed.CRUSH);
                    h.assertTrue(Quests.progress(p,Quest.IRON_GRIP)==0,"Cannot skip Choke");
                    Quests.record(p,Deed.CHOKE);
                    Quests.record(p,Deed.CRUSH);
                    Quests.record(p,Deed.CRUSH);
                    Quests.record(p,Deed.LIGHTNING);
                    h.assertTrue(Quests.status(p,Quest.NO_MASTERS)==Status.ACTIVE,"Successful arts open the final duel");
                    h.assertTrue(StoryGuide.sithLesson(p)==Quest.NO_MASTERS,"Turn-ins do not gate the next story beat");
                    Quests.record(p,Deed.DUELIST);
                    h.assertTrue(StoryGuide.current(p).title().equals(Quest.OBSIDIAN.title) && Chapters.page(p,0).speaker().contains("home"),
                            "Ryn follows the training prompts");
                } else {
                    Quests.record(p,Deed.CHOKE);
                    h.assertTrue(Quests.status(p,Quest.SILENCE)==Status.CLOSED &&
                            Quests.progress(p,Quest.SILENCE)==0,"A Jedi cannot complete Sith deeds");
                }
                h.assertTrue(SkillTree.isUnlocked(p,Powers.FORCE_LIGHTNING)==(choice==0),"Lightning follows the oath");
            } finally { discard(p); }
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="chronicle")
    public static void huntingCareer(GameTestHelper h) {
        var p=actor(h.getLevel(),RUNAWAY);
        try {
            var ledger=new CompoundTag();
            ledger.putInt("wins",7);
            PowerData.root(p).put("hunter_ledger",ledger);
            open(p,0);
            answer(p,1);
            h.assertTrue(stage(p)==HUNTER && jobs(p)==0,"Existing jobs do not pay twice");
            h.assertTrue(!canPledge(p,com.pinnacle.pop.mmo.GalacticFaction.SITH_COVENANT),"No early Sith allegiance");
            h.assertTrue(Quests.progress(p,Quest.FIRST_FEE)==0 && Quests.status(p,Quest.FIRST_CONTRACT)==Status.READY,
                    "Lifetime files stay separate from the new career");
            ledger.putInt("wins",9);
            Quests.refresh(p);
            Quests.record(p,Deed.LIVE_PALACE);
            h.assertTrue(Quests.progress(p,Quest.MATCHED_PAIR)==2 && Quests.progress(p,Quest.LIVING_PROOF)==0,
                    "Two new jobs and no early palace credit");
            h.assertTrue(!canVisit(p),"Two new jobs are short of the escort requirement");
            ledger.putInt("wins",10);
            h.assertTrue(canVisit(p),"The third new job unlocks Varo");
            Quests.refresh(p);
            Quests.record(p,Deed.PALACE_BOUNTY);
            h.assertTrue(Quests.progress(p,Quest.LIVING_PROOF)==0,"Eliminations cannot replace live captures");
            Quests.record(p,Deed.LIVE_PALACE);
            h.assertTrue(Quests.status(p,Quest.LIVING_PROOF)==Status.READY,"A live palace handoff completes the route");
            advance(p);
            advance(p);
            h.assertTrue(p.getInventory().countItem(com.pinnacle.pop.registry.Arsenal.DUAL_WESTAR34.get())==1,
                    "Exactly one career reward");
        } finally { discard(p); }
        h.succeed();
    }

    @GameTest(template="arena",batch="chronicle")
    public static void lastVow(GameTestHelper h) {
        var p=actor(Galaxy.level(h.getLevel().getServer(),TrialGenerator.ILUM),LIGHT);
        try {
            var seal=com.pinnacle.pop.trials.JediTrials.council().south();
            kneel(p,seal,80);
            h.assertTrue(stage(p)==LIGHT,"The evacuation is required");
            var trial=new CompoundTag();
            trial.putString("stage","KNIGHT");
            PowerData.root(p).put("jedi_trials",trial);
            Quests.refresh(p);
            h.assertTrue(venators(p)==1 && Quests.status(p,Quest.LAST_VIGIL)==Status.ACTIVE,
                    "The normal Kamino defence grants command before mastery");
            Quests.track(p,Quest.LAST_VIGIL);
            kneel(p,seal,80);
            h.assertTrue(venators(p)==3 && Quests.claim(p,Quest.LAST_VIGIL)
                    && Quests.tracked(p)==Quest.LINE_OF_BATTLE,"The vigil opens the fleet objective");
            h.assertTrue(stage(p)==MASTER && SkillTree.isUnlocked(p,Powers.FORCE_AEGIS),"Final vigil grants mastery");
            h.assertTrue(StoryGuide.current(p).task().contains("orbit"),"Fleet command follows mastery");
            Quests.record(p,Deed.FLEET_VICTORY);
            h.assertTrue(StoryGuide.current(p).title().equals(Quest.ALLIANCES.title) && Chapters.page(p,0).chapter().equals("The fourth cup"),
                    "The first fleet victory opens Sera’s call");
        } finally { discard(p); }
        h.succeed();
    }

    @GameTest(template="arena",batch="chronicle")
    public static void galacticLevelCurve(GameTestHelper h) {
        int total=0;
        for (int level=1;level<GalacticLevel.MAX;level++) {
            var start=GalacticLevel.at(total);
            int cost=(int)Math.round(100*Math.pow(1.08,level-1));
            h.assertTrue(start.level()==level && start.required()==cost && start.progress()==0,"Curve at "+level);
            total+=cost;
            h.assertTrue(GalacticLevel.at(total-1).progress()==cost-1,"Before threshold "+level);
        }
        h.assertTrue(GalacticLevel.at(total).level()==GalacticLevel.MAX && GalacticLevel.at(total).fraction()==1,
                "Maximum level is a full bar");
        var p=actor(h.getLevel(),SMUGGLER);
        var copy=actor(h.getLevel(),LEGACY);
        try {
            PowerData.setSkillPoints(p,7);
            PowerData.setPeakLevel(p,30);
            p.experienceLevel=9;
            GalacticLevel.award(p,99);
            h.assertTrue(PowerData.skillPoints(p)==7 && Credits.get(p)==0,"No early payouts");
            GalacticLevel.award(p,400);
            var state=GalacticLevel.at(GalacticLevel.total(p));
            h.assertTrue(state.level()==5 && state.progress()==48 && Credits.get(p)==250
                    && PowerData.skillPoints(p)==11,"Multiple levels carry excess XP and pay once");
            h.assertTrue(p.experienceLevel==9 && PowerData.peakLevel(p)==30 && !SkillTree.isUnlocked(p,Powers.FORCE_PUSH),
                    "Preserve Minecraft XP and class restrictions");
            var packet=new SyncPacket(1,30,100,new int[]{0},0,11,new byte[]{1},ForcePath.UNTRAINED,false,499,false);
            var buf=new FriendlyByteBuf(Unpooled.buffer());
            try {
                SyncPacket.encode(packet,buf);
                var received=SyncPacket.decode(buf);
                h.assertTrue(received.galacticXp==499 && received.skillPoints==11 && !buf.isReadable(),"Level sync");
            } finally { buf.release(); }
            GalacticEvents.onClone(new PlayerEvent.Clone(copy,p,true));
            var saved=new CompoundTag();
            copy.saveWithoutId(saved);
            GalacticLevel.award(copy,100);
            copy.load(saved);
            h.assertTrue(GalacticLevel.total(copy)==499,"XP survives death and reload");
            GalacticLevel.award(p,Integer.MAX_VALUE);
            GalacticLevel.award(p,100);
            h.assertTrue(GalacticLevel.total(p)==total && Credits.get(p)==2500 && PowerData.skillPoints(p)==56,
                    "Overflow cannot exceed or repay the cap");
        } finally { discard(p); discard(copy); }
        h.succeed();
    }

    @GameTest(template="arena",batch="chronicle")
    public static void freightChapters(GameTestHelper h) {
        var p=actor(h.getLevel(),SMUGGLER);
        try {
            var ledger=new CompoundTag();
            PowerData.root(p).put("spice_runner",ledger);
            data(p).putInt("baseline",4);
            var pages=new java.util.HashSet<String>();
            for (int n=0;n<=3;n++) {
                ledger.putInt("completed",4+n);
                advance(p);
                pages.add(Chapters.page(p,0).text());
                var guide=StoryGuide.current(p);
                h.assertTrue(n==3 ? guide==StoryGuide.NONE : guide.title().contains(n+"/3"),"Career job "+n);
            }
            h.assertTrue(pages.size()==4 && p.getInventory().countItem(SpaceRegistry.FALCON.get())==1,
                    "Each payment changes the conversation through the Falcon handover");
            var job=new CompoundTag();
            job.putBoolean("capital",true);
            ledger.put("consignment",job);
            h.assertTrue(StoryGuide.current(p).task().contains("/spice"),"New jobs resume guidance");
            var journey=new java.util.HashSet<String>();
            journey.add(Chapters.page(p,0).text());
            job.putInt("stash",1);
            journey.add(Chapters.page(p,0).text());
            job.putLong("inspect",1);
            job.putInt("pulse",45);
            journey.add(Chapters.page(p,0).text());
            job.putInt("pulse",com.pinnacle.pop.net.SpicePacket.HIT);
            journey.add(Chapters.page(p,0).text());
            h.assertTrue(Chapters.page(p,0).objective().contains("scan") && Chapters.page(p,0).options().stream()
                    .noneMatch(o -> o.action()==Chapters.Action.FIND_ESCORT),"Customs precedes passage");
            job.remove("inspect");
            job.putBoolean("cleared",true);
            journey.add(Chapters.page(p,0).text());
            h.assertTrue(journey.size()==5 && Chapters.page(p,0).text().contains("unload"),
                    "Fixer follows packing, flight, scan, verdict and handover");
            h.assertTrue(StoryGuide.current(p).task().contains("Coruscant"),"Correct receiving desk");
        } finally { discard(p); }
        h.succeed();
    }

    @GameTest(template="arena",batch="chronicle")
    public static void catchTheWisp(GameTestHelper h) {
        var p=actor(Galaxy.level(h.getLevel().getServer(),ExileWorlds.DATHOMIR.location()),WITCH);
        try {
            var tree=ExileWorlds.shrine(ExileWorlds.DATHOMIR);
            for (int i=0;i<3;i++) {
                var at=tree.south(28-i*14);
                kneel(p,at,0);
                for (int frame=0;frame<8;frame++) {
                    p.tickCount++;
                    var diff=Visions.wisp(at,p.tickCount,i).subtract(p.getEyePosition());
                    p.setYRot((float)Math.toDegrees(Math.atan2(-diff.x,diff.z)));
                    p.setXRot((float)-Math.toDegrees(Math.atan2(diff.y,diff.horizontalDistance())));
                    Visions.tick(p,WITCH,visuals(p));
                }
                h.assertTrue(data(p).getInt("threadsBonus")==i+1,"Following wisp "+i);
            }
            h.assertTrue(sorcery(p) && GalacticLevel.total(p)==135,"One bonus per thread");
            h.assertTrue(visuals(p).page.text().contains("Three lights"),"Venn remembers the perfect rite");
        } finally { discard(p); }
        h.succeed();
    }

    @GameTest(template="arena",batch="chronicle")
    public static void inquiry(GameTestHelper h) {
        var p=actor(Galaxy.level(h.getLevel().getServer(),TrialGenerator.ILUM),KNIGHT);
        try {
            Quests.refresh(p);
            h.assertTrue(Quests.status(p,Quest.ARCHIVE_HEIST)==Status.ACTIVE
                    && Quests.status(p,Quest.RED_SAND)==Status.LOCKED,"Field missions open in order");
            var buffer=new FriendlyByteBuf(Unpooled.buffer());
            try {
                var journal=Quests.view(p,true);
                QuestPacket.View.encode(journal,buffer);
                var decoded=QuestPacket.View.decode(buffer);
                h.assertTrue(decoded.guide().equals(journal.guide()) && !buffer.isReadable()
                        && decoded.guide().destination(Quest.ARCHIVE_HEIST,0).x()==180,"Live mission marker across the wire");
            } finally { buffer.release(); }
            data(p).putInt("archiveHeist",ArchiveHeist.STEPS);
            Quests.refresh(p);
            h.assertTrue(Shatterpoint.mission(p)==Quest.RED_SAND && Quests.status(p,Quest.RED_SAND)==Status.ACTIVE,"Rook follows Sera");
            data(p).putInt("redSand",RedSand.STEPS);
            Quests.refresh(p);
            int before=PowerData.skillPoints(p);
            PowerData.root(p).getCompound("jedi_trials").putBoolean("daren",true);
            h.assertTrue(Shatterpoint.mission(p)==Quest.SHATTERPOINT && !canVisit(p),"Records need a hearing");
            for (int i=0;i<4;i++) {
                var point=Shatterpoint.target(p,Quest.SHATTERPOINT).south();
                p.moveTo(Vec3.atBottomCenterOf(point));
                p.setOnGround(true);
                open(p,0);
                if (i==0) {
                    p.moveTo(160.5,96,14.5);
                    answer(p,0);
                    h.assertTrue(Shatterpoint.progress(p)==0,"Remote testimony blocked");
                    p.moveTo(Vec3.atBottomCenterOf(point));
                    p.setOnGround(true);
                    open(p,0);
                }
                answer(p,0);
            }
            h.assertTrue(Shatterpoint.progress(p)==3 && !canVisit(p),"Wrong deduction can retry at the seal");
            answer(p,1);
            h.assertTrue(!canVisit(p),"Must decide who receives the record");
            int token=visuals(p).token;
            answer(p,0);
            choose(p,token,1);
            h.assertTrue(Shatterpoint.published(p) && canVisit(p) && PowerData.skillPoints(p)==before+1,
                    "Daren returns the favour once and the first decision stands");
            h.assertTrue(Quests.status(p,Quest.SHATTERPOINT)==Status.READY &&
                    Quests.status(p,Quest.CHART_MORABAND)==Status.ACTIVE,"The chart opens without claiming");
        } finally { discard(p); }
        h.succeed();
    }

    @GameTest(template="arena",batch="chronicle")
    public static void releaseOnTheChime(GameTestHelper h) {
        var p=actor(Galaxy.level(h.getLevel().getServer(),ExileWorlds.MORABAND.location()),KNIGHT);
        Campaign.login(new PlayerEvent.PlayerLoggedInEvent(p));
        h.assertTrue(canVisit(p) && Shatterpoint.mission(p)==null && Quests.status(p,Quest.ARCHIVE_HEIST)==Status.CLOSED,
                "A Knight already saved in the valley can continue without receiving free investigation rewards");
        try {
            var altar=ExileWorlds.shrine(ExileWorlds.MORABAND);
            kneel(p,altar.south(28),5);
            p.setShiftKeyDown(false);
            Visions.tick(p,KNIGHT,visuals(p));
            kneel(p,altar.south(28),15);
            p.moveTo(Vec3.atBottomCenterOf(altar));
            p.setShiftKeyDown(false);
            Visions.tick(p,KNIGHT,visuals(p));
            h.assertTrue(echoes(p)==0 && GalacticLevel.total(p)==0,"Early and off-site releases reset");
            for (int i=0;i<3;i++) {
                kneel(p,altar.south(28-14*i),14+i*3);
                p.setShiftKeyDown(false);
                Visions.tick(p,KNIGHT,visuals(p));
                h.assertTrue(echoes(p)==i+1 && data(p).getInt("echoesBonus")==i+1,"On-beat echo "+i);
            }
            h.assertTrue(GalacticLevel.total(p)==135 && visuals(p).page.text().contains("let go three times"),
                    "Veyr acknowledges all three releases");
            answer(p,0);
            h.assertTrue(visuals(p).page.options().size()==2 && stage(p)==KNIGHT,"Both oaths remain open");
        } finally { discard(p); }
        h.succeed();
    }

    @GameTest(template="arena",batch="chronicle")
    public static void fieldTraining(GameTestHelper h) {
        for (var role:new Stage[]{HUNTER,SMUGGLER}) {
            var p=actor(h.getLevel(),role);
            var copy=actor(h.getLevel(),LEGACY);
            try {
                PowerData.setSkillPoints(p,7);
                open(p,0);
                var options=visuals(p).page.options();
                var training=options.stream().filter(o->o.action()==Chapters.Action.TRAINING).findFirst();
                h.assertTrue(training.isPresent(),"Training between jobs before Varo unlocks");
                int index=options.indexOf(training.orElseThrow());
                answer(p,index);
                int token=visuals(p).token;
                answer(p,0);
                choose(p,token,0);
                h.assertTrue(PowerData.skillPoints(p)==6 && FieldTraining.COOLING.rank(p)==1,"One purchase per token");
                var specialty=FieldTraining.specialty(p);
                var other=role==HUNTER ? FieldTraining.SIGNAL : FieldTraining.BINDERS;
                h.assertFalse(other.buy(p),"Wrong career");
                for (int i=1;i<=3;i++) {
                    answer(p,1);
                    h.assertTrue(specialty.rank(p)==i,"Specialty rank "+i);
                }
                h.assertTrue(PowerData.skillPoints(p)==0 && visuals(p).page.options().size()==1,"No purchases without points");
                h.assertFalse(FieldTraining.COOLING.buy(p),"Cannot overspend");
                PowerData.setSkillPoints(p,8);
                h.assertFalse(specialty.buy(p),"Cannot exceed rank three");
                Campaign.clone(new PlayerEvent.Clone(copy,p,true));
                h.assertTrue(specialty.rank(copy)==3 && FieldTraining.COOLING.rank(copy)==1,"Training survives death");
                var gun=new ItemStack(Arsenal.DL44_BLASTER.get());
                copy.moveTo(h.absoluteVec(new Vec3(3,6,3)));
                copy.setItemInHand(InteractionHand.MAIN_HAND,gun);
                gun.use(copy.level(),copy,InteractionHand.MAIN_HAND);
                h.assertTrue(BlasterItem.heat(gun,copy.level())==27,"Cooling saves one heat after respawn");
                copy.level().getEntitiesOfClass(PlasmaBolt.class,copy.getBoundingBox().inflate(5),
                        bolt -> bolt.getOwner()==copy).forEach(Entity::discard);
                data(p).putString("stage",KNIGHT.name());
                h.assertTrue(specialty.rank(p)==0 && !FieldTraining.COOLING.buy(p),"Training is career-specific");
            } finally { discard(p); discard(copy); }
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="chronicle")
    public static void missionPacing(GameTestHelper h) {
        var job=GalacticLevel.Mission.FREIGHT;
        var first=GalacticLevel.at(0);
        var last=GalacticLevel.at(49018);
        h.assertTrue(job.payout(first,false)==95 && job.payout(first,true)==142,"Starting payouts preserved");
        h.assertTrue(last.level()==49 && last.required()==4021 && job.payout(last,false)==322
                && job.payout(last,true)==483,"Level 49 freight takes 13 normal or 9 matched runs");
        h.assertTrue(job.payout(GalacticLevel.at(Integer.MAX_VALUE),true)==0,"No payout above cap");
        h.succeed();
    }
}
