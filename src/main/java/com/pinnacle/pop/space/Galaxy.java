package com.pinnacle.pop.space;

import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.trials.TrialGenerator;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.pinnacle.pop.Config;
import com.pinnacle.pop.compat.AdAstraCompat;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;

import java.util.*;

/**
 * Every world the starship can reach. Reads the same {@code data/<namespace>/planets/*.json} files as Ad Astra, so
 * worlds from any Ad Astra expansion or data pack show up without code for that expansion. Orbits are folded into
 * the planet they circle: the ship flies from planet to planet.
 */
public final class Galaxy extends SimpleJsonResourceReloadListener {
    public static final ResourceLocation HOME = Level.OVERWORLD.location();
    private static final ResourceLocation HOME_SYSTEM = new ResourceLocation(AdAstraCompat.MODID, "solar_system");

    public record World(ResourceLocation dimension, ResourceLocation system, float gravity, int temperature, boolean oxygen, int tier) {}

    /** One map entry as one player sees it. */
    public record Entry(World world, int fare, int reward, boolean here) {
        public void encode(FriendlyByteBuf b) {
            b.writeResourceLocation(world.dimension); b.writeResourceLocation(world.system);
            b.writeFloat(world.gravity); b.writeVarInt(world.temperature); b.writeBoolean(world.oxygen); b.writeVarInt(world.tier);
            b.writeVarInt(fare); b.writeVarInt(reward); b.writeBoolean(here);
        }
        public static Entry decode(FriendlyByteBuf b) {
            return new Entry(new World(b.readResourceLocation(), b.readResourceLocation(), b.readFloat(), b.readVarInt(),
                    b.readBoolean(), b.readVarInt()), b.readVarInt(), b.readVarInt(), b.readBoolean());
        }
    }

    private static volatile Map<ResourceLocation, World> worlds = Map.of();
    private static volatile Map<ResourceLocation, ResourceLocation> orbits = Map.of();

    public Galaxy() { super(new Gson(), "planets"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        var found = new TreeMap<ResourceLocation, World>();
        var circling = new HashMap<ResourceLocation, ResourceLocation>();
        files.forEach((id, element) -> {
            try {
                var json = GsonHelper.convertToJsonObject(element, "planet");
                // Other mods may keep unrelated files in a "planets" folder.
                if (!json.has("dimension") || !json.has("solar_system")) return;
                var dimension = new ResourceLocation(GsonHelper.getAsString(json, "dimension"));
                if (json.has("orbit")) circling.put(new ResourceLocation(GsonHelper.getAsString(json, "orbit")), dimension);
                found.put(dimension, new World(dimension, new ResourceLocation(GsonHelper.getAsString(json, "solar_system")),
                        GsonHelper.getAsFloat(json, "gravity", 9.807f), GsonHelper.getAsInt(json, "temperature", 15),
                        GsonHelper.getAsBoolean(json, "oxygen", true), Math.max(1, GsonHelper.getAsInt(json, "tier", 1))));
            } catch (RuntimeException ex) {
                org.slf4j.LoggerFactory.getLogger("pinnacleofpower").warn("Skipping unreadable planet {}", id, ex);
            }
        });
        found.keySet().removeAll(circling.keySet());
        found.putIfAbsent(HOME, new World(HOME, HOME_SYSTEM, 9.807f, 15, true, 1));
        worlds = Collections.unmodifiableMap(found);
        orbits = Map.copyOf(circling);
    }

    /** Only charted surface/orbit pairs can share a ticket. Recheck on departure after a data reload. */
    public static World destination(MinecraftServer server, ResourceLocation target) {
        var id = surface(target);
        if (!id.equals(target) && !target.equals(TrialGenerator.ORBITS.get(id))) return null;
        World planet = world(id);
        if (planet == null || !reachable(server).contains(planet)
                || AdAstraCompat.hiddenWorlds().contains(target.toString()) || level(server, target) == null) return null;
        return planet;
    }

    /** Kamino shares the chart region with Naboo but its location is secret. */
    public static boolean publicRoutes(World world) {
        if (world==null || TrialGenerator.KAMINO.equals(world.dimension())) return false;
        if (Bespin.WORLD.equals(world.dimension())) return true;
        return switch (world.system().toString()) {
            case "pinnacleofpower:core_worlds", "pinnacleofpower:mid_rim" -> true;
            default -> false;
        };
    }

    public static World world(ResourceLocation id) { return worlds.get(id); }
    public static ResourceLocation surface(ResourceLocation orbit) { return orbits.getOrDefault(orbit, orbit); }

    public static boolean isOrbit(Level level) { return orbits.containsKey(level.dimension().location()); }

    /** Only follow registered surface/orbit pairs, never guess dimension IDs. */
    public static ServerLevel boundary(ServerLevel from, double altitude) {
        var id = from.dimension().location();
        var surface = orbits.get(id);
        if (surface != null) {
            if (altitude > 48 || AdAstraCompat.hiddenWorlds().contains(surface.toString())) return null;
            return level(from.getServer(), surface);
        }
        if (altitude < from.getMaxBuildHeight() + 32 || AdAstraCompat.hiddenWorlds().contains(id.toString())) return null;
        for (var pair : orbits.entrySet())
            if (pair.getValue().equals(id)) return level(from.getServer(), pair.getKey());
        return null;
    }

    public static ServerLevel level(MinecraftServer server, ResourceLocation id) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    /** Worlds that exist on this server and that the Ad Astra config does not hide. */
    public static List<World> reachable(MinecraftServer server) {
        var hidden = AdAstraCompat.hiddenWorlds();
        return worlds.values().stream().filter(w -> w.dimension.equals(HOME)
                || !hidden.contains(w.dimension.toString()) && level(server, w.dimension) != null).toList();
    }

    /** Home is always free, so nobody can be stranded without credits. */
    public static int fare(Level from, World to) {
        if (to.dimension.equals(HOME)) return 0;
        var id = from.dimension().location();
        var here = worlds.get(orbits.getOrDefault(id, id));
        int base = 40 * to.tier + (here == null || !here.system.equals(to.system) ? 160 : 0);
        return (int) Math.min(Credits.MAX, Math.round(base * Config.FARE_MULT.get()));
    }

    public static int reward(World world) {
        return world.dimension.equals(HOME) ? 0 : (int) Math.round(75 * world.tier * Config.CHART_MULT.get());
    }

    public static boolean freeTravel(ServerPlayer p) {
        return p.getAbilities().instabuild || com.pinnacle.pop.power.Playtest.active(p);
    }

    public static List<Entry> chartFor(ServerPlayer p) {
        return reachable(p.server).stream().map(w -> new Entry(w, freeTravel(p) ? 0 : fare(p.level(), w),
                Credits.charted(p, w.dimension) ? 0 : reward(w), p.level().dimension().location().equals(w.dimension))).toList();
    }
}
