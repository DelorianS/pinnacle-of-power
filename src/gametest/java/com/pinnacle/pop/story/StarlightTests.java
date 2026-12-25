package com.pinnacle.pop.story;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.QuestPacket;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.space.Galaxy;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import static com.pinnacle.pop.story.Campaign.*;
import static com.pinnacle.pop.story.CampaignTests.*;
import static com.pinnacle.pop.story.Starlight.*;
import static com.pinnacle.pop.story.Starlight.Beat.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class StarlightTests {
    private static void move(ServerPlayer p,BlockPos at) {
        p.moveTo(Vec3.atBottomCenterOf(at));
        p.setOnGround(true);
    }
    private static void ticks(ServerPlayer p,int time,boolean sneak) {
        p.setShiftKeyDown(sneak);
        for (int i=0;i<time;i++) StarlightEncounter.tick(p);
    }
    private static void pulse(ServerPlayer p,Beat b) {
        for (int i=0;i<StarlightEncounter.locks(p,b);i++) {
            ticks(p,18+6*i,true);
            ticks(p,1,false);
        }
    }
    private static void answer(ServerPlayer p,int index) {
        open(p,0);
        choose(p,visuals(p).token,index);
    }
    private static void play(GameTestHelper h,ServerPlayer p,boolean first) {
        var b=beat(p);
        for (int x : new int[]{-4,4}) for (int z : new int[]{-4,4})
            p.serverLevel().getChunkAt(b.pos.offset(x,0,z));
        move(p,b.pos);
        h.assertTrue(!p.serverLevel().getBlockState(b.pos.below()).isAir(),"Grounded at "+b);
        h.assertTrue(p.serverLevel().noCollision(p),"Accessible objective "+b);
        Quests.refresh(p);
        h.assertTrue(Quests.status(p,mission(p))==Quests.Status.ACTIVE,"Quest active at "+b);
        switch (b.kind) {
            case LINK -> ticks(p,28,true);
            case GUARD -> {
                for (int n=1;n<=270 && beat(p)==b;n++) {
                    move(p,n%54==44 ? b.pos.above() : b.pos);
                    ticks(p,1,true);
                }
            }
            case PULSE -> pulse(p,b);
            case RUN -> {
                move(p,target(p));
                ticks(p,1,false);
                for (int x : new int[]{-4,4}) for (int z : new int[]{-4,4})
            p.serverLevel().getChunkAt(b.pos.offset(x,0,z));
        move(p,b.pos);
                ticks(p,1,false);
            }
            case CORE -> ticks(p,70,true);
            case CHOICE -> answer(p,first || b==WARBLADE && !trusted(p) ? 0 : 1);
            case DUEL -> {
                if (quiet(p)) pulse(p,b);
                else {
                    ticks(p,1,false);
                    var mobs=StarlightEncounter.opponents(p);
                    h.assertTrue(mobs.stream().allMatch(m -> m.isAddedToWorld() && m.level()==p.level()),
                            "Duel actors in the real world");
                    h.assertTrue(!mobs.isEmpty(),"Spawned encounter "+b);
                    if (b==FRIENDS) h.assertTrue(mobs.size()==2,"Both friends present");
                    if (b==DESERTER && trusted(p)) mobs.get(0).setHealth(25);
                    else for (int pass=0;pass<16 && beat(p)==b;pass++) {
                        // This route runs synchronously. Simulate separate swings across the
                        // vanilla hurt cooldown while retaining armor and elite damage limits.
                        for (var m:mobs) if (!m.isRemoved() && !m.isInvulnerable()) {
                            m.invulnerableTime=0;
                            m.hurt(p.damageSources().playerAttack(p),24);
                        }
                        ticks(p,1,false);
                    }
                    if (beat(p)==b) ticks(p,1,false);
                }
            }
        }
        p.setShiftKeyDown(false);
        h.assertTrue(beat(p)!=b,"Completed "+b);
    }

    private static void route(GameTestHelper h,boolean dark,boolean first,String title) {
        var p=actor(h.getLevel(),dark ? Stage.SITH : Stage.MASTER);
        try {
            p.tickCount=100;
            Quests.refresh(p);
            PowerData.root(p).getCompound("jedi_trials").putBoolean(first ? "daren" : "shard",true);
            data(p).putBoolean("broadcast",first);
            data(p).putInt("inquiry",5);
            data(p).putInt("doubts",first?0:2);
            h.assertTrue(Quests.status(p,dark?Quest.ALLIANCES:Quest.OBSIDIAN)==Quests.Status.CLOSED,"Opposite route stays closed");
            h.assertTrue(Quests.status(p,dark?Quest.LORD_OF_ASH:Quest.MASTER_OF_DAWN)==Quests.Status.LOCKED,"No shortcut to the ring");
            h.assertTrue(trusted(p)==first && StarlightEncounter.locks(p,BOMB)==(first?1:3),"Ilum and the inquiry change the route");
            int start=PowerData.skillPoints(p);
            for (int n=0; n<26 && beat(p)!=null; n++) {
                var current=beat(p);
                if (!begun(p) || !here(p,current)) {
                    p.setOnGround(true);
                    answer(p,0);
                    if (!here(p,current)) {
                        var level=Galaxy.level(p.server,mission(p).place.world());
                        var dock=net.minecraft.core.BlockPos.of(data(p).getLong("fix"));
                        flyCourse(h,p,level,dock);
                        if (level.getChunkSource().getGenerator() instanceof StorySite) {
                            int surface=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,dock.getX(),dock.getZ());
                            h.assertTrue(surface<=dock.getY()+1,"Open landing at "+current+" (surface "+surface+")");
                        }
                    }
                    h.assertTrue(here(p,current) && begun(p),"Passage to "+current);
                }
                var previous=mission(p);
                play(h,p,first);
                if (previous!=mission(p)) h.assertTrue(Quests.status(p,previous)==Quests.Status.READY,
                        previous+" pays without claiming an earlier reward");
                if (current==CALL) h.assertTrue(beat(p)==(first ? WEST_FURNACE : PATROL),"Tracing bypasses the patrol");
                if (current==WARBLADE) h.assertTrue(chose(p,DAREN)==first,"Only a trusted Daren joins");
            }
            h.assertTrue(ending(p).equals(title) && StoryGuide.current(p)==StoryGuide.NONE,"Permanent ending "+title);
            h.assertTrue(PowerData.skillPoints(p)==start+3,"Ending pays three points");
            decide(p,!first);
            h.assertTrue(PowerData.skillPoints(p)==start+3 && ending(p).equals(title),"No repeat ending");
            h.assertTrue(Quests.claim(p,dark?Quest.IRON_CROWN:Quest.A_NEW_DAWN),"Final claim");
        } finally { discard(p); }
    }

    @GameTest(template="arena",batch="starlight") public static void council(GameTestHelper h) {
        route(h,false,true,"Voice of the Council"); h.succeed();
    }
    @GameTest(template="arena",batch="starlight") public static void wayseeker(GameTestHelper h) {
        route(h,false,false,"The Wayseeker"); h.succeed();
    }
    @GameTest(template="arena",batch="starlight") public static void rival(GameTestHelper h) {
        route(h,true,true,"Rival to the Empire"); h.succeed();
    }
    @GameTest(template="arena",batch="starlight") public static void hiddenHand(GameTestHelper h) {
        route(h,true,false,"The Hidden Hand"); h.succeed();
    }

    @GameTest(template="arena",batch="starlight") public static void checkpoints(GameTestHelper h) {
        var l=Galaxy.level(h.getLevel().getServer(),StorySite.VAULT);
        var p=actor(l,Stage.MASTER);
        var other=actor(l,Stage.SITH);
        try {
            data(p).putString("starlight",MEMORY.name());
            data(p).putInt("echoesBonus",3);
            move(p,MEMORY.pos);
            ticks(p,6,true);
            ticks(p,1,false);
            h.assertTrue(beat(p)==MEMORY,"Early release ignored");
            play(h,p,true);
            ticks(p,1,false);
            move(p,MEMORY.pos.east(6));
            ticks(p,181,false);
            h.assertTrue(beat(p)==DEBT && target(p).equals(MEMORY.pos),"Timeout returns the spark");
            Campaign.clone(new PlayerEvent.Clone(other,p,true));
            h.assertTrue(beat(other)==DEBT && !sith(other),"Checkpoint survives death");
            var wire=new FriendlyByteBuf(Unpooled.buffer());
            try {
                QuestPacket.View.encode(Quests.view(other,true),wire);
                var guide=QuestPacket.View.decode(wire).guide();
                h.assertTrue(guide.mission()==Quest.MASTER_OF_DAWN && guide.waypoint().equals(MEMORY.pos)
                        && !wire.isReadable(),"Journal waypoint after death");
            } finally { wire.release(); }
            data(p).putString("starlight",LEGACY.name());
            move(p,LEGACY.pos);
            open(p,0);
            int token=visuals(p).token;
            move(p,LEGACY.pos.south(12));
            choose(p,token,0);
            move(p,LEGACY.pos);
            choose(p,token,1);
            h.assertTrue(ending(p).isEmpty(),"Out-of-range and stale responses rejected");
        } finally { discard(p); discard(other); }
        h.succeed();
    }
}
