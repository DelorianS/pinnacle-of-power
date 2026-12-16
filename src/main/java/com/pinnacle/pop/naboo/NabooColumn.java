package com.pinnacle.pop.naboo;

import com.pinnacle.pop.smuggling.Ports;
import com.pinnacle.pop.smuggling.SmugglingRegistry;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.Arrays;

/**
 * Deterministic column builder for Planet Naboo. Generates the dramatic Theed cliff escarpment,
 * three plunging Solleu waterfalls, Theed Royal Palace (multi-tone shaded sandstone rotundas,
 * slab-smoothed ribbed verdigris domes, needle spire, cylindrical cliff turrets and skybridges),
 * the ceremonial viaduct to the Royal Landing Plaza, Venetian Theed town quarters, and rolling
 * emerald plains & Lake Country beyond.
 */
public final class NabooColumn {
    public static final int MIN = -64;
    public static final int HEIGHT = 384;
    public static final int PLATEAU_Y = 124;
    public static final int SEA_Y = 62;

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
    private static final BlockState DEEPSLATE = Blocks.DEEPSLATE.defaultBlockState();
    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState ANDESITE = Blocks.ANDESITE.defaultBlockState();
    private static final BlockState MOSSY = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
    private static final BlockState DRIPSTONE = Blocks.DRIPSTONE_BLOCK.defaultBlockState();
    private static final BlockState MOSS = Blocks.MOSS_BLOCK.defaultBlockState();
    private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
    private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
    private static final BlockState SAND = Blocks.SAND.defaultBlockState();
    private static final BlockState WATER = Blocks.WATER.defaultBlockState();

    // Shaded sandstone / limestone architectural gradient (dark AO base -> warm cream -> sunlit alabaster)
    private static final BlockState PACKED_MUD = Blocks.PACKED_MUD.defaultBlockState();
    private static final BlockState MUD_BRICK = Blocks.MUD_BRICKS.defaultBlockState();
    private static final BlockState TERRACOTTA = Blocks.TERRACOTTA.defaultBlockState();
    private static final BlockState SAND_ROUGH = Blocks.SANDSTONE.defaultBlockState();
    private static final BlockState CUT_SAND = Blocks.CUT_SANDSTONE.defaultBlockState();
    private static final BlockState SANDSTONE = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
    private static final BlockState END_BRICK = Blocks.END_STONE_BRICKS.defaultBlockState();
    private static final BlockState CHISELED = Blocks.CHISELED_SANDSTONE.defaultBlockState();
    private static final BlockState WARM_WALL = Blocks.WHITE_TERRACOTTA.defaultBlockState();
    private static final BlockState CALCITE = Blocks.CALCITE.defaultBlockState();
    private static final BlockState BONE = Blocks.BONE_BLOCK.defaultBlockState();
    private static final BlockState QUARTZ = Blocks.SMOOTH_QUARTZ.defaultBlockState();
    private static final BlockState PILLAR = Blocks.QUARTZ_PILLAR.defaultBlockState();

    // Waxed verdigris copper dome gradient (stays stable over time with rich patina & sunlight transitions)
    private static final BlockState COPPER_W = Blocks.WAXED_WEATHERED_COPPER.defaultBlockState();
    private static final BlockState COPPER_W_CUT = Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState();
    private static final BlockState COPPER_EXP = Blocks.WAXED_EXPOSED_CUT_COPPER.defaultBlockState();
    private static final BlockState COPPER_CUT = Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState();
    private static final BlockState COPPER_OX = Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState();
    private static final BlockState PRISMARINE_BRICK = Blocks.PRISMARINE_BRICKS.defaultBlockState();
    private static final BlockState COPPER_RIB = Blocks.DARK_PRISMARINE.defaultBlockState();
    private static final BlockState GOLD_TRIM = Blocks.RAW_GOLD_BLOCK.defaultBlockState();

    // Shaded warm Mediterranean terracotta roof palette
    private static final BlockState RED_TERRA = Blocks.RED_TERRACOTTA.defaultBlockState();
    private static final BlockState ORANGE_TERRA = Blocks.ORANGE_TERRACOTTA.defaultBlockState();
    private static final BlockState BRICKS = Blocks.BRICKS.defaultBlockState();
    private static final BlockState GRANITE = Blocks.POLISHED_GRANITE.defaultBlockState();

    // Half-block slabs for smooth domes, arches, cornices, plinths & parapets
    private static final BlockState SLAB_COPPER_OX = bottomSlab(Blocks.WAXED_OXIDIZED_CUT_COPPER_SLAB);
    private static final BlockState SLAB_COPPER_W = bottomSlab(Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB);
    private static final BlockState SLAB_RIB = bottomSlab(Blocks.DARK_PRISMARINE_SLAB);
    private static final BlockState SLAB_PRISMARINE = bottomSlab(Blocks.PRISMARINE_BRICK_SLAB);

    private static final BlockState SLAB_SAND_B = bottomSlab(Blocks.SMOOTH_SANDSTONE_SLAB);
    private static final BlockState SLAB_SAND_T = topSlab(Blocks.SMOOTH_SANDSTONE_SLAB);
    private static final BlockState SLAB_CUT_SAND_B = bottomSlab(Blocks.SANDSTONE_SLAB);
    private static final BlockState SLAB_CUT_SAND_T = topSlab(Blocks.SANDSTONE_SLAB);
    private static final BlockState SLAB_QUARTZ_B = bottomSlab(Blocks.SMOOTH_QUARTZ_SLAB);
    private static final BlockState SLAB_QUARTZ_T = topSlab(Blocks.SMOOTH_QUARTZ_SLAB);
    private static final BlockState SLAB_MUD_B = bottomSlab(Blocks.MUD_BRICK_SLAB);
    private static final BlockState SLAB_MUD_T = topSlab(Blocks.MUD_BRICK_SLAB);
    private static final BlockState SLAB_BRICK_B = bottomSlab(Blocks.BRICK_SLAB);
    private static final BlockState SLAB_RED_SAND_B = bottomSlab(Blocks.SMOOTH_RED_SANDSTONE_SLAB);

