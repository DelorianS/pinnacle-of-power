package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pinnacle.pop.power.impl.VoxelSwarm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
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
 * Client-side 3D skin-voxel swarm renderer for {@link VoxelSwarm}.
 * Splits the player's actual skin into 200 3D voxel cubes that swirl through space, shred enemies,
 * and reassemble seamlessly into the player silhouette.
 */
public final class VoxelSwarms {
    private static final float PX = 0.9375f / 16f;
    private static final float VOXEL_SIZE = 2f * PX;
    private static final int MAX_LOOSE = 250;
    private static final ResourceLocation FALLBACK_SKIN = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/player/wide/steve.png");

    private static final List<VoxelDef> TEMPLATE = buildTemplate();
    private static final List<VoxelDef> CLONE_TEMPLATE = sampleCloneTemplate();
    private static final List<DashSwarm> DASHES = new ArrayList<>();
    private static final List<ShredSwarm> SHREDS = new ArrayList<>();
    private static final List<AssaultSwarm> ASSAULTS = new ArrayList<>();
    private static final List<LegionGroup> LEGIONS = new ArrayList<>();
    private static final List<LooseCube> LOOSE = new ArrayList<>();

    private record VoxelDef(
            float lx, float ly, float lz,
            int px, int py,
            boolean isHead, int hatPx, int hatPy,
            int armSide // 0 = body/head/leg, -1 = right arm, 1 = left arm
    ) {}

    private static final class VoxelFlight {
        final VoxelDef def;
        final float departDelay, arriveLead;
        final float swirlRadius, swirlPhase, swirlFreq;
        final Vector3f spinAxis;
        final float spinSpeed;

        VoxelFlight(VoxelDef def) {
            this.def = def;
            this.departDelay = Lode.range(0f, 0.22f);
            this.arriveLead = Lode.range(0f, 0.22f);
            this.swirlRadius = Lode.range(0.32f, 1.35f);
            this.swirlPhase = Lode.range(0f, (float) (Math.PI * 2));
            this.swirlFreq = Lode.range(1.6f, 3.2f) * (Lode.R.nextBoolean() ? 1f : -1f);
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
            int n = 26;
            this.cubes = sampleCubes(n);
            this.phase = new float[n];
            this.radius = new float[n];
            this.heightFrac = new float[n];
            this.speed = new float[n];
            for (int i = 0; i < n; i++) {
                phase[i] = Lode.range(0f, (float) (Math.PI * 2));
                radius[i] = Lode.range(0.55f, 1.25f);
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
                radius[i] = Lode.range(0.5f, 1.75f);
                heightFrac[i] = Lode.range(0.08f, 1.05f);
                speed[i] = Lode.range(0.5f, 0.95f) * (i % 2 == 0 ? 1f : -1f);
            }
        }
    }

    private static final class LegionClone {
        final int id;
        double x, y, z, px, py, pz, tx, ty, tz;
        float yaw, prevYaw, targetYaw;
        int age, lungeTicks;
        Vec3 lungeDir = Vec3.ZERO;

        LegionClone(int id, double x, double y, double z, float yaw) {
            this.id = id;
            this.x = this.px = this.tx = x;
            this.y = this.py = this.ty = y;
            this.z = this.pz = this.tz = z;
            this.yaw = this.prevYaw = this.targetYaw = yaw;
        }
    }

    private static final class LegionGroup {
        final int casterId;
        final ResourceLocation skin;
        final boolean slim;
        final Map<Integer, LegionClone> clones = new LinkedHashMap<>();
        int age, lastSyncAge;

        LegionGroup(int casterId, ResourceLocation skin, boolean slim) {
            this.casterId = casterId;
            this.skin = skin;
            this.slim = slim;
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
            float tint
    ) {}

