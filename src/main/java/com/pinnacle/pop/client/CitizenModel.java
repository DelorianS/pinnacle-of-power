package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.city.NightTrain;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.life.Species;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;

/** Two texels per vanilla model unit. The hip pivot and ankle targets are in that same space. */
final class CitizenModel<T extends LivingEntity> extends EntityModel<T> implements ArmedModel {
    private static final int SKIN=0, SHADE=1, CLOTH=2, EDGE=3, LEATHER=4, SHINE=5, LINING=6,
            STEEL=7, ACCENT=8, INK=9, BRASS=10, PALE=11, LEAF=12, HAIR=13;
    private static final int IRIS=12; // Role-specific pigment in the new atlases.
    private final boolean rodian, duros, aqualish, gungan;
    private final boolean guide, broker, ithorian, veyr, seln, human;
    private final ModelPart hips, chest, head, mouth, lids, flap, pouch;
    private final float scale, cycleLength;
    private final Side[] sides = new Side[2];

    private static final class Side {
        final ModelPart thigh, shin, boot, arm, sleeve, hand, ear, fall, tip;

        Side(ModelPart hips,ModelPart chest,ModelPart head,int s) {
            thigh = hips.getChild("thigh"+s);
            shin = thigh.getChild("shin");
            boot = shin.getChild("boot");
            arm = chest.getChild("arm"+s);
            sleeve = arm.getChild("sleeve");
            hand = sleeve.getChild("hand");
            if (!head.hasChild("ear"+s)) {
                ear=fall=tip=null;
                return;
            }
            ear = head.getChild("ear"+s);
            fall = ear.getChild("fall");
            tip = fall.getChild("tip");
        }
    }

    private static final class Shape {
        final CubeListBuilder mesh = CubeListBuilder.create();
        Shape piece(int mat,float x,float y,float z,int w,int h,int d) {
            return uv(mat%8*32,mat/8*32,x,y,z,w,h,d);
        }
        Shape uv(int u,int v,float x,float y,float z,int w,int h,int d) {
            mesh.texOffs(u,v).addBox(x,y,z,w,h,d);
            return this;
        }
        PartDefinition on(PartDefinition parent,String name,float x,float y,float z) {
            return parent.addOrReplaceChild(name,mesh,PartPose.offset(x,y,z));
        }
    }

