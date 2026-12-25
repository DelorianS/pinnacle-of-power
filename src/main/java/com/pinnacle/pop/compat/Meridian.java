package com.pinnacle.pop.compat;

import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.registry.Sabers.Design;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import yesman.epicfight.api.animation.JointTransform;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.LinkAnimation;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import static com.pinnacle.pop.compat.SaberStance.rotate;

/**
 * Two-handed grip paths in rig space. Each cut opens where the previous one settles, and turns the same way as the
 * hips of its source clip, so the chain reads as one continuous line rather than five trips back to guard.
 */
public final class Meridian {
    /** Hand position from the chest (right, up, back), then blade yaw to the right, pitch upward and roll. */
    private record Key(float t, float x, float y, float z, float yaw, float pitch, float roll) {
        float get(int i) {
            return switch (i) { case 0 -> x; case 1 -> y; case 2 -> z; case 3 -> yaw; case 4 -> pitch; default -> roll; };
        }
        Key at(float time) { return new Key(time,x,y,z,yaw,pitch,roll); }
    }

    private static final String[] LEAD = {"Arm_R","Hand_R","Tool_R"};
    private static final Key READY = new Key(0, .07f,-.27f,-.38f, -.54f,.93f,-.24f);
    private static final Key CATCH = new Key(0, .07f,-.22f,-.38f, -.64f,.71f,-.24f);
    private static final Key STAFF_CATCH = new Key(0, .25f,-.13f,-.41f, -.81f,.68f,-.24f);
    private static final Key LOW_LEFT = new Key(0, -.27f,-.42f,-.24f, -1.42f,-.58f,-.70f);
    private static final Key HIGH_RIGHT = new Key(0, .24f,.08f,-.24f, 1.42f,1.12f,.62f);
    private static final Key LEFT = new Key(0, -.29f,-.20f,-.24f, -1.58f,.02f,-.84f);
    private static final Key EXTENDED = new Key(0, .04f,-.15f,-.50f, -.03f,.10f,.05f);
    private static final Key LOW = new Key(0, .00f,-.42f,-.36f, -.04f,-.76f,-.06f);

    private static final Key SHOULDER = new Key(0,.24f,.01f,-.30f, 1.10f,1.19f,.58f);
    private static final Key PRESS = new Key(0,-.04f,-.07f,-.52f, -.19f,1.36f,-.11f);
    private static final Key OUTSIDE = new Key(0,.29f,-.11f,-.26f, 1.49f,.32f,.76f);

    public static boolean dominion(SaberItem item) {
        return item.form == com.pinnacle.pop.item.SaberForm.DOMINION && item.design != Design.VESPER;
    }

    enum Cut {
        // Dominion. Keep the blade outside the silhouette until the hands punch through centre.
        BREAKER(.25f,.36f,.50f,.86f, SHOULDER,PRESS,.25f,
                new Key(.16f,.24f,.19f,-.29f,1.27f,1.89f,.73f),
                new Key(.24f,.17f,.11f,-.32f,.94f,1.28f,.56f),
                new Key(.31f,.01f,-.14f,-.52f,.01f,.21f,.02f),
                // Catch high with both arms extended before drawing across for the return.
                new Key(.36f,-.06f,-.09f,-.48f,-.28f,.89f,-.16f),
                new Key(.42f,-.05f,-.06f,-.53f,-.21f,1.33f,-.12f)),
        BACKHAND(.19f,.30f,.48f,.96f, PRESS,OUTSIDE,-.14f,
                new Key(.13f,-.29f,-.17f,-.23f,-1.60f,.24f,-.78f),
                new Key(.19f,-.21f,-.21f,-.37f,-1.15f,.00f,-.61f),
                new Key(.245f,.00f,-.14f,-.51f,.00f,.08f,-.02f),
                new Key(.34f,.26f,-.05f,-.31f,1.33f,.38f,.71f)),
        HEW(.31f,.43f,.56f,1.08f, OUTSIDE,LEFT,.18f,
                new Key(.18f,.29f,.02f,-.18f,1.92f,.63f,.91f),
                new Key(.30f,.23f,-.04f,-.34f,1.16f,.42f,.73f),
                new Key(.37f,.00f,-.12f,-.54f,.00f,.06f,.01f),
                new Key(.46f,-.25f,-.21f,-.33f,-1.39f,-.11f,-.76f)),
        SUNDER(.20f,.32f,.72f,.60f, LEFT,LOW,.32f,
                new Key(.08f,-.19f,.09f,-.31f,-.91f,1.08f,-.52f),
                new Key(.16f,-.14f,.27f,-.37f,-.23f,2.23f,-.09f),
                new Key(.21f,-.06f,.22f,-.41f,-.06f,1.95f,-.06f),
                new Key(.28f,.00f,-.12f,-.53f,.00f,.12f,.00f),
                new Key(.38f,.02f,-.33f,-.44f,.04f,-1.46f,.04f),
                new Key(.51f,.02f,-.36f,-.43f,.05f,-1.34f,.03f)),

