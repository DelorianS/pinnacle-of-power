package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.util.Mth;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;

/**
 * Skeletal droid frame: elongated head on a thin neck, narrow chest pack, rod limbs with joint blocks.
 * Keeps HumanoidModel part names so held items and vanilla limb swing work unchanged.
 */
public final class DroidModel<T extends PathfinderMob> extends HumanoidModel<T> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "b1_battle_droid"), "main");

    public DroidModel(ModelPart root) { super(root); }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(46, 0).addBox(-.5f, -4, -.5f, 1, 4, 1)              // neck
                .texOffs(0, 12).addBox(-1.5f, -7, -1.5f, 3, 3, 4)            // cranium
                .texOffs(16, 12).addBox(-1, -6.6f, -6.5f, 2, 2, 5),          // long snout
                PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5f, .5f, -1.5f, 7, 6, 4)            // chest pack
                .texOffs(26, 20).addBox(-5, 0, -1, 10, 1, 2)                 // shoulder bar
                .texOffs(24, 0).addBox(-.5f, 6.5f, -.5f, 1, 5, 1)            // spine rod
                .texOffs(30, 0).addBox(-2.5f, 10.5f, -1, 5, 2, 2),           // pelvis
                PartPose.ZERO);
        CubeListBuilder arm = CubeListBuilder.create()
                .texOffs(32, 12).addBox(-1.5f, -1.5f, -1.5f, 3, 3, 3)        // shoulder joint
                .texOffs(46, 12).addBox(-.5f, 1.5f, -.5f, 1, 8, 1)           // arm rod
                .texOffs(52, 0).addBox(-1, 9.5f, -1, 2, 2, 2);               // hand
        root.addOrReplaceChild("right_arm", arm, PartPose.offset(-5.5f, 1, 0));
        root.addOrReplaceChild("left_arm", arm, PartPose.offset(5.5f, 1, 0));
        CubeListBuilder leg = CubeListBuilder.create()
                .texOffs(52, 6).addBox(-1, 0, -1, 2, 2, 2)                   // hip
                .texOffs(52, 12).addBox(-.5f, 2, -.5f, 1, 4, 1)              // thigh rod
                .texOffs(56, 12).addBox(-1, 6, -1, 2, 2, 2)                  // knee
                .texOffs(0, 20).addBox(-1, 8, -1, 2, 3, 2)                   // shin
                .texOffs(10, 20).addBox(-1.5f, 11, -2.5f, 3, 1, 4);          // foot
        root.addOrReplaceChild("right_leg", leg, PartPose.offset(-1.9f, 12, 0));
        root.addOrReplaceChild("left_leg", leg, PartPose.offset(1.9f, 12, 0));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override public void setupAnim(T droid, float swing, float swingAmount, float age, float yaw, float pitch) {
        super.setupAnim(droid, swing, swingAmount, age, yaw, pitch);
        if (droid.isAggressive()) {
            // Two-handed rifle hold, aimed down the head's line of sight.
            AnimationUtils.animateCrossbowHold(rightArm, leftArm, head, true);
        } else {
            rightArm.xRot = rightArm.xRot * .6f - .35f;
            leftArm.xRot = leftArm.xRot * .6f - .35f;
            rightArm.yRot = -.25f;
            leftArm.yRot = .55f;
        }
        // Let the gun kick before the long neck settles. The item follows its hand.
        float phase = Mth.clamp(droid.attackAnim, 0, 1);
        float kick = droid.isAggressive() ? Mth.sin(Mth.PI * phase) * (1 - phase) : 0;
        float scan = droid.isAggressive() ? 0 : Mth.sin(age * .085f + droid.getId()) * .16f;
        head.yRot += scan;
        head.xRot -= .12f * kick;
        rightArm.xRot -= .25f * kick;
        leftArm.xRot -= .22f * kick;
        body.yRot += .09f * kick;
        // Stiff gait and a slight forward hunch.
        body.xRot = .06f - .10f * kick;
        head.z = -.4f;
        ChokePose.applyHumanoid(droid, age, head, hat, rightArm, leftArm, rightLeg, leftLeg);
    }
}