    CitizenModel(@javax.annotation.Nullable Species kind) {
        rodian = kind==Species.RODIAN_MECHANIC;
        duros = kind==Species.DUROS_PILOT;
        aqualish = kind==Species.AQUALISH_STEVEDORE;
        gungan = kind==Species.GUNGAN_RESIDENT;
        human = kind==null;
        guide = kind==Species.VELI_GUIDE;
        broker = kind==Species.ORRI_BROKER;
        ithorian = kind==Species.ITHORIAN_BOTANIST;
        veyr = kind==Species.VEYR_NAVIGATOR;
        seln = kind==Species.SELN_SURVEYOR;
        scale=human ? 1 : kind.scale;
        cycleLength=broker || aqualish ? 32 : guide || ithorian ? 39 : 36;
        MeshDefinition mesh = new MeshDefinition();
        var pelvis = new Shape().uv(64,96,-8,-5,-5,16,7,10)
                .piece(BRASS,-2,-4,-5.6f,4,3,1).piece(SHINE,-1,-3,-5.8f,2,1,1)
                .on(mesh.getRoot(),"hips",0,25,0);
        var jacket = new Shape().uv(0,96,-8,-19,-4.5f,16,18,9)
                .piece(SKIN,-4,-23,-3,8,5,6);
        if (human) {
            jacket.uv(128,96,-9,-20,-5.5f,18,5,11)
                    .piece(BRASS,-6,-17,-5.8f,3,2,1).piece(SHINE,-5,-17,-6,1,1,1);
        } else if (guide) {
            jacket.uv(128,96,-8.5f,-20,-5,17,3,10)
                    .piece(BRASS,-1.5f,-17,-5.3f,3,4,1).piece(SHINE,-1,-16,-5.6f,2,2,1);
        } else if (gungan) {
            // The neck rises through a braided collar, with a pearl above the sash.
            jacket.uv(128,96,-9,-20,-5.5f,18,5,11)
                    .piece(PALE,-3,-24,-3.4f,6,5,2)
                    .piece(BRASS,-2.5f,-19,-6.5f,5,3,2)
                    .piece(SHINE,-1.5f,-19.3f,-6.9f,3,3,1);
        } else if (broker) {
            jacket.uv(128,96,-9,-20,-5.5f,18,5,11)
                    .piece(EDGE,-7,-16,-5.3f,3,3,1)
                    .piece(SHINE,-6,-15,-5.6f,1,1,1);
        } else if (ithorian) {
            hide(jacket,1,-8,-23,1,16,9,12);
            hide(jacket,0,-7,-27,1,14,7,11);
            for(int j=0;j<3;j++) hide(jacket,0,-6+j,-27-j*2,3,12-2*j,4,8-j);
            jacket.piece(LEATHER,-5,-21,10,10,5,3)
                    .piece(BRASS,-2,-20,12.5f,4,3,1);
        } else if (rodian || duros || aqualish) {
            jacket.uv(128,96,-9,-20,-5.5f,18,5,11);
            if (rodian) {
                // Twin pressure bottles on the mechanic's harness.
                for (int side : new int[]{-1,1}) {
                    float x=side*3.5f;
                    jacket.piece(STEEL,x-3,-16,4,6,13,6)
                            .piece(BRASS,x-2,-18,5,4,2,4)
                            .piece(ACCENT,x-3,-12,9.2f,6,4,1)
                            .piece(SHINE,x-1,-11,9.5f,2,2,1);
                }
            } else if (duros) {
                jacket.piece(INK,-6,-16,4,12,11,3)
                        .piece(STEEL,-5,-15,6.2f,10,9,1);
                for (int y=-13;y<-7;y+=2) jacket.piece(INK,-4,y,6.4f,8,1,1);
            } else {
                for (int x : new int[]{-8,0}) jacket.piece(LEATHER,x,-17,4,8,12,3);
                for (int x=-8;x<8;x+=4) jacket.piece(EDGE,x,-10,6.3f,2,3,1);
            }
        } else if (veyr) {
            jacket.piece(LINING,-7,-16,5,14,17,2);
        } else {
            jacket.uv(128,96,-9,-21,-5.5f,18,5,11)
                    .uv(128,128,-8,-19,4,16,16,8)
                    .piece(EDGE,-6,-16,11.5f,3,2,1)
                    .piece(SHINE,-2,-16,11.5f,1,2,1)
                    .piece(STEEL,5,-23,7,2,5,2).piece(INK,5,-31,7,1,9,1)
                    .piece(SHINE,5,-32,7,1,2,1);
        }
        if (veyr) jacket.piece(BRASS,-5,-14,-5.85f,10,3,1)
                .piece(SHINE,-1,-13.75f,-6,2,2,1);
        if (ithorian || veyr) {
            jacket.uv(128,96,-9,-20,-5.5f,18,5,11);
        }
        var torso = jacket.on(pelvis,"chest",0,-2,0);
        var face = new Shape();
        boolean sculpted = ithorian || veyr || seln || rodian || duros || aqualish || gungan;
        if (sculpted) portrait(face);
        else face.uv(0,64,-8,-16,-7,16,16,14);
        if (human) {
            face.uv(64,64,-8.5f,-17,-7.5f,17,4,15)
                    .piece(HAIR,-8,-14,5,16,9,3)
                    .piece(SKIN,-1,-7,-7.65f,2,2,1);
            for (int side : new int[]{-1,1}) {
                face.piece(SKIN,side*8-1,-8,-1,2,4,3)
                        .piece(HAIR,side*7.5f-1,-14,-5,2,6,12);
            }
        } else if (guide) {
            face.uv(64,64,-8.5f,-16.5f,-7.5f,17,4,15)
                    .piece(BRASS,-2,-16.8f,-8,4,5,1)
                    .piece(SHINE,-1,-16,-8.4f,2,3,1)
                    .piece(SKIN,-1,-8,-7.6f,2,3,1);
        } else if (broker) {
            // Receding temples, an expanded cranial vault and a folded breathing organ.
            face.uv(64,64,-9,-20,-7.5f,18,9,16)
                    .uv(144,64,-7.5f,-22,-6,15,3,13)
                    .uv(144,64,-5.5f,-23,-4,11,2,10)
                    .piece(SHADE,-2,-5,-8,4,4,2);
            for (int x=-3;x<=3;x+=2)
                face.piece(SKIN,x-.5f,-4,-8.6f,1,4,2);
        } else if (!sculpted) {
            face.uv(64,64,-8.5f,-17,-7.5f,17,5,15)
                    .piece(LINING,-4,-6,-10,8,5,4).piece(INK,-2,-6.3f,-10.6f,4,2,2);
        }
        var skull = face.on(torso,"head",0,-21,0);
        if (human) {
            new Shape().piece(HAIR,-8,-17,-8,11,3,3)
                    .piece(HAIR,-8,-15,-8,4,4,2)
                    .piece(HAIR,-7,-16,6,14,14,3)
                    .on(skull,"sweep",0,0,0);
            new Shape().piece(HAIR,-7,-18,-6,14,2,12)
                    .piece(HAIR,-5,-19,-5,10,1,10)
                    .on(skull,"crop",0,0,0);
            new Shape().piece(HAIR,-6,-16,6,12,12,3)
                    .piece(HAIR,-4,-16,8,8,7,5)
                    .piece(BRASS,-4,-11,8.15f,8,1,5)
                    .on(skull,"knot",0,0,0);
        }
        Shape lips = new Shape();
        if (gungan) {
            // Hinge at the cheeks. Leave a thin seam below the upper bill when closed.
            hide(lips,2,-5,.4f,-11,10,2,13);
            lips.piece(INK,-5,-.35f,-11.3f,10,1,6)
                    .piece(SHADE,-4,-1,-9.8f,8,1,8);
        } else if (rodian) lips.piece(SHADE,-3,-1,-1,6,3,2).piece(INK,-2,0,-1.2f,4,1,1);
        else if (aqualish) lips.piece(INK,-3,-1,-1,6,2,2);
        else if (!ithorian) lips.piece(broker?SHADE:INK,-2,-.5f,-.7f,4,1,1);
        if (gungan) lips.on(skull,"mouth",0,-3.1f,-5);
        else lips.on(skull,"mouth",0,broker?-1:-2.9f,rodian?-13:duros?-7.6f:aqualish?-10:human?-6.55f:guide?-7:broker?-8.1f:veyr?-8:-9.9f);
        var blink = new Shape();
        var coat = new Shape();
        if (veyr) coat.piece(LINING,-7,0,0,14,19,2).piece(BRASS,-7,19,0,14,2,2);
        else if (broker) coat.uv(0,160,-8,0,0,16,17,2);
        else if (guide) coat.uv(0,160,-7,0,0,14,10,2);
        else coat.uv(0,160,-4,0,0,8,8,2);
        coat.on(pelvis,"flap",0,0,4.65f);
        new Shape().uv(64,160,-2,0,-3,5,7,6)
                .piece(BRASS,2.6f,2,-1,1,2,2).on(pelvis,"pouch",8,-4,0);
        for (int s : new int[]{-1,1}) {
            if (human) blink.piece(SKIN,s*4-2,0,-7.18f,4,2,1);
            else if (sculpted) appendages(skull,s,blink);
            else {
                blink.piece(SKIN,s*4-3,0,-7.16f,6,5,1);
                ornaments(skull,s);
            }
            limbs(pelvis,torso,s);
        }
        wardrobe(pelvis,torso);
        blink.on(skull,"lids",0,-8,0);
        hips = LayerDefinition.create(mesh,256,192).bakeRoot().getChild("hips");
        chest = hips.getChild("chest");
        head = chest.getChild("head");
        mouth = head.getChild("mouth");
        lids = head.getChild("lids");
        flap = hips.getChild("flap");
        pouch = hips.getChild("pouch");
        for (int i=0;i<2;i++) sides[i]=new Side(hips,chest,head,i*2-1);
    }

    // Organic material strips are 64 texels wide. The wider cranial plates need more than one tile.
    private static Shape hide(Shape shape,int tone,float x,float y,float z,int w,int h,int d) {
        return shape.uv(64*tone,64,x,y,z,w,h,d);
    }