        /** Right shoulder to left hip. */
        SLOPE(.25f,.36f,.50f, 1, READY, LOW_LEFT, .16f,
                new Key(.14f, .15f,.08f,-.24f, 1.02f,1.62f,.52f),
                new Key(.22f, .14f,.07f,-.32f, .80f,1.34f,.46f),
                new Key(.30f, -.06f,-.14f,-.47f, -.16f,.34f,-.10f),
                new Key(.37f, -.23f,-.36f,-.35f, -1.14f,-.46f,-.58f)),
        /** Back up the same line. */
        ASCENT(.19f,.30f,.48f, 1, LOW_LEFT, HIGH_RIGHT, -.10f,
                new Key(.11f, -.29f,-.44f,-.17f, -1.66f,-.72f,-.78f),
                new Key(.18f, -.22f,-.36f,-.32f, -1.10f,-.46f,-.56f),
                new Key(.25f, .00f,-.13f,-.47f, .06f,.28f,-.02f),
                new Key(.33f, .20f,.05f,-.33f, 1.16f,.98f,.50f)),
        /** Sweep out of guard, skim above the floor with the longer crossguard and rise through center. */
        REVERSAL(.19f,.30f,.47f, 1, CATCH, HIGH_RIGHT, -.10f,
                new Key(.08f, -.24f,-.31f,-.28f, -1.25f,-.19f,-.62f),
                new Key(.14f, -.29f,-.38f,-.24f, -1.56f,-.34f,-.76f),
                new Key(.19f, -.20f,-.32f,-.36f, -1.03f,-.28f,-.56f),
                new Key(.25f, .00f,-.16f,-.49f, .04f,.18f,-.02f),
                new Key(.33f, .22f,.05f,-.33f, 1.16f,.98f,.50f)),
        /** Lead with one hand outside the shoulder so the rear emitter passes beside the ribs. */
        STAFF_RETURN(.19f,.30f,.47f, 1, STAFF_CATCH, new Key(0,.55f,.13f,-.23f,.18f,1.15f,.69f), -.10f,
                new Key(.08f, .13f,-.27f,-.46f, -1.31f,-.12f,-.62f),
                new Key(.14f, .11f,-.34f,-.48f, -1.47f,-.34f,-.76f),
                new Key(.19f, .28f,-.29f,-.45f, -1.06f,-.28f,-.56f),
                new Key(.25f, .45f,-.16f,-.43f, -.22f,.17f,-.02f),
                new Key(.33f, .65f,.08f,-.30f, .35f,1.05f,.52f)),
        /** Off a caught blade: roll the wrists over the bind and cut back down the open line. */
        RIPOSTE(.19f,.30f,.46f, 1.28f, CATCH, LOW_LEFT, .22f,
                new Key(.05f, .02f,-.02f,-.44f, -.20f,1.62f,-.10f),
                new Key(.11f, .20f,.10f,-.30f, .96f,1.88f,.54f),
                new Key(.17f, .19f,.07f,-.32f, 1.02f,1.22f,.52f),
                new Key(.235f, -.02f,-.13f,-.52f, -.06f,.26f,-.04f),
                new Key(.32f, -.24f,-.35f,-.35f, -1.18f,-.44f,-.60f)),
        /** Drops into a level sweep. */
        HORIZON(.31f,.43f,.56f, 1.12f, HIGH_RIGHT, LEFT, .05f,
                new Key(.18f, .27f,-.07f,-.18f, 1.74f,.36f,.86f),
                new Key(.29f, .20f,-.11f,-.34f, 1.12f,.12f,.80f),
                new Key(.37f, -.03f,-.13f,-.48f, -.04f,.04f,-.05f),
                new Key(.45f, -.23f,-.17f,-.34f, -1.16f,.03f,-.70f)),
        /** Gathers at the left hip and extends along the centre line. */
        THRUST(.19f,.30f,.45f, 1, LEFT, EXTENDED, .12f,
                new Key(.12f, -.25f,-.29f,-.08f, -.62f,.02f,-.48f),
                new Key(.19f, -.20f,-.27f,-.12f, -.12f,.05f,-.26f),
                new Key(.27f, -.03f,-.13f,-.56f, .00f,.05f,-.04f)),
        /** Overhead finish, held low through a slower recovery. */
        SUNDOWN(.20f,.32f,.72f, .64f, EXTENDED, LOW, .22f,
                new Key(.09f, .03f,.10f,-.40f, .00f,1.20f,.02f),
                new Key(.17f, .02f,.30f,-.17f, .03f,2.18f,.00f),
                new Key(.21f, .02f,.27f,-.24f, .03f,1.92f,.00f),
                new Key(.265f, .01f,.02f,-.48f, .00f,.60f,-.02f),
                new Key(.33f, .00f,-.33f,-.44f, -.03f,-.58f,-.05f));

