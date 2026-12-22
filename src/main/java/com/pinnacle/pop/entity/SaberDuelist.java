package com.pinnacle.pop.entity;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.DuelistPatch;
import com.pinnacle.pop.compat.SaberClash;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.net.FxKind;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.util.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.EnumSet;
import java.util.function.Predicate;

public final class SaberDuelist extends Monster {
    private static final DustParticleOptions EMBERS = new DustParticleOptions(new Vector3f(1, .16f, .035f), .8f);
    private static final DustParticleOptions SPRAY = new DustParticleOptions(new Vector3f(.12f, .8f, 1), .8f);
    // A mission owns its opponents and removes them on exit. Ordinary roaming duelists have no roster.
    private Predicate<ServerPlayer> opponents;

    public void assignOpponents(Predicate<ServerPlayer> opponents) { this.opponents = opponents; }

    public boolean acceptsOpponent(Entity other) {
        return opponents == null || other instanceof ServerPlayer player && opponents.test(player);
    }

    @Override public boolean canAttack(LivingEntity other) {
        return acceptsOpponent(other) && super.canAttack(other);
    }

    @Override public boolean isAlliedTo(Entity other) {
        return !acceptsOpponent(other) || super.isAlliedTo(other);
    }

    @Override public boolean shouldBeSaved() { return opponents == null && super.shouldBeSaved(); }
    @Override protected boolean shouldDropLoot() { return opponents == null && super.shouldDropLoot(); }

    private int guardUntil;
    private boolean counter, parried;
    private int lastCut = -31, braceUntil = -1, nextBrace;

    private int followThrough = -1, pressTarget, feintUntil = -1;

    public void pressGuard(LivingEntity defender, int beat) {
        if (scout() || getTarget() != defender || parried) return;
        pressTarget = defender.getId();
        followThrough = beat < 3 ? tickCount + 36 : -1;
        // React to contacts already made. Keep the current string intact.
        if (beat >= 2) feintUntil = tickCount + 120;
    }

    public void parried() {
        followThrough = -1;
        if (scout()) return;
        parried = true;
        counter = false;
        guardUntil = 0;
        if (getTarget() != null) {
            pressTarget = getTarget().getId();
            feintUntil = tickCount + 120;
        }
    }

    // A missed commitment or a perfect parry guarantees time for a riposte.
    private void leaveOpen() {
        braceUntil = -1;
        lastCut = -31;
        nextBrace = Math.max(nextBrace, tickCount + 30);
    }

