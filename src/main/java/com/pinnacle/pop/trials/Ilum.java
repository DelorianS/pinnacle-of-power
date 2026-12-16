package com.pinnacle.pop.trials;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.Arrays;

/** The Ice Choir. All geometry is column-local so adjacent chunks can generate in any order. */
public final class Ilum {
    private Ilum() {}

    public static final BlockPos FOCUS = new BlockPos(0, 100, 14);
    public static final BlockPos LEFT = new BlockPos(-9, 101, -41);
    public static final BlockPos CENTER = new BlockPos(0, 103, -47);
    public static final BlockPos RIGHT = new BlockPos(9, 101, -41);
    public static final BlockPos DAIS = new BlockPos(0, 99, -35);

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, PinnacleOfPower.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, PinnacleOfPower.MODID);
    private static final RegistryObject<Block> SCHIST = stone("blue_schist", 0);
    private static final RegistryObject<Block> TILE = stone("froststone", 0);
    private static final RegistryObject<Block> FLUTE = stone("fluted_froststone", 0);
    private static final RegistryObject<Block> SUN = stone("sun_tile", 5);
    private static final RegistryObject<Block> RIME = stone("rime", 0);
    private static final RegistryObject<Block> STAR = stone("star_ice", 12);
    private static final RegistryObject<Block> AZURE = stone("cyan_prism", 10);
    private static final RegistryObject<Block> VIOLET = stone("violet_prism", 10);
    private static final RegistryObject<Block> SOLAR = stone("gold_prism", 10);
    private static final RegistryObject<Block> AZURE_TIP = stone("cyan_tip", 14);
    private static final RegistryObject<Block> VIOLET_TIP = stone("violet_tip", 14);
    private static final RegistryObject<Block> SOLAR_TIP = stone("gold_tip", 14);
    private static final RegistryObject<Block> LUMEN = stone("lumen", 15);
    private static final RegistryObject<Block> TIP = stone("icicle", 4);

    private static RegistryObject<Block> stone(String name, int light) {
        String id = "ilum_" + name;
        var ref = BLOCKS.register(id, () -> {
            var properties = BlockBehaviour.Properties.of().mapColor(MapColor.ICE)
                    .strength(1.6f, 6).requiresCorrectToolForDrops().lightLevel(s -> light)
                    .sound(light > 0 ? SoundType.AMETHYST : SoundType.DEEPSLATE);
            if (name.endsWith("_tip")) return new PrismTip(properties.noOcclusion());
            return name.equals("icicle") ? new Icicle(properties.noOcclusion()) : new Block(properties);
        });
        ITEMS.register(id, () -> new BlockItem(ref.get(), new Item.Properties()));
        return ref;
    }

    private static class PrismTip extends Block {
        private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 4, 16),
                box(2, 4, 2, 14, 9, 14), box(4, 9, 4, 12, 13, 12), box(5, 13, 7, 11, 16, 9));
        PrismTip(Properties properties) { super(properties); }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }
    }

    private static class Icicle extends Block {
        private static final VoxelShape SHAPE = Shapes.or(box(2, 10, 2, 14, 16, 14), box(6, 0, 6, 10, 10, 10));
        Icicle(Properties properties) { super(properties); }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS)
                ITEMS.getEntries().forEach(item -> event.accept(item.get()));
        });
    }

    private static void band(BlockState[] c, int low, int high, Block block) {
        if (high >= low) Arrays.fill(c, low + 64, high + 65, block.defaultBlockState());
    }

    private static void put(BlockState[] c, int y, RegistryObject<Block> block) {
        c[y + 64] = block.get().defaultBlockState();
    }

    private static int grain(int x, int z) {
        int h = x * 73939133 ^ z * 19349663;
        h = (h ^ (h >>> 13)) * 0x85ebca6b;
        return (h ^ (h >>> 16)) & 0x7fffffff;
    }

    private static double noise(int x, int z, int scale) {
        int i = Math.floorDiv(x, scale), j = Math.floorDiv(z, scale);
        return Mth.lerp2(Math.floorMod(x, scale) / (double) scale, Math.floorMod(z, scale) / (double) scale,
                grain(i, j), grain(i + 1, j), grain(i, j + 1), grain(i + 1, j + 1)) / 1073741824.0 - 1;
    }

    public static void fill(BlockState[] c, int x, int z) {
        int ax = Math.abs(x), seed = grain(x, z);
        double crag = noise(x, z, 9) * 3 + noise(x, z, 3);
        double ridge = Math.abs(noise(x + 122, z, 48) + noise(x, z, 15) * .31);
        // A cirque of snowy ridges framing the southern mouth. Leave the eastern court open.
        int mountain = (int) (91 + Math.pow(Math.max(0, 1 - ridge), 3) * 61 + crag);
        int east = Math.max(0, Math.max(Math.abs(x - 160) - 40, Math.abs(z) - 62));
        int top = Math.min(90 + east, Math.max(90, mountain));
        if (ax < 56 && z > -96 && z < 64) {
            int margin = Math.max(0, Math.max(ax - 24, Math.max(-z - 63, z - 33)));
            top = Math.max(top, (int) (139 - margin * 2.3 + crag));
            if (z >= 33) top = Math.min(top, Math.max(95, 140 - (z - 33) * 5 + ax) + Math.max(0, ax - 9));
        }

        // Open the mountains out into a snowfield south of the threshold.
        if (z >= 44 && z <= 136 && ax <= 60) {
            int drift = Math.max(0, ax - 9) + Math.max(0, z - 67);
            top = Mth.clamp(top, 95 - drift, 95 + drift);
        }
        band(c, -64, -64, Blocks.BEDROCK);
        band(c, -63, -1, Blocks.DEEPSLATE);
        band(c, 0, top - 8, Blocks.STONE);
        band(c, top - 7, top - 3, SCHIST.get());
        band(c, top - 2, top - 1, Blocks.PACKED_ICE);
        band(c, top, top, Blocks.SNOW_BLOCK);
        if (ax > 30 || z < -69 || z > 55) return;

        // Overlapping chambers. The far vault is deep enough to see behind all three spires.
        double hall = Math.sqrt(x * x + (z - 20) * (z - 20));
        double nave = 19.8 - hall;
        double dz = Math.max(0, Math.max(z + 1, -z - 41));
        double choir = 19 + crag - Math.sqrt(x * x + dz * dz);
        double mouth = z >= 28 ? 9.5 - ax : -1;
        double wall = Math.max(mouth, Math.max(nave, choir));
        if (wall <= 0) {
            // Reface the first two layers of exposed rock as the glacier recedes.
            if (wall > -4.5 && top > 112) {
                int cut = 99 + (int) (crag * 2);
                band(c, 89, cut, SCHIST.get());
                band(c, cut + 1, 115, RIME.get());
                int ridgeTop = cut + 6 + (int) (9 * noise(x + 5, z, 7));
                band(c, cut + 2, Math.min(112, ridgeTop), SCHIST.get());
                if (seed % 8 == 0) put(c, cut + 1, STAR);
                if (seed % 12 == 0) band(c, cut + 2, 114, Blocks.PACKED_ICE);
            }
            return;
        }
        int floor = Math.max(86, Math.min(95, z + 95));
        int sill = Math.max(floor, (int) (94 - wall * 1.8 + crag));
        if (nave > 0 || mouth > 0) sill = 95;
        int roof = (int) Math.max(102 + Math.sqrt(wall) * 4 + crag, 108 + nave * .6);
        if (mouth > 0 && z >= 36) roof = (int) (103 + Math.sqrt(mouth) * 3);
        if (roof > top - 3 || z >= 44) roof = top + 1;

        band(c, sill - 7, sill - 3, SCHIST.get());
        band(c, sill - 2, sill, seed % 7 == 0 ? Blocks.PACKED_ICE : RIME.get());
        band(c, sill + 1, roof - 1, Blocks.AIR);
        if (sill < 95 && seed % 41 == 0) put(c, sill, STAR);
        if (wall < 2.4 && nave <= 0 && mouth <= 0) {
            // Weathered striations at the exposed edges of the glacial schist.
            int seam = 99 + (int) crag;
            band(c, sill, Math.min(roof, seam - 3), SCHIST.get());
            band(c, seam - 2, seam, RIME.get());
            if (seed % 9 == 0) put(c, seam, STAR);
        }
        if (roof <= top) {
            boolean shelf = noise(x - 8, z + 2, 5) > .16;
            band(c, roof, Math.min(roof + 3, top), shelf ? SCHIST.get() : RIME.get());
            if (seed % 17 == 0) put(c, roof, STAR);
            // Long tapered bunches with narrower, modelled tips.
            double runoff = noise(x, z, 5) + noise(x + 3, z, 2) * .44;
            int drop = runoff > .22 && seed % 4 != 0 ? (int) (runoff * 6) + seed % 3
                    : seed % 19 == 0 ? 1 : 0;
            int tip = Math.max(106, roof - drop);
            if (drop > 0 && tip < roof) {
                band(c, tip + 1, roof - 1, drop > 5 ? Blocks.PACKED_ICE : RIME.get());
                put(c, tip, TIP);
            }
        }

        if (nave > 0 || mouth > 0) sanctuary(c, ax, z, hall, roof);
        // Narrow skylights, staggered and glazed to keep the stone path clear in snow.
        if (z < -2 && Math.abs(z + 19) < 19) {
            int slit = Math.abs(x - (int) (1.8 * Math.sin(z * .37)));
            if (slit <= 1 && (z + 40) % 9 >= 4) {
                band(c, 114, top, Blocks.AIR);
                c[113 + 64] = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
                band(c, 106, 112, Blocks.AIR);
            }
        }
        if (z <= 5) crossing(c, x, z, seed, wall);
    }

    private static void sanctuary(BlockState[] c, int ax, int z, double hall, int roof) {
        // A compass of inlaid stone under a sun well. The darker apron frames both entrances.
        int az = Math.abs(z - 20);
        int ring = (int) (hall + .5);
        boolean ray = ax == 0 || az == 0 || ax == az;
        if (hall < 18 || ax < 6) {
            put(c, 95, switch (ring) {
                case 0, 6, 11, 17 -> ray ? LUMEN : SCHIST;
                case 5, 12 -> ray ? SUN : RIME;
                case 7 -> ray ? STAR : FLUTE;
                default -> ray && ring < 6 ? SUN : TILE;
            });
        }
        if (ax == 3 && hall > 10) put(c, 95, z % 7 == 0 ? LUMEN : SCHIST);
        if (ax == 4 && hall > 10) put(c, 95, z % 7 == 0 ? SUN : FLUTE);

        // Glazed oculus under the open sky. Even in a blizzard the walk stays sheltered.
        if (hall < 4.5) {
            band(c, 111, 165, Blocks.AIR);
            c[110 + 64] = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
            if (hall > 3.5) {
                put(c, 110, ray ? SUN : FLUTE);
                put(c, 109, ray ? LUMEN : SCHIST);
            }
        }
        if (ring >= 5 && ring <= 15) {
            int arch = 110 - (int) (Math.pow(Math.max(0, hall - 6) / 4, 2));
            if (ring == 5 || ring == 14 || (ray && ring > 5)) {
                band(c, arch + 1, roof, SCHIST.get());
                put(c, arch, ring == 14 ? FLUTE : TILE);
                if (ring == 5 && ray) put(c, arch - 1, LUMEN);
            }
        }

        // Buttresses rise from stepped plinths to the ribs of the vault.
        int dx = Math.max(ax, az) - 12;
        int dz = Math.min(ax, az) - 5;
        int pillar = dx * dx + dz * dz;
        if (pillar <= 6) {
            put(c, 95, SCHIST);
            put(c, 96, TILE);
            put(c, 105, TILE);
            band(c, 106, roof, SCHIST.get());
            if (pillar <= 4) {
                put(c, 97, SCHIST);
                put(c, 104, SCHIST);
                if (pillar == 4) {
                    put(c, 98, SUN);
                    put(c, 103, SUN);
                    band(c, 99, 102, (dx < 0 || dz < 0) ? LUMEN.get() : FLUTE.get());
                }
            }
            if (pillar <= 2) band(c, 97, 104, FLUTE.get());
        }

        // The first focus hangs freely above a shallow basin, clear of the crossing.
        int lens = ax * ax + (z - FOCUS.getZ()) * (z - FOCUS.getZ());
        if (lens <= 6) put(c, 95, lens == 0 ? LUMEN : lens <= 2 ? STAR : SUN);
        if (lens == 0) {
            put(c, FOCUS.getY(), LUMEN);
            put(c, 101, AZURE);
            put(c, 102, LUMEN);
            put(c, 99, TIP);
        }
        if (ax == 0 && z == 26) put(c, 96, TrialBlocks.FONT);

        if (z > 36 && z <= 40) {
            int arch = 110 - (ax * ax) / 8;
            if (ax >= 7) {
                band(c, 96, 110, FLUTE.get());
                if (ax == 7 && z == 39) band(c, 98, 103, LUMEN.get());
            }
            band(c, arch, Math.max(roof, 110), SCHIST.get());
            put(c, arch, z == 39 ? STAR : TILE);
        }
    }

    private static void crossing(BlockState[] c, int x, int z, int seed, double wall) {
        int ax = Math.abs(x);
        // Glacial lances up the sides of the fissure. Keep the central sight cone clear.
        if (wall < 5 && ax >= 12 && z < -3) {
            int crown = (int) (98 + 7 * noise(x, z, 5) + 2 * noise(x, z, 2));
            int foot = Math.min(94, crown - 1);
            band(c, 86, foot - 1, SCHIST.get());
            band(c, foot, crown - 1, noise(x, z - 6, 4) > .1 ? SCHIST.get() : RIME.get());
            put(c, crown, seed % 4 == 0 ? STAR : RIME);
            if (seed % 11 == 0) put(c, crown + 1, LUMEN);
        }

        // A pair of ramps back up from the basin. The lights lead toward the nave.
        if (z <= 1 && z >= -12 && ax >= 6 && ax <= 10) {
            int step = Math.max(86, Math.min(95, z + 95));
            put(c, step, ax == 8 && z % 4 == 0 ? STAR : TILE);
        }

        // The trail winds across linked outcrops. Changes of elevation never exceed one block.
        if (z >= -35) {
            double phase = Mth.clamp(-z / 35.0, 0.0, 1.0);
            double center = -4.8 * Math.sin(phase * Math.PI * 2);
            double width = 2.65 + .65 * Math.cos((z + 1) * .78);
            double edge = Math.abs(x - center);
            int ledge = 95 + (z <= -6 ? 1 : 0) + (z <= -15 ? 1 : 0) + (z <= -24 ? 1 : 0);
            if (edge < width + .65) {
                int base = Math.max(86, Math.min(95, z + 95));
                if (edge < width - 1 || z >= -5)
                    band(c, base, ledge - 2, SCHIST.get());
                band(c, ledge - 1, ledge, RIME.get());
                if (edge < 1.5) put(c, ledge, TILE);
                if (edge <= .5 && z % 4 == 0) put(c, ledge, SUN);
                if (edge >= width - .35 && z % 4 == 0) put(c, ledge, LUMEN);
            }
        }

        int distance = x * x + (z - DAIS.getZ()) * (z - DAIS.getZ());
        if (distance <= 23) {
            band(c, 86, 95, SCHIST.get());
            put(c, 96, FLUTE);
            put(c, 97, SCHIST);
            put(c, 98, distance == 0 ? SUN : distance < 8 ? TILE : distance <= 12 ? STAR
                    : distance <= 17 ? RIME : SCHIST);
        }
        spire(c, x, z, LEFT, AZURE, AZURE_TIP);
        spire(c, x, z, CENTER, VIOLET, VIOLET_TIP);
        spire(c, x, z, RIGHT, SOLAR, SOLAR_TIP);
    }

    private static void spire(BlockState[] c, int x, int z, BlockPos target,
                              RegistryObject<Block> prism, RegistryObject<Block> apex) {
        int dx = x - target.getX(), dz = z - target.getZ();
        if (Math.abs(dx) > 4 || Math.abs(dz) > 3) return;
        // Follow the rock seams. Heights are relative to the three fixed trial sightlines.
        boolean fan = target.equals(LEFT), vein = target.equals(RIGHT);
        double across = fan ? dx + .65 * dz : vein ? dz - .45 * dx : dx - .32 * dz;
        double along = vein ? dx : dz;
        double slope = Math.hypot(across * (fan ? 1.2 : 1.5), along * .93);
        if (slope > 4.3 + noise(x, z, 3)) return;
        int y = target.getY();
        int shoulder = Math.min(y - 2, (int) (99.5 - slope * 1.45 + noise(x, z, 2) * 1.7));
        band(c, 86, shoulder - 1, SCHIST.get());
        put(c, shoulder, grain(x, z) % 3 == 0 ? STAR : RIME);

        int high;
        if (dx == 0 && dz == 0) high = y;
        else if (fan && dx == -1 && dz == 0) high = y - 2;
        else if (fan && dx == 1 && dz == -1) high = y - 1;
        else if (fan && dx == 2 && dz == -2) high = y - 4;
        else if (vein && dx == -2 && dz == -1) high = y - 3;
        else if (vein && dx == 1 && dz == 0) high = y - 1;
        else if (vein && dx == 3 && dz == 1) high = y - 5;
        else if (!fan && !vein && dx == -1 && dz == -1) high = y - 3;
        else if (!fan && !vein && dx == 1 && dz == 1) high = y - 5;
        else return;
        band(c, Math.min(shoulder, high - 1), high - 1, prism.get());
        put(c, high, apex);
    }
}
