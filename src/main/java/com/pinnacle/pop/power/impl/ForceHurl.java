package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.Config;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.ForcePose;
import com.pinnacle.pop.construction.Sanctuaries;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.SkillTree;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Lift a crown of boulders from the surface. Lock the trajectory on release, so cover and sidesteps work. */
public final class ForceHurl extends Power {
    private static final int RANGE = 28, LIFT_TICKS = 14;

    public ForceHurl() { super("force_hurl", 40, 200, 0xFFFFB46B); }

    @Override public boolean cast(ServerPlayer p, ServerLevel level) {
        if (!SkillTree.isUnlocked(p, this) || p.level() != level || !p.isAlive() || p.isSpectator()) return false;
        Vec3 eye = p.getEyePosition(), end = p.pick(RANGE, 1, false).getLocation();
        var target = level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1),
                e -> isForceThreat(p, e) && p.distanceToSqr(e) <= RANGE * RANGE && p.hasLineOfSight(e)
                        && e.getBoundingBox().inflate(.4).clip(eye, end).isPresent())
                .stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (target == null) {
            p.displayClientMessage(Component.translatable("force.pinnacleofpower.hurl_aim"), true);
            return false;
        }
        var volley = new Volley(p, target, 9 + SkillTree.rank(p, this));
        if (volley.rocks.isEmpty()) {
            p.displayClientMessage(Component.translatable("force.pinnacleofpower.hurl_ground"), true);
            return false;
        }
        Scheduler.repeat(() -> {
            if (!volley.valid()) return true;
            if (!SkillTree.isUnlocked(p, this) || Police.detained(p)) {
                volley.shatter();
                return true;
            }
            if (!volley.lift(LIFT_TICKS)) return false;
            if (target.level() == level && isForceThreat(p, target) && p.hasLineOfSight(target)
                    && p.distanceToSqr(target) <= RANGE * RANGE) {
                if (Compat.epicFight()) ForcePose.cast(p, ForceArt.Move.PUSH);
                volley.throwAt(target.getBoundingBox().getCenter());
            } else volley.shatter();
            return true;
        });
        return true;
    }

    /** Duelists telegraph the destination and never dig up the arena. */
    public static Volley prepare(SaberDuelist mob, LivingEntity target) {
        if (!mob.master() && !mob.lord()) return null;
        var volley = new Volley(mob, target, 4);
        return volley.rocks.isEmpty() ? null : volley;
    }

    private static final class Rock {
        final int slot, state;
        final Vec3 origin, peak;
        Vec3 pos, velocity;
        int phase;

        Rock(int slot, BlockState state, BlockPos floor, double height) {
            this.slot = slot;
            this.state = Block.getId(state);
            pos = origin = Vec3.atCenterOf(floor);
            peak = origin.add(0, height, 0);
        }
    }

    public static final class Volley {
        private final LivingEntity caster, target;
        private final ServerLevel level;
        private final long start;
        private final int damage;
        private final List<Rock> rocks = new ArrayList<>(3);
        private int age;

        private Volley(LivingEntity caster, LivingEntity target, int damage) {
            this.caster = caster;
            this.target = target;
            this.damage = damage;
            level = (ServerLevel) caster.level();
            start = level.getGameTime();
            Vec3 front = target.position().subtract(caster.position()).multiply(1,0,1).normalize();
            if (front.lengthSqr() < .5) return;
            Vec3 side = new Vec3(-front.z, 0, front.x);
            for (int i = 0; i < 3; i++) {
                Vec3 base = caster.position().add(front.scale(i == 2 ? 2.8 : 2.1))
                        .add(side.scale(i == 2 ? 0 : i == 0 ? 1.65 : -1.65));
                gather(i, BlockPos.containing(base));
            }
            if (rocks.isEmpty()) return;
            Fx.sound(level, caster.position(), ForceSounds.PULL.get(), 1, .65f);
            send(true);
        }

        private void gather(int slot, BlockPos column) {
            if (!level.hasChunkAt(column) || !level.getWorldBorder().isWithinBounds(column)) return;
            for (int down = 0; down <= 3; down++) {
                var floor = column.below(down);
                var state = level.getBlockState(floor);
                if (state.isAir()) continue;
                if (state.hasBlockEntity() || !state.getFluidState().isEmpty() || state.getDestroySpeed(level, floor) < 0
                        || !state.isCollisionShapeFullBlock(level, floor) || !natural(state)) return;
                int clearance = slot == 2 ? 4 : 3;
                for (int y = 1; y <= clearance; y++) if (!level.isEmptyBlock(floor.above(y))) return;
                Vec3 top = Vec3.atCenterOf(floor.above());
                if (clip(caster.getEyePosition(), top).getType() != HitResult.Type.MISS
                        || !level.getEntitiesOfClass(LivingEntity.class, new AABB(floor.above())).isEmpty()) return;

                // In claims and protected zones only shear off surface fragments. Never drop or place a stack.
                if (caster instanceof ServerPlayer p && Config.CATACLYSM_TERRAIN.get() && p.mayBuild()
                        && level.mayInteract(p, floor) && !Sanctuaries.protectedAt(level, floor)
                        && level.getBlockState(floor.below()).isCollisionShapeFullBlock(level, floor.below())
                        && !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, floor, state, p))
                        && level.getBlockState(floor) == state) level.destroyBlock(floor, false, p);
                rocks.add(new Rock(slot, state, floor, slot == 2 ? 3.25 : 2.4));
                return;
            }
        }

        private static boolean natural(BlockState state) {
            return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER)
                    || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL)
                    || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE) || state.is(Blocks.TERRACOTTA)
                    || state.is(Blocks.CLAY) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.END_STONE);
        }

        private HitResult clip(Vec3 from, Vec3 to) {
            return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        }

        private boolean valid() {
            return caster.isAlive() && caster.level() == level && !caster.isSpectator()
                    && (!(caster instanceof ServerPlayer p) || !p.hasDisconnected());
        }

        public boolean lift(int ticks) {
            age++;
            for (var rock : rocks) {
                double t = Math.max(0, Math.min(1, (age - rock.slot) / (ticks - 3.0)));
                // Ease out of the ground, overshoot, then settle for a beat before release.
                double u = 1 - t;
                rock.pos = rock.origin.lerp(rock.peak, t*t*(3 - 2*t) + 7*t*t*t*u*u);
            }
            send(true);
            return age >= ticks;
        }

        public void throwAt(Vec3 aim) {
            Fx.sound(level, caster.position(), ForceSounds.PUSH.get(), 1, .72f);
            age = 0;
            for (var rock : rocks) rock.velocity = aim.subtract(rock.pos).normalize().scale(2.1);
            Scheduler.repeat(this::fly);
        }

        private boolean fly() {
            if (!valid()) return true;
            age++;
            for (var rock : rocks) {
                if (age <= rock.slot) continue;
                rock.phase = ForceSling.FLIGHT;
                Vec3 next = rock.pos.add(rock.velocity);
                var pos = BlockPos.containing(next);
                if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) {
                    rock.phase = ForceSling.DROP;
                    continue;
                }
                var wall = clip(rock.pos, next);
                var end = wall.getLocation();
                var hit = ProjectileUtil.getEntityHitResult(level, caster, rock.pos, end,
                        new AABB(rock.pos, end).inflate(.4), e -> caster instanceof ServerPlayer p
                                ? isForceThreat(p, e) : e == target && target.isAlive() && !caster.isAlliedTo(e), .35f);
                if (hit != null) {
                    var victim = (LivingEntity) hit.getEntity();
                    end = victim.getBoundingBox().inflate(.35).clip(rock.pos, end).orElse(rock.pos);
                    var type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(ForceSling.DAMAGE);
                    float impact = caster instanceof Player ? dmg(damage * (victim instanceof Player ? .5 : 1))
                            : configuredDamage(damage);
                    if (victim.hurt(new DamageSource(type, caster), impact))
                        knockFrom(rock.pos, victim, .27, .1);
                }
                rock.pos = end;
                if (hit != null || wall.getType() != HitResult.Type.MISS || age - rock.slot >= 15) {
                    rock.phase = ForceSling.IMPACT;
                    Fx.soundVar(level, end, SoundEvents.DEEPSLATE_BREAK, 1, .55f);
                }
            }
            send(false);
            rocks.removeIf(r -> r.phase >= ForceSling.IMPACT);
            return rocks.isEmpty();
        }

        public void shatter() {
            for (var rock : rocks) rock.phase = ForceSling.IMPACT;
            send(false);
        }

        private void send(boolean lifting) {
            double[] data = new double[5 + 6 * rocks.size()];
            data[0] = caster.getId();
            data[1] = start;
            data[2] = 3;
            data[3] = target.getId();
            data[4] = lifting ? 1 : 0;
            int i = 5;
            for (var rock : rocks) {
                data[i++] = rock.slot;
                data[i++] = rock.state;
                data[i++] = rock.phase;
                data[i++] = rock.pos.x;
                data[i++] = rock.pos.y;
                data[i++] = rock.pos.z;
            }
            Fx.send(level, caster.position(), 64, FxKind.HURL, data);
        }
    }
}
