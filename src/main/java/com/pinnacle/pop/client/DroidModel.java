package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.util.Mth;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.HumanoidArm;
import java.util.WeakHashMap;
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

    private static final class Drive {
        float age, raise, turn;
    }
    private final WeakHashMap<T,Drive> drives=new WeakHashMap<>();
    private final ModelPart rightElbow,leftElbow;

    public DroidModel(ModelPart root) {
        super(root);
        rightElbow=rightArm.getChild("elbow");
        leftElbow=leftArm.getChild("elbow");
    }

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
        for (int side : new int[]{-1,1}) {
            String name=side<0 ? "right" : "left";
            var arm=root.addOrReplaceChild(name+"_arm",CubeListBuilder.create()
                    .texOffs(32,12).addBox(-1.5f,-1.5f,-1.5f,3,3,3)
                    .texOffs(46,12).addBox(-.5f,1,-.5f,1,4,1),PartPose.offset(5.5f*side,1,0));
            arm.addOrReplaceChild("elbow",CubeListBuilder.create()
                    .texOffs(56,12).addBox(-1,-1,-1,2,2,2)
                    .texOffs(46,12).addBox(-.5f,.5f,-.5f,1,5,1)
                    .texOffs(52,0).addBox(-1,4.5f,-1,2,2,2),PartPose.offset(0,5,0));
            var thigh=root.addOrReplaceChild(name+"_leg",CubeListBuilder.create()
                    .texOffs(52,6).addBox(-1,0,-1,2,2,2)
                    .texOffs(52,12).addBox(-.5f,2,-.5f,1,4,1),PartPose.offset(1.9f*side,12,0));
            var shin=thigh.addOrReplaceChild("knee",CubeListBuilder.create()
                    .texOffs(56,12).addBox(-1,-1,-1,2,2,2)
                    .texOffs(0,20).addBox(-1,1,-1,2,4,2),PartPose.offset(0,6,0));
            shin.addOrReplaceChild("foot",CubeListBuilder.create()
                    .texOffs(10,20).addBox(-1.5f,0,-2.5f,3,1,4),PartPose.offset(0,5,0));
        }
        return LayerDefinition.create(mesh,64,32);
    }

    @Override public void translateToHand(HumanoidArm side,PoseStack pose) {
        super.translateToHand(side,pose);
        (side==HumanoidArm.RIGHT ? rightElbow : leftElbow).translateAndRotate(pose);
        // The vanilla item layer already adds ten pixels from shoulder to palm.
        pose.translate(0,-5/16d,0);
    }

    private static void step(ModelPart thigh,float drop,float reach,float lift,float sway) {
        var shin=thigh.getChild("knee");
        var foot=shin.getChild("foot");
        float height=11-drop-2*lift;
        float bend=(float)Math.acos(Mth.clamp((height*height+reach*reach-61)/60,-1,1));
        thigh.y=12+drop;
        thigh.xRot=(float)(Math.atan2(reach,height)-Math.atan2(5*Math.sin(bend),6+5*Math.cos(bend)));
        thigh.zRot=sway/11;
        shin.xRot=bend;
        foot.xRot=-thigh.xRot-bend+.24f*lift;
        foot.zRot=-thigh.zRot;
    }

    @Override public void setupAnim(T droid,float swing,float amount,float age,float yaw,float pitch) {
        super.setupAnim(droid,swing,amount,age,yaw,pitch);
        Drive drive=drives.computeIfAbsent(droid,key->new Drive());
        float dt=Mth.clamp(age-drive.age,0,8);
        drive.age=age;
        float turn=Mth.clamp(yaw*Mth.DEG_TO_RAD,-1.15f,1.15f);
        drive.turn=Mth.lerp(1-(float)Math.exp(-dt*.32),drive.turn,turn);
        drive.raise=Mth.approach(drive.raise,droid.isAggressive()?1:0,.17f*dt);
        float aim=(float)Mth.smoothstep(drive.raise);
        float phase=swing*.68f;
        float walk=droid.onGround() && !droid.isPassenger() ? Mth.clamp(amount*1.25f,0,1) : 0;
        float sway=.43f*walk*Mth.sin(phase);
        float reach=3.4f*walk*Mth.cos(phase)+aim*.58f;
        float drop=.2f+.38f*aim+walk*(.48f+.25f*Mth.cos(2*phase));
        float shot=droid.getAttackAnim(Mth.clamp(age-droid.tickCount,0,1));
        float kick=aim*Mth.sin(Math.min(1,shot*4)*Mth.HALF_PI)*(1-shot)*(1-shot);
        float lag=aim*Mth.sin(shot*Mth.PI)*(1-shot);
        float scan=Mth.sin(.08f*age+droid.getId())*(1-aim);
        body.setPos(sway,drop,0);
        body.setRotation(.055f-.115f*lag,.32f*drive.turn+.11f*lag+.025f*reach,-.035f*sway);
        head.setPos(sway,drop,-.36f+.39f*lag);
        head.setRotation(Mth.clamp(pitch*Mth.DEG_TO_RAD,-.68f,.72f)-.092f*lag,
                turn+.32f*scan,.055f*scan);
        rightArm.setPos(-5.5f+sway,1+drop,.55f*kick+5.5f*Mth.sin(body.yRot));
        leftArm.setPos(5.5f+sway,1+drop,-5.5f*Mth.sin(body.yRot));
        rightArm.setRotation(Mth.lerp(aim,-.24f-reach*.075f,-1.13f+head.xRot)-.17f*kick,
                -.13f+drive.turn*aim,.055f);
        leftArm.setRotation(Mth.lerp(aim,-.12f+reach*.14f,-.87f+head.xRot)-.09f*kick,
                .14f+aim*(.62f+drive.turn),-.05f);
        rightElbow.xRot=Mth.lerp(aim,-.85f,-.44f)-.10f*kick;
        leftElbow.xRot=-.41f-.48f*aim-.11f*kick;
        rightLeg.x=-1.9f+sway;
        leftLeg.x=1.9f+sway;
        step(rightLeg,drop,reach,Math.max(0,sway/.43f),sway);
        step(leftLeg,drop,-reach,Math.max(0,-sway/.43f),sway);
        ChokePose.applyHumanoid(droid,age,head,hat,rightArm,leftArm,rightLeg,leftLeg);
    }
}
