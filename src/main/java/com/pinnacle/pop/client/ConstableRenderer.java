package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.law.Constable;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class ConstableRenderer extends MobRenderer<Constable,EntityModel<Constable>> {
    private static final ResourceLocation GUARD=CloneCrewRenderer.uniform("guard");
    private static final ResourceLocation ROYAL=ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,
            "textures/entity/naboo_security.png");

    public ConstableRenderer(EntityRendererProvider.Context context,boolean clone) {
        super(context,clone ? new CloneCrewRenderer.CrewModel<Constable>() : new RoyalModel(),.38f);
    }

    @Override public ResourceLocation getTextureLocation(Constable officer) {
        return officer.cloneGuard() ? GUARD : ROYAL;
    }

    /** Royal security wears a ribbed tunic, segmented leather cap and split riding coat. */
    static final class RoyalModel extends EntityModel<Constable> {
        private static final int CLOTH=0, BOOT=1, CAP=2, TRIM=3, BELT=4, STEEL=5, GLOVE=6, LIGHT=7,
                FACE=8, PLEAT=9, LEATHER=10, GUN=11;
        private final ModelPart hips, body, head;
        private final ModelPart[] arms=new ModelPart[2], legs=new ModelPart[2], tails=new ModelPart[2];

        private static class Cut {
            final CubeListBuilder builder=CubeListBuilder.create();
            Cut add(int mat,float x,float y,float z,int w,int h,int d) {
                builder.texOffs(mat%4*64,mat/4*32).addBox(x,y,z,w,h,d);
                return this;
            }
            PartDefinition sew(PartDefinition owner,String key,float x,float y,float z) {
                return owner.addOrReplaceChild(key,builder,PartPose.offset(x,y,z));
            }
        }

        RoyalModel() {
            var mesh=new MeshDefinition();
            var belt=new Cut().add(BOOT,-7.5f,-3,-4.5f,15,5,9)
                    .add(BELT,-8.5f,-4,-5.5f,17,4,11).add(STEEL,-2,-4,-6,4,4,1)
                    .add(TRIM,-1,-3,-6.2f,2,2,1).sew(mesh.getRoot(),"hips",0,25,0);
            var torso=new Cut().add(PLEAT,-8,-19,-5,16,16,10)
                    .add(LEATHER,-8.5f,-20,-5.5f,17,4,11)
                    .add(CAP,-9,-19,-6,18,1,12).add(TRIM,-6,-16.3f,-5.7f,2,1,1)
                    .add(CLOTH,-6,-22,-4,12,3,8).sew(belt,"body",0,0,0);
            var helmet=new Cut().add(FACE,-6,-13,-6.5f,12,13,12)
                    .add(CAP,-7.5f,-14,-7,15,4,14)
                    .add(LEATHER,-6.5f,-15.5f,-6,13,2,12)
                    .add(CAP,-5,-16,-5,10,1,10)
                    .add(BOOT,-7.5f,-11.5f,-8.5f,15,1,4)
                    .add(LEATHER,-7,-11,3.5f,14,10,4)
                    .add(BELT,-5,-.7f,-6.7f,10,1,2);
            for (int i=0;i<2;i++) {
                int s=2*i-1;
                helmet.add(CAP,s*6.5f-1.5f,-11,-5.8f,3,10,12)
                        .add(BOOT,s*5.5f-1,-6,-6.85f,2,6,3)
                        .add(STEEL,s*8-.5f,-8,-5,1,3,1)
                        .add(STEEL,s*8-.5f,-10,-4,1,3,1)
                        .add(STEEL,s*8-.5f,-11,-3,1,2,2)
                        .add(STEEL,s*8-.5f,-10,-1,1,3,1)
                        .add(STEEL,s*8-.5f,-8,0,1,2,1)
                        .add(TRIM,s*8-.5f,-6,-3,1,1,2);
                new Cut().add(LEATHER,-3.5f,-3,-3.5f,7,11,7)
                        .add(CLOTH,-3.25f,7,-3.25f,6,9,6)
                        .add(BOOT,-3.5f,14,-3.5f,7,3,7)
                        .add(LEATHER,-4,-2,-4,8,4,8)
                        .add(GLOVE,-2.5f,17,-2.5f,5,5,5)
                        .add(GLOVE,-s*2-1,18,-3,2,2,2)
                        .sew(torso,"arm"+i,s*11,-16.25f,0);
                new Cut().add(BOOT,-3.5f,0,-3.5f,7,20,7)
                        .add(LEATHER,-3.75f,11,-4,7,3,8)
                        .add(BOOT,-3.5f,19.5f,-6,7,4,10)
                        .add(BELT,-3.5f,23,-6,7,1,10)
                        .sew(belt,"leg"+i,s*4,0,0);
                new Cut().add(CLOTH,-4,0,-4.75f,8,5,10)
                        .add(CLOTH,-4.5f,5,-5,9,5,11)
                        .add(LEATHER,-4.5f,10,-5,9,1,11)
                        .add(LEATHER,s*3.55f-.5f,2,-5.1f,1,8,1)
                        .sew(belt,"tail"+i,s*4,0,0);
                new Cut().add(BELT,-2,-4,-2,4,6,4).add(STEEL,-1,-3,-2.2f,2,1,1)
                        .sew(belt,"pocket"+i,s*7,-.5f,-4);
            }
            helmet.sew(torso,"head",0,-21,0);
            // Sidearm points down the length of the forearm. The raised arm carries the sight and barrel.
            new Cut().add(BELT,-1,-2,-3,2,3,6)
                    .add(GUN,-1.5f,-3,-5,3,9,3)
                    .add(STEEL,-1,6,-4.5f,2,6,2)
                    .add(GUN,-1.5f,11,-5,3,2,3).add(LIGHT,-1,13,-4.5f,2,1,2)
                    .add(GUN,-.5f,-1,-7,1,2,3).add(GUN,-.5f,3,-7,1,2,3)
                    .add(STEEL,-1,-3,-8,2,9,2).add(GUN,-1.5f,4,-8.5f,3,3,3)
                    .add(LIGHT,-.5f,7,-7.5f,1,1,1)
                    .sew(torso.getChild("arm0"),"pistol",0,20,0);
            hips=LayerDefinition.create(mesh,256,96).bakeRoot().getChild("hips");
            body=hips.getChild("body");
            head=body.getChild("head");
            for(int i=0;i<2;i++) {
                arms[i]=body.getChild("arm"+i);
                legs[i]=hips.getChild("leg"+i);
                tails[i]=hips.getChild("tail"+i);
            }
        }

        @Override public void setupAnim(Constable guard,float stride,float amount,float age,float yaw,float pitch) {
            float walk=Mth.cos(stride*.7f)*Math.min(1,amount*1.6f);
            float look=Mth.clamp(yaw*Mth.DEG_TO_RAD,-1.15f,1.15f);
            float aim=Mth.clamp(pitch*Mth.DEG_TO_RAD,-.65f,.65f);
            float breath=.018f*Mth.sin((age+guard.getId())*.12f);
            boolean fire=guard.isAggressive();
            hips.y=24+.8f*walk*walk;
            body.yRot=fire ? look-.32f : .27f*look+.1f*walk;
            body.xRot=.07f*amount+breath;
            head.yRot=look-body.yRot;
            head.xRot=aim-body.xRot;
            for(int i=0;i<2;i++) {
                int s=2*i-1;
                legs[i].xRot=s*walk*.68f;
                tails[i].xRot=legs[i].xRot+.06f+breath;
                tails[i].zRot=-s*.075f;
                arms[i].xRot=i==0 ? (fire ? -1.57f+aim-.14f*Mth.sin(guard.attackAnim*Mth.PI) : -.62f+.23f*walk)
                        : -.12f-.58f*walk;
                arms[i].yRot=i==0 && fire ? .32f : 0;
                arms[i].zRot=-s*(.1f+breath);
            }
        }

        @Override public void renderToBuffer(PoseStack ps,VertexConsumer out,int light,int overlay,float r,float g,float b,float a) {
            ps.pushPose();
            ps.scale(.5f,.5f,.5f);
            hips.render(ps,out,light,overlay,r,g,b,a);
            ps.popPose();
        }
    }
}
