package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.life.LakeTern;
import com.pinnacle.pop.registry.ModEntities;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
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
public final class InhabitantRenderer extends MobRenderer<Inhabitant,EntityModel<Inhabitant>> {
    private final ResourceLocation[] skins;

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.LAKE_TERN.get(),ctx ->
                new GeoEntityRenderer<LakeTern>(ctx,new DefaultedEntityGeoModel<>(
                        ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"lake_tern"))));
        event.registerEntityRenderer(com.pinnacle.pop.registry.ModEntities.JABBA.get(),JabbaRenderer::new);
        event.registerEntityRenderer(com.pinnacle.pop.registry.ModEntities.BOUNTY_ACTOR.get(),BountyRenderer::new);
        for (Species k : Species.values()) event.registerEntityRenderer(k.type(), ctx -> new InhabitantRenderer(ctx,k));
    }

    @SubscribeEvent public static void reload(EntityRenderersEvent.AddLayers event) {
        HumanRenderer.reload(event.getContext());
    }

    private InhabitantRenderer(EntityRendererProvider.Context context, Species k) {
        super(context,k.citizen() ? new CitizenModel<>(k) : new Rig(k),k.width*.58f);
        skins = new ResourceLocation[k.citizen()?6:3];
        for (int i=0;i<skins.length;i++) skins[i] = ResourceLocation.fromNamespaceAndPath(
                PinnacleOfPower.MODID,"textures/entity/"+k.id+(i==0?"":"_"+i)+".png");
    }

    @Override public ResourceLocation getTextureLocation(Inhabitant local) {
        return skins[local.variant()];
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
                else limb.box(SKIN,-1.5f,0,-1.5f,3,length-1,3);
                var jointPart=limb.attach(body,(i==0?"arm":i==1?"leg":"mid")+s,
                        s*(half-(low?-1:1)),joint,i==0?-5:i==1?tall?1:5:0);
                if (!tall || i!=0) new Form().box(DARK,-1.5f,0,-2.5f,3,2,4)
                        .attach(jointPart,"paw",0,length-2,0);
            }
        }
    }

    static final class Rig extends EntityModel<Inhabitant> {
        private final ModelPart body,head,jaw,tail;
        private final ModelPart[] arms=new ModelPart[2],legs=new ModelPart[2],ears=new ModelPart[2],middle=new ModelPart[2];

        Rig(Species k) {
            var mesh = new MeshDefinition();
            var root = mesh.getRoot();
            animal(root,k);
            body = LayerDefinition.create(mesh,256,96).bakeRoot();
            head = body.getChild("head");
            jaw = head.getChild("jaw");
            tail = body.getChild("tail");
            for (int i=0;i<2;i++) {
                int s=i*2-1;
                arms[i]=body.getChild("arm"+s);
                legs[i]=body.getChild("leg"+s);
                ears[i]=head.getChild("ear"+s);
                if (k==Species.CRATER_MITE) middle[i]=body.getChild("mid"+s);
            }
        }

        private void plant(Inhabitant actor, GroundStride gait, ModelPart leg, int index, float offset) {
            var paw=leg.getChild("paw");
            var rest=leg.getInitialPose();
            float length=22-rest.y;
            var foot=gait.foot(actor,index,offset,rest.x,rest.z,Math.min(2.1f,.41f*length+.45f));
            float c=Mth.cos(body.yRot), s=Mth.sin(body.yRot);
            float x=rest.x+foot.lateral, z=rest.z+foot.back;
            float dx=c*x-s*z-rest.x, dz=s*x+c*z-rest.z;
            float drop=Math.max(.3f,length-body.y-foot.lift);
            // Keep the pads horizontal, with a small amount of shoulder travel under the coat.
            leg.zRot=(float)Math.atan2(-dx,drop);
            leg.xRot=(float)Math.atan2(dz,Math.hypot(drop,dx));
            float distance=Mth.sqrt(drop*drop+dx*dx+dz*dz);
            float ratio=Math.min(1,length/distance);
            leg.x=rest.x+dx*(1-ratio);
            leg.y=rest.y+drop*(1-ratio);
            leg.z=rest.z+dz*(1-ratio);
            leg.yScale=distance*ratio/length;
            paw.yScale=1/leg.yScale;
            paw.xRot=-leg.xRot+.45f*foot.roll;
            paw.zRot=-leg.zRot;
            paw.yRot=-body.yRot;
        }

        @Override public void setupAnim(Inhabitant e,float stride,float amount,float age,float yaw,float pitch) {
            float t=age+(e.getUUID().hashCode() & 1023);
            float talk=e.voiceEnvelope(age);
            boolean small=e.kind==Species.CANOPY_VIX;
            boolean heavy=e.kind==Species.DUNE_BELLOW || e.kind==Species.IRON_TUSK;
            boolean low=e.kind==Species.CRATER_MITE || e.kind==Species.CINDER_NEWT;
            boolean tall=e.kind==Species.RIME_STRIDER;
            var gait=GroundStride.sample(e,age-e.tickCount,16/e.kind.scale,low?7:tall?16:heavy?13:11);
            float weight=gait.motion;
            float beat=gait.beat;
            float breath=Mth.sin(t*(small?.21f:.105f));
            float idle=Math.max(0,Mth.sin(t*.074f)-.53f)*(1-weight)*(1-talk);
            body.y=-.06f*breath+gait.compression*(low?.21f:heavy?.43f:.64f);
            body.yRot=beat*(low?.105f:.046f);
            head.yRot=Mth.clamp(yaw*Mth.DEG_TO_RAD,-.85f,.85f)*.7f-body.yRot+.16f*idle;
            head.zRot=idle*(small?.66f:.16f);
            head.xRot=pitch*Mth.DEG_TO_RAD*.58f+.045f*breath-talk*.18f
                    +idle*(heavy?.93f:.28f)+.09f*beat;
            jaw.xRot=talk*(.31f+.24f*Mth.sin(t*.92f));
            tail.yRot=Mth.sin(t*(small?.24f:.13f))*(heavy?.19f:.36f)+beat*.27f;
            tail.xRot=(small?.75f:-.06f)+Mth.cos(t*.09f)*.1f-.15f*beat;
            for (int i=0;i<2;i++) {
                int s=i*2-1;
                float offset=i*.5f;
                if (tall) arms[i].xRot=-s*.36f*beat;
                else plant(e,gait,arms[i],2+i,offset+.5f);
                // Six legs form two opposing tripods. Four legs transition from a walk to a diagonal trot.
                if (middle[i]!=null) plant(e,gait,middle[i],4+i,offset);
                plant(e,gait,legs[i],i,offset+(middle[i]!=null?.5f:tall?0:.14f*(1-gait.run)));
                float flick=Math.max(0,Mth.sin(t*.27f+i*2)-.72f);
                ears[i].zRot=s*((small?.65f:.14f)+Mth.sin(t*.12f+s)*.05f
                        +(small||low?flick*.86f:0)+talk*.13f*Mth.sin(t*.57f));
                ears[i].xRot=.07f*beat;
            }
        }

        @Override public void renderToBuffer(PoseStack ps,VertexConsumer out,int light,int overlay,float r,float g,float b,float a) {
            body.render(ps,out,light,overlay,r,g,b,a);
        }
    }
}
