package com.pinnacle.pop.client;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.model.GeoModel;

/** Apply foot targets after GeckoLib has sampled the upper-body action. No server movement changes. */
public final class AlienLegs {
    private AlienLegs() {}

    private record Pair(String left, String right, String leftShin, String rightShin,
                        String leftFoot, String rightFoot, int bend) {}
    private static final Pair MINER = new Pair("leg_l","leg_r","shin_l","shin_r","foot_l","foot_r",1);
    private static final Pair RAIDER = new Pair("leftLeg","rightLeg","leftShin","rightShin","leftBoot","rightBoot",1);
    private static final Pair FORE = new Pair("fore_l","fore_r","fore_l_shin","fore_r_shin","fore_l_paw","fore_r_paw",-1);
    private static final Pair HIND = new Pair("hind_l","hind_r","hind_l_shin","hind_r_shin","hind_l_paw","hind_r_paw",1);

    public static <T extends GeoAnimatable> void apply(GeoModel<T> model,T target,float partial) {
        if (!(target instanceof LivingEntity mob)) return;
        ResourceLocation id=model.getModelResource(target);
        if (id.getNamespace().equals("star_wars_expansion")) {
            expansion(model,mob,id.getPath(),partial);
            return;
        }
        if (!id.getNamespace().equals("pinnacleofpower")) return;
        switch (id.getPath()) {
            case "geo/entity/wookiee_miner.geo.json" -> jointed(model,mob,partial,20,MINER);
            case "geo/entity/tusken_raider.geo.json" -> jointed(model,mob,partial,17,RAIDER);
            case "geo/entity/ash_hound.geo.json" -> jointed(model,mob,partial,20,FORE);
            case "geo/entity/pit_warden.geo.json" -> rigid(model,mob,partial,15,"boot-1","boot1");
            case "geo/entity/cantina_musician.geo.json" -> {
                if (mob instanceof com.pinnacle.pop.entity.CantinaMusician musician && musician.isPlaying()) {
                    // Restore translations on the shared rig without suppressing the musician's foot taps.
                    model.getBone("left_leg").ifPresent(leg -> leg.updatePosition(0,0,0));
                    model.getBone("right_leg").ifPresent(leg -> leg.updatePosition(0,0,0));
                    return;
                }
                rigid(model,mob,partial,16,"left_leg","right_leg");
            }
        }
    }

    private static void jointed(GeoModel<?> model,LivingEntity mob,float partial,float span,Pair pair) {
        var g=GroundStride.sample(mob,partial,16,span);
        var root=model.getAnimationProcessor().getBone("root");
        if (root==null) return;
        float drop=.35f*g.motion+(.6f+.65f*g.run)*g.compression;
        root.setPosY(-drop);
        solve(model,mob,g,pair,0,drop);
        if (pair==FORE) solve(model,mob,g,HIND,2,drop);
    }

    private static void solve(GeoModel<?> model,LivingEntity mob,GroundStride g,Pair pair,int index,float drop) {
        var bones=model.getAnimationProcessor();
        for (int i=0;i<2;i++) {
            var hip=bones.getBone(i==0?pair.left:pair.right);
            var knee=bones.getBone(i==0?pair.leftShin:pair.rightShin);
            var sole=bones.getBone(i==0?pair.leftFoot:pair.rightFoot);
            if (hip==null || knee==null || sole==null) continue;
            var f=g.foot(mob,index+i,((i+index/2)%2)*.5f,-hip.getPivotX(),hip.getPivotZ(),2.35f);
            float a=hip.getPivotY()-knee.getPivotY(), b=knee.getPivotY()-sole.getPivotY();
            float y=a+b-drop-f.lift;
            float z=f.back;
            // A small amount of pelvic travel absorbs an overextended stride on a descending step.
            float reach=Mth.sqrt(Math.max(1,(a+b)*(a+b)-z*z));
            hip.setPosY(Math.min(0,reach-y));
            hip.setPosX(f.lateral);
            y=Math.min(y,reach);
            float bend=pair.bend*(float)Math.acos(Mth.clamp((y*y+z*z-a*a-b*b)/(2*a*b),-1,1));
            float thigh=(float)(Math.atan2(z,y)-Math.atan2(b*Mth.sin(bend),a+b*Mth.cos(bend)));
            hip.setRotX(-thigh);
            knee.setRotX(-bend);
            sole.setRotX(thigh+bend-f.roll);
        }
    }

