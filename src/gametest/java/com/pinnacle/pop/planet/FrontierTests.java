package com.pinnacle.pop.planet;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.exile.ExileWorlds;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class FrontierTests {
    @GameTest(template="arena",batch="frontier")
    public static void territory(GameTestHelper h) {
        var choices=new java.util.HashSet<Integer>();
        for (int x=-32;x<32;x++) for (int z=-32;z<32;z++) {
            var den=FrontierHunts.den(29,x,z);
            h.assertTrue(Math.floorDiv(den.x,5)==x && Math.floorDiv(den.z,10)==z,"One den per region");
            h.assertTrue(den.equals(FrontierHunts.den(29,x,z)),"Den moved");
            choices.add(Math.floorMod(den.x,5)+5*Math.floorMod(den.z,10));
        }
        h.assertTrue(choices.size()==50,"Bias in den distribution");
        var beast=h.spawn(ModEntities.ASH_HOUND.get(),5,3,4);
        var target=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,5);
        h.assertTrue(beast.doHurtTarget(target) && target.getHealth()<target.getMaxHealth(),"Hound bite");
        h.succeed();
    }

    @GameTest(template="arena",batch="frontier")
    public static void spawnGate(GameTestHelper h) {
        for (var key:java.util.List.of(Level.OVERWORLD,Level.NETHER,Level.END,ExileWorlds.MORABAND)) {
            var level=h.getLevel().getServer().getLevel(key);
            var at=new BlockPos(1,82,1);
            for (var reason:java.util.List.of(MobSpawnType.NATURAL,MobSpawnType.CHUNK_GENERATION,
                    MobSpawnType.PATROL,MobSpawnType.SPAWN_EGG,MobSpawnType.COMMAND,MobSpawnType.EVENT,MobSpawnType.SPAWNER)) {
                boolean allowed=key==Level.OVERWORLD || reason==MobSpawnType.SPAWN_EGG || reason==MobSpawnType.COMMAND
                        || reason==MobSpawnType.EVENT || reason==MobSpawnType.SPAWNER;
                h.assertTrue(ForgeEventFactory.checkSpawnPlacements(EntityType.COW,level,reason,at,level.random,true)==allowed,
                        "Placement "+key+" "+reason);
                var mob=EntityType.COW.create(level);
                ForgeEventFactory.onFinalizeSpawn(mob,level,level.getCurrentDifficultyAt(at),reason,null,null);
                h.assertTrue(mob.isSpawnCancelled()!=allowed,"Finalization "+key+" "+reason);
            }
        }
        h.succeed();
    }
}
