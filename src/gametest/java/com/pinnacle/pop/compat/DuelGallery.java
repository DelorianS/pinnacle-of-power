package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.BladeForm;
import com.pinnacle.pop.combat.Flourish;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.registry.Sabers;
import net.minecraft.world.InteractionHand;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Every duel motion in turn on two fighters without AI, for {@code DuelPreview} view 4. */
public final class DuelGallery {
    public static final int COUNT = 20;

    private static void cut(SaberDuelist mob, AnimationAccessor<FormStrike> clip) {
        EpicFightCapabilities.getEntityPatch(mob, DuelistPatch.class).playAnimationSynchronized(clip, 0);
    }

    private static final Flourish[] STYLES = {Flourish.SALUTE, Flourish.MENACE, Flourish.TWIRL, Flourish.WARD, Flourish.CLOSE};

    /** Both fighters show the same motion, one turned toward the camera and one in profile. */
    public static void play(int i, SaberDuelist front, SaberDuelist side) {
        if (i == 16) {
            front.setItemInHand(InteractionHand.MAIN_HAND, Sabers.Design.VESPER.item.get().getDefaultInstance());
            side.setItemInHand(InteractionHand.MAIN_HAND, Sabers.Design.SOLSTICE.item.get().getDefaultInstance());
            side.setItemInHand(InteractionHand.OFF_HAND, Sabers.Design.SOLSTICE.item.get().getDefaultInstance());
        }
        for (var mob : new SaberDuelist[]{front, side}) {
            if (i < 6) SaberClash.act(mob, SaberClash.Act.CATCH, i + 1);
            else if (i == 6) SaberClash.act(mob, SaberClash.Act.SPIN, 0);
            else if (i == 7) SaberClash.act(mob, SaberClash.Act.PARRY, 0);
            else if (i == 8) SaberClash.act(mob, SaberClash.Act.STAGGER, BladeForm.HIGH.code());
            else if (i == 9) SaberClash.act(mob, SaberClash.Act.STAGGER, 0);
            else if (i == 10) cut(mob, SaberCombat.pirouette);
            else if (i == 11) cut(mob, SaberCombat.riposte);
            else if (i < 17 && i != 16) STYLES[i - 12].play(mob);
            else if (i == 17) (mob == front ? Flourish.WHEEL : Flourish.SALUTE).play(mob);
            else if (i == 18) SaberClash.act(mob, SaberClash.Act.CATCH, BladeForm.HANG.code());
            else if (i == 19) (mob == front ? Flourish.CLOSE : Flourish.TWIRL).play(mob);
        }
    }

    private DuelGallery() {}
}
