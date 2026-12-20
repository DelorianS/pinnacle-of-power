package com.pinnacle.pop.planet;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class TuskenTests {
    private static void floor(GameTestHelper h) {
        for (int x=1; x<=9; x++) for (int z=1; z<=9; z++)
            h.setBlock(new BlockPos(x,2,z), Blocks.SANDSTONE);
    }

    @GameTest(template="arena", batch="tusken")
    public static void staffTiming(GameTestHelper h) {
        floor(h);
        var raider = h.spawn(ModEntities.TUSKEN.get(),5,3,4);
        var target = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,6);
        raider.setTarget(target);
        h.runAfterDelay(6, () -> h.assertTrue(target.getHealth()==target.getMaxHealth(), "Hit before downswing"));
        h.runAfterDelay(17, () -> {
            h.assertTrue(target.getHealth()<target.getMaxHealth(), "Staff failed to connect");
            h.succeed();
        });
    }

    @GameTest(template="arena", batch="tusken")
    public static void sidestep(GameTestHelper h) {
        floor(h);
        var raider = h.spawn(ModEntities.TUSKEN.get(),5,3,4);
        var target = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,6);
        raider.setTarget(target);
        h.runAfterDelay(6, () -> target.setPos(raider.position().add(2,0,0)));
        h.runAfterDelay(17, () -> {
            h.assertTrue(target.getHealth()==target.getMaxHealth(), "Staff tracked a sidestep");
            h.succeed();
        });
    }

    @GameTest(template="arena", batch="tusken")
    public static void alarmAndHome(GameTestHelper h) {
        floor(h);
        var raider = h.spawn(ModEntities.TUSKEN.get(),5,3,2);
        var ally = h.spawn(ModEntities.TUSKEN.get(),3,3,2);
        var target = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,8);
        var home = raider.blockPosition();
        raider.guard(home);
        var saved = raider.saveWithoutId(new CompoundTag());
        var restored = ModEntities.TUSKEN.get().create(h.getLevel());
        restored.load(saved);
        h.assertTrue(restored.getRestrictCenter().equals(home) && restored.hasRestriction(), "Lost camp on reload");
        raider.setTarget(target);
        h.runAfterDelay(8, () -> {
            h.assertTrue(ally.getTarget()==target, "Rally did not alert camp");
            h.succeed();
        });
    }
}
