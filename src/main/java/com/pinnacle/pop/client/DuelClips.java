package com.pinnacle.pop.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/** Server-timed GeckoLib clips shared by the two spirit duels. Angles and translations use separate channels. */
final class DuelClips {
    private DuelClips() {}

    static Map<String,Clip> load(ResourceManager resources, ResourceLocation animation) {
        var clips = new HashMap<String,Clip>();
        // Forge recreates renderers on resource reload. Read vector keys once so
        // interrupted windups can blend directly into their next sampled pose.
        try (var reader = resources.openAsReader(animation)) {
            var data = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("animations");
            data.entrySet().forEach(e -> clips.put(e.getKey(),Clip.bake(e.getValue().getAsJsonObject())));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return clips;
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

    record Joint(String name, Curve x, Curve y, Curve z) {}
    record Clip(Map<String,Joint> joints) {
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
    static final class Pose {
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
            if (joint.name().equals("root")) bone.updatePosition(x,y,z);
            else bone.updateRotation(x,y,z);
        }
    }
}