    private static final BlockState GLASS = Blocks.LIGHT_GRAY_STAINED_GLASS.defaultBlockState();
    private static final BlockState LAMP = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
    private static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState();
    private static final BlockState SEA_LIGHT = Blocks.SEA_LANTERN.defaultBlockState();
    private static final BlockState LOG = Blocks.OAK_LOG.defaultBlockState();
    private static final BlockState CYPRESS = Blocks.SPRUCE_LEAVES.defaultBlockState();
    private static final BlockState OAK_LEAF = Blocks.OAK_LEAVES.defaultBlockState();
    private static final BlockState[] FLOWERS = {
            Blocks.POPPY.defaultBlockState(), Blocks.DANDELION.defaultBlockState(),
            Blocks.CORNFLOWER.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState(),
            Blocks.AZURE_BLUET.defaultBlockState()
    };

    private final BlockState[] col = new BlockState[HEIGHT];
    private final Theed theed = new Theed(col);

    private static BlockState bottomSlab(Block b) {
        return b.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    }

    private static BlockState topSlab(Block b) {
        return b.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    }

    private static double sunDirection(double dx, double dz, double dist) {
        return (dx * -0.45 + dz * 0.89) / Math.max(1.0, dist);
    }

    private static BlockState stoneShade(int x, int y, int z, double heightT, double sunDot, boolean underEave) {
        double n = smoothNoise(x * 0.14 + y * 0.09, z * 0.14 - y * 0.07);
        double tone = Mth.clamp(0.18 + 0.54 * heightT + 0.22 * sunDot + 0.08 * n - (underEave ? 0.28 : 0.0), 0.0, 1.0);
        if (tone < 0.14) return PACKED_MUD;
        if (tone < 0.26) return TERRACOTTA;
        if (tone < 0.38) return SAND_ROUGH;
        if (tone < 0.52) return CUT_SAND;
        if (tone < 0.68) return SANDSTONE;
        if (tone < 0.80) return END_BRICK;
        if (tone < 0.90) return WARM_WALL;
        return CALCITE;
    }

    private static BlockState domeShade(int x, int y, int z, double normH, double sunDot, boolean onRib) {
        if (onRib) {
            return normH > 0.65 && sunDot > 0.1 ? COPPER_CUT : COPPER_RIB;
        }
        double n = smoothNoise(x * 0.16, z * 0.16 + y * 0.11);
        double patina = Mth.clamp(0.20 + 0.55 * normH + 0.24 * sunDot + 0.10 * n, 0.0, 1.0);
        if (patina < 0.26) return COPPER_W;
        if (patina < 0.44) return COPPER_W_CUT;
        if (patina < 0.64) return COPPER_CUT;
        if (patina < 0.86) return COPPER_OX;
        return PRISMARINE_BRICK;
    }

    private static BlockState domeCapSlab(double normH, double sunDot, boolean onRib) {
        if (onRib) return SLAB_RIB;
        double lit = normH + sunDot * 0.35;
        if (lit < 0.45) return SLAB_COPPER_W;
        if (lit > 0.88) return SLAB_PRISMARINE;
        return SLAB_COPPER_OX;
    }

    public static double cliffZ(int x) {
        double promontory = 14.0 * Math.exp(-(x * x) / (44.0 * 44.0));
        double westGorge = -8.0 * Math.exp(-((x + 42.0) * (x + 42.0)) / (14.0 * 14.0));
        double eastGorge = -6.0 * Math.exp(-((x - 44.0) * (x - 44.0)) / (16.0 * 16.0));
        double curve = 7.0 * Math.sin(x * 0.022) + 4.0 * Math.cos(x * 0.055);
        return 42.0 + promontory + westGorge + eastGorge + curve;
    }

    public BlockState[] build(int x, int z) {
        Arrays.fill(col, AIR);
        set(MIN, BEDROCK);

        double distPalace = Math.hypot(x, z + 6.0);
        double distPort = Math.hypot(x, z - 96.0);
        double cliff = cliffZ(x);

        // 1. Base terrain: Theed cliff plateau north of cliffZ(x), plunging into Solleu Valley & Lake Country
        int groundY = Theed.basin(x,z,terrainHeight(x, z, distPalace, cliff));
        fillStrata(x, z, groundY, distPalace, cliff);

        // Fill Solleu valley / lakes up to SEA_Y
        if (groundY < SEA_Y) {
            for (int y = groundY + 1; y <= SEA_Y; y++) set(y, WATER);
        }

        // 2. Three dramatic plunging waterfalls cascading off the Theed cliff escarpment
        paintWaterfall(x, z, -42, 3, cliff);
        paintWaterfall(x, z, -16, 2, cliff);
        paintWaterfall(x, z, 44, 2, cliff);

        // 3. Theed Royal Palace Complex + Needle Spire + Cliffside Turrets & Skybridges
        if (distPalace <= 66.0) {
            buildPalaceComplex(x, z);
        }

        // 4. Grand Ceremonial Viaduct Bridge (z = 22..84) + Royal Landing Deck (0, 124, 96)
        if (Math.abs(x) <= 9 && z >= 22 && z <= 84) {
            buildCeremonialBridge(x, z);
        }
        if (distPort <= 18.5) {
            buildLandingDeck(x, z, distPort);
        }

        // 5. Theed Venetian Town Quarter on plateau around the Palace
        if (distPalace > 56.0 && distPalace <= 172.0 && z <= cliff - 6.0) {
            buildTheedQuarter(x, z);
        }

        // 6. Nature: Mediterranean cypress groves, oak trees, wildflower meadows & lakeside retreats
        if (distPalace > 64.0 && distPort > 20.0 && !(Math.abs(x) <= 10 && z >= 20 && z <= 98)) {
            if (distPalace > 172.0 || z > cliff + 8.0) {
                decorateNature(x, z, groundY);
            }
        }

        theed.build(x,z,groundY);
        if (z>=40 && z<=65) {
            if (x>0) customsPavilion(x-Ports.NABOO_CUSTOMS.getX(),z-Ports.NABOO_CUSTOMS.getZ());
            else spiceStall(Ports.NABOO_BROKER.getX()-x,z-Ports.NABOO_BROKER.getZ());
        }
        return col;
    }

