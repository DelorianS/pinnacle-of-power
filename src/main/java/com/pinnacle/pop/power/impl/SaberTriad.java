package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.bounty.BountyActor;
import com.pinnacle.pop.entity.SaberOrbit;
import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.SkillTree;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.util.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;

public final class SaberTriad extends Power {
    public SaberTriad() { super("force_saber_triad", 48, 400, 0xFFE59AFF); }

    public boolean meetsLevel(Player p) {
        return GalacticLevel.at(GalacticLevel.total(p)).level() >= 25;
    }

    @Override public boolean cast(ServerPlayer p, ServerLevel level) {
        if (!SkillTree.isUnlocked(p,this) || !p.isAlive() || p.isSpectator() || p.level()!=level) return false;
        var tag = p.getPersistentData();
        if (tag.hasUUID(id) && level.getEntity(tag.getUUID(id)) instanceof SaberOrbit active && active.ownedBy(p))
            return false;
        var orbit = ModEntities.SABER_ORBIT.get().create(level);
        if (orbit == null) return false;
        orbit.start(p);
        if (!level.addFreshEntity(orbit)) return false;
        tag.putUUID(id,orbit.getUUID());
        Fx.soundVar(level,p.position(),Sabers.IGNITE.get(),1,.82f);
        return true;
    }

    public boolean inReach(ServerPlayer p, LivingEntity foe) {
        if (foe.level()!=p.level() || foe.isRemoved() || p.distanceToSqr(foe)>144) return false;
        // A contract target fights without a vanilla mob target. Spare anyone in binders.
        boolean hostile=foe instanceof BountyActor mark
                ? mark.ownedBy(p) && mark.isAggressive() && !mark.restrained() && isValidTarget(p,mark)
                : isForceThreat(p,foe);
        return hostile && p.hasLineOfSight(foe);
    }

    /** Prefer the crosshair, then the nearest threat. Each cut gets a fresh decision. */
    public LivingEntity choose(ServerPlayer p) {
        Vec3 eye=p.getEyePosition(), end=eye.add(p.getLookAngle().scale(12));
        return p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(12),e -> inReach(p,e))
                .stream().min(Comparator.comparingDouble(e -> p.distanceToSqr(e)
                        + (e.getBoundingBox().inflate(.35).clip(eye,end).isPresent() ? 0 : 150))).orElse(null);
    }

    public float damage(ServerPlayer p, LivingEntity foe) {
        return dmg((7 + SkillTree.rank(p,this)) * (foe instanceof Player ? .5 : 1));
    }
}