    private void portrait(Shape face) {
        if (gungan) {
            hide(face,0,-6.5f,-12,-6,13,10,13);
            hide(face,2,-5,-4,-6.4f,10,5,11);
            hide(face,0,-5.5f,-9,-10,11,6,6);
            hide(face,0,-4.5f,-7.5f,-14,9,4,6);
            hide(face,2,-5.5f,-6,-16.2f,11,3,8);
            face.piece(PALE,-4.5f,-5.9f,-17,9,3,2);
            for (int s : new int[]{-1,1}) {
                float x=5*s;
                face.piece(SHADE,x-2.5f,-15,-4.5f,5,6,6)
                        .piece(SKIN,x-2,-16,-5,4,6,5)
                        .piece(SKIN,x-3.5f,-20,-6,7,7,7)
                        .piece(SKIN,x-2.5f,-21,-5.5f,5,2,6)
                        .piece(SKIN,x-2.5f,-17.5f,.5f,5,6,3)
                        .piece(SHADE,x-3,-19.5f,-6.4f,6,6,2)
                        .piece(PALE,x-2.5f,-19,-6.7f,5,5,1)
                        .piece(IRIS,x-2,-18.5f,-7,4,4,1)
                        .piece(INK,x-1,-18.1f,-7.25f,2,3,1)
                        .piece(SHINE,x-1.6f,-18.2f,-7.5f,1,1,1)
                        .piece(PALE,x-2,-18.6f,-7.6f,1,1,1)
                        .piece(SHADE,s*3-1,-6.6f,-16,2,1,3)
                        .piece(INK,s*3-.5f,-6.75f,-15.7f,1,1,2);
            }
        } else if (rodian) {
            hide(face,0,-8,-15,-7,16,11,14);
            hide(face,0,-6,-17,-5,12,3,11);
            hide(face,1,-6,-5,-6,12,5,11);
            face.piece(SKIN,-4,-7,-9,8,6,5).piece(SKIN,-2.5f,-5.7f,-12.5f,5,4,5);
            for (int z=-4;z<7;z+=2) {
                int h=5-Math.abs(z)/2;
                face.piece(SHADE,-1,-16-h,z,2,h+2,2).piece(PALE,-1,-17-h,z,2,1,2);
            }
            for (int s : new int[]{-1,1}) {
                float x=4.7f*s;
                face.piece(SHADE,x-3.5f,-13,-8,7,7,4)
                        .piece(INK,x-3,-12.5f,-9,6,6,2)
                        .piece(IRIS,x-2,-11.5f,-9.3f,4,4,1)
                        .piece(PALE,x-1.8f,-11.2f,-9.6f,2,2,1)
                        .piece(SHINE,x+.7f,-8.5f,-9.5f,1,1,1)
                        .piece(SKIN,s*9-2,-12,-2,4,8,4)
                        .piece(SHADE,s*9.5f-1,-11,-2.3f,2,5,1)
                        .piece(SKIN,s*10-1,-14,-1,2,4,3);
            }
        } else if (duros) {
            hide(face,0,-7,-15,-7,14,11,14);
            hide(face,0,-8,-18,-6,16,7,16);
            hide(face,0,-6,-20,-4,12,3,12);
            hide(face,0,-5,-5,-7.3f,10,5,11);
            for (int s : new int[]{-1,1}) {
                float x=s*4;
                face.piece(SHADE,x-3.5f,-12,-7.5f,7,6,2)
                        .piece(INK,x-3,-11.5f,-8,6,5,1)
                        .piece(IRIS,x-2.5f,-11,-8.3f,5,4,1)
                        .piece(EDGE,x-1.5f,-8,-8.5f,3,1,1)
                        .piece(LINING,x-1.5f,-10.7f,-8.6f,1,1,1)
                        .piece(SKIN,s*5-3,-13,-7.85f,6,2,3)
                        .piece(SKIN,s*5-2,-6.5f,-7.6f,4,2,4)
                        .piece(STEEL,s*7.5f-1,-11,-1,2,6,5)
                        .piece(INK,s*8-1,-10,0,2,4,3);
            }
            face.piece(STEEL,7,-7,-7,1,1,9).piece(INK,4,-7,-8,4,1,2)
                    .piece(SHINE,4,-7,-8.2f,1,1,1);
        } else if (aqualish) {
            hide(face,0,-9,-14,-7,18,13,14);
            hide(face,0,-7,-16,-5,14,3,11);
            hide(face,1,-8,-6,-9,16,6,12);
            for (int s : new int[]{-1,1}) {
                float x=5*s;
                face.piece(SHADE,x-3.5f,-12,-8,7,6,3)
                        .piece(INK,x-3,-11,-8.5f,6,5,2)
                        .piece(IRIS,x-2,-10,-8.8f,4,3,1)
                        .piece(INK,x-1,-10,-9,2,3,1)
                        .piece(PALE,x-1.7f,-10,-9.3f,1,1,1)
                        .piece(SKIN,x-3.5f,-13,-8.8f,7,3,3)
                        .piece(SKIN,s*5.8f-3,-6,-10,6,5,6)
                        .piece(SHADE,s*8-2,-7,-4.85f,4,8,8);
            }
            face.piece(SHADE,-4,-8,-11,8,3,4).piece(INK,-2,-7,-11.2f,4,1,1);
        } else if (ithorian) {
            // Swept neck rises out of a mantle over the back. The eyes sit forward of the crest.
            hide(face,1,-6,-6,-4,12,9,14);
            hide(face,0,-7,-12,-6,14,11,15);
            hide(face,0,-6,-17,-9,12,10,15);
            hide(face,0,-5,-21,-12,10,9,13);
            hide(face,2,-4,-22,-10,8,2,8);
            hide(face,1,-4,-16,-13,8,3,4);
            for (int j=0;j<4;j++) {
                face.piece(j==0?PALE:SHADE,-4,-5-2*j,-6.5f-j,8,1,2);
            }
            for (int s : new int[]{-1,1}) {
                float x=8*s;
                face.piece(SKIN,s*5-3,-19,-11,6,6,7)
                        .piece(SKIN,x-3,-20,-13,6,7,7)
                        .piece(PALE,x-2.5f,-20.6f,-12,5,1,5)
                        .piece(SHADE,x-2.5f,-18.8f,-13.35f,5,4,2)
                        .piece(INK,x-2,-18,-13.7f,4,3,1)
                        .piece(EDGE,x-1.5f,-16.5f,-13.88f,3,1,1)
                        .piece(INK,x-.5f,-17,-14,1,2,1)
                        .piece(PALE,x-1.4f,-17.9f,-14.1f,1,1,1);
            }
        } else if (veyr) {
            hide(face,0,-8,-15,-7,16,13,14);
            hide(face,0,-7,-18,-6,14,5,12);
            hide(face,2,-5,-19,-4,10,2,9);
            face.piece(SHADE,-4,-8,-8,8,6,3).piece(PALE,-1,-15,-7.3f,2,7,1)
                    .piece(SKIN,-3,-9,-9,6,4,3);
            for (int s : new int[]{-1,1}) {
                float x=s*4.5f;
                face.piece(SHADE,x-3,-13,-7.4f,6,6,1)
                        .piece(INK,x-2.5f,-12,-7.7f,5,4,1)
                        .piece(SHINE,x-1.5f,-11.8f,-8,3,3,1)
                        .piece(INK,x-.5f,-11.8f,-8.2f,1,3,1)
                        .piece(PALE,x-1.4f,-11.9f,-8.35f,1,1,1)
                        .piece(PALE,x-3,-13,-7.88f,6,1,1);
                for(int j=0;j<3;j++) {
                    face.piece(SKIN,s*(8+j*2)-2,-12+j,4-j*2,4,6-j,4)
                            .piece(SHADE,s*(8+j*2)-1,-9+j,3.7f-j*2,2,2,1);
                }
            }
        } else {
            hide(face,0,-7,-14,-6,14,13,13);
            hide(face,0,-6,-17,-5,12,5,10);
            hide(face,2,-5,-5,-9,10,5,6);
            face.piece(SHADE,-3,-6,-9.6f,6,2,2);
            for (int s : new int[]{-1,1}) {
                face.piece(INK,1.5f*s-.5f,-5.8f,-9.85f,1,1,1);
                for(int j=0;j<2;j++) {
                    float x=s*(j==0?6:3);
                    int y=-9-5*j;
                    face.piece(SKIN,x-3,y-3,-8,6,6,5)
                            .piece(SHADE,x-2.5f,y-2.5f,-8.3f,5,5,1)
                            .piece(INK,x-2,y-2,-8.6f,4,4,1)
                            .piece(EDGE,x-1.5f,y+.5f,-8.8f,3,1,1)
                            .piece(PALE,x-1.2f,y-1.6f,-9,1,1,1);
                }
            }
        }
    }