    private int terrainHeight(int x, int z, double distPalace, double cliff) {
        double hills = 68.0
                + 16.0 * smoothNoise(x * 0.0085, z * 0.0085)
                + 7.5 * smoothNoise(x * 0.023 + 17.3, z * 0.023 - 9.1)
                + 2.5 * smoothNoise(x * 0.065 - 4.2, z * 0.065 + 11.7);
        double riverCenter = 28.0 * Math.sin(z * 0.015) - 18.0 * Math.cos(z * 0.009);
        double riverDist = Math.abs(x - riverCenter);
        if (z > cliff + 6.0) {
            double riverCarve = 16.0 * Math.exp(-(riverDist * riverDist) / (26.0 * 26.0));
            double lakeBasin = Math.max(0.0, smoothNoise(x * 0.0055 + 41.0, z * 0.0055 - 23.0) - 0.12) * 28.0;
            hills -= (riverCarve + lakeBasin);
        }
        int valleyY = Mth.clamp((int) Math.round(hills), 48, 106);

        double plateauMask = Mth.clamp((215.0 - distPalace) / 55.0, 0.0, 1.0);
        if (plateauMask <= 0.0) return valleyY;

        double dz = z - cliff;
        double cliffBlend;
        if (dz <= -2.0) {
            cliffBlend = 1.0;
        } else if (dz >= 14.0) {
            cliffBlend = 0.0;
        } else {
            double t = (dz + 2.0) / 16.0;
            double crag = 0.07 * Math.sin(x * 0.27 + z * 0.31);
            cliffBlend = Mth.clamp(1.0 - (t * t * (3.0 - 2.0 * t)) + crag, 0.0, 1.0);
        }

        if (dz > 2.0 && dz < 26.0 && Math.abs(x) < 76) {
            double pool = Math.exp(-((dz - 14.0) * (dz - 14.0)) / 90.0);
            valleyY = Math.min(valleyY, (int) Math.round(58.0 - 5.0 * pool));
        }

        double target = Mth.lerp(cliffBlend * plateauMask, valleyY, PLATEAU_Y - 1);
        if (dz < -50.0 && distPalace > 130.0) {
            target += 9.0 * smoothNoise(x * 0.015, z * 0.015) * Mth.clamp((distPalace - 130.0) / 70.0, 0.0, 1.0);
        }
        return (int) Math.round(target);
    }

    private void fillStrata(int x, int z, int topY, double distPalace, double cliff) {
        for (int y = MIN + 1; y <= topY; y++) {
            if (y < 0) {
                set(y, DEEPSLATE);
            } else if (y < topY - 4) {
                boolean cliffFace = z > cliff - 4 && z < cliff + 18 && distPalace < 200;
                if (cliffFace && y > 62) {
                    int h = hash(x, y, z);
                    set(y, (h & 7) == 0 ? MOSSY : (h & 7) == 1 ? DRIPSTONE : (h & 3) == 0 ? ANDESITE : STONE);
                } else {
                    set(y, STONE);
                }
            } else if (y < topY) {
                boolean steep = z > cliff - 2 && z < cliff + 14 && distPalace < 200;
                set(y, steep ? ((hash(x, y, z) & 3) == 0 ? MOSSY : STONE) : (topY <= SEA_Y + 1 ? SAND : DIRT));
            } else {
                boolean onPlaza = distPalace <= 56.0 && z <= cliff;
                boolean steep = z > cliff - 1 && z < cliff + 13 && distPalace < 200;
                if (onPlaza) {
                    set(y, plazaTile(x, z));
                } else if (steep) {
                    set(y, (hash(x, y, z) & 2) == 0 ? MOSS : MOSSY);
                } else if (topY <= SEA_Y + 1) {
                    set(y, SAND);
                } else {
                    set(y, GRASS);
                }
            }
        }
    }

    private BlockState plazaTile(int x, int z) {
        int gx = Math.floorMod(x, 8), gz = Math.floorMod(z, 8);
        if (gx == 0 || gz == 0) return QUARTZ;
        if (gx == 4 && gz == 4) return COPPER_CUT;
        return SANDSTONE;
    }

    private void paintWaterfall(int x, int z, int cx, int halfW, double cliff) {
        int dx = Math.abs(x - cx);
        if (dx > halfW + 2) return;
        double dz = z - cliff;

        if (z >= -65 && dz <= 2.5) {
            if (dx <= halfW) {
                for (int y = PLATEAU_Y - 3; y <= PLATEAU_Y + 2; y++) set(y, AIR);
                set(PLATEAU_Y - 4, PRISMARINE_FLOOR(x, z));
                set(PLATEAU_Y - 3, WATER);
                set(PLATEAU_Y - 2, WATER);
            } else if (dx == halfW + 1) {
                set(PLATEAU_Y - 1, CUT_SAND);
                set(PLATEAU_Y, SLAB_SAND_B);
            }
            return;
        }

        if (dz > 2.0 && dz <= 6.5 && dx <= halfW) {
            int curtainBottom = SEA_Y;
            for (int y = curtainBottom; y <= PLATEAU_Y - 2; y++) {
                set(y, WATER);
            }
            for (int y = PLATEAU_Y - 1; y <= PLATEAU_Y + 4; y++) set(y, AIR);
        }

        if (dz > 5.0 && dz <= 18.0 && dx <= halfW + 2) {
            for (int y = SEA_Y - 5; y <= SEA_Y; y++) set(y, WATER);
            set(SEA_Y - 6, (dx == 0 && Math.abs(dz - 10.0) < 2.0) ? SEA_LIGHT : PRISMARINE_FLOOR(x, z));
        }
    }

