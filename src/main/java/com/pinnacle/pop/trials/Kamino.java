package com.pinnacle.pop.trials;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.Arrays;

/** Pelagic station. The arena and its four radial concourses share one continuous walking plane at Y96. */
public final class Kamino {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, PinnacleOfPower.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, PinnacleOfPower.MODID);

    private static RegistryObject<Block> material(String name, MapColor color, int light) {
        String key = "kamino_" + name;
        var block = BLOCKS.register(key, () -> new Block(BlockBehaviour.Properties.of().mapColor(color)
                .strength(3, 12).sound(SoundType.METAL).lightLevel(state -> light)));
        ITEMS.register(key, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static final RegistryObject<Block> SHELL = material("shell", MapColor.QUARTZ, 0);
    private static final RegistryObject<Block> PLATING = material("plating", MapColor.COLOR_LIGHT_GRAY, 0);
    private static final RegistryObject<Block> GRATE = material("grate", MapColor.METAL, 0);
    private static final RegistryObject<Block> RIB = material("rib", MapColor.COLOR_GRAY, 0);
    private static final RegistryObject<Block> RUNWAY = material("runway", MapColor.ICE, 15);
    private static final RegistryObject<Block> BEACON = material("beacon", MapColor.COLOR_ORANGE, 14);
    private static final RegistryObject<Block> CONSOLE = material("console", MapColor.COLOR_CYAN, 8);
    private static final RegistryObject<Block> STRIPE = material("stripe", MapColor.COLOR_ORANGE, 0);

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS)
                ITEMS.getEntries().forEach(item -> event.accept(item.get()));
        });
    }

    public static void fill(BlockState[] column, int x, int z) {
        Station.generate(column, x, z);
    }

    /** Resolve block states after registration and reuse the same palette across worker threads. */
    private static final class Station {
        static final BlockState PEARL = SHELL.get().defaultBlockState();
        static final BlockState DECK = PLATING.get().defaultBlockState();
        static final BlockState DARK = RIB.get().defaultBlockState();
        static final BlockState DRAIN = GRATE.get().defaultBlockState();
        static final BlockState LIGHT = RUNWAY.get().defaultBlockState();
        static final BlockState AMBER = BEACON.get().defaultBlockState();
        static final BlockState TRIM = STRIPE.get().defaultBlockState();
        static final BlockState SCREEN = CONSOLE.get().defaultBlockState();
        static final BlockState GLASS = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
        static final BlockState RAIL = Blocks.SMOOTH_STONE_SLAB.defaultBlockState();
        static final BlockState CAP = Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
        static final BlockState SOFFIT = CAP.setValue(SlabBlock.TYPE, SlabType.TOP);
        static final BlockState SAND = Blocks.GRAVEL.defaultBlockState();
        static final BlockState WATER = Blocks.WATER.defaultBlockState();
        static final BlockState ROCK = Blocks.DEEPSLATE.defaultBlockState();
        static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
        static final BlockState POLE = Blocks.END_ROD.defaultBlockState();
        static final int SEA = 68;

        private static void set(BlockState[] c, int y, BlockState state) {
            c[y + 64] = state;
        }

        /** Inclusive bounds in world coordinates. */
        private static void span(BlockState[] c, int lo, int hi, BlockState state) {
            Arrays.fill(c, lo + 64, hi + 65, state);
        }

        static void generate(BlockState[] c, int x, int z) {
            int floor = 36 + (int)(6 * Math.sin(.037*x + .021*z) + 4 * Math.cos(.09*z - .044*x));
            set(c, -64, BEDROCK);
            span(c, -63, floor-2, ROCK);
            span(c, floor-1, floor, SAND);
            span(c, floor+1, SEA, WATER);

            int a = Math.abs(x), b = Math.abs(z);
            if (a > 118 || b > 118) return;
            if (a <= 22 && b <= 22 && x*x + z*z <= 22.5*22.5) {
                arena(c, x, z);
                return;
            }
            if (a <= 4 && z >= -60 && z <= 44) bridge(c, a, z, x == 4 && z == -32);
            if (b <= 4 && x >= -54 && x <= 58) bridge(c, b, x, z == 4 && a == 32);
            if (x == 5 && z == -32)
                span(c, SEA, 95, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
            if (z == 5 && a == 32)
                span(c, SEA, 95, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
            // Orient each entrance towards the central landing circle. Local +Z points to the arena.
            if (b <= 18 && x < -30) atrium(c, z, x+54, 15, Room.TIDE);
            if (b <= 18 && x > 30) atrium(c, -z, 58-x, 16, Room.LAB);
            if (a <= 19 && z < -32) atrium(c, x, z+60, 17, Room.COMMAND);
            if (a <= 18 && z > 25) atrium(c, -x, 44-z, 15, Room.LOBBY);
            if (a <= 5 && z >= 25 && z <= 29) {
                set(c, 102, a == 5 ? DARK : a == 4 ? LIGHT : PEARL);
                set(c, 103, CAP);
                if (a == 5 && z == 26) {
                    span(c, 92, 101, DARK);
                    set(c, 95, TRIM);
                    span(c, 97, 99, LIGHT);
                }
                if (x == 0 && z == 26) set(c, 96, TrialBlocks.FONT.get().defaultBlockState());
            }

            // The four unconnected satellite farms make asymmetric silhouettes outside each window.
            if (a >= 17 && b >= 19) {
                tower(c, x-33, z+38, 11, 109);
                tower(c, x+32, z+32, 9, 88);
                tower(c, x-39, z-34, 13, 92);
                tower(c, x+36, z-42, 10, 104);
            }
            if (a > 65 || b > 65) {
                tower(c, a-79, b-46, 11, x < 0 ? 112 : 93);
                tower(c, a-35, b-84, 15, x*z < 0 ? 116 : 89);
                tower(c, a-68, b-78, 9, x > 0 ? 103 : 94);
                tower(c, a-94, b-10, 14, z < 0 ? 96 : 108);
            }
        }

        /** Flared foot and dark expansion joint at the waterline. */
        private static void pile(BlockState[] c, double r, int top) {
            if (r <= 5) {
                span(c, 24, SEA-2, DARK);
                span(c, SEA-1, top, DECK);
                span(c, SEA+1, SEA+2, TRIM);
                set(c, SEA+3, DARK);
                set(c, top-3, DARK);
            } else if (r <= 7) {
                span(c, 24, SEA-2, DARK);
                span(c, top-2, top, DARK);
                set(c, top-1, DECK);
            }
        }

        private static void arena(BlockState[] c, int x, int z) {
            int a = Math.abs(x), b = Math.abs(z);
            int minor = Math.min(a, b), major = Math.max(a, b);
            double r = Math.sqrt(x*x + z*z);
            pile(c, r, 86);
            span(c, 85 + (int)(r*.36), 94, DARK);
            if (r > 20.5) set(c, 94, PEARL);
            if (r > 21.5) set(c, 93, minor % 4 == 2 ? LIGHT : DECK);

            // Run-in stripes, paired approach lights, water channels and a divided touchdown roundel.
            BlockState floor = DECK;
            if (r >= 20.2) floor = PEARL;
            if (r >= 18.9 && r < 20.2) floor = minor % 5 == 1 ? LIGHT : DRAIN;
            if (r >= 17.1 && r < 18.2 && minor >= 3) floor = PEARL;
            if (r >= 13.6 && r < 14.6 && minor >= 5) floor = TRIM;
            if (r >= 7.5 && r < 8.7) floor = minor == 0 ? AMBER : PEARL;
            if (r >= 5.6 && r < 6.8) floor = DRAIN;
            if (minor == 2 && r > 9 && r < 21.5) floor = major % 6 == 3 ? LIGHT : PEARL;
            if (minor == 0 && major > 9 && major % 4 < 2) floor = TRIM;
            if (r < 5 && (a == 0 || b == 0 || a == b)) floor = r < 2 ? LIGHT : TRIM;
            if (r > 21.3) floor = minor <= 3 ? DECK : DARK;
            set(c, 95, floor);
            if (r > 21.3 && minor >= 4) {
                set(c, 96, minor == 4 || a == b ? AMBER : GLASS);
            }
            // Rotate the same asymmetric barricade around the pad. Leave all eight attack paths open.
            int u = x, v = z;
            if (x < 0 && z >= 0) { u = z; v = -x; }
            if (x < 0 && z < 0) { u = -x; v = -z; }
            if (x >= 0 && z < 0) { u = -z; v = x; }
            if ((u >= 9 && u <= 12 && v == 5) || (u == 10 && v >= 4 && v <= 6)) {
                set(c, 96, u == 12 ? TRIM : DARK);
                if (u == 10 || u == 11) set(c, 97, v == 5 ? SCREEN : DECK);
                else set(c, 97, RAIL);
            }
            // Pairs of offset fin lights with a narrow cantilever over the rim.
            if ((minor == 8 || minor == 9) && major >= 18) {
                span(c, 96, 99, major == 18 && minor == 8 ? LIGHT : DARK);
                set(c, 100, PEARL);
                set(c, 101, minor == 8 ? RAIL : AMBER);
            }
        }

        private static void bridge(BlockState[] c, int edge, int axis, boolean ladder) {
            int rhythm = Math.floorMod(axis, 8);
            span(c, 93, 94, DARK);
            set(c, 95, switch (edge) {
                case 4 -> DARK;
                case 3 -> rhythm == 2 ? LIGHT : DRAIN;
                case 2 -> PEARL;
                default -> edge == 0 && rhythm % 4 == 1 ? TRIM : DECK;
            });
            if (edge == 4) {
                set(c, 96, rhythm == 2 ? AMBER : rhythm % 4 == 2 ? DECK : GLASS);
                set(c, 92, rhythm == 2 ? LIGHT : PEARL);
            }
            // Rescue ladders along the outer wall. Climb out away from the glass railing.
            if (ladder) {
                span(c, SEA, 94, DARK);
                set(c, 96, Blocks.AIR.defaultBlockState());
            }
        }

        enum Room { COMMAND, LAB, TIDE, LOBBY }

        private static void atrium(BlockState[] c, int x, int z, int size, Room room) {
            int a = Math.abs(x), b = Math.abs(z);
            double r = Math.sqrt(x*x + z*z);
            if (r > size + 1.4) return;
            double edge = size - r;
            boolean arch = z > 0 && a <= (room == Room.LOBBY ? 5 : 3);
            boolean spoke = x == 0 || z == 0 || a == b;
            boolean pier = Math.min(a, b) <= 1 || Math.abs(a-b) <= 1;
            boolean fin = pier && !arch;
            pile(c, r, 87);
            span(c, 84 + (int)(r*.48), 94, DARK);
            if (edge < 1) set(c, 93, PEARL);
            if (edge < 0) {
                set(c, 94, fin ? DRAIN : PEARL);
                set(c, 95, arch ? DECK : spoke ? AMBER : DARK);
            } else {
                BlockState floor = PEARL;
                if (edge < 1.6 || r < 3.4) floor = DECK;
                if (edge >= 2 && edge < 3) floor = spoke ? LIGHT : DARK;
                if (edge >= 4 && edge < 5) floor = TRIM;
                if (r >= 5.4 && r < 6.5) floor = spoke ? AMBER : DECK;
                if (arch && edge < 5.5) floor = a == 3 ? LIGHT : DECK;
                set(c, 95, floor);
            }
            // Exterior hull. Deep window reveals and solid buttresses continue into the domed shell.
            if (edge < .9) {
                if (!arch && edge > -.45) {
                    set(c, 96, DARK);
                    span(c, 97, 100, pier ? (spoke ? LIGHT : DECK) : GLASS);
                    set(c, 101, DARK);
                    set(c, 102, PEARL);
                } else if (arch && edge > -.45) {
                    set(c, 101, LIGHT);
                    set(c, 102, DECK);
                }
                if (fin && edge <= -.45) {
                    span(c, 96, 102, spoke ? PEARL : DARK);
                    set(c, 98, spoke ? TRIM : DARK);
                    set(c, 99, spoke ? AMBER : DARK);
                }
                set(c, 103, DARK);
                set(c, 104, PEARL);
                set(c, 105, CAP);
            } else {
                double curve = Math.sqrt(1 - r*r/(size*size)) * 6;
                int roof = 103 + (int)curve;
                set(c, roof-1, fin && !spoke ? SOFFIT : edge < 2.5 || spoke ? DECK : PEARL);
                set(c, roof, fin ? DECK : PEARL);
                if (curve % 1 > .5) set(c, roof+1, CAP);
                if ((edge > 2 && edge < 3.3) || (r > 4.2 && r < 5.6))
                    set(c, roof-2, pier ? LIGHT : SOFFIT);
                if (r < 3.6) {
                    span(c, roof-1, roof+1, r < 2.5 ? GLASS : DARK);
                    if (spoke) set(c, roof-2, LIGHT);
                }
                // Inside the vestibule, paired column lights frame the view of the carrier deck.
                if (a == 6 && z == 9) {
                    span(c, 96, roof-2, DARK);
                    span(c, 98, 101, LIGHT);
                    set(c, 97, TRIM);
                }
                // Recessed curved benches, instruments and warm backlit sections beneath the windows.
                if (edge > 1.1 && edge < 2.5 && !arch) {
                    if (pier) {
                        set(c, 96, DECK);
                        set(c, 97, spoke ? SCREEN : RAIL);
                    } else set(c, 96, RAIL);
                }
                if (z < -2 && z >= -5 && a >= 5 && a <= 7) {
                    set(c, 96, z == -4 ? PEARL : RAIL);
                    if (z == -4) set(c, 97, a == 6 ? SCREEN : RAIL);
                }
                switch (room) {
                    case COMMAND -> {
                        if (r < 3.6) {
                            set(c, 96, r > 2.5 ? DARK : LIGHT);
                            set(c, 97, r > 2.5 ? (spoke ? SCREEN : RAIL) : GLASS);
                        }
                        if (r < 2.5) {
                            span(c, 98, 100, GLASS);
                            if (r < 1.6) span(c, 98, 100, r < 1 ? LIGHT : Blocks.CYAN_STAINED_GLASS.defaultBlockState());
                        }
                        if (r < 1.6) set(c, 101, GLASS);
                        if (r < 2.5) mast(c, 110, 126, r);
                    }
                    case LAB -> {
                        if (a >= 5 && a <= 7 && z >= 2 && z <= 4) {
                            set(c, 96, DECK);
                            set(c, 97, x < 0 ? LIGHT : AMBER);
                            span(c, 98, 100, GLASS);
                            if (a == 6 && z == 3) span(c, 98, 100, x < 0 ? POLE : Blocks.AMETHYST_BLOCK.defaultBlockState());
                            set(c, 101, DARK);
                            set(c, 102, RAIL);
                        }
                        if (r <= 2.5) {
                            set(c, 96, DARK);
                            set(c, 97, spoke ? SCREEN : CAP);
                        }
                    }
                    case TIDE -> {
                        if (r < 4.5) {
                            set(c, 95, r < 3.3 ? GLASS : DARK);
                            if (r < 3.3) {
                                set(c, 94, WATER);
                                set(c, 93, spoke ? LIGHT : TRIM);
                            }
                        }
                        if (a == 5 && b == 1) {
                            span(c, 96, 98, DARK);
                            set(c, 98, SCREEN);
                            set(c, 99, CAP);
                        }
                    }
                    case LOBBY -> {
                        if (z == 0 && a < 4) {
                            set(c, 96, DARK);
                            set(c, 97, a == 2 ? SCREEN : CAP);
                        }
                        if (a == 5 && z >= 3 && z <= 6) {
                            set(c, 96, RAIL);
                            set(c, 95, LIGHT);
                        }
                    }
                }
            }
        }

        private static void mast(BlockState[] c, int bottom, int top, double r) {
            span(c, bottom, bottom + 1, DARK);
            if (r < 1.6) {
                span(c, bottom+2, top-4, DECK);
                set(c, bottom+3, LIGHT);
                set(c, top-5, TRIM);
                set(c, top-3, CAP);
            }
            if (r < 1) {
                span(c, top-3, top, DARK);
                set(c, top+1, AMBER);
                span(c, top+2, top+4, POLE);
            }
        }

        /** Outlying service towers have a slim lower neck, observation band and parabolic rain cap. */
        private static void tower(BlockState[] c, int x, int z, int radius, int deck) {
            if (Math.abs(x) > radius || Math.abs(z) > radius) return;
            double r = Math.sqrt(x*x + z*z);
            if (r > radius + .4) return;
            boolean rib = x == 0 || z == 0 || Math.abs(x) == Math.abs(z);
            pile(c, r, deck-7);
            if (r <= 5 && rib) {
                span(c, SEA+5, deck-9, DARK);
                set(c, deck-10, LIGHT);
            }
            int soffit = deck-7 + (int)(6*r/radius);
            span(c, soffit, deck, DARK);
            set(c, soffit, rib ? AMBER : DECK);
            set(c, deck-1, PEARL);
            if (r > radius - 1.1) {
                set(c, deck, rib ? LIGHT : DARK);
                if (!rib) set(c, deck+1, CAP);
                else span(c, deck+1, deck+5, DECK);
            } else {
                span(c, deck+1, deck+3, DARK);
                if (r > radius-2.8) {
                    span(c, deck+1, deck+3, rib ? PEARL : GLASS);
                    set(c, deck+4, rib ? LIGHT : DARK);
                } else if (r > radius-4.2) {
                    span(c, deck+1, deck+2, ((x+z)&3) == 0 ? LIGHT : DARK);
                }
            }
            set(c, deck+5, PEARL);
            int roof = deck+5 + (int)(4.5*(1-r*r/(radius*radius)));
            span(c, deck+5, roof, rib ? DECK : PEARL);
            set(c, roof+1, CAP);
            if (r < 2.5) mast(c, deck+10, deck + 17 + radius%5, r);
        }
    }

    private Kamino() {}
}