        final float strike, contact, recovery, pace, lean;
        private final Key[] path;

        Cut(float strike, float contact, float recovery, float pace, Key from, Key to, float lean, Key... path) {
            this.strike = strike; this.contact = contact; this.recovery = recovery; this.pace = pace; this.lean = lean;
            this.path = new Key[path.length+2];
            this.path[0] = from.at(0);
            System.arraycopy(path,0,this.path,1,path.length);
            this.path[path.length+1] = to.at(recovery);
        }

        boolean pressure() {
            return this == BREAKER || this == BACKHAND || this == HEW || this == SUNDER;
        }

        private Key sample(float time, float total) {
            Key last = path[path.length-1];
            if (time >= last.t) {
                // Nothing followed. Linger for a moment, then drift back to guard.
                float hold = last.t + (total-last.t)*.18f;
                Key rest = pressure() ? SHOULDER : this == STAFF_RETURN ? STAFF_CATCH : this == REVERSAL ? CATCH : READY;
                return blend(last,rest,smooth(time,hold,total*.97f));
            }
            int i = 0;
            while (i < path.length-2 && time >= path[i+1].t) i++;
            float h = path[i+1].t-path[i].t, f = Math.max(0,(time-path[i].t)/h);
            float[] v = new float[6];
            for (int k=0; k<6; k++) {
                // Cubic segments share a velocity at every key. Only the ends come to rest.
                float a = path[i].get(k), b = path[i+1].get(k), m = slope(i,k)*h, n = slope(i+1,k)*h;
                float f2 = f*f, f3 = f2*f;
                v[k] = (2*f3-3*f2+1)*a + (f3-2*f2+f)*m + (3*f2-2*f3)*b + (f3-f2)*n;
            }
            return new Key(time,v[0],v[1],v[2],v[3],v[4],v[5]);
        }