    private BlockState PRISMARINE_FLOOR(int x, int z) {
        return ((x + z) & 3) == 0 ? COPPER_RIB : Blocks.PRISMARINE.defaultBlockState();
    }

    private void buildPalaceComplex(int x, int z) {
        buildRotunda(x, z, 0, -6, 28.0, 124, 148, 28, 10, true);
        buildRotunda(x, z, -34, 6, 20.0, 124, 140, 18, 6, false);
        buildRotunda(x, z, 28, 8, 16.0, 124, 144, 20, 7, false);

        buildNeedleSpire(x, z, -22, 32, 82, 198);

        buildCliffTurret(x, z, 18, 36, 76, 156, 6.2);
        buildCliffTurret(x, z, 30, 32, 74, 162, 5.8);
        buildCliffTurret(x, z, 38, 42, 70, 152, 5.2);
        buildCliffTurret(x, z, 22, 48, 68, 146, 4.8);
        buildCliffTurret(x, z, 10, 40, 82, 144, 4.5);

        buildSkybridge(x, z, 18, 36, 30, 32, 136);
        buildSkybridge(x, z, 30, 32, 38, 42, 134);
        buildSkybridge(x, z, 18, 36, 22, 48, 130);
    }

    private void buildRotunda(int x, int z, int cx, int cz, double r, int floorY, int eavesY,
                              int domeH, int spireH, boolean grand) {
        double dx = x - cx, dz = z - cz;
        double d = Math.hypot(dx, dz);
        if (d > r + 2.8) return;

        double sunDot = sunDirection(dx, dz, d);

        // Deep cliff foundation anchor with warm mud-to-sandstone shadow shading
        for (int y = 78; y < floorY - 1; y++) {
            if (col[y - MIN] == AIR || col[y - MIN] == WATER) {
                double ft = (y - 78.0) / Math.max(1.0, floorY - 79.0);
                set(y, y < 96 ? (sunDot < -0.15 ? PACKED_MUD : MUD_BRICK) : stoneShade(x, y, z, ft * 0.55, sunDot, y < 104));
            }
        }
        // Inlaid marble-and-copper palace floor
        if (d <= r + 1.5) {
            boolean ring = Math.abs(d - r * 0.52) < 1.2 || Math.abs(d - r * 0.85) < 1.0;
            set(floorY - 1, ring ? COPPER_CUT : ((x + z) & 1) == 0 ? QUARTZ : SANDSTONE);
        }

        double angle = Math.atan2(dz, dx);
        int ribs = grand ? 16 : 12;
        double sector = ((angle + Math.PI) / (2.0 * Math.PI)) * ribs;
        double frac = sector - Math.floor(sector);
        boolean onRib = frac < 0.14 || frac > 0.86;
        boolean doorway = grand && (Math.abs(dx) <= 4.5 || Math.abs(dz) <= 4.5);

        // Stepped base plinth & overhanging architectural cornices around drum perimeter
        if (d > r + 0.6 && d <= r + 1.65) {
            if (!doorway) set(floorY, SLAB_SAND_B);
            set(floorY + 11, SLAB_SAND_T);
            set(eavesY, SLAB_QUARTZ_T);
            if (d <= r + 1.35) set(eavesY + 1, SLAB_SAND_B);
        }

        // Colonnade drum wall (floorY .. eavesY)
        if (d >= r - 2.2 && d <= r + 0.6) {
            for (int y = floorY; y <= eavesY; y++) {
                boolean cornice = y == eavesY || y == eavesY - 1 || y == floorY + 11;
                if (doorway && y < floorY + 10) {
                    boolean archJamb = y == floorY + 9 && ((Math.abs(dx) >= 3.2 && Math.abs(dx) <= 4.5)
                            || (Math.abs(dz) >= 3.2 && Math.abs(dz) <= 4.5));
                    set(y, archJamb ? SLAB_SAND_T : AIR);
                    continue;
                }
                double heightT = (y - floorY) / (double) Math.max(1, eavesY - floorY);
                boolean underEave = y == eavesY - 2 || y == floorY + 10;
                if (cornice) {
                    set(y, y == eavesY ? CHISELED : (sunDot > 0.25 ? CALCITE : QUARTZ));
                } else if (onRib) {
                    set(y, sunDot > 0.35 ? BONE : sunDot < -0.25 ? CUT_SAND : PILLAR);
                } else if ((y >= floorY + 3 && y <= floorY + 8) || (y >= floorY + 13 && y <= eavesY - 3)) {
                    if (d > r - 0.6) {
                        boolean sill = y == floorY + 3 || y == floorY + 13;
                        set(y, sill ? SLAB_SAND_B : GLASS);
                    } else if (y == floorY + 5 || y == floorY + 15) {
                        set(y, LAMP);
                    } else {
                        set(y, AIR);
                    }
                } else {
                    set(y, stoneShade(x, y, z, heightT, sunDot, underEave));
                }
            }
        } else if (d < r - 2.2) {
            for (int y = floorY; y <= eavesY + domeH; y++) set(y, AIR);
            // Smooth stepped inlaid royal dais in grand rotunda
            if (grand) {
                if (d <= 5.5) {
                    set(floorY, d <= 3.2 ? QUARTZ : COPPER_CUT);
                    if (d <= 1.2) set(floorY + 1, LAMP);
                } else if (d <= 6.8) {
                    set(floorY, SLAB_COPPER_OX);
                }
                if (d > 3.2 && d <= 4.4) set(floorY, SLAB_QUARTZ_B);
            }
        }

        // Smooth double-resolution shaded verdigris copper dome (eavesY .. eavesY + domeH)
        if (d <= r + 0.9) {
            double norm = Math.min(1.0, d / (r + 0.6));
            double domeProfile = Math.sqrt(Math.max(0.0, 1.0 - norm * norm));
            double exactOuter = eavesY + domeH * domeProfile;
            int fullTop = (int) Math.floor(exactOuter);
            double innerNorm = Math.min(1.0, d / Math.max(1.0, r - 1.5));
            int innerTop = eavesY + (int) Math.round((domeH - 2.2) * Math.sqrt(Math.max(0.0, 1.0 - innerNorm * innerNorm)));
            for (int y = Math.max(eavesY, innerTop); y <= fullTop; y++) {
                double normH = (y - eavesY) / (double) Math.max(1, domeH);
                if (y == eavesY) {
                    set(y, sunDot < -0.2 ? PACKED_MUD : CHISELED);
                } else {
                    set(y, domeShade(x, y, z, normH, sunDot, onRib));
                }
            }
            double rem = exactOuter - fullTop;
            double crownH = (fullTop + 1 - eavesY) / (double) Math.max(1, domeH);
            if (rem >= 0.78) {
                set(fullTop + 1, domeShade(x, fullTop + 1, z, crownH, sunDot, onRib));
            } else if (rem >= 0.25 && fullTop >= eavesY) {
                set(fullTop + 1, domeCapSlab(crownH, sunDot, onRib));
            }
        }

        // Cupola lantern & gilded finial spire at crown of dome
        int crownBase = eavesY + domeH;
        if (d <= 3.8) {
            for (int y = crownBase; y <= crownBase + 4; y++) {
                if (d > 2.8 && y == crownBase + 4) set(y, SLAB_QUARTZ_T);
                else if (d >= 2.2 && d <= 2.8) set(y, (y == crownBase + 2 && !onRib) ? LAMP : PILLAR);
                else if (d < 2.2 && y == crownBase + 4) set(y, COPPER_OX);
            }
        }
        if (d <= 2.6) {
            if (d > 2.2) {
                set(crownBase + 5, SLAB_COPPER_OX);
            } else {
                int tip = crownBase + 4 + (int) Math.round(spireH * Math.max(0.0, 1.0 - d / 2.2));
                for (int y = crownBase + 4; y <= tip; y++) {
                    set(y, y >= tip - 2 ? GOLD_TRIM : y <= crownBase + 6 ? COPPER_W : COPPER_OX);
                }
            }
        }
    }

