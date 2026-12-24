package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.BladeGuard;
import com.pinnacle.pop.combat.BladeLock;
import com.pinnacle.pop.item.SaberItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.BasicAttackAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import java.util.List;

import static com.pinnacle.pop.compat.SaberStance.rotate;

/** Single-target finishers. A flourish never grants a hit outside the moving blade. */
final class FinishingCut extends BasicAttackAnimation {
    enum Style {
        LAST_LIGHT(.24f), CROSSCUT(.27f), FAULT_LINE(.39f), FINAL_ORBIT(.32f);
        final float windup;
        Style(float windup) { this.windup = windup; }
    }

    static AnimationAccessor<FinishingCut> single, paired, heavy, staff;

    static AnimationAccessor<FinishingCut> select(Player player) {
        var saber = (SaberItem) player.getMainHandItem().getItem();
        return switch (saber.design) {
            case SOLSTICE, DARKSABER -> SaberItem.lit(player.getOffhandItem()) ? paired : single;
            case CINDERWAKE -> heavy;
            case VESPER -> staff;
        };
    }

    final Style style;
    private final AnimationAccessor<? extends AttackAnimation> base;

    FinishingCut(AnimationAccessor<FinishingCut> id, AnimationAccessor<? extends AttackAnimation> base, Style style) {
        super(.09f, id, Armatures.BIPED, new MarkedPhase(base.get().phases[0]));
        this.base = base;
        this.style = style;
    }

    private static final class MarkedPhase extends Phase {
        MarkedPhase(Phase source) {
            super(0, source.antic, source.preDelay, source.contact, source.contact + .36f,
                    Float.MAX_VALUE, source.hand, source.colliders);
        }

        @Override public List<Entity> getCollidingEntities(LivingEntityPatch<?> patch, AttackAnimation clip,
                                                          float from, float to, float speed) {
            if (!(patch.getOriginal() instanceof ServerPlayer player)) return List.of();
            var mark = SaberFlow.markedTarget(player,clip);
            if (mark == null) return List.of();
            return super.getCollidingEntities(patch,clip,from,to,speed).contains(mark) ? List.of(mark) : List.of();
        }
    }

    @Override public void loadAnimation() { animationClip = base.get().getAnimationClip(); }

    @Override public void begin(LivingEntityPatch<?> patch) {
        super.begin(patch);
        if (patch.getOriginal() instanceof ServerPlayer player) {
            BladeGuard.drop(player);
            SaberFlow.interrupt(player);
            SaberClash.windup(player);
        }
    }

    @Override public float getPlaySpeed(LivingEntityPatch<?> patch, DynamicAnimation animation) {
        var track = patch.getAnimator().getPlayerFor(null);
        float t = track.getAnimation().get() == this && Float.isFinite(track.getElapsedTime())
                ? track.getElapsedTime() : 0;
        var phase = phases[0];
        float rate = phase.preDelay / style.windup;
        if (t >= phase.preDelay) rate = 1.45f;
        if (t >= phase.contact) rate = Math.max(1, (getTotalTime() - phase.contact) / .57f);
        return rate * BladeLock.speed(patch.getOriginal());
    }

    @Override public void modifyPose(DynamicAnimation animation, Pose pose, LivingEntityPatch<?> patch,
                                     float time, float partial) {
        super.modifyPose(animation,pose,patch,time,partial);
        var phase = phases[0];
        // Bring the wrists back onto the source trajectory at contact. Only the free
        // arm and counterweight continue moving while the main blade is live.
        float coil = Mth.sin(Mth.PI * Mth.clamp(time / phase.preDelay,0,1));
        float release = Mth.clamp((time-phase.contact) / Math.max(.01f,getTotalTime()-phase.contact),0,1);
        float follow = Mth.sin(Mth.PI * release);
        float turn = coil - follow;
        switch (style) {
            case LAST_LIGHT -> {
                rotate(pose,"Torso",-.12f*turn,.48f*turn,-.14f*coil);
                rotate(pose,"Head",.12f*turn,-.42f*turn,.14f*coil);
                rotate(pose,"Arm_L",.65f*follow,-.32f*coil,.92f*turn);
                rotate(pose,"Tool_R",-.36f*coil,.27f*turn,.72f*follow);
            }
            case CROSSCUT -> {
                rotate(pose,"Chest",.18f*coil,-.25f*turn,0);
                rotate(pose,"Arm_L",.8f*coil,-.55f*turn,.44f*turn);
                rotate(pose,"Arm_R",.56f*coil,.55f*turn,-.44f*turn);
                rotate(pose,"Tool_L",-.45f*turn,-.48f*follow,.89f*turn);
                rotate(pose,"Tool_R",-.45f*turn,.48f*follow,-.89f*turn);
            }
            case FAULT_LINE -> {
                rotate(pose,"Chest",-.44f*turn,0,.17f*turn);
                rotate(pose,"Head",.34f*turn,0,-.14f*turn);
                rotate(pose,"Thigh_R",.56f*follow,0,0);
                rotate(pose,"Leg_R",-.72f*follow,0,0);
                rotate(pose,"Tool_R",.35f*coil,0,0);
            }
            case FINAL_ORBIT -> {
                rotate(pose,"Torso",-.17f*coil,-.82f*turn,.16f*turn);
                rotate(pose,"Head",.14f*coil,.68f*turn,-.12f*turn);
                rotate(pose,"Tool_R",-.32f*turn,2*Mth.PI*release,.28f*turn);
                rotate(pose,"Arm_L",.65f*turn,.35f*coil,-.62f*follow);
            }
        }
    }
}
