package com.pinnacle.pop.campaigns;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.util.Reward;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;
import static com.pinnacle.pop.campaigns.Briefing.*;
import static com.pinnacle.pop.campaigns.WarTable.Mode.*;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class Campaigns {
    private static final String KEY="field_campaigns";
    private static final Map<MinecraftServer,List<Operation>> FRONTS=new HashMap<>();
    private static final Map<ServerPlayer,Long> NEXT=new WeakHashMap<>();
    private static final Map<ServerPlayer,Integer> RETRY=new WeakHashMap<>();

    static CompoundTag history(ServerPlayer p) {
        var root=PowerData.root(p);
        if (!root.contains(KEY)) root.put(KEY,new CompoundTag());
        return root.getCompound(KEY);
    }
    public static int best(ServerPlayer p,Tier tier) { return history(p).getInt("best_" + tier.name()); }
    public static int wins(ServerPlayer p) { return history(p).getInt("wins"); }
    private static List<Operation> list(ServerPlayer p) {
        return FRONTS.computeIfAbsent(p.server,k->new ArrayList<>());
    }
    static Operation active(ServerPlayer p) {
        for (var op:list(p)) if (op.contains(p)) return op;
        return null;
    }
    public static boolean squadmates(ServerPlayer p,ServerPlayer other) {
        var op=active(p);
        return op!=null && op.contains(other);
    }

    private static Operation nearby(ServerPlayer p,int radius) {
        for (var op:list(p)) if (!op.closed && op.level==p.level() && op.field.rally().closerToCenterThan(p.position(),radius))
            return op;
        return null;
    }
    private static long next(ServerPlayer p) { return NEXT.computeIfAbsent(p,k->k.getRandom().nextLong()); }
    private static int reject(ServerPlayer p,String why) {
        Reward.QUEST.send(p,"Campaigns",why);
        return 0;
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        var root=Commands.literal("campaigns").executes(ctx->open(ctx.getSource().getPlayerOrException()))
                .then(Commands.literal("join").executes(ctx->join(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("leave").executes(ctx->leave(ctx.getSource().getPlayerOrException(),"Withdrew from the front.")));
        for (var side:Side.values()) {
            root.then(Commands.literal(side.name().toLowerCase(Locale.ROOT))
                    .executes(ctx->start(ctx.getSource().getPlayerOrException(),side,Tier.PATROL))
                    .then(Commands.argument("tier",IntegerArgumentType.integer(1,3)).executes(ctx->
                            start(ctx.getSource().getPlayerOrException(),side,Tier.values()[IntegerArgumentType.getInteger(ctx,"tier")-1]))));
        }
        event.getDispatcher().register(root);
    }

    private static String ready(ServerPlayer p) {
        if (p instanceof FakePlayer || !p.isAlive() || p.isSpectator() || p.isPassenger() || p.isSleeping()
                || !p.onGround() || Police.detained(p)) return "Deploy on foot, on solid ground.";
        if (p.level().getDifficulty()==Difficulty.PEACEFUL) return "Switch off Peaceful to fight.";
        if (contract(p)==Contract.LOCKED) return "Choose a career in /story, finish the witch rites or pledge in free play.";
        return "";
    }

    static String available(ServerPlayer p,Side side,Tier tier) {
        String reason=ready(p);
        if (!reason.isEmpty()) return reason;
        if (!contract(p).allows(side)) return "Your career cannot fight for the "+side.label+".";
        if (wins(p)<tier.wins) return "Win "+tier.wins+" campaigns first.";
        if (active(p)!=null) return "Finish or leave your current operation first.";
        return "";
    }

    static Tier suggested(ServerPlayer p) {
        var goal=Quests.tracked(p);
        if (goal==Quest.SPEARHEAD && wins(p)>=Tier.SIEGE.wins) return Tier.SIEGE;
        if ((goal==Quest.BREAKTHROUGH || goal==Quest.SPEARHEAD) && wins(p)>=Tier.ASSAULT.wins) return Tier.ASSAULT;
        return Tier.PATROL;
    }

    private static int open(ServerPlayer p) {
        var op=active(p);
        var mode=op==null ? BRIEF : ACTIVE;
        if (op==null && (op=nearby(p,64))!=null) mode=JOIN;
        var side=op==null ? (contract(p)==Contract.SEPARATISTS ? Side.SEPARATISTS : Side.REPUBLIC) : op.side;
        String info=mode==ACTIVE ? "" : mode==JOIN ? op.joinIssue(p) : ready(p);
        WarTable.send(p,new WarTable.Menu(mode,contract(p),wins(p),history(p).getInt("best"),
                op==null ? next(p) : op.seed,side,op==null ? suggested(p) : op.tier,info));
        return 1;
    }

    static int start(ServerPlayer p, Side side,Tier tier) {
        String reason=available(p,side,tier);
        if (!reason.isEmpty()) return reject(p,reason);
        if (p.level().dimension()!=Level.OVERWORLD && (Galaxy.world(p.level().dimension().location())==null || Galaxy.isOrbit(p.level())))
            return reject(p,"Deploy on a planet's surface or in the Overworld.");
        if (nearby(p,180)!=null) return reject(p,"Another battle is nearby. Join within 64 blocks of its HQ or move 180 blocks away.");
        if (p.server.getTickCount()<RETRY.getOrDefault(p,0)) return reject(p,"Field scanners are recharging. Try again shortly.");
        RETRY.put(p,p.server.getTickCount()+100);
        long seed=next(p);
        var field=Battlefield.survey(p.serverLevel(),p.blockPosition(),new Random(seed));
        if (field==null) return reject(p,"Need more open ground. Try a broad plain with clear sky and space on all sides.");
        var op=new Operation(p,side,tier,field,seed);
        if (!op.deploy()) {
            op.finish(false,"Deployment obstructed. Move to open terrain.");
            return 0;
        }
        NEXT.remove(p);
        list(p).add(op);
        return 1;
    }

    static int join(ServerPlayer p) {
        var op=nearby(p,64);
        if (op==null) return reject(p,"Stand within 64 blocks of an active rally point.");
        String reason=op.joinIssue(p);
        if (!reason.isEmpty()) return reject(p,reason);
        op.join(p);
        return 1;
    }

    static int leave(ServerPlayer p,String why) {
        var op=active(p);
        if (op==null) return 0;
        op.remove(p,why);
        return 1;
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        var server=event.getServer();
        if (event.phase!=TickEvent.Phase.END || server.getTickCount()%5!=0) return;
        var operations=FRONTS.get(server);
        if (operations==null) return;
        for (var op:operations) if (!op.closed) op.tick();
        operations.removeIf(op->op.closed);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) leave(p,"Disconnected.");
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) leave(p,"Left the battlefield.");
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void duelDamage(LivingDamageEvent e) {
        if (!(e.getEntity() instanceof com.pinnacle.pop.entity.SaberDuelist)
                || !(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        var op=active(p);
        if (op!=null && op.duelist==e.getEntity()) op.record(p,Math.min(e.getAmount(),e.getEntity().getHealth()),false);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST) public static void death(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) leave(p,"Lost in action.");
        else if (e.getEntity() instanceof com.pinnacle.pop.entity.SaberDuelist && e.getSource().getEntity() instanceof ServerPlayer p) {
            var op=active(p);
            if (op!=null && op.duelist==e.getEntity()) op.record(p,0,true);
        }
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e) {
        var root=PowerData.root(e.getOriginal());
        if (root.contains(KEY)) PowerData.root(e.getEntity()).put(KEY,root.getCompound(KEY).copy());
    }
    @SubscribeEvent public static void stop(ServerStoppingEvent e) {
        var operations=FRONTS.remove(e.getServer());
        if (operations!=null) for (var op:operations) op.finish(false,"Server stopping.");
        NEXT.clear();
        RETRY.clear();
    }
}