    private void buildNeedleSpire(int x, int z, int cx, int cz, int baseY, int tipY) {
        double dx = x - cx, dz = z - cz;
        double d = Math.hypot(dx, dz);
        if (d > 5.8) return;
        double sunDot = sunDirection(dx, dz, d);
        for (int y = baseY; y <= tipY; y++) {
            double u = (y - baseY) / (double) Math.max(1, tipY - baseY);
            double rad = 4.6 * (1.0 - 0.86 * Math.pow(u, 0.85));
            boolean ring = y % 14 == 0;
            if (d <= rad) {
                if (y >= tipY - 2) set(y, GOLD_TRIM);
                else if (y >= tipY - 6) set(y, COPPER_OX);
                else if (y >= tipY - 9) set(y, COPPER_W);
                else if (ring) set(y, CHISELED);
                else set(y, stoneShade(x, y, z, u, sunDot, (y % 14) == 13));
            } else if (ring && d <= rad + 0.85 && y < tipY - 9) {
                set(y, SLAB_SAND_T);
            }
        }
    }

    private void buildCliffTurret(int x, int z, int cx, int cz, int baseY, int topY, double r) {
        double dx = x - cx, dz = z - cz;
        double d = Math.hypot(dx, dz);
        if (d > r + 1.2) return;
        double sunDot = sunDirection(dx, dz, d);
        int eavesY = topY - 10;

        for (int y = baseY; y <= eavesY; y++) {
            double heightT = (y - baseY) / (double) Math.max(1, eavesY - baseY);
            if (d <= r) {
                boolean rim = y == eavesY || y == PLATEAU_Y;
                boolean win = y > PLATEAU_Y + 4 && y < eavesY - 2 && (y % 7 == 0 || y % 7 == 1)
                        && (Math.abs(dx) < 1.2 || Math.abs(dz) < 1.2) && d > r - 1.5;
                if (rim) {
                    set(y, CHISELED);
                } else if (win) {
                    set(y, LAMP);
                } else if (d > r - 1.6 || y < PLATEAU_Y) {
                    if (y < PLATEAU_Y - 10 && sunDot < -0.1) {
                        set(y, (hash(x, y, z) & 2) == 0 ? MOSSY : MUD_BRICK);
                    } else {
                        boolean underEave = y == eavesY - 1 || y == PLATEAU_Y - 1;
                        set(y, stoneShade(x, y, z, heightT, sunDot, underEave));
                    }
                } else {
                    set(y, AIR);
                }
            } else if (d <= r + 0.95) {
                if (y == eavesY) set(y, SLAB_SAND_T);
                else if (y == PLATEAU_Y) set(y, SLAB_SAND_B);
            }
        }

        // Smooth slab-capped verdigris cupola dome + finial
        if (d <= r + 0.65) {
            double norm = Math.min(1.0, d / (r + 0.55));
            double exactDome = eavesY + 10.0 * Math.sqrt(Math.max(0.0, 1.0 - norm * norm));
            int fullTop = (int) Math.floor(exactDome);
            for (int y = eavesY + 1; y <= fullTop; y++) {
                double normH = (y - eavesY) / 10.0;
                set(y, domeShade(x, y, z, normH, sunDot, false));
            }
            double rem = exactDome - fullTop;
            double crownH = (fullTop + 1 - eavesY) / 10.0;
            if (rem >= 0.78) {
                set(fullTop + 1, domeShade(x, fullTop + 1, z, crownH, sunDot, false));
            } else if (rem >= 0.25) {
                set(fullTop + 1, domeCapSlab(crownH, sunDot, false));
            }
            if (d <= 1.0) {
                for (int y = fullTop + 1; y <= fullTop + 5; y++) {
                    set(y, y == fullTop + 5 ? GOLD_TRIM : COPPER_OX);
                }
            }
        }
    }

