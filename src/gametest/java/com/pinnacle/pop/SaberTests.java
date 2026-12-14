package com.pinnacle.pop;

import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.gameasset.EpicFightSkills;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.capabilities.item.CapabilityItem;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class SaberTests {
    @GameTest(template = "arena")
    public static void saberLoadouts(GameTestHelper h) {
        check(h, Design.SOLSTICE, false, 3, EpicFightSkills.RUSHING_TEMPO);
        check(h, Design.SOLSTICE, true, 3, EpicFightSkills.DANCING_EDGE);
        check(h, Design.CINDERWAKE, false, 3, EpicFightSkills.STEEL_WHIRLWIND);
        check(h, Design.VESPER, false, 4, EpicFightSkills.GRASPING_SPIRE);
        h.succeed();
    }

    private static void check(GameTestHelper h, Design design, boolean paired, int attacks, Skill skill) {
        var stack = new ItemStack(design.item.get());
        var weapon = EpicFightCapabilities.getItemStackCapability(stack);
        // Exercise the loaded data pack and style selection with and without an offhand sword.
        var patch = new ServerPlayerPatch() {
            @Override public CapabilityItem getHoldingItemCapability(InteractionHand hand) {
                return hand == InteractionHand.MAIN_HAND || paired ? weapon : CapabilityItem.EMPTY;
            }
        };
        var recipe = h.getLevel().getRecipeManager().byKey(design.item.getId());
        h.assertTrue(recipe.isPresent() && recipe.get().getResultItem(h.getLevel().registryAccess()).is(stack.getItem()),
                design.id + " crafting output");
        h.assertTrue(weapon.getHitSound() == Sabers.CLASH.get(), design.id + " saber preset");
        h.assertTrue(weapon.getInnateSkill(patch, stack) == skill, design.id + " innate skill");
        h.assertTrue(weapon.getAutoAttackMotion(patch).size() == attacks + 2, design.id + " chain plus dash and aerial");
        var motions = weapon.getLivingMotionModifier(patch, InteractionHand.MAIN_HAND);
        h.assertTrue(motions.containsKey(LivingMotions.IDLE) && motions.containsKey(LivingMotions.BLOCK),
                design.id + " stance and guard");
    }
}
