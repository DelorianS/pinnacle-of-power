package com.pinnacle.pop.life;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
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
    private static final Species[] CAPITAL = {Species.VELI_GUIDE, Species.ORRI_BROKER, Species.KESH_COURIER,
            Species.ITHORIAN_BOTANIST, Species.SELN_SURVEYOR, Species.VEYR_NAVIGATOR};
    private static final Species[] MARKET = {Species.KESH_COURIER, Species.SELN_SURVEYOR, Species.VELI_GUIDE,
            Species.ORRI_BROKER, Species.ITHORIAN_BOTANIST, Species.SELN_SURVEYOR};
    private static final Species[] THEED = {Species.ITHORIAN_BOTANIST, Species.VEYR_NAVIGATOR,
            Species.VELI_GUIDE, Species.ORRI_BROKER, Species.ITHORIAN_BOTANIST, Species.KESH_COURIER};
    private static final Species[] STATION = {Species.VEYR_NAVIGATOR, Species.SELN_SURVEYOR, Species.KESH_COURIER};
    private static final Species[] EXPEDITION = {Species.ITHORIAN_BOTANIST, Species.SELN_SURVEYOR};

    private static Species pick(Species[] roster, RandomSource random) {
        return roster[random.nextInt(roster.length)];
    }

    static boolean temperate(ResourceLocation id) {
        // Mustafar has breathable atmosphere in the pack but its surface is active lava.
        if (Species.HABITATS.get(id.toString())==Species.CINDER_NEWT) return false;
        var world = Galaxy.world(id);
        return world!=null && world.oxygen() && world.temperature()>=-5 && world.temperature()<=45;
    }

    private static boolean atrium(BlockPos pos) {
        int x=pos.getX(), z=pos.getZ();
        return Math.hypot(x,z-44)<12 || Math.hypot(x,z+60)<14
                || Math.hypot(x+54,z)<12 || Math.hypot(x-58,z)<13;
    }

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
        boolean naboo = Naboo.WORLD.equals(id);
        boolean ocean = TrialGenerator.KAMINO.equals(id);
        boolean ice = TrialGenerator.ILUM.equals(id);
        boolean home = Level.OVERWORLD.location().equals(id);
        Species nativeKind = Species.HABITATS.get(id.toString());
        boolean habitable = temperate(id);
        if (!city && !naboo && !ocean && !ice && !home && nativeKind==null && !habitable) return;

        var random = level.getRandom();
        for (var player : level.players()) {
            if (player.isSpectator() || !player.isAlive()) continue;
            boolean market = desert && TatooineTowns.inTown(player.blockPosition());
            boolean urban = city || naboo || market || ocean;
            boolean visitors = !urban && !ice && nativeKind==null;
            if (visitors && (!level.isDay() || level.getGameTime()%200!=0
                    || (home && !level.isCloseToVillage(player.blockPosition(),2)))) continue;
            int cap = visitors ? 2 : ocean ? 6 : city ? 14 : urban ? 11 : ice ? 6 : 9;
            if (urban && !ocean && (level.isNight() || level.isRainingAt(player.blockPosition())))
                cap = (cap*2+2)/3; // Reduce new foot traffic without removing anyone in sight.
            var nearby = level.getEntitiesOfClass(Inhabitant.class, player.getBoundingBox().inflate(64,48,64));
            if (nearby.size() >= cap) continue;
            int deck = player.getY() < -35 ? -57 : player.getY() < 34 ? -14 : 85;
            if ((city && Math.abs(player.getY()-deck)>44) || (ocean && Math.abs(player.getY()-96)>18)) continue;
            int remaining = Math.min(cap-nearby.size(), city ? 3 : 2);
            BlockPos group = null;
            Species companion = null;
            // Expeditions are occasional visitors to hospitable surfaces. Never send citizens into vacuum.
            boolean field = visitors || (!urban && !ice && !desert && habitable && level.isDay()
                    && random.nextInt(4)==0 && nearby.stream().noneMatch(e -> e.kind.citizen()));
            for (int i=0; i<(urban ? 22 : 10) && remaining>0; i++) {
                BlockPos at = group == null ? around(player.blockPosition(),random)
                        : group.offset(random.nextInt(9)-4,0,random.nextInt(9)-4);
                if (!level.hasChunksAt(at.offset(-2,0,-2),at.offset(2,0,2))) continue;
                if (city) {
                    at = at.atY(deck);
                    if (com.pinnacle.pop.city.HomePlan.roomAt(at.getX(),deck,at.getZ()) != null) continue;
                } else if (ocean) {
                    if (!atrium(at)) continue;
                    at = at.atY(96);
                } else if (naboo && Math.abs(at.getX())<150 && at.getZ()>-145 && at.getZ()<180) {
                    // Use the public walking planes even under a colonnade. Exclude palace and market roofs.
                    at = at.atY(player.getY()<95 ? 66 : 124);
                } else {
                    at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,at);
                }
                if (Math.abs(player.getY()-at.getY())>42 || !level.isPositionEntityTicking(at)
                        || level.hasNearbyAlivePlayer(at.getX(),at.getY(),at.getZ(),13)) continue;
                boolean town = desert && TatooineTowns.inTown(at);
                if (town && !TatooineTowns.street(level,at.below())) continue;
                if (field && !level.getFluidState(at.below()).isEmpty()) continue;
                if (home && (!level.isVillage(at) || !level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK))) continue;
                if (ice && (!level.getBlockState(at.below()).is(Blocks.SNOW_BLOCK)
                        || (at.getZ()<48 && Math.abs(at.getX())<52))) continue;
                Species kind;
                if (city) kind = pick(CAPITAL,random);
                else if (town) kind = pick(MARKET,random);
                else if (ocean) kind = pick(STATION,random);
                else if (ice) kind = Species.RIME_STRIDER;
                else if (naboo) {
                    String district = Naboo.districtName(at.getX(),at.getY(),at.getZ());
                    kind = switch(district) {
                        case "lakes", "plains" -> Species.CANOPY_VIX;
                        case "quay" -> random.nextBoolean() ? Species.VEYR_NAVIGATOR : pick(THEED,random);
                        default -> pick(THEED,random);
                    };
                } else if (field) kind = companion==null ? pick(EXPEDITION,random) : companion;
                else kind = nativeKind;
                if (kind==null || (group!=null && group.distSqr(at)<4)) continue;
                var mob=place(level,at,kind);
                if (mob!=null) {
                    remaining--;
                    if (ocean) mob.restrictTo(at,7);
                    if (field) companion = kind==Species.SELN_SURVEYOR ? Species.ITHORIAN_BOTANIST : Species.SELN_SURVEYOR;
                    // Group the first two arrivals close enough for a greeting. Leave the third free to roam.
                    group = group==null ? at : null;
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
        // Frozen deserts often have nothing but ice under a dusting of snow.
        boolean drift = kind == Species.RIME_STRIDER && (floor.is(Blocks.ICE)
                || floor.is(Blocks.POWDER_SNOW) || (floor.is(Blocks.SNOW)
                && level.getBlockState(ground.below()).isFaceSturdy(level,ground.below(),Direction.UP)));
        if (!lava && !drift && (!floor.isFaceSturdy(level,ground,Direction.UP) || !floor.getFluidState().isEmpty()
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