    public SaberDuelist(EntityType<? extends SaberDuelist> type, Level level) {
        super(type, level);
        xpReward = 20;
        if (level.isClientSide) return;
        if (scout()) {
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Arsenal.KESTREL.get()));
            setDropChance(EquipmentSlot.MAINHAND, .09f);
        } else if (master()) {
            equip(EquipmentSlot.MAINHAND, Sabers.Design.VESPER, 7);
        } else {
            equip(EquipmentSlot.MAINHAND, heavy() ? Sabers.Design.CINDERWAKE : Sabers.Design.SOLSTICE, heavy() ? 5 : 2);
            if (paired()) equip(EquipmentSlot.OFFHAND, Sabers.Design.SOLSTICE, 1);
        }
    }

    public boolean scout() { return getType() == ModEntities.SCOUT.get(); }

    public boolean paired() { return getType() == ModEntities.TIDE.get(); }
    public boolean knight() { return getType() == ModEntities.JEDI_KNIGHT.get(); }
    public boolean master() { return getType() == ModEntities.JEDI_MASTER.get(); }
    public boolean lord() { return getType() == ModEntities.SITH_LORD.get(); }
    public boolean heavy() { return lord() || getType() == ModEntities.ASH.get(); }

    // Navigation, rush momentum and Epic Fight's animation steps can all advance
    // in one tick. Stop each advance before the blade's contact window passes the target.
    @Override public void move(MoverType type, Vec3 movement) {
        if (type == MoverType.SELF && !level().isClientSide && !scout() && !isPassenger()
                && movement.horizontalDistanceSqr() > 0) {
            movement = limitAdvance(movement);
        }
        super.move(type, movement);
    }

    private Vec3 limitAdvance(Vec3 movement) {
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || getBoundingBox().maxY <= target.getY()
                || getY() >= target.getBoundingBox().maxY) return movement;

        Vec3 line = target.position().subtract(position()).multiply(1, 0, 1);
        double distance = line.length();
        if (distance < 1.0e-6) return movement;
        Vec3 toward = line.scale(1 / distance);
        double advance = movement.dot(toward);
        // Leave three quarters of a block between bodies for the blade to connect.
        double spacing = (getBbWidth() + target.getBbWidth()) * .5 + .75;
        double available = Math.max(0, distance - spacing);
        // Keep strafing, retreat and vertical movement, even when already crowded.
        return advance > available ? movement.subtract(toward.scale(advance - available)) : movement;
    }

    private void equip(EquipmentSlot slot, Sabers.Design design, int crystal) {
        var stack = new ItemStack(design.variant(heavy() ? SaberForm.DOMINION : master() ? SaberForm.MERIDIAN : SaberForm.STILLWATER).get());
        new SaberStyle(crystal, heavy() ? 1 : 2, heavy() ? 2 : 1, 0).apply(stack);
        setItemSlot(slot, stack);
        setDropChance(slot, slot == EquipmentSlot.MAINHAND ? .075f : 0);
    }

    public static AttributeSupplier.Builder attributes(boolean heavy, int health, double attack) {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, health)
                .add(Attributes.ARMOR, heavy ? 8 : 4).add(Attributes.FOLLOW_RANGE, 28)
                .add(Attributes.ATTACK_DAMAGE, attack).add(Attributes.ATTACK_SPEED, 4)
                .add(Attributes.MOVEMENT_SPEED, heavy ? .245 : .285);
    }

    // One frontal catch during the blue guard ring.
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!acceptsOpponent(source.getEntity())) return false;
        if (!(level() instanceof ServerLevel level) || heavy() || scout() || amount <= 0 || isNoAi()
                || !source.is(DamageTypes.PLAYER_ATTACK) || !(source.getDirectEntity() instanceof Player attacker)
                || attacker.position().subtract(position()).dot(getLookAngle()) <= 0)
            return super.hurt(source, amount);
        if (tickCount < guardUntil && (!Compat.epicFight() || !DuelistPatch.busy(this))) {
            guardUntil = 0;
            counter = true;
            if (Compat.epicFight()) {
                DuelistPatch.guard(this);
                if (SaberClash.guarded(this, source, true)) return false;
            }
            Vec3 facing = getLookAngle();
            Vec3 contact = getEyePosition().add(facing.scale(.75)).add(0, -.36, 0);
            if (SaberItem.lit(attacker.getMainHandItem()))
                Fx.soundVar(level, contact, ForceSounds.HISS.get(), .5f, 1.22f);
            Fx.soundVar(level, contact, Sabers.CLASH.get(), .85f, 1.35f);
            Fx.send(level, contact, 48, FxKind.SABER_GUARD, (master() ? Sabers.Design.VESPER : Sabers.Design.SOLSTICE).ordinal(),
                    contact.x, contact.y, contact.z, facing.x, facing.y, facing.z, 1,
                    SaberStyle.read(getMainHandItem()).packed(), getId());
            return false;
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && getTarget() == attacker && !parried && tickCount >= nextBrace
                && SaberItem.lit(attacker.getMainHandItem()) && (!Compat.epicFight() || SaberClash.bladeStrike(this, source))) {
            // Both hits must land. A second collider on the same tick is still one cut.
            if (tickCount > lastCut && tickCount - lastCut <= 30) {
                braceUntil = tickCount + 30;
                nextBrace = tickCount + 100;
            }
            lastCut = tickCount;
        }
        return hurt;
    }

    private void signal(double radius) {
        Vec3 front = getLookAngle();
        Vec3 side = front.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 center = getEyePosition().add(front.scale(.7)).add(0, -.35, 0);
        for (int i = 0; i < 10; i++) {
            double angle = tickCount * .32 + i * Math.PI / 5;
            Vec3 pos = center.add(side.scale(Math.cos(angle) * radius)).add(0, Math.sin(angle) * radius, 0);
            ((ServerLevel) level()).sendParticles(heavy() || scout() ? EMBERS : SPRAY, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
        }
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, scout() ? new Volley() : new Duel());
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, .85));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, SaberDuelist.class));
        if (!master()) targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private final class Volley extends Goal {
        private int timer;
        private Vec3 aim;

        Volley() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public boolean canUse() { return getTarget() != null && canAttack(getTarget()); }
        @Override public void start() { setAggressive(true); timer = 24; first = true; }
        @Override public void stop() { setAggressive(false); navigation.stop(); }

        @Override public void tick() {
            var target = getTarget();
            if (target == null) return;
            if (Compat.epicFight() && DuelistPatch.busy(SaberDuelist.this)) {
                timer = 24;
                navigation.stop();
                return;
            }
            double distance = distanceToSqr(target);
            lookAt(target, 36, 30);
            getLookControl().setLookAt(target, 36, 30);
            setYBodyRot(getYRot());
            if (!hasLineOfSight(target) || distance > 400) {
                timer = 24;
                if (tickCount % 8 == 0) navigation.moveTo(target, 1);
                return;
            }
            navigation.stop();
            if (timer > 20)
                getMoveControl().strafe(distance < 64 ? -.55f : .06f, (tickCount / 48) % 2 == 0 ? .55f : -.55f);
            if (--timer == 16) Fx.sound((ServerLevel) level(), position(), Arsenal.CHARGE.get(), .6f, 1.36f);
            if (timer <= 16 && timer > 0 && timer % 2 == 0) signal(.09 + timer * .025);
            // Commit to the line before firing. Sidesteps can evade either bolt.
            if (timer == 5) aim = target.getBoundingBox().getCenter().subtract(getEyePosition().add(0, -.14, 0)).normalize();
            if (timer <= 0) {
                PlasmaBolt.fire(SaberDuelist.this, aim, 0);
                timer = first ? 12 : 56;
                first = !first;
            }
        }
        private boolean first = true;
    }

    private final class Duel extends Goal {
        private final DuelistForce force = new DuelistForce();
        private int delay, step, windup, nextRush, opponent;
        private Vec3 rush, committed;
        private boolean feint;

        private final DuelFootwork feet = new DuelFootwork();
        private int nextFlank;

        private void cancelWindup() {
            windup = 0;
            rush = committed = null;
            feint = false;
        }

        private void telegraph(LivingEntity target) {
            if (heavy() && windup % 3 == 0) {
                // Ash lets the first ring close, holds the cut and winds up again.
                int beat = feint && windup > 9 ? windup - 9 : windup;
                signal(.12 + beat * .048);
            }
            if (!feint) return;
            if (windup == 9) {
                Fx.sound((ServerLevel) level(), position(), ForceSounds.HISS.get(), .8f, heavy() ? .73f : 1.37f);
                if (!heavy()) feet.flank(SaberDuelist.this, target);
            }
            if (windup == 6) {
                committed = target.position().subtract(position()).multiply(1, 0, 1).normalize();
                Vec3 start = position().add(0, .16, 0);
                Fx.line((ServerLevel) level(), heavy() ? EMBERS : SPRAY, start, start.add(committed.scale(2.5)), .25);
            }
        }

        private void release(LivingEntity target, boolean visible, double dist) {
            Vec3 gap = target.position().subtract(position());
            boolean missed = !visible || dist > 13 || committed != null
                    && (gap.dot(committed) <= 0 || Math.abs(gap.cross(committed).y) > .95);
            if (missed) {
                // Don't let Epic Fight turn a committed miss back onto a moving player.
                if (feint && Compat.epicFight()) DuelistPatch.stumble(SaberDuelist.this);
                leaveOpen();
                delay = feint ? (heavy() ? 20 : 15) : 12;
                step = 0;
            } else {
                if (Compat.epicFight()) {
                    DuelistPatch.strike(SaberDuelist.this, step, feint);
                } else {
                    swing(InteractionHand.MAIN_HAND);
                    if (dist < 6.25) doHurtTarget(target);
                }
                step = (step + 1) % 3;
                delay = step == 0 ? 27 : heavy() ? 6 : 3;
                if (!Compat.epicFight()) delay += 10;
            }
            cancelWindup();
        }

        Duel() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public boolean canUse() { return getTarget() != null && canAttack(getTarget()); }
        @Override public void start() {
            setAggressive(true);
            opponent = getTarget().getId();
            delay = 8;
            step = 0;
        }
        @Override public void stop() {
            setAggressive(false);
            feet.observe(null);
            navigation.stop();
            guardUntil = 0;
            counter = parried = false;
            force.cancel();
            lastCut = -31;
            followThrough = feintUntil = braceUntil = -1;
            cancelWindup();
        }

        @Override public void tick() {
            var target = getTarget();
            if (target == null) return;
            if (target.getId() != opponent) {
                stop();
                start();
            }
            if (Compat.epicFight() && DuelistPatch.busy(SaberDuelist.this)) {
                navigation.stop();
                force.cancel();
                cancelWindup();
                return;
            }
            if (committed == null) {
                getLookControl().setLookAt(target, 40, 35);
                lookAt(target, 35, 35);
                setYBodyRot(getYRot());
            }
            double dist = distanceToSqr(target);
            boolean visible = hasLineOfSight(target);
            feet.observe(visible ? target : null);
            if (force.casting()) {
                if (!visible || hurtTime > 0 || parried || counter) force.cancel();
                else {
                    force.tick(SaberDuelist.this, target);
                    if (!force.casting()) delay = 7;
                    return;
                }
            }
            if (parried) {
                parried = false;
                leaveOpen();
                cancelWindup();
                step = 0;
                delay = heavy() ? 18 : 12;
            }
            if (counter) {
                step = 2;
                delay = 0;
                counter = false;
            }
            if (!visible || dist >= 20) braceUntil = -1;
            if (tickCount <= braceUntil) {
                // Two fast frontal cuts draw the same guard as a completed chain.
                // Let every hit reaction finish before the blue ring can appear.
                cancelWindup();
                navigation.stop();
                if (hurtTime > 0) return;
                braceUntil = followThrough = -1;
                step = 0;
                delay = 27;
            }
            boolean press = tickCount <= followThrough && target.getId() == pressTarget
                    && visible && dist < 13 && hurtTime == 0 && SaberItem.lit(target.getMainHandItem());
            if (!press) followThrough = -1;
            else if (step != 0) delay = Math.min(delay, heavy() ? 3 : 1);
            if (!heavy() && delay == 27 && visible && dist < 20) {
                guardUntil = tickCount + 12;
                signal(.69);
            }
            if (tickCount < guardUntil && tickCount % 3 == 0) signal(.47);
            if (delay > 0) delay--;
            if (windup > 0) {
                telegraph(target);
                if (rush != null) {
                    if (windup > 4 && windup % 2 == 0) signal(.07 * windup);
                    if (windup == 4) {
                        if (visible && dist > 9 && DuelFootwork.clearRun(SaberDuelist.this, rush, 4)) {
                            committed = rush;
                            setDeltaMovement(rush.scale(heavy() ? .62 : .52).add(0,.06,0));
                            hurtMarked = true;
                        }
                        rush = null;
                    }
                }
                if (--windup == 0) release(target, visible, dist);
                return;
            }
            if (visible && delay == 0 && hurtTime == 0 && tickCount >= guardUntil
                    && (step == 0 || dist > 25) && force.begin(SaberDuelist.this, target, dist, feet)) {
                step = 0;
                followThrough = -1;
                return;
            }
            // Pursue a retreat even partway through a chain. Heavy fighters have a longer tell.
            if (visible && delay == 0 && hurtTime == 0 && tickCount >= nextRush
                    && dist > 13 && dist < 27 && Math.abs(target.getY()-getY()) < .6) {
                Vec3 line = feet.aim(target.position(), 7).subtract(position()).multiply(1,0,1).normalize();
                nextRush = tickCount + 10;
                if (DuelFootwork.clearRun(SaberDuelist.this, line, 4)) {
                    navigation.stop();
                    rush = line;
                    nextRush = tickCount + (heavy() ? 86 : 62);
                    windup = heavy() ? 14 : 10;
                    Fx.soundVar((ServerLevel) level(),position(),Sabers.SURGE.get(),.62f,1.45f);
                    return;
                }
            }
            if (visible && dist < 9 && delay == 0 && step == 0 && hurtTime == 0 && tickCount >= nextFlank
                    && target.isBlocking() && tickCount > feintUntil) {
                nextFlank = tickCount + 48;
                if (feet.flank(SaberDuelist.this, target)) {
                    delay = 4;
                    return;
                }
            }
            // Close the gap left by the backward step before committing to a follow-up.
            double reach = press || step == 0 && SaberItem.lit(target.getMainHandItem()) ? 3.80 : heavy() ? 6.25 : 4.85;
            if (!visible || dist > reach) {
                if (tickCount % 5 == 0 || press && navigation.isDone())
                    navigation.moveTo(target, press ? 1.27 : 1.13);
                return;
            }
            navigation.stop();
            if (delay > 0) {
                // Circle during the post-combo guard, but stay exposed after a miss or parry.
                if (!heavy() && delay > 15) getMoveControl().strafe(-.32f, (tickCount / 40) % 2 == 0 ? .62f : -.62f);
                return;
            }
            windup = step == 0 ? (heavy() ? 12 : 8) : press ? (heavy() ? 3 : 2) : (heavy() ? 6 : 3);
            followThrough = -1;
            if (step == 0 && tickCount <= feintUntil && target.getId() == pressTarget
                    && SaberItem.lit(target.getMainHandItem())) {
                feintUntil = -1;
                feint = true;
                windup = heavy() ? 21 : 14;
            }
            if (step == 0) Fx.soundVar((ServerLevel) level(), position(), Sabers.SURGE.get(), .62f, heavy() ? .65f : 1.32f);
        }
    }
}
