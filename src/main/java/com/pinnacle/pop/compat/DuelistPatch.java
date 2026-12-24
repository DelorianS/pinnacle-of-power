package com.pinnacle.pop.compat;

import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import yesman.epicfight.api.animation.Animator;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.forgeevent.EntityPatchRegistryEvent;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.Factions;
import yesman.epicfight.world.capabilities.entitypatch.HumanoidMobPatch;

import java.util.List;

import static yesman.epicfight.world.entity.ai.attribute.EpicFightAttributes.*;

public final class DuelistPatch extends HumanoidMobPatch<SaberDuelist> {
    public DuelistPatch() { super(Factions.ILLAGER); }

    static void register(EntityPatchRegistryEvent event) {
        for (var type : ModEntities.duelists()) {
            Armatures.registerEntityTypeArmature(type, Armatures.BIPED);
            event.getTypeEntry().put(type, entity -> DuelistPatch::new);
        }
    }

    static void attributes(EntityAttributeModificationEvent event) {
        for (var type : ModEntities.duelists()) {
            for (var stat : List.of(WEIGHT, ARMOR_NEGATION, IMPACT, MAX_STRIKES, STUN_ARMOR,
                    OFFHAND_ATTACK_SPEED, OFFHAND_MAX_STRIKES, OFFHAND_ARMOR_NEGATION, OFFHAND_IMPACT)) {
                if (!event.has(type, stat.get())) event.add(type, stat.get());
            }
        }
    }

    // The duel goal owns spacing and timing. Avoid a second Epic Fight melee goal.
    @Override protected void initAI() {}

    @Override public void initAnimator(Animator animator) {
        super.initAnimator(animator);
        commonAggresiveMobAnimatorInit(animator);
        if (original.scout()) {
            animator.addLivingAnimation(LivingMotions.IDLE, Animations.BIPED_HOLD_CROSSBOW);
            animator.addLivingAnimation(LivingMotions.CHASE, Animations.BIPED_HOLD_CROSSBOW);
            return;
        }
        animator.addLivingAnimation(LivingMotions.DEATH, DefeatPose.clip);
        if (original.heavy()) {
            animator.addLivingAnimation(LivingMotions.IDLE, SaberCombat.dominion);
            animator.addLivingAnimation(LivingMotions.CHASE, Animations.BIPED_RUN_GREATSWORD);
        } else if (original.paired()) {
            animator.addLivingAnimation(LivingMotions.IDLE, SaberCombat.halo);
            animator.addLivingAnimation(LivingMotions.CHASE, Animations.BIPED_RUN_DUAL);
        } else {
            animator.addLivingAnimation(LivingMotions.IDLE, original.master() ? SaberCombat.meridian : SaberCombat.water);
        }
    }

    @Override public void updateMotion(boolean considerInaction) { commonAggressiveMobUpdateMotion(considerInaction); }

    public static boolean busy(SaberDuelist mob) {
        if (SaberClash.locked(mob)) return true;
        var patch = EpicFightCapabilities.getEntityPatch(mob, DuelistPatch.class);
        return patch != null && (patch.getEntityState().inaction() || patch.getEntityState().hurt());
    }

    public static void guard(SaberDuelist mob) {
        var patch = EpicFightCapabilities.getEntityPatch(mob, DuelistPatch.class);
        if (patch != null) patch.playAnimationSynchronized(
                mob.paired() ? Animations.SWORD_DUAL_GUARD_HIT : Animations.LONGSWORD_GUARD_ACTIVE_HIT1, 0);
    }

    /** Off the ground with the knees drawn up. */
    public static void spring(SaberDuelist mob) {
        var patch = EpicFightCapabilities.getEntityPatch(mob, DuelistPatch.class);
        if (patch != null) patch.playAnimationSynchronized(SaberCombat.vault, 0);
    }