    // ------------------------------------------------------------------ public API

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
            int base = 2 + i * 5;
            if (base + 4 >= d.length) break;
            int id = (int) d[base];
            double tx = d[base + 1], ty = d[base + 2], tz = d[base + 3];
            float tyaw = (float) d[base + 4];
            seen.add(id);
            LegionClone clone = group.clones.get(id);
            if (clone == null) {
                group.clones.put(id, new LegionClone(id, tx, ty, tz, tyaw));
            } else {
                clone.tx = tx;
                clone.ty = ty;
                clone.tz = tz;
                clone.targetYaw = tyaw;
            }
        }
        group.clones.keySet().retainAll(seen);
    }

    public static void strikeLegion(Level level, int casterId, int cloneId, Vec3 from, int targetId) {
        Entity target = level.getEntity(targetId);
        Vec3 targetCenter = target != null ? target.position().add(0.0, target.getBbHeight() * 0.5, 0.0) : from;
        for (LegionGroup g : LEGIONS) {
            if (g.casterId == casterId) {
                LegionClone c = g.clones.get(cloneId);
                if (c != null) {
                    c.lungeTicks = 5;
                    Vec3 dir = targetCenter.subtract(from);
                    c.lungeDir = dir.lengthSqr() > 1e-4 ? dir.normalize() : Vec3.ZERO;
                }
                break;
            }
        }
        SkinInfo info = resolveSkin(level, casterId);
        double floorY = target != null ? target.getY() : targetCenter.y;
        for (int i = 0; i < 6 && LOOSE.size() < MAX_LOOSE; i++) {
            VoxelDef def = TEMPLATE.get(Lode.R.nextInt(TEMPLATE.size()));
            Vec3 dir = Lode.randomUnit();
            Vec3 vel = new Vec3(dir.x * 0.3, Math.abs(dir.y) * 0.24 + 0.06, dir.z * 0.3);
            LOOSE.add(new LooseCube(info.skin, def, targetCenter.add(dir.scale(0.2)), vel, floorY,
                    VOXEL_SIZE * Lode.range(0.8f, 1.1f), 16 + Lode.R.nextInt(8)));
        }
    }

    public static void endLegion(Level level, int casterId) {
        Entity caster = level.getEntity(casterId);
        Vec3 casterCenter = caster != null ? caster.position().add(0.0, 1.0, 0.0) : null;
        for (int i = LEGIONS.size() - 1; i >= 0; i--) {
            LegionGroup g = LEGIONS.get(i);
            if (g.casterId != casterId) continue;
            for (LegionClone c : g.clones.values()) {
                Vec3 from = new Vec3(c.x, c.y + 0.9, c.z);
                Vec3 toCaster = casterCenter != null ? casterCenter.subtract(from) : Lode.randomUnit();
                Vec3 dir = toCaster.lengthSqr() > 1e-4 ? toCaster.normalize() : Lode.randomUnit();
                for (int k = 0; k < 5 && LOOSE.size() < MAX_LOOSE; k++) {
                    VoxelDef def = CLONE_TEMPLATE.get(Lode.R.nextInt(CLONE_TEMPLATE.size()));
                    Vec3 vel = dir.scale(Lode.range(0.22f, 0.45f)).add(Lode.randomUnit().scale(0.08));
                    LOOSE.add(new LooseCube(g.skin, def, from.add(Lode.randomUnit().scale(0.35)), vel,
                            c.y, VOXEL_SIZE * 0.9f, 14 + Lode.R.nextInt(8)));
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
            for (LegionClone c : g.clones.values()) {
                c.px = c.x; c.py = c.y; c.pz = c.z;
                c.prevYaw = c.yaw;
                c.x = Mth.lerp(0.55, c.x, c.tx);
                c.y = Mth.lerp(0.55, c.y, c.ty);
                c.z = Mth.lerp(0.55, c.z, c.tz);
                c.yaw = Mth.rotLerp(0.45f, c.prevYaw, c.targetYaw);
                c.age++;
                if (c.lungeTicks > 0) c.lungeTicks--;
            }
        }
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
        if (DASHES.isEmpty() && SHREDS.isEmpty() && ASSAULTS.isEmpty() && LEGIONS.isEmpty() && LOOSE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        Map<ResourceLocation, List<QueuedCube>> batches = new LinkedHashMap<>();
        collectDashes(mc, level, partial, cam, batches);
        collectShreds(level, partial, batches);
        collectAssaults(level, partial, batches);
        collectLegions(partial, batches);
        collectLoose(partial, batches);

        for (var entry : batches.entrySet()) {
            ResourceLocation skin = entry.getKey();
            List<QueuedCube> cubes = entry.getValue();
            if (cubes.isEmpty()) continue;

            VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(skin));
            for (QueuedCube q : cubes) {
                int light = LevelRenderer.getLightColor(level, BlockPos.containing(q.x, q.y + 0.1, q.z));
                drawCube(ps, solid, q.x - cam.x, q.y - cam.y, q.z - cam.z, q.size,
                        q.yawRad, q.spinAxis, q.spinDeg, q.px, q.py, q.tint, light);
            }

            VertexConsumer hat = buffers.getBuffer(RenderType.entityCutoutNoCull(skin));
            for (QueuedCube q : cubes) {
                if (!q.hat) continue;
                int light = LevelRenderer.getLightColor(level, BlockPos.containing(q.x, q.y + 0.1, q.z));
                drawCube(ps, hat, q.x - cam.x, q.y - cam.y, q.z - cam.z, q.size * 1.07f,
                        q.yawRad, q.spinAxis, q.spinDeg, q.hatPx, q.hatPy, q.tint, light);
            }
        }
        buffers.endBatch();
    }

    static void clear() {
        DASHES.clear();
        SHREDS.clear();
        ASSAULTS.clear();
        LEGIONS.clear();
        LOOSE.clear();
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
                Vec3 swirlOff = right.scale(Math.cos(angle) * rad).add(orthoUp.scale(Math.sin(angle) * rad));

                VoxelDef def = vf.def;
                float lx = def.lx;
                if (d.slim && def.armSide != 0) lx += def.armSide * (-0.5f * PX);

                float yawDeg = Mth.lerp(localT, d.startYaw, liveYaw);
                double yawRad = Math.toRadians(yawDeg);
                double sin = Math.sin(yawRad), cos = Math.cos(yawRad);
                double wx = lx * cos - def.lz * sin;
                double wz = lx * sin + def.lz * cos;
                Vec3 bodyOff = new Vec3(wx, def.ly, wz).scale(1.0 - 0.55 * swirlEnv);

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
                float tint = 0.16f * swirlEnv;
                out.add(new QueuedCube(pos.x, pos.y, pos.z, VOXEL_SIZE, (float) -yawRad,
                        vf.spinAxis, spinDeg, def.px, def.py, def.isHead, def.hatPx, def.hatPy, tint));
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
                        new Vector3f(0.4f, 1f, 0.3f).normalize(), age * 24f,
                        def.px, def.py, def.isHead, def.hatPx, def.hatPy, 0.14f));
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
                        new Vector3f(0.2f, 0.8f, 0.6f).normalize(), age * 28f,
                        def.px, def.py, def.isHead, def.hatPx, def.hatPy, 0.16f * active));
            }
        }
    }

    private static void collectLegions(float partial, Map<ResourceLocation, List<QueuedCube>> batches) {
        for (LegionGroup g : LEGIONS) {
            List<QueuedCube> out = batches.computeIfAbsent(g.skin,
                    k -> new ArrayList<>(g.clones.size() * CLONE_TEMPLATE.size()));
            for (LegionClone c : g.clones.values()) {
                double cx = Mth.lerp(partial, c.px, c.x);
                double cy = Mth.lerp(partial, c.py, c.y) + 0.08 * Math.sin((c.age + partial) * 0.35 + c.id);
                double cz = Mth.lerp(partial, c.pz, c.z);
                if (c.lungeTicks > 0) {
                    double lunge = (c.lungeTicks - partial) / 5.0 * 0.45;
                    if (lunge > 0.0) {
                        cx += c.lungeDir.x * lunge;
                        cy += c.lungeDir.y * lunge;
                        cz += c.lungeDir.z * lunge;
                    }
                }
                float yawDeg = Mth.rotLerp(partial, c.prevYaw, c.yaw);
                double yawRad = Math.toRadians(yawDeg);
                double sin = Math.sin(yawRad), cos = Math.cos(yawRad);
                float pop = Mth.clamp((c.age + partial) / 4f, 0.2f, 1f);
                float bodyScale = 0.85f * pop;
                float cubeSize = VOXEL_SIZE * 1.25f * pop;

                for (VoxelDef def : CLONE_TEMPLATE) {
                    float lx = def.lx;
                    if (g.slim && def.armSide != 0) lx += def.armSide * (-0.5f * PX);
                    double wx = (lx * cos - def.lz * sin) * bodyScale;
                    double wz = (lx * sin + def.lz * cos) * bodyScale;
                    double wy = def.ly * bodyScale;
                    out.add(new QueuedCube(cx + wx, cy + wy, cz + wz, cubeSize, (float) -yawRad,
                            new Vector3f(0f, 1f, 0f), 0f,
                            def.px, def.py, def.isHead, def.hatPx, def.hatPy, 0.22f));
                }
            }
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
                            c.def.px, c.def.py, c.def.isHead, c.def.hatPx, c.def.hatPy, 0.12f));
        }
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
        face(vc, pose, norm, -h, -h, h,  -h, -h, -h,  h, -h, -h,  h, -h, h,  0, -1, 0,  u0, v0, u1, v1, 0.62f, tint, light);
        // +Z (front)
        face(vc, pose, norm, -h, h, h,  -h, -h, h,  h, -h, h,  h, h, h,  0, 0, 1,  u0, v0, u1, v1, 0.87f, tint, light);
        // -Z (back)
        face(vc, pose, norm, h, h, -h,  h, -h, -h,  -h, -h, -h,  -h, h, -h,  0, 0, -1,  u0, v0, u1, v1, 0.87f, tint, light);
        // +X (east)
        face(vc, pose, norm, h, h, h,  h, -h, h,  h, -h, -h,  h, h, -h,  1, 0, 0,  u0, v0, u1, v1, 0.77f, tint, light);
        // -X (west)
        face(vc, pose, norm, -h, h, -h,  -h, -h, -h,  -h, -h, h,  -h, h, h,  -1, 0, 0,  u0, v0, u1, v1, 0.77f, tint, light);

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
        float r = Mth.lerp(tint, shade, 0.26f * shade);
        float g = Mth.lerp(tint, shade, 0.96f * shade);
        float b = Mth.lerp(tint, shade, 0.70f * shade);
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

    /** Deterministic 64-voxel subset for lightweight hunting duplicates. */
    private static List<VoxelDef> sampleCloneTemplate() {
        List<VoxelDef> list = new ArrayList<>(64);
        for (int i = 0; i < TEMPLATE.size(); i += 3) {
            list.add(TEMPLATE.get(i));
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
        if (iz == 3) return new int[]{8 + ix * 2, 8 + (3 - iy) * 2};
        if (iz == 0) return new int[]{24 + (3 - ix) * 2, 8 + (3 - iy) * 2};
        if (iy == 3) return new int[]{8 + ix * 2, iz * 2};
        if (iy == 0) return new int[]{16 + ix * 2, iz * 2};
        if (ix == 0) return new int[]{iz * 2, 8 + (3 - iy) * 2};
        return new int[]{16 + (3 - iz) * 2, 8 + (3 - iy) * 2};
    }

    private static int[] torsoUv(int ix, int iy, int iz) {
        if (iy == 5) return new int[]{20 + ix * 2, 16 + iz * 2};
        if (iy == 0) return new int[]{28 + ix * 2, 16 + iz * 2};
        if (iz == 1) return new int[]{20 + ix * 2, 20 + (5 - iy) * 2};
        return new int[]{32 + (3 - ix) * 2, 20 + (5 - iy) * 2};
    }

    private static int[] limbUv(int ix, int iy, int iz, int bu, int bv) {
        if (iy == 5) return new int[]{bu + 4 + ix * 2, bv + iz * 2};
        if (iy == 0) return new int[]{bu + 8 + ix * 2, bv + iz * 2};
        if (iz == 1) return new int[]{bu + 4 + ix * 2, bv + 4 + (5 - iy) * 2};
        return new int[]{bu + 12 + (1 - ix) * 2, bv + 4 + (5 - iy) * 2};
    }

    private VoxelSwarms() {}
}
