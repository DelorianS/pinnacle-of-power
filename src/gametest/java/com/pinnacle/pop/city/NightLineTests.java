package com.pinnacle.pop.city;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class NightLineTests {
    @GameTest(template="arena",batch="night_line")
    public static void service(GameTestHelper h) {
        var city=new CityColumn();
        int floor=NightLine.FLOOR-CityColumn.MIN;
        h.assertTrue(city.build(96,26)[floor].is(Coruscant.LIFT.get()),"Missing connection to the skyport");
        for (var stop:NightLine.STOPS) {
            for (int z=10;z<21;z++) {
                var hall=city.build(stop.x(),z);
                h.assertTrue(hall[floor].isSolid() && hall[floor+1].isAir() && hall[floor+2].isAir(),"Blocked entrance "+stop);
            }
            if (stop.vendor!=null) {
                var counter=city.build(stop.x(),7);
                for (int i=1;i<=3;i++) h.assertTrue(counter[floor+i].isAir(),"No room for "+stop.vendor);
            }
        }
        for (int x=-9;x<=201;x++) for (int z=20;z<=25;z++) {
            var row=city.build(x,z);
            for (int y=1;y<=3;y++) h.assertTrue(row[floor+y].isAir(),"Obstruction at "+x+","+z);
        }
        int[] visits=new int[5];
        for (int t=0;t<NightTrain.PERIOD;t++) for (int slot=0;slot<NightTrain.TRAINS;slot++) {
            var run=NightTrain.run(t,slot);
            var next=NightTrain.run(t+1,slot);
            if (run.tick()==0) visits[run.from()]++;
            h.assertTrue(run.at().distanceTo(next.at())<.8,"Discontinuous train motion");
            if (run.boarding()) h.assertTrue(run.at().equals(next.at()),"Train moved during boarding");
            for (int other=0;other<slot;other++) {
                var at=NightTrain.run(t,other).at();
                h.assertTrue(Math.abs(at.x-run.at().x)>18.8 || Math.abs(at.z-run.at().z)>2.1,"Overlapping trains");
            }
        }
        for (int count:visits) h.assertTrue(count>=NightTrain.TRAINS,"Missing stop");
        h.succeed();
    }

    @GameTest(template="arena",batch="night_line")
    public static void rushHour(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        // The two train doors straddle a chunk boundary. Entity lookups need both sides ticking.
        boolean west=level.setChunkForced(8,1,true);
        boolean east=level.setChunkForced(9,1,true);
        h.startSequence().thenWaitUntil(()->h.assertTrue(level.isPositionEntityTicking(new BlockPos(140,-57,20))
                && level.isPositionEntityTicking(new BlockPos(148,-57,20)), "Platform loading"))
                .thenExecute(()->{
                    try { checkBoarding(h,level); }
                    finally {
                        if (west) level.setChunkForced(8,1,false);
                        if (east) level.setChunkForced(9,1,false);
                    }
                }).thenSucceed();
    }

    private static void checkBoarding(GameTestHelper h,net.minecraft.server.level.ServerLevel level) {
        var train=ModEntities.NIGHT_TRAIN.get().create(level);
        train.moveTo(144.5,-57,21.5,0,0);
        var origin=train.position();
        var guests=new java.util.ArrayList<Inhabitant>();
        try {
            NightLife.populate(level,train);
            for (var e:train.getPassengers()) guests.add((Inhabitant)e);
            h.assertTrue(guests.size()==12 && !train.hasRoom(),"Unfilled passenger cars");
            for (int i=0;i<guests.size();i++) {
                h.assertTrue(Math.abs(NightTrain.place(i))>2,"Passenger in player car");
                for (int k=0;k<i;k++)
                    h.assertTrue(Math.abs(NightTrain.place(i)-NightTrain.place(k))>.85,"Crowded seat");
            }
            for (int tick:new int[]{13,20})
                NightLife.interchange(level,train,new NightTrain.Run(3,4,tick,origin));
            h.assertTrue(train.getPassengers().size()==10,"Both doors should release a rider");
            for (int i:new int[]{-1,1}) {
                var local=Species.KESH_COURIER.type().create(level);
                local.addTag(NightLife.LOCAL);
                local.moveTo(origin.x+3.6*i,-57,20.5,0,0);
                level.addFreshEntity(local);
                guests.add(local);
            }
            for (int tick:new int[]{28,52,61})
                NightLife.interchange(level,train,new NightTrain.Run(3,4,tick,origin));
            h.assertTrue(guests.get(12).getVehicle()==train && guests.get(13).getVehicle()==train,"Waiting passengers missed the train");
            h.assertTrue(!guests.get(10).isPassenger() && !guests.get(11).isPassenger(),"Departing riders reboarded");
        } finally {
            for (var guest:guests) guest.discard();
            train.discard();
        }
    }

    @GameTest(template="arena",batch="night_line",timeoutTicks=400)
    public static void retrofit(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var chunk=level.getChunk(9,0);
        var previous=new CityColumn(false,false);
        var cursor=new BlockPos.MutableBlockPos();
        for (int x=144;x<160;x++) for (int z=4;z<16;z++) {
            var states=previous.build(x,z);
            for (int y=-58;y<=-51;y++) level.setBlock(cursor.set(x,y,z),states[y-CityColumn.MIN],18);
        }
        var edit=new BlockPos(151,-57,12);
        var room=new BlockPos(144,-57,12);
        var old=level.getBlockState(edit);
        level.setBlock(edit,Blocks.EMERALD_BLOCK.defaultBlockState(),18);
        UnderlevelUpgrade.retrofitRail(level,chunk);
        h.assertTrue(level.getBlockState(edit).is(Blocks.EMERALD_BLOCK) && !level.isEmptyBlock(room),"Overwrote edited diner site");
        level.setBlock(edit,old,18);
        UnderlevelUpgrade.retrofitRail(level,chunk);
        h.assertTrue(level.isEmptyBlock(room),"Untouched diner site failed to upgrade");
        h.succeed();
    }
}