    /** The overhead cut that comes down with the body behind it. */
    public static void plunge(SaberDuelist mob) {
        var patch = EpicFightCapabilities.getEntityPatch(mob, DuelistPatch.class);
        if (patch == null || !(mob.getMainHandItem().getItem() instanceof com.pinnacle.pop.item.SaberItem saber)) return;
        patch.playAnimationSynchronized(saber.design == com.pinnacle.pop.registry.Sabers.Design.VESPER ? SaberCombat.eclipse
                : mob.paired() ? SaberCombat.crush : mob.heavy() ? SaberCombat.rupture : SaberCombat.zenith, 0);
    }

    public static void stumble(SaberDuelist mob) {
        var patch = EpicFightCapabilities.getEntityPatch(mob, DuelistPatch.class);
        if (patch != null) patch.playAnimationSynchronized(mob.paired() ? ClashRebound.paired : ClashRebound.single, 0);
    }

    public static void strike(SaberDuelist mob, int step) {
        strike(mob, step, false);
    }

    public static void strike(SaberDuelist mob, int step, boolean feint) {
        var patch = EpicFightCapabilities.getEntityPatch(mob, DuelistPatch.class);
        if (patch == null) return;
        var held = mob.getMainHandItem().getItem();
        if (held instanceof com.pinnacle.pop.item.SaberItem saber) {
            if (saber.design == com.pinnacle.pop.registry.Sabers.Design.VESPER) {
                patch.playAnimationSynchronized(switch (step) {
                    case 0 -> SaberCombat.lance;
                    case 1 -> SaberCombat.sweep;
                    default -> SaberCombat.eclipse;
                }, 0);
                return;
            }
            if (saber.design == com.pinnacle.pop.registry.Sabers.Design.SOLSTICE && mob.getOffhandItem().isEmpty()) {
                patch.playAnimationSynchronized(switch (step) {
                    case 0 -> SaberCombat.sunrise;
                    case 1 -> SaberCombat.sunset;
                    default -> SaberCombat.zenith;
                }, 0);
                return;
            }
        }
        var clip = switch (step) {
            case 0 -> feint ? (mob.heavy() ? SaberCombat.tower : SaberCombat.cross)
                    : (mob.heavy() ? SaberCombat.hammer : SaberCombat.flick);
            case 1 -> mob.heavy() ? SaberCombat.scythe : SaberCombat.wheel;
            default -> mob.heavy() ? SaberCombat.rupture : SaberCombat.needle;
        };
        patch.playAnimationSynchronized(clip, 0);
    }

    /** Against another blade the strings change from pass to pass. Everyone else sees the usual three cuts. */
    public static void duel(SaberDuelist mob, int step) {
        var patch = EpicFightCapabilities.getEntityPatch(mob, DuelistPatch.class);
        if (patch == null || !(mob.getMainHandItem().getItem() instanceof com.pinnacle.pop.item.SaberItem saber)) {
            strike(mob, step);
            return;
        }
        var string = switch (saber.design) {
            case VESPER -> List.of(List.of(SaberCombat.lance, SaberCombat.orbitCut),
                    List.of(SaberCombat.sweep, SaberCombat.returnCut), List.of(SaberCombat.eclipse, SaberCombat.flourish));
            case CINDERWAKE -> List.of(List.of(SaberCombat.hammer, SaberCombat.breaker, SaberCombat.tower),
                    List.of(SaberCombat.scythe, SaberCombat.backhand), List.of(SaberCombat.rupture, SaberCombat.hew, SaberCombat.pirouette));
            case SOLSTICE -> mob.getOffhandItem().isEmpty()
                    ? List.of(List.of(SaberCombat.sunrise, SaberCombat.draw, SaberCombat.slope),
                            List.of(SaberCombat.sunset, SaberCombat.reverse, SaberCombat.ascent),
                            List.of(SaberCombat.zenith, SaberCombat.arc, SaberCombat.pirouette))
                    : List.of(List.of(SaberCombat.flick, SaberCombat.cleave),
                            List.of(SaberCombat.wheel, SaberCombat.rake), List.of(SaberCombat.needle, SaberCombat.rising, SaberCombat.crush));
        };
        var cuts = string.get(Math.min(step, 2));
        patch.playAnimationSynchronized(cuts.get(mob.getRandom().nextInt(cuts.size())), 0);
    }
}
