package com.pinnacle.pop.fleet;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.story.Campaign;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;

import static com.pinnacle.pop.fleet.FleetFrame.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class SquadronTests {
    @GameTest(template="arena",batch="fleet_commission")
    public static void bridgeClearance(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var deck=Galaxy.level(server,FleetCommand.DECK);
        var storage=server.overworld().getDataStorage();
        var previous=FleetCommand.get(server);
        var origin=new BlockPos(0,96,0);
        var views=new ArrayList<com.pinnacle.pop.net.FleetPacket.View>();
        var p=FleetCrewTests.player(deck,"Admiralty",Vec3.atBottomCenterOf(origin.offset(FlightDeck.ENTRY)),views);
        try {
            var t=new CompoundTag();
            var ships=new ListTag();
            ships.add(FleetCrewTests.berth(p.getUUID(),origin));
            t.put("Ships",ships);
            storage.set("pop_venators",FleetCommand.load(t));
            var source=p.createCommandSourceStack();
            var story=new CompoundTag();
            PowerData.root(p).put("chronicle",story);
            story.putString("stage","KNIGHT");
            h.assertTrue(Campaign.venators(p)==0 && server.getCommands().performPrefixedCommand(source,"venator helm")==0,
                    "Owning an old ship and knighthood alone cannot open the helm");
            story.putBoolean("rescue",true);
            story.putString("stage","SITH");
            h.assertTrue(Campaign.venators(p)==0 && server.getCommands().performPrefixedCommand(source,"venator helm")==0,
                    "The Sith rank cannot substitute for Jedi Master");
            h.assertTrue(Campaign.carriers(p)==3 && !Campaign.general(p),"Sith command is independent of Republic rank");
            story.putString("stage","LIGHT");
            h.assertTrue(Campaign.venators(p)==1,"Knights earn one ship for the evacuation");
            story.putString("stage","MASTER");
            h.assertTrue(server.getCommands().performPrefixedCommand(source,"venator helm")==1 &&
                    views.get(views.size()-1).frame().ships().stream().filter(c->c.kind()==FLAGSHIP).count()==3,
                    "A Master reinforces an existing berth immediately");
        } finally {
            storage.set("pop_venators",previous);
            deck.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="providence_command")
    public static void darkFleet(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var storage=server.overworld().getDataStorage();
        var previous=FleetCommand.get(server);
        var views=new ArrayList<com.pinnacle.pop.net.FleetPacket.View>();
        var p=FleetCrewTests.player(h.getLevel(),"DarkCaptain",h.absoluteVec(new Vec3(3,3,3)),views);
        try {
            storage.set("pop_venators",FleetCommand.load(new CompoundTag()));
            p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            var story=new CompoundTag();
            PowerData.root(p).put("chronicle",story);
            story.putString("stage","KNIGHT");
            var commands=server.getCommands();
            h.assertTrue(commands.performPrefixedCommand(p.createCommandSourceStack(),"providence board")==0,"No oath bypass");
            story.putString("stage","SITH");
            h.assertTrue(commands.performPrefixedCommand(p.createCommandSourceStack(),"providence board")==1,"Commission dreadnaught");
            var saved=FleetCommand.get(server).save(new CompoundTag());
            storage.set("pop_venators",FleetCommand.load(saved));
            h.assertTrue(commands.performPrefixedCommand(p.createCommandSourceStack(),"providence helm")==1,"Retain command after reload");
            var f=views.get(views.size()-1).frame();
            h.assertTrue(f.providence() && f.ships().stream().filter(c->c.kind()==FLAGSHIP).count()==3,
                    "Sith command three Providence ships");
            var battle=FleetBattle.load(saved.getList("Ships",10).getCompound(0).getCompound("Battle"));
            h.assertTrue(battle.window().providence() && battle.pilot(2),"Launch from saved fleet");
            for(int i=0;i<24;i++) battle.step(0,0,-1,0,0);
            var frame=battle.snapshot();
            h.assertTrue(frame.find(2).pos().x-frame.find(0).pos().x>65 && frame.doors()>0,
                    "Starboard launch clears the hangar");
            battle.standDown();
            battle.step(0,WING,-1,0,0);
            for(int i=0;i<123;i++) battle.step(0,0,-1,0,0);
            h.assertTrue(battle.parkedMask()==0 && battle.snapshot().doors()==16,"All eight Kites launched");
            battle.step(0,WING,-1,0,0);
            for(int i=0;i<400;i++) battle.step(0,0,-1,0,0);
            h.assertTrue(battle.jumpReady() && battle.parkedMask()==255 && battle.snapshot().doors()==0,"Recovered wing clears Providence for a jump");
            battle.step(0,ENGAGE|ORDER,-1,0,0);
            h.assertTrue(battle.snapshot().phase()==ACTIVE && battle.snapshot().order()==FOCUS,
                    "Dreadnaught formation accepts combat orders");
        } finally {
            storage.set("pop_venators",previous);
            p.serverLevel().removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="fleet_commission")
    public static void squadronOrders(GameTestHelper h) {
        var battle=new FleetBattle(new Vec3(0,205,0),0);
        h.assertTrue(battle.venators()==1,"Ordinary command has one carrier");
        battle.squadron(true);
        battle.step(0,ENGAGE|ORDER,-1,0,0);
        boolean salvo=false;
        for(int i=0;i<35;i++) {
            battle.step(0,0,-1,0,0);
            var frame=battle.frame();
            for(var flash:frame.flashes()) if(flash.kind()==GUN && flash.from().distanceTo(frame.find(0).pos())>300) salvo=true;
        }
        h.assertTrue(salvo && battle.snapshot().order()==FOCUS,"Sister ships fire when ordered to focus");
        battle.step(0,ORDER,-1,0,0);
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try {
            battle.snapshot().write(buf);
            var wire=FleetFrame.read(buf);
            h.assertTrue(wire.order()==FLANK && wire.ships().stream().filter(c->c.kind()==FLAGSHIP).count()==3
                    && !buf.isReadable(),"Full formation and orders reach spectators");
        } finally { buf.release(); }
        var saved=battle.save();
        var hulls=saved.getList("Craft",10);
        int last=hulls.size()-1;
        hulls.remove(last);
        hulls.getCompound(last-1).putInt("Hp",315);
        battle=FleetBattle.load(saved);
        battle.squadron(true);
        h.assertTrue(battle.venators()==2 && battle.snapshot().ships().stream().anyMatch(c->c.kind()==FLAGSHIP && c.health()==315),
                "Reopening the helm cannot replace damaged or lost ships");
        battle.squadron(false);
        h.assertTrue(battle.venators()==1,"Loss of authority stands down the formation");
        h.succeed();
    }
}
