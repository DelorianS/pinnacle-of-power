package com.pinnacle.pop.fleet;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.net.FleetPacket;
import com.pinnacle.pop.net.OrbitalTraffic;
import com.pinnacle.pop.net.FleetPacket.View;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class FleetCrewTests {
    @GameTest(template="arena")
    public static void boardingPass(GameTestHelper h) {
        var crew=new FleetCrew();
        var owner=UUID.randomUUID();
        var guest=UUID.randomUUID();
        var other=UUID.randomUUID();
        var trip=new FleetCrew.Visit(owner,Galaxy.HOME,new Vec3(-14.25,85,9),37,-12);
        h.assertTrue(!crew.accept(guest,trip,0),"No boarding without consent");
        h.assertTrue(crew.invite(owner,guest,0) && !crew.accept(guest,trip,2400),"Invitation timeout");
        crew.invite(owner,guest,3000);
        crew.clearInvites(owner);
        h.assertTrue(!crew.accept(guest,trip,3001),"Captain disconnect invalidates pending invitations");
        crew.invite(owner,guest,3002);
        h.assertTrue(!crew.accept(other,trip,3003) && crew.accept(guest,trip,3004),"Invitation is bound to a guest");
        h.assertTrue(!crew.invite(guest,other,3005),"Visitors cannot invite more crew");
        var saved=new CompoundTag();
        crew.save(saved);
        var fresh=new FleetCrew();
        fresh.load(saved);
        h.assertTrue(trip.equals(fresh.visit(guest)),"Captain and return coordinates survive a restart");
        h.assertTrue(fresh.leave(guest) && !fresh.accept(guest,trip,3006),"Single-use pass");
        h.succeed();
    }

    static ServerPlayer player(ServerLevel world,String name,Vec3 position,List<View> views) {
        var p=new ServerPlayer(world.getServer(),world,new GameProfile(UUID.randomUUID(),name));
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet, PacketSendListener listener) {
                if(!(packet instanceof ClientboundCustomPayloadPacket payload)
                        || !payload.getIdentifier().toString().equals("pinnacleofpower:main")) return;
                var buf=payload.getData();
                try {
                    if(buf.readUnsignedByte()!=1) return; // FleetPacket.View discriminator
                    int mode=buf.readUnsignedByte();
                    views.add(new View(mode,buf.readLong(),buf.readResourceLocation(),buf.readResourceLocation(),
                            buf.readVarInt(),mode==View.CLOSE?null:FleetFrame.read(buf)));
                } finally { buf.release(); }
            }
        },p);
        p.moveTo(position);
        world.addNewPlayer(p);
        return p;
    }

    static void commission(ServerPlayer p) {
        var story=new CompoundTag();
        story.putString("stage","LIGHT");
        story.putBoolean("rescue",true);
        com.pinnacle.pop.power.PowerData.root(p).put("chronicle",story);
    }

    static CompoundTag berth(UUID owner,BlockPos origin) {
        var t=new CompoundTag();
        t.putByte("Refit",(byte)FleetCommand.DECK_VERSION);
        t.putUUID("Owner",owner);
        t.putLong("Origin",origin.asLong());
        t.putString("Orbit",Coruscant.ORBIT.toString());
        t.putString("Home",Galaxy.HOME.toString());
        t.putUUID("Docked",UUID.randomUUID());
        t.put("Battle",new FleetBattle(new Vec3(0,205,425),0).save());
        return t;
    }

    @GameTest(template="arena",batch="sky_traffic")
    public static void nightTraffic(GameTestHelper h) {
        var core=OrbitalTraffic.above(Galaxy.world(Coruscant.CITY),0);
        var rim=OrbitalTraffic.above(Galaxy.world(Naboo.WORLD),0);
        h.assertTrue(core.patrols()>rim.patrols() && rim.patrols()>0,"Core and Mid Rim patrols");
        for (var id : List.of(Galaxy.HOME, com.pinnacle.pop.trials.TrialGenerator.KAMINO,
                com.pinnacle.pop.planet.TatooineTowns.WORLD)) {
            var world=Galaxy.world(id);
            if (world==null) continue;
            var hidden=OrbitalTraffic.above(world,2);
            h.assertTrue(hidden.carriers()==0 && hidden.patrols()==0,"No traffic above "+id);
        }
        var visitor=OrbitalTraffic.above(Galaxy.world(Naboo.WORLD),1);
        h.assertTrue(visitor.carriers()==1 && visitor.patrols()==3,"Carrier joins Mid Rim patrols");
        h.assertTrue(OrbitalTraffic.visibility(0)==0 && OrbitalTraffic.visibility(.25f)==0
                && OrbitalTraffic.visibility(.5f)==1 && OrbitalTraffic.visibility(.75f)==0,"Night only");
        h.assertTrue(OrbitalTraffic.visibility(.28f)>0 && OrbitalTraffic.visibility(.28f)<1,"Twilight fade");
        var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            OrbitalTraffic.encode(visitor,buf);
            h.assertTrue(OrbitalTraffic.decode(buf).equals(visitor) && !buf.isReadable(),"Sky packet round trip");
        } finally { buf.release(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="sky_arrival",timeoutTicks=300)
    public static void orbitalArrival(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var deck=Galaxy.level(server,FleetCommand.DECK);
        var storage=server.overworld().getDataStorage();
        var previous=FleetCommand.get(server);
        var origin=new BlockPos(0,96,0);
        var captain=player(deck,"Pilot",Vec3.atBottomCenterOf(origin.offset(FlightDeck.ENTRY)),new ArrayList<>());
        commission(captain);
        try {
            var t=new CompoundTag();
            var ships=new ListTag();
            ships.add(berth(captain.getUUID(),origin));
            ships.add(berth(UUID.randomUUID(),origin.offset(1024,0,0)));
            t.put("Ships",ships);
            var data=FleetCommand.load(t);
            storage.set("pop_venators",data);
            FleetCommand.jump(captain,Naboo.WORLD);
            for(int i=1;i<FleetCommand.CHARGE;i++) FleetCommand.update(server,i,List.of(captain));
            h.assertTrue(data.surfaceCounts().equals(java.util.Map.of(Coruscant.CITY,2)),
                    "Charging does not move either carrier");
            FleetCommand.update(server,FleetCommand.CHARGE,List.of(captain));
            var expected=java.util.Map.of(Coruscant.CITY,1,Naboo.WORLD,1);
            h.assertTrue(data.surfaceCounts().equals(expected),"Arrival moves only the jumping ship");
            h.assertTrue(FleetCommand.load(data.save(new CompoundTag())).surfaceCounts().equals(expected),
                    "Surface formations survive reload without captains present");
        } finally {
            storage.set("pop_venators",previous);
            captain.discard();
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="crew",timeoutTicks=300)
    public static void sharedBridge(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var deck=Galaxy.level(server,FleetCommand.DECK);
        var storage=server.overworld().getDataStorage();
        var previous=FleetCommand.get(server);
        var origin=new BlockPos(0,96,0);
        var ground=origin.offset(0,13,5);
        var floor=deck.getBlockState(ground);
        var step=deck.getBlockState(ground.above());
        var cockpit=new ArrayList<View>();
        var window=new ArrayList<View>();
        var captain=player(deck,"Helm",Vec3.atBottomCenterOf(origin.offset(FlightDeck.ENTRY)),cockpit);
        commission(captain);
        var home=h.absoluteVec(new Vec3(3,2,3));
        var guest=player(h.getLevel(),"Crew",home,window);
        var players=List.of(guest,captain); // Observe before the captain in the server list.
        try {
            var t=new CompoundTag();
            var ships=new ListTag();
            ships.add(berth(captain.getUUID(),origin));
            ships.add(berth(guest.getUUID(),origin.offset(1024,0,0)));
            t.put("Ships",ships);
            storage.set("pop_venators",FleetCommand.load(t));
            deck.setBlockAndUpdate(ground,Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            deck.setBlockAndUpdate(ground.above(),Blocks.AIR.defaultBlockState());
            h.assertTrue(FleetCommand.invite(captain,guest)==1 && FleetCommand.join(guest,captain)==1
                    && guest.level()==deck,"Accepting places a guest on the captain's ship");
            FleetCommand.update(server,1,players);
            h.assertTrue(window.size()==1 && window.get(0).berth()==origin.asLong(),"Visitor sees the shared ship");
            FleetCommand.update(server,2,players);
            h.assertTrue(window.size()==1,"No repeats while idle");
            FleetCommand.jump(captain,Naboo.WORLD);
            h.assertTrue(captain.position().distanceTo(Vec3.atBottomCenterOf(ground.above()))<.01
                    && captain.getXRot()==-15 && deck.isEmptyBlock(ground.above()),
                    "Helm faces the forward glass from the flush station");
            var exit=new FleetPacket(0,FleetFrame.EXIT,-1,(byte)0,(byte)0);
            FleetCommand.input(guest,exit);
            FleetCommand.update(server,4,players);
            var jump=window.get(window.size()-1);
            h.assertTrue(jump.charge()==FleetCommand.CHARGE-1 && jump.planet().equals(Naboo.WORLD),
                    "Guests see the jump and cannot cancel the pilot's controls");
            FleetCommand.input(captain,exit);
            server.getCommands().performPrefixedCommand(captain.createCommandSourceStack(),"venator helm");
            FleetCommand.input(captain,new FleetPacket(FleetFrame.FORWARD,FleetFrame.ENGAGE|FleetFrame.SURGE,
                    -1,(byte)0,(byte)0));
            FleetCommand.update(server,6,players);
            var command=cockpit.get(cockpit.size()-1);
            var view=window.get(window.size()-1);
            h.assertTrue(command.mode()==View.UPDATE && view.mode()==View.WINDOW
                    && view.frame().equals(command.frame()) && !view.frame().flashes().isEmpty(),
                    "The commander and visitor receive the same live contacts and impacts");
            FleetCommand.input(captain,exit);
            FleetCommand.update(server,8,players);
            var paused=window.get(window.size()-1);
            h.assertTrue(paused.frame().ships().size()==view.frame().ships().size() && paused.frame().flashes().isEmpty(),
                    "Releasing the helm keeps the fleet in view and clears flashes");
            h.assertTrue(FleetCommand.leave(guest)==1 && guest.level()==h.getLevel()
                    && guest.position().distanceTo(home)<.01,"Guests leave at their own point of origin");
        } finally {
            storage.set("pop_venators",previous);
            captain.discard();
            guest.discard();
            deck.setBlockAndUpdate(ground.above(),step);
            deck.setBlockAndUpdate(ground,floor);
        }
        h.succeed();
    }
}
