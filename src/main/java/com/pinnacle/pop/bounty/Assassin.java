package com.pinnacle.pop.bounty;

import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.util.Fx;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** A single contract. Cover breaks the sight line, and the hunter searches the last known position. */
public final class Assassin extends Monster {
    private static final DustParticleOptions GREEN=new DustParticleOptions(new Vector3f(.36f,1,.08f),.8f);
    private int ready, lost, shots, nextDart;
    private Vec3 lastSeen, aim;

    public Assassin(EntityType<? extends Assassin> type,Level level) {
        super(type,level);
        xpReward=18;
        setItemSlot(EquipmentSlot.MAINHAND,Arsenal.WESTAR34_BLASTER.get().getDefaultInstance());
        setDropChance(EquipmentSlot.MAINHAND,0);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,36).add(Attributes.ARMOR,6)
                .add(Attributes.MOVEMENT_SPEED,.31).add(Attributes.FOLLOW_RANGE,48);
    }

    @Override protected void registerGoals() { goalSelector.addGoal(0,new FloatGoal(this)); }

    void hunt(ServerPlayer p,boolean sensed) {
        setTarget(p);
        lastSeen=p.position();
        ready=tickCount+(sensed ? 80 : 35);
        setAggressive(true);
    }

    @Override public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel) || !isAlive() || isNoAi()) return;
        if (!(getTarget() instanceof ServerPlayer p) || p.level()!=level() || !Ambush.vulnerable(p)
                || tickCount>1800 || distanceToSqr(p)>64*64) {
            discard();
            return;
        }
        stalk(p);
    }

    void stalk(ServerPlayer p) {
        boolean visible=hasLineOfSight(p);
        if (!visible) {
            aim=null;
            shots=0;
            if (++lost>=200) { discard(); return; }
            if (tickCount%10==0) navigation.moveTo(lastSeen.x,lastSeen.y,lastSeen.z,1.18);
            return;
        }
        lost=0;
        lastSeen=p.position();
        getLookControl().setLookAt(p,55,45);
        double d=distanceToSqr(p);
        if (aim==null && tickCount%12==0 && shots==0) {
            if (d>18*18) navigation.moveTo(p,1.16);
            else if (d<7*7) {
                var away=DefaultRandomPos.getPosAway(this,8,3,lastSeen);
                if (away!=null) navigation.moveTo(away.x,away.y,away.z,1.25);
            } else if (navigation.isDone()) {
                var side=lastSeen.subtract(position()).cross(new Vec3(0,1,0)).normalize();
                var flank=position().add(side.scale(random.nextBoolean()?4:-4));
                navigation.moveTo(flank.x,flank.y,flank.z,1.05);
            }
        }
        if (d>26*26) { aim=null; shots=0; return; }
        Vec3 muzzle=getEyePosition().add(0,-.14,0);
        if (aim!=null && tickCount%3==0) Fx.line((ServerLevel) level(),GREEN,muzzle,aim,.55);
        if (tickCount<ready) return;
        if (aim!=null) {
            swing(InteractionHand.MAIN_HAND);
            PlasmaBolt.fire(this,aim.subtract(muzzle).normalize(),0,0x92FF25,2,1.65f,0,Arsenal.LANCE.get(),0)
                    .getPersistentData().putBoolean("VenomDart",true);
            aim=null;
            nextDart=tickCount+260;
            ready=tickCount+30;
        } else if (shots==0 && tickCount>=nextDart && !HunterToxin.infected(p)) {
            navigation.stop();
            aim=p.getBoundingBox().getCenter();
            playSound(Arsenal.CHARGE.get(),1,1.45f);
            ready=tickCount+16;
        } else {
            if (shots==0) shots=3;
            swing(InteractionHand.MAIN_HAND);
            PlasmaBolt.fire(this,p.getBoundingBox().getCenter().subtract(muzzle).normalize(),0,
                    PlasmaBolt.SCARLET,4,1.65f,2,Arsenal.WESTAR34_SHOT.get(),0);
            ready=tickCount+(--shots==0 ? 48 : 6);
        }
    }

    public void dartHit(ServerPlayer p) {
        if (getTarget()==p && isAlive() && Ambush.vulnerable(p)) HunterToxin.infect(p);
    }
}
