package com.pinnacle.pop.entity;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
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
    @GameTest(template="arena",batch="force_duelists")
    public static void leadAndReverse(GameTestHelper h) {
        var lord = h.spawnWithNoFreeWill(ModEntities.SITH_LORD.get(), 2, 5, 4);
        var foe = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 8, 5, 4);
        var feet = new DuelFootwork();
        for (int i=0;i<=6;i++) {
            foe.setPos(lord.position().add(7,0,i*.12));
            feet.observe(foe);
        }
        var hit = new DuelistForce();
        var dodge = new DuelistForce();
        for (var cast : new DuelistForce[]{hit,dodge})
            h.assertTrue(cast.begin(lord,foe,lord.distanceToSqr(foe),feet),"Lightning starts");
        var start = foe.position();
        foe.setPos(start.add(0,0,-.6));
        for (int i=0;i<20;i++) dodge.tick(lord,foe);
        h.assertTrue(foe.getHealth()==foe.getMaxHealth(),"Reversing beats predicted strike");
        foe.setPos(start.add(0,0,2.4));
        for (int i=0;i<20;i++) hit.tick(lord,foe);
        h.assertTrue(foe.getHealth()<foe.getMaxHealth(),"Continuing straight runs into lightning");
        feet.observe(null);
        h.assertTrue(feet.aim(start,20).equals(start),"Cover clears movement history");
        h.succeed();
    }

    @GameTest(template="arena",batch="force_duelists")
    public static void roster(GameTestHelper h) {
        for (var type : ModEntities.duelists()) {
            var mob = type.create(h.getLevel());
            double damage = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).getBaseValue();
            float hp = mob.scout() ? 28 : mob.lord() ? 116 : mob.heavy() ? 62 : mob.master() ? 100 : 46;
            h.assertTrue(mob.getHealth()==hp && damage==(mob.scout()?1:mob.lord()?5:mob.master()?4:2),"Spawn attributes for "+type);
        }
        h.succeed();
    }

    private static void cast(GameTestHelper h, SaberDuelist mob, LivingEntity target, int range, boolean dodge) {
        target.moveTo(mob.position().add(range, 0, 0));
        var force = new DuelistForce();
        var feet = new DuelFootwork();
        h.assertTrue(force.begin(mob, target, mob.distanceToSqr(target), feet), "Cast failed to start");
        if (dodge) target.moveTo(target.position().add(0, 0, 2));
        for (int i = 0; i < 20 && force.casting(); ++i) force.tick(mob, target);
        h.assertTrue(!force.casting() && !force.begin(mob, target, mob.distanceToSqr(target), feet), "Missing recovery");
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

    @GameTest(template="arena",batch="force_duelists")
    public static void templeHurl(GameTestHelper h) {
        var master = h.spawnWithNoFreeWill(ModEntities.JEDI_MASTER.get(), 0, 3, 4);
        var foe = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 10, 3, 4);
        for (int x=0; x<=10; x++) for (int z=2; z<=6; z++)
            h.setBlock(new BlockPos(x,2,z), Blocks.STONE);
        var cast = new DuelistForce();
        h.assertTrue(cast.begin(master,foe,master.distanceToSqr(foe),new DuelFootwork()), "Cast started");
        for (int i=0;i<20;i++) cast.tick(master,foe);
        h.assertTrue(foe.getHealth() == foe.getMaxHealth(), "No instant lightning hit");
        h.runAfterDelay(12, () -> {
            h.assertTrue(foe.getHealth() == foe.getMaxHealth()-12, "Three flying stones hit, health " + foe.getHealth());
            h.assertBlockPresent(Blocks.STONE, new BlockPos(2,2,6));
            h.succeed();
        });
    }

    @GameTest(template="arena",batch="force_duelists")
    public static void sithHurlInterrupted(GameTestHelper h) {
        var lord = h.spawnWithNoFreeWill(ModEntities.SITH_LORD.get(), 0, 3, 4);
        var foe = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 10, 3, 4);
        for (int x=0; x<=10; x++) for (int z=2; z<=6; z++)
            h.setBlock(new BlockPos(x,2,z), Blocks.SANDSTONE);
        var cast = new DuelistForce();
        var feet = new DuelFootwork();
        h.assertTrue(cast.begin(lord,foe,lord.distanceToSqr(foe),feet), "Sith cast started");
        for (int i=0;i<12;i++) cast.tick(lord,foe);
        cast.cancel();
        h.assertFalse(cast.casting() || cast.begin(lord,foe,lord.distanceToSqr(foe),feet), "Interrupt retains cooldown");
        h.runAfterDelay(22, () -> {
            h.assertTrue(foe.getHealth() == foe.getMaxHealth(), "Interrupted rocks never hit");
            h.succeed();
        });
    }
}
