package com.pinnacle.pop.quest;

import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.util.Reward;
import com.pinnacle.pop.wish.Prism;
import com.pinnacle.pop.armor.Vanguard;
import com.pinnacle.pop.kessel.Phrik;
import com.pinnacle.pop.kessel.Kessel;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.BattleDroid;
import com.pinnacle.pop.entity.Droideka;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.registry.QuestSounds;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.story.Campaign.Stage;
import com.pinnacle.pop.story.Campaign;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.WeakHashMap;

/**
 * Server side of the quest journal. Quests watch what the player already does and need no accepting. Finishing one
 * makes its reward claimable in the menu on the Player ID.
 */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class Quests {
    /** UNAVAILABLE: this server lacks the world it needs. READY: finished, with rewards waiting. */
    public enum Status { UNAVAILABLE, LOCKED, ACTIVE, READY, CLAIMED, CLOSED }

    private static final String KEY = "quests", PROGRESS = "progress", CLAIMED = "claimed", LINES = "lines",
            VISITED = "visited", TRACKED = "tracked", GREETED = "greeted";

    private static final WeakHashMap<ServerPlayer, QuestGuide> lastGuide = new WeakHashMap<>();

    static CompoundTag data(Player p) { return child(PowerData.root(p), KEY); }

    private static CompoundTag child(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_COMPOUND)) tag.put(key, new CompoundTag());
        return tag.getCompound(key);
    }

    static int visited(ServerPlayer p, ResourceLocation world) {
        return child(data(p), VISITED).getBoolean(world.toString()) || Credits.charted(p, world) ? 1 : 0;
    }

    public static int progress(Player p, Quest q) {
        return Math.min(q.need, child(data(p), PROGRESS).getInt(q.name()));
    }

    private static void progress(Player p, Quest q, int value) {
        child(data(p), PROGRESS).putInt(q.name(), value);
    }

    private static boolean available(ServerPlayer p, Quest q) {
        return q.place == null || Galaxy.level(p.server, q.place.world()) != null;
    }

    private static boolean atGate(ServerPlayer p) {
        return Campaign.stage(p) == Stage.KNIGHT && Campaign.echoes(p) >= 3;
    }

    public static Status status(ServerPlayer p, Quest q) {
        if (!available(p, q)) return Status.UNAVAILABLE;
        if (child(data(p), CLAIMED).getBoolean(q.name())) return Status.CLAIMED;
        // Preserve earned rewards across an oath, but never count a deed for a different career.
        if (progress(p, q) >= q.need) return Status.READY;
        Stage stage = Campaign.stage(p);
        switch (q.line) {
            case HUNTER -> {
                if (Route.HUNTER.closed(stage)) return Status.CLOSED;
                if (stage != Stage.HUNTER && (q != Quest.SIGN_THE_LEDGER || stage != Stage.RUNAWAY))
                    return Status.LOCKED;
            }
            case SITH -> {
                if (Route.SITH.closed(stage)) return Status.CLOSED;
                if (stage != Stage.SITH && !(q == Quest.ASHFALL && atGate(p))) return Status.LOCKED;
            }
            case STAR_CHART -> {
                if (Route.JEDI.closed(stage) && Route.SITH.closed(stage)) return Status.CLOSED;
                if (com.pinnacle.pop.story.Shatterpoint.resolved(p) && com.pinnacle.pop.story.Shatterpoint.progress(p)<5)
                    return Status.CLOSED; // A pre-update valley save has no outstanding investigation.
                if (stage!=Stage.KNIGHT && com.pinnacle.pop.story.Shatterpoint.progress(p)<5) return Status.LOCKED;
            }
            case ECHOES, ASHEN_GATE -> {
                if (Route.JEDI.closed(stage) && Route.SITH.closed(stage)) return Status.CLOSED;
                if (q.line == Line.ASHEN_GATE && (Campaign.forceRank(p) < 3 || !Campaign.canVisit(p))) return Status.LOCKED;
                if (q == Quest.STORM_OVER_KAMINO) {
                    if (Campaign.sith(p)) return Status.CLOSED;
                    if (stage == Stage.KNIGHT && !Campaign.defended(p)) return Status.LOCKED;
                }
            }
            case DAWN, CROWN -> {
                boolean dark=q.line==Line.CROWN;
                if ((dark ? Route.SITH : Route.JEDI).closed(stage)) return Status.CLOSED;
                if (stage!=(dark ? Stage.SITH : Stage.MASTER)) return Status.LOCKED;
            }
            case REPUBLIC -> {
                if (Route.JEDI.closed(stage)) return Status.CLOSED;
                if (q == Quest.ANSWER_KAMINO) {
                    if (stage != Stage.LIGHT && stage != Stage.MASTER && !atGate(p)) return Status.LOCKED;
                } else {
                    if (!Campaign.general(p) || stage != Stage.LIGHT && stage != Stage.MASTER) return Status.LOCKED;
                    if (q == Quest.LINE_OF_BATTLE && stage != Stage.MASTER) return Status.LOCKED;
                }
            }
        }
        if (q.line.ordered) for (var before : q.line.quests()) {
            if (before == q) break;
            if (available(p, before) && progress(p, before) < before.need) return Status.LOCKED;
        }
        return Status.ACTIVE;
    }

    private static void announce(ServerPlayer p, List<Quest> done) {
        if (done.isEmpty() || com.pinnacle.pop.story.Campaign.opening(p)) return;
        p.playNotifySound(QuestSounds.COMPLETE.get(), SoundSource.PLAYERS, .56f, 1);
        // An established player can finish several the moment the journal first reads their save.
        String what = done.size() == 1 ? done.get(0).title : done.size() + " quests";
        String command="/quests";
        for (var q:done) if (q.line==Line.VANGUARD) {
            command="/quests gear";
            what=Vanguard.reward(q).title+" ready in Gear"+(done.size()>1 ? "  •  "+what : "");
            break;
        }
        if (done.stream().anyMatch(q -> q.line==Line.PRISM)) command="/quests wishes";
        var notice = Reward.QUEST.line("Quest complete", Component.literal(what))
                .append(Component.literal("  [Claim]").withStyle(s -> s.withColor(0x8BFFE2)));
        p.sendSystemMessage(Reward.link(notice, command, "Open the journal to claim your rewards"));
    }

    /** Counts one deed toward every open quest that wants it. */
    public static void record(ServerPlayer p, Deed deed) {
        if (p instanceof FakePlayer) return;
        if (deed == Deed.FLEET_VICTORY) GalacticLevel.Mission.FLEET.complete(p,false);
        if (deed == Deed.POD_RACE) GalacticLevel.Mission.RACE.complete(p,false);
        var done = new ArrayList<Quest>();
        boolean changed = false;
        for (var q : Quest.values()) {
            if (q.deed != deed || status(p, q) != Status.ACTIVE) continue;
            int now = progress(p, q) + 1;
            progress(p, q, now);
            changed = true;
            if (now >= q.need) done.add(q);
        }
        announce(p, done);
        if (done.contains(Quest.LINE_OF_BATTLE) || done.contains(Quest.LIVING_PROOF) || done.contains(Quest.NO_MASTERS)) {
            p.sendSystemMessage(Reward.link(Reward.DISCOVERY.line("Incoming transmission",
                    Component.literal("A message is waiting in /story")), "/story", "Read your transmission"));
        }
        if (changed) sync(p, false);
    }

    /** Reads state quests from the save. Progress never falls, so leaving a place or selling a ship undoes nothing. */
    public static void refresh(ServerPlayer p) {
        var journal = data(p);
        child(journal, VISITED).putBoolean(p.level().dimension().location().toString(), true);
        var done = new ArrayList<Quest>();
        boolean changed = !QuestGuide.read(p).equals(lastGuide.get(p));
        var pin = tracked(p);
        if (pin != null && status(p, pin) == Status.CLOSED) {
            journal.remove(TRACKED);
            changed = true;
        }
        for (var q : Quest.values()) {
            if (q.state == null || status(p, q) != Status.ACTIVE) continue;
            int now = Math.min(q.need, q.state.applyAsInt(p));
            if (now <= progress(p, q)) continue;
            progress(p, q, now);
            changed = true;
            if (now >= q.need) done.add(q);
        }
        announce(p, done);
        if (changed) sync(p, false);
    }

    public static Quest tracked(Player p) { return Quest.byName(data(p).getString(TRACKED)); }

    /** Null stops navigating. */
    public static void track(ServerPlayer p, Quest q) {
        if (q != null && status(p, q) != Status.ACTIVE) return;
        data(p).putString(TRACKED, q == null ? "" : q.name());
        sync(p, false);
    }

    /** Pays a finished quest once. The client only names the quest. */
    public static boolean claim(ServerPlayer p, Quest q) {
        if (status(p, q) != Status.READY) return false;
        if (q.line==Line.PRISM) {
            var token=new ItemStack(Prism.HOLOCRON.get());
            var inventory=p.getInventory();
            // Creative inventory.add can report success while discarding an overflow item.
            if ((inventory.getFreeSlot()<0 && inventory.getSlotWithRemainingSpace(token)<0) || !inventory.add(token)) {
                p.sendSystemMessage(Component.literal("Free a slot for the Prismatic Jedi Holocron, then claim again."));
                return false;
            }
        }
        child(data(p), CLAIMED).putBoolean(q.name(), true);
        give(p, q.holocrons);
        int credits = Credits.add(p, q.credits);
        GalacticLevel.award(p, q.galacticXp());
        int reputation = q.faction == null ? 0 : GalacticProfile.addReputation(p, q.faction, q.rep, "");
        var receipt = Component.literal("+" + q.holocrons + " Jedi Holocron" + (q.holocrons == 1 ? "" : "s"));
        if (q.line==Line.PRISM) receipt.append(Component.literal("   +1 Prismatic Jedi Holocron   •   /wish")
                .withStyle(s->s.withColor(0x7BEFFF)));
        if (q.line==Line.VANGUARD) {
            var gear=Vanguard.reward(q).stack();
            ItemHandlerHelper.giveItemToPlayer(p, gear.copy());
            receipt.append("   +").append(gear.getHoverName());
        }
        if (q == Quest.PRISON_BREAK) {
            ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(Kessel.PHRIK.get(), Phrik.REWARD));
            receipt.append("   +" + Phrik.REWARD + " Phrik");
        }
        if (credits > 0) receipt.append("   ").append(Reward.paid(credits));
        if (reputation > 0) receipt.append(Component.literal("   +" + reputation + " " + q.faction.displayName)
                .withStyle(s -> s.withColor(q.faction.color & 0xFFFFFF)));
        Reward.CLAIM.send(p, q.title, receipt);
        var cache=WeaponCache.forQuest(q);
        var art=Technique.forQuest(q);
        if (cache!=null || art!=null) {
            var links=Component.empty();
            if (cache!=null) links.append(Reward.link(Component.literal("["+cache.title+"]")
                    .withStyle(style -> style.withColor(Route.WEAPONS.color)), "/quests weapons","Collect free  •  "+cache.perk));
            if (art!=null) {
                if (cache!=null) links.append("  ");
                links.append(Reward.link(Component.literal("["+art.title+"]")
                        .withStyle(style -> style.withColor(Route.ARTS.color)), "/quests abilities","Equip  •  "+art.effect));
            }
            Reward.LOOT.send(p,"Unlocked",links);
        }

        var rest = q.line.quests().stream()
                .filter(o -> status(p, o) != Status.CLAIMED && status(p, o) != Status.UNAVAILABLE).toList();
        var paid = child(data(p), LINES);
        boolean finale = rest.isEmpty() && !paid.getBoolean(q.line.name());
        p.playNotifySound((finale ? QuestSounds.SERIES : QuestSounds.CLAIM).get(), SoundSource.PLAYERS, .65f, 1);
        if (finale) {
            paid.putBoolean(q.line.name(), true);
            give(p, q.line.bonus);
            Reward.SERIES.send(p,"Series complete", q.line.title + "   +" + q.line.bonus + " Jedi Holocrons");
        }
        // Reopen only the patrol once all three initial rewards have been paid.
        if (q.line==Line.PRISM && paid.getBoolean(q.line.name())) {
            child(data(p), CLAIMED).remove(Quest.PRISM_SENTINEL.name());
            progress(p,Quest.PRISM_SENTINEL,0);
        }
        if (tracked(p) == q || q.line==Line.VANGUARD && tracked(p)==null) {
            Route route = Route.current(Campaign.stage(p));
            int step = route == null ? -1 : route.beats.indexOf(q);
            // A later story checkpoint may be present even if an old journal lacks an earlier step.
            var candidates = step < 0 ? rest : route.beats.subList(step + 1, route.beats.size());
            var next = candidates.stream().filter(o -> status(p, o) == Status.ACTIVE).findFirst().orElse(null);
            if (next!=null && next.line==Line.VANGUARD)
                Reward.QUEST.send(p,"Next gear",QuestGuide.read(p).objective(next,progress(p,next))+"  •  "+Vanguard.reward(next).title);
            data(p).putString(TRACKED, next == null ? "" : next.name());
        }
        sync(p, false);
        return true;
    }

    private static void give(ServerPlayer p, int holocrons) {
        // Whatever doesn't fit lands at the player's feet.
        if (holocrons > 0) ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(JediHolocron.ITEM.get(), holocrons));
    }

    public static QuestPacket.View view(ServerPlayer p, boolean open) {
        return view(p,open,null);
    }

    private static QuestPacket.View view(ServerPlayer p, boolean open, Route page) {
        return view(p,open,page,false);
    }

    private static QuestPacket.View view(ServerPlayer p, boolean open, Route page, boolean wishes) {
        var all = Quest.values();
        var status = new Status[all.length];
        var progress = new int[all.length];
        for (var q : all) {
            status[q.ordinal()] = status(p, q);
            progress[q.ordinal()] = progress(p, q);
        }
        return new QuestPacket.View(status, progress, tracked(p), open, QuestGuide.read(p), page, wishes,
                WeaponCache.issued(p),Technique.selected(p),Technique.ready(p));
    }

    static void sync(ServerPlayer p, boolean open) {
        if (p.connection == null) return;
        var snapshot = view(p, open);
        lastGuide.put(p, snapshot.guide());
        Network.CH.send(PacketDistributor.PLAYER.with(() -> p), snapshot);
    }

    public static void open(ServerPlayer p) {
        refresh(p);
        sync(p, true);
    }

    /** Operator tool. Finishes an open quest and leaves its reward to be claimed. */
    static boolean complete(ServerPlayer p, Quest q) {
        if (status(p, q) != Status.ACTIVE) return false;
        progress(p, q, q.need);
        announce(p, List.of(q));
        sync(p, false);
        return true;
    }

    @SubscribeEvent public static void questTick(TickEvent.PlayerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.player instanceof ServerPlayer p && !(p instanceof FakePlayer)
                && p.tickCount % 20 == 7 && p.isAlive() && !p.isSpectator()) refresh(p);
    }

    @SubscribeEvent public static void questKill(LivingDeathEvent e) {
        var victim = e.getEntity();
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || victim == p) return;
        // Same rule as credits and reputation: spawner mobs count for nothing.
        if (victim instanceof Mob mob && mob.getSpawnType() == MobSpawnType.SPAWNER) return;
        if (victim instanceof Droideka) record(p, Deed.DROIDEKA);
        else if (victim instanceof BattleDroid) record(p, Deed.BATTLE_DROID);
        else if (victim instanceof SaberDuelist) record(p, Deed.DUELIST);
    }

    @SubscribeEvent public static void questLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        sync(p, false);
        if (data(p).getBoolean(GREETED)) return;
        data(p).putBoolean(GREETED, true);
        if (com.pinnacle.pop.story.Campaign.opening(p)) return;
        p.sendSystemMessage(Component.translatable("quest.pinnacleofpower.greeting",
                Component.keybind("key.pinnacleofpower.player_id").withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.GOLD));
    }

    @SubscribeEvent public static void questClone(PlayerEvent.Clone e) {
        var old = PowerData.root(e.getOriginal());
        if (old.contains(KEY, Tag.TAG_COMPOUND)) PowerData.root(e.getEntity()).put(KEY, old.getCompound(KEY).copy());
    }

    private static int page(ServerPlayer p,Route route) {
        refresh(p);
        Network.CH.send(PacketDistributor.PLAYER.with(() -> p),view(p,true,route));
        return 1;
    }

    @SubscribeEvent public static void questCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("quests")
                .executes(ctx -> {
                    open(ctx.getSource().getPlayerOrException());
                    return 1;
                })
                .then(Commands.literal("gear").executes(ctx -> page(ctx.getSource().getPlayerOrException(),Route.GEAR)))
                .then(Commands.literal("weapons").executes(ctx -> page(ctx.getSource().getPlayerOrException(),Route.WEAPONS)))
                .then(Commands.literal("abilities").executes(ctx -> page(ctx.getSource().getPlayerOrException(),Route.ARTS)))
                .then(Commands.literal("wishes").executes(ctx -> {
                    var p=ctx.getSource().getPlayerOrException();
                    refresh(p);
                    Network.CH.send(PacketDistributor.PLAYER.with(() -> p),view(p,true,null,true));
                    return 1;
                }))
                .then(Commands.literal("complete").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("quest", StringArgumentType.word())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(Quest.values()).map(q -> q.name().toLowerCase(Locale.ROOT)), b))
                                        .executes(ctx -> {
                                            var p = EntityArgument.getPlayer(ctx, "player");
                                            var q = Quest.byName(StringArgumentType.getString(ctx, "quest"));
                                            if (q != null && complete(p, q)) return 1;
                                            ctx.getSource().sendFailure(Component.literal("That quest isn't open for this player."));
                                            return 0;
                                        }))))
                .then(Commands.literal("reset").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                            var p = EntityArgument.getPlayer(ctx, "player");
                            PowerData.root(p).remove(KEY);
                            data(p).putBoolean(GREETED, true);
                            sync(p, false);
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "Quest journal reset for " + p.getGameProfile().getName()), true);
                            return 1;
                        }))));
    }

    private Quests() {}
}
