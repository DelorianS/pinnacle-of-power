package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pinnacle.pop.power.impl.VoxelSwarm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Client-side 3D skin-voxel swarm renderer for {@link VoxelSwarm} and {@link com.pinnacle.pop.power.impl.VoxelLegion}.
 * Splits the player's actual skin into crisp 3D voxel cubes that flow as comet rivers, orbiting command storms,
 * hunting voxel torrents, homing recall streams, and flash-manifested combat phantoms.
 */
public final class VoxelSwarms {
    private static final float PX = 0.9375f / 16f;
    private static final float VOXEL_SIZE = 2f * PX;
    private static final int MAX_LOOSE = 250;
    private static final int MAX_RECALL = 180;
    private static final int HISTORY_LEN = 8;
    private static final ResourceLocation FALLBACK_SKIN =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/player/wide/steve.png");
    private static final BlockPos.MutableBlockPos LIGHT_POS = new BlockPos.MutableBlockPos();
    private static final Vector3f SHRED_AXIS = new Vector3f(0.4f, 1f, 0.3f).normalize();
    private static final Vector3f ASSAULT_AXIS = new Vector3f(0.2f, 0.8f, 0.6f).normalize();

    private static final List<VoxelDef> TEMPLATE = buildTemplate();
    private static final List<DashSwarm> DASHES = new ArrayList<>();
    private static final List<ShredSwarm> SHREDS = new ArrayList<>();
    private static final List<AssaultSwarm> ASSAULTS = new ArrayList<>();
    private static final List<LegionGroup> LEGIONS = new ArrayList<>();
    private static final List<StrikePhantom> PHANTOMS = new ArrayList<>();
    private static final List<RecallCube> RECALLS = new ArrayList<>();
    private static final List<LooseCube> LOOSE = new ArrayList<>();

    private static PlayerModel<AbstractClientPlayer> wideModel, slimModel;

    record DashTrail(Vec3 start, Vec3 dest, double arcHeight, float progress, boolean firstPersonSelf) {}
    record StreamTrail(int casterId, boolean hunting, Vec3[] points, int count) {}

    private record VoxelDef(
            float lx, float ly, float lz,
            int px, int py,
            boolean isHead, int hatPx, int hatPy,
            int armSide // 0 = body/head/leg, -1 = right arm, 1 = left arm
    ) {}

    private static final class VoxelFlight {
        final VoxelDef def;
        final float departDelay, arriveLead;
        final float swirlRadius, swirlPhase, swirlFreq, trailLag;
        final Vector3f spinAxis;
        final float spinSpeed;

        VoxelFlight(VoxelDef def) {
            this.def = def;
            this.departDelay = Lode.range(0f, 0.16f);
            this.arriveLead = Lode.range(0f, 0.16f);
            this.swirlRadius = Lode.range(0.14f, 0.52f);
            this.swirlPhase = Lode.range(0f, (float) (Math.PI * 2));
            this.swirlFreq = Lode.range(1.6f, 3.0f) * (Lode.R.nextBoolean() ? 1f : -1f);
            this.trailLag = Lode.range(0f, 1.35f);
            Vec3 ax = Lode.randomUnit();
            this.spinAxis = new Vector3f((float) ax.x, (float) ax.y, (float) ax.z).normalize();
            this.spinSpeed = Lode.range(28f, 65f) * (Lode.R.nextBoolean() ? 1f : -1f);
        }
    }

    private static final class DashSwarm {
        final int entityId;
        final ResourceLocation skin;
        final boolean slim;
        final Vec3 start, dest;
        final double arcHeight;
        final int duration;
        final float startYaw;
        final List<VoxelFlight> voxels;
        int age;

        DashSwarm(int entityId, ResourceLocation skin, boolean slim, Vec3 start, Vec3 dest,
                  double arcHeight, int duration, float startYaw) {
            this.entityId = entityId;
            this.skin = skin;
            this.slim = slim;
            this.start = start;
            this.dest = dest;
            this.arcHeight = arcHeight;
            this.duration = Math.max(1, duration);
            this.startYaw = startYaw;
            this.voxels = new ArrayList<>(TEMPLATE.size());
            for (VoxelDef d : TEMPLATE) this.voxels.add(new VoxelFlight(d));
        }
    }

    private static final class ShredSwarm {
        final int casterId, targetId, duration;
        final ResourceLocation skin;
        final List<VoxelDef> cubes;
        final float[] phase, radius, heightFrac, speed;
        int age;

        ShredSwarm(int casterId, int targetId, int duration, ResourceLocation skin) {
            this.casterId = casterId;
            this.targetId = targetId;
            this.duration = Math.max(10, duration);
            this.skin = skin;
            int n = 28;
            this.cubes = sampleCubes(n);
            this.phase = new float[n];
            this.radius = new float[n];
            this.heightFrac = new float[n];
            this.speed = new float[n];
            for (int i = 0; i < n; i++) {
                phase[i] = Lode.range(0f, (float) (Math.PI * 2));
                radius[i] = Lode.range(0.48f, 1.15f);
                heightFrac[i] = Lode.range(0.15f, 0.9f);
                speed[i] = Lode.range(0.45f, 0.85f) * (i % 2 == 0 ? 1f : -1f);
            }
        }
    }

    private static final class AssaultSwarm {
        final int casterId, targetId, duration;
        final ResourceLocation skin;
        final List<VoxelDef> cubes;
        final float[] phase, radius, heightFrac, speed;
        int age;

        AssaultSwarm(int casterId, int targetId, int duration, ResourceLocation skin) {
            this.casterId = casterId;
            this.targetId = targetId;
            this.duration = Math.max(14, duration);
            this.skin = skin;
            int n = 72;
            this.cubes = sampleCubes(n);
            this.phase = new float[n];
            this.radius = new float[n];
            this.heightFrac = new float[n];
            this.speed = new float[n];
            for (int i = 0; i < n; i++) {
                phase[i] = Lode.range(0f, (float) (Math.PI * 2));
                radius[i] = Lode.range(0.42f, 1.5f);
                heightFrac[i] = Lode.range(0.08f, 1.05f);
                speed[i] = Lode.range(0.55f, 0.95f) * (i % 2 == 0 ? 1f : -1f);
            }
        }
    }

    private static final class LegionStream {
        final int id;
        double x, y, z, px, py, pz, tx, ty, tz;
        float yaw, prevYaw, targetYaw;
        boolean hunting;
        int age, lungeTicks;
        Vec3 lungeDir = Vec3.ZERO;
        final Vec3[] history = new Vec3[HISTORY_LEN];
        int historyCount = 1;
        final List<VoxelDef> cubes;
        final float[] phase, radius, spinSpeed;
        final Vector3f[] spinAxes;

