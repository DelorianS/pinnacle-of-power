package com.pinnacle.pop.geonosis;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A single encounter on the sand. Only the cooldown survives an empty arena or server restart. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class Petranaki extends SavedData {
    static final int FLOOR = GeonosisColumn.GROUND_Y + 1;
    static final int RESPAWN = 5 * 60 * 20;
    private static final AABB BOWL = new AABB(-39, FLOOR-5, -29, 40, FLOOR+13, 30);
    private long readyAt;

    static Petranaki load(CompoundTag tag) {
        var data = new Petranaki();
        data.readyAt = tag.getLong("ReadyAt");
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        tag.putLong("ReadyAt", readyAt);
        return tag;
    }

    static Petranaki get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Petranaki::load, Petranaki::new, "pop_petranaki");
    }

    static boolean inside(Entity e) {
        double x = (e.getX()-.5)/34, z = (e.getZ()-.5)/24;
        return x*x + z*z < 1 && e.getY() >= FLOOR-1 && e.getY() < FLOOR+7;
    }

    static boolean fighter(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isCreative() && !p.isPassenger() && inside(p);
    }

    void defeated(long now) {
        readyAt = now + RESPAWN;
        setDirty();
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel world)
                || !Geonosis.WORLD.equals(world.dimension().location()) || world.getGameTime()%20 != 0
                || world.getDifficulty() == Difficulty.PEACEFUL || world.players().isEmpty()) return;
        get(world).watch(world, world.getGameTime());
    }

    void watch(ServerLevel world, long now) {
        var players = world.getPlayers(Petranaki::fighter);
        if (players.isEmpty()) return;
        if (now < readyAt) {
            long seconds = (readyAt-now+19)/20;
            if (seconds%15 == 0 || seconds <= 5) {
                for (var p : players) p.displayClientMessage(Component.translatable("message.pinnacleofpower.acklay.return",
                        seconds).withStyle(ChatFormatting.GOLD), true);
            }
            return;
        }
        if (!world.getEntitiesOfClass(Acklay.class, BOWL).isEmpty()) return;
        // Avoid the three pillars and never materialise directly on a player.
        var beast = ModEntities.ACKLAY.get().create(world);
        if (beast == null) return;
        var p = players.get(0);
        double side = p.getX() > .5 ? -20 : 20;
        for (double x : new double[]{side,-side,0}) for (double z : new double[]{-10,10}) {
            beast.moveTo(x+.5, FLOOR, z+.5, 0, 0);
            if (!world.hasChunkAt(beast.blockPosition()) || !world.noCollision(beast)
                    || !world.getBlockState(beast.blockPosition().below()).isSolid()
                    || players.stream().anyMatch(other -> beast.distanceToSqr(other) < 64)) continue;
            beast.face(p);
            if (world.addFreshEntity(beast)) beast.begin(Acklay.Move.ROAR);
            return;
        }
    }
}
