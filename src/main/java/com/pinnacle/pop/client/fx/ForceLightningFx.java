package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.compat.ChannelPose;
import com.pinnacle.pop.power.LightningPath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.client.ClientState;
import com.pinnacle.pop.client.FirstPersonCompat;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.item.SaberItem;
import net.minecraft.world.InteractionHand;
import com.pinnacle.pop.registry.ForceSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import team.lodestar.lodestone.registry.client.LodestoneRenderTypeRegistry;
import team.lodestar.lodestone.systems.easing.Easing;
import team.lodestar.lodestone.systems.rendering.VFXBuilders;
import team.lodestar.lodestone.systems.rendering.rendeertype.RenderTypeToken;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Client-side Force Lightning renderer & looping audio manager.
 * Streams continuous Sith or emerald tendrils from the caster's outstretched palm at full frame rate.
 */
final class ForceLightningFx {
    private static final Color FORCE_WHITE = new Color(248, 240, 255);
    private static final Vector3f[] QUAD = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
    private static final Map<Integer, Stream> STREAMS = new HashMap<>();
    private static final List<ReleaseArc> RELEASE_ARCS = new ArrayList<>();

    static boolean hasHalos() { return !STREAMS.isEmpty(); }
    static boolean hasEmissive() { return !STREAMS.isEmpty() || !RELEASE_ARCS.isEmpty(); }

    private static final class Stream {
        final int casterId;
        Vec3 emitter, blade;
        final List<Vec3> targets = new ArrayList<>();
        float intensity;
        boolean emerald, ready;
        int rgb;
        Color tint;
        LightningPath path;
        int age, timeout = 16;
        LoopSound sound;

        Stream(int casterId) { this.casterId = casterId; }
    }

    private static final class ReleaseArc {
        final List<Vec3> pts;
        final float width;
        final int life, rgb;
        int age;

        ReleaseArc(Vec3 a, Vec3 b, float width, int life, int rgb, RandomSource r) {
            this.rgb = rgb;
            this.pts = Bolts.displace(a, b, 4, a.distanceTo(b) * 0.18, r);
            this.width = width;
            this.life = life;
        }
    }

    private static final class LoopSound extends AbstractTickableSoundInstance {
        private final Entity caster;
        private final Stream stream;

        LoopSound(Entity caster, Stream stream) {
            super(ForceSounds.LOOP.get(), SoundSource.PLAYERS, RandomSource.create());
            this.caster = caster;
            this.stream = stream;
            this.looping = true;
            this.delay = 0;
            x = caster.getX(); y = caster.getY(.6); z = caster.getZ();
        }

        @Override
        public void tick() {
            if (!STREAMS.containsKey(stream.casterId) || caster.isRemoved() || !caster.isAlive()) {
                stop();
                return;
            }
            x = caster.getX();
            y = caster.getY(0.6);
            z = caster.getZ();
            volume = 0.45f + 0.45f * stream.intensity;
            pitch = (stream.emerald ? 1.13f : .88f) + .32f * stream.intensity;
        }

        void finish() { stop(); }
    }

