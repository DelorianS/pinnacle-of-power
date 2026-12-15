package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.life.Species;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID, bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class InhabitantRenderer extends MobRenderer<Inhabitant,InhabitantRenderer.Rig> {
    private final ResourceLocation[] skins;

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        for (Species k : Species.values()) event.registerEntityRenderer(k.type(), ctx -> new InhabitantRenderer(ctx,k));
    }

    private InhabitantRenderer(EntityRendererProvider.Context context, Species k) {
        super(context,new Rig(k),k.width*.58f);
        skins = new ResourceLocation[k.citizen()?3:1];
        for (int i=0;i<skins.length;i++) skins[i] = ResourceLocation.fromNamespaceAndPath(
                PinnacleOfPower.MODID,"textures/entity/"+k.id+(i==0?"":"_"+i)+".png");
    }

    @Override public ResourceLocation getTextureLocation(Inhabitant local) {
        return skins[Math.floorMod(local.getUUID().hashCode(),skins.length)];
    }
    @Override protected void scale(Inhabitant e, PoseStack pose, float partial) {
        float size = e.kind.scale;
        pose.scale(size,size,size);
    }

    // The skin atlas holds individually textured materials shared by the moving parts.
    private static final int SKIN=0, LIGHT=1, COAT=2, TRIM=3, DARK=4, EYE=5, IVORY=6, METAL=7, STRIPE=8, BLACK=9;

    private static final class Form {
        final CubeListBuilder cubes = CubeListBuilder.create();
        Form box(int material, float x, float y, float z, int w, int h, int d) {
            cubes.texOffs((material%4)*64,(material/4)*32).addBox(x,y,z,w,h,d);
            return this;
        }
        PartDefinition attach(PartDefinition parent,String key,float x,float y,float z) {
            return parent.addOrReplaceChild(key,cubes,PartPose.offset(x,y,z));
        }
    }

    private static void citizen(PartDefinition body, Species k) {
        boolean guide = k == Species.VELI_GUIDE, broker = k == Species.ORRI_BROKER;
        var torso = new Form().box(COAT,-4,0,-2,8,12,4).box(TRIM,-4.5f,0,-2.5f,9,2,5)
                .box(DARK,-4.5f,8,-2.5f,9,2,5).box(METAL,-1,8,-3,2,2,1)
                .box(STRIPE,-3,2,-2.2f,2,6,1);
        if (guide) torso.box(COAT,-4.5f,10,1,9,9,2).box(TRIM,-4.5f,19,1,9,1,2)
                .box(IVORY,1,3,-2.4f,2,1,1);
        if (broker) torso.box(STRIPE,-4.5f,10,-2.5f,9,4,5).box(TRIM,-4.5f,14,-2.5f,9,1,5)
                .box(METAL,2,5,-3,2,3,2);
        if (!guide && !broker) torso.box(DARK,-4,1,2,8,9,4).box(TRIM,-4,2,5.5f,8,2,1)
                .box(METAL,-2,4,5.5f,4,4,1).box(EYE,-1,5,6,2,1,1);
        torso.attach(body,"coat",0,0,0);

        Form skull = new Form().box(SKIN,-4,-8,-4,8,8,8);
        if (guide) {
            skull.box(LIGHT,-1,-10,-2,2,3,8).box(SKIN,-1,-9,6,2,2,3)
                    .box(TRIM,-4.5f,-7,-4.2f,9,1,8).box(LIGHT,-1,-4,-4.4f,2,2,1);
        } else if (broker) {
            skull.box(LIGHT,-4.5f,-9,-3.5f,9,4,7).box(METAL,-4,-9,-4,8,1,8);
        } else {
            skull.box(DARK,-4.5f,-7,-4.4f,9,4,9).box(LIGHT,-2,-3,-6,4,3,3)
                    .box(BLACK,-1,-3,-6.3f,2,1,1).box(TRIM,-4.5f,-1,-4.5f,9,2,9);
        }
        for (int i : new int[]{-1,1}) {
            float x=i*2.45f;
            skull.box(BLACK,x-1.5f,-5.5f,-4.75f,3,2,1).box(EYE,x-1,-5.55f,-4.95f,2,2,1)
                    .box(IVORY,x-.7f,-5.65f,-5.05f,1,1,1);
            if (broker) skull.box(BLACK,x-1,-7.8f,-4.4f,2,2,1).box(EYE,x-.5f,-7.4f,-4.6f,1,1,1);
        }
        var head = skull.attach(body,"head",0,0,0);
        new Form().box(DARK,-1,-.3f,-.3f,2,1,1).attach(head,"jaw",0,-1.45f,guide || broker ? -4 : -6);
        for (int s : new int[]{-1,1}) {
            var ear = new Form();
            if (guide) ear.box(SKIN,-1,-1,0,2,3,7).box(LIGHT,-1,-1,7,2,2,3).box(TRIM,-1.1f,-1.1f,5,2,3,1);
            else if (broker) ear.box(DARK,-.5f,-3,0,1,4,1).box(EYE,-1,-4,-.5f,2,2,2);
            else ear.box(SKIN,-1.5f,-5,-1,3,6,2).box(LIGHT,-1,-4,-1.2f,2,4,1).box(DARK,-1,-6,-1,2,1,2);
            ear.attach(head,"ear"+s,s*(broker?2.6f:4),guide?-5:broker?-8:-6,guide?1:0);
            new Form().box(COAT,-1.5f,0,-1.5f,3,7,3).box(STRIPE,-2,-1.5f,-2,4,3,4)
                    .box(TRIM,-1.5f,7,-1.5f,3,2,3).box(SKIN,-1.5f,9,-1.5f,3,3,3)
                    .attach(body,"arm"+s,s*5.5f,1.5f,0);
            new Form().box(DARK,-1.5f,0,-1.5f,3,8,3).box(METAL,-1.5f,8,-1.5f,3,2,3)
                    .box(BLACK,-1.5f,10,-2.5f,3,2,4).attach(body,"leg"+s,s*1.9f,12,0);
        }
    }

    private static void animal(PartDefinition body, Species k) {
        boolean low = k==Species.CRATER_MITE || k==Species.CINDER_NEWT;
        boolean tall = k==Species.RIME_STRIDER;
        boolean small = k==Species.CANOPY_VIX;
        int y = low ? 17 : tall ? 8 : small ? 13 : 11;
        int width = small ? 7 : low ? 10 : 12, height = low ? 5 : small ? 7 : 9;
        float half = width/2f;
        var torso = new Form().box(SKIN,-half,y,-8,width,height,16)
                .box(LIGHT,1-half,y+height-2,-7,width-2,3,13);
        var skull = new Form().box(SKIN,-3.5f,-3,-4,7,6,6);
        var tail = new Form();
        var ear = new Form();
        switch (k) {
            case DUNE_BELLOW -> {
                torso.box(COAT,-5,y-3,-7,10,4,13).box(STRIPE,-4,y-5,-5,8,3,9);
                for (float x : new float[]{-6.25f,4.25f}) for (int z=-7;z<7;z+=3)
                    torso.box(z%2==0?COAT:STRIPE,x,y+4,z,2,7,3);
                skull.box(LIGHT,-4,-1,-6,8,5,4).box(DARK,-3,0,-7,6,2,2);
                ear.box(IVORY,-1.5f,-1,-2,3,3,6).box(IVORY,-1.5f,1,2,3,4,2)
                        .box(TRIM,-1,4,-2,2,2,5).box(IVORY,-1,2,-3,2,3,2);
            }
            case RIME_STRIDER -> {
                torso.box(LIGHT,-5,2,-10,10,11,6).box(STRIPE,-4,6,-6,8,3,13);
                skull.box(COAT,-3,-1,-7,6,4,4).box(LIGHT,-2,2,-5,4,4,4);
                ear.box(IVORY,-1,-4,-1,2,5,3).box(TRIM,-1,-5,1,2,2,4).box(IVORY,-.5f,-6,4,1,2,3);
                tail.box(SKIN,-2,0,0,4,4,11).box(STRIPE,-1.5f,.5f,11,3,3,6);
            }
            case CANOPY_VIX -> {
                ear.box(SKIN,-1.5f,-6,-1,3,7,2).box(STRIPE,-1,-5,-1.2f,2,5,1).box(TRIM,-1,-7,0,2,3,1);
                torso.box(LIGHT,-4,y-1,-9,8,9,4);
                skull.box(LIGHT,-2,0,-6,4,3,3).box(BLACK,-1,0,-6.5f,2,1,1);
                tail.box(SKIN,-2,-2,0,4,5,5).box(STRIPE,-3,-3,4,6,7,8).box(TRIM,-2,-2,12,4,5,4);
            }
            case IRON_TUSK -> {
                for (int i=0;i<4;i++) torso.box(i%2==0?METAL:COAT,-6.5f,y-2+i*.35f,i*4-8,13,7,4);
                skull.box(METAL,-4,-4,-5,8,3,7).box(COAT,-3,0,-7,6,4,5);
                ear.box(IVORY,-1,2,-8,2,2,8).box(IVORY,-1,-2,-9,2,5,2).box(TRIM,-.5f,-4,-9,1,3,1);
            }
            case CINDER_NEWT -> {
                torso.box(DARK,-4,y-1,-8,8,3,16);
                for(int z=-6;z<8;z+=4) torso.box(EYE,-5.15f,y-.4f,z,10,2,1).box(TRIM,-1,y-3,z,2,3,2);
                skull.box(DARK,-4,-2,-8,8,4,6);
                ear.box(TRIM,-1,-2,0,2,2,6).box(EYE,-1,-1,1,2,1,6);
                tail.box(SKIN,-2,0,0,4,3,7).box(DARK,-1,0,7,2,2,7).box(EYE,-1,0,14,2,2,3);
            }
            case CRATER_MITE -> {
                torso.box(COAT,-6,y-2,-7,12,6,14).box(METAL,-4,y-4,-5,8,4,10)
                        .box(STRIPE,-2,y-5,-3,4,3,6);
                ear.box(METAL,-.5f,-5,-1,1,6,1).box(EYE,-1,-6,-1.5f,2,2,2);
                skull.box(STRIPE,-4,-3,-3,8,2,5);
            }
            case RUST_SAIL -> {
                for(int i=0;i<7;i++) {
                    int fin = 9-Math.abs(i-3)*2;
                    torso.box(STRIPE,-1,y-fin,i*2-7,2,fin,2).box(TRIM,-1,y-fin,i*2-7,2,1,2);
                }
                skull.box(LIGHT,-2,0,-7,4,3,4);
                ear.box(TRIM,-1,-2,0,2,3,7);
                tail.box(SKIN,-2,0,0,4,3,7).box(STRIPE,-1,-1,6,2,4,6);
            }
            default -> throw new IllegalArgumentException(k.id);
        }
        torso.attach(body,"coat",0,0,0);
        for (int s : new int[]{-1,1}) {
            float front = k==Species.CINDER_NEWT ? -8.35f : k==Species.IRON_TUSK ? -5.4f : -4.3f;
            skull.box(BLACK,2.8f*s-1,-2.3f,front,2,2,1).box(EYE,2.8f*s-.5f,-2f,front-.25f,1,1,1);
        }
        var head = skull.attach(body,"head",0,tall?1:y+1,tall?-10:-8);
        new Form().box(DARK,-2,0,-2,4,1,4).attach(head,"jaw",0,k==Species.DUNE_BELLOW?3.45f:2.75f,low?-3:-4);
        if (k==Species.DUNE_BELLOW || k==Species.IRON_TUSK || k==Species.CRATER_MITE)
            tail.box(DARK,-1,0,0,2,2,5).box(STRIPE,-1.5f,0,5,3,3,3);
        tail.attach(body,"tail",0,y+1,7);
        for (int s : new int[]{-1,1}) {
            ear.attach(head,"ear"+s,s*(small?2.5f:4),small?-2:0,0);
            int joint = y+height-3, length = 24-joint;
            for (int i=0;i<(k==Species.CRATER_MITE?3:2);i++) {
                var limb = new Form();
                if (tall && i==0) limb.box(COAT,-1,0,-1,2,4,2).box(DARK,-1,3,-3,2,2,3);
                else limb.box(SKIN,-1.5f,0,-1.5f,3,length-2,3)
                        .box(DARK,-1.5f,length-2,-2.5f,3,2,4);
                limb.attach(body,(i==0?"arm":i==1?"leg":"mid")+s,
                        s*(half-(low?-1:1)),joint,i==0?-5:i==1?tall?1:5:0);
            }
        }
    }

    static final class Rig extends EntityModel<Inhabitant> {
        private final ModelPart body,head,jaw,tail;
        private final ModelPart[] arms=new ModelPart[2],legs=new ModelPart[2],ears=new ModelPart[2],middle=new ModelPart[2];

        Rig(Species k) {
            var mesh = new MeshDefinition();
            var root = mesh.getRoot();
            if (k.citizen()) citizen(root,k); else animal(root,k);
            body = LayerDefinition.create(mesh,256,96).bakeRoot();
            head = body.getChild("head");
            jaw = head.getChild("jaw");
            tail = k.citizen() ? null : body.getChild("tail");
            for (int i=0;i<2;i++) {
                int s=i*2-1;
                arms[i]=body.getChild("arm"+s);
                legs[i]=body.getChild("leg"+s);
                ears[i]=head.getChild("ear"+s);
                if (k==Species.CRATER_MITE) middle[i]=body.getChild("mid"+s);
            }
        }

        @Override public void setupAnim(Inhabitant e,float stride,float amount,float age,float yaw,float pitch) {
            float t=age+e.getId()*3, beat=Mth.cos(stride*.68f)*amount;
            float talk=e.speaking()?1:0;
            boolean citizen=e.kind.citizen();
            body.y=-.15f*Mth.sin(t*.10f)-Math.abs(beat)*.7f;
            head.yRot=yaw*Mth.DEG_TO_RAD*(citizen?.85f:.65f);
            head.xRot=pitch*Mth.DEG_TO_RAD*.7f+.045f*Mth.sin(t*.11f)+talk*.12f*Mth.sin(t*.49f);
            jaw.xRot=talk*(.26f+.23f*Mth.sin(t*.92f));
            if (tail!=null) {
                tail.yRot=Mth.sin(t*.13f)*.27f+beat*.24f;
                tail.xRot=(e.kind==Species.CANOPY_VIX?.75f:-.06f)+Mth.cos(t*.09f)*.1f;
            }
            for (int i=0;i<2;i++) {
                int s=i*2-1;
                legs[i].xRot=s*beat*1.1f;
                arms[i].xRot=-s*beat*(citizen?.83f:1.1f);
                if (middle[i]!=null) middle[i].xRot=s*beat;
                if (citizen) {
                    arms[i].zRot=s*(.07f+Mth.sin(t*.08f)*.04f);
                    if (i==0 && talk>0) {
                        arms[i].xRot=-1.9f;
                        arms[i].zRot=-.45f-.25f*Mth.sin(t*.38f);
                    }
                }
                ears[i].zRot=s*((e.kind==Species.KESH_COURIER||e.kind==Species.CANOPY_VIX?.65f:.14f)
                        +Mth.sin(t*.12f+s)*.06f+talk*.13f*Mth.sin(t*.57f));
                ears[i].xRot=e.kind==Species.VELI_GUIDE ? -.46f+.12f*Mth.sin(t*.11f+s) : .04f*beat;
            }
        }

        @Override public void renderToBuffer(PoseStack ps,VertexConsumer out,int light,int overlay,float r,float g,float b,float a) {
            body.render(ps,out,light,overlay,r,g,b,a);
        }
    }
}
