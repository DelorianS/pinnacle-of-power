package com.pinnacle.pop.bounty;

import com.pinnacle.pop.combat.BladeDuel;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.SaberClash;
import com.pinnacle.pop.item.SaberItem;
import net.minecraft.world.damagesource.DamageTypes;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.Sabers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Server-only contract rules. The registered knight/lord types supply their normal
 * client renderer, Epic Fight patch, combat goals and blade interactions. */
final class BountyDuelist extends SaberDuelist {
    final Contract job;
    final UUID owner;
    private int nextParry, captureUntil;

    BountyDuelist(ServerPlayer hunter, Contract job, Vec3 at, float hp) {
        super(job.kill ? ModEntities.SITH_LORD.get() : ModEntities.JEDI_KNIGHT.get(), hunter.serverLevel());
        this.job=job;
        owner=hunter.getUUID();
        assignOpponents(p -> owner.equals(p.getUUID()));
        setPersistenceRequired();
        setNoAi(true);
        moveTo(at.x,at.y,at.z,random.nextInt(360),0);
        setYHeadRot(getYRot());
        setYBodyRot(getYRot());
        setCustomName(Component.literal(job.name));
        setCustomNameVisible(true);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(92);
        getAttribute(Attributes.ARMOR).setBaseValue(10);
        setHealth(hp>0 ? hp : getMaxHealth());
        setItemSlot(EquipmentSlot.MAINHAND,BountyGear.reward(job));
        setDropChance(EquipmentSlot.MAINHAND,0);
        xpReward=0;
    }

    @Override protected boolean shouldDespawnInPeaceful() { return false; }

    @Override public void aiStep() {
        if (!isAlive()) { super.aiStep(); return; }
        var level=(ServerLevel)level();
        if (!(level.getPlayerByUUID(owner) instanceof ServerPlayer p) || !Bounties.matches(p,this)) {
            discard();
            return;
        }
        Bounties.watch(p,this);
        if (!isRemoved()) super.aiStep();
    }

    boolean vulnerable(ServerPlayer hunter) {
        // Allow time to switch from the saber to an empty slot after a successful parry.
        if (BladeDuel.opening(this,hunter)>0) captureUntil=tickCount+40;
        return tickCount<captureUntil;
    }

    void react(ServerPlayer hunter, boolean hot, boolean binding) {
        if (!hot || binding) {
            setNoAi(true);
            setTarget(null);
            setAggressive(false);
            getNavigation().stop();
            if (!binding) {
                float yaw=(getId()*47+tickCount*1.55f)%360;
                setYRot(yaw);
                setYBodyRot(yaw);
                setYHeadRot(yaw);
            }
            return;
        }
        if (!job.kill) vulnerable(hunter);
        setNoAi(false);
        if (getTarget()!=hunter && canAttack(hunter)) setTarget(hunter);
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand!=InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer p)) return InteractionResult.PASS;
        Bounties.bind(p,this);
        return InteractionResult.CONSUME;
    }

    boolean bladeFinish(ServerPlayer hunter, DamageSource source) {
        if (source.getDirectEntity()!=hunter || distanceToSqr(hunter)>36
                || !SaberItem.lit(hunter.getMainHandItem())) return false;
        if (Compat.epicFight() && SaberClash.kick(source)) return false;
        return source.is(DamageTypes.PLAYER_ATTACK) || Compat.epicFight() && SaberClash.animated(source);
    }

    @Override public boolean hurt(DamageSource source,float amount) {
        if (!(source.getEntity() instanceof ServerPlayer p) || !Bounties.matches(p,this)) return false;
        Bounties.alert(p,this);
        react(p,true,false);
        if (source.getDirectEntity() instanceof Projectile && tickCount>=nextParry
                && BladeDuel.opening(this,p)==0 && hasLineOfSight(p)
                && getLookAngle().dot(p.position().subtract(position()))>0) {
            nextParry=tickCount+38;
            swing(InteractionHand.MAIN_HAND);
            playSound(Sabers.RICOCHET.get(),1,1);
            ((ServerLevel)level()).sendParticles(ParticleTypes.ELECTRIC_SPARK,getX(),getEyeY(),getZ(),12,.3,.3,.3,.1);
            return false;
        }
        return super.hurt(source,amount);
    }
}
