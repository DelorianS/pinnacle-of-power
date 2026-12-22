package com.pinnacle.pop.geonosis;

import com.pinnacle.pop.planet.ColumnPlan;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.Arrays;

/**
 * One column of Geonosis at a time, the same every time it is asked for. A rust plain of red dust and rocky pavement,
 * rolling into banded mesas and buttes with terraced cliffs, cut by winding gorges and pocked by meteor craters from the
 * ring. Hive spires of stacked swellings rise over it in loose colonies, fields of thin needles crowd the low ground and
 * the droid foundries' stacks send up smoke. In the middle of a levelled plain stands the Petranaki arena ({@link #ARENA}).
 */
public final class GeonosisColumn {
    public static final int MIN = -64;
    public static final int HEIGHT = 384;
    /** Top of the arena floor and the plain around it. */
    public static final int GROUND_Y = 72;
    /** The landing ground south of the arena's gorge. */
    public static final int PORT_X = 0, PORT_Z = 152;
    private static final int REACH = 128;
    private static final ColumnPlan ARENA = new ColumnPlan("geonosis_arena", REACH);
    /** Plain kept level round the arena, as a rounded-square distance from its middle. */
    private static final int FLAT = REACH + 36;

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
    private static final BlockState RED_SAND = Blocks.RED_SAND.defaultBlockState();
    private static final BlockState RED_SANDSTONE = Blocks.RED_SANDSTONE.defaultBlockState();
    private static final BlockState HARDPAN = Blocks.ORANGE_TERRACOTTA.defaultBlockState();
    private static final BlockState GRANITE = Blocks.GRANITE.defaultBlockState();
    private static final BlockState TERRACOTTA = Blocks.TERRACOTTA.defaultBlockState();
    private static final BlockState ORANGE = Blocks.ORANGE_TERRACOTTA.defaultBlockState();
    private static final BlockState RED = Blocks.RED_TERRACOTTA.defaultBlockState();
    private static final BlockState BROWN = Blocks.BROWN_TERRACOTTA.defaultBlockState();
    private static final BlockState LIGHT = Blocks.LIGHT_GRAY_TERRACOTTA.defaultBlockState();
    private static final BlockState YELLOW = Blocks.YELLOW_TERRACOTTA.defaultBlockState();
    private static final BlockState SMOOTH = Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState();
    private static final BlockState CUT = Blocks.CUT_RED_SANDSTONE.defaultBlockState();
    private static final BlockState CHISELED = Blocks.CHISELED_RED_SANDSTONE.defaultBlockState();
    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState DEEPSLATE = Blocks.DEEPSLATE.defaultBlockState();
    private static final BlockState TUFF = Blocks.TUFF.defaultBlockState();
    private static final BlockState MUD_BRICKS = Blocks.MUD_BRICKS.defaultBlockState();
    private static final BlockState PACKED_MUD = Blocks.PACKED_MUD.defaultBlockState();
    private static final BlockState MUD_WALL = Blocks.MUD_BRICK_WALL.defaultBlockState();
    private static final BlockState HAY = Blocks.HAY_BLOCK.defaultBlockState();
    private static final BlockState SMOKE = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true);
    private static final BlockState DEAD_BUSH = Blocks.DEAD_BUSH.defaultBlockState();
    private static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState();
    private static final BlockState SPIKE_TIP = spike(DripstoneThickness.TIP), SPIKE_FRUSTUM = spike(DripstoneThickness.FRUSTUM);

    /** Rock strata, one entry per block layer: thick rust bands with thin dark and pale ones between. */
    private static final BlockState[] STRATA = strata(
            TERRACOTTA, 4, ORANGE, 3, RED, 1, TERRACOTTA, 2, LIGHT, 1, ORANGE, 4, BROWN, 1, SMOOTH, 2, TERRACOTTA, 3,
            ORANGE, 2, RED, 2, YELLOW, 1, TERRACOTTA, 3, ORANGE, 2);

    private static final SimplexNoise DUNE = noise(1), DUNE2 = noise(2), MESA = noise(3), MESA2 = noise(4), MESA3 = noise(5),
            LIFT = noise(6), BUTTE = noise(7), WARP_X = noise(8), WARP_Z = noise(9), GORGE = noise(10), PATCH = noise(11),
            PATCH2 = noise(12), STRATA_WARP = noise(13), STRATA_WARP2 = noise(14), VARNISH = noise(15), VARNISH2 = noise(16),
            COLONY = noise(17), NEEDLES = noise(18), ROCKY = noise(19), GORGE_FLOOR = noise(20);

    private final BlockState[] col = new BlockState[HEIGHT];

    private static SimplexNoise noise(long salt) { return new SimplexNoise(new LegacyRandomSource(0x6E05150L * 31 + salt)); }

    private static BlockState spike(DripstoneThickness thickness) {
        return Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.THICKNESS, thickness)
                .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.UP);
    }

    private static BlockState[] strata(Object... bands) {
        int n = 0;
        for (int i = 1; i < bands.length; i += 2) n += (Integer) bands[i];
        BlockState[] out = new BlockState[n];
        for (int i = 0, at = 0; i < bands.length; i += 2)
            for (int k = 0; k < (Integer) bands[i + 1]; k++) out[at++] = (BlockState) bands[i];
        return out;
    }

    private static double n(SimplexNoise s, double x, double z, double scale) { return s.getValue(x / scale, z / scale); }

    private static double smooth(double t) { t = Mth.clamp(t, 0, 1); return t * t * (3 - 2 * t); }

    private static long hash(long x, long y, long z, long salt) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L ^ salt * 0x27D4EB2F165667C5L;
        h ^= h >>> 31; h *= 0x7FB5D329728EA185L; h ^= h >>> 27; h *= 0x81DADEF4BC2DD44DL; h ^= h >>> 33;
        return h;
    }

    /** A number in 0..1 from a hash, picking out one of several independent values with k. */
    private static double u(long h, int k) { return (hash(h, k, 0, 7) >>> 11) * 0x1.0p-53; }

    // ------------------------------------------------------------------ height

    /** Blends wild terrain in from nothing at the levelled plain round the arena. */
    private static double wild(int x, int z) {
        double ax = Math.abs(x), az = Math.abs(z - 10);
        double d = Math.pow(ax * ax * ax * ax + az * az * az * az, .25);
        return smooth((d - FLAT) / 110);
    }

    /** Top block of the ground in this column. */
    public static int height(int x, int z) {
        double w = wild(x, z);
        if (w <= 0) return GROUND_Y;
        double dunes = 2.6 * n(DUNE, x, z, 150) + 1.3 * n(DUNE2, x, z, 41);
        // Near the arena the mesas and gorges thin out rather than shrink, so every cliff keeps its full height.
        double calm = 1 - w;
        double m = n(MESA, x, z, 340) + .45 * n(MESA2, x, z, 115) + .14 * n(MESA3, x, z, 28) - 1.3 * calm;
        // Mesas rise in sheer cliffs from the plain, buttes in a second tier on top; both are terraced into ledges.
        double lift = smooth((m - .30) / .025) * (26 + 12 * n(LIFT, x, z, 260));
        lift += smooth((m - .62) / .02) * (17 + 8 * n(BUTTE, x, z, 90));
        lift = terrace(lift, 8) + 1.5 * n(DUNE2, x * 3, z * 3, 20) * smooth(lift / 6);
        double h = dunes * w + lift + crater(x, z) * smooth(w * 2 - 1);
        // Gorges: winding cracks where a ridged noise peaks. The walls drop in two steps: a sheer upper cliff to a
        // narrow bench, then a second cliff to the sandy floor.
        double wx = x + 46 * n(WARP_X, x, z, 210), wz = z + 46 * n(WARP_Z, x, z, 210);
        double ridge = 1 - Math.abs(n(GORGE, wx, wz, 460)) - .08 * calm;
        double cut = .45 * smooth((ridge - .948) / .006) + .55 * smooth((ridge - .962) / .006);
        if (cut > 0) h += (-13 + 2 * n(GORGE_FLOOR, x, z, 30) - h) * cut;
        return GROUND_Y + (int) Math.round(h);
    }

    private static double terrace(double h, double step) {
        double q = Math.floor(h / step), f = h / step - q;
        return q * step + step * smooth((f - .78) / .22);
    }

    /** Bowls with raised rims where pieces of the ring came down. */
    private static double crater(int x, int z) {
        final int cell = 270;
        int ci = Math.floorDiv(x, cell), cj = Math.floorDiv(z, cell);
        double out = 0;
        for (int i = ci - 1; i <= ci + 1; i++) for (int j = cj - 1; j <= cj + 1; j++) {
            long h = hash(i, j, 0, 31);
            if (u(h, 0) > .42) continue;
            double cx = i * cell + 50 + u(h, 1) * (cell - 100), cz = j * cell + 50 + u(h, 2) * (cell - 100);
            double r = 12 + 26 * u(h, 3), q = Math.hypot(x - cx, z - cz);
            if (q > r * 2.2) continue;
            if (q < r) out -= r * .42 * (1 - (q / r) * (q / r));
            out += r * .2 * Math.exp(-Math.pow((q - r) / (r * .28), 2));
        }
        return out;
    }

    // ------------------------------------------------------------------ the column

    public BlockState[] build(int x, int z) { return build(x,z,false); }

    /** Far samples retain every mesa, crater and canyon without resolving small outcrops. */
    public static BlockState ridge(int x,int z,int top) {
        return surface(x,z,top,top>GROUND_Y+5 ? 2 : 0);
    }

    /** Same features and top blocks, skipping buried strata outside the excavated arena. */
    public BlockState[] skyline(int x,int z) { return build(x,z,!ARENA.built(x,z)); }

    private BlockState[] build(int x,int z,boolean skyline) {
        Arrays.fill(col, AIR);
        col[0] = BEDROCK;
        int top = height(x, z);
        int slope = 0;
        slope = Math.max(slope, Math.abs(height(x + 1, z) - top));
        slope = Math.max(slope, Math.abs(height(x - 1, z) - top));
        slope = Math.max(slope, Math.abs(height(x, z + 1) - top));
        slope = Math.max(slope, Math.abs(height(x, z - 1) - top));
        BlockState skin = surface(x, z, top, slope);
        if (skyline) col[top-MIN]=skin;
        else for (int y = MIN + 1; y <= top; y++) col[y - MIN] = below(x, y, z, top, slope, skin);
        boolean wild = wild(x, z) > 0;
        if (wild) features(x, z, top);
        ARENA.apply(col, x, z, GROUND_Y - MIN);
        if (!ARENA.built(x, z)) {
            port(x, z);
            way(x, z);
            if (col[top + 1 - MIN].isAir()) scatter(x, z, top, skin);
        }
        if(skyline && col[top-MIN].isAir()) return build(x,z);
        return col;
    }

    private static BlockState surface(int x, int z, int top, int slope) {
        if (slope >= 2) return stratum(x, top, z);
        if (top < GROUND_Y - 6) return RED_SAND;
        double p = n(PATCH, x, z, 44) + .35 * n(PATCH2, x, z, 11);
        if (p > .5) return n(ROCKY, x, z, 4) > .15 ? GRANITE : TERRACOTTA;
        if (p < -.48) return HARDPAN;
        return RED_SAND;
    }

    private static BlockState below(int x, int y, int z, int top, int slope, BlockState skin) {
        int depth = top - y;
        if (y < -8) return n(VARNISH2, x + y * 7, z, 9) > .55 ? TUFF : DEEPSLATE;
        if (y < GROUND_Y - 44 && depth > 6) return n(PATCH2, x + y * 3, z - y * 2, 14) > .35 ? GRANITE : STONE;
        if (depth == 0) return skin;
        if (slope <= 1 && depth <= 3) return depth < 3 && skin == RED_SAND ? RED_SAND : RED_SANDSTONE;
        return stratum(x, y, z);
    }

    /** Strata dip gently to the north-east and wander; desert varnish streaks some faces darker from top to bottom. */
    static BlockState stratum(int x, int y, int z) {
        double warp = 4 * n(STRATA_WARP, x, z, 46) + 1.6 * n(STRATA_WARP2, x, z, 9) - .06 * x + .04 * z;
        BlockState s = STRATA[Math.floorMod((int) Math.round(y + warp), STRATA.length)];
        if (VARNISH.getValue(x / 1.8, y / 60.0, z / 1.8) > .5 && VARNISH2.getValue(x / 9.0, y / 14.0, z / 9.0) > 0) {
            if (s == ORANGE) return TERRACOTTA;
            if (s == TERRACOTTA || s == RED) return BROWN;
            if (s == SMOOTH) return ORANGE;
            if (s == LIGHT || s == YELLOW) return TERRACOTTA;
        }
        return s;
    }

    // ------------------------------------------------------------------ spires, needles, boulders and foundry stacks

    private void features(int x, int z, int top) {
        spires(x, z, 64, 41, false);
        spires(x, z, 19, 43, true);
        boulders(x, z);
        stacks(x, z);
    }

    /** Hive spires in colonies (cell 64) and fields of needles (cell 19): stacked swellings tapering to a point. */
    private void spires(int x, int z, int cell, int salt, boolean needle) {
        int ci = Math.floorDiv(x, cell), cj = Math.floorDiv(z, cell);
        for (int i = ci - 1; i <= ci + 1; i++) for (int j = cj - 1; j <= cj + 1; j++) {
            long h = hash(i, j, salt, 41);
            double cx = i * cell + cell * .15 + u(h, 1) * cell * .7, cz = j * cell + cell * .15 + u(h, 2) * cell * .7;
            double r0 = needle ? .9 + 1.5 * u(h, 3) : 3 + 5.5 * u(h, 3);
            if (Math.abs(x - cx) > r0 + 5 || Math.abs(z - cz) > r0 + 5) continue;
            double crowd = needle ? n(NEEDLES, cx, cz, 170) : n(COLONY, cx, cz, 520);
            double chance = needle ? (crowd > .25 ? .7 : .05) : .2 + .5 * smooth((crowd + .2) / .6);
            if (u(h, 0) > chance) continue;
            int bx = (int) Math.round(cx), bz = (int) Math.round(cz);
            if (wild(bx, bz) < .35) continue;
            int height = needle ? 6 + (int) (22 * Math.pow(u(h, 4), 1.4)) : 24 + (int) (66 * Math.pow(u(h, 4), 1.3));
            int bulbs = needle ? 2 + (int) (2 * u(h, 5)) : 3 + (int) (5 * u(h, 5));
            spire(x, z, cx, cz, height(bx, bz) - 2, height, r0, bulbs, u(h, 6), (long) (u(h, 7) * 1000));
        }
    }

    private void spire(int x, int z, double cx, double cz, int base, int height, double r0, int bulbs, double phase, long seed) {
        double lean = 2.2 * height / 40.0, lx = Math.sin(seed) * lean, lz = Math.cos(seed) * lean;
        for (int i = 0; i < height; i++) {
            double t = (double) i / height, cycle = t * bulbs + phase, f = cycle - Math.floor(cycle);
            double swell = Math.sin(Math.PI * f); swell *= swell;
            double r = r0 * Math.pow(1 - t, .8) * (.78 + .36 * swell) + .15;
            double q = Math.hypot(x - cx - lx * t * t, z - cz - lz * t * t);
            if (q > r) continue;
            int y = base + i;
            if (y - MIN <= 0 || y - MIN >= HEIGHT) continue;
            long h = hash(x, y, z, seed);
            // Nest holes in the skin of the big spires.
            if (q > r - 1 && r > 2.2 && i > 3 && i < height - 6 && u(h, 0) < .035) { col[y - MIN] = AIR; continue; }
            col[y - MIN] = swell < .2 ? BROWN : u(h, 1) < .3 ? TERRACOTTA : f < .6 ? ORANGE : RED;
        }
        int tx = (int) Math.round(cx + lx), tz = (int) Math.round(cz + lz), y = base + height;
        if (x == tx && z == tz && y + 1 - MIN < HEIGHT) {
            col[y - MIN] = SPIKE_FRUSTUM;
            col[y + 1 - MIN] = SPIKE_TIP;
        }
    }

    /** Fallen rock lying about the rocky pavement. */
    private void boulders(int x, int z) {
        final int cell = 9;
        int ci = Math.floorDiv(x, cell), cj = Math.floorDiv(z, cell);
        for (int i = ci - 1; i <= ci + 1; i++) for (int j = cj - 1; j <= cj + 1; j++) {
            long h = hash(i, j, 0, 53);
            double cx = i * cell + 1 + u(h, 1) * (cell - 2), cz = j * cell + 1 + u(h, 2) * (cell - 2);
            double rx = 1.1 + 1.6 * u(h, 3), rz = 1.1 + 1.6 * u(h, 4), ry = .9 + 1.1 * u(h, 5);
            if (Math.abs(x - cx) > rx || Math.abs(z - cz) > rz) continue;
            double rocky = n(PATCH, cx, cz, 44);
            if (u(h, 0) > (rocky > .35 ? .32 : .05)) continue;
            int bx = (int) Math.round(cx), bz = (int) Math.round(cz);
            if (wild(bx, bz) < .2) continue;
            double cy = height(bx, bz) + ry * .35;
            BlockState rock = u(h, 6) < .4 ? GRANITE : u(h, 6) < .75 ? TERRACOTTA : ORANGE;
            for (int y = (int) Math.floor(cy - ry); y <= (int) Math.ceil(cy + ry); y++) {
                double dx = (x - cx) / rx, dy = (y - cy) / ry, dz = (z - cz) / rz;
                if (dx * dx + dy * dy + dz * dz <= 1 - .25 * u(hash(x, y, z, 5), 0) && y - MIN > 0 && y - MIN < HEIGHT)
                    col[y - MIN] = rock;
            }
        }
    }

    /** Foundry stacks: banded mud-brick cones with a smoking fire in the mouth. */
    private void stacks(int x, int z) {
        final int cell = 210;
        int ci = Math.floorDiv(x, cell), cj = Math.floorDiv(z, cell);
        for (int i = ci - 1; i <= ci + 1; i++) for (int j = cj - 1; j <= cj + 1; j++) {
            long h = hash(i, j, 0, 67);
            if (u(h, 0) > .45) continue;
            int cx = i * cell + 30 + (int) (u(h, 1) * (cell - 60)), cz = j * cell + 30 + (int) (u(h, 2) * (cell - 60));
            if (Math.abs(x - cx) > 5 || Math.abs(z - cz) > 5 || wild(cx, cz) < .5) continue;
            int base = height(cx, cz) - 1, tall = 16 + (int) (10 * u(h, 3));
            double q = Math.hypot(x - cx, z - cz);
            for (int k = 0; k <= tall; k++) {
                double r = 4.2 - 2.4 * k / tall;
                if (q > r) continue;
                int y = base + k;
                col[y - MIN] = k % 6 == 5 ? BROWN : q > r - 1 ? MUD_BRICKS : PACKED_MUD;
            }
            int y = base + tall;
            if (q < .5) { col[y - MIN] = HAY; col[y + 1 - MIN] = SMOKE; }
            else if (q < 2.3 && q > 1.2) col[y + 1 - MIN] = MUD_WALL;
        }
    }

    // ------------------------------------------------------------------ the landing ground and the way to the arena

    /** A round landing ground of red sandstone at the end of the arena's gorge, lamps round its rim. */
    private void port(int x, int z) {
        double q = Math.hypot(x - PORT_X, z - PORT_Z);
        if (q > 13) return;
        int y = GROUND_Y - MIN;
        if (q <= 12) {
            col[y] = q > 11 ? BROWN : q > 7.5 ? SMOOTH : q > 6.5 ? CUT : q > 1.6 ? SMOOTH : CHISELED;
            for (int k = 1; k < 30; k++) col[y + k] = AIR;
        }
        double a = Math.toDegrees(Math.atan2(z - PORT_Z, x - PORT_X));
        if (q > 12.4 && q < 13 && Math.floorMod((int) Math.round(a), 45) < 4) {
            col[y + 1] = MUD_WALL; col[y + 2] = MUD_WALL; col[y + 3] = LANTERN;
        }
    }

    /** The paved way from the end of the gorge to the landing ground. */
    private void way(int x, int z) {
        if (z <= REACH || z >= PORT_Z - 11 || Math.abs(x) > 3) return;
        int y = GROUND_Y - MIN;
        col[y] = Math.abs(x) < 2 ? SMOOTH : Math.abs(x) == 2 ? CUT : MUD_BRICKS;
        for (int k = 1; k < 8; k++) col[y + k] = AIR;
    }

    private void scatter(int x, int z, int top, BlockState skin) {
        int y = top + 1 - MIN;
        if (y >= HEIGHT) return;
        double r = u(hash(x, 0, z, 77), 0);
        if (skin == RED_SAND && r < .006) col[y] = DEAD_BUSH;
        else if ((skin == GRANITE || skin == TERRACOTTA) && r < .02) {
            col[y] = r < .008 ? SPIKE_FRUSTUM : SPIKE_TIP;
            if (r < .008 && y + 1 < HEIGHT) col[y + 1] = SPIKE_TIP;
        }
    }
}
