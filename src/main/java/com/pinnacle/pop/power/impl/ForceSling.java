package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.ForcePose;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.*;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.*;

import java.util.*;

/** Hold to assemble a fan of debris, then commit to a direction and ripple-fire.
 * The server sweeps each segment. No blocks are removed and no stacks are copied. */
public final class ForceSling extends Power {
    public static final int LIFT = 0, FLIGHT = 1, IMPACT = 2, DROP = 3;
    private static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "sling"));
    private final Map<UUID, Volley> active = new HashMap<>();

    public ForceSling() { super("force_sling", 16, 24, 0xFF52E8DA); }
    @Override public boolean isChanneled() { return true; }

    @Override public boolean cast(ServerPlayer player, ServerLevel level) {
        if (active.containsKey(player.getUUID())) return false;
        var volley = new Volley(player, level);
        active.put(player.getUUID(), volley);
        volley.gather();
        volley.send();
        Scheduler.repeat(() -> {
            boolean done = true;
            try {
                done = volley.tick();
                return done;
            } finally {
                if (done) active.remove(player.getUUID(), volley);
            }
        });
        return true;
    }

    public boolean isHolding(ServerPlayer player) {
        var v = active.get(player.getUUID());
        return v != null && !v.fired;
    }

    public void release(ServerPlayer player) {
        var v = active.get(player.getUUID());
        if (v != null && !v.fired && v.valid()) v.fire();
    }

    public void cancel(ServerPlayer player) {
        var v = active.get(player.getUUID());
        if (v != null && !v.fired) {
            v.cancelled = true;
            active.remove(player.getUUID(), v);
        }
    }

    private static final class Piece {
        final int index, state;
        final ItemEntity item;
        Vec3 pos, velocity;
        int phase, travel;
        boolean delayingPickup;

        Piece(int index, int state, ItemEntity item, Vec3 pos) {
            this.index = index;
            this.state = state;
            this.item = item;
            this.pos = pos;
        }

        void move(Vec3 next) {
            pos = next;
            if (item == null || !item.isAlive()) return;
            item.setPos(next.add(0, -.1, 0));
            item.setDeltaMovement(Vec3.ZERO);
            item.hasImpulse = true;
            item.fallDistance = 0;
            // Respect an existing longer delay. Once ours starts, keep it continuous
            // so a sidestep or saber lunge can't collect an orbiting item mid-cast.
            if (delayingPickup || !item.hasPickUpDelay()) {
                item.setPickUpDelay(4);
                delayingPickup = true;
            }
        }
    }

    private static final class Volley {
        final ServerPlayer owner;
        final ServerLevel level;
        final long start;
        final int capacity, reach;
        final List<Piece> pieces = new ArrayList<>();
        final Set<Integer> struck = new HashSet<>();
        LivingEntity target;
        Vec3 aim;
        boolean fired, cancelled;
        int age, launch;

        Volley(ServerPlayer owner, ServerLevel level) {
            this.owner = owner;
            this.level = level;
            start = level.getGameTime();
            int rank = SkillTree.rank(owner, Powers.FORCE_SLING);
            capacity = 2 + rank;
            reach = 22 + 2 * rank;
        }

        boolean valid() {
            return !cancelled && owner.isAlive() && !owner.isRemoved() && !owner.hasDisconnected()
                    && !owner.isSpectator() && owner.level() == level && SkillTree.isUnlocked(owner, Powers.FORCE_SLING)
                    && (fired || Powers.get(PowerData.selected(owner)) == Powers.FORCE_SLING);
        }

        BlockHitResult clip(Vec3 from, Vec3 to) {
            return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        }

        Vec3 slot(int i) {
            double yaw = Math.toRadians(owner.getYRot());
            Vec3 side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
            int pair = i / 2;
            double sign = i % 2 == 0 ? 1 : -1;
            Vec3 eye = owner.getEyePosition();
            // A symmetric arch leaves the sightline open, with the odd last piece at the crown.
            double arc = pair * Math.PI / (capacity - 1);
            double radius = 1.52 + .24 * Math.sin(arc);
            Vec3 desired = eye.add(side.scale(sign * radius * Math.cos(arc)))
                    .add(0, -.1 + radius * Math.sin(arc) + .075 * Math.sin(age*.23 + i*1.7), 0)
                    .add(owner.getLookAngle().scale(1.25 - pair*.42));
            var hit = clip(eye, desired);
            return hit.getType() == HitResult.Type.MISS ? desired : eye.lerp(hit.getLocation(), .75);
        }

        void gather() {
            int i = 0;
            for (var piece : pieces) if (piece.index == i) i++;
            if (i >= capacity) return;
            Vec3 socket = slot(i);
            // Only lift drops the caster personally tossed. Ignore protected, decorative and unrelated loot.
            ItemEntity item = level.getEntitiesOfClass(ItemEntity.class, owner.getBoundingBox().inflate(5),
                    e -> e.getClass() == ItemEntity.class && e.isAlive() && !e.isNoGravity() && e.getOwner() == owner && !e.isPassenger()
                            && pieces.stream().noneMatch(p -> p.item == e)
                            && clip(e.position().add(0,.1,0), socket).getType() == HitResult.Type.MISS)
                    .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(socket))).orElse(null);
            if (item != null) {
                pieces.add(i, new Piece(i, -1, item, item.position().add(0,.1,0)));
            } else {
                var state = Blocks.STONE.defaultBlockState();
                Vec3 origin = socket.add(0, -.7, 0);
                BlockPos column = BlockPos.containing(socket.x, owner.getY(), socket.z);
                for (int down = 0; down <= 4; down++) {
                    BlockPos pos = column.below(down);
                    if (!level.hasChunkAt(pos)) break;
                    var sample = level.getBlockState(pos);
                    if (!sample.isCollisionShapeFullBlock(level, pos)) continue;
                    if (!sample.hasBlockEntity() && sample.getRenderShape() == RenderShape.MODEL
                            && sample.getDestroySpeed(level, pos) >= 0) state = sample;
                    origin = Vec3.atCenterOf(pos).add(0, .62, 0);
                    break;
                }
                if (clip(owner.getEyePosition(), origin).getType() != HitResult.Type.MISS) origin = owner.getEyePosition();
                pieces.add(i, new Piece(i, Block.getId(state), null, origin));
            }
            Fx.soundVar(level, socket, i == 0 ? ForceSounds.PULL.get() : SoundEvents.AMETHYST_BLOCK_CHIME,
                    i == 0 ? .55f : .42f, .84f + i*.13f);
        }

        // Bias toward the crosshair. Keep a slight hysteresis so strafing between enemies does not flicker.
        LivingEntity acquire() {
            Vec3 eye = owner.getEyePosition(), look = owner.getLookAngle();
            Vec3 end = eye.add(look.scale(reach));
            LivingEntity best = null;
            double score = Double.MAX_VALUE;
            for (var e : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(3),
                    other -> isValidTarget(owner, other))) {
                Vec3 delta = e.getBoundingBox().getCenter().subtract(eye);
                double forward = delta.dot(look);
                if (forward <= 0 || forward > reach) continue;
                double miss = delta.subtract(look.scale(forward)).length();
                double radius = e.getBbWidth()*.5 + .55 + forward*.052 + (target == e ? .28 : 0);
                double cost = miss / radius + forward*.009 - (target == e ? .13 : 0);
                if (miss > radius || cost >= score || !owner.hasLineOfSight(e)) continue;
                score = cost;
                best = e;
            }
            return best;
        }

        void fire() {
            target = acquire();
            Vec3 eye = owner.getEyePosition();
            aim = clip(eye, eye.add(owner.getLookAngle().scale(reach))).getLocation();
            fired = true;
            // A full charge can outlast the cooldown. Show recovery while the shots are in flight.
            PowerManager.startCooldown(owner, Powers.FORCE_SLING);
            if (age > 0) PowerManager.sync(owner);
            launch = Math.max(2, age);
            if (Compat.epicFight()) ForcePose.cast(owner, ForceArt.Move.PUSH);
            Fx.sound(level, owner.position(), ForceSounds.PUSH.get(), .83f, pieces.size() == 1 ? 1.32f : .93f);
        }

        boolean tick() {
            if (!valid()) return true;
            age++;
            if (!fired) {
                if (age >= 80) fire();
                else {
                    if (pieces.size() < capacity && age % 4 == 0) gather();
                    if (age % 2 == 0) target = acquire();
                }
            }
            for (var piece : pieces) {
                if (piece.item != null && (!piece.item.isAlive() || piece.item.level() != level
                        || piece.item.position().distanceToSqr(piece.pos) > 2)) {
                    piece.phase = DROP;
                    continue;
                }
                if (piece.phase == LIFT && fired && age >= launch + piece.index) {
                    Vec3 goal = aim;
                    if (target != null && isValidTarget(owner, target) && target.level() == level && owner.hasLineOfSight(target)) {
                        goal = target.getBoundingBox().getCenter();
                        double lead = Math.min(4, piece.pos.distanceTo(goal) / 2.35);
                        Vec3 motion = target.getDeltaMovement().multiply(1, 0, 1);
                        if (motion.lengthSqr() < 1) goal = goal.add(motion.scale(lead));
                    }
                    piece.velocity = goal.subtract(piece.pos).normalize().scale(2.35);
                    piece.phase = FLIGHT;
                }
                if (piece.phase == FLIGHT) fly(piece);
                else {
                    Vec3 desired = slot(piece.index);
                    Vec3 end = piece.pos.lerp(desired, .46);
                    if (clip(piece.pos, end).getType() == HitResult.Type.MISS) piece.move(end);
                    else if (piece.item != null) piece.phase = DROP;
                    else piece.move(owner.getEyePosition().lerp(desired, .75));
                }
            }
            send();
            pieces.removeIf(piece -> piece.phase >= IMPACT);
            return pieces.isEmpty();
        }

        void fly(Piece piece) {
            Vec3 from = piece.pos, next = from.add(piece.velocity);
            if (!level.hasChunkAt(BlockPos.containing(next)) || !level.getWorldBorder().isWithinBounds(BlockPos.containing(next))) {
                piece.phase = DROP;
                return;
            }
            var block = clip(from, next);
            Vec3 end = block.getLocation();
            LivingEntity victim = null;
            double nearest = from.distanceToSqr(end);
            for (var e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(.3),
                    other -> isValidTarget(owner, other))) {
                var box = e.getBoundingBox().inflate(.2);
                Vec3 hit = box.contains(from) ? from : box.clip(from, end).orElse(null);
                if (hit != null && from.distanceToSqr(hit) < nearest) {
                    nearest = from.distanceToSqr(hit);
                    victim = e;
                    end = hit;
                }
            }
            if (victim != null) {
                boolean first = struck.add(victim.getId());
                var type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE);
                if (victim.hurt(new DamageSource(type, owner), dmg(first ? 12 : 5))) {
                    Vec3 impulse = piece.velocity.normalize().scale(first ? .34 : .13);
                    victim.push(impulse.x, first ? .14 : .04, impulse.z);
                    victim.hurtMarked = true;
                }
            }
            if (victim != null || block.getType() != HitResult.Type.MISS || ++piece.travel >= 15) {
                end = end.lerp(from, Math.min(1, .18 / Math.max(.01, end.distanceTo(from))));
                piece.phase = IMPACT;
                Fx.soundVar(level, end, SoundEvents.DEEPSLATE_BREAK, .67f, .77f + .09f * piece.index);
            }
            piece.move(end);
        }

        void send() {
            double[] data = new double[5 + 6 * pieces.size()];
            data[0] = owner.getId();
            data[1] = start;
            data[2] = capacity;
            data[3] = target == null ? -1 : target.getId();
            data[4] = fired ? 0 : 1;
            int i = 5;
            for (var piece : pieces) {
                data[i++] = piece.index;
                // Negative values identify vanilla items so the halo can follow their local bob.
                data[i++] = piece.item == null ? piece.state : ~piece.item.getId();
                data[i++] = piece.phase;
                data[i++] = piece.pos.x;
                data[i++] = piece.pos.y;
                data[i++] = piece.pos.z;
            }
            Fx.send(level, owner.position(), 56, FxKind.SLING, data);
        }
    }
}
