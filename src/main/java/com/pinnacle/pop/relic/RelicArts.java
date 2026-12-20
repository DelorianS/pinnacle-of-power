package com.pinnacle.pop.relic;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.exile.BaneRelics;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.power.PowerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class RelicArts {
    private static final String LESSON="veil_step";
    private record Challenge(UUID target,long until) {}
    private static final Map<ServerPlayer,Challenge> rivals=new WeakHashMap<>();

    private static boolean hostile(ServerPlayer p,Mob m) {
        return m instanceof Enemy && m.isAlive() && !m.isAlliedTo(p) && !p.isAlliedTo(m) && m.isAttackable();
    }

    private static boolean clear(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b) {
        return l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }

    public static Mob nearest(ServerLevel l,ServerPlayer p,Vec3 at,int radius) {
        return l.getEntitiesOfClass(Mob.class,new AABB(at,at).inflate(radius),
                m->hostile(p,m) && m.distanceToSqr(at)<=radius*radius && clear(l,p,at,m.getBoundingBox().getCenter()))
                .stream().min(Comparator.comparingDouble(m->m.distanceToSqr(at))).orElse(null);
    }

    public static boolean study(ServerPlayer p) {
        boolean first=!learned(p);
        PowerData.root(p).putBoolean(LESSON,true);
        PowerData.setSkillPoints(p,PowerData.skillPoints(p)+2);
        return first;
    }

    public static boolean learned(ServerPlayer p) { return PowerData.root(p).getBoolean(LESSON); }

    @SubscribeEvent public static void clone(PlayerEvent.Clone e) {
        if (PowerData.root(e.getOriginal()).getBoolean(LESSON)) PowerData.root(e.getEntity()).putBoolean(LESSON,true);
    }

    public static boolean vanish(ServerPlayer p) {
        var pursuers=p.level().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(12),
                m->hostile(p,m) && m.getTarget()==p && m.distanceToSqr(p)<=144);
        if (PowerData.addMana(p,PowerData.maxMana(p)*.5f)<=0 && pursuers.isEmpty()) return false;
        for (var m:pursuers) {
            m.setTarget(null);
            m.getNavigation().stop();
        }
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,60,0,false,false,true));
        smoke(p);
        return true;
    }

    private static void smoke(ServerPlayer p) {
        p.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE,p.getX(),p.getY()+1,p.getZ(),34,.34,.65,.34,.04);
        p.serverLevel().sendParticles(ParticleTypes.SOUL,p.getX(),p.getY()+1,p.getZ(),18,.28,.58,.28,.09);
    }

    /** Require a visible hostile and a walkable landing behind it. Never cross a solid wall. */
    public static boolean step(ServerPlayer p) {
        if (!learned(p) || !p.isAlive() || p.isSpectator() || p.isPassenger() || p.isSleeping()
                || p.isFallFlying() || Police.detained(p)) return false;
        var world=p.serverLevel();
        Vec3 from=p.getEyePosition(), ray=p.getLookAngle().scale(12);
        var hit=ProjectileUtil.getEntityHitResult(p,from,from.add(ray),p.getBoundingBox().expandTowards(ray).inflate(1),
                e->e instanceof Mob mob && hostile(p,mob),144);
        if (hit==null || !p.hasLineOfSight(hit.getEntity())) return false;
        var foe=(Mob)hit.getEntity();
        var back=Vec3.directionFromRotation(0,foe.getYRot()).scale(-1.35-foe.getBbWidth()*.5);
        Vec3 end=foe.position().add(back);
        var feet=BlockPos.containing(end);
        var box=p.getBoundingBox().move(end.subtract(p.position()));
        if (p.position().distanceToSqr(end)<.25 || !world.hasChunkAt(feet) || !world.getWorldBorder().isWithinBounds(box)
                || !world.noCollision(p,box) || !world.getEntities(p,box,e->e.isPickable()).isEmpty()
                || !world.getBlockState(feet.below()).isFaceSturdy(world,feet.below(),net.minecraft.core.Direction.UP)
                || WalkNodeEvaluator.getBlockPathTypeStatic(world,feet.mutable())!=net.minecraft.world.level.pathfinder.BlockPathTypes.WALKABLE
                || !clear(world,p,from,end.add(0,p.getEyeHeight(),0))
                || !clear(world,p,p.position().add(0,.2,0),end.add(0,.2,0))) return false;
        smoke(p);
        p.connection.teleport(end.x,end.y,end.z,foe.getYRot(),0);
        p.fallDistance=0;
        smoke(p);
        return true;
    }

    public static void molt(ServerPlayer p) {
        p.removeEffect(MobEffects.POISON);
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,300,0));
        for (var m:p.level().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(4),
                m->hostile(p,m) && m.distanceToSqr(p)<=16 && p.hasLineOfSight(m))) {
            m.knockback(1.35,p.getX()-m.getX(),p.getZ()-m.getZ());
        }
        p.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK,p.getX(),p.getY()+.8,p.getZ(),12,1,.1,1,0);
        p.playSound(SoundEvents.RAVAGER_ROAR,.45f,1.75f);
    }

    private static boolean wearing(ServerPlayer p) {
        return p.getItemBySlot(EquipmentSlot.HEAD).is(BaneRelics.HELMET.get());
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void duel(LivingDamageEvent e) {
        if (e.getAmount()<=0 || !(e.getSource().getEntity() instanceof ServerPlayer p) || !wearing(p)
                || !(e.getEntity() instanceof Mob foe) || !hostile(p,foe)
                || p.getCooldowns().isOnCooldown(BaneRelics.HELMET.get())) return;
        var mark=rivals.get(p);
        long now=p.level().getGameTime();
        double distance=p.distanceToSqr(foe);
        if (mark!=null && now<mark.until) {
            if (!mark.target.equals(foe.getUUID()) || distance>=16 || !e.getSource().is(DamageTypes.PLAYER_ATTACK)) return;
            rivals.remove(p);
            p.getCooldowns().addCooldown(BaneRelics.HELMET.get(),240);
            e.setAmount(e.getAmount()+8);
            p.heal(Math.min(6,foe.getHealth()));
            p.serverLevel().sendParticles(ParticleTypes.SOUL_FIRE_FLAME,foe.getX(),foe.getY()+1,foe.getZ(),38,.45,.7,.45,.1);
            p.playNotifySound(SoundEvents.WARDEN_SONIC_BOOM,SoundSource.PLAYERS,.55f,1.6f);
            p.displayClientMessage(Component.literal("§6Rule of Two   ◆   Life stolen"),true);
        } else if (distance>=16 && foe.getHealth()>e.getAmount()) {
            rivals.put(p,new Challenge(foe.getUUID(),now+120));
            p.playNotifySound(SoundEvents.BEACON_POWER_SELECT,SoundSource.PLAYERS,.75f,.55f);
            signal(p,foe,120);
        }
    }

    private static void signal(ServerPlayer p,Mob m,long ticks) {
        p.serverLevel().sendParticles(p,ParticleTypes.FLAME,true,m.getX(),m.getY()+m.getBbHeight()+.3,m.getZ(),7,.16,.12,.16,.015);
        p.displayClientMessage(Component.literal("§6Rule of Two   §f"+m.getName().getString()+"   §6Melee inside 4m   "+((ticks+19)/20)+"s"),true);
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        var duel=rivals.get(p);
        if (duel==null) return;
        long left=duel.until-p.level().getGameTime();
        if (!wearing(p) || left<=0 || !p.isAlive()) { rivals.remove(p); return; }
        if (left%10!=0) return;
        if (p.serverLevel().getEntity(duel.target) instanceof Mob m && hostile(p,m)) signal(p,m,left);
        else rivals.remove(p);
    }

    private RelicArts() {}
}
