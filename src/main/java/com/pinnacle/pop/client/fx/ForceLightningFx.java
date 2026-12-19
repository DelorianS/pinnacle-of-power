package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.compat.ChannelPose;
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
import net.minecraft.world.level.Level;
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
    private static final Color FORCE_ARC = new Color(186, 128, 255);
    private static final Color FORCE_DEEP = new Color(110, 38, 255);

    private static final Color JADE = new Color(0x32FF88);
    private static final Color MINT = new Color(0xDBFFDC);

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
        boolean emerald;
        int age, timeout = 16;
        long seed = 1L;
        LoopSound sound;

        Stream(int casterId) { this.casterId = casterId; }
    }

    private static final class ReleaseArc {
        final List<Vec3> pts;
        final float width;
        final int life;
        int age;

        ReleaseArc(Vec3 a, Vec3 b, float width, int life, RandomSource r) {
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
        int count = Math.min(4, (int) d[3]);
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
        s.intensity = intensity;
        s.timeout = 16;
        s.targets.clear();
        for (int i = 0; i < count; i++) {
            int b = 4 + i * 3;
            if (b + 2 >= d.length) break;
            s.targets.add(new Vec3(d[b], d[b + 1], d[b + 2]));
        }
    }

    static void release(ClientLevel level, Vec3 pos, float intensity) {
        for (int i = 0; i < 8; i++) {
            Vec3 dir = Lode.randomUnit();
            Vec3 end = pos.add(dir.scale(Lode.range(2.2f, 3.8f) * (0.7f + 0.4f * intensity)));
            RELEASE_ARCS.add(new ReleaseArc(pos, end, 0.09f + 0.05f * intensity, 8, Lode.R));
        }
        for (int i = 0; i < 24; i++) {
            Lode.spark(level, pos, Lode.randomUnit().scale(Lode.range(0.32f, 0.78f)),
                    FORCE_WHITE, FORCE_DEEP, 0.72f, 0.06f, 8 + Lode.R.nextInt(5), 0.3f);
        }
        Lode.glow(level, pos, Vec3.ZERO, FORCE_WHITE, FORCE_DEEP, 2.8f + intensity, 7, 0.95f);

        Vec3 ringPos = pos;
        var floor = Debris.surface(level, pos.x, pos.y - 0.5, pos.z);
        if (floor != null) ringPos = new Vec3(pos.x, floor.getY() + 1.0, pos.z);
        Decals.add(Decals.RING, ringPos, 10, 0, (d, t, a) -> {
            d.radius = 0.4f + Easing.EXPO_OUT.ease(t, 0, 1, 1) * (3.2f + 1.2f * intensity);
            d.alpha = 1f - t;
            d.color(0.68f, 0.35f, 1.0f);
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
            s.seed += 17L;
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
                            s.emerald ? MINT : FORCE_WHITE, s.emerald ? JADE : FORCE_ARC, 0.45f, 0.045f, 5 + Lode.R.nextInt(3), 0.25f);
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
            batch.halo(s.emitter, fp ? .14f : .52f, s.emerald ? 0x14FC74 : 0xAA62FF, .72f);
            for (Vec3 target : s.targets) {
                batch.halo(target,.74f,s.emerald ? 0x33F890 : 0x9655FF,.65f);
                batch.spill(target,s.emerald ? 0x24F577 : 0x9955FF,.48f+.28f*s.intensity);
            }
        }
    }

    static void emissive(GlowBatch batch, float partial) {
        for (Stream s : STREAMS.values()) {
            if (s.emitter == null) continue;
            var mc = Minecraft.getInstance();
            boolean first = mc.getCameraEntity() != null && s.casterId == mc.getCameraEntity().getId()
                    && mc.options.getCameraType().isFirstPerson();
            var rand = RandomSource.create(s.seed);
            Vec3 start = s.blade == null ? s.emitter : s.blade;
            if (s.blade != null) batch.arc(Bolts.displace(s.emitter,start,4,.09,rand),.02f,1,s.emerald ? 0x47FFA8 : 0x945FFF);
            for (Vec3 end : s.targets) {
                double len = start.distanceTo(end);
                for (int i = 0; i < 3; i++) {
                    var pts = Bolts.displace(start,end,5,len*.071,rand);
                    float width = (.022f + .016f*s.intensity) * (i == 0 ? 1 : .62f) * (first ? .55f : 1);
                    batch.arc(pts,width,1,s.emerald ? 0x18FF7C : 0x9852FF);
                    Vec3 fork = pts.get(8 + rand.nextInt(17));
                    Vec3 tip = fork.lerp(end,.4).add(Bolts.perp(end.subtract(start).normalize(),rand).scale(.77));
                    batch.arc(Bolts.displace(fork,tip,3,.22,rand),width*.55f,.84f,s.emerald ? 0x1DBB90 : 0x674CFF);
                }
            }
        }
        for (ReleaseArc arc : RELEASE_ARCS)
            batch.arc(arc.pts,arc.width*.5f,Math.max(0,1-(arc.age+partial)/arc.life),0x9955FF);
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
                if (caster == null) continue;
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
                glow.setColorRaw(s.emerald ? .12f : .75f, s.emerald ? 1f : .45f, s.emerald ? .48f : 1f).setAlpha(0.75f + 0.2f * s.intensity).renderQuad(pose, QUAD);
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

        for (Stream s : STREAMS.values()) {
            Entity caster = level.getEntity(s.casterId);
            if (caster == null || s.targets.isEmpty()) continue;
            if (s.emitter == null) continue;
            Vec3 hand = s.emitter.subtract(camera);
            if (s.blade != null) {
                Vec3 tip = s.blade.subtract(camera);
                for (int i = 0; i < 2; i++)
                    drawRibbon(vfx, pose, s.emerald, Bolts.displace(hand, tip, 4, .108, RandomSource.create(s.seed + i)), .024f, .93f);
                hand = tip;
            }
            int tendrils = s.intensity > 0.6f ? 4 : 3;
            float baseW = .043f + .027f * s.intensity;
            if (caster == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) baseW *= .57f;

            for (int ti = 0; ti < s.targets.size(); ti++) {
                Vec3 tgt = s.targets.get(ti).subtract(camera);
                double len = hand.distanceTo(tgt);
                if (len < 0.2) continue;
                int depth = len > 6.5 ? 5 : 4;

                for (int k = 0; k < tendrils; k++) {
                    RandomSource rand = RandomSource.create(s.seed * 131L + ti * 997L + k * 53L);
                    Vec3 end = tgt.add((rand.nextDouble() - 0.5) * 0.35, (rand.nextDouble() - 0.5) * 0.45, (rand.nextDouble() - 0.5) * 0.35);
                    // Launch from a tight cone at the palm before the lightning forks outward.
                    Vec3 neck = hand.lerp(end, Math.min(.18, .33 / len));
                    List<Vec3> pts = Bolts.displace(neck, end, depth, len * .072, rand);
                    drawRibbon(vfx, pose, s.emerald, Bolts.displace(hand, neck, 2, .022, rand), baseW * .32f, .87f);
                    float w = baseW * (k == 0 ? 1.15f : 0.78f);
                    drawRibbon(vfx, pose, s.emerald, pts, w, 1.0f);

                    // Branching side-fork off mid-arc
                    if (pts.size() > 6 && rand.nextFloat() < 0.75f) {
                        int idx = Math.max(2, (int) (pts.size() * (0.25 + rand.nextDouble() * 0.45)));
                        Vec3 forkStart = pts.get(idx);
                        Vec3 dir = end.subtract(hand).normalize();
                        Vec3 fdir = dir.add(Bolts.perp(dir, rand).scale(0.85)).normalize();
                        double flen = len * (0.14 + rand.nextDouble() * 0.22);
                        List<Vec3> fork = Bolts.displace(forkStart, forkStart.add(fdir.scale(flen)), 3, flen * 0.16, rand);
                        drawRibbon(vfx, pose, s.emerald, fork, w * 0.55f, 0.85f);
                    }
                }

                // Crawling surface arcs over struck target
                RandomSource surfRand = RandomSource.create(s.seed * 73L + ti * 313L);
                for (int a = 0; a < 2; a++) {
                    Vec3 p0 = tgt.add(Bolts.perp(new Vec3(0, 1, 0), surfRand).scale(0.45));
                    Vec3 p1 = tgt.add(Bolts.perp(new Vec3(1, 0, 0), surfRand).scale(0.65)).add(0, (surfRand.nextDouble() - 0.5) * 0.7, 0);
                    List<Vec3> crawl = Bolts.displace(p0, p1, 3, 0.22, surfRand);
                    drawRibbon(vfx, pose, s.emerald, crawl, baseW * 0.55f, 0.85f);
                }
            }
        }

        for (ReleaseArc arc : RELEASE_ARCS) {
            float t = (arc.age + partial) / arc.life;
            float alpha = 1f - t;
            List<Vec3> relPts = new ArrayList<>(arc.pts.size());
            for (Vec3 p : arc.pts) relPts.add(p.subtract(camera));
            drawRibbon(vfx, pose, false, relPts, arc.width * (1f - 0.35f * t), alpha);
        }

        buffers.endBatch(type);
    }

    private static void drawRibbon(VFXBuilders.WorldVFXBuilder vfx, Matrix4f pose, boolean emerald, List<Vec3> pts, float w, float alpha) {
        if (pts.size() < 2 || alpha <= 0.01f) return;
        if (emerald) {
            pass(vfx, pose, pts, w * 3.8f, .02f, .97f, .25f, alpha * .14f);
            pass(vfx, pose, pts, w * 1.96f, .12f, 1f, .43f, alpha * .4f);
            pass(vfx, pose, pts, w, .76f, 1f, .82f, alpha);
            return;
        }
        pass(vfx, pose, pts, w * 3.8f, 0.48f, 0.16f, 1.0f, alpha * 0.14f);
        pass(vfx, pose, pts, w * 1.96f, 0.66f, 0.50f, 1.0f, alpha * 0.38f);
        pass(vfx, pose, pts, w, 0.97f, 0.94f, 1.0f, alpha);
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
