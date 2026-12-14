package com.pinnacle.pop;

import com.pinnacle.pop.item.SaberStyle;
import net.minecraft.nbt.CompoundTag;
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
    public static void saberCustomization(GameTestHelper h) {
        var left = new ItemStack(Design.SOLSTICE.item.get());
        left.setDamageValue(71);
        var right = left.copy();
        for (int c = 0; c < SaberStyle.CRYSTALS; c++)
            for (int f = 0; f < SaberStyle.FINISHES; f++)
                for (int e = 0; e < SaberStyle.ENERGIES; e++)
                    for (int g = 0; g < SaberStyle.GRIPS; g++) {
                        var style = new SaberStyle(c, f, e, g);
                        style.apply(left);
                        h.assertTrue(SaberStyle.read(left).equals(style), "Style round trip");
                    }
        var restored = ItemStack.of(left.save(new CompoundTag()));
        h.assertTrue(SaberStyle.read(restored).equals(SaberStyle.read(left)), "Style survives saving");
        h.assertTrue(SaberStyle.read(right).equals(SaberStyle.DEFAULT), "Independent hands");
        SaberStyle.DEFAULT.apply(restored);
        h.assertTrue(ItemStack.isSameItemSameTags(restored, right), "Reset preserves durability and other tags");
        for (int bad : new int[]{-1, 9, 0x40, 0x400, 0x4000, 0xffff})
            h.assertFalse(SaberStyle.valid(bad), "Invalid style rejected");
        h.succeed();
    }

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
