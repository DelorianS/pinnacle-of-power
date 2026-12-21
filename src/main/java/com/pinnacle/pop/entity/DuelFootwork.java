package com.pinnacle.pop.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** A short memory of visible movement. Use positions since player velocity isn't reliable on the server. */
public final class DuelFootwork {
    private Vec3 last, pace = Vec3.ZERO;
    private int samples;

    public void observe(LivingEntity target) {
        Vec3 now = target == null ? null : target.position();
        if (now == null || last == null || now.distanceToSqr(last) > 1) {
            pace = Vec3.ZERO;
            samples = 0;
        } else {
            pace = pace.lerp(now.subtract(last).multiply(1,0,1), .45);
            samples++;
        }
        last = now;
    }

    /** Freeze the prediction at commitment. Reversing or stopping can still dodge the strike. */
    public Vec3 aim(Vec3 position, double ticks) {
        if (samples < 4 || pace.lengthSqr() < .0025) return position;
        return position.add(pace.scale(Math.min(ticks, 1.6 / pace.length())));
    }

    public static boolean clearRun(Mob mob, Vec3 direction, int steps) {
        var level = mob.level();
        if (!mob.onGround() || direction.lengthSqr() < .99 || !level.noCollision(mob,
                mob.getBoundingBox().expandTowards(direction.scale(.6 * steps)))) return false;
        for (int i=1; i<=steps; i++) {
            var feet = BlockPos.containing(mob.position().add(direction.scale(.6*i)));
            var floor = level.getBlockState(feet.below());
            if (!level.isEmptyBlock(feet) || !floor.isSolidRender(level,feet.below())
                    || floor.is(Blocks.MAGMA_BLOCK)) return false;
        }
        return true;
    }

    /** Cut across a held guard. Leave the defender time to turn before the next swing. */
    public boolean flank(Mob mob, LivingEntity target) {
        Vec3 side = target.position().subtract(mob.position()).cross(new Vec3(0,1,0)).normalize();
        if (pace.dot(side) > 0) side = side.reverse();
        if (!clearRun(mob, side, 2)) {
            side = side.reverse();
            if (!clearRun(mob, side, 2)) return false;
        }
        mob.getNavigation().stop();
        mob.setDeltaMovement(side.scale(.46).add(0, mob.getDeltaMovement().y, 0));
        mob.hurtMarked = true;
        return true;
    }
}
