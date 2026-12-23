package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.BladeLock;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.util.Fx;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import yesman.epicfight.api.animation.AnimationClip;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.BasicAttackAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** One Epic Fight hit window per technique. A wrist roll never deals a separate hit. */
final class MartialStrike extends BasicAttackAnimation {
    static AnimationAccessor<MartialStrike> snap, push, heel, spin;

    enum Move {
        // Contact opens, closes, basic link, return to stance, stamina, reach, cone cosine.
        SNAP(.15f,.22f,.30f,.47f,.11f,2.25,.63),
        PUSH(.22f,.30f,.43f,.58f,.18f,2.45,.74),
        HEEL(.27f,.36f,.48f,.65f,.15f,2.85,.24),
        SPIN(.62f,.71f,.85f,1.04f,.29f,4.25,-1);

        final float start, end, recovery, duration, cost;
        final double reach, facing;
        Move(float start,float end,float recovery,float duration,float cost,double reach,double facing) {
            this.start=start; this.end=end; this.recovery=recovery; this.duration=duration;
            this.cost=cost; this.reach=reach; this.facing=facing;
        }
    }

    final Move move;
    boolean kick() { return move!=Move.SPIN; }

    MartialStrike(AnimationAccessor<MartialStrike> id,Move move) {
        super(.075f,id,Armatures.BIPED,new Reach(move));
        this.move=move;
    }

    @Override public void loadAnimation() {
        // Keep the rig's resting transforms and breathing, with an independent action clock.
        animationClip=new AnimationClip();
        Animations.BIPED_IDLE.get().getAnimationClip().getJointTransforms()
                .forEach((name,sheet)->animationClip.addJointTransform(name,sheet.copyAll()));
        animationClip.setClipTime(move.duration);
    }

    @Override public float getPlaySpeed(LivingEntityPatch<?> patch,DynamicAnimation animation) {
        return BladeLock.speed(patch.getOriginal());
    }

    @Override public void modifyPose(DynamicAnimation animation,Pose pose,LivingEntityPatch<?> patch,float time,float partial) {
        super.modifyPose(animation,pose,patch,time,partial);
        MartialPose.sample(patch,pose,move,time);
    }

    @Override protected int getMaxStrikes(LivingEntityPatch<?> patch,Phase phase) {
        return switch(move) {case SNAP,PUSH->1; case HEEL->3; case SPIN->12;};
    }

    @Override protected void spawnHitParticle(net.minecraft.server.level.ServerLevel level,LivingEntityPatch<?> patch,
                                               Entity target,Phase phase) {
        // The contact ring replaces the equipped weapon's automatic sword slash.
    }

    @Override protected SoundEvent getSwingSound(LivingEntityPatch<?> patch,Phase phase) {
        return kick()?Arsenal.KICK.get():ForceSounds.REPEL.get();
    }

    @Override protected SoundEvent getHitSound(LivingEntityPatch<?> patch,Phase phase) {
        return kick()?SoundEvents.PLAYER_ATTACK_STRONG:ForceSounds.CONTACT.get();
    }

    @Override public void begin(LivingEntityPatch<?> patch) {
        super.begin(patch);
        if (move!=Move.SNAP && patch.getOriginal() instanceof ServerPlayer p && SaberFlow.active(p,this))
            beat(p,2,p.position(),Vec3.ZERO,0);
    }

    @Override public void tick(LivingEntityPatch<?> patch) {
        super.tick(patch);
        if (kick() || !(patch.getOriginal() instanceof ServerPlayer p) || !SaberFlow.active(p,this)) return;
        var clock=patch.getAnimator().getPlayerFor(null);
        float before=clock.getPrevElapsedTime(), now=clock.getElapsedTime();
        var design=((SaberItem)p.getMainHandItem().getItem()).design;
        if (before<.12f && now>=.12f) Fx.soundVar(p.serverLevel(),p.position(),design.swing.get(),.72f,1.3f);
        if (before<.37f && now>=.37f) Fx.soundVar(p.serverLevel(),p.position(),design.swing.get(),.94f,.81f);
        if (before<move.start && now>=move.start) {
            boolean charged=SaberFlow.charged(p);
            beat(p,3,p.position().add(0,1,0),Vec3.directionFromRotation(0,p.getYRot()),charged?5.5:move.reach);
            Fx.impact(p.serverLevel(),p.position(),16,charged?.21f:.125f,5,.035f);
            Fx.soundVar(p.serverLevel(),p.position(),ForceSounds.PUSH.get(),1.05f,charged?.69f:.91f);
        }
    }