    private void buildSkybridge(int x, int z, int x0, int z0, int x1, int z1, int deckY) {
        double vx = x1 - x0, vz = z1 - z0;
        double len2 = vx * vx + vz * vz;
        if (len2 < 1.0) return;
        double t = ((x - x0) * vx + (z - z0) * vz) / len2;
        if (t < 0.05 || t > 0.95) return;
        double px = x0 + t * vx, pz = z0 + t * vz;
        double dist = Math.hypot(x - px, z - pz);
        if (dist > 2.2) return;

        double exactBottom = deckY - 4.0 + 4.0 * Math.sin(t * Math.PI);
        int fullBottom = (int) Math.ceil(exactBottom);
        double below = fullBottom - exactBottom;
        for (int y = fullBottom; y <= deckY; y++) {
            if (y == deckY) set(y, QUARTZ);
            else set(y, stoneShade(x, y, z, (y - (deckY - 4)) / 4.0, 0.2, y == fullBottom));
        }
        if (below >= 0.25 && below < 0.78) {
            set(fullBottom - 1, SLAB_SAND_T);
        }
        if (dist > 1.3) {
            set(deckY + 1, SLAB_QUARTZ_B);
        } else {
            set(deckY + 1, AIR);
            set(deckY + 2, AIR);
            set(deckY + 3, AIR);
        }
    }

    private void buildCeremonialBridge(int x, int z) {
        int ax = Math.abs(x);
        for (int y = PLATEAU_Y; y <= PLATEAU_Y + 8; y++) set(y, AIR);

        if (ax <= 7) {
            set(PLATEAU_Y - 1, ax == 0 ? COPPER_CUT : ax <= 2 ? QUARTZ : ax == 7 ? CHISELED : SANDSTONE);
            set(PLATEAU_Y - 2, SANDSTONE);

            int span = Math.floorMod(z - 44, 16);
            double arch = Math.sin((span / 16.0) * Math.PI);
            double exactUnder = (PLATEAU_Y - 3.0) - 14.0 * arch;
            int fullBottom = (int) Math.ceil(exactUnder);
            boolean pier = span <= 2 || span >= 14;
            if (pier || ax == 7) {
                int yStart = pier ? SEA_Y - 4 : fullBottom;
                for (int y = yStart; y <= PLATEAU_Y - 3; y++) {
                    double ht = (y - (SEA_Y - 4)) / (double) Math.max(1, PLATEAU_Y - 3 - (SEA_Y - 4));
                    if (!pier && y < fullBottom) continue;
                    if (y < SEA_Y + 8) {
                        set(y, (hash(x, y, z) & 2) == 0 ? MUD_BRICK : PACKED_MUD);
                    } else {
                        boolean underEave = !pier && y == fullBottom;
                        set(y, stoneShade(x, y, z, ht, ax == 7 ? 0.25 : -0.15, underEave));
                    }
                }
                if (!pier && ax == 7) {
                    double rem = fullBottom - exactUnder;
                    if (rem >= 0.25 && rem < 0.80) set(fullBottom - 1, SLAB_SAND_T);
                }
            }
            if (ax == 7) {
                set(PLATEAU_Y, CUT_SAND);
                if (Math.floorMod(z, 12) == 0) {
                    set(PLATEAU_Y + 1, PILLAR);
                    set(PLATEAU_Y + 2, PILLAR);
                    set(PLATEAU_Y + 3, LAMP);
                    set(PLATEAU_Y + 4, SLAB_COPPER_OX);
                } else {
                    set(PLATEAU_Y + 1, SLAB_QUARTZ_B);
                }
            }
        }
    }

    /** The royal inspectors occupy a verdigris cupola cantilevered off the east of the viaduct. */
    private void customsPavilion(int depth,int side) {
        int a=Math.abs(side);
        if (a>4 || depth < -1 || depth>6 || (depth==6 && a>=3)) return;
        double r=Math.hypot(depth-3,side);
        if (depth>=1) {
            // Remove the original bridge rail and lamp only across the entrance.
            if (depth==1) Arrays.fill(col,124-MIN,129-MIN,AIR);
            for (int y=113+depth;y<123;y++) {
                if (col[y-MIN].isAir() || col[y-MIN].is(Blocks.WATER))
                    set(y,y==122 ? CHISELED : CUT_SAND);
            }
            set(123,r>=3.5 ? CHISELED : QUARTZ);
        }
        if (depth==-1) {
            if (a<=2) set(123,a==2 ? SEA_LIGHT : COPPER_CUT);
            return;
        }
        if (depth==0) {
            if (side==0) set(124,SmugglingRegistry.CUSTOMS.get().defaultBlockState());
            else if (a<=2) set(124,a==2 ? CHISELED : QUARTZ);
        }
        if ((depth==0 || depth==5) && a==3) {
            set(124,CHISELED);
            for (int y=125;y<=128;y++) set(y,PILLAR);
            set(129,CHISELED);
        }
        if (depth==6 || a==4 && depth>=1 && depth<=5) {
            set(124,CUT_SAND);
            set(125,WARM_WALL);
            for (int y=126;y<=128;y++) set(y,depth==3 || depth==6 && a==2 ? PILLAR : GLASS);
            set(129,SANDSTONE);
        }
        if (depth==0 && a==2) {
            set(128,PILLAR);
            set(129,LAMP);
        }
        if (depth==0 && a==1) set(129,QUARTZ);
        set(130,r<2 && depth==2 ? LAMP : QUARTZ);
        set(131,r>3.6 ? COPPER_RIB : CHISELED);
        if (r<=3.8) {
            int cap=132+(int)Math.round(Math.sqrt(3.8*3.8-r*r));
            for (int y=132;y<=cap;y++) set(y,depth==3 || side==0 ? COPPER_CUT : COPPER_OX);
            if (r==0) {
                set(cap+1,LAMP);
                set(cap+2,Blocks.LIGHTNING_ROD.defaultBlockState());
            }
        }
    }

