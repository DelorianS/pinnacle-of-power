package com.pinnacle.pop.fleet;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.net.Approach;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class StarportTests {
    @GameTest(template="arena",batch="port_build",timeoutTicks=1300)
    public static void piers(GameTestHelper h) {
        var server=h.getLevel().getServer();
        h.assertTrue(Starport.get(server.overworld())==null,"No port on unrelated worlds");
        var ports=new ArrayList<Starport>();
        for(var id:java.util.List.of(Naboo.WORLD,Coruscant.CITY,TatooineTowns.WORLD)) {
            var level=Galaxy.level(server,id);
            if(level==null && id.equals(TatooineTowns.WORLD)) continue;
            var port=Starport.get(level);
            h.assertTrue(port.request(),"Port within world border "+id);
            level.setChunkForced(port.pad(1).getX()>>4,port.pad(1).getZ()>>4,true);
            ports.add(port);
        }
        h.succeedWhen(()->{
            for(var port:ports) h.assertTrue(port.ready(),"Pier assembly "+port.origin);
            for(var port:ports) {
                var level=port.level;
                if (level.dimension().location().equals(TatooineTowns.WORLD)) checkField(h,port);
                var ship=ModEntities.STARSHIP.get().create(level);
                for(int i=0;i<8;i++) {
                    var at=port.pad(i);
                    h.assertTrue(port.clear(ship,at),"Clear approach "+at+" on "+level.dimension());
                    var position=Vec3.atBottomCenterOf(at.above(46)).add(24,0,14);
                    for(int t=0;t<200;t++) position=position.add(Starship.guidance(position,at));
                    h.assertTrue(position.distanceTo(Vec3.atBottomCenterOf(at))<.01,"Guidance converges");
                }
                var parked=port.pad(1);
                ship.moveTo(Vec3.atBottomCenterOf(parked));
                level.addFreshEntity(ship);
                try {
                    var second=ModEntities.STARSHIP.get().create(level);
                    second.setFalcon();
                    var actual=port.assign(second);
                    h.assertTrue(actual!=null && !actual.equals(parked),"Second ship avoids occupied bay on "+level.dimension()+
                            ", actual "+actual+" parked "+parked+" loaded "+(level.getEntity(ship.getUUID())!=null));
                } finally { ship.discard(); }
            }
            for (var port:ports) port.level.setChunkForced(port.pad(1).getX()>>4,port.pad(1).getZ()>>4,false);
        });
    }

    private static void checkField(GameTestHelper h,Starport port) {
        var level=port.level;
        h.assertTrue(port.origin.getY()==TatooineTowns.stripFloor(level),"Runway meets the desert");
        var field=Starport.model(false,TatooineTowns.WORLD);
        for (var cell:field) {
            var at=port.origin.offset(cell.pos());
            h.assertTrue(cell.pos().getY()>=0,"No buried pier footings");
            if (!level.getBlockState(at).equals(cell.state()))
                h.fail("Missing airfield cell "+cell.state()+" at "+at+" found "+level.getBlockState(at));
        }
        for (var cell:Starport.model(true,TatooineTowns.WORLD))
            if (!level.isEmptyBlock(port.origin.offset(cell.pos()))) h.fail("Obstructed carrier at "+cell.pos());
        var restored=new Starport(level,port.save(new CompoundTag()));
        h.assertTrue(restored.ready() && restored.origin.equals(port.origin),"Grounded field survives reload");

        // A partial legacy save must retire only matching blocks, even across a second save.
        var old=new CompoundTag();
        old.putInt("Pier",2);
        var legacy=new Starport(level,old);
        var first=Starport.model(false).get(0);
        var at=legacy.origin.offset(first.pos());
        var edited=legacy.origin.offset(Starport.model(false).get(1).pos());
        level.setBlock(at,first.state(),Starport.FLAGS);
        level.setBlock(edited,Blocks.GOLD_BLOCK.defaultBlockState(),Starport.FLAGS);
        try {
            legacy.lowerIfVacant();
            var resumed=new Starport(level,legacy.save(new CompoundTag()));
            h.assertTrue(resumed.origin.equals(port.origin) && !resumed.ready(),"Old pier queued at ground level");
            resumed.build();
            resumed.build();
            h.assertTrue(level.isEmptyBlock(at) && level.getBlockState(edited).is(Blocks.GOLD_BLOCK),
                    "Retire matching deck blocks and preserve edits");
        } finally {
            level.setBlock(at,Blocks.AIR.defaultBlockState(),Starport.FLAGS);
            level.setBlock(edited,Blocks.AIR.defaultBlockState(),Starport.FLAGS);
        }
    }

    @GameTest(template="arena",batch="desert_grading")
    public static void grade(GameTestHelper h) {
        var level=h.getLevel();
        // The enclosed test arena has a barrier roof. Build three open-sky columns above it.
        var origin=h.absolutePos(new BlockPos(4,0,4)).atY(level.getMaxBuildHeight()-8);
        var surface=Blocks.CUT_SANDSTONE.defaultBlockState();
        try {
            level.setBlock(origin.below(3),Blocks.SANDSTONE.defaultBlockState(),Starport.FLAGS);
            EisleyStrip.grade(level,origin,BlockPos.ZERO,surface);
            h.assertTrue(level.getBlockState(origin).equals(surface)
                    && level.getBlockState(origin.below()).is(Blocks.SANDSTONE),"Hollow filled below runway");
            level.setBlock(origin.east(),Blocks.SANDSTONE.defaultBlockState(),Starport.FLAGS);
            level.setBlock(origin.east().above(),Blocks.SANDSTONE.defaultBlockState(),Starport.FLAGS);
            EisleyStrip.grade(level,origin,BlockPos.ZERO.east(),surface);
            h.assertTrue(level.getBlockState(origin.east()).equals(surface)
                    && level.isEmptyBlock(origin.east().above()),"Dune graded flush");
            level.setBlock(origin.west(),Blocks.CHEST.defaultBlockState(),Starport.FLAGS);
            level.setBlock(origin.west().above(),Blocks.SANDSTONE.defaultBlockState(),Starport.FLAGS);
            EisleyStrip.grade(level,origin,BlockPos.ZERO.west(),surface);
            h.assertTrue(level.getBlockState(origin.west()).is(Blocks.CHEST)
                    && level.getBlockState(origin.west().above()).is(Blocks.SANDSTONE),"Protected column intact");
        } finally {
            for (var at:BlockPos.betweenClosed(origin.west().below(3),origin.east().above()))
                level.setBlock(at,Blocks.AIR.defaultBlockState(),Starport.FLAGS);
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="flight_clock")
    public static void clock(GameTestHelper h) {
        var state=new Starport.Docking();
        state.start();
        var tag=new CompoundTag();
        state.save(tag);
        h.assertTrue(tag.getInt("FlightTicks")==Approach.FLIGHT,"Full approach before block placement");
        tag.putInt("FlightTicks",103);
        state=new Starport.Docking();
        state.load(tag);
        var message=state.view(Starport.get(Galaxy.level(h.getLevel().getServer(),Naboo.WORLD)),BlockPos.ZERO);
        var buffer=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            message.write(buffer);
            h.assertTrue(message.equals(Approach.read(buffer)) && message.time(3)==100,"Resume approach on both sides");
        } finally { buffer.release(); }
        for(int i=1;i<=Approach.FLIGHT;i++)
            h.assertTrue(Approach.pose(i).height()>Approach.pose(i-1).height()
                    && Approach.pose(i).aft()>=Approach.pose(i-1).aft(),"Continuous descent");
        h.assertTrue(Approach.pose(0).height()==0 && Approach.pose(24).aft()==0,"Vertical touchdown");
        h.succeed();
    }

    @GameTest(template="arena",batch="port_carrier",timeoutTicks=1800)
    public static void carrier(GameTestHelper h) { landing(h,false); }

    @GameTest(template="arena",batch="providence_strip",timeoutTicks=1800)
    public static void dreadnaught(GameTestHelper h) { landing(h,true); }

    private static void landing(GameTestHelper h,boolean providence) {
        var server=h.getLevel().getServer();
        var deck=Galaxy.level(server,FleetCommand.DECK);
        var port=Starport.get(Galaxy.level(server,Coruscant.CITY));
        var storage=server.overworld().getDataStorage();
        var previous=FleetCommand.get(server);
        var origin=new BlockPos(0,96,0);
        var captain=FleetCrewTests.player(deck,"Dockmaster",Vec3.atBottomCenterOf(origin.offset(FlightDeck.ENTRY)),new ArrayList<>());
        FleetCrewTests.commission(captain);
        var other=FleetCrewTests.player(deck,"Waiting",Vec3.atBottomCenterOf(origin.offset(1024,0,0)),new ArrayList<>());
        FleetCrewTests.commission(other);
        var t=new CompoundTag();
        var ships=new ListTag();
        var berth=FleetCrewTests.berth(captain.getUUID(),origin);
        if(providence) {
            com.pinnacle.pop.power.PowerData.root(captain).getCompound("chronicle").putString("stage","SITH");
            berth.getCompound("Battle").putBoolean("Providence",true);
        }
        ships.add(berth);
        ships.add(FleetCrewTests.berth(other.getUUID(),origin.offset(1024,0,0)));
        t.put("Ships",ships);
        storage.set("pop_venators",FleetCommand.load(t));
        var hatch=port.origin.offset(22,13,0);
        var obstruction=port.origin.offset(31,1,0);
        h.assertTrue(FleetCommand.land(captain)==1 && FleetCommand.land(other)==0,"Exclusive strip");
        h.assertTrue(FleetCommand.get(server).surfaceCounts().get(Coruscant.CITY)==1,"No duplicate sky hull");
        h.startSequence().thenWaitUntil(()->h.assertTrue(port.ready(),"Preparing strip"))
            .thenWaitUntil(()->h.assertTrue(port.hull(hatch),"Ship reaches pier"))
            .thenWaitUntil(()->{
                if(providence) h.assertTrue(port.level.getBlockState(port.origin.offset(0,37,-50)).is(Blocks.GRAY_CONCRETE),
                        "Providence command tower installed");
                var start=Vec3.atBottomCenterOf(origin.offset(-6,14,-8)).add(0,0,-.1);
                captain.moveTo(start);
                h.assertTrue(deck.noCollision(captain),"Hatch accessible");
                h.assertTrue(FleetCommand.get(server).crossRamp(captain),"Hatch open at touchdown");
            })
            .thenExecute(()->{
                var data=FleetCommand.get(server);
                h.assertTrue(captain.level()==port.level && port.level.noCollision(captain)
                        && !data.crossRamp(captain),"Arrive at the stairs without bouncing back");
                captain.moveTo(Vec3.atBottomCenterOf(port.origin.offset(23,10,0)));
                h.assertTrue(data.crossRamp(captain) && captain.level()==deck && !data.crossRamp(captain),"Walk back to bridge");
                var home=h.absoluteVec(new Vec3(3,2,3));
                var guest=FleetCrewTests.player(h.getLevel(),"ShoreParty",home,new ArrayList<>());
                h.assertTrue(FleetCommand.invite(captain,guest)==1 && FleetCommand.join(guest,captain)==1,"Invite crew at the pier");
                guest.moveTo(Vec3.atBottomCenterOf(origin.offset(-6,14,-8)).add(0,0,-.1));
                h.assertTrue(data.crossRamp(guest) && guest.level()==port.level,"Crew walk ashore");
                h.assertTrue(FleetCommand.takeoff(captain)==0,"Keep the ramp open while a guest is on it");
                storage.set("pop_venators",FleetCommand.load(data.save(new CompoundTag())));
                data=FleetCommand.get(server);
                var landing=Vec3.atBottomCenterOf(port.origin.offset(23,10,0));
                var stranger=FleetCrewTests.player(port.level,"Stranger",landing,new ArrayList<>());
                h.assertTrue(!data.crossRamp(stranger),"Cannot follow crew without a boarding pass");
                stranger.discard();
                guest.moveTo(landing);
                h.assertTrue(data.crossRamp(guest) && guest.level()==deck,"Crew shore pass survives restart");
                h.assertTrue(FleetCommand.takeoff(guest)==0,"Returning crew cannot take off");
                h.assertTrue(FleetCommand.leave(guest)==1 && guest.level()==h.getLevel()
                        && guest.position().distanceTo(home)<.1,"Guest retains their original return point");
                guest.discard();
                h.assertTrue(FleetCommand.leave(captain)==1,"Manual exit retained");
            })
            .thenExecute(()->{
                var data=FleetCommand.get(server);
                storage.set("pop_venators",FleetCommand.load(data.save(new CompoundTag())));
                h.assertTrue(port.hull(obstruction) && captain.level()==port.level,"Stairs survive reload");
                for(int x=23;x<=31;x++) {
                    var step=port.origin.offset(x,32-x,0);
                    h.assertTrue(port.hull(step) && port.level.isEmptyBlock(step.above()) && port.level.isEmptyBlock(step.above(2)),
                            "Clear step "+step);
                }
                h.assertTrue(port.transfer(captain) && port.transfer(captain),"Return transit");
                h.assertTrue(FleetCommand.board(captain)==1 && captain.level()==deck,"Reboard");
                h.assertTrue(FleetCommand.takeoff(captain)==1,"Take off");
            }).thenWaitUntil(()->h.assertTrue(FleetCommand.get(server).surfaceCounts().get(Coruscant.CITY)==2,"Orbit restored"))
            .thenExecute(()->{
                h.assertTrue(port.level.isEmptyBlock(hatch) && port.level.isEmptyBlock(obstruction),"Hull and boarding stairs removed");
                port.level.setBlock(obstruction,Blocks.EMERALD_BLOCK.defaultBlockState(),2);
                h.assertTrue(FleetCommand.land(captain)==1,"Retry with obstruction");
            }).thenWaitUntil(()->h.assertTrue(FleetCommand.get(server).surfaceCounts().get(Coruscant.CITY)==2,"Abort and roll back"))
            .thenExecute(()->{
                h.assertTrue(port.level.isEmptyBlock(hatch) && port.level.getBlockState(obstruction).is(Blocks.EMERALD_BLOCK),
                        "Preserve obstruction without leaving a partial hull");
                port.level.removeBlock(obstruction,false);
                storage.set("pop_venators",previous);
                captain.discard();
                other.discard();
            }).thenSucceed();
    }
}
