package com.pinnacle.pop.naboo;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.animal.Dolphin;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.animal.TropicalFish;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Schools follow players' diving depth, including in previously visited lakes. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class LakeLife {
    private static final int SURFACE = NabooColumn.SEA_Y;
    private static final BlockPos[] SCHOOL = {
            BlockPos.ZERO, new BlockPos(-2, 0, 1), new BlockPos(1, 1, 1), new BlockPos(2, 0, -1),
            new BlockPos(-1, -1, -1), new BlockPos(0, 0, 2), new BlockPos(-2, 1, 0)
    };

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || !Naboo.WORLD.equals(level.dimension().location()) || level.getGameTime() % 40 != 13
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        for (var player : level.players()) {
            if (player.isSpectator() || !player.isAlive() || player.getY() > SURFACE + 26 || player.getY() < -20) continue;
            populate(level, player.blockPosition());
        }
    }

    private static void populate(ServerLevel level, BlockPos player) {
        boolean basin = Naboo.inLake(player.getX(), player.getZ());
        int y = Math.min(player.getY(), SURFACE - 2);
        // Recount after each player so groups arriving together share the same allowance.
        var nearby = level.getEntitiesOfClass(WaterAnimal.class, new AABB(player.atY(y)).inflate(45, 26, 45));
        int room = (basin ? 30 : 18) - nearby.size();
        if (room <= 0) return;
        int squid = 0, dolphins = 0;
        for (var animal : nearby) {
            if (animal instanceof Squid) squid++;
            if (animal instanceof Dolphin) dolphins++;
        }

        var random = level.random;
        for (int attempt = 0; attempt < 14; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            int range = 16 + random.nextInt(17);
            int height = Mth.clamp(y + random.nextInt(21) - 12, 0, SURFACE - 2);
            var at = player.atY(height).offset((int)(range * Math.cos(angle)), 0, (int)(range * Math.sin(angle)));
            if (!openWater(level, at) || !source(level, at.east()) || !source(level, at.west())
                    || !source(level, at.north()) || !source(level, at.south())) continue;

            boolean deep = height < SURFACE - 12;
            EntityType<? extends WaterAnimal> kind;
            int count;
            if (dolphins == 0 && height >= SURFACE - 6 && random.nextInt(6) == 0) {
                kind = EntityType.DOLPHIN;
                count = 1 + random.nextInt(2);
            } else if (squid < 4 && (deep && squid == 0 && !nearby.isEmpty() || random.nextInt(5) == 0)) {
                kind = deep || level.isNight() ? EntityType.GLOW_SQUID : EntityType.SQUID;
                count = Math.min(4 - squid, 2 + random.nextInt(2));
            } else {
                kind = !deep && random.nextInt(3) == 0 ? EntityType.SALMON : EntityType.TROPICAL_FISH;
                count = 5 + random.nextInt(3);
            }
            if (school(level, at, kind, Math.min(room, count)) > 0) return;
        }
    }

    static int school(ServerLevel level, BlockPos center, EntityType<? extends WaterAnimal> kind, int limit) {
        // Passing the leader's spawn data on gives fish real follow AI and matching colours.
        SpawnGroupData group = null;
        int added = 0;
        float heading = level.random.nextFloat() * 360;
        boolean glitter = center.getY() < SURFACE - 12 && level.random.nextBoolean();
        for (BlockPos offset : SCHOOL) {
            if (added >= limit) break;
            var at = center.offset(offset);
            if (!openWater(level, at) || kind == EntityType.DOLPHIN && !canSurface(level, at)) continue;
            var animal = kind.create(level);
            if (animal == null) break;
            animal.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, heading, 0);
            if (!level.noCollision(animal)) continue;
            limit = Math.min(limit, animal.getMaxSpawnClusterSize());
            group = ForgeEventFactory.onFinalizeSpawn(animal, level, level.getCurrentDifficultyAt(at),
                    MobSpawnType.EVENT, group, null);
            if (glitter && animal instanceof TropicalFish fish) fish.setVariant(TropicalFish.Pattern.GLITTER);
            if (!level.addFreshEntity(animal)) break;
            added++;
        }
        return added;
    }

    private static boolean openWater(ServerLevel level, BlockPos at) {
        return level.isPositionEntityTicking(at) && level.getWorldBorder().isWithinBounds(at)
                && level.hasChunksAt(at.getX() - 2, at.getZ() - 2, at.getX() + 2, at.getZ() + 2)
                && source(level, at) && source(level, at.above()) && source(level, at.below())
                && !level.hasNearbyAlivePlayer(at.getX() + .5, at.getY(), at.getZ() + .5, 12);
    }

    private static boolean source(ServerLevel level, BlockPos at) {
        var state = level.getBlockState(at);
        return state.is(Blocks.WATER) && state.getFluidState().isSource();
    }

    private static boolean canSurface(ServerLevel level, BlockPos at) {
        for (int y = at.getY() + 2; y <= SURFACE; y++) if (!source(level, at.atY(y))) return false;
        var air = at.atY(SURFACE + 1);
        return level.isEmptyBlock(air) && level.canSeeSky(air);
    }

    private LakeLife() {}
}