    /** Discreet western flower and fruit stand. A striped awning hangs over the recessed factor. */
    private void spiceStall(int depth,int side) {
        int a=Math.abs(side);
        if (a>3 || depth<0 || depth>5) return;
        if (depth==1) Arrays.fill(col,124-MIN,129-MIN,AIR);
        set(123,depth==0 || depth==5 ? CUT_SAND : SANDSTONE);
        if (depth==0 && a<=1) set(124,side==0 ? SmugglingRegistry.BROKER.get().defaultBlockState() : TERRACOTTA);
        if (depth==5) {
            for (int y=124;y<=128;y++) set(y,WARM_WALL);
            if (a<=1) set(126,COPPER_CUT);
        }
        if (a==2 && depth<=2) {
            set(124,MOSS);
            set(125,FLOWERS[depth+(side>0 ? 2 : 0)]);
        }
        if (a==3 && (depth==0 || depth==4)) {
            for (int y=124;y<=128;y++) set(y,LOG);
        }
        if (a==3 && depth>0 && depth<4) {
            set(124,CUT_SAND);
            set(125,depth==2 ? Blocks.MELON.defaultBlockState() : Blocks.PUMPKIN.defaultBlockState());
        }
        int roof=128+depth/2;
        set(roof,(a&1)==1 ? Blocks.WHITE_WOOL.defaultBlockState() : Blocks.RED_WOOL.defaultBlockState());
        if (depth==0 && a==2) set(127,LAMP);
        if (depth==5) set(129,TERRACOTTA);
    }

    private void buildLandingDeck(int x, int z, double distPort) {
        for (int y = PLATEAU_Y; y <= PLATEAU_Y + 28; y++) set(y, AIR);
        if (distPort <= 16.5) {
            for (int y = SEA_Y - 4; y < PLATEAU_Y - 1; y++) {
                boolean support = distPort <= 12.0 || (distPort <= 16.0 && y >= PLATEAU_Y - 6);
                if (support && (col[y - MIN] == AIR || col[y - MIN] == WATER)) {
                    double ht = (y - (SEA_Y - 4)) / (double) Math.max(1, PLATEAU_Y - 1 - (SEA_Y - 4));
                    set(y, y < SEA_Y + 8 ? MUD_BRICK : stoneShade(x, y, z, ht, sunDirection(x, z - 96.0, distPort), y <= PLATEAU_Y - 6));
                }
            }
            // Smooth stepped corbel underside around the circular deck lip
            if (distPort > 12.0 && distPort <= 16.2) {
                int corbelY = distPort > 14.5 ? PLATEAU_Y - 3 : distPort > 13.2 ? PLATEAU_Y - 5 : PLATEAU_Y - 7;
                if (col[corbelY - MIN] == AIR) set(corbelY, SLAB_SAND_T);
            }
            boolean ring = Math.abs(distPort - 15.0) < 1.0 || Math.abs(distPort - 8.0) < 0.9;
            boolean cardinal = (Math.abs(x) <= 1 || Math.abs(z - 96) <= 1) && distPort < 14.5;
            set(PLATEAU_Y - 1, ring ? COPPER_CUT : cardinal ? QUARTZ : SANDSTONE);
            if (distPort >= 15.4 && !(Math.abs(x) <= 7 && z < 96)) {
                double ang = Math.atan2(z - 96, x);
                int notch = Math.floorMod((int) Math.round((ang + Math.PI) * 16.0 / (2.0 * Math.PI)), 2);
                if (notch == 0) {
                    set(PLATEAU_Y, CUT_SAND);
                    if (Math.abs(x) == 15 || Math.abs(z - 96) == 15) set(PLATEAU_Y + 1, LANTERN);
                    else set(PLATEAU_Y + 1, SLAB_QUARTZ_B);
                } else {
                    set(PLATEAU_Y, SLAB_SAND_B);
                }
            }
        }
    }

