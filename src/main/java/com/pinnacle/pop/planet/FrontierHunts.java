package com.pinnacle.pop.planet;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.TuskenRaider;
import com.pinnacle.pop.exile.ExileWorlds;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class FrontierHunts extends SavedData {
    private final CompoundTag deadlines;
    private FrontierHunts(CompoundTag tag) { deadlines=tag; }
    @Override public CompoundTag save(CompoundTag tag) { return tag.merge(deadlines); }

    // A stable, seed-dependent choice per 5 x 10 region, including negative coordinates.
    static ChunkPos den(long seed,int regionX,int regionZ) {
        long hash=Mth.getSeed(regionX,(int)(seed^(seed>>>32)),regionZ)^seed;
        int slot=Math.floorMod(hash,50);
        return new ChunkPos(regionX*5+slot%5,regionZ*10+slot/5);
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || level.getGameTime()%80!=0 || level.getDifficulty()==Difficulty.PEACEFUL
                || level.players().isEmpty() || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        boolean hounds=level.dimension()==ExileWorlds.MORABAND;
        boolean rancors=level.dimension()==ExileWorlds.DATHOMIR;
        if (!hounds && !rancors && (!TatooineTowns.WORLD.equals(level.dimension().location()) || !level.isNight())) return;
        var hunts=level.getDataStorage().computeIfAbsent(FrontierHunts::new,
                ()->new FrontierHunts(new CompoundTag()),"pop_frontier_hunts");
        if (level.getGameTime()%1200==0) {
            for (String key:java.util.List.copyOf(hunts.deadlines.getAllKeys()))
                if (hunts.deadlines.getLong(key)<=level.getGameTime()) {
                    hunts.deadlines.remove(key);
                    hunts.setDirty();
                }
        }
        for (var p:level.players()) {
            if (!p.isAlive() || p.isSpectator() || p.isCreative() || p.isPassenger() || !level.canSeeSky(p.blockPosition())) continue;
            if (hounds) hunts.predator(level,p,ModEntities.ASH_HOUND.get(),SoundEvents.WOLF_HOWL);
            else if (rancors) hunts.predator(level,p,ModEntities.RANCOR.get(),SoundEvents.RAVAGER_ROAR);
            else if (level.random.nextInt(10)==0) hunts.patrol(level,p);
        }
    }

    private <T extends Mob> void predator(ServerLevel level,ServerPlayer p,EntityType<T> type,SoundEvent call) {
        boolean forest=level.dimension()==ExileWorlds.DATHOMIR;
        var chunk=p.chunkPosition();
        for (int i=Math.floorDiv(chunk.x-4,5);i<=Math.floorDiv(chunk.x+4,5);i++)
            for (int k=Math.floorDiv(chunk.z-4,10);k<=Math.floorDiv(chunk.z+4,10);k++) {
                var home=den(level.getSeed(),i,k);
                String key=Long.toString(home.toLong());
                if (deadlines.getLong(key)>level.getGameTime()) continue;
                var center=home.getMiddleBlockPosition(p.getBlockY());
                if (!center.closerThan(p.blockPosition(),65) || Math.abs(center.getX())<32 && Math.abs(center.getZ()-20)<56) continue;
                if (forest && Math.abs(center.getX())<56 && Math.abs(center.getZ()-12)<68) continue;
                if (!level.hasChunkAt(center) || !level.getEntities(type,
                        new net.minecraft.world.phys.AABB(center).inflate(48),Mob::isAlive).isEmpty()) continue;
                // Try the flanks too. The middle of a canyon chunk can be a narrow rock spine.
                var beast=type.create(level);
                for (int dx=-4;dx<=4;dx+=4) for (int dz=-4;dz<=4;dz+=4) {
                    var at=surface(level,p,center.offset(dx,0,dz));
                    if (at==null) continue;
                    if (forest) {
                        // Heightmaps also pick the giant fungi. Keep rancors on the forest floor.
                        var floor=level.getBlockState(at.below());
                        if (!floor.is(Blocks.CRIMSON_NYLIUM) && !floor.is(Blocks.WARPED_NYLIUM)) continue;
                    }
                    if (place(level,beast,at)) {
                        deadlines.putLong(key,level.getGameTime()+24000);
                        setDirty();
                        beast.playSound(call,3,.58f);
                        return;
                    }
                }
            }
    }

    private static boolean shelter(BlockPos at) {
        return TatooineTowns.reserved(at,8) || TatooineTowns.airfield(at,8);
    }

    private void patrol(ServerLevel level,ServerPlayer p) {
        String key=p.getStringUUID();
        if (deadlines.getLong(key)>level.getGameTime() || shelter(p.blockPosition())
                || !level.getEntitiesOfClass(TuskenRaider.class,p.getBoundingBox().inflate(64)).isEmpty()) return;
        float angle=level.random.nextFloat()*Mth.TWO_PI;
        int count=level.getDifficulty()==Difficulty.HARD?3:2;
        for (int n=0;n<count;n++,angle+=.24f) {
            var pos=p.blockPosition().offset(Math.round(30*Mth.cos(angle)),0,Math.round(30*Mth.sin(angle)));
            if (shelter(pos)) continue;
            var at=surface(level,p,pos);
            if (at==null) continue;
            var raider=ModEntities.TUSKEN.get().create(level);
            if (place(level,raider,at)) {
                raider.restrictTo(at,42);
                if (raider.hasLineOfSight(p)) raider.setTarget(p);
                deadlines.putLong(key,level.getGameTime()+3600);
                setDirty();
            }
        }
    }

    private static BlockPos surface(ServerLevel level,ServerPlayer p,BlockPos pos) {
        if (!level.hasChunksAt(pos.offset(-2,0,-2),pos.offset(2,0,2))) return null;
        var at=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos);
        if (!level.isPositionEntityTicking(at) || !level.getWorldBorder().isWithinBounds(at)
                || Math.abs(at.getY()-p.getY())>12 || level.hasNearbyAlivePlayer(at.getX(),at.getY(),at.getZ(),23)
                || !level.getBlockState(at.below()).isFaceSturdy(level,at.below(),Direction.UP)) return null;
        return at;
    }

    private static boolean place(ServerLevel level,Mob mob,BlockPos at) {
        if (mob==null) return false;
        mob.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,level.random.nextFloat()*360,0);
        return level.noCollision(mob) && !level.containsAnyLiquid(mob.getBoundingBox()) && level.addFreshEntity(mob);
    }
}
