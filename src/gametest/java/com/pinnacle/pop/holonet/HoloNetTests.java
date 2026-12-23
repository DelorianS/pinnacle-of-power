package com.pinnacle.pop.holonet;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Exchange;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class HoloNetTests {
    private static ServerPlayer actor(ServerLevel level,String stage) {
        var p=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),"Envoy"));
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND),p) {
            @Override public void send(Packet<?> packet) {}
        };
        var story=new CompoundTag();
        story.putString("stage",stage);
        PowerData.root(p).put("chronicle",story);
        return p;
    }

    @GameTest(template="arena",batch="relay")
    public static void personalSignal(GameTestHelper h) {
        var level=h.getLevel();
        var p=actor(level,"MASTER");
        var base=h.absolutePos(new net.minecraft.core.BlockPos(4,1,4));
        p.moveTo(base.getX()+.5,base.getY()+1,base.getZ()+.5,0,0);
        level.addNewPlayer(p);
        var target=base.south(3);
        var stone=net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        var air=net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        try {
            level.setBlockAndUpdate(target,stone);
            level.setBlockAndUpdate(target.above(2),stone);
            h.assertTrue(Holocast.toggle(p)==0,"Projected through a wall");
            level.setBlockAndUpdate(target.above(2),air);
            h.assertTrue(Holocast.toggle(p)==1,"Projection failed on open ground");
            var casts=level.getEntitiesOfClass(Holocast.class,p.getBoundingBox().inflate(5));
            h.assertTrue(casts.size()==1 && casts.get(0).owner()==p && !casts.get(0).getType().canSerialize(),"Invalid mirror");
            h.assertTrue(Holocast.toggle(p)==1 && casts.get(0).isRemoved(),"Could not end cast");
            h.assertTrue(Holocast.toggle(p)==0,"Ignored cooldown");
        } finally {
            p.discard();
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="relay")
    public static void regional(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var p=actor(Galaxy.level(server,Coruscant.CITY),"MASTER");
        var s=actor(Galaxy.level(server,Kessel.WORLD),"SITH");
        var net=HoloNet.get(p.serverLevel());
        for (int i=0;i<9;i++) HoloNet.hit(p,"Agent "+i,"Dock "+i);
        HoloNet.escape(s);
        var saved=net.save(new CompoundTag());
        h.assertTrue(saved.getList("News",10).size()==8,"Unbounded archive");
        var reload=HoloNet.load(saved);
        var city=reload.edition(p,true);
        var mine=reload.edition(s,true);
        h.assertTrue(city.relays().size()==6 && mine.relays().size()==2,"Missing terminals");
        h.assertTrue(city.cards().get(0).title().contains("Breach") && mine.cards().get(0).title().contains("free"),"Wrong regional source");
        h.assertTrue(city.cards().get(1).body().contains("Agent 8"),"Archive order");
        h.assertTrue(city.cards().stream().noneMatch(c->c.body().contains("Agent 0")),"Old news still showing");
        h.assertTrue(city.cards().get(0).face().equals("Envoy") && !city.cards().get(0).wanted(),"Lost news portrait");
        saved.getList("News",10).getCompound(0).remove("Face");
        h.assertTrue(HoloNet.load(saved).edition(p,true).cards().get(0).face().isEmpty(),"Legacy report broke");
        var record=new CompoundTag();
        record.putInt("level",2);
        PowerData.root(p).put("planetary_watch",record);
        h.assertTrue(reload.edition(p,true).cards().get(0).face().equals("Envoy"),"No warrant");
        Police.clear(p);
        h.assertTrue(reload.edition(p,true).cards().stream().allMatch(c->!c.wanted()),"Stale warrant");
        h.succeed();
    }

    @GameTest(template="arena",batch="relay")
    public static void forecast(GameTestHelper h) {
        for (var id:List.of(Coruscant.CITY,TatooineTowns.WORLD,Kessel.WORLD,Naboo.WORLD)) {
            for (var show:LocalCycle.schedule(id)) {
                h.assertTrue(LocalCycle.at(id,show.start-1,1)==show,"Vision mismatch "+show);
                h.assertTrue(LocalCycle.at(id,show.start,0)==show,"Stale shift "+show);
                h.assertTrue(LocalCycle.at(id,24000+show.start,0)==show,"Clock rollover "+show);
            }
        }
        h.assertTrue(LocalCycle.at(TrialGenerator.KAMINO,0,0)==null,"Unscheduled market");
        var s=actor(Galaxy.level(h.getLevel().getServer(),Kessel.WORLD),"SITH");
        for (int i=0;i<360;i++) {
            s.tickCount+=10;
            LivingForce.tick(s);
            h.assertTrue(LivingForce.shadow(s)==(i+1)/120,"Corruption ramp");
        }
        PowerData.root(s).getCompound("chronicle").putString("stage","MASTER");
        LivingForce.tick(s);
        h.assertTrue(LivingForce.shadow(s)==0,"Sith effect after alignment change");
        h.succeed();
    }

    @GameTest(template="arena",batch="street",timeoutTicks=360)
    public static void shiftChange(GameTestHelper h) {
        var l=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var clock=l.getServer().overworld();
        long before=clock.getDayTime();
        var p=actor(l,"MASTER");
        for (int x=8;x<=9;x++) for (int z=0;z<=1;z++) {
            l.setChunkForced(x,z,true);
            l.getChunk(x,z);
        }
        var hall=new net.minecraft.world.phys.AABB(134,-59,3,155,-50,28);
        p.moveTo(144.5,-57,19.5);
        Quests.progress(p,Quest.PRISON_BREAK);
        PowerData.root(p).getCompound("quests").getCompound("progress").putInt("PRISON_BREAK",4);
        clock.setDayTime(LocalCycle.BUSK.start);
        l.addNewPlayer(p);
        var seen=new java.util.ArrayList<net.minecraft.world.entity.Mob>();
        h.runAfterDelay(100,()->{
            seen.addAll(l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,hall,n->n.getTags().contains(StreetLife.EXTRA)));
            clock.setDayTime(LocalCycle.MARKET.start);
        });
        h.runAfterDelay(185,()->{
            try {
                var market=l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,hall,n->n.getTags().contains(StreetLife.EXTRA));
                h.assertTrue(seen.stream().anyMatch(n->n.getName().getString().contains("Chimes")),"No performance");
                h.assertTrue(seen.stream().anyMatch(n->n instanceof com.pinnacle.pop.kessel.WookieeMiner),"No rescued visitor");
                h.assertTrue(seen.stream().allMatch(n->n.isRemoved()),"Day performers stayed after closing");
                h.assertTrue(market.stream().noneMatch(n->n.shouldBeSaved()),"Event left permanent residents");
                h.assertTrue(market.stream().filter(n->n.getTags().contains(com.pinnacle.pop.city.NightLife.COUNTER)).count()==1,
                        "Night stall missing or duplicated");
            } finally {
                p.discard();
                clock.setDayTime(before);
                for (int x=8;x<=9;x++) for (int z=0;z<=1;z++) l.setChunkForced(x,z,false);
            }
            h.succeed();
        });
    }

    @GameTest(template="arena",batch="relay")
    public static void rates(GameTestHelper h) {
        var l=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        long time=l.getDayTime();
        var p=actor(l,"MASTER");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SpaceRegistry.DATAPAD.get()));
        try {
            l.getServer().overworld().setDayTime(200);
            Credits.set(p,10);
            h.assertTrue(Exchange.buy(p,SpaceRegistry.NUTRITION_BAR.getId(),2)==2 && Credits.get(p)==0,"Courtesy price not charged");
            PowerData.root(p).getCompound("chronicle").putString("stage","LEGACY");
            p.moveTo(144,-57,12);
            Credits.set(p,10);
            h.assertTrue(Exchange.buy(p,SpaceRegistry.NUTRITION_BAR.getId(),2)==1 && Credits.get(p)==4,"Day price");
            l.getServer().overworld().setDayTime(LocalCycle.MARKET.start);
            Credits.set(p,10);
            h.assertTrue(Exchange.buy(p,SpaceRegistry.NUTRITION_BAR.getId(),2)==2 && Credits.get(p)==0,"Night price");
        } finally { l.getServer().overworld().setDayTime(time); }
        h.succeed();
    }
}
