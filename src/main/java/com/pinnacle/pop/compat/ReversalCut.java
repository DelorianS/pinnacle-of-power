package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.BladeLock;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.util.Fx;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.BasicAttackAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

import java.util.List;

import static com.pinnacle.pop.compat.SaberStance.rotate;

/** A low passing step into a rising cut. Only the blade that was turned aside can be answered. */
final class ReversalCut extends BasicAttackAnimation {
    static AnimationAccessor<ReversalCut> clip;

    ReversalCut(AnimationAccessor<ReversalCut> id) {
        super(.075f, id, Armatures.BIPED, new ReturnPhase());
    }

    static boolean opponent(ServerPlayer p, LivingEntity foe) {
        // The incoming blade earned the opening. Sheathing it cannot dodge the answer.
        return p != foe && p.isAlive() && foe.isAlive() && p.distanceToSqr(foe) <= 18
                && (foe instanceof Mob || foe instanceof Player other && !other.isCreative())
                && !foe.isInvulnerable() && SaberItem.lit(p.getMainHandItem())
                && p.canAttack(foe) && SaberClash.hostile(p, foe) && p.hasLineOfSight(foe);
    }

    static boolean aligned(ServerPlayer p, LivingEntity foe) {
        Vec3 gap = foe.position().subtract(p.position());
        double along = gap.dot(Vec3.directionFromRotation(0, p.getYRot()));
        return along > 0 && Math.abs(gap.y) < 1.35 && gap.horizontalDistanceSqr() - along * along < 1.21;
    }

    static void evade(ServerPlayer p, LivingEntity foe) {
        effect(p, foe, 0, p.getBoundingBox().getCenter());
        Fx.soundVar(p.serverLevel(), p.getEyePosition(), ForceSounds.HISS.get(), .62f, 1.55f);
    }

    static void launch(ServerPlayer p, ServerPlayerPatch patch, LivingEntity foe) {
        patch.playAnimationSynchronized(clip, 0);
        if (SaberClash.locked(p)) return;
        Vec3 forward = Vec3.directionFromRotation(0, p.getYRot());
        // Brake for blade range. Commit to the player's heading, even if the opponent moves.
        double distance = Mth.clamp(foe.position().subtract(p.position()).dot(forward) - 1.55, 0, 2.1);
        if (distance > 0 && p.onGround() && !p.isInWaterOrBubble() && !p.onClimbable()
                && supported(p, forward, distance)) {
            p.setDeltaMovement(forward.scale(distance * .46).add(0, p.getDeltaMovement().y, 0));
            p.hurtMarked = true;
        }
        effect(p, foe, 1, p.getBoundingBox().getCenter());
        Fx.soundVar(p.serverLevel(), p.position(), Sabers.SURGE.get(), .72f, 1.42f);
    }

    private static boolean supported(ServerPlayer p, Vec3 forward, double distance) {
        var body = p.getBoundingBox().deflate(.04, 0, .04);
        if (!p.level().noCollision(p, body.expandTowards(forward.scale(distance)))) return false;
        for (double d = distance; d > 0; d -= .4) {
            var feet = body.move(forward.scale(d)).move(0, -.16, 0);
            if (!p.level().getBlockCollisions(p, feet).iterator().hasNext()) return false;
        }
        return true;
    }

