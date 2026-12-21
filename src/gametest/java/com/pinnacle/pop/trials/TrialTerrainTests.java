package com.pinnacle.pop.trials;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.space.Galaxy;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class TrialTerrainTests {
    /** Query the registered generator directly, without loading or modifying any trial chunks. */
    private static final class Site implements BlockGetter {
        private final TrialGenerator generator;
        private final Map<Long, BlockState[]> cache = new HashMap<>();

        Site(GameTestHelper h, ResourceLocation id) {
            var level = Galaxy.level(h.getLevel().getServer(), id);
            h.assertTrue(level != null && level.getChunkSource().getGenerator() instanceof TrialGenerator,
                    "Missing trial generator for " + id);
            generator = (TrialGenerator) level.getChunkSource().getGenerator();
        }

        @Override public int getMinBuildHeight() { return generator.getMinY(); }
        @Override public int getHeight() { return generator.getGenDepth(); }
        @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }

        @Override public BlockState getBlockState(BlockPos pos) {
            if (isOutsideBuildHeight(pos)) return Blocks.VOID_AIR.defaultBlockState();
            int x = pos.getX(), z = pos.getZ();
            return cache.computeIfAbsent(BlockPos.asLong(x, 0, z),
                    key -> generator.fill(new BlockState[getHeight()], x, z))[pos.getY() - getMinBuildHeight()];
        }

        boolean safe(BlockPos feet) {
            return getBlockState(feet).isAir() && getBlockState(feet.above()).isAir()
                    && getBlockState(feet.below()).isFaceSturdy(this, feet.below(), Direction.UP);
        }

        void landing(GameTestHelper h, BlockPos entry, BlockPos font) {
            h.assertTrue(safe(entry), "Blocked arrival or missing floor at " + entry);
            h.assertTrue(getBlockState(font).is(TrialBlocks.FONT.get()), "Missing trial font at " + font);
        }

        void aim(GameTestHelper h, BlockPos feet, BlockPos target) {
            h.assertTrue(safe(feet), "Unsafe aiming position " + feet);
            var viewer = new ArmorStand(h.getLevel(), feet.getX() + .5, feet.getY(), feet.getZ() + .5);
            for (double height : new double[]{1.62, 1.27}) {
                var eye = viewer.position().add(0, height, 0);
                var center = Vec3.atCenterOf(target);
                h.assertTrue(eye.distanceToSqr(center) <= 21 * 21, "Target out of Force range " + target);
                var hit = clip(new ClipContext(eye, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
                h.assertTrue(hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(target),
                        "Aim from " + eye + " to " + target + " blocked at " + hit.getBlockPos());
            }
        }
    }

    @GameTest(template = "arena", batch = "jedi_trials")
    public static void iceCrossing(GameTestHelper h) {
        var ice = new Site(h, TrialGenerator.ILUM);
        ice.landing(h, JediTrials.PORT, JediTrials.FONT);
        ice.aim(h, JediTrials.FONT.north(2), Ilum.FOCUS);
        ice.aim(h, Ilum.DAIS, Ilum.LEFT);
        ice.aim(h, Ilum.DAIS, Ilum.CENTER);
        ice.aim(h, Ilum.DAIS, Ilum.RIGHT);
        // The main path must work without falling into the basin or using a double jump.
        h.assertTrue(reachable(ice, 96).contains(Ilum.DAIS), "Broken upper crossing to the kyber dais");
        var basin = reachable(ice, 87);
        for (int x : new int[]{-7, 7})
            h.assertTrue(basin.contains(new BlockPos(x, 87, -24)), "No exit from the basin near x=" + x);
        h.succeed();
    }

    /** Every step is reversible. A one-block rise must clear headroom on both sides. */
    private static HashSet<BlockPos> reachable(Site site, int lowest) {
        var seen = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        seen.add(JediTrials.PORT);
        queue.add(JediTrials.PORT);
        while (!queue.isEmpty()) {
            var at = queue.removeFirst();
            for (var side : Direction.Plane.HORIZONTAL) {
                for (int dy = -1; dy <= 1; dy++) {
                    var to = at.relative(side).above(dy);
                    if (Math.abs(to.getX()) > 12 || to.getZ() < -39 || to.getZ() > 36
                            || to.getY() < lowest || to.getY() > 99 || seen.contains(to)) continue;
                    if (!site.safe(to)) continue;
                    if (dy != 0 && !site.getBlockState((dy > 0 ? at : to).above(2)).isAir()) continue;
                    queue.add(to);
                    seen.add(to);
                }
            }
        }
        return seen;
    }

    @GameTest(template = "arena", batch = "jedi_trials")
    public static void hallAndCouncil(GameTestHelper h) {
        var hall = new Site(h, TrialGenerator.ILUM);
        hall.landing(h, Sanctuary.ENTRY, Sanctuary.BENCH);
        hall.landing(h, Sanctuary.COUNCIL, Sanctuary.SEAL);
        h.assertTrue(hall.safe(Sanctuary.RING), "Blocked remote training ring");
        // Step past the workbench on its east side and continue through the gallery.
        for (int z = Sanctuary.ENTRY.getZ(); z >= Sanctuary.COUNCIL.getZ(); z--)
            h.assertTrue(hall.safe(new BlockPos(161, 96, z)), "Obstructed gallery at z=" + z);
        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
            if (x*x + z*z > 64) continue;
            for (int y = 0; y < 7; y++) {
                var p = Sanctuary.RING.offset(x, y, z);
                h.assertTrue(hall.getBlockState(p).isAir(), "Obstruction in remote flight volume " + p);
            }
        }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "jedi_trials")
    public static void stormLanding(GameTestHelper h) {
        var station = new Site(h, TrialGenerator.KAMINO);
        station.landing(h, JediTrials.PORT, JediTrials.FONT);
        for (int z = JediTrials.PORT.getZ(); z >= 0; z--)
            h.assertTrue(station.safe(new BlockPos(1, 96, z)), "Blocked path onto landing pad at z=" + z);
        // Both cardinal and diagonal droid deployment lanes must reach the centre.
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            int distance = x*z == 0 ? 17 : 12;
            for (int i = 0; i <= distance; i++) {
                var p = new BlockPos(i*x, 96, i*z);
                h.assertTrue(station.safe(p), "Blocked droid approach " + p);
            }
        }
        for (int y = 68; y <= 95; y++)
            h.assertTrue(station.getBlockState(new BlockPos(5, y, -32)).is(Blocks.LADDER),
                    "Missing sea rescue ladder at y=" + y);
        h.assertTrue(station.safe(new BlockPos(4, 96, -32)), "Rescue ladder blocked at deck level");
        h.succeed();
    }

    @GameTest(template = "arena", batch = "jedi_trials")
    public static void columnReuse(GameTestHelper h) {
        for (var world : new ResourceLocation[]{TrialGenerator.ILUM, TrialGenerator.KAMINO}) {
            var site = new Site(h, world);
            var buffer = new BlockState[site.getHeight()];
            // Cross chunk seams and each structure boundary with the same buffer used for the arrival.
            for (int x : new int[]{0, -17, -16, 15, 16, 30, 31, 118, 119, 120, 200, 201}) {
                for (int z : new int[]{32, -70, -61, -60, 0, 55, 56, 62, 63}) {
                    site.generator.fill(buffer, x, z);
                    var fresh = site.generator.fill(new BlockState[buffer.length], x, z);
                    h.assertTrue(Arrays.equals(buffer, fresh), "Column order changed " + world + " at " + x + "," + z);
                    h.assertTrue(buffer[0].is(Blocks.BEDROCK) && buffer[buffer.length-1].isAir(),
                            "Unsealed or clipped column in " + world + " at " + x + "," + z);
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "jedi_trials")
    public static void trialOrbits(GameTestHelper h) {
        var server = h.getLevel().getServer();
        TrialGenerator.ORBITS.forEach((surface, orbit) -> {
            var planet = Galaxy.destination(server, surface);
            var ground = Galaxy.level(server, surface);
            var space = Galaxy.level(server, orbit);
            h.assertTrue(planet != null && planet.equals(Galaxy.destination(server, orbit)), "Shared chart entry " + orbit);
            h.assertTrue(space != null && Galaxy.boundary(ground, ground.getMaxBuildHeight() + 32) == space
                    && Galaxy.boundary(space, 48) == ground, "Two-way flight " + surface);
            h.assertTrue(Galaxy.destination(server, orbit.withSuffix("_unknown")) == null, "Reject invalid route");
        });
        h.succeed();
    }

    @GameTest(template = "arena", batch = "jedi_trials")
    public static void journalCodec(GameTestHelper h) {
        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var quest = new TrialWire.View(JediTrials.Stage.FORGE, JediTrials.Action.FORGE, Gathering.Step.NONE, -1, 0,
                    6, 0, false, 0, 0, 0, 0, true, true);
            var siege = new TrialWire.View(JediTrials.Stage.DEFENCE, JediTrials.Action.NONE, Gathering.Step.NONE, -1, 0,
                    3, 2, true, 17, 62, 151, 5, false, false);
            quest.encode(bytes);
            siege.encode(bytes);
            h.assertTrue(quest.equals(TrialWire.View.decode(bytes)), "Forge journal changed on the wire");
            h.assertTrue(siege.equals(TrialWire.View.decode(bytes)), "Live score changed on the wire");
            h.assertTrue(!bytes.isReadable(), "Unread bytes after trial snapshots");
        } finally {
            bytes.release();
        }
        h.succeed();
    }
}
