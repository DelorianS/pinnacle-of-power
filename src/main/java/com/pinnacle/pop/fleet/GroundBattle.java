package com.pinnacle.pop.fleet;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.entity.BattleDroid;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.EnumMap;
import java.util.Map;

/** Two shared battlefields. Campaign cooldowns survive a restart, in-flight event entities do not. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class GroundBattle extends SavedData {
    public static final String UNIT = "pop_incursion";
    private static final int MANUAL_GRACE = 20 * 180;
    private static final int AUTO_GRACE = 20 * 900;
    private static final int WATCH_SECONDS = 300;

    enum Site {
        SKYPORT(Coruscant.CITY, Coruscant.PORT, "Coruscant \u00b7 Republic Skyport"),
        THEED(Naboo.WORLD, Naboo.PORT, "Naboo \u00b7 Royal Landing Plaza");

        final ResourceLocation id;
        final BlockPos port;
        final String name;

        Site(ResourceLocation id, BlockPos port, String name) {
            this.id = id;
            this.port = port;
            this.name = name;
        }

        boolean nearby(ServerPlayer p) {
            return p.isAlive() && !p.isSpectator() && p.level().dimension().location().equals(id)
                    && p.blockPosition().closerThan(port, 48) && Math.abs(p.getY()-port.getY()) < 16;
        }

        static Site at(ResourceLocation id) {
            for (Site site : values()) if (site.id.equals(id)) return site;
            return null;
        }
    }

    private final Map<Site, Incursion> raids = new EnumMap<>(Site.class);
    private final Map<Site, Long> last = new EnumMap<>(Site.class);
    private final Map<Site, Integer> presence = new EnumMap<>(Site.class);

    static GroundBattle get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(GroundBattle::load, GroundBattle::new, "pop_defences");
    }

    static GroundBattle load(CompoundTag tag) {
        var data = new GroundBattle();
        for (var site : Site.values()) if (tag.contains(site.name())) data.last.put(site, tag.getLong(site.name()));
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        last.forEach((site, time) -> tag.putLong(site.name(), time));
        return tag;
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("venator")
                .then(Commands.literal("front").executes(c -> status(c.getSource().getPlayerOrException())))
                .then(Commands.literal("deploy").executes(c -> deploy(c.getSource().getPlayerOrException())))
                .then(Commands.literal("extract").executes(c -> extract(c.getSource().getPlayerOrException()))));
    }

    static Component link(String title, String command) {
        return Component.literal("[" + title + "]").withStyle(s -> s.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }

    private static int reject(ServerPlayer p, String reason) {
        p.sendSystemMessage(Component.literal(reason).withStyle(ChatFormatting.YELLOW));
        return 0;
    }

    private long cooldown(Site site, long now, int grace) {
        return Math.max(0, last.getOrDefault(site, -1L * grace) + grace - now);
    }

    public static int status(ServerPlayer p) {
        var data = get(p.server);
        long now = p.server.overworld().getGameTime();
        var orbit = FleetCommand.surfaceForDrop(p);
        for (Site site : Site.values()) {
            var raid = data.raids.get(site);
            long seconds = (data.cooldown(site, now, MANUAL_GRACE) + 19) / 20;
            String state = raid != null ? raid.report() : seconds > 0 ? "Regrouping \u00b7 " + seconds + "s" : "Ready for deployment";
            var line = Component.literal(site.name + "   " + site.port.toShortString() + "\n")
                    .withStyle(ChatFormatting.GOLD).append(Component.literal(state + "  ").withStyle(ChatFormatting.WHITE));
            boolean available = raid == null ? seconds == 0 : raid.available(p);
            if (available && (site.id.equals(orbit) || site.nearby(p))) line.append(link("Deploy", "/venator deploy"));
            p.sendSystemMessage(line);
        }
        if (FleetCommand.awaitingExtraction(p)) p.sendSystemMessage(link("Return from landing zone", "/venator extract"));
        else p.sendSystemMessage(Component.literal("Deploy from the port on foot or from your Venator in matching orbit."));
        return 1;
    }

    private static int extract(ServerPlayer p) {
        Site site = Site.at(p.level().dimension().location());
        if (site == null || !site.nearby(p) || p.isPassenger() || !p.blockPosition().closerThan(site.port, 16))
            return reject(p, "Return on foot to within 16 blocks of the landing zone. Use /venator front for coordinates.");
        return FleetCommand.recoverDrop(p);
    }

    public static int deploy(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator() || p.isPassenger()) return reject(p, "Dismount before deploying.");
        boolean aboard = p.level().dimension().location().equals(FleetCommand.DECK);
        var id = aboard ? FleetCommand.surfaceForDrop(p) : p.level().dimension().location();
        if (id == null) return reject(p, "Only the captain can deploy. Leave the helm first.");
        Site site = Site.at(id);
        if (site == null || Galaxy.destination(p.server, id) == null)
            return reject(p, "Choose Naboo or Coruscant for ground operations.");
        if (!aboard && !site.nearby(p)) return reject(p, "Move within 48 blocks of " + site.name + " at " + site.port.toShortString());
        var level = Galaxy.level(p.server, id);
        if (level == null || level.getDifficulty() == Difficulty.PEACEFUL)
            return reject(p, "Ground operations require Easy, Normal or Hard difficulty.");
        var data = get(p.server);
        long now = p.server.overworld().getGameTime();
        var raid = data.raids.get(site);
        if (raid == null) {
            long wait = data.cooldown(site, now, MANUAL_GRACE);
            if (wait > 0) return reject(p, "Regrouping. Next deployment in " + ((wait + 19) / 20) + "s.");
            raid = new Incursion(site, level);
        }
        if (!raid.available(p)) return reject(p, "Two squads per defence. Each commander may deploy one.");
        if (!level.getWorldBorder().isWithinBounds(site.port)) return reject(p, "Port outside the world border.");
        // Warm only the destination plaza and the start of the descent on departure from orbit.
        if (aboard) for (int x : new int[]{-10, 10}) for (int z : new int[]{-10, 10})
            level.getChunkAt(site.port.offset(x, 0, z));

        for (int dx : new int[]{-6, 6, 0}) {
            BlockPos landing = site.port.offset(dx, 0, 3);
            BlockPos arrival = landing.south(5);
            if (raid.busy(landing) || !safe(level, landing) || (aboard && !safe(level, arrival))) continue;
            if (aboard) level.getChunkAt(landing.offset(4, 0, 16));
            var ship = TroopTransport.dispatch(level, landing);
            if (ship == null) continue;
            ship.getPersistentData().putBoolean(UNIT, true);
            if (aboard && !FleetCommand.dropCaptain(p, level, arrival)) {
                ship.discard();
                return reject(p, "Landing interrupted. Try again from the bridge.");
            }
            raid.inbound(p, ship, landing);
            if (!data.raids.containsKey(site)) data.start(raid, now);
            p.sendSystemMessage(Component.literal("Transport inbound \u00b7 ").withStyle(ChatFormatting.AQUA)
                    .append(Component.literal("Hold the port through all three waves.").withStyle(ChatFormatting.WHITE)));
            if (aboard) p.sendSystemMessage(link("Extract from the landing zone", "/venator extract"));
            return 1;
        }
        return reject(p, "Landing zone obstructed. Clear the centre of the pad and the approach above it.");
    }

    static boolean safe(ServerLevel level, BlockPos feet) {
        return level.hasChunkAt(feet) && level.getWorldBorder().isWithinBounds(feet)
                && level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                && level.isEmptyBlock(feet) && level.isEmptyBlock(feet.above())
                && level.getEntitiesOfClass(Entity.class, new AABB(feet).expandTowards(0, 1, 0), e -> e.isAlive() && e.isPickable()).isEmpty();
    }

    private void mark(Site site, long now) {
        presence.remove(site);
        last.put(site, now);
        setDirty();
    }

    private void start(Incursion raid, long now) {
        raids.put(raid.site, raid);
        mark(raid.site, now);
        raid.alert();
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.getServer().getTickCount() % 10 != 0) return;
        var server = e.getServer();
        get(server).update(server);
    }

    void update(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (Site site : Site.values()) {
            var raid = raids.get(site);
            if (raid != null) {
                if (raid.tick()) {
                    raids.remove(site);
                    mark(site, now);
                }
                continue;
            }
            if (server.getTickCount() % 20 != 0 || cooldown(site, now, AUTO_GRACE) > 0) continue;
            var level = Galaxy.level(server, site.id);
            if (level == null || level.getDifficulty() == Difficulty.PEACEFUL
                    || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
                    || level.players().stream().noneMatch(p -> site.nearby(p) && !p.isCreative() && !p.isPassenger())) {
                presence.remove(site);
            } else if (presence.merge(site, 1, Integer::sum) >= WATCH_SECONDS) {
                start(new Incursion(site, level), now);
            }
        }
    }

    // Restarting or unloading cannot strand an autonomous squad on a quiet planet.
    @SubscribeEvent public static void loadEntity(EntityJoinLevelEvent event) {
        var entity = event.getEntity();
        if (event.loadedFromDisk() && (entity instanceof BattleDroid || entity instanceof FieldClone || entity instanceof TroopTransport)
                && entity.getPersistentData().getBoolean(UNIT)) event.setCanceled(true);
    }

    @SubscribeEvent public static void protectCivilians(LivingAttackEvent event) {
        if (event.getSource().getEntity() instanceof BattleDroid d && d.getPersistentData().getBoolean(UNIT)
                && !(event.getEntity() instanceof Player)
                && !(event.getEntity() instanceof FieldClone)) event.setCanceled(true);
    }
}
