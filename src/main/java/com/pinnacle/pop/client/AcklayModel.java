package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.geonosis.Acklay;
import com.pinnacle.pop.geonosis.Acklay.Move;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/** Alternating tripod gait with a two-link solve for each foot. Never store pose state on the shared model. */
public final class AcklayModel extends DefaultedEntityGeoModel<Acklay> {
    private static final float[] OUT = {29,44,32}, Z = {-32,2,31};
    private static final String[] LEGS = {"l0","l1","l2","r0","r1","r2"};

    AcklayModel() { super(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "acklay")); }

    private CoreGeoBone bone(String name) { return getAnimationProcessor().getBone(name); }

    private static float ease(float f) {
        f = Mth.clamp(f, 0, 1);
        return f*f*(3-2*f);
    }

    @Override public void setCustomAnimations(Acklay beast, long id, AnimationState<Acklay> state) {
        super.setCustomAnimations(beast,id,state);
        float partial = state.getPartialTick();
        float age = beast.tickCount+partial;
        float phase = Mth.lerp(partial, beast.previousStride, beast.stride);
        float speed = Mth.lerp(partial, beast.previousSpeed, beast.speed);
        Move move = beast.action();
        float time = beast.elapsed()+partial;
        float progress = time / Math.max(1,move.ticks);
        float brace = move == Move.BRACE ? ease(progress*2) : move == Move.RUSH ? 1 : 0;
        float rear = move == Move.REAR ? ease(progress*2)*(1-ease((progress-.85f)/.15f)) : 0;
        float impact = move == Move.WAVE ? 1-ease(progress*2) : 0;
        float stun = move == Move.STUN ? ease(time/4)*(1-ease((progress-.8f)*5)) : 0;
        float roar = move == Move.ROAR ? Mth.sin(Mth.PI*progress) : 0;
        float wind = move == Move.RAKE ? ease(progress*2.2f)*(1-ease((progress-.72f)*4)) : 0;
        float cut = move == Move.RAKE ? Mth.sin(ease((progress-.72f)*3.6f)*Mth.PI) : 0;
        float roll = Mth.sin(phase*Mth.TWO_PI)*speed;
        float breath = Mth.sin(age*.105f);
        float lift = .68f*breath + 1.35f*speed*Mth.sin(phase*Mth.TWO_PI*2)
                - 5*brace + 5*rear - 6*impact - 10*stun + 2*roar;
        bone("root").setPosY(lift);
        bone("thorax").setRotZ(.046f*roll + .08f*stun);
        bone("thorax").setRotX(.35f*rear + .11f*roar - .13f*brace - .2f*stun);
        var data = state.getData(DataTickets.ENTITY_MODEL_DATA);
        float aim = data == null ? 0 : Mth.clamp(data.netHeadYaw(),-45,45)*Mth.DEG_TO_RAD;
        bone("neck").setRotY(aim*.6f+.05f*roll+.32f*wind-.45f*cut);
        bone("neck").setRotX(.04f*breath - .4f*brace - .57f*stun + .28f*roar - .26f*cut);
        bone("skull").setRotX(-.10f+.04f*Mth.sin(age*.105f-.9f)+.17f*roar+.16f*brace);
        bone("skull").setRotZ(.05f*Mth.sin(age*.072f) + .22f*stun);
        bone("jaw").setRotX(-.13f-.065f*breath-.56f*roar-.44f*rear-.25f*wind-.22f*brace);
        for (int n=0; n<6; n++) {
            int i = n%3;
            // Bedrock's positive X is mirrored when GeckoLib bakes the cubes.
            int side = n<3 ? 1 : -1;
            float f = Mth.frac(phase+(n%2)*.5f);
            // During stance the foot travels back exactly as fast as the body travels forward.
            float sweep = f < .6f ? f-.3f : .3f-.6f*ease((f-.6f)/.4f);
            float step = f < .6f ? 0 : Mth.sin((f-.6f)/.4f*Mth.PI);
            float x = OUT[i]+step*speed*2;
            float z = Z[i]+sweep*43.2f*speed;
            float height = step*speed*9;
            if (i == 0) {
                height += 30*rear + 23*wind + 9*cut + 3*roar;
                x += 10*wind - 18*cut - 7*brace;
                z -= 12*cut + 7*brace;
            }
            solve(LEGS[n], side*x, z, 32+lift-height);
        }
    }

    /** Swing first in the horizontal plane, then flex the knee in that plane with the cosine rule. */
    private void solve(String leg, float x, float z, float drop) {
        double reach = Math.hypot(x,z);
        double cosine = (reach*reach+drop*drop-28*28-46*46)/(2*28*46);
        double knee = Math.acos(Mth.clamp(cosine,-1,1));
        double hip = Math.atan2(drop,reach)-Math.atan2(46*Math.sin(knee),28+46*Math.cos(knee));
        bone("coxa_"+leg).setRotY((float)Math.atan2(x,z));
        bone("femur_"+leg).setRotX((float)hip);
        bone("scythe_"+leg).setRotX((float)knee);
    }
}