        LegionStream(int id, double x, double y, double z, float yaw, boolean hunting) {
            this.id = id;
            this.x = this.px = this.tx = x;
            this.y = this.py = this.ty = y;
            this.z = this.pz = this.tz = z;
            this.yaw = this.prevYaw = this.targetYaw = yaw;
            this.hunting = hunting;
            this.history[0] = new Vec3(x, y + 0.9, z);
            int n = 36;
            this.cubes = sampleCubes(n);
            this.phase = new float[n];
            this.radius = new float[n];
            this.spinSpeed = new float[n];
            this.spinAxes = new Vector3f[n];
            for (int i = 0; i < n; i++) {
                phase[i] = Lode.range(0f, (float) (Math.PI * 2));
                radius[i] = Lode.range(0.12f, 0.44f);
                spinSpeed[i] = Lode.range(22f, 52f) * (i % 2 == 0 ? 1f : -1f);
                Vec3 ax = Lode.randomUnit();
                spinAxes[i] = new Vector3f((float) ax.x, (float) ax.y, (float) ax.z).normalize();
            }
        }

        void pushHistory(Vec3 head) {
            if (history[0] != null && history[0].distanceToSqr(head) < 0.002) return;
            int limit = Math.min(historyCount, HISTORY_LEN - 1);
            for (int i = limit; i >= 1; i--) history[i] = history[i - 1];
            history[0] = head;
            if (historyCount < HISTORY_LEN) historyCount++;
        }

        Vec3 sampleHistory(float u) {
            if (historyCount <= 1) return history[0];
            float f = Mth.clamp(u, 0f, 1f) * (historyCount - 1);
            int i0 = Math.min((int) f, historyCount - 1);
            int i1 = Math.min(i0 + 1, historyCount - 1);
            return history[i0].lerp(history[i1], f - i0);
        }
    }

    private static final class LegionGroup {
        final int casterId;
        final ResourceLocation skin;
        final boolean slim;
        final Map<Integer, LegionStream> streams = new LinkedHashMap<>();
        int age, lastSyncAge;

        LegionGroup(int casterId, ResourceLocation skin, boolean slim) {
            this.casterId = casterId;
            this.skin = skin;
            this.slim = slim;
        }
    }

    private static final class StrikePhantom {
        final ResourceLocation skin;
        final boolean slim;
        final Vec3 pos, travel;
        final float yaw;
        final int side, life;
        int age;

        StrikePhantom(ResourceLocation skin, boolean slim, Vec3 pos, Vec3 travel, float yaw, int side, int life) {
            this.skin = skin;
            this.slim = slim;
            this.pos = pos;
            this.travel = travel;
            this.yaw = yaw;
            this.side = side;
            this.life = Math.max(1, life);
        }
    }

    private static final class RecallCube {
        final int casterId;
        final ResourceLocation skin;
        final VoxelDef def;
        final Vec3 start, arcPeak;
        final float spinSpeed;
        final Vector3f axis;
        int age;
        final int life;

        RecallCube(int casterId, ResourceLocation skin, VoxelDef def, Vec3 start, Vec3 arcPeak, int life) {
            this.casterId = casterId;
            this.skin = skin;
            this.def = def;
            this.start = start;
            this.arcPeak = arcPeak;
            this.life = Math.max(4, life);
            Vec3 a = Lode.randomUnit();
            this.axis = new Vector3f((float) a.x, (float) a.y, (float) a.z).normalize();
            this.spinSpeed = Lode.range(24f, 54f) * (Lode.R.nextBoolean() ? 1f : -1f);
        }
    }

    private static final class LooseCube {
        final ResourceLocation skin;
        final VoxelDef def;
        double x, y, z, px, py, pz, vx, vy, vz, floorY;
        float scale, angle, prevAngle, spin;
        final Vector3f axis;
        int age, life;

        LooseCube(ResourceLocation skin, VoxelDef def, Vec3 pos, Vec3 vel, double floorY, float scale, int life) {
            this.skin = skin;
            this.def = def;
            this.x = this.px = pos.x;
            this.y = this.py = pos.y;
            this.z = this.pz = pos.z;
            this.vx = vel.x;
            this.vy = vel.y;
            this.vz = vel.z;
            this.floorY = floorY;
            this.scale = scale;
            this.life = life;
            Vec3 a = Lode.randomUnit();
            this.axis = new Vector3f((float) a.x, (float) a.y, (float) a.z).normalize();
            this.spin = Lode.range(14f, 34f) * (Lode.R.nextBoolean() ? 1f : -1f);
        }
    }

    private record QueuedCube(
            double x, double y, double z,
            float size, float yawRad, Vector3f spinAxis, float spinDeg,
            int px, int py, boolean hat, int hatPx, int hatPy,
            float tint, boolean emissive
    ) {}

    // ------------------------------------------------------------------ public API

    static void interrupt(int casterId) {
        DASHES.removeIf(d -> d.entityId == casterId);
        SHREDS.removeIf(s -> s.casterId == casterId);
        ASSAULTS.removeIf(a -> a.casterId == casterId);
    }

    public static void startDash(Level level, int entityId, Vec3 start, Vec3 dest, double arcHeight, int duration, float startYaw) {
        DASHES.removeIf(d -> d.entityId == entityId);
        SkinInfo info = resolveSkin(level, entityId);
        DASHES.add(new DashSwarm(entityId, info.skin, info.slim, start, dest, arcHeight, duration, startYaw));
    }

    public static void startShred(Level level, int casterId, int targetId, int duration) {
        SkinInfo info = resolveSkin(level, casterId);
        SHREDS.add(new ShredSwarm(casterId, targetId, duration, info.skin));
    }

    public static void startAssault(Level level, int casterId, int targetId, int duration) {
        SkinInfo info = resolveSkin(level, casterId);
        ASSAULTS.add(new AssaultSwarm(casterId, targetId, duration, info.skin));
    }

    public static void startLegion(Level level, int casterId, int count, int duration) {
        LEGIONS.removeIf(g -> g.casterId == casterId);
        SkinInfo info = resolveSkin(level, casterId);
        LEGIONS.add(new LegionGroup(casterId, info.skin, info.slim));
    }