    private void appendages(PartDefinition skull,int s,Shape blink) {
        Shape base = new Shape(), mid = new Shape(), end = new Shape();
        PartDefinition first;
        if (gungan) {
            blink.piece(SKIN,5*s-3,0,-7.7f,6,6,2);
            // Three overlapping fins carry the spotted membrane down past the shoulders.
            first=base.uv(192,96,-2.5f,-2,-3.5f,5,10,8)
                    .on(skull,"ear"+s,6*s,-9,4);
            var fin=mid.uv(192,120,-2,-1,-5,4,13,10)
                    .on(first,"fall",0,7,0);
            end.uv(192,148,-1.5f,-1,-4,3,10,8)
                    .uv(224,148,-1,8,-2,2,5,5)
                    .on(fin,"tip",0,11,0);
            return;
        }
        if (duros) {
            blink.piece(SKIN,4*s-3,0,-8.8f,6,5,2);
            return;
        }
        if (rodian) {
            blink.piece(SKIN,4.7f*s-3,0,-9.8f,6,6,2);
            first=base.piece(SKIN,-1,-4,-1,2,5,2).on(skull,"ear"+s,5*s,-15,-2);
            var stalk=mid.piece(SHADE,-1,-3,-1,2,4,2).on(first,"fall",0,-4,0);
            end.piece(SKIN,-2,-2,-2,4,4,4).piece(SHADE,-1,-1,-2.3f,2,2,1)
                    .on(stalk,"tip",0,-3,0);
            return;
        }
        if (aqualish) {
            blink.piece(SKIN,5*s-3,0,-9.5f,6,5,2);
            first=base.piece(PALE,-2.5f,-1,-2,5,5,5).on(skull,"ear"+s,3*s,-5,-11);
            var fang=mid.piece(PALE,-2,-1,-1.6f,4,4,4).on(first,"fall",0,4,0);
            end.piece(PALE,-1.5f,-1,-1,3,3,3).on(fang,"tip",0,3,0);
            return;
        }
        if (ithorian) {
            blink.piece(SKIN,8*s-2.5f,0,-14.25f,5,4,1);
            base.piece(SHADE,-1.5f,-2,-5,3,5,11).piece(INK,s-1,-.5f,-4.5f,2,1,10)
                    .piece(PALE,s-1,-1.5f,-4,2,1,8);
            mid.piece(SKIN,-1.5f,0,-5,3,2,10);
            for(int i=-3;i<=3;i+=2) mid.piece(PALE,s-.5f,-.5f,i,1,2,1);
            first=base.on(skull,"ear"+s,s*6.8f,-4,2);
        } else if (veyr) {
            blink.piece(SKIN,4.5f*s-2.5f,0,-8.5f,5,4,1);
            // Two long barbels and a shorter inner pair, bound with rings.
            base.piece(SKIN,-1.5f,-1,-2,3,6,4).piece(BRASS,-1.5f,3,-2.2f,3,1,4)
                    .piece(PALE,-2*s-1,0,-2,2,7,2);
            mid.piece(SKIN,-1,0,-1,2,6,2).piece(BRASS,-1,4,-1.1f,2,1,2);
            end.piece(PALE,-.5f,0,-.5f,1,5,1);
            first=base.on(skull,"ear"+s,s*4,-6,-8);
        } else {
            blink.piece(SKIN,6*s-2.5f,5,-9.2f,5,4,1).piece(SKIN,3*s-2.5f,0,-9.2f,5,4,1);
            base.piece(SKIN,-2,-6,-2,4,7,5).piece(SHADE,-1,-5,-2.2f,2,5,1);
            mid.piece(SKIN,-1.5f,-5,-1.5f,3,6,3);
            end.piece(PALE,-1,-3,-1,2,4,2);
            first=base.on(skull,"ear"+s,s*6,-11,1);
        }
        var second = mid.on(first,"fall",ithorian?s:0,ithorian?.3f:veyr?4:-5,0);
        end.on(second,"tip",0,veyr?5:-4,0);
    }

