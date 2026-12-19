package com.pinnacle.pop.space;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.pinnacle.pop.Config;
import com.pinnacle.pop.net.CreditsPacket;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.power.PowerData;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.Collection;

/** Player balances, bounties, charted worlds and the {@code /credits} command. The server owns every change. */
public final class Credits {
    public static final int MAX = 999_999_999;
    private static final String BALANCE = "credits", CHARTED = "charted_worlds";

    public static int get(Player p) { return PowerData.root(p).getInt(BALANCE); }

    public static void set(ServerPlayer p, int amount) {
        PowerData.root(p).putInt(BALANCE, Mth.clamp(amount, 0, MAX));
        sync(p);
    }

    /** Adds credits and returns how many fitted under {@link #MAX}. */
    public static int add(ServerPlayer p, int amount) {
        int added = Math.min(Math.max(0, amount), MAX - get(p));
        if (added > 0) set(p, get(p) + added);
        return added;
    }

    /** Takes the whole amount or nothing. */
    public static boolean spend(ServerPlayer p, int amount) {
        if (amount < 0 || get(p) < amount) return false;
        if (amount > 0) set(p, get(p) - amount);
        return true;
    }

    public static boolean charted(Player p, ResourceLocation world) {
        return PowerData.root(p).getCompound(CHARTED).getBoolean(world.toString());
    }

    /** Marks a world as visited. True only the first time. */
    public static boolean chart(Player p, ResourceLocation world) {
        if (charted(p, world)) return false;
        CompoundTag root = PowerData.root(p), seen = root.getCompound(CHARTED);
        seen.putBoolean(world.toString(), true);
        root.put(CHARTED, seen);
        return true;
    }

    public static void sync(ServerPlayer p) {
        if (p.connection != null) Network.CH.send(PacketDistributor.PLAYER.with(() -> p), new CreditsPacket(get(p)));
    }

    public static Component amount(int credits) {
        return Component.translatable("credits.pinnacleofpower.amount", String.format("%,d", credits)).withStyle(ChatFormatting.GOLD);
    }

    /** Tougher hostiles pay more. Spawner mobs pay nothing, so farms cannot print money. */
    public static int bounty(LivingEntity victim) {
        if (!(victim instanceof Enemy) || victim instanceof Mob mob && mob.getSpawnType() == MobSpawnType.SPAWNER) return 0;
        return (int) Math.round(Mth.clamp(victim.getMaxHealth() * .25, 2, 250) * Config.BOUNTY_MULT.get());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onKill(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        int raw = bounty(e.getEntity());
        int scaled = raw > 0 ? Math.round(raw * com.pinnacle.pop.mmo.GalacticProfile.creditMultiplier(p, com.pinnacle.pop.mmo.GalacticFaction.BOUNTY_GUILD)) : 0;
        int paid = add(p, scaled);
        if (paid > 0) p.displayClientMessage(Component.literal("+").withStyle(ChatFormatting.GOLD).append(amount(paid)), true);
    }

    @SubscribeEvent
    public void onClone(PlayerEvent.Clone e) {
        var old = PowerData.root(e.getOriginal());
        var fresh = PowerData.root(e.getEntity());
        fresh.putInt(BALANCE, old.getInt(BALANCE));
        fresh.put(CHARTED, old.getCompound(CHARTED).copy());
    }

    @SubscribeEvent public void onLogin(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) sync(p); }
    @SubscribeEvent public void onRespawn(PlayerEvent.PlayerRespawnEvent e) { if (e.getEntity() instanceof ServerPlayer p) sync(p); }
    @SubscribeEvent public void onReload(AddReloadListenerEvent e) { e.addListener(new Galaxy()); }

    @SubscribeEvent
    public void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("credits")
                .executes(ctx -> {
                    var p = ctx.getSource().getPlayerOrException();
                    ctx.getSource().sendSuccess(() -> Component.translatable("credits.pinnacleofpower.balance", amount(get(p))), false);
                    return get(p);
                })
                .then(Commands.literal("pay").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, MAX))
                                .executes(ctx -> pay(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), IntegerArgumentType.getInteger(ctx, "amount"))))))
                .then(Commands.literal("add").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("players", EntityArgument.players())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, MAX))
                                        .executes(ctx -> grant(ctx.getSource(), EntityArgument.getPlayers(ctx, "players"), IntegerArgumentType.getInteger(ctx, "amount"), true)))))
                .then(Commands.literal("set").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("players", EntityArgument.players())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(0, MAX))
                                        .executes(ctx -> grant(ctx.getSource(), EntityArgument.getPlayers(ctx, "players"), IntegerArgumentType.getInteger(ctx, "amount"), false))))));
    }

    private static int pay(CommandSourceStack src, ServerPlayer to, int amount) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var from = src.getPlayerOrException();
        if (from == to || MAX - get(to) < amount || !spend(from, amount)) {
            src.sendFailure(Component.translatable("credits.pinnacleofpower.pay_failed"));
            return 0;
        }
        add(to, amount);
        src.sendSuccess(() -> Component.translatable("credits.pinnacleofpower.sent", amount(amount), to.getDisplayName()), false);
        to.sendSystemMessage(Component.translatable("credits.pinnacleofpower.received", amount(amount), from.getDisplayName()));
        return amount;
    }

    private static int grant(CommandSourceStack src, Collection<ServerPlayer> players, int amount, boolean add) {
        for (var p : players) if (add) add(p, amount); else set(p, amount);
        src.sendSuccess(() -> Component.translatable("credits.pinnacleofpower.updated", players.size()), true);
        return players.size();
    }
}
