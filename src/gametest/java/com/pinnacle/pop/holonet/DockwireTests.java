package com.pinnacle.pop.holonet;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.mmo.GalacticFaction;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.UUID;
import static com.pinnacle.pop.holonet.Dockwire.*;
import static com.pinnacle.pop.holonet.Shipmates.Mate.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class DockwireTests {
    // Tests can run in any order. Do not leave discounted stock or news in the next batch.
    private static void isolated(GameTestHelper h,Runnable test) {
        var level=h.getLevel().getServer().overworld();
        var storage=level.getDataStorage();
        var original=Manifest.get(level);
        var news=HoloNet.get(level);
        storage.set("pop_concessions",new Manifest(new CompoundTag()));
        storage.set("pop_holonet",new HoloNet());
        try { test.run(); }
        finally {
            storage.set("pop_concessions",original);
            storage.set("pop_holonet",news);
        }
    }
    private static ServerPlayer pilot(GameTestHelper h,Port port) {
        var server=h.getLevel().getServer();
        var l=Galaxy.level(server,port.world);
        var p=new ServerPlayer(server,l,new GameProfile(UUID.randomUUID(),"Spacer")) {
            @Override public boolean hasDisconnected() { return false; }
        };
        p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p) {
            @Override public void send(Packet<?> packet) {}
        };
        stand(p,port.anchor(l));
        return p;
    }
    private static void stand(ServerPlayer p,BlockPos pos) {
        p.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        p.setOnGround(true);
    }
    private static ServerPlayer travel(GameTestHelper h,ServerPlayer old,Port to) {
        var p=pilot(h,to);
        Dockwire.clone(new PlayerEvent.Clone(p,old,true));
        Credits.set(p,Credits.get(old));
        return p;
    }
    private static Port portFor(GameTestHelper h,PortWork.Job job) {
        var p=pilot(h,Port.ILUM);
        for (var port:Port.values()) if (PortWork.job(p,port)==job) return port;
        throw new AssertionError(job);
    }

    @GameTest(template="arena",batch="dockwire")
    public static void wrongBadge(GameTestHelper h) {
        isolated(h,()->{
            var port=portFor(h,PortWork.Job.CIPHER);
            var a=pilot(h,port);
            var b=pilot(h,port);
            h.assertTrue(Port.here(Galaxy.level(a.server,TrialGenerator.KAMINO))==null,"Kamino issued a shift");
            h.assertTrue(PortWork.shift(0)!=PortWork.shift(5000) && PortWork.shift(8000)!=PortWork.shift(18000),"No shift change");
            PortWork.start(a,port);
            int guilty=PortWork.culprit(a,port);
            PortWork.accuse(a,port,guilty);
            h.assertTrue(!PortWork.ready(a,port),"Skipped interviews");
            for (int i=0;i<3;i++) PortWork.interview(a,port,i);
            PortWork.accuse(a,port,(guilty+1)%3);
            h.assertTrue(!PortWork.ready(a,port) && PortWork.witnesses(a,port)==0,"Bad accusation paid");
            for (int i=0;i<3;i++) PortWork.interview(a,port,i);
            PortWork.accuse(a,port,guilty);
            h.assertTrue(PortWork.ready(a,port) && !PortWork.working(b,port),"Leaked private steps");
            int before=Credits.get(a);
            PortWork.settle(a,port,false);
            PortWork.settle(a,port,true);
            PortWork.start(a,port);
            h.assertTrue(!PortWork.working(a,port) && jobs(a)==1 && Credits.get(a)==before+100,"Double payday");
            h.assertTrue(Quests.status(a,Quest.BERTH)==Quests.Status.READY && Manifest.contact(a,false),"Missing union rewards");
            Manifest.publish(b,port,true);
            h.assertTrue(Manifest.discount(b)==12,"Overwrote the shared concession");
            var saved=Manifest.get(b.serverLevel()).save(new CompoundTag());
            b.server.overworld().getDataStorage().set("pop_concessions",new Manifest(saved));
            h.assertTrue(Manifest.discount(b)==12 && com.pinnacle.pop.space.Exchange.offers(b).stream()
                    .anyMatch(o->o.buying() && o.item()==com.pinnacle.pop.registry.SpaceRegistry.NUTRITION_BAR.get()
                            && o.price()==5),"Posted price did not survive reload");
        });
        h.succeed();
    }

    @GameTest(template="arena",batch="dockwire")
    public static void freightTerms(GameTestHelper h) {
        isolated(h,()->{
            var port=Port.KESSEL;
            var p=pilot(h,port);
            h.assertTrue(Manifest.quote(p,port,true)==null,"Anonymous smuggler");
            Credits.set(p,1000);
            var old=Manifest.quote(p,port,false);
            h.assertTrue(old!=null && old.to()!=port,"Missing legal buyer");
            GalacticProfile.setReputation(p,GalacticFaction.GALACTIC_AUTHORITY,60);
            var current=Manifest.quote(p,port,false);
            h.assertTrue(current.pay()==old.pay()+45,"Lost standing premium");
            Manifest.load(p,old);
            h.assertTrue(Manifest.cargo(p)==null && Credits.get(p)==1000,"Charged stale quote");
            GalacticProfile.setReputation(p,GalacticFaction.CRIMSON_SYNDICATE,60);
            Manifest.publish(p,port,true);
            h.assertTrue(Manifest.discount(p)==22 && Manifest.discount(pilot(h,port))==0,"Unqualified price cut");
            var q=Manifest.quote(p,port,true);
            h.assertTrue(q!=null && q.pay()>q.cost(),"No Crimson lane");
            Manifest.load(p,q);
            Manifest.load(p,q);
            Manifest.unload(p);
            h.assertTrue(q.equals(Manifest.cargo(p)) && Credits.get(p)==1000-q.cost(),"Cargo replay or remote delivery");
            var buyer=travel(h,p,q.to());
            Manifest.unload(buyer);
            Manifest.unload(buyer);
            h.assertTrue(Manifest.cargo(buyer)==null && runs(buyer)==1 && Credits.get(buyer)==1000-q.cost()+q.pay(),"Lost or duplicated shipment");
            h.assertTrue(Quests.status(buyer,Quest.FREIGHT)==Quests.Status.READY,"Freight journal");
            h.assertTrue(Manifest.quote(travel(h,buyer,port),port,false)==null,"Repeat export");
        });
        h.succeed();
    }

    @GameTest(template="arena",batch="dockwire")
    public static void radio(GameTestHelper h) {
        isolated(h,()->{
            var port=portFor(h,PortWork.Job.RADIO);
            var p=pilot(h,port);
            PortWork.start(p,port);
            p.setShiftKeyDown(true);
            PortWork.signal(p,port,0,12);
            PortWork.signal(p,port,0,36);
            h.assertTrue(PortWork.progress(p,port)==0,"Held through a low note");
            for (int i=0;i<3;i++) {
                for (int t:new int[]{36,40}) {
                    p.setShiftKeyDown(false);
                    PortWork.signal(p,port,PortWork.progress(p,port),48*i+t);
                    p.setShiftKeyDown(true);
                    PortWork.signal(p,port,PortWork.progress(p,port),48*i+t+1);
                }
                h.assertTrue(PortWork.progress(p,port)==i+1,"Double-counted pulse");
            }
            PortWork.settle(p,port,true);
            h.assertTrue(Manifest.contact(p,true) && PortWork.paid(p,port),"Crimson standing");
        });
        h.succeed();
    }

    @GameTest(template="arena",batch="dockwire")
    public static void quietManifest(GameTestHelper h) {
        isolated(h,()->{
            var p=pilot(h,Port.KESSEL);
            EchoTrail.toggle(p);
            stand(p,Kessel.FACE);
            p.setShiftKeyDown(true);
            for (int i=0;i<62;i++) EchoTrail.tick(p,Port.KESSEL);
            h.assertTrue(echoes(p)==0,"Missed gate");
            stand(p,Kessel.GATE);
            EchoTrail.tick(p,Port.KESSEL);
            stand(p,Kessel.FACE);
            for (int i=0;i<65;i++) EchoTrail.tick(p,Port.KESSEL);
            h.assertTrue(echoes(p)==1,"Missing tap code");
            p=travel(h,p,Port.BESPIN);
            stand(p,new BlockPos(8,224,31));
            EchoTrail.tick(p,Port.BESPIN);
            stand(p,new BlockPos(8,193,31));
            p.setShiftKeyDown(true);
            EchoTrail.tick(p,Port.BESPIN);
            h.assertTrue(echoes(p)==2,"Missing lift recording");
            p=travel(h,p,Port.ILUM);
            stand(p,new BlockPos(80,96,48));
            for (int yaw:new int[]{-90,90,0}) {
                p.setYRot(yaw);p.setXRot(yaw==0?-80:0);
                p.setShiftKeyDown(false);
                EchoTrail.tick(p,Port.ILUM);
                p.setShiftKeyDown(true);
                EchoTrail.tick(p,Port.ILUM);
            }
            h.assertTrue(echoes(p)==3 && Quests.status(p,Quest.LOST_FREQUENCY)==Quests.Status.READY,"Incomplete recordings");
            EchoTrail.transmit(p,false);
            h.assertTrue(decision(p)==0,"Remote transmission");
            for (boolean side:new boolean[]{true,false}) {
                var s=travel(h,p,Port.CORUSCANT);
                stand(s,new BlockPos(0,-57,14));
                data(s).putBoolean("hiredNIX",true);
                data(s).putInt("trustNIX",3);
                int balance=Credits.get(s);
                EchoTrail.transmit(s,side);
                EchoTrail.transmit(s,!side);
                h.assertTrue(decision(s)==(side?2:1) && Credits.get(s)==balance+(side?550:300),"Ledger replay");
                h.assertTrue(Shipmates.trust(s,NIX)==(side?5:1) && Quests.status(s,Quest.QUIET_MANIFEST)==Quests.Status.READY,"Verdict ignored");
            }
        });
        h.succeed();
    }

    @GameTest(template="arena",batch="dock_locations",timeoutTicks=1200)
    public static void allMarkets(GameTestHelper h) {
        var seq=h.startSequence();
        for (var port:Port.values()) {
            var l=Galaxy.level(h.getLevel().getServer(),port.world);
            var at=port.anchor(l);
            var chunks=new ArrayList<ChunkPos>();
            seq.thenExecute(()->{
                for (int x=(at.getX()-9)>>4;x<=(at.getX()+9)>>4;x++)
                    for (int z=(at.getZ()-9)>>4;z<=(at.getZ()+9)>>4;z++)
                        if (l.setChunkForced(x,z,true)) chunks.add(new ChunkPos(x,z));
            }).thenWaitUntil(()->{
                for (int x:new int[]{-9,9}) for (int z:new int[]{-9,9})
                    h.assertTrue(l.isPositionEntityTicking(at.offset(x,0,z)),port+" not ready");
            }).thenExecute(()->{
                try {
                    PortWork.crew(l,port);
                    for (int id=0;id<3;id++) {
                        var a=l.getEntity(PortWork.id(port,id));
                        h.assertTrue(a instanceof Inhabitant && l.noCollision(a) && !a.shouldBeSaved(),
                                port+" has no accessible berth for hand "+id);
                    }
                } finally {
                    for (int id=0;id<3;id++) {
                        var a=l.getEntity(PortWork.id(port,id));
                        if (a!=null) a.discard();
                    }
                    for (var c:chunks) l.setChunkForced(c.x,c.z,false);
                }
            });
        }
        seq.thenSucceed();
    }

    @GameTest(template="arena",batch="dockwire",timeoutTicks=300)
    public static void shiftCrew(GameTestHelper h) {
        var port=portFor(h,PortWork.Job.LEAK);
        var p=pilot(h,port);
        var l=p.serverLevel();
        var at=port.anchor(l);
        var chunks=new ArrayList<ChunkPos>();
        for (int x=(at.getX()-9)>>4;x<=(at.getX()+9)>>4;x++)
            for (int z=(at.getZ()-9)>>4;z<=(at.getZ()+9)>>4;z++)
                if (l.setChunkForced(x,z,true)) chunks.add(new ChunkPos(x,z));
        h.startSequence().thenWaitUntil(()->{
            for (int x:new int[]{-9,9}) for (int z:new int[]{-9,9})
                h.assertTrue(l.isPositionEntityTicking(at.offset(x,0,z)),"Port loading");
        }).thenExecute(()->{
            try { isolated(h,()->checkCrew(h,p,l,port,at)); }
            finally {
                for (var chunk:chunks) l.setChunkForced(chunk.x,chunk.z,false);
                l.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
            }
        }).thenSucceed();
    }
    private static void checkCrew(GameTestHelper h,ServerPlayer p,ServerLevel l,Port port,BlockPos at) {
        l.addNewPlayer(p);
        PortWork.crew(l,port);
        PortWork.crew(l,port);
        for (int i=0;i<3;i++) {
            var hand=l.getEntity(PortWork.id(port,i));
            h.assertTrue(hand instanceof Inhabitant && !hand.shouldBeSaved(),"Missing transient hand "+i);
        }
        PortWork.start(p,port);
        p.setShiftKeyDown(true);
        for (int n=0;n<3;n++) {
            var point=PortWork.safe(l,at.offset((n-1)*5,0,n==1?-5:3));
            if (point==null) point=PortWork.safe(l,at);
            h.assertTrue(point!=null,"No walkable seal");
            stand(p,point);
            PortWork.tick(p,port);
        }
        PortWork.settle(p,port,false);
        h.assertTrue(jobs(p)==1 && Shipmates.cost(p,TAVI)==0,"First berth fee");
        stand(p,at);
        Shipmates.sign(p,TAVI,0);
        Shipmates.tick(p);
        h.assertTrue(Shipmates.present(p,TAVI) && Shipmates.cost(p,NIX)==120,"No medic");
        p.setHealth(6);
        Shipmates.bond(p,false);
        Shipmates.bond(p,false);
        Shipmates.tick(p);
        Shipmates.tick(p);
        h.assertTrue(p.getHealth()==10 && Shipmates.loyal(p),"Aid did not respect trust or cooldown");
        Credits.set(p,200);
        var quote=Manifest.quote(p,port,false);
        Shipmates.sign(p,NIX,120);
        Shipmates.tick(p);
        h.assertTrue(Shipmates.present(p,NIX) && Credits.get(p)==80 && Manifest.quote(p,port,false).pay()==quote.pay()+35,"Pilot quote");
        Shipmates.standDown(p);
        h.assertTrue(Shipmates.actor(p)==null && Shipmates.cost(p,NIX)==0,"Crew recall");
    }
}
