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
    public static void marketRefit(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var chunk=level.getChunk(6,1);
        var city=new CityColumn();
        var cursor=new BlockPos.MutableBlockPos();
        for (int x=96;x<112;x++) for (int z=16;z<32;z++) {
            var states=city.beforeBazaar(x,z);
            int j=Math.floorDiv(z+24,48), u=x-96, v=z-j*48;
            Underworld.build(states,x,z,2,j,u,v,Math.max(u,Math.abs(v)),Math.min(u,Math.abs(v)),CityColumn.hash(2,j),true);
            for (int y=-58;y<=-43;y++) level.setBlock(cursor.set(x,y,z),states[y-CityColumn.MIN],18);
        }
        var mark=new BlockPos(100,-53,19);
        var track=new BlockPos(97,-58,21);
        var old=level.getBlockState(mark);
        level.setBlock(mark,Blocks.EMERALD_BLOCK.defaultBlockState(),18);
        UnderlevelUpgrade.retrofitBazaar(level,chunk,true);
        h.assertTrue(level.getBlockState(mark).is(Blocks.EMERALD_BLOCK) && level.getBlockState(track).is(Coruscant.TITANIUM.get()),
                "Refit touched a decorated station");
        level.setBlock(mark,old,18);
        UnderlevelUpgrade.retrofitBazaar(level,chunk,true);
        h.assertTrue(level.getBlockState(mark)==Furnishings.state("pinnacleofpower:skyport_beacon"),"Missing Skyport emblem");
        var registry=net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        var plating=registry.getOptional(net.minecraft.resources.ResourceLocation.tryParse("ad_astra:encased_steel_block"));
        h.assertTrue(level.getBlockState(track).is(plating.orElse(Coruscant.TITANIUM.get())),"Wrong profile finish");
        h.assertTrue(level.getBlockState(new BlockPos(96,-58,26)).is(Coruscant.LIFT.get()),"Lost lift in refit");
        h.succeed();
    }

    @GameTest(template="arena",batch="night_line")
    public static void concourse(GameTestHelper h) {
        var city=new CityColumn();
        int base=NightLine.FLOOR-CityColumn.MIN;
        for (int x=-9;x<=201;x++) {
            for (int z=20;z<=25;z++) {
                var lane=city.build(x,z);
                h.assertTrue(lane[base].isSolid(),"Missing track bed");
                if (z==21 && x>=0 && x<=192)
                    h.assertTrue(NightTrain.trackBed(lane[base]),"Train would despawn at "+x);
                for (int y=1;y<=5;y++) h.assertTrue(lane[base+y].isAir(),"Low clearance at "+x+","+z);
            }
        }
        for (int x : new int[]{24,120}) for (int dx=-2;dx<=2;dx++) for (int z=11;z<=34;z++) {
            int height=Math.min(6,Math.min(z-11,34-z));
            var path=city.build(x+dx,z);
            h.assertTrue(!path[base+height].isAir() && path[base+height+1].isAir()
                    && path[base+height+2].isAir(),"Broken footbridge at "+x+","+z);
        }
        for (var stop : NightLine.STOPS) {
            for (int dx=-8;dx<=8;dx++) for (int z : new int[]{17,18,19,26,27,29,31,32}) {
                var path=city.build(stop.x()+dx,z);
                h.assertTrue(path[base].isSolid() && path[base+1].isAir() && path[base+2].isAir(),
                        "Platform obstruction at "+stop+" "+dx+","+z);
            }
            for (int dx : new int[]{-7,7}) {
                var cabinet=city.build(stop.x()+dx,36);
                h.assertTrue(cabinet[base+1].is(Coruscant.DARK.get()) && cabinet[base+2]==cabinet[base+3]
                        && cabinet[base+4].is(Coruscant.DARK.get()),"Missing street food at "+stop);
            }
        }
        int seen=0;
        for (int i=10;i<100 && seen!=7;i++) {
            if (!Underworld.court(i,3)) continue;
            int kind=CityColumn.hash(i,3)>>9 & 7;
            seen|=1<<kind;
            h.assertTrue(city.build(48*i+20,144)[base].is(Coruscant.LIFT.get()),"Lost street lift");
            for (int d=-24;d<24;d++) {
                var path=city.build(48*i+d,148);
                h.assertTrue(path[base+1].isAir() && path[base+2].isAir(),"Blocked through route");
                var intersection=city.build(48*i+d,168);
                for (int y=1;y<=4;y++) h.assertTrue(intersection[base+y].isAir(),"Closed intersection");
            }
        }
        h.assertTrue(seen==7,"Missing courtyard variants");
        h.succeed();
    }

    @GameTest(template="arena",batch="night_line")
    public static void previousLine(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var chunk=level.getChunk(3,2);
        var city=new CityColumn();
        var cursor=new BlockPos.MutableBlockPos();
        for (int x=48;x<64;x++) for (int z=32;z<48;z++) {
            var states=city.beforeBazaar(x,z);
            for (int y=-58;y<=-43;y++) level.setBlock(cursor.set(x,y,z),states[y-CityColumn.MIN],18);
        }
        var edit=new BlockPos(63,-44,39);
        var square=new BlockPos(48,-57,32);
        var old=level.getBlockState(edit);
        level.setBlock(edit,Blocks.EMERALD_BLOCK.defaultBlockState(),18);
        UnderlevelUpgrade.retrofitBazaar(level,chunk,false);
        h.assertTrue(level.getBlockState(edit).is(Blocks.EMERALD_BLOCK) && !level.isEmptyBlock(square),
                "Edited arcade changed during retrofit");
        level.setBlock(edit,old,18);
        UnderlevelUpgrade.retrofitBazaar(level,chunk,false);
        h.assertTrue(level.isEmptyBlock(square),"Arcade failed to open on untouched save");
        h.assertTrue(StreetFood.cabinet(level,new BlockPos(55,-56,36)),"Food kiosk lost its menu");
        h.succeed();
    }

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
                h.assertTrue(Math.abs(at.x-run.at().x)>20.22 || Math.abs(at.z-run.at().z)>2.84,"Overlapping trains");
            }
        }
        for (int count:visits) h.assertTrue(count>=NightTrain.TRAINS,"Missing stop");
        h.succeed();
    }

    @GameTest(template="arena",batch="night_line")
    public static void walkThroughCars(GameTestHelper h) {
        var train=ModEntities.NIGHT_TRAIN.get().create(h.getLevel());
        var first=h.makeMockPlayer();
        var walker=h.makeMockPlayer();
        var third=h.makeMockPlayer();
        train.setPos(h.absoluteVec(net.minecraft.world.phys.Vec3.ZERO));
        try {
            h.assertTrue(first.startRiding(train) && walker.startRiding(train) && third.startRiding(train),"Cannot board");
            h.assertFalse(h.makeMockPlayer().startRiding(train),"Exceeded player capacity");
            h.assertFalse(train.shouldRiderSit(),"Players should stand");
            train.positionRider(walker);
            var before=walker.position();
            first.stopRiding();
            train.positionRider(walker);
            h.assertTrue(before.equals(walker.position()),"Another passenger leaving moved the walker");

            walker.setYRot(0);
            walker.zza=1;
            for (int i=0;i<12;i++) train.walk(walker);
            train.positionRider(walker);
            h.assertTrue(Math.abs(walker.getZ()-train.getZ()-NightTrain.SIDE)<.001,"Did not stop at window");
            walker.setYRot(90);
            for (int i=0;i<65;i++) {
                train.setPos(NightTrain.run(3*NightTrain.LEG+125+i,0).at());
                train.walk(walker);
                train.positionRider(walker);
                h.assertTrue(walker.getY()==train.getY()+NightTrain.DECK,"Left deck");
                if (walker.getX()<train.getX()-2.1)
                    h.assertTrue(walker.getZ()-train.getZ()<.13,"Walked into commuters");
            }
            h.assertTrue(Math.abs(walker.getX()-train.getX()+NightTrain.AISLE_END)<.001,"Missed west cab");
            walker.zza=0;
            walker.xxa=1;
            walker.setYRot(0);
            for (int i=0;i<110;i++) train.walk(walker);
            train.positionRider(walker);
            h.assertTrue(Math.abs(walker.getX()-train.getX()-NightTrain.AISLE_END)<.001,"Missed east cab");
            train.positionRider(third);
            h.assertTrue(third.getX()==train.getX()-1 && third.getZ()==train.getZ(),"Idle passenger drifted");
        } finally {
            train.discard();
        }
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
                local.moveTo(origin.x+3.6*i,-57,19.5,0,0);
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
