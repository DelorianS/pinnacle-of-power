package com.pinnacle.pop.trials;

import com.pinnacle.pop.entity.BattleDroid;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.*;

/** One shared defence on the landing pad. Only signed-up crews and their kills count. */
final class StormSiege {
    private static final int DURATION=20*90;
    private static final String UNIT="pinnacle_trial_droid";
    private static final int[][] PADS={{-12,-12},{12,-12},{0,-17},{17,0},{-17,0},{12,12},{-12,12},{0,17}};
    private static final Set<ServerPlayer> crew=new HashSet<>();
    private static final Set<BattleDroid> units=new HashSet<>();
    private static int time, kills, wave, next, pad;

    static boolean fighting(ServerPlayer p) { return crew.contains(p); }
    static int score(ServerPlayer p) { return fighting(p) ? kills : 0; }
    static int seconds(ServerPlayer p) { return fighting(p) ? (time+19)/20 : 0; }
    static int wave(ServerPlayer p) { return fighting(p) ? wave : 0; }

    static void join(ServerPlayer p) {
        if (p.level().getDifficulty()==Difficulty.PEACEFUL) {
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Kamino is quiet. The defence requires Easy, Normal or Hard difficulty."));
            return;
        }
        if (!crew.isEmpty() && (time < DURATION-400 || kills>=8)) {
            JediTrials.tip(p,"Next defence opens in "+((time+19)/20)+"s");
            return;
        }
        if (crew.isEmpty()) {
            kills=wave=pad=0;
            time=DURATION;
            next=60;
        }
        crew.add(p);
        p.playNotifySound(SoundEvents.BEACON_ACTIVATE,SoundSource.PLAYERS,1,.8f);
        JediTrials.tip(p,"Defend the central pad together. Stay within 38 blocks.");
    }

    static void leave(ServerPlayer p) {
        if (crew.remove(p) && crew.isEmpty()) clear();
    }

    private static void clear() {
        for (var d:units) if (d.isAlive()) d.discard();
        units.clear();
        crew.clear();
        time=0;
    }

    private static void deploy(ServerLevel level) {
        wave++;
        int size=Math.min(10-units.size(), 2+Math.min(4,wave)+crew.size()-1);
        for (int i=0; i<size; i++) {
            int[] xz=PADS[pad++ % PADS.length];
            var d=ModEntities.B1.get().create(level);
            if (d==null) continue;
            BlockPos at=new BlockPos(xz[0],96,xz[1]);
            d.moveTo(at.getX()+.5,96,at.getZ()+.5,0,0);
            if (!level.noCollision(d) || level.getBlockState(at.below()).isAir()) continue;
            d.getPersistentData().putBoolean(UNIT,true);
            d.finalizeSpawn(level,level.getCurrentDifficultyAt(at),MobSpawnType.EVENT,null,null);
            d.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND,0);
            if (!level.addFreshEntity(d)) continue;
            units.add(d);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,d.getX(),97,d.getZ(),20,.44,.9,.44,.1);
        }
        for (var p:crew) p.playNotifySound(SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.HOSTILE,1.4f,.62f);
        next=20*13;
    }

    @SubscribeEvent public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || crew.isEmpty()) return;
        var level=Galaxy.level(event.getServer(),TrialGenerator.KAMINO);
        if (level==null || level.getDifficulty()==Difficulty.PEACEFUL) { clear(); return; }
        crew.removeIf(p -> !p.isAlive() || p.level()!=level || p.isSpectator() || p.isPassenger()
                || p.distanceToSqr(.5,96,.5)>38*38 || p.getY()<89 || p.getY()>108);
        if (crew.isEmpty()) { clear(); return; }
        if (--time<=0) {
            var survivors=List.copyOf(crew);
            clear();
            for (var p:survivors) JediTrials.finish(p,kills);
            return;
        }
        if (time%10==0) {
            units.removeIf(d -> {
                if (!d.isAlive()) return true;
                if (d.getY()<90 || d.distanceToSqr(.5,96,.5)>39*39) { d.discard(); return true; }
                return false;
            });
            if (units.isEmpty() && wave>0) next=Math.min(next,45);
        }
        if (--next<=0 && units.size()<9 && time>80) deploy(level);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST) public void kill(LivingDeathEvent event) {
        if (event.getEntity() instanceof BattleDroid d && units.remove(d)
                && (crew.contains(event.getSource().getEntity()) || crew.contains(d.getKillCredit()))) kills++;
    }

    // Never load an orphaned wave after a crash, restart or chunk eviction.
    @SubscribeEvent public void load(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() && e.getEntity() instanceof BattleDroid d && d.getPersistentData().getBoolean(UNIT)) e.setCanceled(true);
    }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) leave(p);
    }
    @SubscribeEvent public void stop(ServerStoppedEvent e) { clear(); }
}
