package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.client.DuelClips.Clip;
import com.pinnacle.pop.client.DuelClips.Pose;
import com.pinnacle.pop.exile.BaneSpirit;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

final class BaneModel extends DefaultedEntityGeoModel<BaneSpirit> {
    private final Map<String,Clip> clips;
    private final Map<BaneSpirit,Actor> actors = new WeakHashMap<>();

    private static final class Actor {
        final Map<String,Pose> poses = new HashMap<>();
        String clip;
        float age, time, twist, drag;
    }

    BaneModel(ResourceManager resources) {
        super(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"bane_spirit"));
        clips = DuelClips.load(resources,getAnimationResource(null));
    }

    private CoreGeoBone bone(String name) { return getAnimationProcessor().getBone(name); }

    @Override public void setCustomAnimations(BaneSpirit bane, long id, AnimationState<BaneSpirit> state) {
        super.setCustomAnimations(bane,id,state);
        var actor = actors.computeIfAbsent(bane,k -> new Actor());
        float partial = state.getPartialTick();
        float age = bane.tickCount+partial;
        float dt = Math.max(0,age-actor.age);
        String key = bane.isAlive() ? bane.action().key() : "fall";
        int tick = bane.isAlive() ? bane.elapsed() : bane.deathTime;
        if (!key.equals(actor.clip)) {
            actor.poses.values().forEach(Pose::freeze);
            actor.clip = key;
            actor.time = tick+partial;
        } else actor.time = Mth.clamp(actor.time+dt,tick,tick+1);
        float u = bane.tickCount<4 || dt>5 ? 1 : Math.min(1,actor.time/3);
        for (var joint : clips.get(key).joints().values()) {
            Pose pose = actor.poses.computeIfAbsent(joint.name(),k -> new Pose());
            pose.apply(bone(joint.name()),joint,null,0,actor.time,u*u*(3-2*u));
        }
        actor.age=age;
        float breath=Mth.sin(age*.135f);
        float flinch=bane.isAlive() ? Mth.sin(Mth.PI*Mth.clamp((bane.hurtTime-partial)/10,0,1)) : 0;
        var root=bone("root");
        root.setPosY(root.getPosY()+.5f*breath);
        var mask=bone("mask");
        mask.setRotX(mask.getRotX()+.13f*flinch-.022f*breath);
        var chest=bone("chest");
        chest.setRotX(chest.getRotX()+.06f*flinch+.015f*breath);
        // A turn travels down the fabric in two stages. Use real frame time so the drag is FPS independent.
        actor.twist=Mth.lerp(1-(float)Math.exp(-dt*.55),actor.twist,chest.getRotY());
        actor.drag=Mth.lerp(1-(float)Math.exp(-dt*.27),actor.drag,actor.twist);
        for (int i=0;i<5;i++) {
            float wave=age*.18f+i*.85f;
            var hem=bone("hem"+i);
            hem.setRotX(hem.getRotX()-.16f*Mth.sin(wave));
            hem.setRotZ(hem.getRotZ()+.07f*Mth.sin(wave-1.1f)+.38f*(actor.drag-actor.twist));
        }
    }
}
