package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.client.WallFlip;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.model.armature.types.ToolHolderArmature;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/** Follow Epic Fight's actual wrist rotation, including aerial and dual-wield animations. */
final class SaberSockets {
    static SaberTrails.Tips sample(LivingEntity player, InteractionHand hand, Design design, float extension, float partial) {
        float length = com.pinnacle.pop.item.SaberStyle.read(player.getItemInHand(hand)).fine()
                .scale(com.pinnacle.pop.item.SaberTuning.Dial.LENGTH);
        return sampleScaled(player, hand, design, extension * length, partial);
    }

    static SaberTrails.Tips sampleScaled(LivingEntity player, InteractionHand hand, Design design, float extension, float partial) {
        var transform = wrist(player, hand, partial);
        if (transform == null) return null;
        var tips = tips(player.getPosition(partial), transform, design, extension);
        if (hand == InteractionHand.MAIN_HAND && player.level() instanceof net.minecraft.client.multiplayer.ClientLevel level) {
            var contact = BladeSparks.catchFor(level,player.getMainHandItem());
            // A blade lock holds both weapons on one moving point for much longer than a catch.
            Vec3 held = contact == null ? ForceVisuals.lockContact(player, partial) : contact.point(level, partial);
            if (held != null) {
                // Carry the tip halo and trail with the same pivot and rotation used by the held item.
                Vec3 pivot = player.getPosition(partial).add(OpenMatrix4f.transform(transform,new Vec3(0,0,-.13)));
                Vec3 blade = tips.front().subtract(pivot);
                Vec3 target = held.subtract(pivot);
                if (target.lengthSqr() > .0025 && target.lengthSqr() < 9) {
                    var turn = new org.joml.Quaternionf().rotationTo(blade.toVector3f(),target.toVector3f());
                    turn = new org.joml.Quaternionf().slerp(turn, contact == null ? ForceVisuals.lockWeight(player, partial) : contact.weight(partial));
                    return new SaberTrails.Tips(turned(tips.front(), pivot, turn), turned(tips.rear(), pivot, turn),
                            turned(tips.root(), pivot, turn), turned(tips.heel(), pivot, turn));
                }
            }
        }
        if (player instanceof net.minecraft.world.entity.player.Player p)
            return new SaberTrails.Tips(WallFlip.tip(p,partial,tips.front()),WallFlip.tip(p,partial,tips.rear()),
                    WallFlip.tip(p,partial,tips.root()),WallFlip.tip(p,partial,tips.heel()));
        return tips;
    }

    private static Vec3 turned(Vec3 point, Vec3 pivot, org.joml.Quaternionf turn) {
        return point == null ? null : pivot.add(new Vec3(turn.transform(point.subtract(pivot).toVector3f())));
    }

    static Vec3 muzzle(LivingEntity player, float partial, Vec3 fallback, int handSide) {
        var hand = handSide < 0 ? InteractionHand.OFF_HAND
                : handSide > 0 ? InteractionHand.MAIN_HAND
                : (player.getMainHandItem().getItem() instanceof com.pinnacle.pop.item.BlasterItem
                ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        var stack = player.getItemInHand(hand);
        boolean pairedDual = hand == InteractionHand.OFF_HAND && stack.isEmpty()
                && player.getMainHandItem().getItem() instanceof com.pinnacle.pop.item.BlasterItem mainB && mainB.dual;
        com.pinnacle.pop.item.BlasterItem item = stack.getItem() instanceof com.pinnacle.pop.item.BlasterItem b
                ? b : (pairedDual ? (com.pinnacle.pop.item.BlasterItem) player.getMainHandItem().getItem() : null);
        if (item == null) return fallback;
        var transform = wrist(player, hand, partial);
        if (transform == null) return fallback;
        // Model display translation plus Epic Fight's -90 degree item correction.
        var tip = item == com.pinnacle.pop.registry.Arsenal.DL44_BLASTER.get() ? new Vec3(0,-.615,-.10)
                : (item == com.pinnacle.pop.registry.Arsenal.WESTAR34_BLASTER.get()
                || item == com.pinnacle.pop.registry.Arsenal.DUAL_WESTAR34.get()) ? new Vec3(0,-.665,-.12)
                : item == com.pinnacle.pop.registry.Arsenal.DLT19X_SNIPER.get() ? new Vec3(0,-1.18,-.16)
                : new Vec3(0,item.charged ? -.955 : -.855,-.17);
        return player.getPosition(partial).add(OpenMatrix4f.transform(transform, tip));
    }

    static OpenMatrix4f wrist(LivingEntity player, InteractionHand hand, float partial) {
        LivingEntityPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, LivingEntityPatch.class);
        if (patch == null || (patch instanceof PlayerPatch<?> pp && !pp.isEpicFightMode()) || !(patch.getArmature() instanceof ToolHolderArmature rig))
            return null;
        var joint = hand == InteractionHand.MAIN_HAND ? rig.rightToolJoint() : rig.leftToolJoint();
        if (joint == null) return null;
        var pose = patch.getClientAnimator().getPose(partial);
        return new OpenMatrix4f().rotateDeg(180, Vec3f.Y_AXIS).mulBack(patch.getModelMatrix(partial))
                .mulBack(patch.getArmature().getBoundTransformFor(pose, joint));
    }

    static SaberTrails.Tips tips(Vec3 origin, OpenMatrix4f transform, Design design, float extension) {
        double base = switch (design) {
            case SOLSTICE, DARKSABER -> .375;
            case CINDERWAKE -> .455;
            case VESPER -> .575;
        };
        double length = base + extension * switch (design) {
            case SOLSTICE, DARKSABER -> 1.30;
            case CINDERWAKE -> 1.52;
            case VESPER -> 1.13;
        };
        Vec3 front = origin.add(OpenMatrix4f.transform(transform, new Vec3(0, 0, -length)));
        Vec3 rear = design == Design.VESPER
                ? origin.add(OpenMatrix4f.transform(transform, new Vec3(0, 0, length - .26))) : null;
        Vec3 root = origin.add(OpenMatrix4f.transform(transform, new Vec3(0, 0, -base)));
        Vec3 heel = rear == null ? null : origin.add(OpenMatrix4f.transform(transform, new Vec3(0, 0, base - .26)));
        return new SaberTrails.Tips(front, rear, root, heel);
    }

    private SaberSockets() {}
}
