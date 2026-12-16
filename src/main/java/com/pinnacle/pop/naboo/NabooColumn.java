package com.pinnacle.pop.naboo;

import com.pinnacle.pop.smuggling.Ports;
import com.pinnacle.pop.smuggling.SmugglingRegistry;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;

/**
 * Deterministic column builder for Planet Naboo. Generates the dramatic Theed cliff escarpment,
 * three plunging Solleu waterfalls, Theed Royal Palace (ribbed verdigris domes, needle spire,
 * cylindrical cliff turrets and skybridges), the ceremonial viaduct to the Royal Landing Plaza,
 * Venetian Theed town quarters, and rolling emerald plains & Lake Country beyond.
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

    private static final BlockState SANDSTONE = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
    private static final BlockState CUT_SAND = Blocks.CUT_SANDSTONE.defaultBlockState();
    private static final BlockState CHISELED = Blocks.CHISELED_SANDSTONE.defaultBlockState();
    private static final BlockState QUARTZ = Blocks.SMOOTH_QUARTZ.defaultBlockState();
    private static final BlockState PILLAR = Blocks.QUARTZ_PILLAR.defaultBlockState();
    private static final BlockState TERRACOTTA = Blocks.TERRACOTTA.defaultBlockState();
    private static final BlockState WARM_WALL = Blocks.WHITE_TERRACOTTA.defaultBlockState();
    private static final BlockState COPPER_OX = Blocks.OXIDIZED_COPPER.defaultBlockState();
    private static final BlockState COPPER_W = Blocks.WEATHERED_COPPER.defaultBlockState();
    private static final BlockState COPPER_CUT = Blocks.OXIDIZED_CUT_COPPER.defaultBlockState();
    private static final BlockState COPPER_RIB = Blocks.DARK_PRISMARINE.defaultBlockState();
    private static final BlockState GOLD_TRIM = Blocks.RAW_GOLD_BLOCK.defaultBlockState();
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
        // Rolling Naboo hills & Lake Country valleys
        double hills = 68.0
                + 16.0 * smoothNoise(x * 0.0085, z * 0.0085)
                + 7.5 * smoothNoise(x * 0.023 + 17.3, z * 0.023 - 9.1)
                + 2.5 * smoothNoise(x * 0.065 - 4.2, z * 0.065 + 11.7);
        // Carve gentle lakes & Solleu River winding south of the cliff
        double riverCenter = 28.0 * Math.sin(z * 0.015) - 18.0 * Math.cos(z * 0.009);
        double riverDist = Math.abs(x - riverCenter);
        if (z > cliff + 6.0) {
            double riverCarve = 16.0 * Math.exp(-(riverDist * riverDist) / (26.0 * 26.0));
            double lakeBasin = Math.max(0.0, smoothNoise(x * 0.0055 + 41.0, z * 0.0055 - 23.0) - 0.12) * 28.0;
            hills -= (riverCarve + lakeBasin);
        }
        int valleyY = Mth.clamp((int) Math.round(hills), 48, 106);

        // Sheer cliff transition from Theed plateau (y = 123) down to Solleu valley (y = 58)
        double plateauMask = Mth.clamp((215.0 - distPalace) / 55.0, 0.0, 1.0);
        if (plateauMask <= 0.0) return valleyY;

        double dz = z - cliff;
        double cliffBlend;
        if (dz <= -2.0) {
            cliffBlend = 1.0;
        } else if (dz >= 14.0) {
            cliffBlend = 0.0;
        } else {
            // Steep dramatic rocky drop with subtle craggy ledges
            double t = (dz + 2.0) / 16.0;
            double crag = 0.07 * Math.sin(x * 0.27 + z * 0.31);
            cliffBlend = Mth.clamp(1.0 - (t * t * (3.0 - 2.0 * t)) + crag, 0.0, 1.0);
        }

        // Carve deep plunge pool directly beneath cliff base
        if (dz > 2.0 && dz < 26.0 && Math.abs(x) < 76) {
            double pool = Math.exp(-((dz - 14.0) * (dz - 14.0)) / 90.0);
            valleyY = Math.min(valleyY, (int) Math.round(58.0 - 5.0 * pool));
        }

        double target = Mth.lerp(cliffBlend * plateauMask, valleyY, PLATEAU_Y - 1);
        // Gentle elevation rise on hills far behind Theed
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
        if ((gx == 4 && gz == 4)) return COPPER_CUT;
        return SANDSTONE;
    }

    private void paintWaterfall(int x, int z, int cx, int halfW, double cliff) {
        int dx = Math.abs(x - cx);
        if (dx > halfW + 2) return;
        double dz = z - cliff;

        // Plateau canal feeding the waterfall (z = -65 .. cliff + 2)
        if (z >= -65 && dz <= 2.5) {
            if (dx <= halfW) {
                for (int y = PLATEAU_Y - 3; y <= PLATEAU_Y + 2; y++) set(y, AIR);
                set(PLATEAU_Y - 4, PRISMARINE_FLOOR(x, z));
                set(PLATEAU_Y - 3, WATER);
                set(PLATEAU_Y - 2, WATER);
            } else if (dx == halfW + 1) {
                set(PLATEAU_Y - 1, CUT_SAND);
                set(PLATEAU_Y, SANDSTONE);
            }
            return;
        }

        // Plunging vertical curtain of water right off the sheer cliff face!
        if (dz > 2.0 && dz <= 6.5 && dx <= halfW) {
            int curtainBottom = SEA_Y;
            for (int y = curtainBottom; y <= PLATEAU_Y - 2; y++) {
                set(y, WATER);
            }
            for (int y = PLATEAU_Y - 1; y <= PLATEAU_Y + 4; y++) set(y, AIR);
        }

        // Glowing turquoise plunge pool at the base
        if (dz > 5.0 && dz <= 18.0 && dx <= halfW + 2) {
            for (int y = SEA_Y - 5; y <= SEA_Y; y++) set(y, WATER);
            set(SEA_Y - 6, (dx == 0 && Math.abs(dz - 10.0) < 2.0) ? SEA_LIGHT : PRISMARINE_FLOOR(x, z));
        }
    }

    private BlockState PRISMARINE_FLOOR(int x, int z) {
        return ((x + z) & 3) == 0 ? COPPER_RIB : Blocks.PRISMARINE.defaultBlockState();
    }

    private void buildPalaceComplex(int x, int z) {
        // 1. Grand Central Rotunda (0, -6) — iconic huge verdigris dome + colonnaded throne hall
        buildRotunda(x, z, 0, -6, 28.0, 124, 148, 28, 10, true);
        // 2. West Grand Hall (-34, 6) — sweeping lower oxidized-copper dome
        buildRotunda(x, z, -34, 6, 20.0, 124, 140, 18, 6, false);
        // 3. East Royal Rotunda (28, 8) — stately gallery dome
        buildRotunda(x, z, 28, 8, 16.0, 124, 144, 20, 7, false);

        // 4. Iconic Tall Slender Theed Needle Spire at (-22, 32) soaring to y = 198
        buildNeedleSpire(x, z, -22, 32, 82, 198);

        // 5. Cluster of 5 Cylindrical Cliffside Turrets perched on the sheer precipice
        buildCliffTurret(x, z, 18, 36, 76, 156, 6.2);
        buildCliffTurret(x, z, 30, 32, 74, 162, 5.8);
        buildCliffTurret(x, z, 38, 42, 70, 152, 5.2);
        buildCliffTurret(x, z, 22, 48, 68, 146, 4.8);
        buildCliffTurret(x, z, 10, 40, 82, 144, 4.5);

        // 6. Elevated Arched Stone Skybridges connecting the cliff turrets
        buildSkybridge(x, z, 18, 36, 30, 32, 136);
        buildSkybridge(x, z, 30, 32, 38, 42, 134);
        buildSkybridge(x, z, 18, 36, 22, 48, 130);
    }

    private void buildRotunda(int x, int z, int cx, int cz, double r, int floorY, int eavesY,
                              int domeH, int spireH, boolean grand) {
        double dx = x - cx, dz = z - cz;
        double d = Math.hypot(dx, dz);
        if (d > r + 2.5) return;

        // Deep cliff foundation anchor beneath rotunda
        for (int y = 78; y < floorY - 1; y++) {
            if (col[y - MIN] == AIR || col[y - MIN] == WATER) set(y, SANDSTONE);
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

        // Open ceremonial doorways on N/S/E/W axes for grand rotunda
        boolean doorway = grand && (Math.abs(dx) <= 4.5 || Math.abs(dz) <= 4.5);

        // Colonnade drum wall (floorY .. eavesY)
        if (d >= r - 2.2 && d <= r + 0.6) {
            for (int y = floorY; y <= eavesY; y++) {
                boolean cornice = y == eavesY || y == eavesY - 1 || y == floorY + 11;
                if (doorway && y < floorY + 10) {
                    set(y, AIR);
                    continue;
                }
                if (cornice) {
                    set(y, y == eavesY ? CHISELED : QUARTZ);
                } else if (onRib) {
                    set(y, PILLAR);
                } else if (y >= floorY + 3 && y <= floorY + 8 || (y >= floorY + 13 && y <= eavesY - 3)) {
                    // Arched recessed gallery windows with warm palace glow behind glass
                    if (d > r - 0.6) set(y, GLASS);
                    else if (y == floorY + 5 || y == floorY + 15) set(y, LAMP);
                    else set(y, AIR);
                } else {
                    set(y, (y & 1) == 0 ? SANDSTONE : CUT_SAND);
                }
            }
        } else if (d < r - 2.2) {
            // Clear sunlit interior rotunda hall
            for (int y = floorY; y <= eavesY + domeH; y++) set(y, AIR);
            // Central inlaid royal dais in grand rotunda
            if (grand && d <= 5.5) {
                set(floorY, d <= 3.2 ? QUARTZ : COPPER_CUT);
                if (d <= 1.2) set(floorY + 1, LAMP);
            }
        }

        // Ribbed Verdigris Copper Dome (eavesY .. eavesY + domeH)
        if (d <= r + 0.8) {
            double norm = Math.min(1.0, d / (r + 0.6));
            double domeProfile = Math.sqrt(Math.max(0.0, 1.0 - norm * norm));
            int outerTop = eavesY + (int) Math.round(domeH * domeProfile);
            int innerTop = eavesY + (int) Math.round((domeH - 2.2) * Math.sqrt(Math.max(0.0, 1.0 - Math.min(1.0, d / Math.max(1.0, r - 1.5)) * Math.min(1.0, d / Math.max(1.0, r - 1.5)))));
            for (int y = Math.max(eavesY, innerTop); y <= outerTop; y++) {
                if (y == outerTop && onRib) {
                    set(y, COPPER_RIB);
                } else if (y == eavesY) {
                    set(y, CHISELED);
                } else {
                    int patina = hash(x, y, z) & 7;
                    set(y, patina == 0 ? COPPER_W : patina == 1 ? COPPER_CUT : COPPER_OX);
                }
            }
        }

        // Cupola lantern & gilded finial spire at crown of dome
        int crownBase = eavesY + domeH;
        if (d <= 3.6) {
            for (int y = crownBase; y <= crownBase + 4; y++) {
                if (d >= 2.2) set(y, (y == crownBase + 2 && !onRib) ? LAMP : PILLAR);
                else if (y == crownBase + 4) set(y, COPPER_OX);
            }
        }
        if (d <= 2.2) {
            int tip = crownBase + 4 + (int) Math.round(spireH * Math.max(0.0, 1.0 - d / 2.2));
            for (int y = crownBase + 4; y <= tip; y++) {
                set(y, y >= tip - 2 ? GOLD_TRIM : COPPER_OX);
            }
        }
    }

    private void buildNeedleSpire(int x, int z, int cx, int cz, int baseY, int tipY) {
        double d = Math.hypot(x - cx, z - cz);
        if (d > 5.0) return;
        for (int y = baseY; y <= tipY; y++) {
            double u = (y - baseY) / (double) Math.max(1, tipY - baseY);
            double rad = 4.6 * (1.0 - 0.86 * Math.pow(u, 0.85));
            if (d <= rad) {
                boolean ring = y % 14 == 0;
                if (y >= tipY - 6) set(y, COPPER_OX);
                else if (ring) set(y, CHISELED);
                else set(y, (hash(x, y, z) & 3) == 0 ? CUT_SAND : SANDSTONE);
            }
        }
    }

    private void buildCliffTurret(int x, int z, int cx, int cz, int baseY, int topY, double r) {
        double dx = x - cx, dz = z - cz;
        double d = Math.hypot(dx, dz);
        if (d > r + 1.0) return;
        int eavesY = topY - 10;
        for (int y = baseY; y <= eavesY; y++) {
            if (d <= r) {
                boolean rim = y == eavesY || y == PLATEAU_Y;
                boolean win = y > PLATEAU_Y + 4 && y < eavesY - 2 && (y % 7 == 0 || y % 7 == 1)
                        && (Math.abs(dx) < 1.2 || Math.abs(dz) < 1.2) && d > r - 1.5;
                if (rim) set(y, CHISELED);
                else if (win) set(y, LAMP);
                else if (d > r - 1.6 || y < PLATEAU_Y) set(y, (y & 3) == 0 ? CUT_SAND : SANDSTONE);
                else set(y, AIR);
            }
        }
        // Verdigris conical/domed turret cupola + finial
        if (d <= r + 0.5) {
            double norm = Math.min(1.0, d / (r + 0.5));
            int domeTop = eavesY + (int) Math.round(10.0 * Math.sqrt(Math.max(0.0, 1.0 - norm * norm)));
            for (int y = eavesY + 1; y <= domeTop; y++) {
                set(y, (hash(x, y, z) & 5) == 0 ? COPPER_W : COPPER_OX);
            }
            if (d <= 1.0) {
                for (int y = domeTop + 1; y <= domeTop + 5; y++) set(y, y == domeTop + 5 ? GOLD_TRIM : COPPER_OX);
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

        int archDrop = (int) Math.round(4.0 * Math.sin(t * Math.PI));
        for (int y = deckY - 4 + archDrop; y <= deckY; y++) set(y, y == deckY ? QUARTZ : SANDSTONE);
        if (dist > 1.3) set(deckY + 1, CUT_SAND);
        else {
            set(deckY + 1, AIR);
            set(deckY + 2, AIR);
            set(deckY + 3, AIR);
        }
    }

    private void buildCeremonialBridge(int x, int z) {
        int ax = Math.abs(x);
        // Clear walkable air corridor above the bridge
        for (int y = PLATEAU_Y; y <= PLATEAU_Y + 8; y++) set(y, AIR);

        if (ax <= 7) {
            // Deck mosaic at y = 123 (walk surface y = 124)
            set(PLATEAU_Y - 1, ax == 0 ? COPPER_CUT : ax <= 2 ? QUARTZ : ax == 7 ? CHISELED : SANDSTONE);
            set(PLATEAU_Y - 2, SANDSTONE);
            // Graceful arched stone viaduct piers down to valley floor
            int span = Math.floorMod(z - 44, 16);
            double arch = Math.sin((span / 16.0) * Math.PI);
            int underClear = PLATEAU_Y - 3 - (int) Math.round(14.0 * arch);
            boolean pier = span <= 2 || span >= 14;
            if (pier || ax == 7) {
                for (int y = SEA_Y - 4; y <= PLATEAU_Y - 3; y++) {
                    if (pier || y >= underClear) set(y, (y & 3) == 0 ? CUT_SAND : SANDSTONE);
                }
            }
            // Low balustrades & glowing sandstone obelisk lamps along bridge edges
            if (ax == 7) {
                set(PLATEAU_Y, CUT_SAND);
                if (Math.floorMod(z, 12) == 0) {
                    set(PLATEAU_Y + 1, PILLAR);
                    set(PLATEAU_Y + 2, PILLAR);
                    set(PLATEAU_Y + 3, LAMP);
                    set(PLATEAU_Y + 4, COPPER_OX);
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
            // Circular stone-and-copper Royal Landing Pad supported by cliff piers
            for (int y = SEA_Y - 4; y < PLATEAU_Y - 1; y++) {
                boolean support = distPort <= 12.0 || (distPort <= 16.0 && y >= PLATEAU_Y - 6);
                if (support && (col[y - MIN] == AIR || col[y - MIN] == WATER)) {
                    set(y, (y & 3) == 0 ? CUT_SAND : SANDSTONE);
                }
            }
            boolean ring = Math.abs(distPort - 15.0) < 1.0 || Math.abs(distPort - 8.0) < 0.9;
            boolean cardinal = (Math.abs(x) <= 1 || Math.abs(z - 96) <= 1) && distPort < 14.5;
            set(PLATEAU_Y - 1, ring ? COPPER_CUT : cardinal ? QUARTZ : SANDSTONE);
            // Perimeter beacon lanterns (leaving north bridge entry clear!)
            if (distPort >= 15.4 && !(Math.abs(x) <= 7 && z < 96)) {
                double ang = Math.atan2(z - 96, x);
                int notch = Math.floorMod((int) Math.round((ang + Math.PI) * 16.0 / (2.0 * Math.PI)), 2);
                if (notch == 0) {
                    set(PLATEAU_Y, CUT_SAND);
                    if (Math.abs(x) == 15 || Math.abs(z - 96) == 15) set(PLATEAU_Y + 1, LANTERN);
                }
            }
        }
    }

    private void buildTheedQuarter(int x, int z) {
        // Paved Venetian street grid (24-block town lots with 6-block avenues)
        int lx = Math.floorMod(x, 24), lz = Math.floorMod(z, 24);
        int cellX = Math.floorDiv(x, 24), cellZ = Math.floorDiv(z, 24);
        int cellHash = hash(cellX, 17, cellZ);
        int floorY = PLATEAU_Y - 1;

        if (lx < 5 || lz < 5) {
            // Paved avenue with occasional canal ribbon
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

        // Courtyard cypress garden on 1 in 4 blocks
        if ((cellHash & 3) == 0) {
            set(floorY, GRASS);
            if (lx == 14 && lz == 14) {
                set(floorY, WATER);
                set(floorY - 1, SEA_LIGHT);
            } else if ((lx == 9 || lx == 19) && (lz == 9 || lz == 19)) {
                plantCypress(floorY + 1, 7 + (cellHash & 3));
            }
            return;
        }

        // Venetian sandstone townhouse with arched windows & verdigris copper dome roof
        int bx = lx - 14, bz = lz - 14;
        int w = 7, h = 8 + (cellHash & 5);
        boolean wall = Math.abs(bx) == w || Math.abs(bz) == w;
        boolean inside = Math.abs(bx) < w && Math.abs(bz) < w;
        if (Math.abs(bx) <= w && Math.abs(bz) <= w) {
            set(floorY, SANDSTONE);
            if (wall) {
                for (int y = floorY + 1; y <= floorY + h; y++) {
                    boolean win = (y == floorY + 3 || y == floorY + 4 || y == floorY + 7)
                            && (Math.abs(bx) % 3 == 0 || Math.abs(bz) % 3 == 0) && !(Math.abs(bx) == w && Math.abs(bz) == w);
                    set(y, y == floorY + h ? CHISELED : win ? GLASS : (cellHash & 4) == 0 ? WARM_WALL : SANDSTONE);
                }
            } else if (inside) {
                set(floorY + h, SANDSTONE);
            }
            // Domed copper or terracotta roof crowning the townhouse
            double rd = Math.hypot(bx, bz);
            if (rd <= w - 0.2) {
                int domeH = (int) Math.round(5.5 * Math.sqrt(Math.max(0.0, 1.0 - (rd / w) * (rd / w))));
                BlockState roof = (cellHash & 8) == 0 ? COPPER_OX : TERRACOTTA;
                for (int y = floorY + h + 1; y <= floorY + h + domeH; y++) {
                    set(y, y == floorY + h + domeH ? roof : SANDSTONE);
                }
            }
        }
    }

    private void decorateNature(int x, int z, int groundY) {
        if (groundY <= SEA_Y + 1) return;
        int h = hash(x, 31, z);

        // Tall slender Mediterranean Naboo cypress trees & lush oaks
        int tx = Math.floorMod(x, 11), tz = Math.floorMod(z, 11);
        int cell = hash(Math.floorDiv(x, 11), 53, Math.floorDiv(z, 11));
        if ((cell & 7) < 3) {
            int cx = 3 + ((cell >> 4) & 3), cz = 3 + ((cell >> 7) & 3);
            int dx = tx - cx, dz = tz - cz;
            int ad = Math.abs(dx) + Math.abs(dz);
            if ((cell & 1) == 0) {
                // Narrow tall Naboo cypress
                int trunkH = 8 + ((cell >> 10) & 3);
                if (dx == 0 && dz == 0) {
                    plantCypress(groundY + 1, trunkH);
                } else if (ad == 1) {
                    for (int y = groundY + 3; y <= groundY + trunkH - 1; y++) set(y, CYPRESS);
                }
            } else {
                // Rounded Naboo meadow oak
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

        // Wildflowers on open emerald meadows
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
