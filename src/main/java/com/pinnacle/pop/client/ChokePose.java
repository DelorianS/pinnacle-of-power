package com.pinnacle.pop.client;

import com.pinnacle.pop.client.fx.ForceVisuals;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * Animates armed vanilla humanoid and illager creatures to clutch their throat, tilt their head back
 * gasping, and kick their legs helplessly while suspended by Force Choke.
 */
public final class ChokePose {
    private ChokePose() {}

    public static void applyHumanoid(LivingEntity entity, float ageInTicks,
                                     ModelPart head, ModelPart hat,
                                     ModelPart rightArm, ModelPart leftArm,
                                     ModelPart rightLeg, ModelPart leftLeg) {
        if (entity == null || !entity.isAlive() || !ForceVisuals.isChoked(entity.getId())) return;

        float tremorR = Mth.sin(ageInTicks * 1.45f) * 0.085f;
        float tremorL = Mth.cos(ageInTicks * 1.62f) * 0.085f;
        float gasp = Mth.sin(ageInTicks * 0.55f);
        float kick = Mth.sin(ageInTicks * 0.92f) * 0.38f;

        // Both arms reach up and inward to clutch the front of the throat (ModelPart applies Z * Y * X).
        if (rightArm != null) {
            rightArm.xRot = -2.06f + tremorR;
            rightArm.yRot = -0.58f + tremorL * 0.45f;
            rightArm.zRot = 0.22f + tremorR * 0.35f;
        }
        if (leftArm != null) {
            leftArm.xRot = -2.06f - tremorL;
            leftArm.yRot = 0.58f - tremorR * 0.45f;
            leftArm.zRot = -0.22f - tremorL * 0.35f;
        }

        // Head tilts back slightly while straining side-to-side for air.
        if (head != null) {
            head.xRot = -0.32f + gasp * 0.09f;
            head.yRot = Mth.sin(ageInTicks * 0.38f) * 0.16f;
            head.zRot = Mth.cos(ageInTicks * 0.44f) * 0.13f;
            if (hat != null) hat.copyFrom(head);
        }

        // Legs dangle and kick helplessly in mid-air.
        if (rightLeg != null) {
            rightLeg.xRot = 0.26f + kick;
            rightLeg.yRot = 0f;
            rightLeg.zRot = 0.11f;
        }
        if (leftLeg != null) {
            leftLeg.xRot = 0.26f - kick;
            leftLeg.yRot = 0f;
            leftLeg.zRot = -0.11f;
        }
    }

    public static void applyIllager(LivingEntity entity, float ageInTicks, ModelPart root) {
        if (entity == null || !entity.isAlive() || root == null || !ForceVisuals.isChoked(entity.getId())) return;
        ModelPart head = root.hasChild("head") ? root.getChild("head") : null;
        ModelPart hat = head != null && head.hasChild("hat") ? head.getChild("hat") : null;
        ModelPart arms = root.hasChild("arms") ? root.getChild("arms") : null;
        ModelPart rightArm = root.hasChild("right_arm") ? root.getChild("right_arm") : null;
        ModelPart leftArm = root.hasChild("left_arm") ? root.getChild("left_arm") : null;
        ModelPart rightLeg = root.hasChild("right_leg") ? root.getChild("right_leg") : null;
        ModelPart leftLeg = root.hasChild("left_leg") ? root.getChild("left_leg") : null;

        if (arms != null) arms.visible = false;
        if (rightArm != null) rightArm.visible = true;
        if (leftArm != null) leftArm.visible = true;

        applyHumanoid(entity, ageInTicks, head, hat, rightArm, leftArm, rightLeg, leftLeg);
    }
}
