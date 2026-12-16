package com.pinnacle.pop.client.music;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.LinkedHashSet;

/**
 * Client-side commands ({@code /planetmusic} and {@code /popmusic}) to open the planet music manager,
 * bind YouTube URLs or local audio files per dimension, adjust volume, or stop/replay tracks.
 */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class PlanetMusicCommand {
    private static boolean openGuiNextTick;

    private static final SuggestionProvider<CommandSourceStack> DIM_SUGGESTIONS = (ctx, builder) -> {
        var opts = new LinkedHashSet<String>();
        opts.add("here");
        var mc = Minecraft.getInstance();
        if (mc.level != null) opts.add(mc.level.dimension().location().toString());
        if (mc.getConnection() != null) {
            for (var key : mc.getConnection().levels()) opts.add(key.location().toString());
        }
        opts.addAll(PlanetMusicConfig.allTracks().keySet());
        return SharedSuggestionProvider.suggest(opts, builder);
    };

    private PlanetMusicCommand() {}

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(build("planetmusic"));
        event.getDispatcher().register(build("popmusic"));
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !openGuiNextTick) return;
        openGuiNextTick = false;
        Minecraft.getInstance().setScreen(new PlanetMusicScreen());
    }

    private static LiteralArgumentBuilder<CommandSourceStack> build(String root) {
        return Commands.literal(root)
                .executes(ctx -> {
                    openGuiNextTick = true;
                    return 1;
                })
                .then(Commands.literal("gui").executes(ctx -> {
                    openGuiNextTick = true;
                    return 1;
                }))
                .then(Commands.literal("set")
                        .then(Commands.argument("dimension", StringArgumentType.string()).suggests(DIM_SUGGESTIONS)
                                .then(Commands.argument("source", StringArgumentType.greedyString())
                                        .executes(ctx -> setTrack(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "dimension"),
                                                StringArgumentType.getString(ctx, "source"))))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("dimension", StringArgumentType.string()).suggests(DIM_SUGGESTIONS)
                                .executes(ctx -> removeTrack(ctx.getSource(), StringArgumentType.getString(ctx, "dimension")))))
                .then(Commands.literal("list").executes(ctx -> listTracks(ctx.getSource())))
                .then(Commands.literal("volume")
                        .then(Commands.argument("percent", IntegerArgumentType.integer(0, 100))
                                .executes(ctx -> setVolume(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "percent")))))
                .then(Commands.literal("stop").executes(ctx -> {
                    PlanetMusicPlayer.stop();
                    ctx.getSource().sendSuccess(() -> Component.literal("Stopped planet music.").withStyle(ChatFormatting.AQUA), false);
                    return 1;
                }))
                .then(Commands.literal("replay").executes(ctx -> {
                    PlanetMusicPlayer.replay();
                    ctx.getSource().sendSuccess(() -> Component.literal("Replaying current planet music.").withStyle(ChatFormatting.AQUA), false);
                    return 1;
                }));
    }

    private static String resolveDim(String arg) {
        if ("here".equalsIgnoreCase(arg)) {
            var level = Minecraft.getInstance().level;
            return level == null ? null : level.dimension().location().toString();
        }
        return arg;
    }

    private static int setTrack(CommandSourceStack src, String rawDim, String source) {
        PlanetMusicConfig.ensureLoaded();
        String dim = resolveDim(rawDim);
        if (dim == null || dim.isBlank()) {
            src.sendFailure(Component.literal("No active dimension."));
            return 0;
        }
        String cleanSource = source.trim();
        PlanetMusicConfig.setTrack(dim, cleanSource);
        PlanetMusicConfig.save();
        src.sendSuccess(() -> Component.literal("Set music for " + dim + " -> " + cleanSource)
                .withStyle(ChatFormatting.GREEN), false);
        var mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.dimension().location().toString().equals(dim)) {
            PlanetMusicPlayer.replay();
        } else {
            YouTubeAudioFetcher.resolveAsync(cleanSource, null, null);
        }
        return 1;
    }

    private static int removeTrack(CommandSourceStack src, String rawDim) {
        PlanetMusicConfig.ensureLoaded();
        String dim = resolveDim(rawDim);
        if (dim == null || !PlanetMusicConfig.removeTrack(dim)) {
            src.sendFailure(Component.literal("No custom track configured for " + (dim == null ? rawDim : dim)));
            return 0;
        }
        PlanetMusicConfig.save();
        PlanetMusicPlayer.reloadCurrent();
        src.sendSuccess(() -> Component.literal("Removed custom music for " + dim).withStyle(ChatFormatting.YELLOW), false);
        return 1;
    }

    private static int listTracks(CommandSourceStack src) {
        PlanetMusicConfig.ensureLoaded();
        var map = PlanetMusicConfig.allTracks();
        if (map.isEmpty()) {
            src.sendSuccess(() -> Component.literal("No planet music configured. Use /planetmusic or /planetmusic set <dimension> <url>.")
                    .withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        src.sendSuccess(() -> Component.literal("Planet Music (" + Math.round(PlanetMusicConfig.volume() * 100) + "% volume):")
                .withStyle(ChatFormatting.AQUA), false);
        for (var entry : map.entrySet()) {
            String status = YouTubeAudioFetcher.status(entry.getValue());
            src.sendSuccess(() -> Component.literal(" • " + entry.getKey() + " -> " + entry.getValue() + " [" + status + "]")
                    .withStyle(ChatFormatting.WHITE), false);
        }
        return map.size();
    }

    private static int setVolume(CommandSourceStack src, int percent) {
        PlanetMusicConfig.ensureLoaded();
        PlanetMusicConfig.setVolume(percent / 100f);
        PlanetMusicConfig.save();
        src.sendSuccess(() -> Component.literal("Planet music volume set to " + percent + "%")
                .withStyle(ChatFormatting.GREEN), false);
        return 1;
    }
}
