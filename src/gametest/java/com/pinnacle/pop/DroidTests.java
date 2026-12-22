package com.pinnacle.pop;

import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class DroidTests {
    @GameTest(template="arena")
    public static void wristCannon(GameTestHelper h) {
        var level=h.getLevel();
        var at=Vec3.atCenterOf(h.absolutePos(new BlockPos(3,0,3)).atY(200));
        var heavy=ModEntities.B2.get().create(level);
        var target=EntityType.IRON_GOLEM.create(level);
        heavy.moveTo(at);
        target.moveTo(at.add(0,0,10));
        heavy.finalizeSpawn(level,level.getCurrentDifficultyAt(heavy.blockPosition()),MobSpawnType.EVENT,null,null);
        level.addFreshEntity(heavy);
        level.addFreshEntity(target);
        var area=heavy.getBoundingBox().inflate(4);
        try {
            h.assertTrue(heavy.getMainHandItem().isEmpty() && heavy.getMaxHealth()==42,"Integral cannon and heavy chassis");
            var volley=heavy.goalSelector.getAvailableGoals().stream().map(g->g.getGoal())
                    .filter(g->g.getFlags().containsAll(List.of(Goal.Flag.MOVE,Goal.Flag.LOOK))).findFirst().orElseThrow();
            h.assertTrue(!volley.canUse(),"Idle weapon safety");
            heavy.setTarget(target);
            h.assertTrue(volley.canUse(),"Acquire golem");
            volley.start();
            // Drive the real AI goal in isolation. Remove each bolt before its next movement tick.
            var times=new ArrayList<Integer>();
            for (int t=1;t<=92;t++) {
                volley.tick();
                for (var bolt:level.getEntitiesOfClass(PlasmaBolt.class,area,b->b.isAlive() && b.getOwner()==heavy)) {
                    h.assertTrue(bolt.getX()<heavy.getX()-.55 && bolt.getZ()>heavy.getZ()+.8,"Right wrist origin");
                    times.add(t);
                    bolt.discard();
                }
            }
            h.assertTrue(times.equals(List.of(28,34,40,92)),"Wind-up, burst and cooling "+times);
            volley.stop();
            heavy.setTarget(null);
            h.assertTrue(!heavy.isAggressive() && !volley.canUse(),"Release target");
            heavy.setTarget(target);
            volley.start();
            for (int t=0;t<27;t++) volley.tick();
            h.assertTrue(level.getEntitiesOfClass(PlasmaBolt.class,area,b->b.isAlive() && b.getOwner()==heavy).isEmpty(),
                    "Reacquisition must repeat wind-up");
            volley.stop();
        } finally {
            level.getEntitiesOfClass(PlasmaBolt.class,area,b->b.getOwner()==heavy).forEach(PlasmaBolt::discard);
            heavy.discard();
            target.discard();
        }
        h.succeed();
    }
}
