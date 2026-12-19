package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.Config;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/** One destruction budget for the whole cone. The victims still travel under normal entity physics. */
final class WallBreach {
    private final ServerPlayer caster;
    private final ServerLevel level;
    private final int depth;
    private int budget = 36;

    WallBreach(ServerPlayer caster, ServerLevel level, int depth) {
        this.caster = caster;
        this.level = level;
        this.depth = depth;
    }

    void launch(LivingEntity victim) {
        if (victim.isPassenger() || victim.getBbWidth() > 2 || victim.getBbHeight() > 4) return;
        Flight flight = new Flight(victim);
        // The launch happens at tick END. Clear the very first contact before vanilla clips velocity.
        if (!flight.step()) Scheduler.repeat(flight::step);
    }

    private final class Flight {
        final LivingEntity victim;
        final Vec3 axis;
        final Set<Integer> layers = new HashSet<>();
        Vec3 last;
        int age;

        Flight(LivingEntity victim) {
            this.victim = victim;
            last = victim.position();
            axis = victim.getDeltaMovement().multiply(1, 0, 1).normalize();
        }

        boolean step() {
            Vec3 motion = victim.getDeltaMovement();
            if (age++ >= ForceArt.FLIGHT_TICKS || budget <= 0 || caster.level() != level || !caster.isAlive() || caster.isRemoved()
                    || caster.isSpectator() || victim.level() != level || victim.isRemoved() || victim.isPassenger()
                    || !Power.isValidTarget(caster, victim) || last.distanceToSqr(victim.position()) > 16
                    || motion.dot(axis) < .39 || motion.lengthSqr() > 12 || motion.y < -.12) return true;
            last = victim.position();
            var body = victim.getBoundingBox().deflate(.001);
            Set<BlockPos> blocks = new LinkedHashSet<>();
            // Minecraft resolves vertical motion first. Never carve a falling victim's floor.
            int steps = (int)Math.ceil(motion.horizontalDistance() * 4);
            for (int i = 1; i <= steps; i++) {
                double t = (double)i / steps;
                var box = body.move(motion.x * t, Math.max(0, motion.y), motion.z * t);
                for (var cursor : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                        BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
                    if (!level.hasChunkAt(cursor)) return true;
                    var state = level.getBlockState(cursor);
                    if (state.isAir() || state.getCollisionShape(level, cursor).isEmpty()) continue;
                    if (body.intersects(new AABB(cursor))) continue;
                    blocks.add(cursor.immutable());
                }
            }
            if (blocks.isEmpty()) return false;
            for (var pos : blocks) {
                layers.add(Math.abs(axis.x) > Math.abs(axis.z) ? pos.getX() : pos.getZ());
                if (layers.size() > depth || blocks.size() > budget || !breakable(pos, level.getBlockState(pos)))
                    return impact(pos, false);
            }
            // Check the whole silhouette before removing anything, including claim-mod vetoes.
            for (var pos : blocks) {
                var state = level.getBlockState(pos);
                if (MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, caster))
                        || level.getBlockState(pos) != state) return impact(pos, false);
            }
            for (var pos : blocks) {
                if (!breakable(pos, level.getBlockState(pos)) || !level.destroyBlock(pos, true, caster))
                    return impact(pos, false);
                budget--;
            }
            return impact(blocks.iterator().next(), true);
        }

        boolean impact(BlockPos pos, boolean broke) {
            var at = Vec3.atCenterOf(pos);
            at = new Vec3(at.x, victim.getBoundingBox().getCenter().y, at.z);
            Fx.send(level, at, 64, FxKind.FORCE_ART, ForceArt.BREACH, caster.getId(), victim.getId(),
                    at.x, at.y, at.z, axis.x, axis.y, axis.z, broke ? 1 : 0);
            Fx.impact(level, at, 20, broke ? .21f : .12f, 6, .025f);
            Fx.soundVar(level, at, ForceSounds.BREAK.get(), broke ? .83f : .48f, broke ? .84f : .61f);
            return !broke;
        }
    }

    private boolean breakable(BlockPos pos, BlockState state) {
        if (!Config.FORCE_PUSH_TERRAIN.get() || !Config.CATACLYSM_TERRAIN.get() || !caster.mayBuild()
                || !level.mayInteract(caster, pos) || state.hasBlockEntity() || !state.getFluidState().isEmpty()
                || state.getDestroySpeed(level, pos) < 0) return false;
        return state.is(BlockTags.PLANKS) || state.is(BlockTags.STONE_BRICKS) || state.is(Blocks.COBBLESTONE)
                || state.is(Blocks.STONE) || state.is(Blocks.BRICKS) || state.is(Blocks.GLASS)
                || state.is(Blocks.DIRT) || state.is(Blocks.SANDSTONE) || state.is(Blocks.TUFF);
    }
}