        /** Harmonic tangents, which never overshoot a turning point. */
        private float slope(int i, int k) {
            if (i == 0 || i == path.length-1) return 0;
            float h0 = path[i].t-path[i-1].t, h1 = path[i+1].t-path[i].t;
            float a = (path[i].get(k)-path[i-1].get(k))/h0, b = (path[i+1].get(k)-path[i].get(k))/h1;
            if (a*b <= 0) return 0;
            float p = 2*h1+h0, q = h1+2*h0;
            return (p+q)/(p/a+q/b);
        }
    }

    private static Key blend(Key a, Key b, float f) {
        return new Key(0,a.x+(b.x-a.x)*f,a.y+(b.y-a.y)*f,a.z+(b.z-a.z)*f,
                a.yaw+(b.yaw-a.yaw)*f,a.pitch+(b.pitch-a.pitch)*f,a.roll+(b.roll-a.roll)*f);
    }

    private static float smooth(float t, float a, float b) {
        float x = Math.max(0,Math.min(1,(t-a)/(b-a)));
        return x*x*(3-2*x);
    }

    /** Distance from the lead hand to the support hand along the hilt. */
    private static float span(SaberItem item) {
        return switch (item.design) { case SOLSTICE, DARKSABER -> dominion(item) ? .19f : .248f; case CINDERWAKE -> .265f; case VESPER -> .227f; };
    }

    /** Attack speed that plays a cut at its authored pace. Keeps the five-cut chain as long as it has always been. */
    static final float BASIS = .785f;

    public static void ready(LivingEntityPatch<?> patch, Pose pose, float breath) {
        Key rest = patch.getOriginal().getMainHandItem().getItem() instanceof SaberItem item && dominion(item)
                ? SHOULDER : READY;
        hold(patch,pose,new Key(0,rest.x,rest.y+.012f*breath,rest.z,rest.yaw+.05f*breath,rest.pitch,rest.roll));
    }

    static void strike(LivingEntityPatch<?> patch, Pose pose, Cut cut, float time, float total) {
        brace(pose,cut,time);
        Key key = cut.sample(time,total);
        if (cut == Cut.STAFF_RETURN) grip(patch.getArmature(), pose, 0, false, false, key);
        else hold(patch,pose,key);
    }

    /** The source clip already turns the hips and chest. Only add weight behind the blade. */
    private static void brace(Pose pose, Cut cut, float time) {
        float coil = smooth(time,0,cut.strike)*(1-smooth(time,cut.strike,cut.contact));
        float drive = smooth(time,cut.strike,cut.contact)*(1-smooth(time,cut.contact+.06f,cut.recovery+.22f));
        if (cut.pressure()) {
            // Hips unwind first. Shoulders brake after contact while the head stays on target.
            float side = switch (cut) { case BACKHAND -> -1; case SUNDER -> 0; default -> 1; };
            float hips = side*.20f*(coil-smooth(time,cut.strike-.09f,cut.contact-.04f)
                    *(1-smooth(time,cut.contact,cut.recovery)));
            float chest = side*.17f*(coil-drive);
            rotate(pose,"Torso",0,hips,0);
            rotate(pose,"Chest",0,chest,chest*.40f);
            rotate(pose,"Head",0,-hips-chest,-chest*.40f);
        }
        float bend = cut.lean*(.45f*coil-drive);
        rotate(pose,"Torso",bend*.55f,0,0);
        rotate(pose,"Chest",bend*.6f,0,0);
        rotate(pose,"Head",-bend*.85f,0,0);
    }

    private static void hold(LivingEntityPatch<?> patch, Pose pose, Key k) {
        var p = patch.getOriginal();
        if (!(p.getMainHandItem().getItem() instanceof SaberItem item)) return;
        grip(patch.getArmature(),pose,span(item),item.design == Design.VESPER,p.getOffhandItem().isEmpty(),k);
    }

