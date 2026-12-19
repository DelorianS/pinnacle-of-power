package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.mandalore.MandaloreSpirit;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

import static com.pinnacle.pop.mandalore.MandaloreSpirit.Move.*;

/** Joint rotations are relative to the parent. Counter-rotate the spear at the wrist to hold a level point. */
final class MandaloreModel extends DefaultedEntityGeoModel<MandaloreSpirit> {
    MandaloreModel() {
        super(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"mandalore_spirit"));
    }
    private static final int[] SIDES = {1,-1};
    private CoreGeoBone bone(String name) { return getAnimationProcessor().getBone(name); }
    private static float ease(float t) {
        t = Mth.clamp(t,0,1);
        return t*t*(3-2*t);
    }

    @Override public void setCustomAnimations(MandaloreSpirit spirit, long id, AnimationState<MandaloreSpirit> state) {
        super.setCustomAnimations(spirit,id,state);
        var move = spirit.action();
        float t = spirit.elapsed()+state.getPartialTick(), f = t/move.ticks;
        float age = spirit.tickCount+state.getPartialTick();
        float breath = Mth.sin(age*.108f);
        float gait = move==HUNT ? Mth.sin(t*.54f)*Mth.sin(f*Mth.PI) : 0;
        float rise = move==RISE ? 1-ease(f*1.5f) : 0;
        float guard = move==GUARD ? ease(t/5) : 0;
        float stagger = move==EXPOSED ? Mth.sin(f*Mth.PI) : 0;
        float charge = move==AIM ? ease(t/8) : 0;
        float thrust = move==LUNGE ? 1 : 0;
        float smash = move==WAVE ? 1-ease(f*1.5f) : 0;
        float lift = move==LIFT ? ease(f*1.8f) : move==FURY ? Mth.sin(f*Mth.PI) : 0;
        float shot = move==VOLLEY ? ease(t/5) : 0;
        float cut = move==CLEAVE || move==COUNTER ? ease(f*3)-2*ease((f-.62f)/.38f) : 0;
        float reset = move==RECOVER ? 1-ease(t/8) : 0;

        bone("root").setPosY(.25f*breath+.7f*Math.abs(gait)-3*rise-1.6f*smash);
        float lean = -.14f-.28f*charge-.33f*thrust-.53f*smash+.21f*lift-.6f*stagger-.46f*rise;
        float twist = -.25f-.13f*gait-.64f*cut-.32f*charge+.37f*thrust+.35f*guard+.43f*reset;
        bone("body").setRotX(lean);
        bone("body").setRotY(twist);
        bone("body").setRotZ(.17f*stagger);
        bone("mask").setRotX(-lean*.74f-.5f*stagger-.41f*rise+.035f*breath);
        bone("mask").setRotY(-twist*.78f);
        for (int sign : SIDES) {
            String side = sign==1 ? "right" : "left";
            float stride = gait*sign;
            bone(side+"Leg").setRotX(.12f+.55f*stride+sign*(.16f+.45f*thrust+.42f*rise));
            bone(side+"Leg").setRotZ(sign*.16f);
            bone(side+"Shin").setRotX(-.21f-.55f*Math.max(0,-stride)-.5f*rise);
            bone(side+"Sash").setRotX(.25f-lean+.24f*stride+.09f*Mth.sin(age*.17f+sign));
        }
        float arm = .08f-.22f*gait-.73f*charge+1.63f*thrust+2.2f*lift+.72f*smash+.54f*Math.abs(cut);
        float elbow = .58f+.07f*breath+.4f*charge-.36f*thrust+.18f*lift;
        bone("rightArm").setRotX(arm);
        bone("rightArm").setRotZ(.13f+.4f*Math.abs(cut));
        bone("rightFore").setRotX(elbow);
        bone("spear").setRotX(-arm-elbow-lean+.48f+.05f*breath-.46f*thrust-.61f*charge-.79f*smash+.98f*lift);
        bone("spear").setRotY(-.42f*cut+.18f*guard);
        float upper = .24f+.21f*gait+.51f*guard+.89f*shot-.46f*thrust;
        float lower = .64f+.37f*guard+.27f*lift;
        bone("leftArm").setRotX(upper);
        bone("leftArm").setRotZ(-.24f+.65f*guard);
        bone("leftFore").setRotX(lower);
        bone("brace").setRotX(-lean-upper-lower);
        bone("shield").setRotY(-.62f-1.08f*guard);

        for (int i=-2;i<=2;i++) {
            float wind = age*.16f+i*.48f;
            bone("cape"+i).setRotX(-.42f-lean*.6f-.09f*Mth.sin(wind)-.64f*thrust-.24f*lift);
            bone("cape"+i).setRotZ(i*.067f);
            bone("tail"+i).setRotX(.08f-.17f*Mth.sin(wind-1.15f)-.31f*thrust);
            bone("tail"+i).setRotZ(.07f*Mth.sin(wind-.74f));
        }
    }
}
