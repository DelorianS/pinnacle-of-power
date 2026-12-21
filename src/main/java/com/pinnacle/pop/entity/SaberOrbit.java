package com.pinnacle.pop.entity;

import com.pinnacle.pop.combat.BladeGuard;
import com.pinnacle.pop.power.Powers;
import com.pinnacle.pop.power.SkillTree;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.util.Fx;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** One short-lived formation. The three blades are projections, never inventory stacks. */
public final class SaberOrbit extends Entity {
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(SaberOrbit.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> CUT = SynchedEntityData.defineId(SaberOrbit.class, EntityDataSerializers.COMPOUND_TAG);
    private static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(.82f,.21f,1),.85f);
    public static final int BEAT=16, IMPACT=10, START=10, END=START+6*BEAT;
    private ServerPlayer owner;
    private LivingEntity victim;
    private Vec3 mark, floor;

    public SaberOrbit(EntityType<? extends SaberOrbit> type, Level level) {
        super(type,level);
        noPhysics=true;
        noCulling=true;
    }

    @Override protected void defineSynchedData() {
        entityData.define(OWNER,-1);
        entityData.define(CUT,new CompoundTag());
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}

    public void start(ServerPlayer player) {
        owner=player;
        entityData.set(OWNER,player.getId());
        setPos(player.position());
    }
    public boolean ownedBy(ServerPlayer p) { return owner==p && !isRemoved(); }
    public Entity caster() { return level().getEntity(entityData.get(OWNER)); }
    public CompoundTag cut() { return entityData.get(CUT); }

    @Override public void remove(RemovalReason reason) {
        if (owner!=null) {
            var data=owner.getPersistentData();
            String key=Powers.SABER_TRIAD.id;
            if (data.hasUUID(key) && getUUID().equals(data.getUUID(key))) data.remove(key);
        }
        super.remove(reason);
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        var art=Powers.SABER_TRIAD;
        if (owner==null || owner.isRemoved() || owner.level()!=level || !owner.isAlive() || owner.isSpectator()
                || tickCount>=END || !SkillTree.isUnlocked(owner,art) || com.pinnacle.pop.law.Police.detained(owner)) {
            discard();
            return;
        }
        setPos(owner.position());
        if (tickCount<START) return;
        int phase=(tickCount-START)%BEAT;
        if (phase==0) {
            victim=art.choose(owner);
            if (victim==null) return;
            mark=victim.getBoundingBox().getCenter();
            floor=victim.position();
            var tag=new CompoundTag();
            tag.putLong("at",level.getGameTime());
            tag.putInt("blade",(tickCount-START)/BEAT%3);
            tag.putDouble("x",mark.x);
            tag.putDouble("y",mark.y);
            tag.putDouble("z",mark.z);
            entityData.set(CUT,tag);
            Fx.soundVar(level,mark,Sabers.SURGE.get(),.7f,1.4f);
        }
        if (victim==null) return;
        if (phase<IMPACT && phase%2==0) Fx.ring(level,VIOLET,floor,1.2-.07*phase,18,.09);
        if (phase==IMPACT) {
            strike(level);
            victim=null;
        }
    }

    private void strike(ServerLevel level) {
        var art=Powers.SABER_TRIAD;
        Vec3 eye=owner.getEyePosition();
        if (!art.inReach(owner,victim) || victim.getBoundingBox().distanceToSqr(mark)>.8*.8
                || level.clip(new ClipContext(eye,mark,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this))
                        .getType()!=HitResult.Type.MISS) return;
        Vec3 incoming=eye.subtract(victim.getEyePosition()).normalize();
        if (victim instanceof ServerPlayer defender) {
            int result=BladeGuard.remoteCut(defender,incoming);
            if (result==2) {
                Fx.line(level,VIOLET,mark,eye,.25);
                discard();
            }
            if (result!=0) return;
        }
        if (victim.hurt(damageSources().thrown(this,owner),art.damage(owner,victim))) {
            Fx.ring(level,VIOLET,mark,.44,14,0);
            Fx.soundVar(level,mark,Sabers.CLASH.get(),.82f,1.2f);
        }
    }
}