    private void ornaments(PartDefinition skull,int s) {
        Shape base = new Shape(), mid = new Shape(), end = new Shape();
        if (guide) {
            // Both tails sweep behind the collar. The gold bindings move with each joint.
            base.uv(176,96,-4,-4,-3,8,9,13)
                    .piece(BRASS,-4.5f,-4.5f,4,9,10,2)
                    .piece(EDGE,-3.5f,1,-3.5f,7,6,2)
                    .piece(SHINE,-1.5f,3,-4,3,3,1);
            mid.uv(208,128,-3.5f,-2,-3.5f,7,13,7)
                    .piece(BRASS,-4,6,-4,8,2,8);
            end.uv(208,152,-2.5f,-1,-2.5f,5,11,5)
                    .piece(SKIN,-1.5f,9,-1.5f,3,6,3).piece(EDGE,-2,10,-2,4,2,4);
        } else if (broker) {
            base.piece(SHADE,-1,-2,-2,2,5,4).piece(BRASS,-1,2,-1,2,2,2);
            mid.piece(EDGE,-.5f,0,-.5f,1,3,1);
            end.piece(SHINE,-1,0,-1,2,2,2);
        } else {
            base.uv(176,96,-3,-9,-2,6,11,4)
                    .piece(STEEL,-3.5f,-1,-2.5f,7,4,5);
            mid.piece(SKIN,-2,-5,-1.5f,4,6,3);
            end.piece(SHADE,-1,-3,-1,2,4,2);
        }
        if (guide) base.piece(SKIN,-3.5f,-5,-2,7,3,8);
        var a=base.on(skull,"ear"+s,s*(guide?8.75f:broker?8:7),guide?-13:broker?-6:-11,guide?2:0);
        var b=mid.on(a,"fall",0,guide?2:broker?4:-9,guide?7:0);
        end.on(b,"tip",0,guide?10:broker?3:-5,0);
    }

    // The six saved appearance indices select a cut as well as the palette. Attach moving
    // panels to their actual joints so the garment opens at the knee during a stride.
    private void wardrobe(PartDefinition hips,PartDefinition chest) {
        Shape wrap = new Shape(), rig = new Shape(), formal = new Shape(),
                apron = new Shape(), mantle = new Shape();
        for (int s : new int[]{-1,1}) {
            float x=4*s;
            wrap.piece(ACCENT,x-4,-16,-6,8,4,2)
                    .piece(EDGE,x-4,-12,-5.85f,8,1,1);
            rig.piece(LEATHER,x-1.5f,-18,-5.92f,3,15,2)
                    .piece(STEEL,x-2,-13,-6.4f,4,2,1)
                    .piece(ACCENT,x-3,-10,-7,6,6,3)
                    .piece(LEATHER,x-3,-10,-7.18f,6,2,1)
                    .piece(BRASS,x-.5f,-9,-7.4f,1,2,1);
            formal.piece(LINING,x-4,-16,-5.95f,8,12,2)
                    .piece(EDGE,s*1.5f-1,-16,-6.1f,2,12,1);
            mantle.piece(ACCENT,x-4,-17,-6.18f,8,6,2)
                    .piece(LINING,x-4,-11,-6,8,1,1);

            var arm=chest.getChild("arm"+s);
            new Shape().piece(ACCENT,-4.5f,-4,-4.75f,9,7,9)
                    .piece(EDGE,-4.5f,3,-4.75f,9,1,9)
                    .on(arm,"mantle",0,0,0);
            new Shape().piece(LINING,-4.5f,-3.8f,-4.65f,9,10,9)
                    .piece(BRASS,-4.5f,6.2f,-4.65f,9,2,9)
                    .on(arm,"bishop",0,0,0);
            var leg=hips.getChild("thigh"+s);
            new Shape().piece(LINING,-3.95f,-1,-4.55f,8,15,9)
                    .piece(ACCENT,2.1f*s-1,0,-4.7f,2,14,1)
                    .piece(BRASS,-3.95f,14,-4.55f,8,1,9)
                    .piece(ACCENT,-3.95f,15,-4.55f,8,2,9)
                    .on(leg,"robe",0,0,0);
            new Shape().piece(LEATHER,-3.8f,-2,-5,8,11,2)
                    .piece(BRASS,-3.8f,8,-5.15f,8,1,1)
                    .on(leg,"chaps",0,0,0);
        }
        for (int i=0;i<5;i++) {
            wrap.piece(ACCENT,1-i,-12+i*2,-6.2f,4,2,2);
            mantle.piece(ACCENT,-8+i,-10+i, -6.1f,11-i,1,2)
                    .piece(EDGE,-8+i,-10+i,-6.25f,1,1,1);
        }
        wrap.piece(ACCENT,-7,-18,-6.4f,14,3,2)
                .piece(BRASS,-5,-13,-6.5f,3,3,1).on(chest,"wrap",0,0,0);
        rig.on(chest,"rig",0,0,0);
        for (int i=0;i<3;i++) formal.piece(BRASS,-2,-14+i*3,-6.4f,4,1,1);
        formal.on(chest,"formal",0,0,0);
        apron.piece(LEATHER,-6,-14,-5.5f,12,11,2)
                .piece(ACCENT,-5,-11,-5.8f,10,5,1)
                .piece(STEEL,-3,-13,-6,2,5,1)
                .piece(EDGE,1,-12,-6,1,4,1)
                .piece(LEATHER,-5,-18,-6,2,5,1).piece(LEATHER,3,-18,-6,2,5,1)
                .on(chest,"apron",0,0,0);
        mantle.piece(BRASS,2,-15,-6.5f,4,4,1).piece(SHINE,3,-14,-6.8f,2,2,1)
                .on(chest,"mantle",0,0,0);
    }

    private void dress(int cut) {
        chest.getChild("wrap").visible=cut==1;
        chest.getChild("rig").visible=cut==2;
        chest.getChild("formal").visible=cut==3;
        chest.getChild("apron").visible=cut==4;
        chest.getChild("mantle").visible=cut==5;
        for (Side side : sides) {
            side.arm.getChild("mantle").visible=cut==5;
            side.arm.getChild("bishop").visible=cut==3;
            side.thigh.getChild("robe").visible=cut==3;
            side.thigh.getChild("chaps").visible=cut==4;
        }
        pouch.visible=cut!=3;
        flap.visible=cut!=4;
    }

