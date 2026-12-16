package com.pinnacle.pop.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;

import static com.mojang.brigadier.arguments.IntegerArgumentType.getInteger;
import static com.mojang.brigadier.arguments.IntegerArgumentType.integer;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** One server-thread job. Load existing chunks normally and generate missing terrain with the level generator. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class PlanetGeneration {
    private static final TicketType<ChunkPos> TICKET = TicketType.create("pop_seedgen",
            Comparator.comparingLong(ChunkPos::toLong));
    private static PlanetGeneration active;

    private final ServerLevel level;
    private final int minX, minZ, width;
    private int done;
    private ChunkPos current;
    private int waitingTicks;

    private PlanetGeneration(ServerLevel level, int x, int z, int radius) {
        this.level = level;
        minX = (x >> 4) - radius;
        minZ = (z >> 4) - radius;
        width = radius * 2 + 1;
    }

    static LiteralArgumentBuilder<CommandSourceStack> branch() {
        return literal("seedgen")
                .then(literal("status").executes(c -> report(c.getSource(), false)))
                .then(literal("cancel").executes(c -> report(c.getSource(), true)))
                .then(argument("planet", DimensionArgument.dimension())
                        .then(argument("x", integer(-29999984, 29999983))
                        .then(argument("z", integer(-29999984, 29999983))
                        .then(argument("radiusChunks", integer(0, 32))
                                .executes(c -> start(c.getSource(), DimensionArgument.getDimension(c, "planet"),
                                        getInteger(c, "x"), getInteger(c, "z"), getInteger(c, "radiusChunks")))))));
    }

    private static int start(CommandSourceStack source, ServerLevel level, int x, int z, int radius) {
        if (active != null) {
            source.sendFailure(Component.literal("A job is running. Use /pop seedgen status or cancel."));
            return 0;
        }
        if (Galaxy.world(level.dimension().location()) == null) {
            source.sendFailure(Component.literal("Choose a planet surface from the starship chart."));
            return 0;
        }
        var job = new PlanetGeneration(level, x, z, radius);
        var border = level.getWorldBorder();
        if (!border.isWithinBounds(job.pos(0).getWorldPosition())
                || !border.isWithinBounds(job.pos(job.total() - 1).getWorldPosition().offset(15, 0, 15))) {
            source.sendFailure(Component.literal("The requested square crosses the world border."));
            return 0;
        }
        active = job;
        return report(source, false);
    }

    private int total() { return width * width; }

    private ChunkPos pos(int index) {
        return new ChunkPos(minX + index % width, minZ + index / width);
    }

    private String progress() {
        return level.dimension().location() + " centered on chunk " + pos(total() / 2)
                + " | " + done + "/" + total() + " chunks ready";
    }

    private static int report(CommandSourceStack source, boolean cancel) {
        if (active == null) {
            source.sendFailure(Component.literal("No planet generation job running."));
            return 0;
        }
        String message = (cancel ? "Cancelled " : "Generating ") + active.progress();
        if (cancel) stop();
        source.sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    private void release() {
        if (current != null) {
            level.getChunkSource().removeRegionTicket(TICKET, current, 0, current);
            current = null;
            waitingTicks = 0;
        }
    }

    private static void stop() {
        if (active != null) active.release();
        active = null;
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { stop(); }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || active == null) return;
        var job = active;
        try {
            // getChunkFuture waits synchronously when called from the server thread.
            // Let the FULL ticket schedule generation and only poll for readiness here.
            var cache = job.level.getChunkSource();
            if (job.current != null) {
                if (cache.getChunkNow(job.current.x, job.current.z) == null) {
                    if (++job.waitingTicks < 1200) return;
                    throw new IllegalStateException("Timed out waiting for planet terrain");
                }
                job.release();
                if (++job.done == job.total()) {
                    event.getServer().createCommandSourceStack().sendSuccess(
                            () -> Component.literal("Completed " + job.progress()), true);
                    stop();
                    return;
                }
            }
            var pos = job.pos(job.done);
            job.current = pos;
            cache.addRegionTicket(TICKET, pos, 0, pos);
        } catch (RuntimeException ex) {
            org.slf4j.LoggerFactory.getLogger(PlanetGeneration.class).error("Generation failed at " + job.current, ex);
            event.getServer().createCommandSourceStack().sendSuccess(
                    () -> Component.literal("Generation failed. " + job.progress()), true);
            stop();
        }
    }
}
