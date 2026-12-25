package com.pinnacle.pop.bounty;

import com.pinnacle.pop.story.FieldTraining;
import com.pinnacle.pop.mmo.GalacticFaction;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.util.Reward;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.HomePlan;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.geonosis.Geonosis;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.mandalore.Mandalore;
import com.pinnacle.pop.law.Constable;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.quest.Deed;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;

import static com.pinnacle.pop.bounty.BountyRarity.*;
import static com.pinnacle.pop.bounty.Contract.*;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class Bounties {
    private static final String KEY="hunter_ledger", ACTIVE="active";
    private Bounties() {}

    static CompoundTag ledger(Player p) {
        var root=PowerData.root(p);
        if (!root.contains(KEY)) root.put(KEY,new CompoundTag());
        return root.getCompound(KEY);
    }

    public static int wins(Player p) { return ledger(p).getInt("wins"); }

    public static Contract current(ServerPlayer p) { return job(active(p)); }
    public static boolean returning(ServerPlayer p) { return active(p).getBoolean("proof"); }
    public static boolean onContract(ServerPlayer p) { return !active(p).isEmpty(); }
    static CompoundTag active(Player p) {
        return PowerData.root(p).getCompound(KEY).getCompound(ACTIVE);
    }

    static Contract job(CompoundTag a) {
        if (!a.contains("job")) return null;
        try { return Contract.valueOf(a.getString("job")); }
        catch (IllegalArgumentException obsolete) { return null; }
    }

    private static int tell(ServerPlayer p,String line,ChatFormatting color) {
        p.sendSystemMessage(Component.literal(line).withStyle(color));
        return 0;
    }

    private static void notice(ServerPlayer p,String line,boolean good) {
        if (good) Reward.CONTRACT.send(p,"Bounty",line);
        else tell(p,line,ChatFormatting.RED);
        p.playNotifySound(good ? SoundEvents.EXPERIENCE_ORB_PICKUP : SoundEvents.BEACON_DEACTIVATE,
                SoundSource.PLAYERS,.8f,good ? 1.15f : .78f);
    }

    private static boolean available(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !Police.detained(p);
    }

    private static Contract contract(Mob actor) {
        if (actor instanceof BountyDuelist duel) return duel.job;
        return actor instanceof BountyActor mark && !mark.broker() ? mark.job() : null;
    }

    private static boolean owns(ServerPlayer p,Mob actor) {
        return actor instanceof BountyDuelist duel ? duel.owner.equals(p.getUUID())
                : actor instanceof BountyActor mark && mark.ownedBy(p);
    }

    private static void react(Mob actor,ServerPlayer p,boolean hot,boolean binding) {
        if (actor instanceof BountyDuelist duel) duel.react(p,hot,binding);
        else ((BountyActor)actor).react(p,hot,binding);
    }

    static boolean matches(ServerPlayer p,Mob actor) {
        var a=active(p);
        return owns(p,actor) && !a.getBoolean("proof") && job(a)==contract(actor)
                && a.hasUUID("actor") && actor.getUUID().equals(a.getUUID("actor"));
    }

    private static Mob find(ServerPlayer p,CompoundTag a,Contract j) {
        if (j==null || !a.hasUUID("actor")) return null;
        var level=Galaxy.level(p.server,j.world);
        if (level!=null && level.getEntity(a.getUUID("actor")) instanceof Mob actor
                && actor.isAlive() && contract(actor)==j && owns(p,actor)) return actor;
        return null;
    }

    private static boolean near(ServerPlayer p,BountyActor agent) {
        return available(p) && agent!=null && agent.broker() && agent.isAlive()
                && TatooineTowns.WORLD.equals(p.level().dimension().location()) && p.level()==agent.level()
                && p.distanceToSqr(agent)<=36 && p.hasLineOfSight(agent);
    }

    // Advance each tier’s roster independently of the frequency of its slots. Stagger the columns
    // so the rarest files never compete and reopening a board cannot reroll its offers.
    private static final BountyRarity[] LOCAL = {
            COMMON, UNCOMMON, COMMON, RARE, COMMON, UNCOMMON, COMMON, RARE, COMMON, UNCOMMON};
    private static final BountyRarity[] PALACE = {
            RARE, EPIC, RARE, LEGENDARY, RARE, EPIC, RARE, EPIC};

    public static Contract offer(ServerPlayer p,boolean hard,boolean kill) {
        var cycle=hard ? PALACE : LOCAL;
        long start=(long)p.getUUID().hashCode()+ledger(p).getInt("serial")+(kill ? 3 : 0);
        var jobs=Contract.values();
        for (int i=0;i<cycle.length;i++) {
            int slot=Math.floorMod(start+i,cycle.length);
            var tier=cycle[slot];
            var pool=java.util.Arrays.stream(jobs).filter(j -> j.hard==hard && j.kill==kill
                    && j.rarity==tier && Galaxy.level(p.server,j.world)!=null).toList();
            if (pool.isEmpty()) continue;
            long turns=Math.floorDiv(start+i,cycle.length);
            long index=0;
            for (int n=0;n<cycle.length;n++) if (cycle[n]==tier) index+=turns+(n<slot ? 1 : 0);
            return pool.get(Math.floorMod(index,pool.size()));
        }
        throw new IllegalStateException("No bounty destination available at "+issuer(hard));
    }

    private static int adjusted(Player p,int fee) {
        return Math.round(fee*GalacticProfile.creditMultiplier(p,GalacticFaction.BOUNTY_GUILD));
    }

    public static int reward(Player p,Contract j) {
        return adjusted(p,j.price+Math.min(10,wins(p))*(j.hard ? 35 : 15));
    }

    static int payment(Player p,CompoundTag file) {
        // Older saves stored an unadjusted fee in "pay" and applied the multiplier at handover.
        int fee=file.contains("quote") ? file.getInt("quote") : adjusted(p,file.getInt("pay"));
        return fee+(file.getBoolean("bonus") ? fee*15/100 : 0);
    }

    static int desk(ServerPlayer p,BountyActor agent) {
        if (!near(p,agent)) return 0;
        var l=ledger(p);
        var a=active(p);
        var j=job(a);
        if (j!=null) {
            if (j.hard!=agent.palace()) return tell(p,"This file belongs to "+issuer(j.hard)+".",ChatFormatting.GOLD);
            if (!a.getBoolean("proof")) return status(p);
            int pay=payment(p,a);
            if (pay>Credits.MAX-Credits.get(p)) return tell(p,"Make room in your credit balance before collecting.",ChatFormatting.GOLD);
            var supplies=BountyGear.reward(j);
            var inventory=new PlayerMainInvWrapper(p.getInventory());
            if (!ItemHandlerHelper.insertItemStacked(inventory,supplies,true).isEmpty())
                return tell(p,"Free a slot for your bounty supplies before collecting.",ChatFormatting.GOLD);
            l.remove(ACTIVE);
            l.putInt("wins",l.getInt("wins")+1);
            Credits.add(p,pay);
            ItemHandlerHelper.insertItemStacked(inventory,supplies,false);
            boolean bonus=a.getBoolean("bonus");
            var mission=j.hard ? GalacticLevel.Mission.PALACE : GalacticLevel.Mission.BOUNTY;
            mission.complete(p,bonus);
            if (j.hard && !j.kill) Quests.record(p,Deed.LIVE_PALACE);
            if (j.hard) Quests.record(p,Deed.PALACE_BOUNTY);
            GalacticProfile.addReputation(p,GalacticFaction.BOUNTY_GUILD,
                    j.rarity.guildRep,"Bounty completed");
            if (j.hard) {
                GalacticProfile.addReputation(p,GalacticFaction.CRIMSON_SYNDICATE,45,"Palace contract");
                if (j.kill) GalacticProfile.addReputation(p,GalacticFaction.SITH_COVENANT,30,"Assassination");
            }
            var payment = Reward.CONTRACT.line(j.kill ? "Elimination" : "Live capture",
                    Component.empty().append(j.rarity.title()).append(" • "+j.name+"   ").append(Reward.paid(pay))
                            .append("   +").append(BountyGear.description(j)));
            if (bonus) payment.append(a.getBoolean("blade") ? "   §bDuel finish  +15% credits, +50% XP" : j.kill ? "   §bLong shot  +15% credits, +50% XP" : "   §bSilent capture  +15% credits, +50% XP");
            p.sendSystemMessage(payment.withStyle(s -> s.withHoverEvent(new net.minecraft.network.chat.HoverEvent(
                    net.minecraft.network.chat.HoverEvent.Action.SHOW_TEXT, Component.literal("Contracts cleared  "+l.getInt("wins")
                    +"   •   Reputation bonus grows through ten jobs.")))));
            p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.PLAYERS,.8f,1.15f);
            return 1;
        }
        if (l.getLong("retry")>clock(p)) return tell(p,"New leads in "+((l.getLong("retry")-clock(p)+19)/20)+"s.",ChatFormatting.GOLD);
        Board.open(p,agent);
        return 1;
    }

    static int take(ServerPlayer p,int id,int index,int serial) {
        if (!(p.level().getEntity(id) instanceof BountyActor agent) || !near(p,agent)) return tell(p,"Return to your contact.",ChatFormatting.GOLD);
        var l=ledger(p);
        if (l.contains(ACTIVE) || l.getLong("retry")>clock(p) || l.getInt("serial")!=serial)
            return tell(p,"File changed. Speak to your contact again.",ChatFormatting.GOLD);
        if (index<0 || index>=Contract.values().length) return 0;
        var j=Contract.values()[index];
        if (offer(p,agent.palace(),j.kill)!=j) return 0;
        var a=new CompoundTag();
        a.putString("job",j.name());
        a.putInt("left",j.minutes()*1200);
        a.putInt("quote",reward(p,j));
        l.putInt("serial",serial+1);
        l.put(ACTIVE,a);
        notice(p,(j.kill ? "Assassination" : "Live capture")+" accepted • "+j.name,true);
        return status(p);
    }

    private static long clock(ServerPlayer p) { return p.server.overworld().getGameTime(); }

    private static String time(CompoundTag a) {
        int sec=(a.getInt("left")+19)/20;
        return sec/60+"m "+sec%60+"s";
    }

    private static String deskName(boolean hard) {
        return issuer(hard)+"  X "+deskX(hard)+"  Z "+deskZ(hard);
    }

    private static int bindTicks(Player p,Contract j) {
        return j.bindTicks()-4*FieldTraining.BINDERS.rank(p);
    }

    static int status(ServerPlayer p) {
        var a=active(p);
        var j=job(a);
        if (j==null) {
            tell(p,"Bounty offices • Tatooine • "+ledger(p).getInt("wins")+" completed",ChatFormatting.AQUA);
            tell(p,deskName(false)+"  •  Cantina, east entrance",ChatFormatting.GOLD);
            tell(p,deskName(true)+"  •  Hard jobs. Speak to Jabba on the dais.",ChatFormatting.GOLD);
            if (Galaxy.level(p.server,TatooineTowns.WORLD)==null)
                tell(p,"This server needs the Ad Astra Star Wars Planets Tatooine dimension.",ChatFormatting.RED);
            return 1;
        }
        p.sendSystemMessage(Component.empty().append(j.rarity.title()).append(" • "+j.name+" • "+j.kind()
                +" • "+j.role()+" • "+time(a)).withStyle(ChatFormatting.AQUA));
        p.sendSystemMessage(Component.empty().append(Credits.amount(payment(p,a))).append(" + ").append(BountyGear.description(j)));
        if (a.getBoolean("proof")) tell(p,"Return to "+deskName(j.hard)+" and right-click to collect.",ChatFormatting.GOLD);
        else {
            tell(p,j.planet()+" • "+j.site+"  X "+j.x+"  Z "+j.z,ChatFormatting.GOLD);
            tell(p,j==Contract.KIVA ? "Bonus • Finish with a lit saber up close or a projectile from 16+ blocks for +15% credits and +50% XP." : j.kill ? "Bonus • Finish with a projectile from 16+ blocks for +15% credits and +50% XP."
                    : "Bonus • Sneak through the bind unseen and without an alert for +15% credits and +50% XP.",ChatFormatting.AQUA);
            if (!j.kill) {
                tell(p,j==Contract.SAI ? "Stay unseen or break Sai’s guard to bind him. Keep him alive." : "Blind side only. Seen beyond "+j.closeRange()+" blocks or target killed = failure.",ChatFormatting.YELLOW);
                tell(p,"Right-click empty-handed within 3 blocks and stay close for "+bindTicks(p,j)/20f+"s.",ChatFormatting.YELLOW);
                tell(p,"Check for distant witnesses before binding. Walls block sight.",ChatFormatting.YELLOW);
            }
        }
        tell(p,j.kill ? "Kill the target yourself. Death or arrest before payment fails the job." :
                "Bring the target back alive. /bounty abandon forfeits the fee.",ChatFormatting.GRAY);
        return 1;
    }

    static int fail(ServerPlayer p,String reason) {
        var a=active(p);
        var j=job(a);
        if (j==null) return 0;
        var mark=find(p,a,j);
        var l=ledger(p);
        l.remove(ACTIVE);
        l.putLong("retry",clock(p)+200);
        if (mark!=null) mark.discard();
        notice(p,"Contract failed • "+j.name+" • "+reason,false);
        return 1;
    }

    public static void arrested(ServerPlayer p) {
        var j=job(active(p));
        if (j!=null && j.kill) fail(p,"Taken into custody");
    }

    private static void proof(ServerPlayer p,CompoundTag a,Contract j) {
        a.putBoolean("proof",true);
        a.remove("actor");
        a.remove("bind");
        if (a.getBoolean("bonus")) tell(p,(a.getBoolean("blade") ? "Duel finish" : j.kill ? "Long shot" : "Silent capture")+" • +15% credits and +50% XP on handover",ChatFormatting.AQUA);
        notice(p,(j.kill ? "Kill verified" : "Prisoner sealed in transport pod")+" • Return to "+deskName(j.hard),true);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void emberOath(net.minecraftforge.event.entity.living.LivingDamageEvent e) {
        if (e.getAmount()>0 && e.getSource().getDirectEntity() instanceof BountyDuelist duel
                && duel.job==Contract.KIVA && e.getEntity() instanceof ServerPlayer p && matches(p,duel))
            p.setSecondsOnFire(2);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void death(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            var j=job(active(p));
            if (j!=null && j.kill) fail(p,"Hunter killed");
        } else if (e.getEntity() instanceof Mob actor && contract(actor)!=null && actor.level() instanceof ServerLevel level) {
            for (var hunter : level.players()) if (matches(hunter,actor)) {
                if (!contract(actor).kill) fail(hunter,"Target died");
                else if (e.getSource().getEntity()!=hunter) fail(hunter,"Another killer claimed the mark");
                else {
                    var a=active(hunter);
                    boolean blade=actor instanceof BountyDuelist duel && duel.bladeFinish(hunter,e.getSource());
                    a.putBoolean("blade",blade);
                    a.putBoolean("bonus",blade || hunter.distanceToSqr(actor)>=16*16 &&
                            e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile);
                    com.pinnacle.pop.holonet.HoloNet.hit(hunter,contract(actor).name,contract(actor).site);
                    proof(hunter,a,contract(actor));
                }
                break;
            }
        }
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        var a=active(p);
        var actor=find(p,a,job(a));
        if (actor!=null) actor.discard();
        a.remove("actor");
        a.remove("bind");
    }

    @SubscribeEvent public static void clone(PlayerEvent.Clone e) {
        var old=PowerData.root(e.getOriginal());
        if (old.contains(KEY)) {
            var copy=old.getCompound(KEY).copy();
            copy.getCompound(ACTIVE).remove("bind");
            PowerData.root(e.getEntity()).put(KEY,copy);
        }
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("bounty").executes(ctx -> status(ctx.getSource().getPlayerOrException()))
                .then(Commands.literal("abandon").executes(ctx -> fail(ctx.getSource().getPlayerOrException(),"Abandoned")))
                .then(Commands.literal("take")
                        .then(Commands.argument("contact",IntegerArgumentType.integer())
                        .then(Commands.argument("file",IntegerArgumentType.integer(0,Contract.values().length-1))
                        .then(Commands.argument("serial",IntegerArgumentType.integer())
                                .executes(ctx -> take(ctx.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(ctx,"contact"),IntegerArgumentType.getInteger(ctx,"file"),
                                        IntegerArgumentType.getInteger(ctx,"serial"))))))));
    }

    static boolean seen(Mob actor,ServerPlayer p,Contract j) {
        Vec3 toward=p.getEyePosition().subtract(actor.getEyePosition());
        double range=j.sight()*(p.isShiftKeyDown() ? .8 : 1);
        if (toward.lengthSqr()>range*range || p.isInvisible()) return false;
        Vec3 look=Vec3.directionFromRotation(0,actor.getYHeadRot());
        return look.dot(toward.normalize())>(j.hard ? .48 : .65) && actor.hasLineOfSight(p);
    }

    // A bystander sees a crime only while the binders are actually closing.
    // Check the head direction first so walls and blind corners offer reliable cover.
    static boolean witness(ServerPlayer p,Contract j) {
        if (p.isInvisible()) return false;
        int far=j.hard ? 22 : 16;
        for (var mob:p.level().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(far),
                m->m.isAlive() && !m.isSleeping() && (m instanceof Constable || m instanceof AbstractVillager
                        || m instanceof Inhabitant citizen && citizen.kind.citizen()))) {
            double d=mob.distanceToSqr(p);
            if (d<=j.closeRange()*j.closeRange() || d>far*far) continue;
            var aim=p.getEyePosition().subtract(mob.getEyePosition()).normalize();
            if (aim.dot(Vec3.directionFromRotation(mob.getXRot(),mob.getYHeadRot()))>.83 && mob.hasLineOfSight(p)) return true;
        }
        return false;
    }

    static void alert(ServerPlayer p,Mob actor) {
        if (!matches(p,actor)) return;
        var a=active(p);
        if (!a.getBoolean("hot")) {
            a.putBoolean("hot",true);
            actor.playSound(SoundEvents.NOTE_BLOCK_BIT.value(),1,.55f);
            String warning=switch (contract(actor)) {
                case KIVA -> "Kiva draws Ember Oath. Watch for counters!";
                case SAI -> "Sai spotted you. Break his guard to take him alive.";
                default -> contract(actor).armed ? "Spotted! Your mark is armed." : "Spotted! Your mark is running.";
            };
            tell(p,warning,ChatFormatting.RED);
        }
    }

    static void bind(ServerPlayer p,Mob actor) {
        if (!matches(p,actor)) {
            tell(p,"This mark belongs to another hunter.",ChatFormatting.GRAY);
            return;
        }
        if (contract(actor).kill) {
            tell(p,"This contract requires a confirmed kill.",ChatFormatting.GOLD);
            return;
        }
        if (!available(p) || p.isPassenger() || p.distanceToSqr(actor)>9 || !p.hasLineOfSight(actor)
                || !p.getMainHandItem().isEmpty()) {
            tell(p,"Get within three blocks on foot with an empty main hand.",ChatFormatting.YELLOW);
            return;
        }
        var a=active(p);
        if (a.getInt("bind")>0 || clock(p)<a.getLong("reset")) return;
        if (actor instanceof BountyDuelist duel && (a.getBoolean("hot") || seen(actor,p,duel.job))
                && !duel.vulnerable(p)) {
            alert(p,actor);
            tell(p,"Break Sai’s guard, then switch to an empty hand.",ChatFormatting.YELLOW);
            return;
        }
        a.putBoolean("silent",!a.getBoolean("hot") && p.isShiftKeyDown() && !seen(actor,p,contract(actor)));
        a.putInt("bind",1);
        actor.playSound(SoundEvents.CHAIN_PLACE,.85f,1.2f);
    }

    static void watch(ServerPlayer p,Mob actor) {
        if (!matches(p,actor)) return;
        var j=contract(actor);
        var a=active(p);
        a.putFloat("hp",actor.getHealth());
        a.putLong("pos",actor.blockPosition().asLong());
        if (!available(p)) {
            a.remove("bind");
            if (actor instanceof BountyDuelist duel) duel.react(p,false,true);
            actor.getNavigation().stop();
            return;
        }
        int binding=a.getInt("bind");
        boolean hot=a.getBoolean("hot");
        double d=p.distanceToSqr(actor);
        if (binding>0) {
            if (!p.isShiftKeyDown() || hot) a.remove("silent");
            if ((binding==1 || binding%5==0) && witness(p,j)) {
                fail(p,"A distant witness saw the restraints");
                return;
            }
            if (d>12.25 || !p.hasLineOfSight(actor) || p.isPassenger() || !p.getMainHandItem().isEmpty()
                    || p.hurtTime>0 || actor.hurtTime>0) {
                a.remove("bind");
                a.putLong("reset",clock(p)+30);
                alert(p,actor);
                tell(p,"Binders slipped. Stay close, unhurt and empty-handed.",ChatFormatting.GOLD);
            } else if (binding>=bindTicks(p,j)) {
                a.putBoolean("bonus",a.getBoolean("silent"));
                proof(p,a,j);
                actor.playSound(SoundEvents.IRON_TRAPDOOR_CLOSE,1,.6f);
                actor.discard();
            } else {
                react(actor,p,true,true);
                if (binding%4==1) track(p,(a.getBoolean("silent") ? "Silent capture • " : "Restraining ")+j.name+"   "+(binding*100/bindTicks(p,j))+"%",ChatFormatting.AQUA);
                a.putInt("bind",binding+1);
            }
            return;
        }
        if (!hot && (seen(actor,p,j) || d<3 && !p.isShiftKeyDown() && actor.hasLineOfSight(p))) {
            if (j.kill || j.jedi() || d<=j.closeRange()*j.closeRange()) alert(p,actor);
            hot=true;
        }
        if (hot && !j.kill && !j.jedi() && d>j.closeRange()*j.closeRange() && actor.hasLineOfSight(p)
                && d<=j.sight()*j.sight() && !p.isInvisible()) {
            fail(p,"Identified from too far away");
            return;
        }
        react(actor,p,hot,false);
    }

    private static void track(ServerPlayer p,String line,ChatFormatting color) {
        p.displayClientMessage(Component.literal(line).withStyle(color),true);
    }

    private static String bearing(ServerPlayer p,int x,int z) {
        double dx=x+.5-p.getX(),dz=z+.5-p.getZ();
        int i=Math.floorMod((int)Math.round(Math.atan2(dx,-dz)*4/Math.PI),8);
        return Math.round(Math.hypot(dx,dz))+"m "+DIRECTIONS[i];
    }
    private static final String[] DIRECTIONS={"N","NE","E","SE","S","SW","W","NW"};

    private static void guide(ServerPlayer p,CompoundTag a,Contract j,Mob actor) {
        if (a.getInt("bind")>0) return;
        boolean done=a.getBoolean("proof");
        boolean here=p.level().dimension().location().equals(done ? TatooineTowns.WORLD : j.world);
        String line;
        if (done) line=issuer(j.hard)+" • "+(here ? bearing(p,deskX(j.hard),deskZ(j.hard)) : "Return to Tatooine");
        else if (!here) line=j.planet()+" • "+j.site;
        else {
            var at=actor!=null ? actor.blockPosition() : destination(a,j);
            String state=a.getBoolean("hot") ? "ALERT" : actor!=null && !actor.hasLineOfSight(p) ? "COVER" : "UNSEEN";
            if (!j.kill && actor!=null && p.distanceToSqr(actor)<=9) {
                state=actor instanceof BountyDuelist duel && a.getBoolean("hot") && !duel.vulnerable(p)
                        ? "Break guard to capture" : witness(p,j) ? "Witness watching! Wait" : "Right-click empty hand";
            }
            else if (j==Contract.SAI && a.getBoolean("hot")) state="Duel • Take alive";
            else if (!j.kill) state+=" • blind approach to "+j.closeRange()+"m";
            else if (actor!=null && p.distanceToSqr(actor)>=16*16) state+=" • Long shot +15% cr, +50% XP";
            line=j.name+" • "+bearing(p,at.getX(),at.getZ())+" • "+state;
        }
        track(p,line+" • "+time(a),a.getBoolean("hot") && !done ? ChatFormatting.GOLD : ChatFormatting.AQUA);
    }

    private static BlockPos destination(CompoundTag a,Contract j) {
        return a.contains("pos") ? BlockPos.of(a.getLong("pos")) : new BlockPos(j.x,0,j.z);
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()) return;
        if (p.tickCount%40==0 && TatooineTowns.WORLD.equals(p.level().dimension().location())) {
            contact(p,false);
            contact(p,true);
        }
        var root=PowerData.root(p);
        if (!root.contains(KEY) || !root.getCompound(KEY).contains(ACTIVE)) return;
        var a=active(p);
        var j=job(a);
        if (j==null) { ledger(p).remove(ACTIVE); return; }
        if (j.kill && Police.detained(p)) { arrested(p); return; }
        int left=a.getInt("left")-1;
        if (left<=0) { fail(p,"Deadline missed"); return; }
        a.putInt("left",left);
        if (left%10!=0) return;
        var actor=find(p,a,j);
        if (!a.getBoolean("proof") && actor==null && j.world.equals(p.level().dimension().location()) && available(p)) {
            a.remove("bind");
            var dest=destination(a,j);
            if (horizontal(p,dest.getX(),dest.getZ())<60*60) {
                actor=spawn(p,j.ordinal(),dest.getX(),dest.getZ(),a);
                if (actor!=null) {
                    a.putUUID("actor",actor.getUUID());
                    tell(p,j.name+" located. "+(j.kill ? "Confirm the kill." :
                            "Watch their facing. Keep cover until "+j.closeRange()+"m."),ChatFormatting.YELLOW);
                }
            }
        }
        if (!Police.detained(p) && (left%20==0 || actor!=null && p.distanceToSqr(actor)<36))
            guide(p,a,j,actor);
    }

    private static double horizontal(ServerPlayer p,int x,int z) {
        double dx=x+.5-p.getX(), dz=z+.5-p.getZ();
        return dx*dx+dz*dz;
    }

    static void contact(ServerPlayer p,boolean palace) {
        int x=deskX(palace), z=deskZ(palace);
        if (horizontal(p,x,z)>48*48) return;
        var level=p.serverLevel();
        var area=new AABB(x-9,level.getMinBuildHeight(),z-9,x+10,level.getMaxBuildHeight(),z+10);
        if (!level.getEntitiesOfClass(BountyActor.class,area,b -> b.broker() && b.palace()==palace).isEmpty()) return;
        spawn(p,palace ? BountyActor.JABBA : BountyActor.GINGAR,x,z,null);
    }

    private static int walkY(ServerLevel level) {
        var world=level.dimension().location();
        if (world.equals(Bespin.WORLD)) return Bespin.STREET;
        if (world.equals(Kessel.WORLD)) return Kessel.PORT.getY();
        if (world.equals(Geonosis.WORLD)) return Geonosis.PORT.getY();
        if (world.equals(Mandalore.WORLD)) return Mandalore.PORT.getY();
        return world.equals(Naboo.WORLD) ? Naboo.PORT.getY() : Coruscant.PORT.getY();
    }

    /** Prefer public walking planes. In pre-palace saves, station Jabba on open terrain. */
    static Mob spawn(ServerPlayer p,int role,int x,int z,CompoundTag a) {
        var level=p.serverLevel();
        boolean desert=TatooineTowns.WORLD.equals(level.dimension().location());
        boolean court=role==BountyActor.JABBA;
        if (!level.hasChunkAt(new BlockPos(x,0,z))) return null;
        int floor=court ? TatooineTowns.courtFloor(level) : 0;
        boolean cantina=role==BountyActor.GINGAR;
        if (cantina) floor=TatooineTowns.portFloor(level);
        boolean inside=cantina && level.getBlockState(new BlockPos(x,floor,z)).is(Blocks.PACKED_MUD);
        boolean built=court && level.getBlockState(new BlockPos(x,floor+1,z)).is(Blocks.MUD_BRICKS);
        var job=role<0 ? null : Contract.values()[role];
        var type=job!=null && job.jedi() ? (job.kill ? ModEntities.SITH_LORD.get() : ModEntities.JEDI_KNIGHT.get())
                : court ? ModEntities.JABBA.get() : ModEntities.BOUNTY_ACTOR.get();
        for (int r=0;r<=(role<0 ? 3 : 7);r++) {
            for (int dx=-r;dx<=r;dx++) for (int dz=-r;dz<=r;dz++) {
                if (Math.max(Math.abs(dx),Math.abs(dz))!=r) continue;
                var at=new BlockPos(x+dx,0,z+dz);
                if (!level.isPositionEntityTicking(at) || !level.hasChunksAt(at.offset(-1,0,-1),at.offset(1,0,1))) continue;
                if (inside) at=at.atY(floor+1);
                else if (built) at=at.atY(floor+2);
                else if (desert) at=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,at);
                else at=at.atY(walkY(level));
                if (!level.getWorldBorder().isWithinBounds(at) || level.isOutsideBuildHeight(at)
                        || Coruscant.CITY.equals(level.dimension().location()) &&
                           HomePlan.roomAt(at.getX(),at.getY(),at.getZ())!=null) continue;
                var ground=level.getBlockState(at.below());
                if (!ground.isFaceSturdy(level,at.below(),Direction.UP) || !ground.getFluidState().isEmpty()
                        || ground.is(Blocks.CACTUS) || ground.is(Blocks.MAGMA_BLOCK)
                        || !level.isEmptyBlock(at) || !level.isEmptyBlock(at.above())) continue;
                var pos=Vec3.atBottomCenterOf(at);
                var box=type.getDimensions().makeBoundingBox(pos);
                if (!level.noCollision(box) || !level.getEntities(null,box).isEmpty()) continue;
                float hp=a==null ? 0 : a.getFloat("hp");
                Mob actor;
                if (job!=null && job.jedi()) actor=new BountyDuelist(p,job,pos,hp);
                else {
                    if (!(type.create(level) instanceof BountyActor mark)) return null;
                    mark.place(role,pos,p,hp);
                    actor=mark;
                }
                if (level.addFreshEntity(actor)) return actor;
            }
        }
        return null;
    }
}