    /** Only successful damage events grant a follow-up or launch. Guards and dodges stay authoritative. */
    void hit(ServerPlayer p,LivingDamageEvent event) {
        if (!SaberFlow.active(p,this)) return;
        var foe=event.getEntity();
        boolean charged=SaberFlow.charged(p);
        double power, lift;
        float damage;
        switch (move) {
            case SNAP -> {
                SaberFlow.confirm(p);
                damage=.46f; power=.055; lift=.19;
            }
            case PUSH -> { damage=.86f; power=1.72; lift=.42; }
            case HEEL -> { damage=1.26f; power=2.27; lift=.69; }
            case SPIN -> {
                damage=charged?1.72f:1.24f;
                power=(charged?2.65:1.83)*Math.max(.6,1-p.distanceTo(foe)*.074);
                lift=charged?.77:.51;
            }
            default -> throw new AssertionError();
        }
        event.setAmount(event.getAmount()*damage);
        Vec3 out=foe.position().subtract(p.position()).multiply(1,0,1).normalize();
        if (out.lengthSqr()<.01) out=Vec3.directionFromRotation(0,p.getYRot());
        double weight=(foe instanceof Player?.66:1)*(1-.62*foe.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        foe.setDeltaMovement(out.scale(power*weight).add(0,lift*weight,0));
        foe.hurtMarked=true;
        if (kick()) {
            com.pinnacle.pop.combat.BladeDuel.kicked(foe,p);
            boolean snap=move==Move.SNAP;
            Vec3 contact=foe.getBoundingBox().getCenter().subtract(out.scale(foe.getBbWidth()*.42));
            beat(p,snap?0:1,contact,out,power);
            Fx.soundVar(p.serverLevel(),contact,snap?SoundEvents.PLAYER_ATTACK_KNOCKBACK:ForceSounds.SUNDER.get(),
                    snap?.85f:1.1f,snap?.75f:.65f);
            Fx.impact(p.serverLevel(),contact,10,snap?.05f:.15f,snap?2:4,snap?.01f:.026f);
        }
    }

    private static void beat(ServerPlayer p,int kind,Vec3 pos,Vec3 dir,double force) {
        var stack=p.getMainHandItem();
        int color=SaberStyle.read(stack).color(((SaberItem)stack.getItem()).design);
        Fx.send(p.serverLevel(),pos,48,FxKind.MARTIAL,p.getId(),kind,pos.x,pos.y,pos.z,dir.x,dir.y,dir.z,color,force);
    }

    private static final class Reach extends Phase {
        Reach(Move move) {
            super(0,move.start*.7f,move.start,move.end,move.recovery,Float.MAX_VALUE,
                    net.minecraft.world.InteractionHand.MAIN_HAND,Animations.SWORD_AUTO1.get().phases[0].colliders);
        }

        @Override public List<Entity> getCollidingEntities(LivingEntityPatch<?> patch,AttackAnimation animation,
                                                          float from,float to,float speed) {
            var clip=(MartialStrike)animation;
            if (!(patch.getOriginal() instanceof ServerPlayer p) || !SaberFlow.active(p,clip)) return List.of();
            var move=clip.move;
            double range=move==Move.SPIN && SaberFlow.charged(p)?5.5:move.reach;
            Vec3 aim=Vec3.directionFromRotation(0,p.getYRot());
            double height=clip.kick()?1.35:2.2;
            List<Entity> targets=new ArrayList<>();
            for (var foe:p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(range,height,range))) {
                if (foe==p || !foe.isAlive() || foe.isSpectator() || foe.isInvulnerable() || !p.canAttack(foe)
                        || p.isAlliedTo(foe) || foe.isPassengerOfSameVehicle(p)
                        || !(foe instanceof Mob || foe instanceof Player other && !other.isCreative() && p.canHarmPlayer(other))) continue;
                Vec3 gap=foe.position().subtract(p.position());
                if (gap.lengthSqr()>range*range || Math.abs(gap.y)>height
                        || gap.dot(aim)<move.facing*gap.horizontalDistance() || !p.hasLineOfSight(foe)) continue;
                targets.add(foe);
            }
            targets.sort(Comparator.comparingDouble(p::distanceToSqr));
            return targets;
        }
    }
}