    private void buildTheedQuarter(int x, int z) {
        int lx = Math.floorMod(x, 24), lz = Math.floorMod(z, 24);
        int cellX = Math.floorDiv(x, 24), cellZ = Math.floorDiv(z, 24);
        int cellHash = hash(cellX, 17, cellZ);
        int floorY = PLATEAU_Y - 1;

        if (lx < 5 || lz < 5) {
            if (lx == 2 && (cellX & 1) == 0 && lz >= 5) {
                set(floorY - 1, PRISMARINE_FLOOR(x, z));
                set(floorY, WATER);
            } else {
                set(floorY, (lx == 0 || lz == 0) ? QUARTZ : SANDSTONE);
            }
            if (lx == 4 && lz == 4) {
                set(floorY + 1, PILLAR);
                set(floorY + 2, PILLAR);
                set(floorY + 3, LANTERN);
            }
            return;
        }

        // Courtyard cypress garden with smooth quartz fountain rim on 1 in 4 blocks
        if ((cellHash & 3) == 0) {
            set(floorY, GRASS);
            if (lx == 14 && lz == 14) {
                set(floorY, WATER);
                set(floorY - 1, SEA_LIGHT);
            } else if (Math.abs(lx - 14) <= 1 && Math.abs(lz - 14) <= 1) {
                set(floorY, QUARTZ);
                set(floorY + 1, SLAB_QUARTZ_B);
            } else if ((lx == 9 || lx == 19) && (lz == 9 || lz == 19)) {
                plantCypress(floorY + 1, 7 + (cellHash & 3));
            }
            return;
        }

        // Venetian sandstone townhouse with shaded masonry, overhanging slab eaves & smooth dome roof
        int bx = lx - 14, bz = lz - 14;
        int w = 7, h = 8 + (cellHash & 5);
        int edgeDist = Math.max(Math.abs(bx), Math.abs(bz));
        double sunDot = sunDirection(bx, bz, Math.max(1.0, Math.hypot(bx, bz)));

        if (edgeDist == w + 1) {
            // Ground plinth + overhanging cornice soffit slabs
            set(floorY, SANDSTONE);
            set(floorY + 1, SLAB_SAND_B);
            set(floorY + h, SLAB_SAND_T);
            return;
        }
        if (edgeDist > w) return;

        set(floorY, SANDSTONE);
        boolean wall = edgeDist == w;
        boolean corner = Math.abs(bx) == w && Math.abs(bz) == w;
        if (wall) {
            for (int y = floorY + 1; y <= floorY + h; y++) {
                double ht = (y - floorY) / (double) Math.max(1, h);
                boolean win = (y == floorY + 3 || y == floorY + 4 || y == floorY + 7)
                        && (Math.abs(bx) % 3 == 0 || Math.abs(bz) % 3 == 0) && !corner;
                if (y == floorY + h) {
                    set(y, CHISELED);
                } else if (corner) {
                    set(y, sunDot > 0.25 ? BONE : PILLAR);
                } else if (win) {
                    set(y, GLASS);
                } else if (y == floorY + 1) {
                    set(y, MUD_BRICK);
                } else {
                    set(y, stoneShade(x, y, z, ht, sunDot, y == floorY + h - 1));
                }
            }
        } else {
            set(floorY + h, SANDSTONE);
        }

        // Smooth slab-capped copper or Mediterranean terracotta dome crowning the townhouse
        double rd = Math.hypot(bx, bz);
        if (rd <= w - 0.15) {
            double exactDome = floorY + h + 5.5 * Math.sqrt(Math.max(0.0, 1.0 - (rd / w) * (rd / w)));
            int fullTop = (int) Math.floor(exactDome);
            boolean copperRoof = (cellHash & 8) == 0;
            for (int y = floorY + h + 1; y <= fullTop; y++) {
                if (y < fullTop) {
                    set(y, SANDSTONE);
                } else if (copperRoof) {
                    set(y, domeShade(x, y, z, (y - floorY - h) / 5.5, sunDot, false));
                } else {
                    set(y, terracottaShade(y - floorY - h, sunDot));
                }
            }
            double rem = exactDome - fullTop;
            if (rem >= 0.78) {
                set(fullTop + 1, copperRoof
                        ? domeShade(x, fullTop + 1, z, (fullTop + 1 - floorY - h) / 5.5, sunDot, false)
                        : terracottaShade(fullTop + 1 - floorY - h, sunDot));
            } else if (rem >= 0.25) {
                if (copperRoof) {
                    set(fullTop + 1, domeCapSlab((fullTop + 1 - floorY - h) / 5.5, sunDot, false));
                } else {
                    set(fullTop + 1, sunDot > 0.15 ? SLAB_RED_SAND_B : SLAB_BRICK_B);
                }
            }
        }
    }

    private static BlockState terracottaShade(int relY, double sunDot) {
        double tone = Mth.clamp(0.25 + 0.14 * relY + 0.26 * sunDot, 0.0, 1.0);
        if (tone < 0.28) return RED_TERRA;
        if (tone < 0.50) return BRICKS;
        if (tone < 0.72) return TERRACOTTA;
        if (tone < 0.88) return ORANGE_TERRA;
        return GRANITE;
    }

    private void decorateNature(int x, int z, int groundY) {
        if (groundY <= SEA_Y + 1) return;
        int h = hash(x, 31, z);

        int tx = Math.floorMod(x, 11), tz = Math.floorMod(z, 11);
        int cell = hash(Math.floorDiv(x, 11), 53, Math.floorDiv(z, 11));
        if ((cell & 7) < 3) {
            int cx = 3 + ((cell >> 4) & 3), cz = 3 + ((cell >> 7) & 3);
            int dx = tx - cx, dz = tz - cz;
            int ad = Math.abs(dx) + Math.abs(dz);
            if ((cell & 1) == 0) {
                int trunkH = 8 + ((cell >> 10) & 3);
                if (dx == 0 && dz == 0) {
                    plantCypress(groundY + 1, trunkH);
                } else if (ad == 1) {
                    for (int y = groundY + 3; y <= groundY + trunkH - 1; y++) set(y, CYPRESS);
                }
            } else {
                int trunkH = 5 + ((cell >> 10) & 2);
                if (dx == 0 && dz == 0) {
                    for (int y = groundY + 1; y <= groundY + trunkH; y++) set(y, LOG);
                    set(groundY + trunkH + 1, OAK_LEAF);
                    set(groundY + trunkH + 2, OAK_LEAF);
                } else if (Math.abs(dx) <= 2 && Math.abs(dz) <= 2 && ad <= 3) {
                    set(groundY + trunkH - 1, OAK_LEAF);
                    set(groundY + trunkH, OAK_LEAF);
                    if (ad <= 2) set(groundY + trunkH + 1, OAK_LEAF);
                }
            }
            return;
        }

        if ((h & 31) == 0 && col[groundY + 1 - MIN] == AIR) {
            set(groundY + 1, FLOWERS[(h >>> 5) % FLOWERS.length]);
        }
    }

    private void plantCypress(int baseY, int height) {
        for (int y = baseY; y < baseY + 3; y++) set(y, LOG);
        for (int y = baseY + 3; y <= baseY + height + 2; y++) set(y, CYPRESS);
    }

    private void set(int y, BlockState state) {
        int idx = y - MIN;
        if (idx >= 0 && idx < HEIGHT) col[idx] = state;
    }

    private static double smoothNoise(double x, double z) {
        int xi = Mth.floor(x), zi = Mth.floor(z);
        double fx = x - xi, fz = z - zi;
        double u = fx * fx * (3.0 - 2.0 * fx);
        double v = fz * fz * (3.0 - 2.0 * fz);
        double a = rand2(xi, zi), b = rand2(xi + 1, zi);
        double c = rand2(xi, zi + 1), d = rand2(xi + 1, zi + 1);
        return Mth.lerp(v, Mth.lerp(u, a, b), Mth.lerp(u, c, d));
    }

    private static double rand2(int x, int z) {
        int h = hash(x, 0, z);
        return ((h & 0xFFFF) / 32767.5) - 1.0;
    }

    private static int hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 2147483647;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }
}
