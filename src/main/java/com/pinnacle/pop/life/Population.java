package com.pinnacle.pop.life;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.planet.TatooineTowns;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Only populate simulation chunks near players. No worldgen hooks, LOD entities or forced chunk loads. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class Population {
    private static final Species[] RESIDENTS = {Species.VELI_GUIDE, Species.ORRI_BROKER, Species.KESH_COURIER};

    private static final ResourceLocation BANTHA = ResourceLocation.fromNamespaceAndPath("swplanets","bantha");

    // The planet pack also spawns its own herds, including on top of market canopies.
    @SubscribeEvent public static void bantha(MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL && event.getSpawnType() != MobSpawnType.CHUNK_GENERATION) return;
        if (TatooineTowns.inTown(event.getPos()) && TatooineTowns.WORLD.equals(event.getLevel().getLevel().dimension().location())
                && BANTHA.equals(ForgeRegistries.ENTITY_TYPES.getKey(event.getEntityType()))) event.setResult(Event.Result.DENY);
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || level.getGameTime()%40 != 0 || level.players().isEmpty()
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        var id = level.dimension().location();
        boolean city = Coruscant.CITY.equals(id);
        boolean desert = TatooineTowns.WORLD.equals(id);
        Species nativeKind = Species.HABITATS.get(id.toString());
        if (!city && nativeKind == null) return;

        var random = level.getRandom();
        for (var player : level.players()) {
            if (player.isSpectator() || !player.isAlive()) continue;
            int cap = city ? 14 : 9;
            var nearby = level.getEntitiesOfClass(Inhabitant.class, player.getBoundingBox().inflate(64,48,64));
            if (nearby.size() >= cap) continue;
            int deck = player.getY() < -35 ? -57 : player.getY() < 34 ? -14 : 85;
            if (city && Math.abs(player.getY()-deck)>44) continue;
            int remaining = Math.min(cap-nearby.size(), city ? 3 : 2);
            BlockPos herd = null;
            for (int i=0; i<(city ? 22 : 9) && remaining>0; i++) {
                BlockPos at = herd == null ? around(player.blockPosition(),random)
                        : herd.offset(random.nextInt(11)-5,0,random.nextInt(11)-5);
                if (!level.hasChunksAt(at.offset(-2,0,-2),at.offset(2,0,2))) continue;
                if (city) {
                    at = at.atY(deck);
                } else {
                    at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,at);
                    if (Math.abs(player.getY()-at.getY())>42) continue;
                }
                if (!level.isPositionEntityTicking(at) || level.hasNearbyAlivePlayer(at.getX(),at.getY(),at.getZ(),13)) continue;
                boolean town = desert && TatooineTowns.inTown(at);
                if (town && !TatooineTowns.street(level, at.below())) continue;
                Species kind = city || town ? RESIDENTS[(nearby.size()+i)%RESIDENTS.length] : nativeKind;
                // Nobody wanders into a private home.
                if (city && com.pinnacle.pop.city.HomePlan.roomAt(at.getX(),at.getY(),at.getZ()) != null) continue;
                if (place(level,at,kind) != null) {
                    remaining--;
                    if (!city && !town) herd = at;
                }
            }
        }
    }

    private static BlockPos around(BlockPos origin, RandomSource random) {
        int a = random.nextInt(22) + 16, b = random.nextInt(55)-27;
        if (random.nextBoolean()) a = -a;
        return random.nextBoolean() ? origin.offset(a,0,b) : origin.offset(b,0,a);
    }

    @javax.annotation.Nullable
    public static Inhabitant place(ServerLevel level, BlockPos at, Species kind) {
        if (!level.getWorldBorder().isWithinBounds(at) || level.isOutsideBuildHeight(at)
                || !level.hasChunksAt(at.offset(-2,0,-2),at.offset(2,0,2))) return null;
        var ground = at.below();
        var floor = level.getBlockState(ground);
        boolean lava = kind == Species.CINDER_NEWT && floor.getFluidState().is(net.minecraft.tags.FluidTags.LAVA);
        if (!lava && (!floor.isFaceSturdy(level,ground,Direction.UP) || !floor.getFluidState().isEmpty()
                || !floor.isValidSpawn(level,ground,kind.type()))) return null;
        var box = kind.type().getDimensions().makeBoundingBox(at.getCenter().add(0,-.5,0));
        if (level.containsAnyLiquid(box) || !level.noCollision(box) || !level.isUnobstructed(null,
                net.minecraft.world.phys.shapes.Shapes.create(box))) return null;

        var mob = kind.type().create(level);
        if (mob == null) return null;
        mob.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,level.random.nextFloat()*360,0);
        mob.finalizeSpawn(level,level.getCurrentDifficultyAt(at),MobSpawnType.NATURAL,null,null);
        return level.addFreshEntity(mob) ? mob : null;
    }

    private Population() {}
}
