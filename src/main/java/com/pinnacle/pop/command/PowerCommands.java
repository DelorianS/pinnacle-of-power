package com.pinnacle.pop.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import com.pinnacle.pop.power.Powers;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/** Admin commands ({@code /pop} and {@code /power}) for inspecting and modifying Mana and cooldowns. */
public class PowerCommands {
    private static final DynamicCommandExceptionType UNKNOWN_POWER = new DynamicCommandExceptionType(
            id -> Component.literal("Unknown power: " + id));

    private static final SuggestionProvider<CommandSourceStack> POWER_SUGGESTIONS = (ctx, builder) -> {
        List<String> opts = new ArrayList<>(Powers.count() + 1);
        opts.add("all");
        for (Power p : Powers.all()) opts.add(p.id);
        return SharedSuggestionProvider.suggest(opts, builder);
    };

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent e) {
        CommandDispatcher<CommandSourceStack> d = e.getDispatcher();
        d.register(buildRoot("pop"));
        d.register(buildRoot("power"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildRoot(String name) {
        return Commands.literal(name)
                .requires(src -> src.hasPermission(2))
                .then(buildManaBranch())
                .then(buildCooldownBranch());
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildManaBranch() {
        return Commands.literal("mana")
                .then(Commands.literal("get")
                        .executes(ctx -> getMana(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> getMana(ctx.getSource(), EntityArgument.getPlayer(ctx, "target")))))
                .then(Commands.literal("fill")
                        .executes(ctx -> fillMana(ctx.getSource(), selfList(ctx)))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> fillMana(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets")))))
                .then(Commands.literal("set")
                        .then(Commands.argument("amount", FloatArgumentType.floatArg(0f))
                                .executes(ctx -> setMana(ctx.getSource(), selfList(ctx), FloatArgumentType.getFloat(ctx, "amount")))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> setMana(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"),
                                                FloatArgumentType.getFloat(ctx, "amount"))))))
                .then(Commands.literal("add")
                        .then(Commands.argument("amount", FloatArgumentType.floatArg())
                                .executes(ctx -> addMana(ctx.getSource(), selfList(ctx), FloatArgumentType.getFloat(ctx, "amount")))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> addMana(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"),
                                                FloatArgumentType.getFloat(ctx, "amount"))))))
                .then(Commands.literal("max")
                        .then(Commands.literal("reset")
                                .executes(ctx -> resetMaxMana(ctx.getSource(), selfList(ctx)))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> resetMaxMana(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets")))))
                        .then(Commands.argument("amount", FloatArgumentType.floatArg(1f, 100000f))
                                .executes(ctx -> setMaxMana(ctx.getSource(), selfList(ctx), FloatArgumentType.getFloat(ctx, "amount")))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> setMaxMana(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"),
                                                FloatArgumentType.getFloat(ctx, "amount"))))))
                .then(Commands.literal("regen")
                        .then(Commands.literal("reset")
                                .executes(ctx -> resetRegen(ctx.getSource(), selfList(ctx)))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> resetRegen(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets")))))
                        .then(Commands.argument("perSecond", FloatArgumentType.floatArg(0f, 10000f))
                                .executes(ctx -> setRegen(ctx.getSource(), selfList(ctx), FloatArgumentType.getFloat(ctx, "perSecond")))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> setRegen(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"),
                                                FloatArgumentType.getFloat(ctx, "perSecond"))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildCooldownBranch() {
        return Commands.literal("cooldown")
                .then(Commands.literal("get")
                        .executes(ctx -> getCooldowns(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> getCooldowns(ctx.getSource(), EntityArgument.getPlayer(ctx, "target")))))
                .then(Commands.literal("clear")
                        .executes(ctx -> clearCooldown(ctx.getSource(), selfList(ctx), "all"))
                        .then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_SUGGESTIONS)
                                .executes(ctx -> clearCooldown(ctx.getSource(), selfList(ctx), StringArgumentType.getString(ctx, "power")))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> clearCooldown(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"),
                                                StringArgumentType.getString(ctx, "power"))))))
                .then(Commands.literal("set")
                        .then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_SUGGESTIONS)
                                .then(Commands.argument("seconds", FloatArgumentType.floatArg(0f, 3600f))
                                        .executes(ctx -> setCooldown(ctx.getSource(), selfList(ctx),
                                                StringArgumentType.getString(ctx, "power"), FloatArgumentType.getFloat(ctx, "seconds")))
                                        .then(Commands.argument("targets", EntityArgument.players())
                                                .executes(ctx -> setCooldown(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"),
                                                        StringArgumentType.getString(ctx, "power"), FloatArgumentType.getFloat(ctx, "seconds")))))))
                .then(Commands.literal("multiplier")
                        .then(Commands.literal("reset")
                                .executes(ctx -> resetCooldownMult(ctx.getSource(), selfList(ctx)))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> resetCooldownMult(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets")))))
                        .then(Commands.argument("value", FloatArgumentType.floatArg(0f, 100f))
                                .executes(ctx -> setCooldownMult(ctx.getSource(), selfList(ctx), FloatArgumentType.getFloat(ctx, "value")))
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> setCooldownMult(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"),
                                                FloatArgumentType.getFloat(ctx, "value"))))));
    }

    // ------------------------------------------------------------------ mana handlers

    private static int getMana(CommandSourceStack src, ServerPlayer target) {
        float mana = PowerData.mana(target);
        float max = PowerData.maxMana(target);
        float perSec = PowerData.manaRegen(target) * 20f;
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "%s Mana: %.1f / %.1f (%.2f/s)", target.getName().getString(), mana, max, perSec)), false);
        return 1;
    }

    private static int fillMana(CommandSourceStack src, Collection<ServerPlayer> targets) {
        for (ServerPlayer p : targets) {
            PowerData.setMana(p, PowerData.maxMana(p));
            PowerManager.sync(p);
        }
        src.sendSuccess(() -> Component.literal("Filled Mana for " + targets.size() + " player(s)"), true);
        return targets.size();
    }

    private static int setMana(CommandSourceStack src, Collection<ServerPlayer> targets, float amount) {
        for (ServerPlayer p : targets) {
            PowerData.setMana(p, amount);
            PowerManager.sync(p);
        }
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Set Mana to %.1f for %d player(s)", amount, targets.size())), true);
        return targets.size();
    }

    private static int addMana(CommandSourceStack src, Collection<ServerPlayer> targets, float amount) {
        for (ServerPlayer p : targets) {
            PowerData.addMana(p, amount);
            PowerManager.sync(p);
        }
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Added %.1f Mana for %d player(s)", amount, targets.size())), true);
        return targets.size();
    }

    private static int setMaxMana(CommandSourceStack src, Collection<ServerPlayer> targets, float max) {
        for (ServerPlayer p : targets) {
            PowerData.setMaxMana(p, max);
            PowerManager.sync(p);
        }
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Set Max Mana to %.1f for %d player(s)", max, targets.size())), true);
        return targets.size();
    }

    private static int resetMaxMana(CommandSourceStack src, Collection<ServerPlayer> targets) {
        for (ServerPlayer p : targets) {
            PowerData.clearMaxMana(p);
            PowerManager.sync(p);
        }
        src.sendSuccess(() -> Component.literal("Reset Max Mana for " + targets.size() + " player(s)"), true);
        return targets.size();
    }

    private static int setRegen(CommandSourceStack src, Collection<ServerPlayer> targets, float perSecond) {
        float perTick = perSecond / 20f;
        for (ServerPlayer p : targets) {
            PowerData.setManaRegen(p, perTick);
            PowerManager.sync(p);
        }
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Set Mana regen to %.2f/s for %d player(s)", perSecond, targets.size())), true);
        return targets.size();
    }

    private static int resetRegen(CommandSourceStack src, Collection<ServerPlayer> targets) {
        for (ServerPlayer p : targets) {
            PowerData.clearManaRegen(p);
            PowerManager.sync(p);
        }
        src.sendSuccess(() -> Component.literal("Reset Mana regen for " + targets.size() + " player(s)"), true);
        return targets.size();
    }

    // ------------------------------------------------------------------ cooldown handlers

    private static int getCooldowns(CommandSourceStack src, ServerPlayer target) {
        List<String> active = new ArrayList<>();
        for (Power p : Powers.all()) {
            int left = PowerData.cooldownLeft(target, p);
            if (left > 0) active.add(String.format(Locale.ROOT, "%s=%.1fs", p.id, left / 20f));
        }
        float mult = PowerData.cooldownMult(target);
        String summary = active.isEmpty() ? "none" : String.join(", ", active);
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "%s Cooldowns (mult %.2fx): %s", target.getName().getString(), mult, summary)), false);
        return 1;
    }

    private static int clearCooldown(CommandSourceStack src, Collection<ServerPlayer> targets, String powerArg) throws CommandSyntaxException {
        boolean all = "all".equalsIgnoreCase(powerArg);
        Power specific = all ? null : requirePower(powerArg);
        for (ServerPlayer p : targets) {
            if (all) PowerData.clearAllCooldowns(p);
            else PowerData.clearCooldown(p, specific);
            PowerManager.sync(p);
        }
        src.sendSuccess(() -> Component.literal("Cleared cooldown (" + (all ? "all" : specific.id) + ") for " + targets.size() + " player(s)"), true);
        return targets.size();
    }

    private static int setCooldown(CommandSourceStack src, Collection<ServerPlayer> targets, String powerArg, float seconds) throws CommandSyntaxException {
        boolean all = "all".equalsIgnoreCase(powerArg);
        Power specific = all ? null : requirePower(powerArg);
        int ticks = Math.max(0, Math.round(seconds * 20f));
        for (ServerPlayer p : targets) {
            if (all) {
                for (Power pw : Powers.all()) PowerData.setCooldown(p, pw, ticks);
            } else {
                PowerData.setCooldown(p, specific, ticks);
            }
            PowerManager.sync(p);
        }
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Set cooldown (%s) to %.1fs for %d player(s)", all ? "all" : specific.id, seconds, targets.size())), true);
        return targets.size();
    }

    private static int setCooldownMult(CommandSourceStack src, Collection<ServerPlayer> targets, float value) {
        for (ServerPlayer p : targets) {
            PowerData.setCooldownMult(p, value);
            PowerManager.sync(p);
        }
        src.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Set cooldown multiplier to %.2fx for %d player(s)", value, targets.size())), true);
        return targets.size();
    }

    private static int resetCooldownMult(CommandSourceStack src, Collection<ServerPlayer> targets) {
        for (ServerPlayer p : targets) {
            PowerData.clearCooldownMult(p);
            PowerManager.sync(p);
        }
        src.sendSuccess(() -> Component.literal("Reset cooldown multiplier for " + targets.size() + " player(s)"), true);
        return targets.size();
    }

    // ------------------------------------------------------------------ helpers

    private static Collection<ServerPlayer> selfList(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return List.of(ctx.getSource().getPlayerOrException());
    }

    private static Power requirePower(String id) throws CommandSyntaxException {
        Power p = Powers.byId(id);
        if (p == null) throw UNKNOWN_POWER.create(id);
        return p;
    }
}