    private static void grip(Armature rig, Pose pose, float span, boolean centred, boolean both, Key k) {
        var axis = new Quaternionf().rotateY(-k.yaw).rotateX(k.pitch).rotateZ(k.roll);
        var offset = axis.transform(new Vector3f(0,0,span));
        var hand = new Vector3f(k.x,k.y,k.z);
        if (centred) hand.fma(-.5f,offset);
        seat(pose,"Arm_R");
        if (both) {
            seat(pose,"Arm_L");
            var chest = rig.getBoundTransformFor(pose,rig.searchJointByName("Chest"));
            var right = GripSolver.shoulder(rig,pose,chest,"Arm_R");
            var left = GripSolver.shoulder(rig,pose,chest,"Arm_L").sub(offset);
            for (int i=0; i<8; i++) {
                GripSolver.constrain(hand,right);
                GripSolver.constrain(hand,left);
            }
            GripSolver.arm(rig,pose,-1,new Vector3f(hand).add(offset),axis,1);
        }
        GripSolver.arm(rig,pose,1,hand,axis,1);
    }

    /** Some source clips slide the shoulder. The solver replaces that joint, so drop the slide before measuring reach. */
    private static void seat(Pose pose, String arm) {
        pose.putJointData(arm,JointTransform.rotation(pose.orElseEmpty(arm).rotation()));
    }

    /** True while a cut is playing or being blended into. */
    public static boolean striking(LivingEntityPatch<?> patch) {
        var player = patch.getAnimator().getPlayerFor(null);
        if (player == null) return false;
        DynamicAnimation playing = player.getAnimation().get();
        if (playing == null) return false;
        var clip = playing.getRealAnimation().get();
        return clip instanceof ReversalCut && !ReversalCut.staff(patch)
                || clip instanceof FormStrike strike && strike.keyedGrip();
    }

    /** Guard pose for the client. Leaving a cut early eases the hilt back over Epic Fight's own blend. */
    public static void settle(LivingEntityPatch<?> patch, Pose pose, float breath, float partial) {
        float weight = 1;
        var player = patch.getAnimator().getPlayerFor(null);
        if (player != null && player.getAnimation().get() instanceof LinkAnimation link
                && link.getFromAnimation().get() instanceof FormStrike strike && strike.keyedGrip()) {
            float time = player.getPrevElapsedTime()+(player.getElapsedTime()-player.getPrevElapsedTime())*partial;
            weight = smooth(time,0,Math.max(.01f,link.getTotalTime()));
        }
        if (weight >= 1) {
            ready(patch,pose,breath);
            return;
        }
        var from = new JointTransform[LEAD.length];
        for (int i=0; i<LEAD.length; i++) from[i] = pose.orElseEmpty(LEAD[i]).copy();
        ready(patch,pose,breath);
        for (int i=0; i<LEAD.length; i++)
            pose.putJointData(LEAD[i],JointTransform.interpolate(from[i],pose.orElseEmpty(LEAD[i]),weight));
        couple(patch,pose);
    }

    /** Blends interpolate each arm by itself, which pulls the hands apart. Put the support hand back on the hilt. */
    public static void couple(LivingEntityPatch<?> patch, Pose pose) {
        var p = patch.getOriginal();
        if (!p.getOffhandItem().isEmpty() || !(p.getMainHandItem().getItem() instanceof SaberItem item)) return;
        couple(patch.getArmature(),pose,span(item));
    }

    private static void couple(Armature rig, Pose pose, float span) {
        seat(pose,"Arm_L");
        var chest = rig.getBoundTransformFor(pose,rig.searchJointByName("Chest"));
        var tool = rig.getBoundTransformFor(pose,rig.searchJointByName("Tool_R"));
        // Epic Fight matrices give the conjugate of the rotation the solver works in.
        var axis = tool.toQuaternion().normalize().conjugate();
        var hand = new Vector3f(tool.m30-chest.m30,tool.m31-chest.m31-.29f,tool.m32-chest.m32);
        GripSolver.arm(rig,pose,-1,axis.transform(new Vector3f(0,0,span)).add(hand),axis,1);
    }

    private Meridian() {}
}
