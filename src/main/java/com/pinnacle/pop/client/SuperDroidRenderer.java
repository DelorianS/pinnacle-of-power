package com.pinnacle.pop.client;

import com.pinnacle.pop.entity.SuperBattleDroid;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public final class SuperDroidRenderer extends GeoEntityRenderer<SuperBattleDroid> {
    public SuperDroidRenderer(EntityRendererProvider.Context context) {
        super(context,new Frame());
        shadowRadius=.58f;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    static final class Frame extends DefaultedEntityGeoModel<SuperBattleDroid> {
        Frame() { super(ResourceLocation.fromNamespaceAndPath("pinnacleofpower","b2")); }

        @Override public void setCustomAnimations(SuperBattleDroid droid,long id,AnimationState<SuperBattleDroid> state) {
            super.setCustomAnimations(droid,id,state);
            var rig=getAnimationProcessor();
            var torso=rig.getBone("torso");
            var head=rig.getBone("head");
            var arm=rig.getBone("arm_r");
            var forearm=rig.getBone("forearm_r");
            var pelvis=rig.getBone("pelvis");
            EntityModelData data=state.getData(DataTickets.ENTITY_MODEL_DATA);
            float yaw=data==null ? 0 : Mth.clamp(data.netHeadYaw(),-48,48)*Mth.DEG_TO_RAD;
            float pitch=data==null ? 0 : Mth.clamp(data.headPitch(),-42,42)*Mth.DEG_TO_RAD;
            float t=droid.sinceShot(state.getPartialTick());
            // The barrel stops first. The shoulder takes the load and settles before shot two.
            float kick=t<6 ? Mth.sin(Math.min(t,1)*Mth.HALF_PI)*(float)Math.exp(-.69f*Math.max(0,t-1)) : 0;
            float load=t<6 ? Mth.sin(t*Mth.PI/6)*(1-t/6) : 0;
            float stride=droid.isPassenger() || !droid.onGround() ? 0 : Mth.clamp(state.getLimbSwingAmount()*1.4f,0,1);
            float phase=state.getLimbSwing()*.54f;
            float weight=stride*Mth.sin(phase);
            float drop=.42f+stride*(.48f+.38f*Mth.cos(2*phase))+.55f*load;
            pelvis.setPosY(-drop);
            pelvis.setPosX(.72f*weight);
            torso.setRotY(torso.getRotY()+yaw*.35f+.08f*load-.075f*weight);
            torso.setRotX(torso.getRotX()+.065f*load-.07f*stride);
            head.setRotY(head.getRotY()+yaw*.65f);
            head.setRotX(head.getRotX()-pitch-.07f*load);
            float raised=Mth.clamp(arm.getRotX()/1.32f,0,1);
            arm.setRotX(arm.getRotX()-raised*pitch+.095f*kick);
            arm.setRotY(raised*(yaw*.65f-.09f*load));
            forearm.setRotX(forearm.getRotX()+.085f*kick);
            forearm.setPosY(.85f*kick);
            var free=rig.getBone("arm_l");
            free.setRotX(free.getRotX()+.32f*stride*Mth.cos(phase));
            for (int side=-1;side<=1;side+=2) {
                String suffix=side==1 ? "_r" : "_l";
                float lift=stride*Math.max(0,side*Mth.sin(phase));
                float z=side*(.65f+stride*4.15f*Mth.cos(phase));
                float y=14-drop-2.6f*lift;
                float knee=2*(float)Math.acos(Mth.clamp(Mth.sqrt(y*y+z*z)/14,0,1));
                float upper=(float)Math.atan2(z,y)+knee*.5f;
                var thigh=rig.getBone("thigh"+suffix);
                thigh.setRotX(upper);
                thigh.setRotZ(side*.09f-.05f*weight);
                rig.getBone("shin"+suffix).setRotX(-knee);
                var foot=rig.getBone("foot"+suffix);
                foot.setRotX(knee-upper-.2f*lift);
                foot.setRotZ(-thigh.getRotZ());
            }
        }
    }
}
