package com.pinnacle.pop.client.helmet;

import com.pinnacle.pop.helmet.HelmetDesign;
import com.pinnacle.pop.helmet.HelmetDesign.Part;
import com.pinnacle.pop.helmet.HelmetDesign.Shape;
import com.pinnacle.pop.helmet.HelmetDesign.ShellDial;
import net.minecraft.util.Mth;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bakes a {@link HelmetDesign} into cached solid and emissive 3D quad buffers
 * in Helmet-Local space (+Y = up, +Z = front, head center = 0,0,0, head radius = 0.25).
 */
public final class HelmetMeshBuilder {
    private static final int SEGMENTS = 24;
    private static final int RINGS = 8;

    private static final Map<HelmetDesign, BakedHelmetMesh> CACHE = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<HelmetDesign, BakedHelmetMesh> eldest) {
            return size() > 64;
        }
    };

    public static BakedHelmetMesh get(HelmetDesign design) {
        synchronized (CACHE) {
            BakedHelmetMesh cached = CACHE.get(design);
            if (cached != null) return cached;
        }
        BakedHelmetMesh built = new Builder(design).bake();
        synchronized (CACHE) {
            CACHE.put(design, built);
        }
        return built;
    }

    public static final class BakedHelmetMesh {
        public final QuadBuffer solid;
        public final QuadBuffer emissive;

        BakedHelmetMesh(QuadBuffer solid, QuadBuffer emissive) {
            this.solid = solid;
            this.emissive = emissive;
        }
    }

    public static final class QuadBuffer {
        public float[] pos;
        public float[] norm;
        public int[] rgba;
        public int quadCount;
        private int capacity;

        QuadBuffer(int initialQuads) {
            this.capacity = Math.max(16, initialQuads);
            this.pos = new float[this.capacity * 12];
            this.norm = new float[this.capacity * 3];
            this.rgba = new int[this.capacity * 4];
        }

        void pushQuad(float x0, float y0, float z0, int c0,
                      float x1, float y1, float z1, int c1,
                      float x2, float y2, float z2, int c2,
                      float x3, float y3, float z3, int c3) {
            if (quadCount >= capacity) grow();
            float ux = x1 - x0, uy = y1 - y0, uz = z1 - z0;
            float vx = x3 - x0, vy = y3 - y0, vz = z3 - z0;
            float nx = uy * vz - uz * vy;
            float ny = uz * vx - ux * vz;
            float nz = ux * vy - uy * vx;
            float len = Mth.sqrt(nx * nx + ny * ny + nz * nz);
            if (len > 1e-6f) {
                nx /= len;
                ny /= len;
                nz /= len;
            } else {
                nx = 0;
                ny = 1;
                nz = 0;
            }
            int p = quadCount * 12;
            pos[p] = x0; pos[p + 1] = y0; pos[p + 2] = z0;
            pos[p + 3] = x1; pos[p + 4] = y1; pos[p + 5] = z1;
            pos[p + 6] = x2; pos[p + 7] = y2; pos[p + 8] = z2;
            pos[p + 9] = x3; pos[p + 10] = y3; pos[p + 11] = z3;

            int n = quadCount * 3;
            norm[n] = nx; norm[n + 1] = ny; norm[n + 2] = nz;

            int c = quadCount * 4;
            rgba[c] = c0; rgba[c + 1] = c1; rgba[c + 2] = c2; rgba[c + 3] = c3;
            quadCount++;
        }

        private void grow() {
            int next = capacity * 2;
            float[] nPos = new float[next * 12];
            float[] nNorm = new float[next * 3];
            int[] nRgba = new int[next * 4];
            System.arraycopy(pos, 0, nPos, 0, pos.length);
            System.arraycopy(norm, 0, nNorm, 0, norm.length);
            System.arraycopy(rgba, 0, nRgba, 0, rgba.length);
            pos = nPos;
            norm = nNorm;
            rgba = nRgba;
            capacity = next;
        }
    }

    private static final class Builder {
        final HelmetDesign d;
        final QuadBuffer solid = new QuadBuffer(512);
        final QuadBuffer glow = new QuadBuffer(96);

        final float roundness, crownDome, crownHeight, crownPoint, crownRidge;
        final float faceTaper, jawTaper, chinPoint, faceSlant, cheekInset, noseRidge, browOverhang, browAngle;
        final int coverage, visorStyle, trimStyle, finish;
        final float neckFlare, neckDrop, backDrop, scale;
        final float visorWidth, visorHeight, visorY, visorRecess, visorGlow, wear;
        final int primaryColor, secondaryColor, trimColor, visorColor;

        Builder(HelmetDesign d) {
            this.d = d;
            this.roundness = d.norm(ShellDial.ROUNDNESS);
            this.crownDome = d.norm(ShellDial.CROWN_DOME);
            this.crownHeight = d.norm(ShellDial.CROWN_HEIGHT);
            this.crownPoint = d.norm(ShellDial.CROWN_POINT);
            this.crownRidge = d.norm(ShellDial.CROWN_RIDGE);

            this.faceTaper = d.norm(ShellDial.FACE_TAPER);
            this.jawTaper = d.norm(ShellDial.JAW_TAPER);
            this.chinPoint = d.norm(ShellDial.CHIN_POINT);
            this.faceSlant = d.norm(ShellDial.FACE_SLANT);
            this.cheekInset = d.norm(ShellDial.CHEEK_INSET);
            this.noseRidge = d.norm(ShellDial.NOSE_RIDGE);
            this.browOverhang = d.norm(ShellDial.BROW_OVERHANG);
            this.browAngle = d.norm(ShellDial.BROW_ANGLE);

            this.coverage = d.get(ShellDial.COVERAGE);
            this.neckFlare = d.norm(ShellDial.NECK_FLARE);
            this.neckDrop = d.norm(ShellDial.NECK_DROP);
            this.backDrop = d.norm(ShellDial.BACK_DROP);
            this.scale = d.norm(ShellDial.SCALE);

            this.visorStyle = d.get(ShellDial.VISOR_STYLE);
            this.visorWidth = d.norm(ShellDial.VISOR_WIDTH);
            this.visorHeight = d.norm(ShellDial.VISOR_HEIGHT);
            this.visorY = d.norm(ShellDial.VISOR_Y);
            this.visorRecess = d.norm(ShellDial.VISOR_RECESS);
            this.visorGlow = d.norm(ShellDial.VISOR_GLOW);

            this.trimStyle = d.get(ShellDial.TRIM_STYLE);
            this.finish = d.get(ShellDial.FINISH);
            this.wear = d.norm(ShellDial.WEAR);

            this.primaryColor = d.get(ShellDial.PRIMARY_COLOR);
            this.secondaryColor = d.get(ShellDial.SECONDARY_COLOR);
            this.trimColor = d.get(ShellDial.TRIM_COLOR);
            this.visorColor = d.get(ShellDial.VISOR_COLOR);
        }

        BakedHelmetMesh bake() {
            buildShell();
            if (visorStyle > 0) buildVisor();
            if (trimStyle > 0) buildTrim();
            for (Part part : d.parts()) {
                buildPart(part, false);
                if (part.mirror()) buildPart(part, true);
            }
            return new BakedHelmetMesh(solid, glow);
        }

        private void shellPoint(float theta, float t, float outwardOffset, float[] out) {
            float sinT = Mth.sin(theta);
            float cosT = Mth.cos(theta);
            float absSin = Math.abs(sinT);
            float absCos = Math.abs(cosT);
            float front = Math.max(0f, cosT);
            float back = Math.max(0f, -cosT);

            float exp = Mth.lerp(roundness, 4.6f, 2.0f);
            float se = (float) Math.pow(Math.pow(absSin, exp) + Math.pow(absCos, exp), -1.0 / exp);

            float baseRx = 0.285f * se;
            float baseRz = 0.292f * se;

            // Radial dome shaping across top half (t in 0..0.46)
            float radialFactor;
            if (t < 0.46f) {
                float u = Mth.clamp(t / 0.46f, 0.001f, 1f);
                float angular = Mth.clamp(0.10f + 0.90f * u, 0.001f, 1f);
                float sphere = Mth.sin(u * Mth.HALF_PI);
                radialFactor = Mth.lerp(crownDome, angular, sphere);
                if (crownPoint > 0.01f) {
                    radialFactor *= 1f - crownPoint * 0.45f * (1f - u) * (1f - u);
                }
            } else {
                radialFactor = 1f;
            }

            float rx = baseRx * radialFactor;
            float rz = baseRz * radialFactor;

            // Vertical coordinate from crown apex to lower rim
            float crownTopY = 0.258f * crownHeight + 0.095f * crownPoint;
            float y;
            if (t < 0.46f) {
                float u = t / 0.46f;
                float yAngular = Mth.lerp(u, crownTopY, 0.072f);
                float ySphere = 0.072f + (crownTopY - 0.072f) * Mth.cos(u * Mth.HALF_PI);
                y = Mth.lerp(crownDome, yAngular, ySphere);
            } else {
                float u = (t - 0.46f) / 0.54f;
                float frontDrop = -0.228f - 0.088f * neckDrop - 0.052f * chinPoint * front * front;
                float backDropY = -0.215f - 0.145f * backDrop;
                float rimY = Mth.lerp(back * 0.7f + (1f - front) * 0.3f, frontDrop, backDropY);
                y = Mth.lerp(u, 0.072f, rimY);
            }

            // Cranial ridge down center of dome
            if (crownRidge > 0.01f && t < 0.52f) {
                float ridgeCenter = Mth.clamp(1f - absSin * 3.6f, 0f, 1f);
                float ridgeT = Mth.sin(Mth.clamp(t / 0.52f, 0f, 1f) * Mth.PI);
                y += 0.042f * crownRidge * ridgeCenter * ridgeCenter * ridgeT;
                rx += 0.012f * crownRidge * ridgeCenter * ridgeT;
            }

            // Front face tapering, slanting, brow, nose ridge, hollowed cheeks
            float faceT = Mth.clamp((t - 0.32f) / 0.68f, 0f, 1f);
            if (front > 0.001f) {
                float frontWeight = front * front;
                rx *= 1f - front * (0.28f * faceTaper * faceT + 0.44f * jawTaper * faceT * faceT);
                rz += front * faceSlant * 0.085f * (faceT - 0.32f);

                // Brow overhang + scowling V-angle
                float browBand = (float) Math.exp(-Math.pow((t - 0.39f) / 0.11f, 2));
                rz += front * browOverhang * 0.058f * browBand;
                y -= front * browAngle * 0.044f * (1f - absSin * 0.85f) * browBand;

                // Nose spine ridge
                if (noseRidge > 0.01f && t > 0.33f) {
                    float spine = (float) Math.exp(-Math.pow(sinT / 0.17f, 2));
                    float noseSpan = Mth.sin(Mth.clamp((t - 0.33f) / 0.67f, 0f, 1f) * Mth.PI * 0.88f);
                    rz += noseRidge * 0.042f * spine * noseSpan * front;
                }

                // Cheek hollows
                if (cheekInset > 0.01f && t > 0.44f && t < 0.93f) {
                    float cheekLat = (float) Math.exp(-Math.pow((t - 0.68f) / 0.19f, 2));
                    float cheekTheta = (float) Math.exp(-Math.pow((absSin - 0.48f) / 0.22f, 2));
                    float carve = cheekInset * 0.058f * cheekLat * cheekTheta * front;
                    rx -= carve * 0.85f;
                    rz -= carve * 0.65f;
                }

                // Pointed chin prow
                if (chinPoint > 0.01f && t > 0.72f) {
                    float chinU = (t - 0.72f) / 0.28f;
                    rz += chinPoint * 0.042f * chinU * frontWeight;
                }
            }

            // Back / side neck skirt flare
            if (neckFlare > 0.01f && faceT > 0.15f) {
                float flareWeight = back * 0.82f + absSin * 0.55f;
                float flareAmt = neckFlare * flareWeight * (faceT - 0.15f) * (faceT - 0.15f);
                rx *= 1f + 0.45f * flareAmt;
                rz *= 1f + 0.55f * flareAmt;
            }

            float x, z;

            // A player skin including its outer layer is 9 pixels across. At ring 3
            // the crown must already clear all four corners. Each 15-degree
            // segment then stays outside one face of the cube down to the rim.
            float clearance = 0.306f / scale; // also allow Epic Fight's 0.02 joint offset
            float shoulder = 3f / RINGS;
            float u = Math.min(1f, t / shoulder);
            float side = clearance * u / Math.max(absSin, absCos);
            // Keep a fraction of the sculpt even where the fit limit takes over.
            x = sinT * (Math.max(rx, side) + 0.18f * Math.max(0f, rx - side * 0.65f));
            z = cosT * (Math.max(rz, side) + 0.18f * Math.max(0f, rz - side * 0.65f));
            if (t <= shoulder) {
                y = clearance + (1f - u) * (0.035f + 0.35f * crownTopY)
                        + 0.25f * Math.max(0f, y - 0.072f);
            } else if (t < 0.5f) {
                y = Mth.lerp((t - shoulder) * RINGS, clearance, y);
            }
            if (coverage == 0 && t > 0.875f) {
                y = Mth.lerp((t - 0.875f) * RINGS, y, Math.min(y, -clearance));
            }
            // Collapse the first ring to a common apex, including slanted masks.
            if (t == 0f) {
                x = z = 0f;
                y = clearance + 0.035f + 0.35f * crownTopY + 0.25f * (crownTopY - 0.072f);
            }

            // Offset outward along radial direction
            float len = Mth.sqrt(x * x + Math.max(0f, y - 0.03f) * Math.max(0f, y - 0.03f) + z * z);
            if (outwardOffset != 0f && len > 1e-4f) {
                x += (x / len) * outwardOffset;
                z += (z / len) * outwardOffset;
                if (t < 0.46f) y += ((y - 0.03f) / len) * outwardOffset;
            }

            out[0] = x * scale;
            out[1] = y * scale;
            out[2] = z * scale;
        }

        private void buildShell() {
            float[][] ringOut = new float[RINGS + 1][SEGMENTS * 3];
            float[][] ringIn = new float[RINGS + 1][SEGMENTS * 3];
            float[] tmp = new float[3];
            float thickness = 0.018f;

            for (int r = 0; r <= RINGS; r++) {
                float t = r / (float) RINGS;
                for (int s = 0; s < SEGMENTS; s++) {
                    float theta = s * Mth.TWO_PI / SEGMENTS;
                    shellPoint(theta, t, 0f, tmp);
                    ringOut[r][s * 3] = tmp[0];
                    ringOut[r][s * 3 + 1] = tmp[1];
                    ringOut[r][s * 3 + 2] = tmp[2];

                    shellPoint(theta, t, -thickness, tmp);
                    ringIn[r][s * 3] = tmp[0];
                    ringIn[r][s * 3 + 1] = tmp[1];
                    ringIn[r][s * 3 + 2] = tmp[2];
                }
            }

            for (int r = 0; r < RINGS; r++) {
                float tMid = (r + 0.5f) / RINGS;
                for (int s = 0; s < SEGMENTS; s++) {
                    int nextS = (s + 1) % SEGMENTS;
                    float thetaMid = (s + 0.5f) * Mth.TWO_PI / SEGMENTS;
                    float wrappedTheta = Mth.wrapDegrees(thetaMid * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
                    float absDeg = Math.abs(wrappedTheta * Mth.RAD_TO_DEG);

                    if (!segmentVisible(r, absDeg)) continue;

                    int baseCol = shellQuadColor(r, absDeg, tMid);
                    boolean innerDark = baseCol == secondaryColor;

                    // Outer quad
                    emitShadedQuad(solid,
                            ringOut[r][s * 3], ringOut[r][s * 3 + 1], ringOut[r][s * 3 + 2],
                            ringOut[r + 1][s * 3], ringOut[r + 1][s * 3 + 1], ringOut[r + 1][s * 3 + 2],
                            ringOut[r + 1][nextS * 3], ringOut[r + 1][nextS * 3 + 1], ringOut[r + 1][nextS * 3 + 2],
                            ringOut[r][nextS * 3], ringOut[r][nextS * 3 + 1], ringOut[r][nextS * 3 + 2],
                            baseCol, false);

                    // Inner lining on visible lower or edge faces so helmet has physical wall thickness
                    if (r >= 2 || coverage == 2) {
                        int innerCol = innerDark ? scaleRgb(secondaryColor, 0.72f) : scaleRgb(secondaryColor, 0.85f);
                        emitShadedQuad(solid,
                                ringIn[r][nextS * 3], ringIn[r][nextS * 3 + 1], ringIn[r][nextS * 3 + 2],
                                ringIn[r + 1][nextS * 3], ringIn[r + 1][nextS * 3 + 1], ringIn[r + 1][nextS * 3 + 2],
                                ringIn[r + 1][s * 3], ringIn[r + 1][s * 3 + 1], ringIn[r + 1][s * 3 + 2],
                                ringIn[r][s * 3], ringIn[r][s * 3 + 1], ringIn[r][s * 3 + 2],
                                innerCol, false);
                    }

                    // Bottom rim cap or cutout edge cap
                    if (r == RINGS - 1 || !segmentVisible(r + 1, absDeg)) {
                        int rimCol = scaleRgb(baseCol, 0.78f);
                        emitShadedQuad(solid,
                                ringOut[r + 1][s * 3], ringOut[r + 1][s * 3 + 1], ringOut[r + 1][s * 3 + 2],
                                ringIn[r + 1][s * 3], ringIn[r + 1][s * 3 + 1], ringIn[r + 1][s * 3 + 2],
                                ringIn[r + 1][nextS * 3], ringIn[r + 1][nextS * 3 + 1], ringIn[r + 1][nextS * 3 + 2],
                                ringOut[r + 1][nextS * 3], ringOut[r + 1][nextS * 3 + 1], ringOut[r + 1][nextS * 3 + 2],
                                rimCol, false);
                    }
                }
            }
        }

        private boolean segmentVisible(int ring, float absDeg) {
            return switch (coverage) {
                case 1 -> ring <= 2 || absDeg <= 76f; // Mask + dark dome cap
                case 2 -> !(ring >= 3 && absDeg < 44f); // Open face
                case 3 -> !(ring >= 5 && absDeg < 76f); // Half helm
                default -> true;
            };
        }

        private int shellQuadColor(int ring, float absDeg, float tMid) {
            if (coverage == 1 && (ring < 2 || (ring == 2 && absDeg > 72f))) {
                return secondaryColor;
            }
            if (cheekInset > 0.25f && tMid > 0.48f && tMid < 0.88f && absDeg >= 24f && absDeg <= 66f) {
                return secondaryColor;
            }
            return primaryColor;
        }

        private void buildVisor() {
            float tC = Mth.clamp(0.51f - visorY * 0.26f, 0.30f, 0.72f);
            float maxTheta = (0.28f + 0.76f * visorWidth);
            float hSpan = 0.042f + 0.115f * visorHeight;
            float recess = 0.008f + 0.026f * visorRecess;
            int bezelCol = finish == 2 ? trimColor : lerpRgb(secondaryColor, trimColor, 0.35f);

            switch (visorStyle) {
                case 1 -> emitCurvedVisorPatch(-maxTheta, maxTheta, 8, tC, hSpan * 0.62f, recess, bezelCol, 0);
                case 2 -> {
                    emitCurvedVisorPatch(-maxTheta, maxTheta, 8, tC - hSpan * 0.22f, hSpan * 0.48f, recess, bezelCol, 0);
                    emitCurvedVisorPatch(-maxTheta * 0.17f, maxTheta * 0.17f, 2, tC + hSpan * 0.88f, hSpan * 1.15f, recess, bezelCol, 0);
                }
                case 3 -> emitCurvedVisorPatch(-maxTheta * 1.18f, maxTheta * 1.18f, 10, tC, hSpan * 1.05f, recess * 0.78f, bezelCol, 0);
                case 4 -> {
                    emitCurvedVisorPatch(maxTheta * 0.18f, maxTheta * 0.92f, 4, tC, hSpan * 0.72f, recess, bezelCol, 1);
                    emitCurvedVisorPatch(-maxTheta * 0.92f, -maxTheta * 0.18f, 4, tC, hSpan * 0.72f, recess, bezelCol, -1);
                }
                case 5 -> {
                    emitCurvedVisorPatch(maxTheta * 0.16f, maxTheta * 0.95f, 4, tC - hSpan * 0.25f, hSpan * 0.45f, recess, bezelCol, 1);
                    emitCurvedVisorPatch(-maxTheta * 0.95f, -maxTheta * 0.16f, 4, tC - hSpan * 0.25f, hSpan * 0.45f, recess, bezelCol, -1);
                    emitCurvedVisorPatch(-maxTheta * 0.18f, maxTheta * 0.18f, 2, tC + hSpan * 0.55f, hSpan * 0.85f, recess, bezelCol, 0);
                }
                case 6 -> emitCurvedVisorPatch(-maxTheta, maxTheta, 8, tC, hSpan * 0.64f, recess, bezelCol, 2);
                case 7 -> {
                    emitCurvedVisorPatch(-maxTheta, maxTheta, 8, tC, hSpan * 0.70f, recess, bezelCol, 0);
                    // Vertical armor ribs across the grille visor
                    for (int bar = -2; bar <= 2; bar++) {
                        float th = bar * maxTheta * 0.34f;
                        emitSurfaceRibbon(th - 0.025f, th + 0.025f, tC - hSpan * 0.72f, tC + hSpan * 0.72f,
                                0.004f, 0.008f, trimColor);
                    }
                }
                default -> {}
            }
        }

        private void emitCurvedVisorPatch(float th0, float th1, int cols, float tCenter, float halfH,
                                          float recess, int bezelCol, int slantMode) {
            float[] pTL = new float[3], pBL = new float[3], pBR = new float[3], pTR = new float[3];
            float[] oTL = new float[3], oBL = new float[3], oBR = new float[3], oTR = new float[3];

            for (int c = 0; c < cols; c++) {
                float u0 = c / (float) cols;
                float u1 = (c + 1) / (float) cols;
                float a0 = Mth.lerp(u0, th0, th1);
                float a1 = Mth.lerp(u1, th0, th1);

                float edgeFactor0 = 1f - 0.24f * (a0 - (th0 + th1) * 0.5f) * (a0 - (th0 + th1) * 0.5f) / Math.max(0.05f, (th1 - th0) * (th1 - th0));
                float edgeFactor1 = 1f - 0.24f * (a1 - (th0 + th1) * 0.5f) * (a1 - (th0 + th1) * 0.5f) / Math.max(0.05f, (th1 - th0) * (th1 - th0));

                float slant0 = visorSlantOffset(slantMode, a0, th0, th1, halfH);
                float slant1 = visorSlantOffset(slantMode, a1, th0, th1, halfH);

                float tTop0 = Mth.clamp(tCenter - halfH * edgeFactor0 + slant0, 0.24f, 0.90f);
                float tBot0 = Mth.clamp(tCenter + halfH * edgeFactor0 + slant0, 0.26f, 0.95f);
                float tTop1 = Mth.clamp(tCenter - halfH * edgeFactor1 + slant1, 0.24f, 0.90f);
                float tBot1 = Mth.clamp(tCenter + halfH * edgeFactor1 + slant1, 0.26f, 0.95f);

                shellPoint(a0, tTop0, 0.044f - recess, pTL);
                shellPoint(a0, tBot0, 0.044f - recess, pBL);
                shellPoint(a1, tBot1, 0.044f - recess, pBR);
                shellPoint(a1, tTop1, 0.044f - recess, pTR);

                shellPoint(a0, tTop0, 0.042f, oTL);
                shellPoint(a0, tBot0, 0.042f, oBL);
                shellPoint(a1, tBot1, 0.042f, oBR);
                shellPoint(a1, tTop1, 0.042f, oTR);

                // Inner visor lens
                int lensCol = scaleRgb(visorColor, 0.88f + 0.25f * visorGlow);
                emitShadedQuad(solid,
                        pTL[0], pTL[1], pTL[2], pBL[0], pBL[1], pBL[2],
                        pBR[0], pBR[1], pBR[2], pTR[0], pTR[1], pTR[2],
                        lensCol, false);

                if (visorGlow > 0.02f) {
                    int alpha = Mth.clamp((int) (visorGlow * 235f), 8, 240);
                    int gCol = (alpha << 24) | (visorColor & 0xFFFFFF);
                    glow.pushQuad(
                            pTL[0], pTL[1], pTL[2] + 0.0015f, gCol,
                            pBL[0], pBL[1], pBL[2] + 0.0015f, gCol,
                            pBR[0], pBR[1], pBR[2] + 0.0015f, gCol,
                            pTR[0], pTR[1], pTR[2] + 0.0015f, gCol);
                }

                // Upper & lower recessed bezel walls so the visor sits inside a real 3D groove
                emitShadedQuad(solid,
                        oTL[0], oTL[1], oTL[2], pTL[0], pTL[1], pTL[2],
                        pTR[0], pTR[1], pTR[2], oTR[0], oTR[1], oTR[2],
                        bezelCol, false);
                emitShadedQuad(solid,
                        pBL[0], pBL[1], pBL[2], oBL[0], oBL[1], oBL[2],
                        oBR[0], oBR[1], oBR[2], pBR[0], pBR[1], pBR[2],
                        bezelCol, false);
            }
        }

        private static float visorSlantOffset(int slantMode, float angle, float th0, float th1, float halfH) {
            if (slantMode == 0) return 0f;
            float u = (angle - th0) / Math.max(0.01f, th1 - th0);
            if (slantMode == 1) return (0.5f - u) * halfH * 0.75f;
            if (slantMode == -1) return (u - 0.5f) * halfH * 0.75f;
            // Chevron V dip toward center
            return (1f - Math.abs(u - 0.5f) * 2f) * halfH * 0.75f;
        }

        private void buildTrim() {
            switch (trimStyle) {
                case 1 -> {
                    // V-cheek copper/trim framing + brow band
                    emitSurfaceRibbon(-0.88f, 0.88f, 0.34f, 0.39f, 0.004f, 0.011f, trimColor);
                    emitDiagonalTrim(0.76f, 0.48f, 0.24f, 0.84f, 0.025f, 0.011f, trimColor);
                    emitDiagonalTrim(-0.76f, 0.48f, -0.24f, 0.84f, 0.025f, 0.011f, trimColor);
                }
                case 2 -> emitSurfaceRibbon(-2.9f, 2.9f, 0.34f, 0.40f, 0.003f, 0.010f, trimColor);
                case 3 -> {
                    emitSurfaceRibbon(-Mth.PI, Mth.PI, 0.34f, 0.39f, 0.003f, 0.010f, trimColor);
                    emitSurfaceRibbon(-Mth.PI, Mth.PI, 0.93f, 0.99f, 0.003f, 0.011f, trimColor);
                    emitSurfaceRibbon(-0.07f, 0.07f, 0.05f, 0.40f, 0.004f, 0.012f, trimColor);
                }
                case 4 -> {
                    emitSurfaceRibbon(0.16f, 0.28f, 0.06f, 0.42f, 0.003f, 0.009f, trimColor);
                    emitSurfaceRibbon(-0.28f, -0.16f, 0.06f, 0.42f, 0.003f, 0.009f, trimColor);
                    emitSurfaceRibbon(0.45f, 0.78f, 0.62f, 0.72f, 0.003f, 0.009f, trimColor);
                    emitSurfaceRibbon(-0.78f, -0.45f, 0.62f, 0.72f, 0.003f, 0.009f, trimColor);
                }
                case 5 -> {
                    emitSurfaceRibbon(-1.45f, 1.45f, 0.24f, 0.31f, 0.004f, 0.012f, trimColor);
                    emitDiagonalTrim(-0.34f, 0.27f, 0.0f, 0.14f, 0.028f, 0.013f, trimColor);
                    emitDiagonalTrim(0.34f, 0.27f, 0.0f, 0.14f, 0.028f, 0.013f, trimColor);
                }
                default -> {}
            }
        }

        private void emitSurfaceRibbon(float th0, float th1, float t0, float t1, float baseOff, float topOff, int color) {
            int steps = Math.max(2, Math.round(Math.abs(th1 - th0) * 5f));
            float[] a0 = new float[3], b0 = new float[3], b1 = new float[3], a1 = new float[3];
            float[] ia0 = new float[3], ib0 = new float[3], ib1 = new float[3], ia1 = new float[3];
            for (int i = 0; i < steps; i++) {
                float thA = Mth.lerp(i / (float) steps, th0, th1);
                float thB = Mth.lerp((i + 1) / (float) steps, th0, th1);
                shellPoint(thA, t0, topOff, a0);
                shellPoint(thA, t1, topOff, b0);
                shellPoint(thB, t1, topOff, b1);
                shellPoint(thB, t0, topOff, a1);

                shellPoint(thA, t0, baseOff, ia0);
                shellPoint(thA, t1, baseOff, ib0);
                shellPoint(thB, t1, baseOff, ib1);
                shellPoint(thB, t0, baseOff, ia1);

                emitShadedQuad(solid, a0[0], a0[1], a0[2], b0[0], b0[1], b0[2], b1[0], b1[1], b1[2], a1[0], a1[1], a1[2], color, false);
                emitShadedQuad(solid, ia0[0], ia0[1], ia0[2], a0[0], a0[1], a0[2], a1[0], a1[1], a1[2], ia1[0], ia1[1], ia1[2], color, false);
                emitShadedQuad(solid, b0[0], b0[1], b0[2], ib0[0], ib0[1], ib0[2], ib1[0], ib1[1], ib1[2], b1[0], b1[1], b1[2], color, false);
            }
        }

        private void emitDiagonalTrim(float th0, float t0, float th1, float t1, float halfW, float off, int color) {
            int steps = 5;
            float[] a0 = new float[3], b0 = new float[3], b1 = new float[3], a1 = new float[3];
            for (int i = 0; i < steps; i++) {
                float u0 = i / (float) steps;
                float u1 = (i + 1) / (float) steps;
                float thA = Mth.lerp(u0, th0, th1);
                float thB = Mth.lerp(u1, th0, th1);
                float tA = Mth.lerp(u0, t0, t1);
                float tB = Mth.lerp(u1, t0, t1);
                shellPoint(thA - halfW, tA, off, a0);
                shellPoint(thA + halfW, tA, off, b0);
                shellPoint(thB + halfW, tB, off, b1);
                shellPoint(thB - halfW, tB, off, a1);
                emitShadedQuad(solid, a0[0], a0[1], a0[2], b0[0], b0[1], b0[2], b1[0], b1[1], b1[2], a1[0], a1[1], a1[2], color, false);
            }
        }

        private void buildPart(Part part, boolean mirrored) {
            int color = part.resolveColor(d);
            float taper = part.taper() * 0.01f;
            float curve = part.curve() * 0.01f;
            PartXform xf = new PartXform(part, mirrored, taper, curve);
            QuadBuffer target = part.emissive() ? glow : solid;
            boolean em = part.emissive();

            switch (part.shape()) {
                case WEDGE_FIN -> buildWedgeFin(xf, target, color, em);
                case CYLINDER -> buildCylinder(xf, target, color, em, 12);
                case HEX_BOLT -> buildHexBolt(xf, target, color, em);
                case HORN_SPIKE -> buildHornSpike(xf, target, color, em);
                case DOME -> buildDome(xf, target, color, em);
                case BEVEL_PLATE -> buildBevelPlate(xf, target, color, em);
                case CRESCENT_ARC -> buildCrescentArc(xf, target, color, em);
                case VENT_GRILLE -> buildVentGrille(xf, target, color, em);
                case GLOW_OPTIC -> buildGlowOptic(xf, color);
            }
        }

        private void buildWedgeFin(PartXform xf, QuadBuffer buf, int color, boolean em) {
            int segs = 6;
            float[] p0 = new float[3], p1 = new float[3], p2 = new float[3], p3 = new float[3];
            float[] q0 = new float[3], q1 = new float[3], q2 = new float[3], q3 = new float[3];
            for (int i = 0; i < segs; i++) {
                float u0 = i / (float) segs;
                float u1 = (i + 1) / (float) segs;
                float y0 = -0.055f + 0.11f * u0;
                float y1 = -0.055f + 0.11f * u1;
                float w0 = 0.022f * (1f - 0.55f * xf.taper * u0);
                float w1 = 0.022f * (1f - 0.55f * xf.taper * u1);
                float d0 = 0.068f * (1f - 0.45f * u0);
                float d1 = 0.068f * (1f - 0.45f * u1);
                float frontW0 = w0 * 0.18f;
                float frontW1 = w1 * 0.18f;

                xf.map(-w0, y0, -d0 * 0.5f, u0, p0);
                xf.map(-w1, y1, -d1 * 0.5f, u1, p1);
                xf.map(-frontW1, y1, d1, u1, p2);
                xf.map(-frontW0, y0, d0, u0, p3);
                emitPartQuad(buf, xf.mirrored, p0, p1, p2, p3, color, em);

                xf.map(frontW0, y0, d0, u0, q0);
                xf.map(frontW1, y1, d1, u1, q1);
                xf.map(w1, y1, -d1 * 0.5f, u1, q2);
                xf.map(w0, y0, -d0 * 0.5f, u0, q3);
                emitPartQuad(buf, xf.mirrored, q0, q1, q2, q3, color, em);

                // Sharp front spine & back face
                emitPartQuad(buf, xf.mirrored, p3, p2, q1, q0, color, em);
                emitPartQuad(buf, xf.mirrored, q3, q2, p1, p0, scaleRgb(color, 0.85f), em);
                if (i == 0) emitPartQuad(buf, xf.mirrored, p0, p3, q0, q3, color, em);
                if (i == segs - 1) emitPartQuad(buf, xf.mirrored, q1, p2, p1, q2, color, em);
            }
        }

        private void buildCylinder(PartXform xf, QuadBuffer buf, int color, boolean em, int sides) {
            int rings = 4;
            float[] a = new float[3], b = new float[3], c = new float[3], e = new float[3];
            float[] top0 = new float[3], top1 = new float[3], ctr = new float[3];
            for (int r = 0; r < rings; r++) {
                float u0 = r / (float) rings;
                float u1 = (r + 1) / (float) rings;
                float y0 = -0.055f + 0.11f * u0;
                float y1 = -0.055f + 0.11f * u1;
                float rad0 = 0.046f * (1f - 0.55f * xf.taper * u0);
                float rad1 = 0.046f * (1f - 0.55f * xf.taper * u1);
                for (int s = 0; s < sides; s++) {
                    float a0 = s * Mth.TWO_PI / sides;
                    float a1 = (s + 1) * Mth.TWO_PI / sides;
                    xf.map(Mth.sin(a0) * rad0, y0, Mth.cos(a0) * rad0, u0, a);
                    xf.map(Mth.sin(a0) * rad1, y1, Mth.cos(a0) * rad1, u1, b);
                    xf.map(Mth.sin(a1) * rad1, y1, Mth.cos(a1) * rad1, u1, c);
                    xf.map(Mth.sin(a1) * rad0, y0, Mth.cos(a1) * rad0, u0, e);
                    emitPartQuad(buf, xf.mirrored, a, b, c, e, color, em);
                }
            }
            // End caps
            float radBot = 0.046f;
            float radTop = Math.max(0.005f, 0.046f * (1f - 0.55f * xf.taper));
            xf.map(0, 0.055f, 0, 1f, ctr);
            for (int s = 0; s < sides; s++) {
                float a0 = s * Mth.TWO_PI / sides;
                float a1 = (s + 1) * Mth.TWO_PI / sides;
                xf.map(Mth.sin(a0) * radTop, 0.055f, Mth.cos(a0) * radTop, 1f, top0);
                xf.map(Mth.sin(a1) * radTop, 0.055f, Mth.cos(a1) * radTop, 1f, top1);
                emitPartQuad(buf, xf.mirrored, top0, ctr, ctr, top1, color, em);
            }
            xf.map(0, -0.055f, 0, 0f, ctr);
            for (int s = 0; s < sides; s++) {
                float a0 = s * Mth.TWO_PI / sides;
                float a1 = (s + 1) * Mth.TWO_PI / sides;
                xf.map(Mth.sin(a0) * radBot, -0.055f, Mth.cos(a0) * radBot, 0f, top0);
                xf.map(Mth.sin(a1) * radBot, -0.055f, Mth.cos(a1) * radBot, 0f, top1);
                emitPartQuad(buf, xf.mirrored, top1, ctr, ctr, top0, scaleRgb(color, 0.8f), em);
            }
        }

        private void buildHexBolt(PartXform xf, QuadBuffer buf, int color, boolean em) {
            buildCylinder(xf, buf, color, em, 6);
            // Recessed dark inner socket on top cap
            float[] a = new float[3], b = new float[3], c = new float[3], e = new float[3];
            int innerCol = scaleRgb(color, 0.35f);
            for (int s = 0; s < 6; s++) {
                float a0 = s * Mth.TWO_PI / 6f;
                float a1 = (s + 1) * Mth.TWO_PI / 6f;
                xf.map(Mth.sin(a0) * 0.024f, 0.059f, Mth.cos(a0) * 0.024f, 1f, a);
                xf.map(0, 0.059f, 0, 1f, b);
                xf.map(0, 0.059f, 0, 1f, c);
                xf.map(Mth.sin(a1) * 0.024f, 0.059f, Mth.cos(a1) * 0.024f, 1f, e);
                emitPartQuad(buf, xf.mirrored, a, b, c, e, innerCol, em);
            }
        }

        private void buildHornSpike(PartXform xf, QuadBuffer buf, int color, boolean em) {
            int rings = 8;
            int sides = 8;
            float[] a = new float[3], b = new float[3], c = new float[3], e = new float[3];
            for (int r = 0; r < rings; r++) {
                float u0 = r / (float) rings;
                float u1 = (r + 1) / (float) rings;
                float y0 = u0 * 0.135f;
                float y1 = u1 * 0.135f;
                float tipScale = 0.88f + 0.11f * Math.max(0f, xf.taper);
                float rad0 = 0.036f * Math.max(0.04f, 1f - tipScale * u0);
                float rad1 = 0.036f * Math.max(0.015f, 1f - tipScale * u1);
                for (int s = 0; s < sides; s++) {
                    float a0 = s * Mth.TWO_PI / sides;
                    float a1 = (s + 1) * Mth.TWO_PI / sides;
                    xf.map(Mth.sin(a0) * rad0, y0, Mth.cos(a0) * rad0, u0, a);
                    xf.map(Mth.sin(a0) * rad1, y1, Mth.cos(a0) * rad1, u1, b);
                    xf.map(Mth.sin(a1) * rad1, y1, Mth.cos(a1) * rad1, u1, c);
                    xf.map(Mth.sin(a1) * rad0, y0, Mth.cos(a1) * rad0, u0, e);
                    emitPartQuad(buf, xf.mirrored, a, b, c, e, color, em);
                }
            }
        }

        private void buildDome(PartXform xf, QuadBuffer buf, int color, boolean em) {
            int segs = 10;
            int rings = 5;
            float maxPhi = xf.taper > 0 ? Mth.HALF_PI * Mth.lerp(xf.taper, 1f, 0.55f) : Mth.PI;
            float[] a = new float[3], b = new float[3], c = new float[3], e = new float[3];
            for (int r = 0; r < rings; r++) {
                float p0 = (r / (float) rings) * maxPhi;
                float p1 = ((r + 1) / (float) rings) * maxPhi;
                float y0 = Mth.cos(p0) * 0.062f;
                float y1 = Mth.cos(p1) * 0.062f;
                float r0 = Mth.sin(p0) * 0.062f;
                float r1 = Mth.sin(p1) * 0.062f;
                for (int s = 0; s < segs; s++) {
                    float a0 = s * Mth.TWO_PI / segs;
                    float a1 = (s + 1) * Mth.TWO_PI / segs;
                    xf.map(Mth.sin(a0) * r0, y0, Mth.cos(a0) * r0, r / (float) rings, a);
                    xf.map(Mth.sin(a0) * r1, y1, Mth.cos(a0) * r1, (r + 1) / (float) rings, b);
                    xf.map(Mth.sin(a1) * r1, y1, Mth.cos(a1) * r1, (r + 1) / (float) rings, c);
                    xf.map(Mth.sin(a1) * r0, y0, Mth.cos(a1) * r0, r / (float) rings, e);
                    emitPartQuad(buf, xf.mirrored, a, b, c, e, color, em);
                }
            }
        }

        private void buildBevelPlate(PartXform xf, QuadBuffer buf, int color, boolean em) {
            // Chamfered 8-sided armor plate divided into curved strips
            float topW = 0.056f * (1f - 0.45f * Math.max(0f, xf.taper));
            float botW = 0.056f * (1f - 0.45f * Math.max(0f, -xf.taper));
            float h = 0.062f;
            float frontZ = 0.020f;
            float backZ = -0.020f;
            int rows = 4;
            float[] a = new float[3], b = new float[3], c = new float[3], e = new float[3];
            float[] ba = new float[3], bb = new float[3], bc = new float[3], be = new float[3];
            for (int r = 0; r < rows; r++) {
                float u0 = r / (float) rows;
                float u1 = (r + 1) / (float) rows;
                float y0 = Mth.lerp(u0, h, -h);
                float y1 = Mth.lerp(u1, h, -h);
                float w0 = Mth.lerp(u0, topW, botW) * (r == 0 ? 0.72f : 1f);
                float w1 = Mth.lerp(u1, topW, botW) * (r == rows - 1 ? 0.72f : 1f);
                float bow0 = -0.018f * xf.curve * (u0 * 2f - 1f) * (u0 * 2f - 1f);
                float bow1 = -0.018f * xf.curve * (u1 * 2f - 1f) * (u1 * 2f - 1f);

                // Front chamfered plate
                xf.map(-w0, y0, frontZ + bow0, u0, a);
                xf.map(-w1, y1, frontZ + bow1, u1, b);
                xf.map(w1, y1, frontZ + bow1, u1, c);
                xf.map(w0, y0, frontZ + bow0, u0, e);
                emitPartQuad(buf, xf.mirrored, a, b, c, e, color, em);

                // Back face
                xf.map(w0, y0, backZ + bow0, u0, ba);
                xf.map(w1, y1, backZ + bow1, u1, bb);
                xf.map(-w1, y1, backZ + bow1, u1, bc);
                xf.map(-w0, y0, backZ + bow0, u0, be);
                emitPartQuad(buf, xf.mirrored, ba, bb, bc, be, scaleRgb(color, 0.8f), em);

                // Left & right angled bevel edges
                emitPartQuad(buf, xf.mirrored, be, bc, b, a, scaleRgb(color, 0.88f), em);
                emitPartQuad(buf, xf.mirrored, e, c, bb, ba, scaleRgb(color, 0.88f), em);
                if (r == 0) emitPartQuad(buf, xf.mirrored, be, a, e, ba, color, em);
                if (r == rows - 1) emitPartQuad(buf, xf.mirrored, b, bc, bb, c, scaleRgb(color, 0.76f), em);
            }
        }

        private void buildCrescentArc(PartXform xf, QuadBuffer buf, int color, boolean em) {
            int segs = 10;
            float sweep = 1.25f + 0.55f * xf.curve;
            float radius = 0.088f;
            float[] a = new float[3], b = new float[3], c = new float[3], e = new float[3];
            float[] ba = new float[3], bb = new float[3], bc = new float[3], be = new float[3];
            for (int i = 0; i < segs; i++) {
                float u0 = i / (float) segs;
                float u1 = (i + 1) / (float) segs;
                float ang0 = Mth.lerp(u0, -sweep, sweep);
                float ang1 = Mth.lerp(u1, -sweep, sweep);

                float thick0 = 0.022f * Mth.sin(u0 * Mth.PI) * (1f - 0.35f * Math.abs(xf.taper)) + 0.004f;
                float thick1 = 0.022f * Mth.sin(u1 * Mth.PI) * (1f - 0.35f * Math.abs(xf.taper)) + 0.004f;
                float rIn0 = radius - thick0, rOut0 = radius + thick0;
                float rIn1 = radius - thick1, rOut1 = radius + thick1;

                float xIn0 = Mth.sin(ang0) * rIn0, yIn0 = -Mth.cos(ang0) * rIn0 + radius * 0.65f;
                float xOut0 = Mth.sin(ang0) * rOut0, yOut0 = -Mth.cos(ang0) * rOut0 + radius * 0.65f;
                float xIn1 = Mth.sin(ang1) * rIn1, yIn1 = -Mth.cos(ang1) * rIn1 + radius * 0.65f;
                float xOut1 = Mth.sin(ang1) * rOut1, yOut1 = -Mth.cos(ang1) * rOut1 + radius * 0.65f;

                xf.map(xOut0, yOut0, 0.012f, u0, a);
                xf.map(xIn0, yIn0, 0.012f, u0, b);
                xf.map(xIn1, yIn1, 0.012f, u1, c);
                xf.map(xOut1, yOut1, 0.012f, u1, e);
                emitPartQuad(buf, xf.mirrored, a, b, c, e, color, em);

                xf.map(xOut1, yOut1, -0.012f, u1, ba);
                xf.map(xIn1, yIn1, -0.012f, u1, bb);
                xf.map(xIn0, yIn0, -0.012f, u0, bc);
                xf.map(xOut0, yOut0, -0.012f, u0, be);
                emitPartQuad(buf, xf.mirrored, ba, bb, bc, be, scaleRgb(color, 0.85f), em);

                emitPartQuad(buf, xf.mirrored, be, bc, b, a, color, em);
                emitPartQuad(buf, xf.mirrored, a, e, ba, be, color, em);
                emitPartQuad(buf, xf.mirrored, b, bc, bb, c, scaleRgb(color, 0.78f), em);
            }
        }

        private void buildVentGrille(PartXform xf, QuadBuffer buf, int color, boolean em) {
            // Sloped bevel housing + 4 dark recessed vent slats
            buildBevelPlate(xf, buf, scaleRgb(color, 0.72f), em);
            int slats = 4;
            float[] a = new float[3], b = new float[3], c = new float[3], e = new float[3];
            int slatColor = scaleRgb(color, 0.22f);
            for (int i = 0; i < slats; i++) {
                float y = Mth.lerp(i / (float) (slats - 1), 0.036f, -0.036f);
                float u = i / (float) slats;
                float w = 0.044f * (1f - 0.38f * Math.max(0f, xf.taper) * (1f - u));
                xf.map(-w, y + 0.007f, 0.025f, u, a);
                xf.map(-w, y - 0.007f, 0.019f, u, b);
                xf.map(w, y - 0.007f, 0.019f, u, c);
                xf.map(w, y + 0.007f, 0.025f, u, e);
                emitPartQuad(buf, xf.mirrored, a, b, c, e, slatColor, em);
            }
        }

        private void buildGlowOptic(PartXform xf, int color) {
            // Housing frame (always solid dark metal)
            int frameCol = lerpRgb(secondaryColor, 0x262C36, 0.5f);
            float[] a = new float[3], b = new float[3], c = new float[3], e = new float[3];
            float[] ba = new float[3], bb = new float[3], bc = new float[3], be = new float[3];
            float w = 0.042f, h = 0.032f;
            xf.map(-w, h, 0.016f, 0f, a);
            xf.map(-w, -h, 0.016f, 1f, b);
            xf.map(w, -h, 0.016f, 1f, c);
            xf.map(w, h, 0.016f, 0f, e);
            xf.map(-w * 1.15f, h * 1.15f, -0.018f, 0f, ba);
            xf.map(-w * 1.15f, -h * 1.15f, -0.018f, 1f, bb);
            xf.map(w * 1.15f, -h * 1.15f, -0.018f, 1f, bc);
            xf.map(w * 1.15f, h * 1.15f, -0.018f, 0f, be);
            emitPartQuad(solid, xf.mirrored, ba, bb, b, a, frameCol, false);
            emitPartQuad(solid, xf.mirrored, e, c, bc, be, frameCol, false);
            emitPartQuad(solid, xf.mirrored, ba, a, e, be, frameCol, false);
            emitPartQuad(solid, xf.mirrored, b, bb, bc, c, frameCol, false);

            // Illuminated lens face
            float lw = 0.032f, lh = 0.022f;
            xf.map(-lw, lh, 0.021f, 0f, a);
            xf.map(-lw, -lh, 0.021f, 1f, b);
            xf.map(lw, -lh, 0.021f, 1f, c);
            xf.map(lw, lh, 0.021f, 0f, e);
            emitPartQuad(solid, xf.mirrored, a, b, c, e, color, false);
            emitPartQuad(glow, xf.mirrored, a, b, c, e, color, true);
        }

        private void emitPartQuad(QuadBuffer buf, boolean mirrored,
                                  float[] p0, float[] p1, float[] p2, float[] p3,
                                  int rgb, boolean isGlow) {
            if (mirrored) {
                emitShadedQuad(buf,
                        p3[0], p3[1], p3[2], p2[0], p2[1], p2[2],
                        p1[0], p1[1], p1[2], p0[0], p0[1], p0[2],
                        rgb, isGlow);
            } else {
                emitShadedQuad(buf,
                        p0[0], p0[1], p0[2], p1[0], p1[1], p1[2],
                        p2[0], p2[1], p2[2], p3[0], p3[1], p3[2],
                        rgb, isGlow);
            }
        }

        private void emitShadedQuad(QuadBuffer buf,
                                    float x0, float y0, float z0,
                                    float x1, float y1, float z1,
                                    float x2, float y2, float z2,
                                    float x3, float y3, float z3,
                                    int baseRgb, boolean isGlow) {
            if (isGlow) {
                int packed = (225 << 24) | (baseRgb & 0xFFFFFF);
                buf.pushQuad(x0, y0, z0, packed, x1, y1, z1, packed, x2, y2, z2, packed, x3, y3, z3, packed);
                return;
            }
            float ux = x1 - x0, uy = y1 - y0, uz = z1 - z0;
            float vx = x3 - x0, vy = y3 - y0, vz = z3 - z0;
            float nx = uy * vz - uz * vy;
            float ny = uz * vx - ux * vz;
            float nz = ux * vy - uy * vx;
            float len = Mth.sqrt(nx * nx + ny * ny + nz * nz);
            if (len > 1e-6f) {
                nx /= len;
                ny /= len;
                nz /= len;
            } else {
                nx = 0;
                ny = 1;
                nz = 0;
            }

            float cx = (x0 + x1 + x2 + x3) * 0.25f;
            float cy = (y0 + y1 + y2 + y3) * 0.25f;
            float cz = (z0 + z1 + z2 + z3) * 0.25f;

            float shade = switch (finish) {
                case 0 -> 0.90f + 0.12f * ny; // Matte
                case 1 -> 0.88f + 0.16f * Math.max(0f, ny) + 0.10f * Math.max(0f, nz); // Brushed Steel
                case 2 -> 0.76f + 0.34f * Math.max(0f, ny) + 0.20f * Math.max(0f, nz); // Chrome / Beskar
                case 3 -> { // Weathered metallic with procedural scuffing & edge flecks
                    float scuff = facetNoise(cx, cy, cz);
                    float edgeBoost = wear * (scuff > 0.74f ? 0.42f : scuff < 0.22f ? -0.26f : 0f);
                    yield 0.86f + 0.16f * Math.max(0f, ny) + edgeBoost;
                }
                case 4 -> 0.78f + (ny > 0.55f || nz > 0.72f ? 0.32f : 0f); // Obsidian Gloss
                case 5 -> 0.95f + 0.18f * Math.max(0f, ny); // Hologram base
                default -> 1f;
            };

            int finalRgb = finish == 5 ? lerpRgb(baseRgb, 0x35F2FF, 0.48f) : baseRgb;
            if (finish == 3 && wear > 0.1f && facetNoise(cx + 0.1f, cy, cz) > 0.84f) {
                // Silver-steel edge scratch highlight
                finalRgb = lerpRgb(finalRgb, 0xDCE3EB, 0.38f * wear);
            }
            int col = packColor(scaleRgb(finalRgb, shade), 255);
            buf.pushQuad(x0, y0, z0, col, x1, y1, z1, col, x2, y2, z2, col, x3, y3, z3, col);

            if (finish == 5) {
                int holo = (115 << 24) | (lerpRgb(baseRgb, 0x35F2FF, 0.75f) & 0xFFFFFF);
                glow.pushQuad(x0, y0, z0, holo, x1, y1, z1, holo, x2, y2, z2, holo, x3, y3, z3, holo);
            }
        }
    }

    private static final class PartXform {
        final boolean mirrored;
        final float tx, ty, tz;
        final float sx, sy, sz;
        final float taper, curve;
        final float sinX, cosX, sinY, cosY, sinZ, cosZ;

        PartXform(Part part, boolean mirrored, float taper, float curve) {
            this.mirrored = mirrored;
            this.tx = (mirrored ? -part.x() : part.x()) * 0.01f;
            this.ty = part.y() * 0.01f;
            this.tz = part.z() * 0.01f;
            this.sx = part.sx() * 0.01f;
            this.sy = part.sy() * 0.01f;
            this.sz = part.sz() * 0.01f;
            this.taper = taper;
            this.curve = curve;

            float rx = part.rx() * Mth.DEG_TO_RAD;
            float ry = (mirrored ? -part.ry() : part.ry()) * Mth.DEG_TO_RAD;
            float rz = (mirrored ? -part.rz() : part.rz()) * Mth.DEG_TO_RAD;
            this.sinX = Mth.sin(rx); this.cosX = Mth.cos(rx);
            this.sinY = Mth.sin(ry); this.cosY = Mth.cos(ry);
            this.sinZ = Mth.sin(rz); this.cosZ = Mth.cos(rz);
        }

        void map(float lx, float ly, float lz, float uAlong, float[] out) {
            // Apply curvature bend along Z & X before scaling/rotating
            lz += curve * 0.045f * uAlong * uAlong;
            if (mirrored) lx = -lx;

            float x = lx * sx;
            float y = ly * sy;
            float z = lz * sz;

            // Z rotation
            float x1 = x * cosZ - y * sinZ;
            float y1 = x * sinZ + y * cosZ;
            float z1 = z;

            // X rotation
            float y2 = y1 * cosX - z1 * sinX;
            float z2 = y1 * sinX + z1 * cosX;
            float x2 = x1;

            // Y rotation
            float x3 = x2 * cosY + z2 * sinY;
            float z3 = -x2 * sinY + z2 * cosY;

            out[0] = x3 + tx;
            out[1] = y2 + ty;
            out[2] = z3 + tz;
        }
    }

    private static float facetNoise(float x, float y, float z) {
        int ix = Math.round(x * 36f);
        int iy = Math.round(y * 36f);
        int iz = Math.round(z * 36f);
        int h = ix * 374761393 + iy * 668265263 + iz * 2147483647;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535f;
    }

    public static int scaleRgb(int rgb, float factor) {
        int r = Mth.clamp(Math.round(((rgb >> 16) & 255) * factor), 0, 255);
        int g = Mth.clamp(Math.round(((rgb >> 8) & 255) * factor), 0, 255);
        int b = Mth.clamp(Math.round((rgb & 255) * factor), 0, 255);
        return (r << 16) | (g << 8) | b;
    }

    public static int lerpRgb(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        int r = Math.round(Mth.lerp(t, ar, br));
        int g = Math.round(Mth.lerp(t, ag, bg));
        int bl = Math.round(Mth.lerp(t, ab, bb));
        return (r << 16) | (g << 8) | bl;
    }

    private static int packColor(int rgb, int alpha) {
        return ((alpha & 255) << 24) | (rgb & 0xFFFFFF);
    }

    private HelmetMeshBuilder() {}
}
