package com.pinnacle.pop.entity;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.DuelistPatch;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.registry.ForceSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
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

public final class SaberDuelist extends Monster {
    private static final DustParticleOptions EMBERS = new DustParticleOptions(new Vector3f(1, .16f, .035f), .8f);
    private static final DustParticleOptions SPRAY = new DustParticleOptions(new Vector3f(.12f, .8f, 1), .8f);
    private int guardUntil;
    private boolean counter, parried;

    private int followThrough = -1, pressTarget;

    public void pressGuard(LivingEntity defender, int beat) {
        if (scout() || getTarget() != defender || parried) return;
        pressTarget = defender.getId();
        followThrough = beat < 3 ? tickCount + 36 : -1;
    }

    public void parried() {
        followThrough = -1;
        if (scout()) return;
        parried = true;
        counter = false;
        guardUntil = 0;
    }

    public SaberDuelist(EntityType<? extends SaberDuelist> type, Level level) {
        super(type, level);
        xpReward = 20;
        if (level.isClientSide) return;
        if (scout()) {
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Arsenal.KESTREL.get()));
            setDropChance(EquipmentSlot.MAINHAND, .09f);
        } else {
            equip(EquipmentSlot.MAINHAND, heavy() ? Sabers.Design.CINDERWAKE : Sabers.Design.SOLSTICE, heavy() ? 5 : 2);
            if (!heavy()) equip(EquipmentSlot.OFFHAND, Sabers.Design.SOLSTICE, 1);
        }
    }

    public boolean scout() { return getType() == ModEntities.SCOUT.get(); }

    public boolean heavy() { return getType() == ModEntities.ASH.get(); }

    private void equip(EquipmentSlot slot, Sabers.Design design, int crystal) {
        var stack = new ItemStack(design.variant(heavy() ? SaberForm.DOMINION : SaberForm.STILLWATER).get());
        new SaberStyle(crystal, heavy() ? 1 : 2, heavy() ? 2 : 1, 0).apply(stack);
        setItemSlot(slot, stack);
        setDropChance(slot, slot == EquipmentSlot.MAINHAND ? .075f : 0);
    }

    public static AttributeSupplier.Builder attributes(boolean heavy) {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, heavy ? 54 : 40)
                .add(Attributes.ARMOR, heavy ? 8 : 4).add(Attributes.FOLLOW_RANGE, 28)
                .add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.ATTACK_SPEED, 4)
                .add(Attributes.MOVEMENT_SPEED, heavy ? .245 : .285);
    }

    // One frontal catch during the blue ring after a Tide Duelist's combo.
    @Override public boolean hurt(DamageSource source, float amount) {
        if (level() instanceof ServerLevel level && tickCount < guardUntil && amount > 0 && !isNoAi()
                && source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() instanceof Player attacker
                && attacker.position().subtract(position()).dot(getLookAngle()) > 0
                && (!Compat.epicFight() || !DuelistPatch.busy(this))) {
            guardUntil = 0;
            counter = true;
            if (Compat.epicFight()) {
                DuelistPatch.guard(this);
                if (com.pinnacle.pop.compat.SaberClash.guarded(this, source, true)) return false;
            }
            Vec3 facing = getLookAngle();
            Vec3 contact = getEyePosition().add(facing.scale(.75)).add(0, -.36, 0);
            if (SaberItem.lit(attacker.getMainHandItem()))
                Fx.soundVar(level, contact, ForceSounds.HISS.get(), .5f, 1.22f);
            Fx.soundVar(level, contact, Sabers.CLASH.get(), .85f, 1.35f);
            Fx.send(level, contact, 48, FxKind.SABER_GUARD, Sabers.Design.SOLSTICE.ordinal(),
                    contact.x, contact.y, contact.z, facing.x, facing.y, facing.z, 1,
                    SaberStyle.read(getMainHandItem()).packed(), getId());
            return false;
        }
        return super.hurt(source, amount);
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
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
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
        private int delay, step, windup, nextRush;
        private Vec3 rush;

        // Only commit on a clear strip of level ground. Recheck after the tell, in case
        // the player has put cover in the way. A sidestep can make the duelist miss.
        private boolean clearRun(Vec3 direction) {
            if (!onGround() || !level().noCollision(SaberDuelist.this,
                    getBoundingBox().expandTowards(direction.scale(2.35)))) return false;
            for (int i=1; i<=4; i++) {
                var feet = BlockPos.containing(position().add(direction.scale(.6*i)));
                var floor = level().getBlockState(feet.below());
                if (!level().isEmptyBlock(feet) || !floor.isSolidRender(level(),feet.below())
                        || floor.is(Blocks.MAGMA_BLOCK)) return false;
            }
            return true;
        }

        Duel() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public boolean canUse() { return getTarget() != null && canAttack(getTarget()); }
        @Override public void start() { setAggressive(true); delay = 8; step = windup = 0; }
        @Override public void stop() {
            setAggressive(false);
            navigation.stop();
            guardUntil = 0;
            counter = parried = false;
            followThrough = -1;
            rush = null;
        }

        @Override public void tick() {
            var target = getTarget();
            if (target == null) return;
            if (Compat.epicFight() && DuelistPatch.busy(SaberDuelist.this)) {
                navigation.stop();
                rush = null;
                windup = 0;
                return;
            }
            getLookControl().setLookAt(target, 40, 35);
            lookAt(target, 35, 35);
            setYBodyRot(getYRot());
            double dist = distanceToSqr(target);
            boolean visible = hasLineOfSight(target);
            if (parried) {
                parried = false;
                rush = null;
                step = windup = 0;
                delay = heavy() ? 18 : 12;
            }
            if (counter) {
                step = 2;
                delay = 0;
                counter = false;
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
                if (heavy() && windup % 3 == 0) signal(.12 + windup * .048);
                if (rush != null) {
                    if (windup > 4 && windup % 2 == 0) signal(.07 * windup);
                    if (windup == 4) {
                        if (visible && dist > 9 && clearRun(rush)) {
                            setDeltaMovement(rush.scale(.46).add(0,.06,0));
                            hurtMarked = true;
                        }
                        rush = null;
                    }
                }
                if (--windup != 0) return;
                if (!visible || dist > 13) { delay = 12; step = 0; return; }
                if (Compat.epicFight()) {
                    DuelistPatch.strike(SaberDuelist.this, step);
                } else {
                    swing(InteractionHand.MAIN_HAND);
                    if (dist < 6.25) doHurtTarget(target);
                }
                step = (step + 1) % 3;
                delay = step == 0 ? 27 : heavy() ? 6 : 3;
                if (!Compat.epicFight()) delay += 10;
                return;
            }
            if (!heavy() && visible && step == 0 && delay == 0 && tickCount >= nextRush
                    && dist > 13 && dist < 27 && Math.abs(target.getY()-getY()) < .6) {
                Vec3 line = target.position().subtract(position()).multiply(1,0,1).normalize();
                nextRush = tickCount + 10;
                if (clearRun(line)) {
                    navigation.stop();
                    rush = line;
                    nextRush = tickCount + 72;
                    windup = 10;
                    Fx.soundVar((ServerLevel) level(),position(),Sabers.SURGE.get(),.62f,1.45f);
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
                if (!heavy() && delay > 6) getMoveControl().strafe(-.32f, (tickCount / 40) % 2 == 0 ? .62f : -.62f);
                return;
            }
            windup = step == 0 ? (heavy() ? 12 : 8) : press ? (heavy() ? 3 : 2) : (heavy() ? 6 : 3);
            followThrough = -1;
            if (step == 0) Fx.soundVar((ServerLevel) level(), position(), Sabers.SURGE.get(), .62f, heavy() ? .65f : 1.32f);
        }
    }
}