    private void limbs(PartDefinition pelvis,PartDefinition torso,int s) {
        Shape thigh = new Shape().uv(0,128,-3.5f,-1,-3.5f,7,12,7);
        if (ithorian || veyr) thigh.piece(veyr?LINING:CLOTH,-4,0,-4,8,9,8)
                .piece(veyr?BRASS:LEATHER,-4,9,-4,8,1,8);
        var leg = thigh.on(pelvis,"thigh"+s,3.85f*s,0,0);
        var lower = new Shape().uv(32,128,-3.5f,-1,-3.5f,7,11,7)
                .on(leg,"shin",0,11,0);
        Shape boot = new Shape();
        if (gungan) {
            boot.piece(SKIN,-3.5f,-1,-5,7,4,8).piece(SHADE,-3.5f,1,-8,7,2,4);
            for (int toe=-1;toe<=1;toe++)
                boot.piece(PALE,2.5f*toe-1,.5f,-10+Math.abs(toe),2,2,5);
        } else if (ithorian) {
            boot.piece(SHADE,-3.5f,-1,-4,7,4,8);
            for(int j=-1;j<=1;j++) boot.piece(SKIN,2.5f*j-1,0,-6+Math.abs(j),2,3,4);
        } else boot.uv(96,160,-3.5f,-1,-5.5f,7,4,9);
        boot.on(lower,"boot",0,10,0);
        var shoulder = new Shape().uv(64,128,-3,-2.75f,-3,6,12,6);
        if (aqualish) shoulder.piece(LEATHER,-4,-3.5f,-4,8,10,8)
                .piece(EDGE,-4,6.5f,-4,8,2,8);
        else if (veyr) shoulder.piece(LINING,-4,-3.5f,-4,8,7,8).piece(BRASS,-4.25f,3.5f,-4.25f,8,2,8);
        else if (broker || s==1) shoulder.uv(96,128,-3.5f,-3,-3.5f,7,5,7);
        if (guide && s==1) shoulder.piece(BRASS,-3.75f,-3.5f,-4,8,3,8)
                .piece(EDGE,-3,-4,-3.5f,7,1,7);
        var upper = shoulder.on(torso,"arm"+s,s*11,-16,0);
        var forearm = new Shape().uv(160,160,-3,-1,-3,6,10,6);
        if (s>0) forearm.piece(STEEL,-3.5f,2,-3.5f,7,4,7)
                .piece(SHINE,-2,3,-3.9f,4,2,1);
        var lowerArm=forearm.on(upper,"sleeve",0,9,0);
        var hand = new Shape().piece(guide?LEATHER:SKIN,-2.5f,0,-2.5f,5,5,5)
                .piece(guide?LEATHER:SKIN,-2*s-1,.4f,-3.2f,2,3,2);
        if (gungan) for (int finger=-1;finger<=1;finger++)
            hand.piece(SKIN,-1,4,1.7f*finger-.5f,2,3-Math.abs(finger),1);
        if (broker && s>0) {
            hand.piece(LEATHER,-6,1,-4,9,7,2).piece(INK,-5.5f,1.5f,-4.3f,8,6,1)
                    .piece(SHINE,-5,2,-4.6f,5,1,1).piece(SHINE,-5,4,-4.6f,3,1,1)
                    .piece(EDGE,0,5,-4.6f,2,2,1);
        }
        if (ithorian && s>0) {
            // A living cutting in a brass sample flask.
            hand.piece(BRASS,-2,-2,-6,4,6,4).piece(SHINE,-1,-1,-6.2f,2,4,1)
                    .piece(LEAF,-.5f,-8,-4,1,6,1).piece(LEAF,-2.5f,-7,-4,2,3,1)
                    .piece(LEAF,.5f,-8,-4,2,2,1);
        }
        hand.on(lowerArm,"hand",0,8.4f,0);
    }