    // Called from the final damage event. A dodge, guard or clash never produces a launch.
    static void hit(ServerPlayer p, LivingEntity foe) {
        Vec3 out = foe.position().subtract(p.position()).multiply(1, 0, 1).normalize();
        double weight = (foe instanceof Player ? .72 : 1) * (1 - foe.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        foe.push(out.x * .18 * weight, .43 * weight, out.z * .18 * weight);
        foe.hurtMarked = true;
        Vec3 at = foe.getBoundingBox().getCenter().subtract(out.scale(foe.getBbWidth() * .42));
        BladeLock.impact(p, BladeLock.REBOUND);
        effect(p, foe, 2, at);
        Fx.soundVar(p.serverLevel(), at, ForceSounds.SUNDER.get(), .87f, 1.18f);
    }

    private static int color(LivingEntity fighter) {
        var stack = fighter.getMainHandItem();
        return stack.getItem() instanceof SaberItem saber ? SaberStyle.read(stack).color(saber.design) : 0xFFFFFF;
    }

    private static void effect(ServerPlayer p, LivingEntity foe, int phase, Vec3 at) {
        Vec3 dir = Vec3.directionFromRotation(0, p.getYRot());
        Fx.send(p.serverLevel(), at, 56, FxKind.REVERSAL, phase, p.getId(), foe.getId(), color(p), color(foe),
                at.x, at.y, at.z, dir.x, dir.y, dir.z);
    }

    private static final class ReturnPhase extends Phase {
        ReturnPhase() {
            super(0, .14f, Meridian.Cut.REVERSAL.strike, Meridian.Cut.REVERSAL.contact, Meridian.Cut.REVERSAL.recovery, Float.MAX_VALUE,
                    InteractionHand.MAIN_HAND, Animations.TACHI_AUTO2.get().phases[0].colliders);
        }

        @Override public List<Entity> getCollidingEntities(LivingEntityPatch<?> patch, AttackAnimation animation,
                                                           float from, float to, float speed) {
            if (!(patch.getOriginal() instanceof ServerPlayer p)) return List.of();
            var foe = SaberFlow.reversalTarget(p);
            if (foe == null || !aligned(p, foe) || p.distanceToSqr(foe) > 2.65 * 2.65) return List.of();
            return super.getCollidingEntities(patch, animation, from, to, speed).contains(foe)
                    ? List.of(foe) : List.of();
        }
    }

    @Override public void begin(LivingEntityPatch<?> patch) {
        super.begin(patch);
        SaberClash.windup(patch.getOriginal());
    }

    @Override public void loadAnimation() {
        // Borrow the turning footwork, leaving translation entirely to the checked impulse.
        animationClip = Animations.TACHI_AUTO2.get().getAnimationClip();
    }

    @Override public float getPlaySpeed(LivingEntityPatch<?> patch, DynamicAnimation animation) {
        var track = patch.getAnimator().getPlayerFor(null);
        boolean follow = track.getAnimation().get() == this && track.getElapsedTime() > phases[0].contact;
        return (follow ? 1.6f : 1) * BladeLock.speed(patch.getOriginal());
    }

    static boolean staff(LivingEntityPatch<?> patch) {
        return patch.getOriginal().getMainHandItem().getItem() instanceof SaberItem saber
                && saber.design == Sabers.Design.VESPER;
    }

    @Override public void modifyPose(DynamicAnimation animation, Pose pose, LivingEntityPatch<?> patch,
                                     float time, float partial) {
        super.modifyPose(animation, pose, patch, time, partial);
        float load = Mth.sin(Mth.PI * Mth.clamp(time / .25f, 0, 1));
        float release = Mth.sin(Mth.PI * Mth.clamp((time - .24f) / .48f, 0, 1));
        rotate(pose, "Torso", .31f * load - .14f * release, -.23f * load, -.16f * load);
        rotate(pose, "Head", -.24f * load + .1f * release, .21f * load, .12f * load);
        boolean staff = staff(patch);
        Meridian.strike(patch, pose, staff ? Meridian.Cut.STAFF_RETURN : Meridian.Cut.REVERSAL, time, getTotalTime());
        if (staff || SaberItem.lit(patch.getOriginal().getOffhandItem())) {
            // Keep the second emitter outside the rising blade, then sweep it back into guard.
            var hand = new Vector3f(-.34f - .28f * load, -.17f - .21f * release, -.29f + .26f * load);
            var axis = new Quaternionf().rotateY(1.26f + .81f * load).rotateX(.91f - 1.24f * release);
            GripSolver.arm(patch.getArmature(), pose, -1, hand, axis, 1);
        }
    }
}