    public static void syncLegion(Level level, double[] d) {
        if (d.length < 2) return;
        int casterId = (int) d[0];
        int count = (int) d[1];
        LegionGroup group = null;
        for (LegionGroup g : LEGIONS) {
            if (g.casterId == casterId) { group = g; break; }
        }
        if (group == null) {
            SkinInfo info = resolveSkin(level, casterId);
            group = new LegionGroup(casterId, info.skin, info.slim);
            LEGIONS.add(group);
        }
        group.lastSyncAge = group.age;

        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < count; i++) {
            int base = 2 + i * 6;
            if (base + 5 >= d.length) break;
            int id = (int) d[base];
            double tx = d[base + 1], ty = d[base + 2], tz = d[base + 3];
            float tyaw = (float) d[base + 4];
            boolean hunting = d[base + 5] >= 0;
            seen.add(id);
            LegionStream stream = group.streams.get(id);
            if (stream == null) {
                group.streams.put(id, new LegionStream(id, tx, ty, tz, tyaw, hunting));
            } else {
                stream.tx = tx;
                stream.ty = ty;
                stream.tz = tz;
                stream.targetYaw = tyaw;
                stream.hunting = hunting;
            }
        }
        group.streams.keySet().retainAll(seen);
    }

    public static void strikeLegion(Level level, int casterId, int cloneId, Vec3 from, int targetId) {
        Entity target = level.getEntity(targetId);
        Vec3 targetPos = target != null ? target.position() : from;
        Vec3 targetCenter = target != null ? target.position().add(0.0, target.getBbHeight() * 0.5, 0.0) : from;
        Vec3 dir = targetCenter.subtract(from);
        Vec3 horiz = new Vec3(dir.x, 0.0, dir.z);
        Vec3 unit = horiz.lengthSqr() > 1e-4 ? horiz.normalize() : new Vec3(0, 0, 1);

        for (LegionGroup g : LEGIONS) {
            if (g.casterId == casterId) {
                LegionStream s = g.streams.get(cloneId);
                if (s != null) {
                    s.lungeTicks = 5;
                    s.lungeDir = dir.lengthSqr() > 1e-4 ? dir.normalize() : Vec3.ZERO;
                }
                break;
            }
        }

        SkinInfo info = resolveSkin(level, casterId);
        float yaw = (float) Math.toDegrees(Math.atan2(-unit.x, unit.z));
        int side = (cloneId & 1) == 0 ? 1 : -1;
        Vec3 phantomStart = targetPos.subtract(unit.scale(1.1));
        if (PHANTOMS.size() >= 24) PHANTOMS.remove(0);
        PHANTOMS.add(new StrikePhantom(info.skin, info.slim, phantomStart, unit.scale(0.95), yaw, side, 8));

        double floorY = target != null ? target.getY() : targetCenter.y;
        for (int i = 0; i < 12 && LOOSE.size() < MAX_LOOSE; i++) {
            VoxelDef def = TEMPLATE.get(Lode.R.nextInt(TEMPLATE.size()));
            Vec3 rdir = Lode.randomUnit();
            Vec3 vel = unit.scale(Lode.range(0.18f, 0.38f)).add(rdir.x * 0.25, Math.abs(rdir.y) * 0.25 + 0.06, rdir.z * 0.25);
            LOOSE.add(new LooseCube(info.skin, def, targetCenter.add(rdir.scale(0.2)), vel, floorY,
                    VOXEL_SIZE * Lode.range(0.85f, 1.15f), 16 + Lode.R.nextInt(8)));
        }
    }

    public static void endLegion(Level level, int casterId) {
        Entity caster = level.getEntity(casterId);
        Vec3 casterCenter = caster != null ? caster.position().add(0.0, 1.0, 0.0) : null;
        for (int i = LEGIONS.size() - 1; i >= 0; i--) {
            LegionGroup g = LEGIONS.get(i);
            if (g.casterId != casterId) continue;
            for (LegionStream s : g.streams.values()) {
                Vec3 from = new Vec3(s.x, s.y + 0.9, s.z);
                for (int k = 0; k < 12 && RECALLS.size() < MAX_RECALL; k++) {
                    VoxelDef def = s.cubes.get(k % s.cubes.size());
                    Vec3 seed = from.add(Lode.randomUnit().scale(0.45));
                    Vec3 mid = casterCenter != null ? seed.lerp(casterCenter, 0.45) : seed;
                    Vec3 peak = mid.add(Lode.range(-0.9f, 0.9f), Lode.range(0.8f, 2.2f), Lode.range(-0.9f, 0.9f));
                    RECALLS.add(new RecallCube(casterId, g.skin, def, seed, peak, 9 + Lode.R.nextInt(4)));
                }
            }
            LEGIONS.remove(i);
        }
    }

    public static void burstStrike(Level level, int casterId, int targetId, boolean heavy) {
        Entity target = level.getEntity(targetId);
        if (target == null) return;
        SkinInfo info = resolveSkin(level, casterId);
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        if (heavy) {
            Entity caster = level.getEntity(casterId);
            Vec3 from = caster != null ? caster.position() : c;
            Vec3 horiz = new Vec3(target.getX() - from.x, 0.0, target.getZ() - from.z);
            Vec3 unit = horiz.lengthSqr() > 1e-4 ? horiz.normalize() : new Vec3(0, 0, 1);
            float yaw = (float) Math.toDegrees(Math.atan2(-unit.x, unit.z));
            if (PHANTOMS.size() >= 24) PHANTOMS.remove(0);
            PHANTOMS.add(new StrikePhantom(info.skin, info.slim, target.position().subtract(unit.scale(1.0)),
                    unit.scale(0.85), yaw, 1, 7));
        }

        int count = heavy ? 16 : 9;
        double floorY = target.getY();
        for (int i = 0; i < count && LOOSE.size() < MAX_LOOSE; i++) {
            VoxelDef def = TEMPLATE.get(Lode.R.nextInt(TEMPLATE.size()));
            Vec3 dir = Lode.randomUnit();
            Vec3 vel = new Vec3(dir.x * 0.34, Math.abs(dir.y) * 0.28 + 0.08, dir.z * 0.34);
            LOOSE.add(new LooseCube(info.skin, def, c.add(dir.scale(0.25)), vel, floorY,
                    VOXEL_SIZE * Lode.range(0.85f, 1.15f), 18 + Lode.R.nextInt(8)));
        }
    }

    public static void burstReform(Level level, Vec3 c, int hitCount) {
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation skin = mc.player != null ? mc.player.getSkinTextureLocation() : FALLBACK_SKIN;
        int count = Math.min(26, 8 + hitCount * 4);
        double floorY = c.y;
        for (int i = 0; i < count && LOOSE.size() < MAX_LOOSE; i++) {
            VoxelDef def = TEMPLATE.get(Lode.R.nextInt(TEMPLATE.size()));
            Vec3 h = Lode.randomHorizontal();
            Vec3 vel = new Vec3(h.x * Lode.range(0.16f, 0.36f), Lode.range(0.14f, 0.34f), h.z * Lode.range(0.16f, 0.36f));
            LOOSE.add(new LooseCube(skin, def, c.add(h.scale(0.35)).add(0, Lode.range(0.2f, 1.2f), 0),
                    vel, floorY, VOXEL_SIZE * Lode.range(0.85f, 1.1f), 18 + Lode.R.nextInt(10)));
        }
    }

    public static boolean isPlayerHidden(int entityId) {
        for (DashSwarm d : DASHES) {
            if (d.entityId == entityId && d.age <= d.duration) return true;
        }
        return false;
    }

    /** Smoothly drives the local player's client velocity along the dash spline at full frame rate. */
    public static void tickLocalMovement(Player localPlayer) {
        for (DashSwarm d : DASHES) {
            if (d.entityId == localPlayer.getId() && d.age < d.duration) {
                double u = (double) (d.age + 1) / d.duration;
                Vec3 nextPos = VoxelSwarm.evalPath(d.start, d.dest, d.arcHeight, u);
                Vec3 vel = nextPos.subtract(localPlayer.position());
                if (vel.lengthSqr() > 4.8 * 4.8) vel = vel.normalize().scale(4.8);
                localPlayer.setDeltaMovement(vel);
                localPlayer.fallDistance = 0;
                return;
            }
        }
    }

    static void collectDashTrails(Minecraft mc, float partial, List<DashTrail> out) {
        Level level = mc.level;
        if (level == null) return;
        for (DashSwarm d : DASHES) {
            float progress = Mth.clamp((d.age + partial) / d.duration, 0f, 1f);
            Entity ent = level.getEntity(d.entityId);
            boolean selfFp = ent == mc.player && mc.options.getCameraType().isFirstPerson();
            out.add(new DashTrail(d.start, d.dest, d.arcHeight, progress, selfFp));
        }
    }

    static void collectStreamTrails(float partial, List<StreamTrail> out) {
        for (LegionGroup g : LEGIONS) {
            for (LegionStream s : g.streams.values()) {
                Vec3[] pts = new Vec3[s.historyCount];
                pts[0] = new Vec3(Mth.lerp(partial, s.px, s.x),
                        Mth.lerp(partial, s.py, s.y) + 0.9,
                        Mth.lerp(partial, s.pz, s.z));
                for (int i = 1; i < s.historyCount; i++) {
                    pts[i] = s.history[i];
                }
                out.add(new StreamTrail(g.casterId, s.hunting, pts, s.historyCount));
            }
        }
    }

    static void tick() {
        for (int i = DASHES.size() - 1; i >= 0; i--) {
            DashSwarm d = DASHES.get(i);
            d.age++;
            if (d.age > d.duration + 1) DASHES.remove(i);
        }
        for (int i = SHREDS.size() - 1; i >= 0; i--) {
            ShredSwarm s = SHREDS.get(i);
            s.age++;
            if (s.age > s.duration + 8) SHREDS.remove(i);
        }
        for (int i = ASSAULTS.size() - 1; i >= 0; i--) {
            AssaultSwarm a = ASSAULTS.get(i);
            a.age++;
            if (a.age > a.duration + 8) ASSAULTS.remove(i);
        }
        for (int i = LEGIONS.size() - 1; i >= 0; i--) {
            LegionGroup g = LEGIONS.get(i);
            g.age++;
            if (g.age - g.lastSyncAge > 40) {
                LEGIONS.remove(i);
                continue;
            }
            for (LegionStream s : g.streams.values()) {
                s.px = s.x; s.py = s.y; s.pz = s.z;
                s.prevYaw = s.yaw;
                s.x = Mth.lerp(0.58, s.x, s.tx);
                s.y = Mth.lerp(0.58, s.y, s.ty);
                s.z = Mth.lerp(0.58, s.z, s.tz);
                s.yaw = Mth.rotLerp(0.45f, s.prevYaw, s.targetYaw);
                s.pushHistory(new Vec3(s.x, s.y + 0.9, s.z));
                s.age++;
                if (s.lungeTicks > 0) s.lungeTicks--;
            }
        }
        PHANTOMS.removeIf(p -> ++p.age >= p.life);
        RECALLS.removeIf(r -> ++r.age >= r.life);
        for (int i = LOOSE.size() - 1; i >= 0; i--) {
            LooseCube c = LOOSE.get(i);
            if (++c.age > c.life) { LOOSE.remove(i); continue; }
            c.px = c.x; c.py = c.y; c.pz = c.z;
            c.prevAngle = c.angle;
            c.vy -= 0.065;
            c.x += c.vx; c.y += c.vy; c.z += c.vz;
            c.vx *= 0.94; c.vz *= 0.94;
            c.angle += c.spin;
            if (c.y < c.floorY && c.vy < 0) {
                c.y = c.floorY;
                c.vy *= -0.35;
                c.vx *= 0.55;
                c.vz *= 0.55;
                c.spin *= 0.45f;
            }
        }
    }

    static void render(PoseStack ps, MultiBufferSource.BufferSource buffers, float partial, Vec3 cam) {
        if (DASHES.isEmpty() && SHREDS.isEmpty() && ASSAULTS.isEmpty() && LEGIONS.isEmpty()
                && PHANTOMS.isEmpty() && RECALLS.isEmpty() && LOOSE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        Map<ResourceLocation, List<QueuedCube>> batches = new LinkedHashMap<>();
        collectDashes(mc, level, partial, cam, batches);
        collectShreds(level, partial, batches);
        collectAssaults(level, partial, batches);
        collectLegions(level, partial, batches);
        collectRecalls(level, partial, batches);
        collectLoose(partial, batches);

        for (var entry : batches.entrySet()) {
            ResourceLocation skin = entry.getKey();
            List<QueuedCube> cubes = entry.getValue();
            if (cubes.isEmpty()) continue;

            VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(skin));
            for (QueuedCube q : cubes) {
                int light = q.emissive ? LightTexture.FULL_BRIGHT
                        : LevelRenderer.getLightColor(level, LIGHT_POS.set(Mth.floor(q.x), Mth.floor(q.y + 0.1), Mth.floor(q.z)));
                drawCube(ps, solid, q.x - cam.x, q.y - cam.y, q.z - cam.z, q.size,
                        q.yawRad, q.spinAxis, q.spinDeg, q.px, q.py, q.tint, light);
            }

            VertexConsumer hat = buffers.getBuffer(RenderType.entityCutoutNoCull(skin));
            for (QueuedCube q : cubes) {
                if (!q.hat) continue;
                int light = q.emissive ? LightTexture.FULL_BRIGHT
                        : LevelRenderer.getLightColor(level, LIGHT_POS.set(Mth.floor(q.x), Mth.floor(q.y + 0.1), Mth.floor(q.z)));
                drawCube(ps, hat, q.x - cam.x, q.y - cam.y, q.z - cam.z, q.size * 1.07f,
                        q.yawRad, q.spinAxis, q.spinDeg, q.hatPx, q.hatPy, q.tint, light);
            }
        }
        buffers.endBatch();

        if (!PHANTOMS.isEmpty()) {
            renderPhantoms(ps, buffers, partial, cam);
        }
    }

    static void clear() {
        DASHES.clear();
        SHREDS.clear();
        ASSAULTS.clear();
        LEGIONS.clear();
        PHANTOMS.clear();
        RECALLS.clear();
        LOOSE.clear();
        wideModel = slimModel = null;
    }

    // ------------------------------------------------------------------ collectors

    private static void collectDashes(Minecraft mc, Level level, float partial, Vec3 cam,
                                      Map<ResourceLocation, List<QueuedCube>> batches) {
        Vec3 camLook = null;
        if (mc.options.getCameraType().isFirstPerson() && mc.player != null) {
            camLook = mc.player.getViewVector(partial);
        }

        for (DashSwarm d : DASHES) {
            List<QueuedCube> out = batches.computeIfAbsent(d.skin, k -> new ArrayList<>(d.voxels.size()));
            float globalT = Mth.clamp((d.age + partial) / d.duration, 0f, 1f);
            Entity ent = level.getEntity(d.entityId);
            float liveYaw = ent instanceof LivingEntity le ? Mth.lerp(partial, le.yBodyRotO, le.yBodyRot) : d.startYaw;
            Vec3 liveDest = ent != null && globalT > 0.72f ? ent.getPosition(partial) : d.dest;
            boolean isFirstPersonSelf = ent == mc.player && camLook != null;

            Vec3 dashDir = d.dest.subtract(d.start);
            Vec3 fwd = dashDir.lengthSqr() > 1e-4 ? dashDir.normalize() : new Vec3(0, 0, 1);
            Vec3 up = Math.abs(fwd.y) < 0.92 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
            Vec3 right = fwd.cross(up).normalize();
            Vec3 orthoUp = right.cross(fwd).normalize();

            for (VoxelFlight vf : d.voxels) {
                float span = Math.max(0.15f, 1f - vf.departDelay - vf.arriveLead);
                float localT = Mth.clamp((globalT - vf.departDelay) / span, 0f, 1f);

                Vec3 spine = VoxelSwarm.evalPath(d.start, liveDest, d.arcHeight, localT);
                float swirlEnv = (float) Math.sin(Math.PI * localT);
                double angle = vf.swirlPhase + localT * vf.swirlFreq * Math.PI * 2.0;
                double rad = vf.swirlRadius * swirlEnv;
                Vec3 swirlOff = right.scale(Math.cos(angle) * rad)
                        .add(orthoUp.scale(Math.sin(angle) * rad))
                        .subtract(fwd.scale(vf.trailLag * swirlEnv));

                VoxelDef def = vf.def;
                float lx = def.lx;
                if (d.slim && def.armSide != 0) lx += def.armSide * (-0.5f * PX);

                float yawDeg = Mth.lerp(localT, d.startYaw, liveYaw);
                double yawRad = Math.toRadians(yawDeg);
                double sin = Math.sin(yawRad), cos = Math.cos(yawRad);
                double wx = lx * cos - def.lz * sin;
                double wz = lx * sin + def.lz * cos;
                Vec3 bodyOff = new Vec3(wx, def.ly, wz).scale(1.0 - 0.65 * swirlEnv);

                Vec3 pos = spine.add(bodyOff).add(swirlOff);

                if (isFirstPersonSelf) {
                    Vec3 fromCam = pos.subtract(cam);
                    double camDist = fromCam.length();
                    if (camDist < 1.15) {
                        Vec3 radial = fromCam.subtract(camLook.scale(fromCam.dot(camLook)));
                        if (radial.lengthSqr() < 1e-4) radial = right;
                        else radial = radial.normalize();
                        pos = pos.add(radial.scale(1.15 - camDist));
                    }
                }

                float spinDeg = swirlEnv * vf.spinSpeed * (d.age + partial) * 0.45f;
                float tint = 0.24f * swirlEnv;
                out.add(new QueuedCube(pos.x, pos.y, pos.z, VOXEL_SIZE, (float) -yawRad,
                        vf.spinAxis, spinDeg, def.px, def.py, def.isHead, def.hatPx, def.hatPy, tint, swirlEnv > 0.35f));
            }
        }
    }

    private static void collectShreds(Level level, float partial, Map<ResourceLocation, List<QueuedCube>> batches) {
        for (ShredSwarm s : SHREDS) {
            Entity target = level.getEntity(s.targetId);
            Entity caster = level.getEntity(s.casterId);
            if (target == null && caster == null) continue;
            Vec3 tc = target != null ? target.getPosition(partial).add(0, target.getBbHeight() * 0.5, 0)
                    : caster.getPosition(partial).add(0, 1.0, 0);
            Vec3 cc = caster != null ? caster.getPosition(partial).add(0, 1.0, 0) : tc;

            List<QueuedCube> out = batches.computeIfAbsent(s.skin, k -> new ArrayList<>(s.cubes.size()));
            float age = s.age + partial;
            float returnT = age > s.duration ? Mth.clamp((age - s.duration) / 8f, 0f, 1f) : 0f;

            for (int i = 0; i < s.cubes.size(); i++) {
                VoxelDef def = s.cubes.get(i);
                float ang = s.phase[i] + age * s.speed[i];
                float bite = 0.72f + 0.28f * Mth.sin(age * 0.65f + s.phase[i]);
                double r = s.radius[i] * bite * (1f - returnT);
                double yOff = (s.heightFrac[i] - 0.5f) * (target != null ? target.getBbHeight() : 1.4f);
                Vec3 orbitPos = tc.add(Math.cos(ang) * r, yOff, Math.sin(ang) * r);
                Vec3 pos = orbitPos.lerp(cc, returnT);
                float size = VOXEL_SIZE * 0.9f * (1f - 0.55f * returnT);
                out.add(new QueuedCube(pos.x, pos.y, pos.z, size, 0f,
                        SHRED_AXIS, age * 24f,
                        def.px, def.py, def.isHead, def.hatPx, def.hatPy, 0.22f, true));
            }
        }
    }

    private static void collectAssaults(Level level, float partial, Map<ResourceLocation, List<QueuedCube>> batches) {
        for (AssaultSwarm a : ASSAULTS) {
            Entity caster = level.getEntity(a.casterId);
            Entity target = level.getEntity(a.targetId);
            if (caster == null && target == null) continue;
            Vec3 cc = caster != null ? caster.getPosition(partial).add(0, 1.0, 0)
                    : target.getPosition(partial).add(0, 1.0, 0);
            Vec3 tc = target != null ? target.getPosition(partial).add(0, target.getBbHeight() * 0.55, 0) : cc;

            List<QueuedCube> out = batches.computeIfAbsent(a.skin, k -> new ArrayList<>(a.cubes.size()));
            float age = a.age + partial;
            float launchT = Mth.clamp(age / 4f, 0f, 1f);
            float returnT = age > a.duration ? Mth.clamp((age - a.duration) / 8f, 0f, 1f) : 0f;
            float active = launchT * (1f - returnT);

            for (int i = 0; i < a.cubes.size(); i++) {
                VoxelDef def = a.cubes.get(i);
                float ang = a.phase[i] + age * a.speed[i];
                double r = a.radius[i] * active;
                double yOff = (a.heightFrac[i] - 0.5f) * 1.6f * active;
                Vec3 base = launchT < 1f ? cc.lerp(tc, launchT) : tc.lerp(cc, returnT);
                Vec3 pos = base.add(Math.cos(ang) * r, yOff, Math.sin(ang) * r);
                float size = VOXEL_SIZE * (0.45f + 0.55f * active);
                out.add(new QueuedCube(pos.x, pos.y, pos.z, size, 0f,
                        ASSAULT_AXIS, age * 28f,
                        def.px, def.py, def.isHead, def.hatPx, def.hatPy, 0.24f * active, true));
            }
        }
    }

    private static void collectLegions(Level level, float partial, Map<ResourceLocation, List<QueuedCube>> batches) {
        for (LegionGroup g : LEGIONS) {
            List<QueuedCube> out = batches.computeIfAbsent(g.skin,
                    k -> new ArrayList<>(g.streams.size() * 36));
            Entity caster = level.getEntity(g.casterId);
            Vec3 casterCenter = caster != null ? caster.getPosition(partial).add(0, 1.0, 0) : null;

            for (LegionStream s : g.streams.values()) {
                double hx = Mth.lerp(partial, s.px, s.x);
                double hy = Mth.lerp(partial, s.py, s.y) + 0.9;
                double hz = Mth.lerp(partial, s.pz, s.z);
                if (s.lungeTicks > 0) {
                    double lunge = (s.lungeTicks - partial) / 5.0 * 0.55;
                    if (lunge > 0.0) {
                        hx += s.lungeDir.x * lunge;
                        hy += s.lungeDir.y * lunge;
                        hz += s.lungeDir.z * lunge;
                    }
                }
                Vec3 headPos = new Vec3(hx, hy, hz);
                float age = s.age + partial;
                float pop = Mth.clamp(age / 4f, 0.25f, 1f);
                int n = s.cubes.size();

                if (s.hunting && s.historyCount >= 2) {
                    Vec3 tailDir = headPos.subtract(s.sampleHistory(1f));
                    Vec3 fwd = tailDir.lengthSqr() > 1e-4 ? tailDir.normalize() : new Vec3(0, 0, 1);
                    Vec3 up = Math.abs(fwd.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
                    Vec3 right = fwd.cross(up).normalize();
                    Vec3 orthoUp = right.cross(fwd).normalize();

                    for (int i = 0; i < n; i++) {
                        VoxelDef def = s.cubes.get(i);
                        float u = i / (float) Math.max(1, n - 1);
                        Vec3 spine = u < 0.12f ? headPos : s.sampleHistory(u);
                        double ang = s.phase[i] + age * 0.55f + u * 6.0;
                        double r = (0.08 + 0.38 * Math.sin(Math.PI * u)) * pop;
                        Vec3 pos = spine.add(right.scale(Math.cos(ang) * r)).add(orthoUp.scale(Math.sin(ang) * r));
                        float size = VOXEL_SIZE * (1.08f - 0.42f * u) * pop;
                        float spinDeg = age * s.spinSpeed[i] * 0.4f;
                        out.add(new QueuedCube(pos.x, pos.y, pos.z, size, 0f, s.spinAxes[i], spinDeg,
                                def.px, def.py, def.isHead, def.hatPx, def.hatPy, 0.26f * (1f - 0.35f * u), true));
                    }
                } else {
                    Vec3 orbitCenter = casterCenter != null ? headPos.lerp(casterCenter, 0.15) : headPos;
                    for (int i = 0; i < n; i++) {
                        VoxelDef def = s.cubes.get(i);
                        float u = i / (float) Math.max(1, n - 1);
                        double ang = s.phase[i] + age * 0.38f + u * 4.5;
                        double r = s.radius[i] * pop;
                        double bob = 0.28 * Math.sin(age * 0.25f + u * 5.0);
                        Vec3 pos = orbitCenter.add(Math.cos(ang) * r, bob, Math.sin(ang) * r);
                        float size = VOXEL_SIZE * (0.95f - 0.35f * u) * pop;
                        float spinDeg = age * s.spinSpeed[i] * 0.32f;
                        out.add(new QueuedCube(pos.x, pos.y, pos.z, size, 0f, s.spinAxes[i], spinDeg,
                                def.px, def.py, def.isHead, def.hatPx, def.hatPy, 0.22f, true));
                    }
                }
            }
        }
    }

    private static void collectRecalls(Level level, float partial, Map<ResourceLocation, List<QueuedCube>> batches) {
        for (RecallCube r : RECALLS) {
            Entity caster = level.getEntity(r.casterId);
            Vec3 end = caster != null ? caster.getPosition(partial).add(0, 1.0, 0) : r.arcPeak;
            float u = Mth.clamp((r.age + partial) / r.life, 0f, 1f);
            float inv = 1f - u;
            Vec3 pos = r.start.scale(inv * inv).add(r.arcPeak.scale(2f * inv * u)).add(end.scale(u * u));
            float size = VOXEL_SIZE * (1f - 0.6f * u);
            if (size <= 0.01f) continue;
            batches.computeIfAbsent(r.skin, k -> new ArrayList<>())
                    .add(new QueuedCube(pos.x, pos.y, pos.z, size, 0f, r.axis, (r.age + partial) * r.spinSpeed,
                            r.def.px, r.def.py, r.def.isHead, r.def.hatPx, r.def.hatPy, 0.28f, true));
        }
    }

    private static void collectLoose(float partial, Map<ResourceLocation, List<QueuedCube>> batches) {
        for (LooseCube c : LOOSE) {
            float rem = c.life - (c.age + partial);
            float s = c.scale * Mth.clamp(rem / 6f, 0f, 1f);
            if (s <= 0.01f) continue;
            double x = Mth.lerp(partial, c.px, c.x);
            double y = Mth.lerp(partial, c.py, c.y);
            double z = Mth.lerp(partial, c.pz, c.z);
            float ang = Mth.lerp(partial, c.prevAngle, c.angle);
            batches.computeIfAbsent(c.skin, k -> new ArrayList<>())
                    .add(new QueuedCube(x, y, z, s, 0f, c.axis, ang,
                            c.def.px, c.def.py, c.def.isHead, c.def.hatPx, c.def.hatPy, 0.2f, true));
        }
    }

    // ------------------------------------------------------------------ strike phantoms

    private static void renderPhantoms(PoseStack ps, MultiBufferSource.BufferSource buffers, float partial, Vec3 cam) {
        if (wideModel == null) {
            var models = Minecraft.getInstance().getEntityModels();
            wideModel = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER), false);
            slimModel = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        }
        for (StrikePhantom p : PHANTOMS) {
            float t = (p.age + partial) / p.life;
            float extend = 1f - (1f - t) * (1f - t) * (1f - t);
            Vec3 rel = p.pos.add(p.travel.scale(extend)).subtract(cam);
            if (rel.add(0, 1, 0).lengthSqr() < 1.1) continue;

            float alpha = (1f - t * t) * 0.84f;
            var model = p.slim ? slimModel : wideModel;
            posePhantom(model, p.side, extend);

            ps.pushPose();
            ps.translate(rel.x, rel.y + 0.7, rel.z);
            ps.mulPose(Axis.YP.rotationDegrees(180f - p.yaw));
            ps.mulPose(Axis.ZP.rotation(p.side * -0.10f * extend));
            ps.mulPose(Axis.XP.rotation(-0.36f));
            ps.scale(-0.9375f, -0.9375f, 0.9375f);
            ps.translate(0, -0.75, 0);

            var type = RenderType.entityTranslucentEmissive(p.skin, false);
            model.renderToBuffer(ps, buffers.getBuffer(type), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    0.45f, 0.96f, 0.53f, alpha);
            buffers.endBatch(type);

            var wash = RenderType.entityTranslucentEmissive(InstinctLight.WHITE, false);
            ps.scale(1.012f, 1.012f, 1.012f);
            model.renderToBuffer(ps, buffers.getBuffer(wash), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    0.38f, 0.95f, 0.46f, alpha * 0.34f);
            buffers.endBatch(wash);

            ps.popPose();
        }
    }

    private static void posePhantom(PlayerModel<?> model, int side, float extend) {
        var lead = side > 0 ? model.rightArm : model.leftArm;
        var rear = side > 0 ? model.leftArm : model.rightArm;
        float twist = side * 0.58f * extend;
        model.body.setRotation(0f, twist, 0f);
        model.head.setRotation(0.24f, -twist * 0.3f, 0f);
        lead.setRotation(-0.78f - 0.72f * extend, -side * 0.24f, side * 0.18f);
        rear.setRotation(0.84f, 0f, -side * 0.28f);
        model.rightArm.z = Mth.sin(twist) * 5f;
        model.leftArm.z = -model.rightArm.z;
        model.rightLeg.setRotation(side * 0.62f, 0f, 0.16f);
        model.leftLeg.setRotation(-side * 0.62f, 0f, -0.16f);
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    // ------------------------------------------------------------------ cube rendering

    private static void drawCube(PoseStack ps, VertexConsumer vc, double x, double y, double z, float size,
                                 float yawRad, Vector3f spinAxis, float spinDeg, int px, int py, float tint, int light) {
        ps.pushPose();
        ps.translate(x, y, z);
        if (yawRad != 0f) ps.mulPose(Axis.YP.rotation(yawRad));
        if (spinDeg != 0f) ps.mulPose(Axis.of(spinAxis).rotationDegrees(spinDeg));

        Matrix4f pose = ps.last().pose();
        Matrix3f norm = ps.last().normal();

        float h = size * 0.5f;
        float u0 = (px + 0.05f) / 64f, u1 = (px + 1.95f) / 64f;
        float v0 = (py + 0.05f) / 64f, v1 = (py + 1.95f) / 64f;

        // +Y (top)
        face(vc, pose, norm, -h, h, -h,  -h, h, h,  h, h, h,  h, h, -h,  0, 1, 0,  u0, v0, u1, v1, 1.00f, tint, light);
        // -Y (bottom)
        face(vc, pose, norm, -h, -h, h,  -h, -h, -h,  h, -h, -h,  h, -h, h,  0, -1, 0,  u0, v0, u1, v1, 0.68f, tint, light);
        // +Z (front)
        face(vc, pose, norm, -h, h, h,  -h, -h, h,  h, -h, h,  h, h, h,  0, 0, 1,  u0, v0, u1, v1, 0.90f, tint, light);
        // -Z (back)
        face(vc, pose, norm, h, h, -h,  h, -h, -h,  -h, -h, -h,  -h, h, -h,  0, 0, -1,  u0, v0, u1, v1, 0.90f, tint, light);
        // +X (east)
        face(vc, pose, norm, h, h, h,  h, -h, h,  h, -h, -h,  h, h, -h,  1, 0, 0,  u0, v0, u1, v1, 0.82f, tint, light);
        // -X (west)
        face(vc, pose, norm, -h, h, -h,  -h, -h, -h,  -h, -h, h,  -h, h, h,  -1, 0, 0,  u0, v0, u1, v1, 0.82f, tint, light);

        ps.popPose();
    }

    private static void face(VertexConsumer vc, Matrix4f pose, Matrix3f norm,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             float nx, float ny, float nz,
                             float u0, float v0, float u1, float v1,
                             float shade, float tint, int light) {
        float r = Math.min(1f, shade * (1f - tint * .20f) + tint * .14f);
        float g = Math.min(1f, shade + tint * .58f);
        float b = Math.min(1f, shade * (1f - tint * .30f) + tint * .10f);
        int ri = (int) (r * 255f), gi = (int) (g * 255f), bi = (int) (b * 255f);

        vc.vertex(pose, x0, y0, z0).color(ri, gi, bi, 255).uv(u0, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, nx, ny, nz).endVertex();
        vc.vertex(pose, x1, y1, z1).color(ri, gi, bi, 255).uv(u0, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, nx, ny, nz).endVertex();
        vc.vertex(pose, x2, y2, z2).color(ri, gi, bi, 255).uv(u1, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, nx, ny, nz).endVertex();
        vc.vertex(pose, x3, y3, z3).color(ri, gi, bi, 255).uv(u1, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, nx, ny, nz).endVertex();
    }

    // ------------------------------------------------------------------ skin template & helpers

    private record SkinInfo(ResourceLocation skin, boolean slim) {}

    private static SkinInfo resolveSkin(Level level, int entityId) {
        Entity e = level.getEntity(entityId);
        if (e instanceof AbstractClientPlayer acp) {
            return new SkinInfo(acp.getSkinTextureLocation(), "slim".equals(acp.getModelName()));
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            return new SkinInfo(mc.player.getSkinTextureLocation(), "slim".equals(mc.player.getModelName()));
        }
        return new SkinInfo(FALLBACK_SKIN, false);
    }

    private static List<VoxelDef> sampleCubes(int count) {
        List<VoxelDef> list = new ArrayList<>(count);
        int step = Math.max(1, TEMPLATE.size() / count);
        for (int i = 0; i < count; i++) {
            list.add(TEMPLATE.get((i * step + Lode.R.nextInt(step)) % TEMPLATE.size()));
        }
        return list;
    }

    /** Builds the 200-voxel humanoid template matching Minecraft's 64x64 player skin UV map. */
    private static List<VoxelDef> buildTemplate() {
        List<VoxelDef> list = new ArrayList<>(200);

        // Head: 4x4x4 shell (56 cubes), centered at X=0, Y=24..32 px, Z=0
        for (int ix = 0; ix < 4; ix++) {
            for (int iy = 0; iy < 4; iy++) {
                for (int iz = 0; iz < 4; iz++) {
                    if (ix > 0 && ix < 3 && iy > 0 && iy < 3 && iz > 0 && iz < 3) continue;
                    float lx = (ix - 1.5f) * VOXEL_SIZE;
                    float ly = (24f + 1f + iy * 2f) * PX;
                    float lz = (iz - 1.5f) * VOXEL_SIZE;
                    int[] uv = headUv(ix, iy, iz);
                    list.add(new VoxelDef(lx, ly, lz, uv[0], uv[1], true, uv[0] + 32, uv[1], 0));
                }
            }
        }

        // Torso: 4x6x2 (48 cubes), X=0, Y=12..24 px, Z=0
        addBox(list, 4, 6, 2, 0f, 12f * PX, 0f, 0, (ix, iy, iz) -> torsoUv(ix, iy, iz));

        // Right Arm (-X): 2x6x2 (24 cubes), X=-6 px, Y=12..24 px, Z=0
        addBox(list, 2, 6, 2, -6f * PX, 12f * PX, 0f, -1, (ix, iy, iz) -> limbUv(ix, iy, iz, 40, 16));

        // Left Arm (+X): 2x6x2 (24 cubes), X=+6 px, Y=12..24 px, Z=0
        addBox(list, 2, 6, 2, 6f * PX, 12f * PX, 0f, 1, (ix, iy, iz) -> limbUv(ix, iy, iz, 32, 48));

        // Right Leg (-X): 2x6x2 (24 cubes), X=-2 px, Y=0..12 px, Z=0
        addBox(list, 2, 6, 2, -2f * PX, 0f, 0f, 0, (ix, iy, iz) -> limbUv(ix, iy, iz, 0, 16));

        // Left Leg (+X): 2x6x2 (24 cubes), X=+2 px, Y=0..12 px, Z=0
        addBox(list, 2, 6, 2, 2f * PX, 0f, 0f, 0, (ix, iy, iz) -> limbUv(ix, iy, iz, 16, 48));

        return list;
    }

    private interface UvFn { int[] uv(int ix, int iy, int iz); }

    private static void addBox(List<VoxelDef> out, int nx, int ny, int nz, float cx, float baseY, float cz, int armSide, UvFn fn) {
        for (int ix = 0; ix < nx; ix++) {
            for (int iy = 0; iy < ny; iy++) {
                for (int iz = 0; iz < nz; iz++) {
                    float lx = cx + (ix - (nx - 1) * 0.5f) * VOXEL_SIZE;
                    float ly = baseY + (iy + 0.5f) * VOXEL_SIZE;
                    float lz = cz + (iz - (nz - 1) * 0.5f) * VOXEL_SIZE;
                    int[] uv = fn.uv(ix, iy, iz);
                    out.add(new VoxelDef(lx, ly, lz, uv[0], uv[1], false, 0, 0, armSide));
                }
            }
        }
    }

    private static int[] headUv(int ix, int iy, int iz) {
        if (iz == 3) return new int[]{8 + (3 - ix) * 2, 8 + (3 - iy) * 2};
        if (iz == 0) return new int[]{24 + ix * 2, 8 + (3 - iy) * 2};
        if (iy == 3) return new int[]{8 + ix * 2, iz * 2};
        if (iy == 0) return new int[]{16 + ix * 2, iz * 2};
        if (ix == 0) return new int[]{iz * 2, 8 + (3 - iy) * 2};
        return new int[]{16 + (3 - iz) * 2, 8 + (3 - iy) * 2};
    }

    private static int[] torsoUv(int ix, int iy, int iz) {
        if (iy == 5) return new int[]{20 + ix * 2, 16 + iz * 2};
        if (iy == 0) return new int[]{28 + ix * 2, 16 + iz * 2};
        if (iz == 1) return new int[]{20 + (3 - ix) * 2, 20 + (5 - iy) * 2};
        return new int[]{32 + ix * 2, 20 + (5 - iy) * 2};
    }

    private static int[] limbUv(int ix, int iy, int iz, int bu, int bv) {
        if (iy == 5) return new int[]{bu + 4 + ix * 2, bv + iz * 2};
        if (iy == 0) return new int[]{bu + 8 + ix * 2, bv + iz * 2};
        if (iz == 1) return new int[]{bu + 4 + (1 - ix) * 2, bv + 4 + (5 - iy) * 2};
        return new int[]{bu + 12 + ix * 2, bv + 4 + (5 - iy) * 2};
    }

    private VoxelSwarms() {}
}
