package com.pinnacle.pop.bounty;

import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.mmo.GalacticFaction;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.mmo.GalacticSpecies;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.QuestPacket;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Galaxy;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;
import static com.pinnacle.pop.bounty.Bounties.*;
import static com.pinnacle.pop.bounty.Contract.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class BountyTests {
    private static ServerPlayer hunter(ServerLevel level,BlockPos at) {
        level.getChunkAt(at);
        var p=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),"Hunter"));
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet,PacketSendListener listener) {}
        },p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(Vec3.atBottomCenterOf(at));
        level.addNewPlayer(p);
        return p;
    }

    private static BountyActor mark(ServerPlayer p,Contract j,int distance) {
        var actor=ModEntities.BOUNTY_ACTOR.get().create(p.level());
        actor.place(j.ordinal(),p.position().add(0,0,-distance),p,0);
        registerMark(p,j,actor);
        return actor;
    }

    private static BountyDuelist duel(ServerPlayer p,Contract j,int distance) {
        var actor=new BountyDuelist(p,j,p.position().add(0,0,-distance),0);
        registerMark(p,j,actor);
        return actor;
    }

    private static void registerMark(ServerPlayer p,Contract j,net.minecraft.world.entity.Mob actor) {
        actor.setYHeadRot(0);
        p.serverLevel().addFreshEntity(actor);
        var a=new net.minecraft.nbt.CompoundTag();
        a.putString("job",j.name());
        a.putInt("left",100);
        a.putInt("pay",j.price);
        a.putUUID("actor",actor.getUUID());
        ledger(p).put("active",a);
    }

    @GameTest(template="arena",batch="live_hunts")
    public static void captureSight(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),TatooineTowns.WORLD);
        if (level==null) { h.succeed(); return; }
        var p=hunter(level,new BlockPos(VALE.x,level.getMaxBuildHeight()-10,VALE.z));
        var actor=mark(p,VALE,12);
        try {
            actor.setYHeadRot(180);
            watch(p,actor);
            h.assertTrue(matches(p,actor),"Blind approach");
            actor.setYHeadRot(0);
            h.assertTrue(seen(actor,p,VALE),"Distant hunter in sight");
            watch(p,actor);
            h.assertTrue(job(active(p))==null && !matches(p,actor),"Distant detection fails capture");
            actor.discard();
            actor=mark(p,VALE,7);
            watch(p,actor);
            h.assertTrue(active(p).getBoolean("hot") && matches(p,actor),"Near detection starts chase");
            actor.moveTo(p.position().add(0,0,-10));
            watch(p,actor);
            h.assertTrue(job(active(p))==null,"Losing the chase in sight fails");
            actor.discard();
            actor=mark(p,IRIS,6);
            watch(p,actor);
            h.assertTrue(job(active(p))==null,"Tighter palace limit");
        } finally { p.discard(); actor.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="binder_hunts")
    public static void restraint(GameTestHelper h) {
        var p=hunter(h.getLevel(),h.absolutePos(new BlockPos(5,8,5)));
        var rival=hunter(h.getLevel(),p.blockPosition().east());
        var actor=mark(p,IRIS,2);
        try {
            bind(rival,actor);
            h.assertTrue(active(p).getInt("bind")==0,"Cannot steal another contract");
            h.assertFalse(actor.hurt(rival.damageSources().playerAttack(rival),6),"Rival cannot grief target");
            bind(p,actor);
            watch(p,actor);
            actor.moveTo(p.position().add(0,0,-4));
            watch(p,actor);
            h.assertTrue(active(p).getInt("bind")==0 && active(p).getBoolean("hot"),"Breaking range releases the target");
            actor.moveTo(p.position().add(0,0,-2));
            active(p).remove("reset");
            bind(p,actor);
            for (int i=1;i<IRIS.bindTicks();i++) watch(p,actor);
            h.assertTrue(!actor.isRemoved(),"Full bind time");
            watch(p,actor);
            h.assertTrue(actor.isRemoved() && active(p).getBoolean("proof") && Credits.get(p)==0,"Live transport, deferred payment");
            h.assertFalse(active(p).getBoolean("bonus"),"No silent credit after alert");
            actor=mark(p,REED,2);
            actor.hurt(p.damageSources().playerAttack(p),300);
            h.assertTrue(job(active(p))==null,"Dead captive fails the job");
        } finally { p.discard(); actor.discard(); rival.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="watching_hunts")
    public static void watchTheStreet(GameTestHelper h) {
        var level=h.getLevel();
        var p=hunter(level,h.absolutePos(new BlockPos(4,8,8)));
        var actor=mark(p,IRIS,2);
        var citizen=com.pinnacle.pop.life.Species.SELN_SURVEYOR.type().create(level);
        citizen.moveTo(p.position().add(0,0,-6));
        level.addFreshEntity(citizen);
        var wall=p.blockPosition().north(3).above();
        var prior=level.getBlockState(wall);
        try {
            citizen.setYHeadRot(180);
            h.assertFalse(witness(p,IRIS),"Witness looking away");
            citizen.setYHeadRot(0);
            h.assertTrue(witness(p,IRIS),"Witness looking towards binders, sight "+citizen.hasLineOfSight(p)+" head "+citizen.getYHeadRot()+" loaded "+level.getEntity(citizen.getUUID()));
            level.setBlockAndUpdate(wall,Blocks.STONE.defaultBlockState());
            h.assertFalse(witness(p,IRIS),"Cover breaks sight");
            level.setBlockAndUpdate(wall,prior);
            bind(p,actor);
            watch(p,actor);
            h.assertTrue(job(active(p))==null,"Witness during capture fails job");
        } finally {
            level.setBlockAndUpdate(wall,prior);
            citizen.discard();
            actor.discard();
            p.discard();
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="assassin_hunts")
    public static void deathAndTime(GameTestHelper h) {
        var p=hunter(h.getLevel(),h.absolutePos(new BlockPos(4,6,4)));
        var actor=mark(p,RENN,2);
        try {
            active(p).putInt("left",1);
            tick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p));
            h.assertTrue(job(active(p))==null,"Deadline terminates job");
            actor.discard();
            actor=mark(p,JOR,2);
            actor.hurt(p.damageSources().playerAttack(p),300);
            h.assertTrue(active(p).getBoolean("proof"),"Confirmed assassination");
            p.hurt(p.damageSources().genericKill(),1000);
            h.assertTrue(p.isDeadOrDying() && job(active(p))==null,"Death before payout fails assassination");
        } finally { actor.discard(); p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="arrest_hunts")
    public static void assassinationArrest(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Naboo.WORLD);
        var p=hunter(level,Naboo.PORT);
        var actor=mark(p,VORA,2);
        try {
            actor.hurt(p.damageSources().playerAttack(p),300);
            h.assertTrue(active(p).getBoolean("proof"),"Theed proof secured");
            p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"surrender");
            h.assertTrue(Police.detained(p) && job(active(p))==null,"Police custody voids uncollected fee");
        } finally { actor.discard(); p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="hunt_sites",timeoutTicks=800)
    public static void allHidingPlaces(GameTestHelper h) {
        var server=h.getLevel().getServer();
        if (Galaxy.level(server,TatooineTowns.WORLD)==null) { h.succeed(); return; }
        for (var j : Contract.values()) Galaxy.level(server,j.world).setChunkForced(j.x>>4,j.z>>4,true);
        h.startSequence().thenWaitUntil(()->{
            for (var j : Contract.values())
                h.assertTrue(Galaxy.level(server,j.world).isPositionEntityTicking(new BlockPos(j.x,0,j.z)),"Sites ticking");
        }).thenExecute(()->{
            try {
                for (var j : Contract.values()) {
                    var level=Galaxy.level(server,j.world);
                    var p=hunter(level,new BlockPos(j.x,level.getMaxBuildHeight()-10,j.z));
                    var a=new net.minecraft.nbt.CompoundTag();
                    a.putString("job",j.name());
                    a.putInt("left",101);
                    ledger(p).put("active",a);
                    net.minecraft.world.entity.Mob actor=null;
                    try {
                        tick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p));
                        h.assertTrue(a.hasUUID("actor"),"Spawn at "+j.site+" for "+j.name);
                        actor=(net.minecraft.world.entity.Mob)level.getEntity(a.getUUID("actor"));
                        h.assertTrue(actor!=null && matches(p,actor),"Correct target for "+j.name);
                        h.assertTrue((actor instanceof BountyDuelist)==j.jedi(),"Native duel combat for "+j.name);
                        h.assertTrue(actor.getMainHandItem().isEmpty()!=j.armed,"Correct equipment");
                        var oldId=actor.getUUID();
                        actor.discard();
                        a.putFloat("hp",7);
                        a.putInt("left",91);
                        tick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p));
                        actor=(net.minecraft.world.entity.Mob)level.getEntity(a.getUUID("actor"));
                        h.assertTrue(actor!=null && !oldId.equals(actor.getUUID()) && actor.getHealth()==7,"Restore without healing");
                        fail(p,"Retired");
                        h.assertTrue(actor.isRemoved(),"Loaded target removed on failure");
                    } finally {
                        if (actor!=null) actor.discard();
                        p.discard();
                    }
                }
            } finally {
                for (var j : Contract.values()) Galaxy.level(server,j.world).setChunkForced(j.x>>4,j.z>>4,false);
            }
        }).thenSucceed();
    }

    @GameTest(template="arena",batch="hunt_boards")
    public static void rarityRotation(GameTestHelper h) {
        var p=hunter(h.getLevel(),h.absolutePos(new BlockPos(4,6,4)));
        try {
            var file=new net.minecraft.nbt.CompoundTag();
            file.putInt("pay",420);
            GalacticProfile.selectSpecies(p,GalacticSpecies.HUMAN,true);
            h.assertTrue(payment(p,file)==462,"Pre-update fee retains species adjustment");
            ledger(p).putInt("wins",11);
            file.putInt("quote",reward(p,VALE));
            h.assertTrue(payment(p,file)==715,"Ten-win cap and human rate included in quote");
            GalacticProfile.selectSpecies(p,GalacticSpecies.CHISS,true);
            file.putBoolean("bonus",true);
            h.assertTrue(payment(p,file)==822,"Locked fee and 15% skill bonus rounded down");
            if (Galaxy.level(p.server,TatooineTowns.WORLD)!=null) {
                var roster=java.util.EnumSet.noneOf(Contract.class);
                for (boolean hard:new boolean[]{false,true}) {
                    for (boolean kill:new boolean[]{false,true}) {
                        for (int serial=0;serial<40;serial++) {
                            ledger(p).putInt("serial",serial);
                            roster.add(offer(p,hard,kill));
                        }
                        int[] counts=new int[BountyRarity.values().length];
                        for (int serial=0;serial<(hard ? 8 : 10);serial++) {
                            ledger(p).putInt("serial",serial);
                            var j=offer(p,hard,kill);
                            h.assertTrue(j.hard==hard && j.kill==kill && j==offer(p,hard,kill),"Stable offer");
                            h.assertTrue(j.rarity!=offer(p,hard,!kill).rarity,"Distinct tiers on each board");
                            counts[j.rarity.ordinal()]++;
                        }
                        int[] expected=hard ? new int[]{0,0,4,3,1} : new int[]{5,3,2,0,0};
                        h.assertTrue(java.util.Arrays.equals(counts,expected),"Weighted tier rotation");
                    }
                }
                h.assertTrue(roster.size()==Contract.values().length,"Every target rotates into a slot: "+roster);
            }
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="binder_hunts")
    public static void legendaryHunts(GameTestHelper h) {
        var names=new java.util.HashSet<String>();
        for (var job:Contract.values()) {
            var stack=BountyGear.reward(job);
            var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
            h.assertTrue(id.getNamespace().equals(PinnacleOfPower.MODID),"Galactic reward for "+job);
            if (job.legendary()) h.assertTrue(stack.hasCustomHoverName() && names.add(stack.getHoverName().getString()),
                    "Exclusive gear for "+job);
        }
        var p=hunter(h.getLevel(),h.absolutePos(new BlockPos(5,8,5)));
        // Vanilla ignores damage to a newly spawned player for 60 ticks.
        for (int t=0;t<61;t++) p.tick();
        var actor=duel(p,KIVA,2);
        try {
            actor.setYRot(0);
            h.assertTrue(actor.getMaxHealth()==92 && com.pinnacle.pop.item.SaberItem.lit(actor.getMainHandItem()),
                    "Duelist carries a lit saber");
            var shot=new net.minecraft.world.entity.projectile.Snowball(p.level(),p);
            var source=p.damageSources().thrown(shot,p);
            h.assertFalse(actor.hurt(source,8),"First frontal shot parried");
            h.assertTrue(actor.hurt(source,8) && actor.getHealth()<actor.getMaxHealth(),"Follow-up breaks through");
            watch(p,actor);
            h.assertTrue(actor.lord() && actor.getTarget()==p && !actor.isNoAi(),"Kiva enters Sith combat");
            h.assertTrue(actor.doHurtTarget(p) && p.isOnFire(),"Ember Oath burns on contact");
            actor.invulnerableTime=0;
            actor.setHealth(5); // A lord caps each hit even during an opening.
            com.pinnacle.pop.combat.BladeDuel.expose(actor,p,20);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,BountyGear.reward(SAI));
            actor.hurt(p.damageSources().playerAttack(p),1000);
            h.assertTrue(returning(p) && active(p).getBoolean("blade") && active(p).getBoolean("bonus"),
                    "Saber finish earns contract proof and bonus");
        } finally { actor.discard(); p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="binder_hunts")
    public static void saiDuelCapture(GameTestHelper h) {
        var p=hunter(h.getLevel(),h.absolutePos(new BlockPos(5,8,5)));
        var other=hunter(h.getLevel(),h.absolutePos(new BlockPos(4,8,5)));
        var actor=duel(p,SAI,2);
        try {
            h.assertTrue(actor.knight() && actor.isNoAi() && !actor.shouldBeSaved(),"Sai begins unaware");
            h.assertFalse(actor.hurt(other.damageSources().playerAttack(other),10),"Private contract");
            watch(p,actor);
            h.assertTrue(actor.getTarget()==p && !actor.canAttack(other),"Only the hunter can duel Sai");
            bind(p,actor);
            h.assertTrue(active(p).getInt("bind")==0,"Cannot cuff through a ready saber");
            com.pinnacle.pop.combat.BladeDuel.expose(actor,p,10);
            watch(p,actor);
            actor.tickCount+=15;
            bind(p,actor);
            for (int i=0;i<SAI.bindTicks();i++) watch(p,actor);
            h.assertTrue(returning(p) && actor.isRemoved() && !active(p).getBoolean("bonus"),
                    "A won duel allows a live capture without a stealth bonus");
        } finally { actor.discard(); other.discard(); p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="binder_hunts")
    public static void saiSilentCapture(GameTestHelper h) {
        var p=hunter(h.getLevel(),h.absolutePos(new BlockPos(5,8,5)));
        var actor=duel(p,SAI,2);
        try {
            p.setShiftKeyDown(true);
            actor.setYHeadRot(180);
            bind(p,actor);
            for (int i=0;i<SAI.bindTicks();i++) watch(p,actor);
            h.assertTrue(returning(p) && active(p).getBoolean("bonus"),"Silent capture stays possible");
        } finally { actor.discard(); p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="binder_hunts")
    public static void rangedLegends(GameTestHelper h) {
        var p=hunter(h.getLevel(),h.absolutePos(new BlockPos(5,8,5)));
        try {
            for (var job:new Contract[]{ODAN,TEL}) {
                var actor=mark(p,job,3);
                try {
                    int shots=0;
                    for (int t=0;t<=22;t++) {
                        actor.tickCount=t;
                        actor.react(p,true,false);
                        var bolts=h.getLevel().getEntitiesOfClass(com.pinnacle.pop.entity.PlasmaBolt.class,
                                actor.getBoundingBox().inflate(2), bolt -> bolt.getOwner()==actor);
                        shots+=bolts.size();
                        bolts.forEach(Entity::discard);
                        if (t<(job.heavy()?10:15)) h.assertTrue(shots==0,"Warn before firing");
                    }
                    h.assertTrue(shots==(job.heavy()?3:1),"Distinct firing pattern for "+job);
                } finally { actor.discard(); }
            }
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="hunt_boards",timeoutTicks=400)
    public static void offices(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),TatooineTowns.WORLD);
        if (level==null) { h.succeed(); return; }
        for (boolean hard : new boolean[]{false,true}) {
            var chunk=new ChunkPos(new BlockPos(deskX(hard),0,deskZ(hard)));
            level.setChunkForced(chunk.x,chunk.z,true);
        }
        h.startSequence().thenWaitUntil(()->{
            for (boolean hard : new boolean[]{false,true})
                h.assertTrue(level.isPositionEntityTicking(new BlockPos(deskX(hard),0,deskZ(hard))),"Offices ticking");
        }).thenExecute(()->{
            try {
                for (boolean hard : new boolean[]{false,true}) {
                    int x=deskX(hard),z=deskZ(hard);
                    var at=hard ? new BlockPos(x,TatooineTowns.courtFloor(level)+2,z)
                            : new BlockPos(x,TatooineTowns.portFloor(level)+1,z);
                    if (hard) h.assertTrue(level.getBlockState(at.below()).is(Blocks.MUD_BRICKS),"Court generated under Jabba");
                    else h.assertTrue(level.getBlockState(at.below()).is(Blocks.PACKED_MUD),"Inside the cantina");
                    var p=hunter(level,at.south(2));
                    try {
                        contact(p,hard);
                        contact(p,hard);
                        var actors=level.getEntitiesOfClass(BountyActor.class,new AABB(at).inflate(6));
                        h.assertTrue(actors.size()==1 && actors.get(0).palace()==hard,"One contact at "+at+" found "+actors.size()+" floor "+level.getBlockState(at.below())+" feet "+level.getBlockState(at));
                        var agent=actors.get(0);
                        h.assertTrue((agent instanceof Jabba)==hard,"Jabba personally handles palace contracts");
                        h.assertTrue(agent.blockPosition().equals(at),"Contact on the walkable floor");
                        var j=offer(p,hard,false);
                        var other=offer(p,hard,true);
                        var buf=new FriendlyByteBuf(Unpooled.buffer());
                        try {
                            var board=new Board(agent.getId(),0,0,j,other,j.price,other.price);
                            board.encode(buf);
                            h.assertTrue(board.equals(Board.decode(buf)) && !buf.isReadable(),"Board round trip");
                        } finally { buf.release(); }
                        h.assertTrue(take(p,agent.getId(),j.ordinal(),0)==1,"Accept on location");
                        h.assertTrue(take(p,agent.getId(),other.ordinal(),0)==0,"No double signing");
                        var journal=new FriendlyByteBuf(Unpooled.buffer());
                        try {
                            QuestPacket.View.encode(Quests.view(p,true),journal);
                            var guide=QuestPacket.View.decode(journal).guide();
                            var target=guide.destination(Quest.FIRST_FEE,0);
                            h.assertTrue(guide.contract()==j && !guide.returning() && target.world().equals(j.world)
                                    && target.x()==j.x && target.z()==j.z,"Tracker carries the signed target");
                        } finally { journal.release(); }
                        var actor=ModEntities.BOUNTY_ACTOR.get().create(level);
                        actor.place(j.ordinal(),p.position().add(1,0,0),p,0);
                        actor.setYHeadRot(-90);
                        level.addFreshEntity(actor);
                        active(p).putUUID("actor",actor.getUUID());
                        h.assertTrue(active(p).getInt("quote")==j.price,"Board price signed");
                        p.setShiftKeyDown(hard);
                        bind(p,actor);
                        for (int i=0;i<j.bindTicks();i++) watch(p,actor);
                        var broker=Quests.view(p,false).guide().destination(Quest.FIRST_FEE,0);
                        h.assertTrue(broker.x()==deskX(hard) && broker.z()==deskZ(hard),"Proof redirects to the issuer");
                        int due=j.price+(hard ? j.price*15/100 : 0);
                        var loot=BountyGear.reward(j);
                        Credits.set(p,Credits.MAX-due+1);
                        h.assertTrue(desk(p,agent)==0 && returning(p) && wins(p)==0
                                && p.getInventory().countItem(loot.getItem())==0,"Credit cap retains proof");
                        Credits.set(p,0);
                        for (int slot=0;slot<p.getInventory().items.size();slot++)
                            p.getInventory().setItem(slot,new ItemStack(Items.STONE,64));
                        h.assertTrue(desk(p,agent)==0 && returning(p) && wins(p)==0 && Credits.get(p)==0,
                                "No partial payout when inventory is full");
                        p.getInventory().setItem(1,ItemStack.EMPTY);
                        h.assertTrue(desk(p,agent)==1 && Credits.get(p)==due,"Paid at issuing contact");
                        desk(p,agent);
                        h.assertTrue(GalacticLevel.total(p)==(hard ? 202 : 90),"XP once per file");
                        h.assertTrue(Credits.get(p)==due && wins(p)==1
                                && p.getInventory().countItem(loot.getItem())==loot.getCount()
                                && GalacticProfile.reputation(p,GalacticFaction.BOUNTY_GUILD)==j.rarity.guildRep,
                                "Exactly one payout of credits, supplies and standing");
                        h.assertTrue(take(p,agent.getId(),j.ordinal(),0)==0,"Old offer rejected");
                    } finally {
                        level.getEntitiesOfClass(BountyActor.class,new AABB(at).inflate(10)).forEach(Entity::discard);
                        p.discard();
                    }
                }
            } finally {
                for (boolean hard : new boolean[]{false,true})
                    level.setChunkForced(deskX(hard)>>4,deskZ(hard)>>4,false);
            }
        }).thenSucceed();
    }

    @GameTest(template="arena",batch="binder_hunts")
    public static void fieldWork(GameTestHelper h) {
        var p=hunter(h.getLevel(),h.absolutePos(new BlockPos(5,8,5)));
        var actor=mark(p,IRIS,2);
        try {
            var training=new net.minecraft.nbt.CompoundTag();
            training.putString("stage","HUNTER");
            training.putInt("binders",3);
            com.pinnacle.pop.power.PowerData.root(p).put("chronicle",training);
            actor.setYHeadRot(180);
            p.setShiftKeyDown(true);
            bind(p,actor);
            for (int i=1;i<IRIS.bindTicks()-12;i++) watch(p,actor);
            h.assertFalse(actor.isRemoved(),"Training cannot skip the bind");
            watch(p,actor);
            h.assertTrue(active(p).getBoolean("bonus") && actor.isRemoved() && GalacticLevel.total(p)==0,
                    "Silent capture with quick binders defers bonus");
            for (int distance:new int[]{15,16}) {
                actor=mark(p,RENN,distance);
                var shot=new net.minecraft.world.entity.projectile.Snowball(p.level(),p);
                actor.hurt(p.damageSources().thrown(shot,p),300);
                h.assertTrue(returning(p) && active(p).getBoolean("bonus")==(distance==16),"Shot at "+distance);
                actor.discard();
            }
        } finally { actor.discard(); p.discard(); }
        h.succeed();
    }
}