    @Override public void setupAnim(T e,float stride,float amount,float age,float yaw,float pitch) {
        Villager local=e instanceof Villager v ? v : null;
        Inhabitant alien=e instanceof Inhabitant a ? a : null;
        var mark=e instanceof com.pinnacle.pop.bounty.BountyActor b ? b : null;
        dress(mark!=null ? mark.skin() : local!=null ? HumanRenderer.outfit(local) : alien.variant());
        if (human) {
            int hair=mark!=null ? mark.skin() : HumanRenderer.appearance(local);
            head.getChild("sweep").visible=hair==1 || hair==3;
            head.getChild("crop").visible=hair==2;
            head.getChild("knot").visible=hair==4;
        }
        int seed=e.getUUID().hashCode() & 1023;
        float t=age+(seed*37%997);
        boolean aboard=e.getVehicle() instanceof NightTrain;
        var gait=GroundStride.sample(e,age-e.tickCount,32/(local!=null && local.isBaby()?.52f:scale),cycleLength);
        float motion=gait.motion;
        float swing=gait.beat;
        float cycle=gait.angle+Mth.HALF_PI;
        float breathe=Mth.sin(t*.105f);
        float shift=Mth.sin(t*.052f)*(1-motion);
        float speech=alien==null ? 0 : alien.voiceEnvelope(age);
        float greet=alien==null ? 0 : alien.greetingEnvelope(age);
        float inspection=idlePulse(t,191,38)*(1-motion)*(1-greet);
        float look=Mth.clamp(yaw*Mth.DEG_TO_RAD,-1.2f,1.2f);
        float nod=Mth.clamp(pitch*Mth.DEG_TO_RAD,-.63f,.63f);
        float tilt=human?.03f:ithorian?.19f:veyr?.035f:broker?.085f:guide?.015f:.13f;
        float injury=Mth.clamp((e.hurtTime-(age-e.tickCount))/10f,0,1);
        float airborne=e.onGround()?0:Mth.clamp((float)Math.abs(e.getDeltaMovement().y)*4,0,1);
        hips.x=.62f*shift+(1.1f-.48f*gait.run)*gait.sway;
        hips.yRot=.1f*swing;
        float hipCos=Mth.cos(hips.yRot), hipSin=Mth.sin(hips.yRot);
        hips.y=24.32f+.095f*breathe+greet*.14f+.46f*motion
                +gait.compression*(.93f+1.34f*gait.run);
        // Lower the pelvis just enough for both ankles to remain reachable at full extension.
        for (int i=0;i<2;i++) {
            int s=i*2-1;
            var foot=gait.foot(e,i,i==0?.5f:0,s*4.33f,0,3.6f);
            float x=s*4.33f+foot.lateral-hips.x;
            float z=foot.back+s*(1-motion)*(guide?1.48f:.78f);
            float dx=hipCos*x-hipSin*z-s*3.85f;
            float dz=hipSin*x+hipCos*z;
            hips.y=Math.max(hips.y,45-foot.lift-Mth.sqrt(Math.max(289,440-dx*dx-dz*dz)));
        }
        chest.xRot=tilt+.012f*breathe+.065f*motion+.17f*gait.run+.07f*greet-.24f*injury;
        chest.zRot=.034f*shift-.046f*gait.sway;
        if (aboard) {
            // A small shared sway at speed, with the feet planted and a delayed response to braking.
            var train=(NightTrain)e.getVehicle();
            var run=train.current();
            if (!run.boarding()) {
                float phase=(run.tick()-NightTrain.DWELL+age-e.tickCount)/(NightTrain.LEG-NightTrain.DWELL);
                float lean=.08f*Mth.sin(phase*2*Mth.PI)*(run.from()<run.to() ? 1 : -1);
                chest.zRot+=lean*Mth.cos(e.getYRot()*Mth.DEG_TO_RAD);
            }
        }
        chest.yRot=look*.24f-.27f*swing-.18f*greet+.04f*shift;
        head.yRot=look*.76f+.12f*swing+.18f*greet;
        head.xRot=nod*.84f-chest.xRot+.023f*breathe+.032f*swing
                +.11f*speech*Mth.sin(t*.54f)+.13f*inspection;
        head.zRot=-chest.zRot*.6f+.042f*Mth.sin(t*.079f)+greet*(guide?-.12f:.08f);
        if (gungan) mouth.xRot=.21f*speech;
        else {
            mouth.y=(broker?-1:-2.9f)+speech*(.38f+.33f*Mth.sin(t*1.33f));
            mouth.yScale=1+speech*(.45f+.43f*Mth.cos(t*1.33f));
        }
        float blink=idlePulse(t,83+seed%32,4.5f);
        if (ithorian) {
            head.z= -1.3f;
            head.yRot*=.68f;
            head.xRot*=.56f;
        }
        lids.visible=blink>.04f && (human || guide || broker || ithorian || veyr || seln || rodian || duros || aqualish || gungan);
        lids.yScale=blink;
        lids.y=rodian?-12.5f:duros?-11.5f:aqualish?-11:human?-8:ithorian?-18.6f:veyr?-12:seln?-16:-10;
        if (gungan) {
            lids.y=-19.5f;
            head.xRot*=.65f;
            head.yRot*=.8f;
        }
        flap.xRot=.19f+motion*.54f+.08f*Mth.sin(t*.12f)+.12f*swing;
        flap.zRot=.09f*gait.sway;
        pouch.zRot=-.14f-.13f*swing;
        pouch.xRot=.19f*swing;

        for (int i=0;i<2;i++) {
            Side p=sides[i];
            int s=i*2-1;
            var foot=gait.foot(e,i,i==0?.5f:0,s*4.33f,0,3.6f);
            float x=s*4.33f+foot.lateral-hips.x;
            float targetZ=foot.back+s*(airborne*4+(1-motion)*(guide?1.48f:.78f));
            float dx=hipCos*x-hipSin*targetZ-s*3.85f;
            float z=hipSin*x+hipCos*targetZ;
            float y=45-hips.y-foot.lift-airborne*(s>0?3:1);
            float drop=Mth.sqrt(y*y+dx*dx);
            float knee=(float)Math.acos(Mth.clamp((drop*drop+z*z-221)/220,-1,.9999f));
            p.thigh.xRot=(float)(Math.atan2(z,drop)-Math.atan2(10*Mth.sin(knee),11+10*Mth.cos(knee)));
            p.thigh.zRot=(float)Math.atan2(-dx,y);
            p.shin.xRot=knee;
            p.boot.xRot=-p.thigh.xRot-knee+foot.roll;
            p.boot.yRot=-s*.11f-hips.yRot;
            p.boot.zRot=-p.thigh.zRot;

            float reach=(s<0 ? greet : inspection);
            float ease=broker?.33f:.12f;
            p.arm.xRot=ease-(.46f+.36f*gait.run)*s*swing+.024f*breathe-reach*(guide?.66f:.4f);
            p.arm.zRot=-s*(.12f+.03f*Mth.sin(t*.1f+i)+reach*(guide?.7f:.29f)+airborne*.5f);
            p.arm.yRot=s*(.05f+reach*.29f);
            p.sleeve.xRot=-ease-.12f-.52f*gait.run-Math.max(0,s*swing)*.22f-reach*(guide?.5f:1.39f)
                    -speech*.19f*(1+Mth.sin(t*.51f+s));
            p.sleeve.yRot=s*(broker?.37f:.1f)+s*reach*(guide?-.38f:.31f);
            p.hand.xRot=.08f+reach*.18f*Mth.sin(t*.43f);
            p.hand.zRot=s*reach*(.28f+.26f*Mth.sin(t*.53f));
            if (s>0 && broker) {
                p.arm.xRot=.12f-.13f*swing-.38f*inspection;
                p.arm.zRot=-.13f;
                p.sleeve.xRot=-1.29f-.34f*inspection+.07f*breathe;
                p.sleeve.yRot=.64f;
                p.hand.xRot=.83f-.31f*inspection;
            } else if (s>0 && guide) {
                float rest=(1-motion)*(1-inspection);
                p.arm.zRot-=.24f*rest;
                p.sleeve.zRot=.69f*rest;
                p.sleeve.xRot-=.48f*rest;
            }
            if (mark!=null && mark.restrained()) {
                p.arm.xRot=-.54f;
                p.arm.yRot=0;
                p.arm.zRot=-s*.04f;
                p.sleeve.xRot=-1.06f;
                p.sleeve.yRot=s*1.03f;
                p.hand.xRot=0;
                p.hand.zRot=s*.32f;
            } else if (mark!=null && !mark.broker() && i==0 && !mark.getMainHandItem().isEmpty()) {
                p.arm.xRot=mark.isAggressive() ? -1.23f+nod : -.26f-.16f*swing;
                p.arm.zRot=.13f;
                p.arm.yRot=0;
                p.sleeve.xRot=mark.isAggressive() ? -.35f : -.54f;
                p.sleeve.yRot=0;
                p.hand.xRot=.1f;
                if (mark.job().jedi()) {
                    float cut=Mth.sin(attackTime*Mth.PI);
                    p.arm.xRot=-.72f-.86f*cut+.3f*nod;
                    p.arm.yRot=.28f-.94f*cut;
                    p.arm.zRot=.36f-.7f*cut;
                    p.sleeve.xRot=-.7f+.48f*cut;
                    p.hand.xRot=-.32f+1.13f*cut;
                }
            }
            if (human && mark!=null) continue;
            if (local!=null) {
                boolean right=i==0;
                boolean carrying=!(right==(local.getMainArm()==HumanoidArm.RIGHT)
                        ? local.getMainHandItem() : local.getOffhandItem()).isEmpty();
                if (carrying || right && local.getUnhappyCounter()>0) {
                    p.arm.xRot=-.39f+.05f*breathe;
                    p.arm.zRot=-s*.16f;
                    p.sleeve.xRot=-1.04f+.09f*Mth.sin(t*.19f);
                    p.sleeve.yRot=s*.44f;
                    p.hand.xRot=.09f;
                }
                continue;
            }
            if (p.ear==null) continue;
            float drag=Mth.sin(cycle-.75f+s*.38f)*motion;
            float flick=idlePulse(t+i*23,113,12);
            if (gungan) {
                // The haillu flare on greeting, then the tips catch up a little later.
                float follow=alien==null ? 0 : alien.greetingEnvelope(age-3);
                p.ear.xRot=.89f-.7f*head.xRot+.09f*drag;
                p.ear.zRot=-s*(.34f+.12f*greet+.036f*breathe);
                p.fall.xRot=-.72f+.13f*motion+.07f*speech;
                p.fall.zRot=s*(.25f-.09f*flick);
                p.tip.xRot=-.14f+.19f*Mth.sin(cycle-1.6f+s*.3f)*motion+.09f*Mth.sin(t*.12f+s);
                p.tip.zRot=s*(.19f+.16f*follow)-head.zRot;
                if (s<0) {
                    p.arm.zRot+=.54f*greet;
                    p.arm.xRot-=.41f*greet;
                    p.sleeve.xRot-=.54f*follow;
                    p.sleeve.yRot+=.41f*follow;
                    p.hand.zRot+=.38f*follow*Mth.sin(t*.64f);
                }
            } else if (rodian) {
                p.ear.zRot=s*(.27f+.09f*breathe+.25f*flick);
                p.fall.xRot=.21f*drag-.22f*greet-.14f*head.xRot;
                p.tip.zRot=s*(.12f+.23f*speech);
            } else if (aqualish) {
                p.ear.zRot=-s*(.09f+.09f*speech);
                p.fall.zRot=s*(.18f+.04f*breathe);
                p.tip.zRot=s*.24f;
                p.fall.xRot=.13f+.18f*speech+.05f*drag;
            } else if (ithorian) {
                p.ear.zRot=s*(.09f+.022f*breathe);
                p.fall.y=.35f+speech*(.75f+.65f*Mth.sin(t*1.42f));
                if (s>0) {
                    p.arm.xRot=-.3f-.18f*inspection;
                    p.sleeve.xRot=-1.05f-.2f*inspection;
                    p.sleeve.yRot=.44f;
                    p.hand.xRot=1.22f;
                }
            } else if (veyr) {
                p.ear.xRot=-.37f-.14f*speech-.4f*head.xRot;
                p.ear.zRot=-s*(.26f+.06f*breathe);
                p.fall.xRot=.22f+.14f*drag+.12f*Mth.sin(t*.24f+i);
                p.fall.zRot=s*(.3f+.13f*speech);
                p.tip.xRot=.2f+.22f*Mth.sin(t*.18f+i)+.24f*drag;
                p.tip.zRot=s*(.28f+.14f*flick);
            } else if (guide) {
                p.ear.xRot=-.32f-.25f*head.xRot;
                p.ear.yRot=s*(.28f+.045f*breathe);
                p.ear.zRot=s*.08f;
                p.fall.zRot=-s*(.30f+.065f*drag)-head.zRot;
                p.fall.xRot=.49f-head.xRot*.46f+.15f*drag+.035f*breathe;
                p.tip.xRot=.35f+.24f*Mth.sin(cycle-1.6f+s*.45f)*motion+.13f*Mth.sin(t*.095f+s);
                p.tip.zRot=-s*.21f+look*.32f;
            } else {
                p.ear.zRot=s*(broker?.07f:seln?.99f-.22f*flick:.6f-.32f*flick+.11f*drag-.19f*greet);
                p.ear.xRot=broker?0:-.18f+.15f*swing;
                p.fall.zRot=broker?-head.zRot-.09f*swing:s*(.24f+flick*.45f);
                p.fall.xRot=broker?-head.xRot+.15f*drag:-.22f-.26f*drag;
                p.tip.xRot=.27f*drag+.09f*Mth.sin(t*.18f+i);
            }
        }
    }

    private static float idlePulse(float time,int period,float length) {
        float phase=time%period;
        if (phase>=length) return 0;
        float x=Mth.sin(Mth.PI*phase/length);
        return x*x;
    }

    @Override public void translateToHand(HumanoidArm arm,PoseStack pose) {
        Side side=sides[arm==HumanoidArm.RIGHT ? 0 : 1];
        pose.scale(.5f,.5f,.5f);
        hips.translateAndRotate(pose);
        chest.translateAndRotate(pose);
        side.arm.translateAndRotate(pose);
        side.sleeve.translateAndRotate(pose);
        side.hand.translateAndRotate(pose);
        pose.scale(2,2,2);
        // Offset the vanilla item layer's ten-unit forearm translation to the palm.
        pose.translate(0,-.55,0);
    }

    @Override public void renderToBuffer(PoseStack ps,VertexConsumer out,int light,int overlay,float r,float g,float b,float a) {
        ps.pushPose();
        ps.scale(.5f,.5f,.5f);
        hips.render(ps,out,light,overlay,r,g,b,a);
        ps.popPose();
    }
}