    // Expansion rigs have single-piece legs. Keep the native mesh, equipment and action controllers.
    private static void expansion(GeoModel<?> m,LivingEntity e,String path,float partial) {
        switch (path) {
            case "geo/calamari.geo.json","geo/cantinaband.geo.json","geo/gamorrean.geo.json",
                 "geo/hammerhead.geo.json","geo/piratelizard.geo.json","geo/piratewest.geo.json",
                 "geo/rodian.geo.json","geo/tusken.geo.json","geo/twilek.geo.json","geo/jawa.geo.json" ->
                    rigid(m,e,partial,path.endsWith("jawa.geo.json")?9:16,"leftLeg","rightLeg");
            case "geo/ewok.geo.json","geo/wampa.geo.json","geo/arges.geo.json" ->
                    rigid(m,e,partial,path.contains("wampa")?20:path.contains("ewok")?7:5,"left_leg","right_leg");
            case "geo/tauntaun.geo.json" -> rigid(m,e,partial,17,"leg0","leg1");
            case "geo/blurrg.geo.json" -> rigid(m,e,partial,16,"leg","leg2");
            case "geo/bantha.geo.json","geo/shaak.geo.json" ->
                    rigid(m,e,partial,15,"leg0","leg1","leg2","leg3");
            case "geo/krykna.geo.json" -> rigid(m,e,partial,9,"leg","leg2","leg3","leg7","leg8","leg9");
            case "geo/brainwalker.geo.json" -> rigid(m,e,partial,10,"leg1","leg2","leg3","leg4","leg5","leg6");
            case "geo/porg.geo.json" -> rigid(m,e,partial,4,"legs");
        }
    }

    private static void rigid(GeoModel<?> model,LivingEntity e,float partial,float span,String... names) {
        var gait=GroundStride.sample(e,partial,16,span);
        for (int i=0;i<names.length;i++) {
            CoreGeoBone bone=model.getAnimationProcessor().getBone(names[i]);
            if (bone==null) continue;
            float length=Math.max(2,bone.getPivotY());
            float phase=names.length==4 ? (i==0 || i==3?0:.5f) : (i%2)*.5f;
            var f=gait.foot(e,i,phase,-bone.getPivotX(),bone.getPivotZ(),Math.min(2.1f,.22f*length));
            float pitch=(float)Math.atan2(f.back,length-f.lift);
            bone.setRotX(-pitch);
            bone.setPosX(f.lateral);
            bone.setPosZ(f.back-length*Mth.sin(pitch));
            bone.setPosY(f.lift+length*(Mth.cos(pitch)-1)+Math.abs(Mth.sin(pitch))*Math.min(2,length*.2f));
        }
    }

    public static void vanilla(LivingEntity e,float age,ModelPart left,ModelPart right) {
        var gait=GroundStride.sample(e,age-e.tickCount,16,16);
        for (int i=0;i<2;i++) {
            var leg=i==0?left:right;
            var home=leg.getInitialPose();
            // All five legs have 12-pixel shins, including the models under an offset parent.
            float length=12;
            var f=gait.foot(e,i,i*.5f,home.x,home.z,2.25f);
            leg.xRot=(float)Math.atan2(f.back,length-f.lift);
            leg.x=home.x+f.lateral;
            leg.z=home.z+f.back-length*Mth.sin(leg.xRot);
            leg.y=home.y-f.lift+length*(1-Mth.cos(leg.xRot))-2*Math.abs(Mth.sin(leg.xRot));
        }
    }
}
