package com.pinnacle.pop.util;

import com.pinnacle.pop.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.function.BiConsumer;

/**
 * Terrain destruction for the Cosmic and God tier spells. Blocks are vaporized (no drops), unbreakable blocks and
 * anything with a block entity (chests, furnaces, spawners...) are spared, and spawn protection and apartment buildings are respected.
 * Mass removal skips neighbour updates so a crater doesn't trigger a cascade of physics updates.
 */
public final class Terrain {
    /** Send to clients, skip neighbour/shape updates: fast for big craters. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    public static boolean enabled() { return Config.CATACLYSM_TERRAIN.get(); }

    public static boolean breakable(ServerLevel l, ServerPlayer owner, BlockPos pos, BlockState s) {
        if (s.isAir() || !l.isInWorldBounds(pos)) return false;
        if (s.hasBlockEntity() || s.getDestroySpeed(l, pos) < 0) return false;
        if (com.pinnacle.pop.city.Homes.shielded(l, pos)) return false;
        return owner == null || l.mayInteract(owner, pos);
    }

    /**
     * Removes breakable blocks inside an ellipsoid (horizontal radius {@code r}, vertical radius {@code ry}),
     * at most {@code budget} of them. {@code removed} sees each block before it disappears.
     * @return number of blocks removed
     */
    public static int carve(ServerLevel l, ServerPlayer owner, Vec3 c, double r, double ry, int budget,
                            BiConsumer<BlockPos, BlockState> removed) {
        if (!enabled() || budget <= 0) return 0;
        int n = 0;
        int ir = (int) Math.ceil(r), iy = (int) Math.ceil(ry);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        // Bottom-up so the last blocks removed (when out of budget) are the deepest ones, not floating caps.
        for (int dy = -iy; dy <= iy; dy++) {
            for (int dx = -ir; dx <= ir; dx++) {
                for (int dz = -ir; dz <= ir; dz++) {
                    double nx = dx / r, ny = dy / ry, nz = dz / r;
                    if (nx * nx + ny * ny + nz * nz > 1) continue;
                    m.set(Math.floor(c.x) + dx, Math.floor(c.y) + dy, Math.floor(c.z) + dz);
                    BlockState s = l.getBlockState(m);
                    if (!breakable(l, owner, m, s)) continue;
                    if (removed != null) removed.accept(m.immutable(), s);
                    l.setBlock(m, Blocks.AIR.defaultBlockState(), QUIET);
                    if (++n >= budget) return n;
                }
            }
        }
        return n;
    }

    /** Removes a single block (no drops). */
    public static boolean vaporize(ServerLevel l, ServerPlayer owner, BlockPos pos) {
        if (!enabled()) return false;
        BlockState s = l.getBlockState(pos);
        if (!breakable(l, owner, pos, s)) return false;
        l.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
        return true;
    }

    /**
     * Fuses exposed ground in a ring between {@code inner} and {@code outer} into magma, basalt, blackstone and
     * obsidian, so craters read as melted rather than dug.
     */
    public static void scorch(ServerLevel l, ServerPlayer owner, Vec3 c, double inner, double outer, double depth, float chance) {
        if (!enabled()) return;
        RandomSource rand = l.random;
        int io = (int) Math.ceil(outer), id = (int) Math.ceil(depth);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -io; dx <= io; dx++) {
            for (int dz = -io; dz <= io; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d < inner || d > outer) continue;
                for (int dy = id; dy >= -id; dy--) {
                    m.set(Math.floor(c.x) + dx, Math.floor(c.y) + dy, Math.floor(c.z) + dz);
                    BlockState s = l.getBlockState(m);
                    if (s.isAir() || !s.isCollisionShapeFullBlock(l, m)) continue;
                    if (!l.getBlockState(m.above()).isAir()) continue; // only the exposed surface
                    if (rand.nextFloat() < chance && breakable(l, owner, m, s)) {
                        l.setBlock(m, molten(rand, (d - inner) / Math.max(0.01, outer - inner)), Block.UPDATE_ALL);
                    }
                    break;
                }
            }
        }
    }

    /** Hotter (magma, obsidian) near the centre, cooled rock (basalt, blackstone) toward the edge. */
    private static BlockState molten(RandomSource rand, double edge) {
        float f = rand.nextFloat();
        if (edge < 0.4) return f < 0.55 ? Blocks.MAGMA_BLOCK.defaultBlockState() : f < 0.8 ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
        return f < 0.3 ? Blocks.MAGMA_BLOCK.defaultBlockState() : f < 0.65 ? Blocks.BASALT.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
    }

    /** Lights up to {@code tries} fires on exposed ground within {@code radius}. */
    public static void ignite(ServerLevel l, ServerPlayer owner, Vec3 c, double radius, int tries) {
        if (!enabled()) return;
        RandomSource rand = l.random;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int i = 0; i < tries; i++) {
            double a = rand.nextDouble() * Math.PI * 2, r = Math.sqrt(rand.nextDouble()) * radius;
            m.set(c.x + Math.cos(a) * r, c.y + 6, c.z + Math.sin(a) * r);
            for (int k = 0; k < 14; k++, m.move(0, -1, 0)) {
                BlockState below = l.getBlockState(m.below());
                if (l.getBlockState(m).isAir() && !below.isAir() && below.isFaceSturdy(l, m.below(), net.minecraft.core.Direction.UP)) {
                    if ((owner == null || l.mayInteract(owner, m)) && !com.pinnacle.pop.city.Homes.shielded(l, m)) l.setBlock(m, BaseFireBlock.getState(l, m), Block.UPDATE_ALL);
                    break;
                }
            }
        }
    }

    private Terrain() {}
}
