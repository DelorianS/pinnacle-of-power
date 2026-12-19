package com.pinnacle.pop.compat;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.Sabers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class DuelistTests {
    private static SaberDuelist fighter(GameTestHelper h, EntityType<SaberDuelist> type) {
        for (int x = 2; x <= 8; x++) for (int z = 2; z <= 8; z++)
            h.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
        var fighter = h.spawn(type, 5, 3, 4);
        fighter.setYRot(0);
        return fighter;
    }

    private static SaberDuelist duel(GameTestHelper h, EntityType<SaberDuelist> type) {
        var fighter = fighter(h, type);
        var opponent = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 6);
        opponent.setPos(fighter.position().add(0, 0, 1.85));
        opponent.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Sabers.Design.SOLSTICE.item.get()));
        fighter.setTarget(opponent);
        return fighter;
    }

    private static boolean playing(SaberDuelist fighter, StaticAnimation clip) {
        var patch = EpicFightCapabilities.getEntityPatch(fighter, DuelistPatch.class);
        return patch.getAnimator().getPlayerFor(null).getAnimation().get() == clip;
    }

    @GameTest(template = "arena", batch = "duelist_tactics", timeoutTicks = 75)
    public static void ashDelaysAfterParry(GameTestHelper h) {
        var ash = duel(h, ModEntities.ASH.get());
        var opponent = ash.getTarget();
        ash.parried();
        h.runAfterDelay(33, () -> h.assertTrue(opponent.getHealth() == opponent.getMaxHealth()
                && !DuelistPatch.busy(ash), "No attack on the first beat after a parry"));
        h.succeedWhen(() -> h.assertTrue(playing(ash, SaberCombat.tower.get()), "Second beat releases the overhead"));
    }

    @GameTest(template = "arena", batch = "duelist_tactics", timeoutTicks = 60)
    public static void ashMissesSidestep(GameTestHelper h) {
        var ash = duel(h, ModEntities.ASH.get());
        var opponent = ash.getTarget();
        ash.pressGuard(opponent, 2);
        // Step across the line in the final six ticks, still well inside attack range.
        h.runAfterDelay(27, () -> opponent.setPos(opponent.position().add(1.4, 0, 0)));
        h.succeedWhen(() -> {
            h.assertTrue(playing(ash, ClashRebound.single.get()), "Committed overhead misses and leaves Ash open");
            h.assertTrue(opponent.getHealth() == opponent.getMaxHealth(), "No damage on the missed swing");
        });
    }

    @GameTest(template = "arena", batch = "duelist_tactics", timeoutTicks = 60)
    public static void tideFindsOpenSide(GameTestHelper h) {
        var tide = duel(h, ModEntities.TIDE.get());
        double start = tide.getX();
        h.setBlock(new BlockPos(4, 3, 4), Blocks.STONE);
        tide.pressGuard(tide.getTarget(), 2);
        h.succeedWhen(() -> {
            h.assertTrue(playing(tide, SaberCombat.cross.get()), "Repeated blocks draw a crossed cut");
            h.assertTrue(tide.getX() > start + .5, "Side step takes the clear lane");
        });
    }

    private static void pressure(GameTestHelper h, boolean parry) {
        var tide = fighter(h, ModEntities.TIDE.get());
        var attacker = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "TideTest"));
        attacker.setPos(tide.position().add(0, 0, 1.85));
        attacker.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Sabers.Design.SOLSTICE.item.get()));
        tide.setTarget(attacker);
        var source = h.getLevel().damageSources().playerAttack(attacker);
        h.assertTrue(tide.hurt(source, 1), "First cut lands");
        h.runAfterDelay(11, () -> {
            h.assertTrue(tide.hurt(source, 1), "Second cut lands");
            if (parry) tide.parried();
        });
        h.runAfterDelay(24, () -> {
            h.assertTrue(tide.invulnerableTime <= 10, "Outside vanilla hit immunity");
            if (!parry) h.assertFalse(tide.hurt(source, 1), "Blue guard catches the third cut");
            h.assertTrue(tide.hurt(source, 1), parry ? "A parry keeps Tide open" : "Guard catches only one cut");
            h.succeed();
        });
    }

    @GameTest(template = "arena", batch = "duelist_tactics")
    public static void tideRecognizesPressure(GameTestHelper h) { pressure(h, false); }

    @GameTest(template = "arena", batch = "duelist_tactics")
    public static void parryCancelsTideGuard(GameTestHelper h) { pressure(h, true); }
}
