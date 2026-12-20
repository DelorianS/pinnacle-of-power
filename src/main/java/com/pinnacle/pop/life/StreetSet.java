package com.pinnacle.pop.life;

import com.pinnacle.pop.city.Coruscant;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.InteractionHand;

import java.util.EnumSet;

/** Short, spatial performances. Citizens already in conversation or fleeing danger have priority. */
final class StreetSet extends Goal {
    private static final int[][] MELODIES = {
            {7,10,14,-1,17,14,10,5,7,-1,10,12,14,10,5,-1},
            {12,-1,15,19,17,15,12,8,5,8,-1,12,10,8,7,-1}
    };
    private final Inhabitant musician;
    private int next, beat, phrase;
    private long start;

    StreetSet(Inhabitant musician) {
        this.musician = musician;
        setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));
    }

    static boolean below(Inhabitant citizen) {
        return citizen.getY()<0 && Coruscant.CITY.equals(citizen.level().dimension().location());
    }

    @Override public boolean canUse() {
        if (musician.tickCount < next || !below(musician)) return false;
        next = musician.tickCount + 80 + musician.getRandom().nextInt(80);
        // Leave a quiet interval between sets, even on a crowded corner.
        if (musician.level().getGameTime()%480 >= 160) return false;
        if (!musician.freeToListen() || !musician.level().hasNearbyAlivePlayer(
                musician.getX(),musician.getY(),musician.getZ(),19)) return false;
        return musician.level().getEntitiesOfClass(Inhabitant.class,musician.getBoundingBox().inflate(26,5,26),
                other -> other.performing).isEmpty();
    }

    @Override public void start() {
        musician.performing = true;
        musician.getNavigation().stop();
        start = musician.level().getGameTime();
        beat = 0;
        phrase = musician.getRandom().nextInt(MELODIES.length);
    }

    @Override public boolean canContinueToUse() {
        return beat < 32 && musician.freeToListen() && below(musician);
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override public void tick() {
        var level = (ServerLevel)musician.level();
        if (level.getGameTime() < start + beat*6L) return;
        if (beat%8 == 0) {
            musician.wave();
            for (var fan : level.getEntitiesOfClass(Inhabitant.class,musician.getBoundingBox().inflate(7,2,7))) {
                if (fan != musician && fan.kind.citizen() && fan.freeToListen() && fan.hasLineOfSight(musician))
                    fan.listen(musician);
            }
        }
        if (beat%4 == 0) musician.playSound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(),.65f,.85f);
        if (beat%4 == 2) musician.playSound(SoundEvents.NOTE_BLOCK_HAT.value(),.35f,1.15f);
        int note = MELODIES[phrase][beat++%16];
        if (note < 0) return;
        musician.swing(InteractionHand.MAIN_HAND);
        musician.playSound((beat<=16 ? SoundEvents.NOTE_BLOCK_PLING : SoundEvents.NOTE_BLOCK_GUITAR).value(),
                .55f,(float)Math.pow(2,(note-12)/12.0));
        level.sendParticles(ParticleTypes.NOTE,musician.getX(),musician.getEyeY()+.45,musician.getZ(),
                0,note/24.0,0,0,1);
    }

    @Override public void stop() {
        musician.performing = false;
        next = musician.tickCount + 700 + musician.getRandom().nextInt(500);
    }
}
