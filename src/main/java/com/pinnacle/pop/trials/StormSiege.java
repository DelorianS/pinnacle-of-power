package com.pinnacle.pop.trials;

import com.pinnacle.pop.entity.BattleDroid;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.story.Praxis;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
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
    private static SaberDuelist blade;
    private static int time, kills, wave, next, pad;
    private static final Relays relays=new Relays();

    /** After the quota the crew can expose themselves to speed up the last shuttle. */
    static final class Relays {
        private static final BlockPos[] SITES={
                new BlockPos(-14,96,0),new BlockPos(14,96,0),new BlockPos(0,96,-14)};
        private static final String[] CALLS={"WEST","EAST","NORTH"};
        private int first, linked;

        void reset(boolean east) { first=east ? 1 : 0; linked=0; }
        private int index() { return linked<2 ? first^linked : 2; }
        BlockPos target() { return SITES[index()]; }
        boolean complete() { return linked==3; }

        int reach(Vec3 feet,int left) {
            if (complete() || !target().closerToCenterThan(feet,2.5)) return 0;
            linked++;
            return Math.min(200,left-1);
        }

        int tick(ServerLevel level,int left) {
            if (complete()) return left;
            String name=CALLS[index()];
            var at=target();
            double x=at.getX()+.5,z=at.getZ()+.5;
            for (var p:crew) {
                int before=linked;
                int saved=reach(p.position(),left);
                if (linked!=before) {
                    level.sendParticles(ParticleTypes.FLASH,x,97,z,1,0,0,0,0);
                    level.sendParticles(ParticleTypes.END_ROD,x,97,z,40,.8,.5,.8,.2);
                    for (var member:crew) {
                        member.playNotifySound(SoundEvents.BEACON_ACTIVATE,SoundSource.PLAYERS,.8f,.9f+linked*.2f);
                        member.sendSystemMessage(Component.literal("§bEvacuation "+linked+"/3  §f"+p.getScoreboardName()
                                +" linked "+name+"  •  "+
                                (complete() ? "Shuttle cleared for launch" : "Next relay  "+CALLS[index()])));
                    }
                    // A shared tick can trigger one link and can never skip the normal victory checks.
                    return left-saved;
                }
                if (left%10==0) {
                    int metres=(int)Math.ceil(p.position().distanceTo(Vec3.atBottomCenterOf(at)));
                    JediTrials.tip(p,"§bRelay "+(linked+1)+"/3  §fRun to "+CALLS[index()]+"  "+metres+"m   §a−10s");
                }
            }
            if (left%4==0) {
                for (int i=0;i<10;i++) {
                    double a=i*Math.PI*.2+left*.04;
                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,x+2*Math.cos(a),96.18,z+2*Math.sin(a),1,0,0,0,0);
                }
                level.sendParticles(ParticleTypes.END_ROD,x,98,z,12,.16,1.3,.16,.025);
            }
            return left;
        }
    }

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
            relays.reset(p.getRandom().nextBoolean());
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
        if (blade!=null) blade.discard();
        blade=null;
        crew.clear();
        time=0;
    }

    // Keep the eight-droid quota independent of the saber fights. Never stack two duelists.
    private static void board(ServerLevel level) {
        if (blade!=null || (wave!=2 && wave!=4)) return;
        for (int i=0;i<PADS.length;i++) {
            int[] xz=PADS[(pad+i)%PADS.length];
            var at=new BlockPos(xz[0],96,xz[1]);
            var target=crew.stream().filter(p->!p.isCreative())
                    .min(Comparator.comparingDouble(p->p.distanceToSqr(Vec3.atBottomCenterOf(at)))).orElse(null);
            if (target!=null && at.closerToCenterThan(target.position(),4)) continue;
            blade=Praxis.deploy(level,at,wave==2 ? Praxis.Blade.RUNNER : Praxis.Blade.BREAKER,
                    wave==2 ? "Nera" : "Vorr",wave==2 ? 30 : 38,crew::contains,target);
            if (blade==null) continue;
            pad+=i+1; // Start the droids on the next pad, clear of the duelist.
            for (var member:crew) member.sendSystemMessage(Component.literal(wave==2
                    ? "§cRook  /  Praxis on the pad! Two red blades. Keep Nera away from the pilots."
                    : "§cRook  /  Vorr is through the line. Watch his heavy swing!"));
            return;
        }
    }

    private static void deploy(ServerLevel level) {
        wave++;
        board(level);
        int size=Math.min(10-units.size(), 2+Math.min(4,wave)+crew.size()-1) - (blade==null ? 0 : 1);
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
            for (var p:survivors) {
                JediTrials.finish(p,kills);
                if (kills>=8 && relays.complete()) {
                    com.pinnacle.pop.mmo.GalacticLevel.award(p,60);
                    p.sendSystemMessage(Component.literal("§bAll three relays linked. The last transport made it out early."));
                }
            }
            return;
        }
        if (kills>=8) time=relays.tick(level,time);
        if (time%10==0) {
            units.removeIf(d -> {
                if (!d.isAlive()) return true;
                if (d.getY()<90 || d.distanceToSqr(.5,96,.5)>39*39) { d.discard(); return true; }
                return false;
            });
            if (blade!=null && (!blade.isAlive() || blade.level()!=level || blade.getY()<90
                    || blade.distanceToSqr(.5,96,.5)>39*39)) {
                if (blade.isAlive()) blade.discard();
                blade=null;
            }
            if (units.isEmpty() && blade==null && wave>0) next=Math.min(next,45);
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
