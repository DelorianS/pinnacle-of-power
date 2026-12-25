package com.pinnacle.pop.mmo;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.BattleDroid;
import com.pinnacle.pop.entity.Droideka;
import com.pinnacle.pop.entity.ExarKun;
import com.pinnacle.pop.combat.BladeDuel;
import net.minecraft.util.Mth;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.fleet.FieldClone;
import com.pinnacle.pop.law.Constable;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Arrays;

/**
 * Seamless MMO event hooks: persists profile across death, applies Species & Faction combat perks,
 * awards organic faction reputation from galactic combat, and exposes /standing, /faction, and /species commands.
 */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GalacticEvents {
    private static final SuggestionProvider<CommandSourceStack> SUGGEST_FACTIONS = (ctx, builder) ->
            SharedSuggestionProvider.suggest(Arrays.stream(GalacticFaction.values()).map(f -> f.id), builder);
    private static final SuggestionProvider<CommandSourceStack> SUGGEST_SPECIES = (ctx, builder) ->
            SharedSuggestionProvider.suggest(Arrays.stream(GalacticSpecies.values()).map(s -> s.id), builder);

    private GalacticEvents() {}

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone e) {
        var oldRoot = PowerData.root(e.getOriginal());
        PowerData.root(e.getEntity()).putInt(GalacticLevel.KEY, GalacticLevel.total(e.getOriginal()));
        if (oldRoot.contains(GalacticProfile.KEY, Tag.TAG_COMPOUND)) {
            PowerData.root(e.getEntity()).put(GalacticProfile.KEY,
                    oldRoot.getCompound(GalacticProfile.KEY).copy());
        }
        if (e.getEntity() instanceof ServerPlayer sp) {
            GalacticProfile.syncIdentity(sp);
            GalacticProfile.applyAttributes(sp);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) {
            GalacticProfile.syncIdentity(sp);
            GalacticProfile.applyAttributes(sp);
            GalacticProfile.sync(sp, false);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) {
            GalacticProfile.applyAttributes(sp);
            GalacticProfile.sync(sp, false);
        }
    }

    /** Scales blaster, sniper, and melee/Force combat damage subtly with registered Species & pledged Faction. */
    @SubscribeEvent
    public static void onCombatDamage(LivingHurtEvent e) {
        if (e.getEntity().level().isClientSide || e.getAmount() <= 0f) return;
        if (!(e.getSource().getEntity() instanceof ServerPlayer attacker) || attacker instanceof FakePlayer) return;
        if (e.getEntity() == attacker) return;

        float mult = 1.0f;
        if (e.getSource().getDirectEntity() instanceof PlasmaBolt) {
            mult = GalacticProfile.blasterDamageMultiplier(attacker);
        } else {
            mult = GalacticProfile.meleeDamageMultiplier(attacker);
        }
        if (Math.abs(mult - 1.0f) > 0.001f) {
            e.setAmount(e.getAmount() * mult);
        }
    }

    // Apply once after armor, combo bonuses and critical hits. Each contributor
    // uses their own progression, even when a higher-level player starts the fight.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void eliteDefense(LivingDamageEvent e) {
        if (e.getAmount() <= 0 || !(e.getSource().getEntity() instanceof ServerPlayer player)
                || e.getSource().is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)) return;
        var enemy = e.getEntity();
        boolean spirit = enemy instanceof ExarKun;
        if (!spirit && !(enemy instanceof SaberDuelist d && (d.master() || d.lord()))) return;

        int level = GalacticLevel.at(GalacticLevel.total(player)).level();
        float progress = Mth.clamp((level - 5f) / (spirit ? 35f : 20f), 0, 1);
        boolean open = BladeDuel.opening(enemy, player) > 0
                || enemy instanceof ExarKun kun && kun.move() == ExarKun.Move.IDLE;
        float scale = Mth.lerp(progress, spirit ? .40f : .45f, spirit ? .85f : 1f);
        // Reward an earned opening even at level five. Keep a ceiling on burst
        // damage so a single stacked finisher cannot decide the entire fight.
        if (open) scale = Math.min(1, scale + .2f);
        float ceiling = spirit ? (open ? 38 : 24) : (open ? 24 : 18);
        e.setAmount(Math.min(e.getAmount(), ceiling) * scale);
    }

    /** Organic reputation earned from galactic combat + Sith Covenant kill mana siphon. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onKill(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        LivingEntity victim = e.getEntity();
        if (victim == p) return;
        if (victim instanceof Mob mob && mob.getSpawnType() == MobSpawnType.SPAWNER) return;

        if (victim instanceof Enemy && !(victim instanceof com.pinnacle.pop.exile.BaneSpirit)) {
            if (victim instanceof com.pinnacle.pop.mandalore.MandaloreSpirit)
                GalacticLevel.Mission.MANDALORE.complete(p,false);
            else if (victim instanceof com.pinnacle.pop.geonosis.Acklay)
                GalacticLevel.Mission.ACKLAY.complete(p,false);
            else GalacticLevel.award(p, victim instanceof SaberDuelist ? 45 : victim instanceof Droideka ? 25
                    : victim.getMaxHealth() >= 50 ? 15 : 5);
        }

        // Sith Covenant kill mana siphon perk
        float siphon = GalacticProfile.killManaSiphon(p);
        if (siphon > 0f && victim instanceof Enemy) {
            PowerManager.grantMana(p, siphon, 0, false);
        }

        if (victim instanceof Droideka) {
            GalacticProfile.addReputation(p, GalacticFaction.GALACTIC_AUTHORITY, 24, "Droideka destroyed");
            GalacticProfile.addReputation(p, GalacticFaction.JEDI_ORDER, 16, "Separatist threat cleared");
        } else if (victim instanceof BattleDroid) {
            GalacticProfile.addReputation(p, GalacticFaction.GALACTIC_AUTHORITY, 8, "");
            GalacticProfile.addReputation(p, GalacticFaction.JEDI_ORDER, 6, "");
        } else if (victim instanceof Constable || victim instanceof FieldClone) {
            GalacticProfile.addReputation(p, GalacticFaction.SITH_COVENANT, 18, "Authority officer defeated");
        } else if (victim instanceof SaberDuelist) {
            GalacticFaction pl = GalacticProfile.pledged(p);
            GalacticFaction target = pl == GalacticFaction.SITH_COVENANT
                    ? GalacticFaction.SITH_COVENANT : GalacticFaction.JEDI_ORDER;
            GalacticProfile.addReputation(p, target, 28, "Duelist defeated");
        } else if (victim instanceof Enemy && victim.getMaxHealth() >= 50f) {
            GalacticProfile.addReputation(p, GalacticFaction.BOUNTY_GUILD, 18, "High-threat elimination");
        }
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("level").executes(ctx -> {
            var p = ctx.getSource().getPlayerOrException();
            int xp = GalacticLevel.total(p);
            var current = GalacticLevel.at(xp);
            p.sendSystemMessage(Component.literal("§6" + current.label() + "   §7" + xp + " lifetime XP"));
            if (current.level() < GalacticLevel.MAX) {
                p.sendSystemMessage(Component.literal("Finish story milestones, claim quests, deliver freight, turn in bounties, race or defeat enemies. Every fifth level pays 250 credits."));
            }
            return current.level();
        }));

        e.getDispatcher().register(Commands.literal("standing")
                .executes(ctx -> {
                    GalacticProfile.sync(ctx.getSource().getPlayerOrException(), true);
                    return 1;
                }));

        e.getDispatcher().register(Commands.literal("faction")
                .executes(ctx -> {
                    GalacticProfile.sync(ctx.getSource().getPlayerOrException(), true);
                    return 1;
                })
                .then(Commands.literal("pledge")
                        .then(Commands.argument("faction", StringArgumentType.word()).suggests(SUGGEST_FACTIONS)
                                .executes(ctx -> {
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    GalacticFaction f = GalacticFaction.byId(StringArgumentType.getString(ctx, "faction"));
                                    if (f == null) {
                                        ctx.getSource().sendFailure(Component.literal("Unknown faction."));
                                        return 0;
                                    }
                                    return GalacticProfile.pledge(p, f, p.hasPermissions(2)) ? 1 : 0;
                                })))
                .then(Commands.literal("rep").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("faction", StringArgumentType.word()).suggests(SUGGEST_FACTIONS)
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(-3000, 3000))
                                                .executes(ctx -> {
                                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                                    GalacticFaction f = GalacticFaction.byId(StringArgumentType.getString(ctx, "faction"));
                                                    if (f == null) {
                                                        ctx.getSource().sendFailure(Component.literal("Unknown faction."));
                                                        return 0;
                                                    }
                                                    int delta = IntegerArgumentType.getInteger(ctx, "amount");
                                                    int applied = GalacticProfile.addReputation(target, f, delta, "Admin");
                                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                                            target.getGameProfile().getName() + " " + f.displayName
                                                                    + " reputation: " + GalacticProfile.reputation(target, f)
                                                                    + " (" + f.rankTitle(GalacticProfile.reputation(target, f)) + ")")
                                                            .withStyle(ChatFormatting.AQUA), true);
                                                    return applied;
                                                }))))));

        e.getDispatcher().register(Commands.literal("species")
                .executes(ctx -> {
                    GalacticProfile.sync(ctx.getSource().getPlayerOrException(), true);
                    return 1;
                })
                .then(Commands.argument("species", StringArgumentType.word()).suggests(SUGGEST_SPECIES)
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            GalacticSpecies sp = GalacticSpecies.byId(StringArgumentType.getString(ctx, "species"));
                            if (sp == null) {
                                ctx.getSource().sendFailure(Component.literal("Unknown species."));
                                return 0;
                            }
                            return GalacticProfile.selectSpecies(p, sp, p.hasPermissions(2)) ? 1 : 0;
                        })));
    }
}
