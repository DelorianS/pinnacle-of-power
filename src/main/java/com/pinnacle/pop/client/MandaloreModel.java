package com.pinnacle.pop.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.mandalore.MandaloreSpirit;
import com.pinnacle.pop.mandalore.MandaloreSpirit.Move;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;

/** Sample the GeckoLib keyframes on the same clock as the server's attacks and floor markings.
 * A free-running animation controller would drift on a late spawn or interrupted charge. */
final class MandaloreModel extends DefaultedEntityGeoModel<MandaloreSpirit> {
    private final Map<String,Clip> clips = new HashMap<>();
    private final Map<MandaloreSpirit,Playback> actors = new WeakHashMap<>();

    MandaloreModel(ResourceManager resources) {
        super(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"mandalore_spirit"));
        // Forge recreates renderers on resource reload. Read vector keys once so
        // interrupted windups can blend directly into their next sampled pose.
        try (var reader = resources.openAsReader(getAnimationResource(null))) {
            var data = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("animations");
            data.entrySet().forEach(e -> clips.put(e.getKey(),Clip.bake(e.getValue().getAsJsonObject())));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    // Cubic Hermite curves. Zero slope at holds and direction changes keeps the weapon
    // inside its authored arc. Passing keys share a tangent so the swing stays fluid.
    private static final class Curve {
        private final float[] time, value, slope;

        Curve(TreeMap<Float, float[]> keys, int axis) {
            int n = keys.size();
            time = new float[n];
            value = new float[n];
            slope = new float[n];
            int at = 0;
            for (var key : keys.entrySet()) {
                time[at] = key.getKey();
                value[at++] = key.getValue()[axis];
            }
            for (int i=1;i<n-1;i++) {
                float a = (value[i]-value[i-1])/(time[i]-time[i-1]);
                float b = (value[i+1]-value[i])/(time[i+1]-time[i]);
                if (a*b>0) slope[i] = 2*a*b/(a+b);
            }
        }

        float sample(float t) {
            int i = time.length-1;
            if (t>=time[i]) return value[i];
            while (i>0 && t<time[i]) i--;
            if (t<=time[i]) return value[i];
            float h = time[i+1]-time[i], u = (t-time[i])/h;
            return Mth.lerp(u*u*(3-2*u),value[i],value[i+1])
                    + h*u*(1-u)*((1-u)*slope[i]-u*slope[i+1]);
        }
    }

    private record Joint(String name, Curve x, Curve y, Curve z) {}
    private record Clip(Map<String,Joint> joints) {
        static Clip bake(JsonObject animation) {
            var joints = new HashMap<String,Joint>();
            animation.getAsJsonObject("bones").entrySet().forEach(entry -> {
                String name = entry.getKey();
                boolean root = name.equals("root");
                var keys = new TreeMap<Float,float[]>();
                var frames = entry.getValue().getAsJsonObject().getAsJsonObject(root ? "position" : "rotation");
                for (var key : frames.entrySet()) {
                    var vec = key.getValue().getAsJsonArray();
                    float x = vec.get(0).getAsFloat(), y = vec.get(1).getAsFloat(), z = vec.get(2).getAsFloat();
                    // Bedrock X/Y angles are reversed and authored in degrees.
                    keys.put(Float.parseFloat(key.getKey())*20, root ? new float[]{x,y,z}
                            : new float[]{-x*Mth.DEG_TO_RAD,-y*Mth.DEG_TO_RAD,z*Mth.DEG_TO_RAD});
                }
                joints.put(name,new Joint(name,new Curve(keys,0),new Curve(keys,1),new Curve(keys,2)));
            });
            return new Clip(joints);
        }
    }

    // Per-entity snapshots also handle a new attack interrupting a blend mid-frame.
    private static final class Pose {
        float x,y,z, fromX,fromY,fromZ;

        void freeze() { fromX=x; fromY=y; fromZ=z; }

        void apply(CoreGeoBone bone, Joint joint, Joint idle, float gait, float t, float mix) {
            float a = joint.x.sample(t), b = joint.y.sample(t), c = joint.z.sample(t);
            if (idle!=null) {
                a = Mth.lerp(gait,idle.x.sample(t),a);
                b = Mth.lerp(gait,idle.y.sample(t),b);
                c = Mth.lerp(gait,idle.z.sample(t),c);
            }
            x = Mth.lerp(mix,fromX,a);
            y = Mth.lerp(mix,fromY,b);
            z = Mth.lerp(mix,fromZ,c);
            if (joint.name.equals("root")) bone.updatePosition(x,y,z);
            else bone.updateRotation(x,y,z);
        }
    }

    private static final class Playback {
        final Map<String,Pose> poses = new HashMap<>();
        Move move;
        String name;
        float blend, time, lastAge, gait;
        float shoulderTurn, hemTurn, capeLift, hemLift;
        boolean settled;
        int lastTick;

        // Two low-pass stages let the trailing hem catch up after a sudden turn.
        void drape(float dt) {
            float turn = poses.get("body").y;
            float lift = poses.get("cape0").x;
            if (!settled || dt>5) {
                shoulderTurn=hemTurn=turn;
                capeLift=hemLift=lift;
                settled=true;
            }
            float upper = 1-(float)Math.exp(-dt*.75);
            float lower = 1-(float)Math.exp(-dt*.4);
            shoulderTurn = Mth.lerp(upper,shoulderTurn,turn);
            hemTurn = Mth.lerp(lower,hemTurn,shoulderTurn);
            capeLift = Mth.lerp(upper,capeLift,lift);
            hemLift = Mth.lerp(lower,hemLift,capeLift);
        }

        void advance(MandaloreSpirit spirit, float age, float partial) {
            Move next = spirit.action();
            boolean dying = !spirit.isAlive();
            int tick = dying ? spirit.deathTime : spirit.elapsed();
            float dt = Math.max(0,age-lastAge);
            boolean cut = move!=next || tick<lastTick || (dying && !"fall".equals(name));
            if (cut) {
                poses.values().forEach(Pose::freeze);
                // Match the end of each attack to its own follow-through. A shield
                // break or a mid-rush hit can happen at any frame, so keep the old pose.
                blend = move==null || dt>5 ? 0 : switch (next) {
                    case RECOVER, LUNGE, WAVE -> 1;
                    case COUNTER, EXPOSED -> 1.5f;
                    default -> 3;
                };
                if (dying && move!=null) blend=2;
                name = dying ? "fall" : next==Move.RECOVER && move!=null ? switch (move) {
                    case CLEAVE -> "follow";
                    case LUNGE -> "brake";
                    case COUNTER -> "recoil";
                    case VOLLEY -> "vent";
                    default -> "recover";
                } : next.name().toLowerCase(Locale.ROOT);
                move = next;
                time = tick+partial;
            } else {
                // Skip duplicate packets and smooth sub-tick jitter without running
                // a held pose past the next unconfirmed game tick.
                time = Mth.clamp(time+dt,tick,tick+1f);
            }
            if (spirit.isNoAi() && !dying) time=tick;
            float speed = (float)Math.hypot(spirit.getX()-spirit.xo,spirit.getZ()-spirit.zo);
            gait = Mth.lerp(Math.min(1,dt*.52f),gait,Mth.clamp(speed*5,0,1));
            lastTick = tick;
            lastAge = age;
        }
    }

    private CoreGeoBone bone(String name) { return getAnimationProcessor().getBone(name); }

    @Override public void setCustomAnimations(MandaloreSpirit spirit, long id, AnimationState<MandaloreSpirit> state) {
        super.setCustomAnimations(spirit,id,state);
        float partial = state.getPartialTick(), age = spirit.tickCount+partial;
        Playback actor = actors.computeIfAbsent(spirit,s -> new Playback());
        float dt = Math.max(0,age-actor.lastAge);
        actor.advance(spirit,age,partial);
        float u = actor.blend==0 ? 1 : Math.min(1,actor.time/actor.blend);
        float mix = u*u*(3-2*u);
        Clip clip = clips.get(actor.name);
        Clip idle = actor.name.equals("hunt") ? clips.get("idle") : null;
        for (Joint joint : clip.joints.values()) {
            Pose pose = actor.poses.computeIfAbsent(joint.name,k -> new Pose());
            pose.apply(bone(joint.name),joint,idle==null ? null : idle.joints.get(joint.name),actor.gait,actor.time,mix);
        }
        // Additive only. These offsets never get baked into the next transition.
        actor.drape(dt);
        float breath = Mth.sin(age*.115f);
        float hurt = spirit.isAlive() ? Mth.clamp((spirit.hurtTime-partial)/10,0,1) : 0;
        float flinch = hurt*hurt*Mth.sin(hurt*Mth.PI);
        var body = bone("body");
        body.setRotX(body.getRotX()+.014f*breath+.11f*flinch);
        var mask = bone("mask");
        mask.setRotX(mask.getRotX()-.021f*breath+.19f*flinch);
        float drag = Mth.clamp(actor.hemTurn-body.getRotY(),-.68f,.68f);
        float lag = Mth.clamp(actor.hemLift-actor.capeLift,-.35f,.35f);
        for (int i=-2;i<=2;i++) {
            float wind = age*.16f+i*.48f;
            var cape = bone("cape"+i);
            var tail = bone("tail"+i);
            cape.setRotX(cape.getRotX()-.047f*Mth.sin(wind));
            cape.setRotZ(cape.getRotZ()+drag*.21f);
            tail.setRotX(tail.getRotX()-.105f*Mth.sin(wind-1.15f)+lag*.6f);
            tail.setRotZ(tail.getRotZ()+.034f*Mth.sin(wind-.74f)+drag*.38f);
        }
    }
}
