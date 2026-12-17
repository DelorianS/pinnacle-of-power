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

    @GameTest(template="arena",batch="residents",timeoutTicks=300)
    public static void arrivals(GameTestHelper h) {
        arrive(h,Naboo.WORLD, Naboo.PORT,Species.ITHORIAN_BOTANIST);
        arrive(h,TrialGenerator.KAMINO,new BlockPos(0,96,44),Species.VEYR_NAVIGATOR);
        arrive(h,TrialGenerator.KAMINO,new BlockPos(-54,96,0),Species.SELN_SURVEYOR);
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
        if (Galaxy.world(forest)!=null) h.assertTrue(Population.temperate(forest),"Forest expeditions");
        h.succeed();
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