    static void state(ClientLevel level, double[] d) {
        if (d.length < 4) return;
        int casterId = (int) d[0];
        var mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getId() == casterId) {
            if (d[1] == 3 && !ClientState.emeraldReady)
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, .78f));
            ClientState.emeraldReady = d[1] == 3;
        }
        boolean active = d[1] > 0;
        if (!active) {
            Stream removed = STREAMS.remove(casterId);
            if (Compat.epicFight()) ChannelPose.update(level.getEntity(casterId), false, false);
            if (removed != null && removed.sound != null) removed.sound.finish();
            return;
        }

        float intensity = (float) Mth.clamp(d[2], 0.0, 1.0);
        int count = Mth.clamp((int)d[3], 0, 4);
        Stream s = STREAMS.computeIfAbsent(casterId, id -> {
            Stream created = new Stream(id);
            Entity e = level.getEntity(id);
            if (e != null) {
                created.sound = new LoopSound(e, created);
                Minecraft.getInstance().getSoundManager().play(created.sound);
            }
            return created;
        });

        s.emerald = d[1] >= 2;
        s.ready = d[1] == 3;
        // NPC casts still use the short packet and the original Jedi / Sith hues.
        int tail = 4 + 3*count;
        s.rgb = d.length > tail ? (int)d[tail] : s.emerald ? 0x32FF88 : 0x9852FF;
        s.tint = new Color(s.rgb);
        s.path = d.length <= tail+1 ? LightningPath.UNBOUND
                : d[tail+1] == LightningPath.CRIMSON.ordinal() ? LightningPath.CRIMSON
                : d[tail+1] == LightningPath.VIOLET.ordinal() ? LightningPath.VIOLET : LightningPath.UNBOUND;
        s.intensity = intensity;
        s.timeout = 16;
        s.targets.clear();
        for (int i = 0; i < count; i++) {
            int b = 4 + i * 3;
            if (b + 2 >= d.length) break;
            s.targets.add(new Vec3(d[b], d[b + 1], d[b + 2]));
        }
    }

    static void release(ClientLevel level, Vec3 pos, double[] data) {
        float intensity = (float)data[3];
        int rgb = data.length > 4 ? (int)data[4] : 0x9852FF;
        Color tint = new Color(rgb);
        Vec3 from = pos;
        for (int i = 5; i+2 < data.length; i+=3) {
            Vec3 end = new Vec3(data[i],data[i+1],data[i+2]);
            RELEASE_ARCS.add(new ReleaseArc(from,end,.097f,11,rgb,Lode.R));
            Lode.glow(level,end,Vec3.ZERO,tint,tint,.5f,7,.58f);
            from = end;
        }
        for (int i = 0; i < 8; i++) {
            Vec3 dir = Lode.randomUnit();
            Vec3 end = pos.add(dir.scale(Lode.range(2.2f, 3.8f) * (0.7f + 0.4f * intensity)));
            RELEASE_ARCS.add(new ReleaseArc(pos, end, 0.052f + 0.03f * intensity, 8, rgb, Lode.R));
        }
        for (int i = 0; i < 24; i++) {
            Lode.spark(level, pos, Lode.randomUnit().scale(Lode.range(0.32f, 0.78f)),
                    FORCE_WHITE, tint, 0.72f, 0.06f, 8 + Lode.R.nextInt(5), 0.3f);
        }
        Lode.glow(level, pos, Vec3.ZERO, tint, tint, .57f + .23f*intensity, 6, .5f);

        Vec3 ringPos = pos;
        var floor = Debris.surface(level, pos.x, pos.y - 0.5, pos.z);
        if (floor != null) ringPos = new Vec3(pos.x, floor.getY() + 1.0, pos.z);
        Decals.add(Decals.RING, ringPos, 10, 0, (d, t, a) -> {
            d.radius = 0.4f + Easing.EXPO_OUT.ease(t, 0, 1, 1) * (3.2f + 1.2f * intensity);
            d.alpha = 1f - t;
            d.color(tint.getRed()/255f, tint.getGreen()/255f, tint.getBlue()/255f);
        });
        PowerFx.shake(pos, 0.28f + 0.25f * intensity, 10, 0.06f + 0.06f * intensity);
    }

    static void tick(ClientLevel level) {
        Minecraft mc = Minecraft.getInstance();
        boolean localActive = false;

        for (var it = STREAMS.entrySet().iterator(); it.hasNext(); ) {
            Stream s = it.next().getValue();
            Entity caster = level.getEntity(s.casterId);
            if (--s.timeout <= 0 || caster == null || !caster.isAlive() || caster.isSpectator()) {
                if (Compat.epicFight()) ChannelPose.update(caster, false, false);
                if (s.sound != null) s.sound.finish();
                it.remove();
                continue;
            }
            if (Compat.epicFight()) ChannelPose.update(caster, false, true);
            s.age++;
            if (caster == mc.player) {
                localActive = true;
                ClientState.channelFov = Mth.lerp(0.25f, ClientState.channelFov, -0.065f * s.intensity);
                if (s.age % 4 == 1) {
                    PowerFx.shake(caster.position(), 0.05f + 0.06f * s.intensity, 4, 0f);
                }
            }

            // Impact sparks & scorch wisps on struck positions
            for (Vec3 tgt : s.targets) {
                for (int i = 0; i < 2; i++) {
                    Lode.spark(level, tgt, Lode.randomUnit().scale(Lode.range(0.16f, 0.42f)),
                            FORCE_WHITE, s.tint, 0.45f, 0.045f, 5 + Lode.R.nextInt(3), 0.25f);
                }
                if (!s.emerald && Lode.R.nextInt(3) == 0) {
                    Lode.smoke(level, tgt, new Vec3(0, 0.05, 0), new Color(46, 36, 58), 0.45f, 14, 0.3f);
                }
            }
        }

        if (!localActive) {
            ClientState.emeraldReady = false;
            ClientState.channelFov *= 0.8f;
            if (Math.abs(ClientState.channelFov) < 0.001f) ClientState.channelFov = 0f;
        }
        RELEASE_ARCS.removeIf(a -> ++a.age >= a.life);
    }

    static void clear() {
        STREAMS.values().forEach(s -> { if (s.sound != null) s.sound.finish(); });
        STREAMS.clear();
        RELEASE_ARCS.clear();
        ClientState.emeraldReady = false;
        ClientState.channelFov = 0f;
    }

    static void halos(GlowBatch batch, PoseStack ps, float partial) {
        var mc = Minecraft.getInstance();
        for (Stream s : STREAMS.values()) {
            Entity caster = mc.level.getEntity(s.casterId);
            s.emitter = s.blade = null;
            if (caster == null || caster.isInvisible()) continue;
            boolean fp = caster == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
            s.emitter = handOrigin(caster, partial, fp);
            if (Compat.epicFight() && caster instanceof Player player) {
                Vec3 origin = fp ? FirstPersonCompat.modelOrigin(ps) : player.getPosition(partial);
                if (origin != null) sample(s, player, origin, partial);
            }
            batch.halo(s.emitter, fp ? .14f : .52f, s.rgb, .72f);
            for (Vec3 target : s.targets) {
                batch.halo(target,.74f,s.rgb,.65f);
                batch.spill(target,s.rgb,.48f+.28f*s.intensity);
            }
        }
    }

    @FunctionalInterface
    private interface Stroke {
        void draw(List<Vec3> points, float width, float alpha, int rgb);
    }

    // Both renderers follow the same moving skeleton. Random detail blends between
    // two deterministic keyframes instead of rebuilding unrelated arcs every tick.
    private static void trace(Stream s, float partial, Stroke pen) {
        if (s.emitter == null) return;
        var mc = Minecraft.getInstance();
        boolean first = mc.getCameraEntity() != null && s.casterId == mc.getCameraEntity().getId()
                && mc.options.getCameraType().isFirstPerson();
        float age = s.age + partial;
        boolean red = s.path == LightningPath.CRIMSON;
        boolean violet = s.path == LightningPath.VIOLET;
        float time = age * (s.emerald ? .34f : red ? .66f : .5f);
        float pulse = Mth.frac(age / 4f);
        float base = (.024f + .021f*s.intensity) * (first ? .64f : 1f);
        Vec3 start = s.blade != null ? s.blade : s.emitter;
        if (s.blade != null) pen.draw(curve(s.emitter,start,4,.09,time,s.casterId),base*.6f,.9f,s.rgb);
        for (int i=0; i<s.targets.size(); i++) {
            Vec3 end = s.targets.get(i);
            double len = start.distanceTo(end);
            if (len < .2) continue;
            long seed = s.casterId * 1777L + i * 101L;
            float width = base * (i == 0 ? red ? 1.28f : 1.1f : .72f);
            var dir = end.subtract(start).normalize();
            var side = dir.cross(Math.abs(dir.y) < .9 ? new Vec3(0,1,0) : new Vec3(1,0,0)).normalize();
            var up = side.cross(dir);
            var spine = curve(start,end,5,len*(red ? .099 : .115),time,seed);
            // Hold the wrist steady while small ionised kinks travel along the larger bends.
            for (int k=1; k<32; k++) {
                double offset = Math.min(.115,len*.017) * Math.min(1,k*.33);
                double theta = k*2.37 + seed + age*.58;
                spine.set(k,spine.get(k).add(side.scale(offset*Math.sin(theta)))
                        .add(up.scale(offset*Math.cos(theta*1.31))));
            }
            pen.draw(spine.subList(0,3),width*.45f,.87f,s.rgb);
            pen.draw(spine.subList(2,33),width,.97f,s.rgb);

            // An impulse races from wrist to impact on the four-tick shock rhythm.
            int tip = (int)(pulse * 35);
            pen.draw(spine.subList(Math.max(0,tip-4),Math.min(tip+2,33)),width*1.6f,.8f,s.rgb);
            int forks = violet ? 4 : red ? 1 : 2;
            for (int j=0; j<forks; j++) {
                int index = 5 + j*5 + (int)(2*Math.sin(age*.37+j));
                Vec3 root = spine.get(index);
                double angle = j*2.4 + age*(s.emerald ? .27 : .13) + i;
                Vec3 offset = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                double spread = Math.min(1.2,len*(red ? .072 : violet ? .12 : .086));
                Vec3 elbow = root.lerp(end,.36).add(offset.scale(spread));
                pen.draw(curve(root,elbow,3,spread*.35,time,seed+20+j),width*.56f,.84f,s.rgb);
                if (red) {
                    Vec3 barb = elbow.add(offset.scale(spread*.55)).add(dir.scale(.42));
                    pen.draw(curve(elbow,barb,3,spread*.35,time,seed+47),width*.38f,.94f,s.rgb);
                } else if (violet) {
                    // Open, bifurcating tips. A short secondary twig peels off each fork.
                    for (int k=-1;k<=1;k+=2) {
                        Vec3 twig = elbow.lerp(end,.34).add(offset.scale(.36*spread*k));
                        pen.draw(curve(elbow,twig,2,spread*.16,time,seed+37+j+k),width*.32f,.65f,s.rgb);
                    }
                } else {
                    // Emerald winds back into the current.
                    pen.draw(curve(elbow,end,4,spread*.55,time,seed+51+j),width*.52f,.76f,s.rgb);
                }
            }
            double phase = age*.48+i;
            Vec3 a = side.scale(.47*Math.cos(phase)).add(up.scale(.52*Math.sin(phase)));
            pen.draw(curve(end.add(a),end.subtract(a),3,.25,time,seed+73),width*.46f,.78f,s.rgb);
        }
        if (s.ready) {
            // A tightening loop at the wrist marks a charged healing pulse.
            var right = new Vec3(mc.gameRenderer.getMainCamera().getLeftVector());
            var up = new Vec3(mc.gameRenderer.getMainCamera().getUpVector());
            double radius = (first ? .075 : .22) * (1.0 + .13*Math.cos(age*.55));
            var loop = new ArrayList<Vec3>(17);
            for (int i=0; i<=16; i++) {
                double t = age*.28 + i*.35;
                loop.add(s.emitter.add(right.scale(radius*Math.cos(t))).add(up.scale(radius*Math.sin(t))));
            }
            pen.draw(loop,base*.42f,.84f,s.rgb);
        }
    }

    private static List<Vec3> curve(Vec3 a, Vec3 b, int depth, double scatter, float time, long seed) {
        long frame = Mth.floor(time);
        var points = Bolts.displace(a,b,depth,scatter,RandomSource.create(seed+frame*7919));
        var next = Bolts.displace(a,b,depth,scatter,RandomSource.create(seed+(frame+1)*7919));
        float t = Mth.frac(time);
        t = t*t*(3-2*t);
        for (int i=1;i<points.size()-1;i++) points.set(i,points.get(i).lerp(next.get(i),t));
        return points;
    }

    static void emissive(GlowBatch batch, float partial) {
        for (Stream s : STREAMS.values()) trace(s,partial,batch::arc);
        for (ReleaseArc arc : RELEASE_ARCS)
            batch.arc(arc.pts,arc.width*.5f,Math.max(0,1-(arc.age+partial)/arc.life),arc.rgb);
    }

    static void render(PoseStack ps, MultiBufferSource.BufferSource buffers, float partial, Vec3 camera) {
        if (STREAMS.isEmpty() && RELEASE_ARCS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;

        // 1. Palm focal glow orb
        if (!STREAMS.isEmpty()) {
            var glowType = LodestoneRenderTypeRegistry.ADDITIVE_TEXTURE.applyAndCache(
                    RenderTypeToken.createCachedToken(Decals.GLOW));
            var glow = VFXBuilders.createWorld().replaceBufferSource(buffers).setRenderType(glowType)
                    .setLight(LightTexture.FULL_BRIGHT);
            for (Stream s : STREAMS.values()) {
                Entity caster = level.getEntity(s.casterId);
                if (caster == null || caster.isInvisible()) continue;
                boolean selfFp = caster == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
                if (s.emitter == null) {
                    s.blade = null;
                    s.emitter = handOrigin(caster, partial, selfFp);
                    if (Compat.epicFight() && caster instanceof Player player) {
                        Vec3 origin = selfFp ? FirstPersonCompat.modelOrigin(ps) : player.getPosition(partial);
                        if (origin != null) sample(s, player, origin, partial);
                    }
                }
                Vec3 handRel = s.emitter.subtract(camera);
                if (caster.isInvisible() || handRel.lengthSqr() < .035) continue;
                float r = (selfFp ? .105f : .21f) * (1 + .45f * s.intensity);
                ps.pushPose();
                ps.translate(handRel.x, handRel.y, handRel.z);
                ps.mulPose(mc.gameRenderer.getMainCamera().rotation());
                Matrix4f pose = ps.last().pose();
                QUAD[0].set(-r, -r, 0f); QUAD[1].set(r, -r, 0f);
                QUAD[2].set(r, r, 0f); QUAD[3].set(-r, r, 0f);
                glow.setColorRaw(s.tint.getRed()/255f, s.tint.getGreen()/255f, s.tint.getBlue()/255f).setAlpha(0.75f + 0.2f * s.intensity).renderQuad(pose, QUAD);
                float inner = r * 0.48f;
                QUAD[0].set(-inner, -inner, 0f); QUAD[1].set(inner, -inner, 0f);
                QUAD[2].set(inner, inner, 0f); QUAD[3].set(-inner, inner, 0f);
                glow.setColorRaw(0.98f, 0.94f, 1.0f).setAlpha(0.95f).renderQuad(pose, QUAD);
                ps.popPose();
            }
            buffers.endBatch(glowType);
        }

        // 2. Branching lightning tendrils
        var type = LodestoneRenderTypeRegistry.ADDITIVE_TEXTURE.applyAndCache(
                RenderTypeToken.createCachedToken(InstinctLight.WHITE));
        var vfx = VFXBuilders.createWorld().replaceBufferSource(buffers).setRenderType(type)
                .setLight(LightTexture.FULL_BRIGHT);
        Matrix4f pose = ps.last().pose();

        Stroke pen = (points, width, alpha, rgb) -> {
            if (points.size()<2 || alpha<=.01f) return;
            List<Vec3> rel = new ArrayList<>(points.size());
            for (Vec3 point : points) rel.add(point.subtract(camera));
            float r = ((rgb>>16)&255)/255f, g = ((rgb>>8)&255)/255f, b = (rgb&255)/255f;
            pass(vfx,pose,rel,width*3.6f,r,g,b,alpha*.12f);
            pass(vfx,pose,rel,width*1.80f,r,g,b,alpha*.65f);
            pass(vfx,pose,rel,width*.59f,.38f+.62f*r,.38f+.62f*g,.38f+.62f*b,alpha);
        };
        for (Stream s : STREAMS.values()) trace(s,partial,pen);
        for (ReleaseArc arc : RELEASE_ARCS) {
            float t = (arc.age + partial) / arc.life;
            pen.draw(arc.pts, arc.width*(1-.35f*t), 1-t, arc.rgb);
        }
        buffers.endBatch(type);
    }

    private static void pass(VFXBuilders.WorldVFXBuilder vfx, Matrix4f pose, List<Vec3> pts,
                             float width, float r, float g, float b, float a) {
        vfx.setColorRaw(r, g, b).setAlpha(a);
        for (int i = 0; i < pts.size() - 1; i++) {
            // Vertices are already camera-relative. Face the ribbon toward that same origin.
            vfx.renderBeam(pose, pts.get(i), pts.get(i + 1), width, Vec3.ZERO);
        }
    }

    private static void sample(Stream s, Player player, Vec3 origin, float partial) {
        var hand = !player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        var wrist = SaberSockets.wrist(player, hand, partial);
        if (wrist == null) return;
        s.emitter = origin.add(yesman.epicfight.api.utils.math.OpenMatrix4f.transform(wrist, Vec3.ZERO))
                .add(player.getViewVector(partial).scale(.105)).add(0, .09, 0);
        if (SaberItem.lit(player.getItemInHand(hand)) && player.getItemInHand(hand).getItem() instanceof SaberItem saber)
            s.blade = SaberSockets.tips(origin, wrist, saber.design, SaberFx.extension(player.getItemInHand(hand), partial)
                    * com.pinnacle.pop.item.SaberStyle.read(player.getItemInHand(hand)).fine()
                    .scale(com.pinnacle.pop.item.SaberTuning.Dial.LENGTH)).front();
    }

    private static Vec3 handOrigin(Entity caster, float partial, boolean firstPerson) {
        Vec3 look = caster.getViewVector(partial);
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = right.cross(look).normalize();
        double side = (caster instanceof Player pl && pl.getMainArm() == HumanoidArm.LEFT) ? -1.0 : 1.0;
        if (caster instanceof Player p && !p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty()) side *= -1;
        if (firstPerson) {
            return caster.getEyePosition(partial).add(look.scale(0.62)).add(right.scale(0.32 * side)).add(up.scale(-0.22));
        }
        return caster.getEyePosition(partial).add(look.scale(0.75)).add(right.scale(0.40 * side)).add(0, -0.35, 0);
    }

    private ForceLightningFx() {}
}
