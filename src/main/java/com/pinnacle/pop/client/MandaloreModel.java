package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.client.DuelClips.Clip;
import com.pinnacle.pop.client.DuelClips.Joint;
import com.pinnacle.pop.client.DuelClips.Pose;
import com.pinnacle.pop.mandalore.MandaloreSpirit;
import com.pinnacle.pop.mandalore.MandaloreSpirit.Move;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/** Sample the GeckoLib keyframes on the same clock as the server's attacks and floor markings.
 * A free-running animation controller would drift on a late spawn or interrupted charge. */
final class MandaloreModel extends DefaultedEntityGeoModel<MandaloreSpirit> {
    private final Map<String,Clip> clips;
    private final Map<MandaloreSpirit,Playback> actors = new WeakHashMap<>();

    MandaloreModel(ResourceManager resources) {
        super(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"mandalore_spirit"));
        clips = DuelClips.load(resources,getAnimationResource(null));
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
        for (Joint joint : clip.joints().values()) {
            Pose pose = actor.poses.computeIfAbsent(joint.name(),k -> new Pose());
            pose.apply(bone(joint.name()),joint,idle==null ? null : idle.joints().get(joint.name()),actor.gait,actor.time,mix);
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
