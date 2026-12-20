package com.pinnacle.pop.entity;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class DuelistForceTests {
    private static void cast(GameTestHelper h, SaberDuelist mob, LivingEntity target, int range, boolean dodge) {
        target.moveTo(mob.position().add(range, 0, 0));
        var force = new DuelistForce();
        h.assertTrue(force.begin(mob, target, mob.distanceToSqr(target)), "Cast failed to start");
        if (dodge) target.moveTo(target.position().add(0, 0, 2));
        for (int i = 0; i < 20 && force.casting(); ++i) force.tick(mob, target);
        h.assertTrue(!force.casting() && !force.begin(mob, target, mob.distanceToSqr(target)), "Missing recovery");
    }

    @GameTest(template="arena",batch="force_duelists")
    public static void knightControlsSpacing(GameTestHelper h) {
        var knight = h.spawnWithNoFreeWill(ModEntities.JEDI_KNIGHT.get(), 2, 5, 4);
        var foe = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 6, 5, 4);
        cast(h, knight, foe, 4, false);
        h.assertTrue(foe.getDeltaMovement().x > 0, "Missing push");
        cast(h, knight, foe, 8, false);
        h.assertTrue(foe.getDeltaMovement().x < 0, "Missing pull");
        h.succeed();
    }

    @GameTest(template="arena",batch="force_duelists")
    public static void masterBindsAndMends(GameTestHelper h) {
        var master = h.spawnWithNoFreeWill(ModEntities.JEDI_MASTER.get(), 2, 5, 4);
        var foe = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 6, 5, 4);
        master.setHealth(20);
        cast(h, master, foe, 4, false);
        h.assertTrue(foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "No restraint");
        cast(h, master, foe, 8, true);
        h.assertTrue(master.getHealth() == 20 && foe.getHealth() == foe.getMaxHealth(), "Dodge failed");
        cast(h, master, foe, 8, false);
        h.assertTrue(master.getHealth() > 20 && foe.getHealth() < foe.getMaxHealth(), "Emerald lightning failed");
        h.succeed();
    }

    @GameTest(template="arena",batch="force_duelists")
    public static void lordLiftsAndShocks(GameTestHelper h) {
        var lord = h.spawnWithNoFreeWill(ModEntities.SITH_LORD.get(), 2, 5, 4);
        var foe = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 6, 5, 4);
        cast(h, lord, foe, 4, false);
        h.assertTrue(foe.getDeltaMovement().y > 0 && foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "No lift");
        var other = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 10, 5, 4);
        cast(h, lord, other, 8, false);
        h.assertTrue(other.getHealth() < other.getMaxHealth(), "No lightning damage");
        h.succeed();
    }
}
