package com.pinnacle.pop.life;

import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Daytime flocks share a circuit, with staggered turns and independent wingbeats. */
public final class LakeTern extends PathfinderMob implements GeoEntity {
    private static final RawAnimation FLIGHT=RawAnimation.begin().thenLoop("flight");
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private Vec3 center;
    private double angle, radius;
    private int climb;

    public LakeTern(EntityType<? extends LakeTern> type, Level level) {
        super(type,level);
        setNoGravity(true);
    }

    static void flocks(ServerLevel level) {
        if (!level.isDay() || level.isThundering()) return;
        for (var player:level.players()) {
            if (player.isSpectator() || !player.isAlive() || player.getY()<58) continue;
            int count=level.getEntitiesOfClass(LakeTern.class,player.getBoundingBox().inflate(85)).size();
            if (count>=5) continue;
            var rng=level.random;
            double phase=rng.nextDouble()*Math.PI*2;
            var origin=player.blockPosition().offset(rng.nextInt(35)-17,0,rng.nextInt(35)-17);
            int height=70+rng.nextInt(8);
            // Sample the whole loop, including towers across the water, without loading terrain.
            boolean loaded=true;
            for(int k=0;k<16;k++) {
                double a=phase+k*Math.PI/8;
                int x=origin.getX()+(int)(29*Math.cos(a)), z=origin.getZ()+(int)(21*Math.sin(a));
                if (!level.hasChunkAt(new BlockPos(x,0,z))) { loaded=false; break; }
                height=Math.max(height,level.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z)+7);
            }
            if (!loaded || height>level.getMaxBuildHeight()-10 || height-player.getY()>80) continue;
            int size=Math.min(5-count,3+rng.nextInt(2));
            for(int i=0;i<size;i++) {
                var bird=ModEntities.LAKE_TERN.get().create(level);
                if (bird==null) break;
                bird.beginCircuit(new Vec3(origin.getX(),height+i*.65,origin.getZ()),28+i%2*3,phase-i*.21);
                if (level.noCollision(bird) && level.canSeeSky(bird.blockPosition())) level.addFreshEntity(bird);
            }
        }
    }

    void beginCircuit(Vec3 center,double radius,double phase) {
        this.center=center;
        this.radius=radius;
        angle=phase;
        Vec3 start=point(angle);
        moveTo(start.x,start.y,start.z,0,0);
    }

    private Vec3 point(double a) {
        return center.add(radius*Math.cos(a),2.3*Math.sin(3*a),radius*.74*Math.sin(a));
    }

    @Override protected void customServerAiStep() {
        if (center==null || tickCount%40==0 && (!level().isDay() || level().isThundering()
                || !level().hasNearbyAlivePlayer(getX(),getY(),getZ(),110))) {
            discard();
            return;
        }
        angle+=.013;
        Vec3 target=point(angle+.18);
        if (horizontalCollision || getLastHurtByMob()!=null && tickCount-getLastHurtByMobTimestamp()<15) climb=30;
        if (tickCount%6==0 && level().hasChunkAt(BlockPos.containing(target))) {
            int floor=level().getHeight(Heightmap.Types.MOTION_BLOCKING,Mth.floor(target.x),Mth.floor(target.z));
            if (floor+3>getY()) climb=24;
        }
        if (climb>0) { climb--; target=target.add(0,9,0); }
        Vec3 velocity=getDeltaMovement().lerp(target.subtract(position()).normalize().scale(.4),.16);
        setDeltaMovement(velocity);
        setYRot((float)Math.toDegrees(Math.atan2(-velocity.x,velocity.z)));
        setYHeadRot(getYRot());
        setYBodyRot(getYRot());
    }

    @Override public void travel(Vec3 input) {
        if (isEffectiveAi()) move(MoverType.SELF,getDeltaMovement());
        else super.travel(input);
    }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.PARROT_AMBIENT; }
    @Override protected float getSoundVolume() { return .43f; }
    @Override public float getVoicePitch() { return 1.24f+random.nextFloat()*.28f; }
    @Override public int getAmbientSoundInterval() { return 370; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this,"flight",0,state -> state.setAndContinue(FLIGHT))
                .setAnimationSpeed(.92+(getId()&7)*.025));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
