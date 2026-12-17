package com.pinnacle.pop.life;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class ResidentTests {
    @GameTest(template="arena",batch="residents")
    public static void residents(GameTestHelper h) {
        for (var kind : Species.values()) {
            var mob = kind.type().create(h.getLevel());
            h.assertTrue(mob!=null && mob.kind==kind,"Correct entity factory for "+kind);
            if (kind.citizen()) {
                h.assertTrue(kind.phrases()==5,"Voice bank for "+kind);
                for (int i=0;i<kind.phrases();i++) {
                    h.assertTrue(kind.speech(i)!=kind.call() && kind.speech(i)!=kind.alarm(),"Separate dialogue channel");
                    h.assertTrue(kind.track(i).matches("[0-9a-f]+0"),"Valid mouth track");
                }
                mob.speakToVisitor();
                if (kind!=Species.ORRI_BROKER)
                    h.assertTrue(!LocalTalk.line(mob,0).equals(LocalTalk.line(mob,1)),"Varied conversation for "+kind);
            }
            CompoundTag tag = mob.saveWithoutId(new CompoundTag());
            var copy = kind.type().create(h.getLevel());
            copy.load(tag);
            h.assertTrue(copy.getUUID().equals(mob.getUUID()),"Persistent palette seed");
            h.assertTrue(Math.abs(copy.getVoicePitch()-mob.getVoicePitch())<.056,"Persistent voice register");
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="residents")
    public static void ternFlight(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Naboo.WORLD);
        var bird=com.pinnacle.pop.registry.ModEntities.LAKE_TERN.get().create(level);
        var centre=new net.minecraft.world.phys.Vec3(0,210,0);
        bird.beginCircuit(centre,28,0);
        var start=bird.position();
        level.getChunkAt(bird.blockPosition());
        h.assertTrue(level.addFreshEntity(bird),"Tern enters Naboo");
        try {
            // ServerLevel advances tickCount before dispatching the entity tick.
            for (int i=0;i<24;i++) level.tickNonPassenger(bird);
            h.assertTrue(bird.isAlive() && bird.position().distanceTo(start)>4 && bird.getY()>207
                    && bird.getY()<214 && !bird.shouldBeSaved(),"Flying circuit over Theed at "+bird.position()+" age "+bird.tickCount+" alive "+bird.isAlive()+" saved "+bird.shouldBeSaved());
        } finally { bird.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="residents",timeoutTicks=300)
    public static void arrivals(GameTestHelper h) {
        arrive(h,Naboo.WORLD, Naboo.PORT,Species.ITHORIAN_BOTANIST);
        var station=Galaxy.level(h.getLevel().getServer(),TrialGenerator.KAMINO);
        h.assertTrue(!Galaxy.publicRoutes(Galaxy.world(TrialGenerator.KAMINO))
                && Population.place(station,new BlockPos(0,96,44),Species.VEYR_NAVIGATOR)==null,
                "No visitors on Kamino");
        arrive(h,TrialGenerator.ILUM,new BlockPos(0,96,60),Species.RIME_STRIDER);
        h.succeed();
    }

    @GameTest(template="arena",batch="residents")
    public static void expeditions(GameTestHelper h) {
        for (String world : new String[]{"ad_astra:moon","ad_astra:mars","ad_astra:venus","ad_astra:mercury",
                "swplanets:mustafar","swplanets:mandalore","pinnacleofpower:kamino_orbit"}) {
            h.assertTrue(!Population.temperate(ResourceLocation.parse(world)),"No unsuited expeditions on "+world);
        }
        var forest=ResourceLocation.parse("swplanets:endor");
        if (Galaxy.world(forest)!=null) h.assertTrue(Population.temperate(forest),"Temperate forest");
        h.succeed();
    }

    @GameTest(template="arena",batch="cantina",timeoutTicks=400)
    public static void cantina(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var world=com.pinnacle.pop.planet.TatooineTowns.WORLD;
        var level=Galaxy.level(server,world);
        h.assertTrue(Population.citizensAllowed(world) && !Galaxy.publicRoutes(Galaxy.world(world))
                && !Population.citizensAllowed(TrialGenerator.KAMINO),"Only Tatooine gets the exception");
        if(level==null) {h.succeed();return;}
        var bar=new BlockPos(-2064,com.pinnacle.pop.planet.TatooineTowns.portFloor(level),1057);
        var chunks=net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(bar),1).toList();
        for(var c:chunks) level.setChunkForced(c.x,c.z,true);
        h.startSequence().thenWaitUntil(()->{
            for(var c:chunks) h.assertTrue(level.isPositionEntityTicking(c.getWorldPosition()),"Waiting for Mos Eisley");
        }).thenExecute(()->{
            try {
                h.assertTrue(level.getBlockState(bar.offset(8,0,0)).is(net.minecraft.world.level.block.Blocks.PACKED_MUD)
                        && level.isEmptyBlock(bar.offset(8,1,0)),"Gingar's desk");
                h.assertTrue(level.getBlockState(bar.offset(-7,2,2)).is(net.minecraft.world.level.block.Blocks.JUKEBOX),"Bandstand");
                for(int i=0;i<2;i++) PalaceLife.populate(level,bar,PalaceLife.CANTINA);
                for(var role:PalaceLife.CANTINA)
                    h.assertTrue(level.getEntity(role.id()) instanceof Inhabitant,"Missing "+role.name());
                arrive(h,world,bar.offset(16,1,0),Species.VELI_GUIDE);
            } finally {
                for(var role:PalaceLife.CANTINA) {
                    var mob=level.getEntity(role.id());
                    if(mob!=null) mob.discard();
                }
                for(var c:chunks) level.setChunkForced(c.x,c.z,false);
            }
        }).thenSucceed();
    }

    private static void arrive(GameTestHelper h, ResourceLocation id, BlockPos centre, Species kind) {
        var level=Galaxy.level(h.getLevel().getServer(),id);
        for (int x : new int[]{-8,8}) for (int z : new int[]{-8,8}) level.getChunkAt(centre.offset(x,0,z));
        for (var pos : BlockPos.withinManhattan(centre,5,0,5)) {
            var mob=Population.place(level,pos,kind);
            if (mob==null) continue;
            h.assertTrue(mob.isAddedToWorld() && mob.blockPosition().equals(pos),"Landed on "+id);
            mob.discard();
            return;
        }
        h.fail("No valid footing for "+kind+" at "+centre+" on "+id);
    }
}
