package com.pinnacle.pop.life;

import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.trials.TrialGenerator;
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
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Only populate simulation chunks near players. No worldgen hooks, LOD entities or forced chunk loads. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class Population {
    private static final Species[] CAPITAL = {Species.VELI_GUIDE, Species.ORRI_BROKER, Species.KESH_COURIER,
            Species.ITHORIAN_BOTANIST, Species.SELN_SURVEYOR, Species.VEYR_NAVIGATOR,
            Species.RODIAN_MECHANIC, Species.DUROS_PILOT, Species.AQUALISH_STEVEDORE};
    private static final Species[] DOCKS = {Species.VEYR_NAVIGATOR, Species.AQUALISH_STEVEDORE,
            Species.DUROS_PILOT, Species.RODIAN_MECHANIC};
    private static final Species[] THEED = {Species.ITHORIAN_BOTANIST, Species.VEYR_NAVIGATOR,
            Species.VELI_GUIDE, Species.ORRI_BROKER, Species.ITHORIAN_BOTANIST, Species.KESH_COURIER,
            Species.DUROS_PILOT, Species.RODIAN_MECHANIC};
    private static final Species[] EXPEDITION = {Species.ITHORIAN_BOTANIST, Species.SELN_SURVEYOR};

    private static Species pick(Species[] roster, RandomSource random) {
        return roster[random.nextInt(roster.length)];
    }

    static boolean citizensAllowed(ResourceLocation id) {
        return TatooineTowns.WORLD.equals(id) || Galaxy.publicRoutes(Galaxy.world(id));
    }

    static boolean temperate(ResourceLocation id) {
        // Mustafar has breathable atmosphere in the pack but its surface is active lava.
        if (Species.HABITATS.get(id.toString())==Species.CINDER_NEWT) return false;
        var world = Galaxy.world(id);
        return world!=null && world.oxygen() && world.temperature()>=-5 && world.temperature()<=45;
    }

    public static boolean blockAmbient(Level level,MobSpawnType reason) {
        return level.dimension()!=Level.OVERWORLD && (reason==MobSpawnType.NATURAL
                || reason==MobSpawnType.CHUNK_GENERATION || reason==MobSpawnType.PATROL);
    }

    @SubscribeEvent public static void placement(MobSpawnEvent.SpawnPlacementCheck e) {
        if (blockAmbient(e.getLevel().getLevel(),e.getSpawnType())) e.setResult(Event.Result.DENY);
    }

    // Special spawners such as phantoms may skip the placement check.
    @SubscribeEvent public static void finalizeSpawn(MobSpawnEvent.FinalizeSpawn e) {
        if (blockAmbient(e.getLevel().getLevel(),e.getSpawnType())) e.setSpawnCancelled(true);
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || level.getGameTime()%40 != 0 || level.players().isEmpty()
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        var id = level.dimension().location();
        boolean city = Coruscant.CITY.equals(id);
        boolean desert = TatooineTowns.WORLD.equals(id);
        boolean naboo = Naboo.WORLD.equals(id);
        if (naboo && level.getGameTime()%120==0) LakeTern.flocks(level);
        boolean ice = TrialGenerator.ILUM.equals(id);
        Species nativeKind = Species.HABITATS.get(id.toString());
        boolean habitable = Galaxy.publicRoutes(Galaxy.world(id)) && temperate(id);
        if (!city && !naboo && !ice && nativeKind==null && !habitable) return;

        var random = level.getRandom();
        for (var player : level.players()) {
            if (player.isSpectator() || !player.isAlive()) continue;
            boolean urban = city || naboo || Bespin.WORLD.equals(id) || desert && TatooineTowns.inTown(player.blockPosition());
            boolean visitors = !urban && !ice && nativeKind==null;
            if (visitors && (!level.isDay() || level.getGameTime()%200!=0)) continue;
            int cap = visitors ? 2 : city ? 14 : urban ? 11 : ice ? 6 : 9;
            boolean lower = city && player.getY()<34;
            if (lower) cap = level.isNight() ? 20 : 16;
            if (urban && !lower && (level.isNight() || level.isRainingAt(player.blockPosition())))
                cap = (cap*2+2)/3; // Reduce new foot traffic without removing anyone in sight.
            var nearby = level.getEntitiesOfClass(Inhabitant.class, player.getBoundingBox().inflate(64,city ? 22 : 48,64));
            if (nearby.size() >= cap) continue;
            int deck = player.getY() < -35 ? -57 : player.getY() < 34 ? -14 : 85;
            if (city && Math.abs(player.getY()-deck)>44) continue;
            boolean needsCourier = lower && nearby.stream().noneMatch(m -> m.kind == Species.KESH_COURIER);
            boolean needsMusic = lower && nearby.stream().noneMatch(m -> m.kind == Species.VEYR_NAVIGATOR);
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
                } else if (Bespin.WORLD.equals(id)) {
                    at = at.atY(Bespin.STREET);
                    if (Math.hypot(at.getX(),at.getZ())>508) continue;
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
                if (ice && (!level.getBlockState(at.below()).is(Blocks.SNOW_BLOCK)
                        || (at.getZ()<48 && Math.abs(at.getX())<52))) continue;
                Species kind;
                if (needsCourier) kind = Species.KESH_COURIER;
                else if (needsMusic) kind = Species.VEYR_NAVIGATOR;
                else if (city || town || Bespin.WORLD.equals(id)) {
                    boolean port = (city && deck==85) || Bespin.WORLD.equals(id);
                    kind = pick(port && random.nextInt(3)==0 ? DOCKS : CAPITAL,random);
                } else if (ice) kind = Species.RIME_STRIDER;
                else if (naboo) {
                    String district = Naboo.districtName(at.getX(),at.getY(),at.getZ());
                    kind = switch(district) {
                        case "lakes", "plains" -> Species.CANOPY_VIX;
                        case "quay" -> pick(random.nextBoolean() ? DOCKS : THEED,random);
                        default -> pick(THEED,random);
                    };
                } else if (field) kind = companion==null ? pick(EXPEDITION,random) : companion;
                else kind = nativeKind;
                if (kind==null || (group!=null && group.distSqr(at)<4)) continue;
                var mob=place(level,at,kind);
                if (mob!=null) {
                    remaining--;
                    if (kind == Species.KESH_COURIER) needsCourier = false;
                    if (kind == Species.VEYR_NAVIGATOR) needsMusic = false;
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
        if (kind.citizen() && !citizensAllowed(level.dimension().location())) return null;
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
        mob.finalizeSpawn(level,level.getCurrentDifficultyAt(at),MobSpawnType.EVENT,null,null);
        return level.addFreshEntity(mob) ? mob : null;
    }

    private Population() {}
}
