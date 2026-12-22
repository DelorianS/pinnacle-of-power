package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.fleet.CloneCrew;
import com.pinnacle.pop.fleet.FieldClone;
import net.minecraft.world.entity.PathfinderMob;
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

public final class CloneCrewRenderer extends MobRenderer<CloneCrew, CloneCrewRenderer.CrewModel<CloneCrew>> {
    private static final ResourceLocation BRIDGE = uniform("bridge"), MARSHAL = uniform("marshal"), DECK = uniform("deck");

    @Override public boolean shouldRender(CloneCrew entity, net.minecraft.client.renderer.culling.Frustum frustum,
                                          double x,double y,double z) {
        return !DeckView.hiddenHangar(entity,x,y,z) && super.shouldRender(entity,frustum,x,y,z);
    }

    static ResourceLocation uniform(String name) {
        return ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "textures/entity/clone_" + name + ".png");
    }

    public CloneCrewRenderer(EntityRendererProvider.Context context) {
        super(context, new CrewModel<>(), .39f);
    }

    @Override public ResourceLocation getTextureLocation(CloneCrew trooper) {
        return trooper.bridge() ? BRIDGE : trooper.marshal() ? MARSHAL : DECK;
    }

    /** Two texture pixels per vanilla model unit. Armor is attached to its moving joint. */
    static final class CrewModel<T extends PathfinderMob> extends EntityModel<T> {
        private static final int SHELL=0, EDGE=1, JOINT=2, INSET=3, GLASS=4, PAINT=5, LAMP=6,
                METAL=7, DARK=8, MARK=9, RIM=10, AMBER=11;
        private final ModelPart pelvis, torso, head, comms, collar, pack, carbine;
        private final Limb[] limbs = new Limb[2];

        private static final class Parts {
            final CubeListBuilder cubes = CubeListBuilder.create();

            Parts plate(int material, float x, float y, float z, int w, int h, int d) {
                return skin(material%4*64, material/4*24, x, y, z, w, h, d);
            }

            Parts skin(int u, int v, float x, float y, float z, int w, int h, int d) {
                cubes.texOffs(u,v).addBox(x,y,z,w,h,d);
                return this;
            }

            PartDefinition mount(PartDefinition parent, String name, float x, float y, float z) {
                return parent.addOrReplaceChild(name, cubes, PartPose.offset(x,y,z));
            }
        }

        private static final class Limb {
            final ModelPart arm, elbow, glove, thigh, knee, foot;
            Limb(ModelPart pelvis, ModelPart torso, int side) {
                arm = torso.getChild("arm"+side);
                elbow = arm.getChild("elbow");
                glove = elbow.getChild("glove");
                thigh = pelvis.getChild("thigh"+side);
                knee = thigh.getChild("knee");
                foot = knee.getChild("foot");
            }
        }

        CrewModel() {
            MeshDefinition mesh = new MeshDefinition();
            var hips = new Parts()
                    .plate(JOINT,-7,-4,-4,14,6,8)
                    .plate(EDGE,-4,-2,-4.4f,8,4,3)
                    .skin(0,112,-8,-5,-4.5f,16,4,9)
                    .plate(METAL,-2,-5.2f,-5.2f,4,4,1)
                    .plate(INSET,-1,-4,-5.5f,2,2,1)
                    .plate(EDGE,-5,-5.5f,4,10,4,3)
                    .mount(mesh.getRoot(),"pelvis",0,25,0);
            var body = new Parts()
                    .plate(JOINT,-7,-19,-4,14,16,8)
                    .plate(JOINT,-5,-23,-3,10,6,6)
                    .skin(0,144,-7.5f,-12,-4.35f,15,8,9)
                    .skin(128,80,-8,-20,-4.65f,16,10,9)
                    .plate(EDGE,-6,-10.4f,-4.85f,12,1,1)
                    .plate(SHELL,-3,-10.3f,-5,6,2,1)
                    .plate(SHELL,-4,-19.8f,3.8f,8,10,2)
                    .mount(hips,"torso",0,-1,0);
            new Parts()
                    .skin(192,80,-7,-19,4.5f,14,11,5)
                    .plate(INSET,-5,-18,9,10,4,1)
                    .plate(METAL,-4,-17,9.4f,8,2,1)
                    .plate(LAMP,-3,-17,9.6f,3,1,1)
                    .plate(AMBER,2,-17,9.6f,1,1,1)
                    .mount(body,"pack",0,0,0);
            new Parts()
                    .plate(DARK,-13,-21,-5,15,2,10)
                    .plate(PAINT,-14,-21.4f,-5.35f,13,2,11)
                    .plate(MARK,-13,-21.55f,-5.44f,11,1,11)
                    .plate(PAINT,-7,-20,-5.12f,4,3,1)
                    .mount(body,"collar",0,0,0);

            var bucket = new Parts()
                    .skin(0,80,-8,-14,-7.5f,16,14,15)
                    .skin(64,80,-7,-15.5f,-6.5f,14,2,13)
                    .plate(PAINT,-1,-16.2f,-7,2,2,14)
                    .plate(EDGE,-8.5f,-10.45f,-8,17,1,16)
                    .plate(DARK,-7,-9.55f,-8.4f,14,3,1)
                    .plate(GLASS,-6,-9.35f,-8.65f,12,2,1)
                    .plate(DARK,-2,-8,-8.45f,4,5,1)
                    .plate(GLASS,-1,-7.8f,-8.63f,2,4,1)
                    .skin(64,96,-5,-3.3f,-9,10,4,3);
            for (int side : new int[]{-1,1}) {
                bucket.plate(SHELL,side*5-3,-6.5f,-8.1f,6,3,3)
                        .plate(EDGE,side*6-2,-4.5f,-8.6f,4,4,5)
                        .plate(INSET,side*4-1,-2.6f,-9.3f,2,2,1)
                        .plate(METAL,side*8-1,-9.3f,-2,2,6,5)
                        .plate(SHELL,side*8.25f-1,-9,-1,2,4,3)
                        .plate(PAINT,side*8.4f-1,-7,-1,2,1,3);
                joints(hips, body, side);
            }
            var helmet = bucket.mount(body,"head",0,-21.5f,0);
            new Parts()
                    .plate(METAL,-.5f,-10,0,1,10,1)
                    .plate(INSET,-1,-10,-2,2,3,4)
                    .plate(LAMP,-.5f,-9,-2.2f,1,1,1)
                    .mount(helmet,"comms",-9,-7,0);

            var grip=body.getChild("arm-1").getChild("elbow").getChild("glove");
            new Parts()
                    .plate(DARK,-2,-3,-4,4,14,4)
                    .plate(METAL,-1.5f,10,-3.5f,3,9,3)
                    .plate(INSET,-2,15,-4,4,3,4)
                    .plate(LAMP,-1,19,-3,2,1,2)
                    .plate(JOINT,-1,0,-5,2,5,1)
                    .plate(METAL,-1.5f,-1,-7,3,7,2)
                    .plate(LAMP,-1,4,-7.1f,2,1,1)
                    .plate(PAINT,1.1f,3,-4.1f,1,5,2)
                    .mount(grip,"carbine",0,1,0);
            pelvis = LayerDefinition.create(mesh,256,176).bakeRoot().getChild("pelvis");
            torso = pelvis.getChild("torso");
            carbine=torso.getChild("arm-1").getChild("elbow").getChild("glove").getChild("carbine");
            carbine.visible=false;
            head = torso.getChild("head");
            comms = head.getChild("comms");
            collar = torso.getChild("collar");
            pack = torso.getChild("pack");
            for (int i=0;i<2;i++) limbs[i] = new Limb(pelvis,torso,2*i-1);
        }

        private static void joints(PartDefinition hips, PartDefinition body, int side) {
            new Parts()
                    .plate(METAL,-2,-2,-1.5f,4,5,4)
                    .plate(EDGE,-2,-2,-2,4,2,4)
                    .mount(hips,"pouch"+side,side*6.5f,-3,-4);
            var arm = new Parts()
                    .plate(JOINT,-2.5f,-2,-2.5f,5,13,5)
                    .plate(SHELL,-3,2,-3,6,6,6)
                    .skin(64,112,-4,-3,-4.5f,8,6,9)
                    .mount(body,"arm"+side,side*11.5f,-16.5f,0);
            var cuff = new Parts()
                    .skin(192,112,-3.5f,.35f,-3.5f,7,8,7)
                    .plate(METAL,-3,8,-3,6,1,6);
            if (side>0) cuff.plate(INSET,-3,2,-4.35f,6,4,1)
                    .plate(LAMP,-2,2.7f,-4.5f,3,2,1)
                    .plate(AMBER,1,3.7f,-4.5f,1,1,1);
            var forearm = cuff.mount(arm,"elbow",0,9.5f,0);
            new Parts()
                    .plate(JOINT,-2.5f,0,-2.5f,5,5,5)
                    .plate(SHELL,side*2.2f-.5f,.35f,-2,1,3,4)
                    .plate(DARK,-side*2.25f-1,.25f,-3,2,3,2)
                    .mount(forearm,"glove",0,8,0);
            var leg = new Parts()
                    .plate(JOINT,-3,-1,-3,6,13,6)
                    .skin(160,112,-3.5f,1,-3.5f,7,8,7)
                    .mount(hips,"thigh"+side,side*3.95f,0,0);
            var shin = new Parts()
                    .skin(128,112,-3.5f,1,-3.5f,7,9,7)
                    .plate(EDGE,-3,-1.5f,-4,6,5,2)
                    .plate(SHELL,-2.5f,-1.75f,-4.5f,5,4,2)
                    .mount(leg,"knee",0,10,0);
            new Parts()
                    .skin(64,144,-3.5f,-.6f,-6,7,3,10)
                    .plate(INSET,-3.5f,2,-6,7,1,10)
                    .mount(shin,"foot",0,10,0);
        }

        @Override public void setupAnim(T trooper, float stride, float amount, float age, float yaw, float pitch) {
            if(trooper instanceof com.pinnacle.pop.law.Constable guard) {
                patrol(guard,age,guard.getId(),stride,amount,yaw,pitch,guard.isAggressive(),
                        guard.isAggressive() ? Mth.sin(guard.attackAnim*Mth.PI) : 0);
                return;
            }
            if(trooper instanceof com.pinnacle.pop.campaigns.FrontTrooper soldier) {
                patrol(soldier,age,soldier.getId(),stride,amount,yaw,pitch,soldier.isAggressive(),
                        soldier.isAggressive() ? Mth.sin(soldier.attackAnim*Mth.PI) : 0);
                return;
            }
            if(trooper instanceof FieldClone field) {
                float recoil=field.isAggressive() ? Mth.sin(field.attackAnim*Mth.PI) : 0;
                patrol(field,age,field.slot(),stride,amount,yaw,pitch,field.isAggressive(),recoil);
                return;
            }
            CloneCrew crew=(CloneCrew)trooper;
            boolean bridge = crew.bridge();
            float t = age + (crew.getId()*29 & 1023);
            float phase = stride*.72f;
            float walk = Mth.clamp(amount*1.48f,0,1);
            float gait = Mth.cos(phase)*walk, quiet = 1-walk;
            float salute = crew.salute(age);
            float breath = Mth.sin(t*.107f), shift = Mth.sin(t*.051f)*quiet;
            float inspect = pulse(t,bridge ? 123 : 201,45)*quiet*(1-salute);
            float cue = crew.marshal() ? pulse(t,163,49)*quiet*(1-salute) : 0;
            float look = Mth.clamp(yaw*Mth.DEG_TO_RAD,-1.27f,1.27f);
            collar.visible = bridge;
            pack.visible = !bridge;
            comms.visible = bridge || crew.marshal();

            pelvis.y = 25.09f + .96f*gait*gait + .056f*breath;
            pelvis.x = .46f*shift + .6f*walk*Mth.sin(phase);
            pelvis.yRot = .115f*gait;
            torso.xRot = .03f+.013f*breath+.075f*walk+.06f*inspect-.04f*salute;
            torso.yRot = .21f*look-.24f*gait+.04f*shift-.19f*inspect;
            torso.zRot = .028f*shift-.035f*walk*Mth.sin(phase);
            head.yRot = look*.79f+.12f*gait-.11f*inspect;
            head.xRot = Mth.clamp(pitch*Mth.DEG_TO_RAD,-.53f,.58f)-torso.xRot+
                    .02f*breath+.42f*inspect+.06f*salute*Mth.sin(age*.41f);
            head.zRot = -.65f*torso.zRot + .021f*Mth.sin(t*.078f);
            comms.xRot = -.08f-.28f*inspect;

            for (int i=0;i<2;i++) {
                Limb limb = limbs[i];
                int side = 2*i-1;
                float lift = Math.max(0,side*Mth.sin(phase))*walk;
                float z = side*(6.2f*gait + .85f*quiet);
                float y = 45-pelvis.y-3.6f*lift;
                // Equal length links. Plant the heel while the opposite knee bends.
                float knee = 2*(float)Math.acos(Mth.clamp(Mth.sqrt(y*y+z*z)/20,0,1));
                limb.thigh.xRot = (float)Math.atan2(z,y) - knee*.5f;
                limb.thigh.zRot = (pelvis.x-side*.78f)/20;
                limb.knee.xRot = knee;
                limb.foot.xRot = lift*.31f-limb.thigh.xRot-knee;
                limb.foot.zRot = -limb.thigh.zRot;
                limb.foot.yRot = -side*.1f-pelvis.yRot;

                // Bridge crew read the wrist panel. Deck marshals wave fighters into the lane.
                float raise = side<0 ? salute : inspect;
                float wave = Mth.sin(t*.34f)*cue;
                limb.arm.xRot = Mth.lerp(raise,.12f-.62f*side*gait+.018f*breath,side<0 ? -1.8f : -.45f)-.93f*cue;
                limb.arm.zRot = -side*(.105f+.025f*shift+.245f*raise+cue*.94f);
                limb.arm.yRot = -side*(.04f+.31f*raise);
                limb.elbow.xRot = -.29f-.23f*Math.max(0,side*gait)-raise*(side<0 ? .96f : 1.58f)
                        -.61f*cue-.29f*wave;
                limb.elbow.yRot = side<0 ? .08f : .68f*inspect;
                limb.glove.xRot = -.06f+.17f*cue;
                limb.glove.zRot = -.12f*side+.27f*wave+.21f*raise;
            }
        }

        public void ride(float age,int seat) {
            patrol(null,age,seat,0,0,0,0,false,0);
        }

        // Feet and leg segments use double-resolution model units. Probe the near
        // surface at the actual stride offset and ignore drops beyond knee reach.
        private float ground(PathfinderMob actor,int side,float forward) {
            if (actor == null || !actor.onGround() || actor.isPassenger()) return 0;
            float yaw = actor.yBodyRot * Mth.DEG_TO_RAD;
            float lateral = side * .18f;
            var foot = actor.position().add(-lateral*Mth.cos(yaw)-forward*Mth.sin(yaw), 0,
                    -lateral*Mth.sin(yaw)+forward*Mth.cos(yaw));
            var hit = actor.level().clip(new net.minecraft.world.level.ClipContext(
                    foot.add(0,.53,0), foot.add(0,-.4,0),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE,actor));
            if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) return 0;
            return Mth.clamp((float)(hit.getLocation().y-foot.y)*32,-4,11);
        }

        private void patrol(PathfinderMob actor,float age,int slot,float stride,float amount,float yaw,float pitch,
                            boolean aiming,float recoil) {
            float beat=age+slot*43;
            float gait=Mth.cos(stride*.72f)*Math.min(1,amount*1.4f);
            float breath=.02f*Mth.sin(beat*.12f);
            float turn=Mth.clamp(yaw*Mth.DEG_TO_RAD,-1.1f,1.1f);
            float tilt=Mth.clamp(pitch*Mth.DEG_TO_RAD,-.6f,.6f);
            pack.visible=carbine.visible=true;
            collar.visible=comms.visible=slot%2==0;
            float step = 6.4f*gait + 1.6f;
            float right = ground(actor,-1,step/32);
            float left = ground(actor,1,-step/32);
            float stance = aiming ? 1.65f : 0;
            pelvis.y = 25.5f + stance + gait*gait + breath*2 - Math.min(right,left);
            pelvis.yRot=.08f*gait;
            torso.yRot=turn*.65f-pelvis.yRot;
            torso.xRot=.11f+breath+(aiming ? tilt*.7f : 0)-recoil*.06f;
            head.xRot=tilt-torso.xRot;
            head.yRot=turn*.35f;
            for(int i=0;i<2;i++) {
                var limb=limbs[i];
                int side=2*i-1;
                float lift=Math.max(0,side*Mth.sin(stride*.72f))*amount;
                // Solve two ten-unit links, keeping the sole level on contact.
                float heel = i==0 ? right : left;
                float height = 45 - pelvis.y - heel - 4*lift;
                float reach = Mth.sqrt(height*height + step*step);
                float bend = 2*(float)Math.acos(Mth.clamp(reach/20,.22f,1));
                limb.thigh.xRot=(float)Math.atan2(side*step,height)-bend*.5f;
                limb.thigh.zRot=-side*.09f;
                limb.knee.xRot=bend;
                limb.foot.xRot=-limb.thigh.xRot-limb.knee.xRot+.3f*lift;
                limb.foot.yRot=-side*.14f;

                // Brace the forward hand while the firing shoulder takes the kick.
                limb.arm.xRot=(i==0 ? -.32f : -.82f)-(aiming ? .39f : 0)+.035f*gait;
                limb.arm.zRot=side*(i==0 ? .34f : .56f);
                limb.arm.yRot=side*(i==0 ? .22f : .65f);
                limb.elbow.xRot=(aiming ? -1.78f : -1.23f)-limb.arm.xRot-.13f*recoil;
                limb.elbow.yRot=i==0 ? .1f : .8f;
                limb.glove.zRot=-limb.arm.zRot;
            }
        }

        private static float pulse(float age, int period, int length) {
            float t = age%period;
            if (t>=length) return 0;
            float x = Mth.sin(Mth.PI*t/length);
            return x*x;
        }

        @Override public void renderToBuffer(PoseStack pose, VertexConsumer out, int light, int overlay,
                                             float r, float g, float b, float a) {
            pose.pushPose();
            pose.scale(.5f,.5f,.5f);
            pelvis.render(pose,out,light,overlay,r,g,b,a);
            pose.popPose();
        }
    }
}
