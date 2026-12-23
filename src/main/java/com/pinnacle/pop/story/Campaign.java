package com.pinnacle.pop.story;

import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.util.Reward;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.bounty.Bounties;
import com.pinnacle.pop.exile.ExileWorlds;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.mmo.GalacticFaction;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import com.pinnacle.pop.power.SkillTree;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.smuggling.Smuggling;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.trials.JediTrials;
import com.pinnacle.pop.trials.TrialBlocks;
import com.pinnacle.pop.trials.TrialGenerator;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.Map;
import java.util.WeakHashMap;

import static com.pinnacle.pop.story.Campaign.Stage.*;

/** The opening bookmark survives logout. Choice tokens, actors and partial channels are disposable. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class Campaign {
    public enum Stage {
        LEGACY("",0), CALL("Twin Suns",0), RUNAWAY("Runaway",0),
        INITIATE("Jedi Initiate",1), PADAWAN("Padawan",2), KNIGHT("Jedi Knight",3),
        LIGHT("Jedi Knight",3), MASTER("Jedi Master",4), SITH("Sith Lord",4),
        WITCH("Witch",0), HUNTER("Bounty Hunter",0), SMUGGLER("Smuggler",0);
        public final String title;
        final int rank;
        Stage(String title, int rank) { this.title=title; this.rank=rank; }
    }
    private static final String KEY="chronicle";
    private static final Map<ServerPlayer,Session> sessions=new WeakHashMap<>();
    static final class Session {
        Chapters.Page page;
        StoryGuide sentGuide;
        int token, hold, focus, openAt, nextRequest, escortUntil;
        int[] actors;
        int vision;
    }

    static CompoundTag data(Player p) {
        var r=PowerData.root(p);
        if (!r.contains(KEY)) r.put(KEY,new CompoundTag());
        return r.getCompound(KEY);
    }
    public static Stage stage(Player p) {
        String id=PowerData.root(p).getCompound(KEY).getString("stage");
        if (id.isEmpty()) return LEGACY;
        try { return Stage.valueOf(id); }
        catch (IllegalArgumentException ignored) { return LEGACY; }
    }
    public static boolean opening(Player p) { return stage(p)==CALL; }
    public static boolean canPledge(Player p,GalacticFaction f) {
        if (!active(p)) return true;
        if (f==GalacticFaction.SITH_COVENANT) return sith(p);
        if (f==GalacticFaction.JEDI_ORDER) return canTrain(p);
        return true;
    }
    public static boolean active(Player p) { return stage(p)!=LEGACY; }
    public static boolean sorcery(Player p) { return PowerData.root(p).getCompound(KEY).getBoolean("sorcery"); }
    public static int forceRank(Player p) { return stage(p).rank; }
    public static boolean sith(Player p) { return stage(p)==SITH; }
    public static boolean canTrain(Player p) { return !active(p) || forceRank(p)>0 && !sith(p); }
    public static String title(Player p, GalacticFaction faction, String normal) {
        Stage step=stage(p);
        if ((step==MASTER && faction==GalacticFaction.JEDI_ORDER || step==SITH && faction==GalacticFaction.SITH_COVENANT)
                && !Starlight.ending(p).isEmpty()) return Starlight.ending(p);
        if (faction==GalacticFaction.JEDI_ORDER && p instanceof ServerPlayer player && general(player))
            return step==MASTER ? "Master / General" : "Knight / General";
        if (step.rank>0 && faction==(step==SITH ? GalacticFaction.SITH_COVENANT : GalacticFaction.JEDI_ORDER))
            return step.title;
        return normal;
    }
    static boolean at(ServerPlayer p, ResourceLocation id) { return p.level().dimension().location().equals(id); }
    public static boolean defended(ServerPlayer p) {
        return JediTrials.progress(p)>=JediTrials.Stage.KNIGHT.ordinal() || data(p).getBoolean("rescue");
    }
    /** Army commissions follow the saved Kamino result, including the Peaceful evacuation.
     * Free study uses the actual council oath. Reputation and /forceall never confer command. */
    public static boolean jediKnight(ServerPlayer p) {
        return switch (stage(p)) {
            case KNIGHT, LIGHT, MASTER -> true;
            case LEGACY -> JediTrials.progress(p) >= JediTrials.Stage.DEFENCE.ordinal();
            default -> false;
        };
    }
    public static boolean general(ServerPlayer p) { return jediKnight(p) && defended(p); }
    public static int venators(ServerPlayer p) {
        if (!general(p)) return 0;
        return stage(p)==MASTER ? 3 : 1;
    }
    /** The dark oath is the rank-four counterpart of Master, never a Republic commission. */
    public static int carriers(ServerPlayer p) { return sith(p) ? 3 : venators(p); }
    public static int signals(ServerPlayer p) { return data(p).getInt("signals"); }
    public static boolean waitingForEcho(ServerPlayer p) { return Visions.awaiting(p); }
    public static int echoes(ServerPlayer p) {
        // The oath is only offered after all three echoes, including in pre-journal saves.
        return switch (stage(p)) {
            case LIGHT, MASTER, SITH -> 3;
            default -> data(p).getInt("echoes");
        };
    }
    public static int jobs(ServerPlayer p) {
        int current=stage(p)==HUNTER ? Bounties.wins(p) : Smuggling.deliveries(p);
        return Math.max(0,current-data(p).getInt("baseline"));
    }
    private static Session session(ServerPlayer p) { return sessions.computeIfAbsent(p,k -> new Session()); }
    private static void refresh(ServerPlayer p) {
        GalacticProfile.syncIdentity(p);
        SkillTree.ensureSelectable(p);
        PowerManager.sync(p);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (!PowerData.root(p).contains(KEY)) {
            var stats=p.getStats();
            boolean fresh=stats.getValue(Stats.CUSTOM.get(Stats.PLAY_TIME))==0
                    && stats.getValue(Stats.CUSTOM.get(Stats.LEAVE_GAME))==0 && at(p,Galaxy.HOME)
                    && p.getInventory().isEmpty() && !PowerData.root(p).contains("jedi_trials");
            data(p).putString("stage",fresh ? CALL.name() : LEGACY.name());
            if (fresh) data(p).putBoolean("arrival",true);
        }
        // Preserve a pre-update Knight already standing in the valley.
        if (stage(p)==KNIGHT && p.level().dimension()==ExileWorlds.MORABAND && !data(p).contains("investigation"))
            data(p).putBoolean("oldValley",true);
        data(p).putBoolean("investigation",true);
        if (data(p).getBoolean("arrival")) {
            // Transfer after the login handshake, outside both dimensions' entity tick loops.
            Scheduler.later(2,() -> {
                if (!p.hasDisconnected() && p.isAlive() && data(p).getBoolean("arrival")) spawnCharacter(p);
            });
        } else if (stage(p)==CALL || stage(p)==RUNAWAY) session(p).openAt=p.tickCount+55;
        else hint(p,"Open your chronicle with /story or Player ID → Story.");
    }

    @SubscribeEvent public static void clone(PlayerEvent.Clone e) {
        var old=PowerData.root(e.getOriginal());
        if (old.contains(KEY)) PowerData.root(e.getEntity()).put(KEY,old.getCompound(KEY).copy());
        if (e.isWasDeath() && old.contains(KEY)) data(e.getEntity()).remove("tombVisit");
        if (e.getOriginal() instanceof ServerPlayer sp) clear(sp);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) clear(p);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            clear(p);
            if (!PowerData.root(p).contains(KEY)) return;
            if (e.getTo().location().toString().equals(data(p).getString("course"))) {
                data(p).remove("course");
                if (e.getTo()==ExileWorlds.MORABAND && needsEscort(stage(p)) && tombVisit(p))
                    session(p).escortUntil=p.tickCount+400;
                if (e.getTo().location().equals(TatooineTowns.WORLD) && needsEscort(stage(p)))
                    hint(p,"Meet Varo on foot at X "+TatooineTowns.EISLEY+" Z "+escortPosition(p).getZ()+". Open /story there.");
            }
            if (e.getFrom()==ExileWorlds.MORABAND) data(p).remove("tombVisit");
        }
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            refresh(p);
            hint(p,"Your chronicle is safe. Open /story to chart your next course.");
        }
    }
    static void clear(ServerPlayer p) {
        StarlightEncounter.clear(p);
        var old=sessions.remove(p);
        if (old!=null) Visions.dismiss(p,old);
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("story").executes(ctx -> {
            var p=ctx.getSource().getPlayerOrException();
            var s=session(p);
            if (p.tickCount<s.nextRequest) return 0;
            s.nextRequest=p.tickCount+4;
            open(p,0);
            return 1;
        }).then(Commands.literal("fly").executes(ctx -> fly(ctx.getSource().getPlayerOrException()) ? 1 : 0))
                .then(Commands.literal("clear").executes(ctx -> {
                    var p=ctx.getSource().getPlayerOrException();
                    data(p).remove("course");
                    StoryGuide.sync(p,session(p));
                    hint(p,"Flight plan cleared.");
                    return 1;
                }))
                .then(Commands.literal("guide").executes(ctx -> {
            var p=ctx.getSource().getPlayerOrException();
            boolean hidden=!data(p).getBoolean("hideGuide");
            data(p).putBoolean("hideGuide",hidden);
            StoryGuide.sync(p,session(p));
            hint(p,hidden ? "Story guide hidden. Use /story guide to restore it." : "Story guide restored.");
            return 1;
        })));
    }
    public static boolean canVisit(ServerPlayer p) {
        return switch(stage(p)) {
            case LEGACY, LIGHT, SITH, MASTER -> true;
            case KNIGHT -> Shatterpoint.resolved(p);
            case WITCH -> sorcery(p);
            case HUNTER, SMUGGLER -> jobs(p)>=3 || data(p).getBoolean("veteran");
            default -> false;
        };
    }

    public static boolean tombVisit(ServerPlayer p) {
        return p.level().dimension()==ExileWorlds.MORABAND && (stage(p)==LEGACY || data(p).getBoolean("tombVisit"));
    }

    public static void defeatedBane(ServerPlayer p) {
        data(p).putBoolean("baneDefeated",true);
        if (stage(p)!=KNIGHT) data(p).putBoolean("tombVisit",true);
        GalacticLevel.Mission.BANE.complete(p,false);
        hint(p,"The rune goes dark. Open /story to pick up your journey or touch it again for a rematch.");
    }

    public static boolean mayDefend(ServerPlayer p) {
        return switch (stage(p)) {
            case LEGACY, MASTER -> true;
            case LIGHT -> p.level().getDifficulty()!=net.minecraft.world.Difficulty.PEACEFUL;
            default -> false;
        };
    }

    public static boolean guideTrials(ServerPlayer p) {
        if (!active(p)) return false;
        if (!canTrain(p) || stage(p)==KNIGHT || !TrialGenerator.isSite(p.level())
                || stage(p)==LIGHT && (!mayDefend(p) || defended(p) || !at(p,TrialGenerator.KAMINO))) {
            open(p,0);
            return true;
        }
        return false;
    }
    static int bookmark(ServerPlayer p) {
        return Math.max(0, Math.min(2, data(p).getInt("openingPage")));
    }

    static void open(ServerPlayer p,int branch) {
        if (!p.isAlive() || p.isSpectator()) return;
        Session s=session(p);
        s.openAt=0;
        boolean intro=opening(p) && at(p,TatooineTowns.WORLD) && !data(p).getBoolean("arrival");
        if (intro && branch==0) branch=bookmark(p);
        Chapters.Page page=Chapters.page(p,branch);
        if (intro) data(p).putInt("openingPage",page.branch());
        s.page=page;
        s.token=p.getRandom().nextInt();
        if (page.scene().equals("tomb") || page.scene().equals("sith"))
            p.playNotifySound(SoundEvents.SOUL_ESCAPE,SoundSource.AMBIENT,.75f,.6f);
        else if (page.scene().equals("witch"))
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE,SoundSource.AMBIENT,.65f,.72f);
        page.wire(s.token).send(p);
    }

    /** Tokens are single use. Recompute location, route, story state and available responses on the server. */
    static void choose(ServerPlayer p,int token,int index) {
        Session s=sessions.get(p);
        if (s==null || s.page==null || s.token!=token) return;
        var page=s.page;
        s.page=null;
        if (!p.isAlive() || p.isSpectator() || p.isSleeping() || index<0 || index>=page.options().size()) return;
        if (!page.equals(Chapters.page(p,page.branch()))) { open(p,0); return; }
        var action=page.options().get(index).action();
        switch (action) {
            case CLOSE -> { }
            case ENGAGE -> fly(p);
            case CANCEL_ROUTE -> {
                data(p).remove("course");
                StoryGuide.sync(p,s);
            }
            case STARLIGHT -> Starlight.travel(p);
            case FIRST, SECOND -> Starlight.decide(p,action==Chapters.Action.FIRST);
            case JOURNAL -> JediTrials.open(p);
            case QUESTS -> com.pinnacle.pop.quest.Quests.open(p);
            case RESUME -> {
                data(p).remove("tombVisit");
                open(p,0);
            }
            case BACK -> open(p,0);
            case TRAINING -> open(p,2);
            case COOLING, SPECIALTY -> {
                var skill=action==Chapters.Action.COOLING ? FieldTraining.COOLING : FieldTraining.specialty(p);
                skill.buy(p);
                open(p,2);
            }
            case NEXT -> open(p,page.branch()+1);
            case START -> begin(p);
            case FOLLOW -> {
                promote(p,INITIATE,1);
                gift(p,new ItemStack(TrialBlocks.HOLOCRON.get()));
                open(p,0);
            }
            case FLEE -> { promote(p,RUNAWAY,0); open(p,0); }
            case TAKE_CARGO -> {
                data(p).putInt("baseline",Smuggling.deliveries(p));
                promote(p,SMUGGLER,0);
                gift(p,new ItemStack(SpaceRegistry.STARSHIP.get()));
                gift(p,new ItemStack(Arsenal.DL44_BLASTER.get()));
                gift(p,new ItemStack(Items.REDSTONE,3));
                Credits.add(p,650);
                open(p,0);
            }
            case TAKE_BOUNTY -> {
                data(p).putInt("baseline",Bounties.wins(p));
                promote(p,HUNTER,0);
                gift(p,new ItemStack(Arsenal.WESTAR34_BLASTER.get()));
                gift(p,new ItemStack(Arsenal.JT12_JETPACK.get()));
                open(p,0);
            }
            case SEEK_COVEN -> {
                if (passage(p,ExileWorlds.DATHOMIR.location(),ExileWorlds.landing(ExileWorlds.DATHOMIR))) {
                    promote(p,WITCH,0);
                    hint(p,"Follow the wisps north. Hold Sneak at each one.   /story");
                }
            }
            case VISIT_COVEN -> passage(p,ExileWorlds.DATHOMIR.location(),ExileWorlds.landing(ExileWorlds.DATHOMIR));
            case ARCHIVE -> passage(p,com.pinnacle.pop.city.Coruscant.CITY,ArchiveHeist.LANDING);
            case FRONT -> passage(p,com.pinnacle.pop.geonosis.Geonosis.WORLD,com.pinnacle.pop.geonosis.Geonosis.PORT);
            case TESTIMONY, REVIEW, DECODE, BROADCAST, SEAL_LOG -> Shatterpoint.answer(p,action);
            case TRUST, DOUBT -> Visions.answer(p,action==Chapters.Action.DOUBT);
            case FIND_ESCORT -> {
                if (!canVisit(p)) return;
                if (atEscort(p)) open(p,1);
                else if (at(p,TatooineTowns.WORLD)) hint(p,"Meet Varo at X "+TatooineTowns.EISLEY+" Z "+escortPosition(p).getZ()+".");
                else port(p);
            }
            case VISIT_TOMB, ACCEPT_ESCORT -> {
                if (!canVisit(p)) return;
                boolean escorted=action==Chapters.Action.ACCEPT_ESCORT;
                if (needsEscort(stage(p)) && (!escorted || !atEscort(p))) return;
                if (!passage(p,ExileWorlds.MORABAND.location(),ExileWorlds.landing(ExileWorlds.MORABAND))) return;
                if (stage(p)!=KNIGHT) data(p).putBoolean("tombVisit",true);
                if (escorted) {
                    hint(p,"Varo  /  Fly the coordinates I sent. I’ll meet you on the other side.");
                }
            }
            case ILUM -> passage(p,TrialGenerator.ILUM,JediTrials.landing(p));
            case STORM -> passage(p,TrialGenerator.KAMINO,new BlockPos(0,96,32));
            case RETURN_PORT -> port(p);
            case EARTH -> {
                var l=p.server.overworld();
                passage(p,Galaxy.HOME,l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,l.getSharedSpawnPos()));
            }
            case DARK_OATH -> {
                promote(p,SITH,4);
                gift(p,LegacyBlade.create(true));
                gift(p,new ItemStack(Arsenal.ASH.get()));
                open(p,0);
            }
            case KEEP_OATH -> { promote(p,LIGHT,0); open(p,0); }
        }
    }

    private static boolean grounded(ServerPlayer p) {
        return !p.isAlive() || p.isSpectator() || p.isSleeping() || Police.detained(p)
                || JediTrials.inBattle(p) || Bounties.onContract(p) || Smuggling.carrying(p)
                || p.getLastHurtByMob()!=null && p.tickCount-p.getLastHurtByMobTimestamp()<100;
    }

    /** Journal choices only write a server-approved flight plan. Only the pilot can engage it. */
    public static boolean passage(ServerPlayer p,ResourceLocation id,BlockPos target) {
        if (grounded(p)) {
            hint(p,"Finish combat, active contracts and customs before plotting a course.");
            return false;
        }
        var level=Galaxy.level(p.server,id);
        if (level==null || !level.getWorldBorder().isWithinBounds(target)
                || com.pinnacle.pop.compat.AdAstraCompat.hiddenWorlds().contains(id.toString())) {
            hint(p,"Route unavailable on this server.");
            return false;
        }
        var d=data(p);
        d.remove("course");
        if (level==p.level()) {
            hint(p,"Already on site. Travel to X "+target.getX()+"  Z "+target.getZ()+".");
            return true;
        }
        d.putString("course",id.toString());
        d.putLong("fix",target.asLong());
        if (!d.getBoolean("flightKit")) {
            d.putBoolean("flightKit",true);
            if (!(p.getVehicle() instanceof com.pinnacle.pop.entity.Starship)
                    && p.getInventory().countItem(SpaceRegistry.STARSHIP.get())==0)
                gift(p,new ItemStack(SpaceRegistry.STARSHIP.get()));
        }
        hint(p,"Charted "+id.getPath().replace('_',' ')+". Deploy your ship outside, climb above the roofline and reopen Story to engage the drive.");
        return true;
    }

    static boolean fly(ServerPlayer p) {
        var d=data(p);
        if (!d.contains("course")) { hint(p,"Chart a destination in /story or /trials first."); return false; }
        if (grounded(p) || !(p.getVehicle() instanceof com.pinnacle.pop.entity.Starship ship)
                || ship.getControllingPassenger()!=p) {
            hint(p,"Take the pilot seat and clear combat and contracts first.");
            return false;
        }
        var id=ResourceLocation.tryParse(d.getString("course"));
        return id!=null && ship.storyJump(p,id,BlockPos.of(d.getLong("fix")));
    }
    static boolean needsEscort(Stage step) { return step==SMUGGLER || step==HUNTER; }
    static boolean atEscort(ServerPlayer p) {
        return at(p,TatooineTowns.WORLD) && Math.abs(p.getX()-TatooineTowns.EISLEY)<7
                && escortPosition(p).closerToCenterThan(p.position(),6);
    }
    static BlockPos escortPosition(ServerPlayer p) {
        return portPosition(p.serverLevel()).north(3);
    }
    static BlockPos portPosition(net.minecraft.server.level.ServerLevel l) {
        return TatooineTowns.APPROACH.south(9).atY(TatooineTowns.portFloor(l)+1);
    }
    private static boolean port(ServerPlayer p) {
        var level=Galaxy.level(p.server,TatooineTowns.WORLD);
        if (level==null) { hint(p,"Tatooine is unavailable. Check the server's planet data packs."); return false; }
        return passage(p,TatooineTowns.WORLD,portPosition(level));
    }
    // Initial world placement is only invoked by the new-character login handshake.
    private static void spawnCharacter(ServerPlayer p) {
        var port=Galaxy.level(p.server,TatooineTowns.WORLD);
        if (port==null) return;
        var gate=portPosition(port);
        if (port.noCollision(new net.minecraft.world.phys.AABB(gate).expandTowards(0,1,0).deflate(.08))) {
            p.teleportTo(port,gate.getX()+.5,gate.getY(),gate.getZ()+.5,180,-5);
            p.resetFallDistance();
        }
        begin(p);
    }

    private static void begin(ServerPlayer p) {
        if (!at(p,TatooineTowns.WORLD) || !portPosition(p.serverLevel()).closerToCenterThan(p.position(),16)) {
            port(p);
            return;
        }
        boolean fresh=data(p).getBoolean("arrival");
        data(p).remove("arrival");
        if (!data(p).contains("watch")) data(p).putInt("watch",0);
        data(p).putLong("gate",p.blockPosition().asLong());
        data(p).putString("stage",CALL.name());
        if (fresh) {
            p.setRespawnPosition(p.level().dimension(),p.blockPosition(),180,true,false);
            gift(p,new ItemStack(Items.BREAD,12));
        }
        refresh(p);
        session(p).openAt=p.tickCount+65;
        p.displayClientMessage(Component.literal("§6Tatooine   ◆   §fMos Eisley"),true);
    }

    static void hint(ServerPlayer p,String message) { p.sendSystemMessage(Component.literal("§6✦ §f"+message)); }
    private static void gift(ServerPlayer p,ItemStack stack) { ItemHandlerHelper.giveItemToPlayer(p,stack); }
    static void promote(ServerPlayer p,Stage next,int points) {
        Stage previous=stage(p);
        clear(p);
        data(p).remove("openingPage");
        data(p).putString("stage",next.name());
        if (points>0) PowerData.setSkillPoints(p,PowerData.skillPoints(p)+points);
        GalacticFaction faction=switch(next) {
            case INITIATE, PADAWAN, KNIGHT, LIGHT, MASTER -> GalacticFaction.JEDI_ORDER;
            case SITH -> GalacticFaction.SITH_COVENANT;
            case HUNTER -> GalacticFaction.BOUNTY_GUILD;
            case SMUGGLER -> GalacticFaction.CRIMSON_SYNDICATE;
            default -> null;
        };
        if (faction!=null) {
            int target=GalacticFaction.RANK_THRESHOLDS[Math.max(0,next.rank-1)];
            if (GalacticProfile.reputation(p,faction)<target) GalacticProfile.setReputation(p,faction,target);
            if (GalacticProfile.pledged(p)!=faction) GalacticProfile.pledge(p,faction,true);
        }
        int xp=switch (next) {
            case INITIATE, HUNTER, SMUGGLER, WITCH -> 35;
            case LIGHT, SITH -> 100;
            default -> 0;
        };
        if (previous!=next) GalacticLevel.award(p,xp);
        refresh(p);
        com.pinnacle.pop.quest.Quests.refresh(p);
        if (previous!=next && (next==INITIATE || next==WITCH || next==HUNTER || next==SMUGGLER)) {
            String task=switch(next) {
                case INITIATE -> "Forge your saber";
                case WITCH -> "Bind the three threads";
                case HUNTER -> "Turn in your first bounty";
                default -> "Deliver your first shipment";
            };
            p.sendSystemMessage(Reward.link(Reward.DISCOVERY.line("Vanguard",
                    Component.literal(task+" to earn Trail Boots  •  [Gear]")), "/quests gear", "Preview your path to the Siege Crown"));
        }
        if (next==RUNAWAY) return; // The next decision opens immediately.
        String name=switch(next) {
            case LEGACY -> "Sorcery";
            case LIGHT -> "Oathkeeper";
            case WITCH -> sorcery(p) ? "Witch" : "Seeker";
            default -> next.title;
        };
        String line=switch(next) {
            case INITIATE -> "Ilum  /  Force Push";
            case PADAWAN -> "Your first blade  /  Force Pull";
            case KNIGHT -> "Coruscant  /  The Archive Heist";
            case SITH -> "Ashfall  /  Three Providence dreadnaughts  /  /providence board";
            case LIGHT -> "Kamino  /  The distress call";
            case MASTER -> "Daybreak  /  Three Venators under your command";
            case LEGACY, WITCH -> sorcery(p) ? "The three threads are bound" : "Dathomir  /  The veil tree";
            case SMUGGLER -> "A ship of your own";
            case HUNTER -> "The Guild ledger";
            default -> "";
        };
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(line)));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal((next==SITH ? "§c" : next==WITCH ? "§a" : "§6")+name)));
        p.playNotifySound(next==SITH ? SoundEvents.WARDEN_ROAR : SoundEvents.BEACON_POWER_SELECT,SoundSource.PLAYERS,.7f,.84f);
        p.serverLevel().sendParticles(ParticleTypes.END_ROD,p.getX(),p.getY()+1,p.getZ(),32,.55,.8,.55,.04);
        if (points>0) p.sendSystemMessage(Reward.link(Reward.RANK.line(name,
                Component.literal("+"+points+" skill point"+(points==1?"":"s")+"  [Story]")), "/story", "Continue your story"));
    }

    static void advance(ServerPlayer p) {
        Stage now=stage(p);
        if (general(p) && !data(p).getBoolean("commission")) {
            data(p).putBoolean("commission",true);
            GalacticProfile.syncIdentity(p);
            Reward.RANK.send(p,"Republic General", now==LIGHT ? "One Venator answers your call. Return to Ilum for your last vigil in /story."
                    : "Venator unlocked. Fly solo into orbit and use /venator board.");
        }
        if (now==INITIATE && JediTrials.progress(p)>=JediTrials.Stage.STRIKE.ordinal()) {
            promote(p,PADAWAN,2);
            hint(p,"Your blade is your bond. Learn Force Pull and face the three lessons in the ring.");
        } else if (now==PADAWAN && JediTrials.progress(p)>=JediTrials.Stage.DEFENCE.ordinal()) {
            promote(p,KNIGHT,3);
            hint(p,"Sera needs your help at the Temple archive. Open /story to fly to Coruscant.");
        } else if (now==HUNTER || now==SMUGGLER) {
            int done=jobs(p);
            if (done>=1 && !data(p).getBoolean("first")) {
                data(p).putBoolean("first",true);
                hint(p,"Spend skill points on field training in /story between jobs.");
                Reward.CREDITS.send(p,"First contract", Component.literal("Transfer from home   ").append(Reward.paid(Credits.add(p,350))));
            }
            if (done>=3 && !data(p).getBoolean("veteran")) {
                data(p).putBoolean("veteran",true);
                gift(p,new ItemStack(now==HUNTER ? Arsenal.DUAL_WESTAR34.get() : SpaceRegistry.FALCON.get()));
                Reward.LOOT.send(p,"Veteran",now==HUNTER ? "The Guild sends a matched pair of Westars. Jabba has a live file for you."
                        : "The Falcon is yours. There’s a message from Jori in /story.");
            }
        }
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p instanceof FakePlayer
                || !p.isAlive() || p.isSpectator() || !PowerData.root(p).contains(KEY)) return;
        FirstWatch.tick(p);
        if (p.tickCount%10==0) {
            advance(p);
            StoryGuide.sync(p,session(p));
        }
        Session s=sessions.get(p);
        if (s!=null && s.openAt>0 && p.tickCount>=s.openAt) open(p,needsEscort(stage(p)) ? 1 : 0);
        var mission=Shatterpoint.mission(p);
        if (mission!=null) Shatterpoint.tick(p,mission);
        if (Starlight.begun(p)) StarlightEncounter.tick(p);
        else Visions.tick(p,stage(p),s);
    }
    static Session visuals(ServerPlayer p) { return session(p); }
    private Campaign() {}
}
