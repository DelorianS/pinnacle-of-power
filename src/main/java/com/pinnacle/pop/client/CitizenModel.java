package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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

/** Two texels per vanilla model unit. The hip pivot and ankle targets are in that same space. */
final class CitizenModel extends EntityModel<Inhabitant> {
    private static final int SKIN=0, SHADE=1, CLOTH=2, EDGE=3, LEATHER=4, SHINE=5, LINING=6,
            STEEL=7, ACCENT=8, INK=9, BRASS=10, PALE=11;
    private final boolean guide, broker;
    private final ModelPart hips, chest, head, mouth, lids, flap, pouch;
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

    CitizenModel(Species kind) {
        guide = kind==Species.VELI_GUIDE;
        broker = kind==Species.ORRI_BROKER;
        MeshDefinition mesh = new MeshDefinition();
        var pelvis = new Shape().uv(64,96,-8,-5,-5,16,7,10)
                .piece(BRASS,-2,-4,-5.6f,4,3,1).piece(SHINE,-1,-3,-5.8f,2,1,1)
                .on(mesh.getRoot(),"hips",0,25,0);
        var jacket = new Shape().uv(0,96,-8,-19,-4.5f,16,18,9)
                .piece(SKIN,-4,-23,-3,8,5,6);
        if (guide) {
            jacket.uv(128,96,-8.5f,-20,-5,17,3,10)
                    .piece(BRASS,-1.5f,-17,-5.3f,3,4,1).piece(SHINE,-1,-16,-5.6f,2,2,1);
        } else if (broker) {
            jacket.uv(128,96,-9,-20,-5.5f,18,5,11)
                    .piece(EDGE,-7,-16,-5.3f,3,3,1)
                    .piece(SHINE,-6,-15,-5.6f,1,1,1);
        } else {
            jacket.uv(128,96,-9,-21,-5.5f,18,5,11)
                    .uv(128,128,-8,-19,4,16,16,8)
                    .piece(EDGE,-6,-16,11.5f,3,2,1)
                    .piece(SHINE,-2,-16,11.5f,1,2,1)
                    .piece(STEEL,5,-23,7,2,5,2).piece(INK,5,-31,7,1,9,1)
                    .piece(SHINE,5,-32,7,1,2,1);
        }
        var torso = jacket.on(pelvis,"chest",0,-2,0);
        var face = new Shape().uv(0,64,-8,-16,-7,16,16,14);
        if (guide) {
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
        } else {
            face.uv(64,64,-8.5f,-17,-7.5f,17,5,15)
                    .piece(LINING,-4,-6,-10,8,5,4).piece(INK,-2,-6.3f,-10.6f,4,2,2);
        }
        var skull = face.on(torso,"head",0,-21,0);
        new Shape().piece(broker?SHADE:INK,-2,-.5f,-.7f,4,1,1)
                .on(skull,"mouth",0,broker?-1:-2.9f,guide?-7:broker?-8.1f:-10);
        var blink = new Shape();
        var coat = new Shape();
        if (broker) coat.uv(0,160,-8,0,0,16,17,2);
        else if (guide) coat.uv(0,160,-7,0,0,14,10,2);
        else coat.uv(0,160,-4,0,0,8,8,2);
        coat.on(pelvis,"flap",0,0,4.65f);
        new Shape().uv(64,160,-2,0,-3,5,7,6)
                .piece(BRASS,2.6f,2,-1,1,2,2).on(pelvis,"pouch",8,-4,0);
        for (int s : new int[]{-1,1}) {
            blink.piece(SKIN,s*4-3,0,-7.16f,6,5,1);
            ornaments(skull,s);
            limbs(pelvis,torso,s);
        }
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

    private void limbs(PartDefinition pelvis,PartDefinition torso,int s) {
        var leg = new Shape().uv(0,128,-3.5f,-1,-3.5f,7,12,7)
                .on(pelvis,"thigh"+s,3.85f*s,0,0);
        var lower = new Shape().uv(32,128,-3.5f,-1,-3.5f,7,11,7)
                .on(leg,"shin",0,11,0);
        new Shape().uv(96,160,-3.5f,-1,-5.5f,7,4,9)
                .on(lower,"boot",0,10,0);
        var shoulder = new Shape().uv(64,128,-3,-2.75f,-3,6,12,6);
        if (broker || s==1) shoulder.uv(96,128,-3.5f,-3,-3.5f,7,5,7);
        if (guide && s==1) shoulder.piece(BRASS,-3.75f,-3.5f,-4,8,3,8)
                .piece(EDGE,-3,-4,-3.5f,7,1,7);
        var upper = shoulder.on(torso,"arm"+s,s*11,-16,0);
        var forearm = new Shape().uv(160,160,-3,-1,-3,6,10,6);
        if (s>0) forearm.piece(STEEL,-3.5f,2,-3.5f,7,4,7)
                .piece(SHINE,-2,3,-3.9f,4,2,1);
        var lowerArm=forearm.on(upper,"sleeve",0,9,0);
        var hand = new Shape().piece(guide?LEATHER:SKIN,-2.5f,0,-2.5f,5,5,5)
                .piece(guide?LEATHER:SKIN,-2*s-1,.4f,-3.2f,2,3,2);
        if (broker && s>0) {
            hand.piece(LEATHER,-6,1,-4,9,7,2).piece(INK,-5.5f,1.5f,-4.3f,8,6,1)
                    .piece(SHINE,-5,2,-4.6f,5,1,1).piece(SHINE,-5,4,-4.6f,3,1,1)
                    .piece(EDGE,0,5,-4.6f,2,2,1);
        }
        hand.on(lowerArm,"hand",0,8.4f,0);
    }

    @Override public void setupAnim(Inhabitant e,float stride,float amount,float age,float yaw,float pitch) {
        int seed=e.getUUID().hashCode() & 1023;
        float t=age+(seed*37%997);
        float motion=Mth.clamp(amount*1.45f,0,1);
        float cycle=stride*(guide?.65f:broker?.61f:.76f);
        float swing=Mth.cos(cycle)*motion;
        float breathe=Mth.sin(t*.105f);
        float shift=Mth.sin(t*.052f)*(1-motion);
        float speech=e.voiceEnvelope(age);
        float greet=e.greetingEnvelope(age);
        float inspection=idlePulse(t,191,38)*(1-motion)*(1-greet);
        float look=Mth.clamp(yaw*Mth.DEG_TO_RAD,-1.2f,1.2f);
        float nod=Mth.clamp(pitch*Mth.DEG_TO_RAD,-.63f,.63f);
        float tilt=broker?.085f:guide?.015f:.13f;
        float injury=Mth.clamp((e.hurtTime-(age-e.tickCount))/10f,0,1);
        float airborne=e.onGround()?0:Mth.clamp((float)Math.abs(e.getDeltaMovement().y)*4,0,1);
        float dip=motion*(.12f+1.04f*Mth.cos(cycle)*Mth.cos(cycle));
        hips.y=24.14f+dip+.095f*breathe+greet*.14f;
        hips.x=.62f*shift+.71f*Mth.sin(cycle)*motion;
        hips.yRot=.115f*swing;
        chest.xRot=tilt+.012f*breathe+.10f*motion+.07f*greet-.24f*injury;
        chest.zRot=.034f*shift-.036f*motion*Mth.sin(cycle);
        chest.yRot=look*.24f-.27f*swing-.18f*greet+.04f*shift;
        head.yRot=look*.76f+.12f*swing+.18f*greet;
        head.xRot=nod*.84f-chest.xRot+.023f*breathe+.032f*swing
                +.11f*speech*Mth.sin(t*.54f)+.13f*inspection;
        head.zRot=-chest.zRot*.6f+.042f*Mth.sin(t*.079f)+greet*(guide?-.12f:.08f);
        mouth.y=(broker?-1:-2.9f)+speech*(.38f+.33f*Mth.sin(t*1.33f));
        mouth.yScale=1+speech*(.45f+.43f*Mth.cos(t*1.33f));
        float blink=idlePulse(t,83+seed%32,4.5f);
        lids.visible=blink>.04f && (guide || broker);
        lids.yScale=blink;
        lids.y=-10;
        flap.xRot=.19f+motion*.54f+.08f*Mth.sin(t*.12f)+.12f*swing;
        flap.zRot=motion*.09f*Mth.sin(cycle-.8f);
        pouch.zRot=-.14f-.13f*swing;
        pouch.xRot=.19f*swing;

        for (int i=0;i<2;i++) {
            Side p=sides[i];
            int s=i*2-1;
            float lift=Math.max(0,s*Mth.sin(cycle))*motion;
            float z=s*(swing*(broker?5.7f:7.2f)+airborne*4+(1-motion)*(guide?1.48f:.78f));
            float y=45-hips.y-lift*3.9f-airborne*(s>0?3:1);
            // Two-link inverse kinematics. Keep the support boot level while the other toe lifts.
            float knee=(float)Math.acos(Mth.clamp((y*y+z*z-221)/220,-1,.9999f));
            p.thigh.xRot=(float)(Math.atan2(z,y)-Math.atan2(10*Mth.sin(knee),11+10*Mth.cos(knee)));
            p.thigh.zRot=(hips.x-s*.48f)/21;
            p.shin.xRot=knee;
            p.boot.xRot=-p.thigh.xRot-knee+lift*.33f;
            p.boot.yRot=-s*.11f-hips.yRot;
            p.boot.zRot=-p.thigh.zRot;

            float reach=(s<0 ? greet : inspection);
            float ease=broker?.33f:.12f;
            p.arm.xRot=ease-.66f*s*swing+.024f*breathe-reach*(guide?.66f:.4f);
            p.arm.zRot=-s*(.12f+.03f*Mth.sin(t*.1f+i)+reach*(guide?.7f:.29f)+airborne*.5f);
            p.arm.yRot=s*(.05f+reach*.29f);
            p.sleeve.xRot=-ease-.12f-Math.max(0,s*swing)*.22f-reach*(guide?.5f:1.39f)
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
            float drag=Mth.sin(cycle-.75f+s*.38f)*motion;
            float flick=idlePulse(t+i*23,113,12);
            if (guide) {
                p.ear.xRot=-.32f-.25f*head.xRot;
                p.ear.yRot=s*(.28f+.045f*breathe);
                p.ear.zRot=s*.08f;
                p.fall.zRot=-s*(.30f+.065f*drag)-head.zRot;
                p.fall.xRot=.49f-head.xRot*.46f+.15f*drag+.035f*breathe;
                p.tip.xRot=.35f+.24f*Mth.sin(cycle-1.6f+s*.45f)*motion+.13f*Mth.sin(t*.095f+s);
                p.tip.zRot=-s*.21f+look*.32f;
            } else {
                p.ear.zRot=s*(broker?.07f:.6f-.32f*flick+.11f*drag-.19f*greet);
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

    @Override public void renderToBuffer(PoseStack ps,VertexConsumer out,int light,int overlay,float r,float g,float b,float a) {
        ps.pushPose();
        ps.scale(.5f,.5f,.5f);
        hips.render(ps,out,light,overlay,r,g,b,a);
        ps.popPose();
    }
}
