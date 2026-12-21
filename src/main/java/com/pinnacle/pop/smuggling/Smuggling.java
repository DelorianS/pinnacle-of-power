package com.pinnacle.pop.smuggling;

import com.pinnacle.pop.story.FieldTraining;
import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.util.Reward;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.net.SpicePacket;
import static com.pinnacle.pop.net.SpicePacket.*;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Arrays;
import java.util.List;

/**
 * A consignment is sealed mission cargo. Its manifest follows the runner across saves, death
 * and transfers. It cannot be traded, copied, dumped before a scan or claimed by another crew member.
 */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class Smuggling {
    private static final String KEY="spice_runner", JOB="consignment";
    private static final String SESSION="pop_freight_screen";

    private static CompoundTag data(Player p) {
        var root=PowerData.root(p);
        if (!root.contains(KEY)) root.put(KEY,new CompoundTag());
        return root.getCompound(KEY);
    }

    private static long now(ServerPlayer p) { return p.server.overworld().getGameTime(); }
    private static int seconds(long ticks) { return (int)Math.max(0,(ticks+19)/20); }
    private static ResourceLocation here(ServerPlayer p) { return FalconCabin.location(p); }
    private static ResourceLocation destination(CompoundTag job) {
        return job.getBoolean("capital") ? Coruscant.CITY : Naboo.WORLD;
    }

    private static String city(ResourceLocation id) {
        if (id.equals(Coruscant.CITY)) return "Coruscant";
        if (id.equals(Naboo.WORLD)) return "Naboo";
        return "Offworld";
    }

    private static String coords(BlockPos pos) {
        return pos==null ? "Coruscant / Naboo" : pos.getX()+", "+pos.getY()+", "+pos.getZ();
    }

    public static int deliveries(Player p) { return data(p).getInt("completed"); }
    public static boolean carrying(ServerPlayer p) { return !cargo(p).isEmpty(); }
    static CompoundTag cargo(ServerPlayer p) { return data(p).getCompound(JOB); }

    /** Shared by story cues and pinned freight quests. Reading a manifest never reserves an offer. */
    public enum FreightStep { BOOK, PACK, FLY, INSPECTION, DELIVER, CUSTOMS, VERDICT }
    public record FreightGuide(boolean capital, FreightStep step) {
        public ResourceLocation world() { return capital ? Coruscant.CITY : Naboo.WORLD; }
        public String planet() { return city(world()); }
        public BlockPos marker() { return step==FreightStep.CUSTOMS ? Ports.customs(world()) : Ports.broker(world()); }
        public String task() {
            return switch (step) {
                case BOOK -> "Meet the "+planet()+" fixer at "+coords(marker());
                case PACK -> "Pack with /spice before flying to "+planet();
                case FLY -> "Fly to "+planet()+" with your shipment";
                case INSPECTION -> "Match the scan band with the freight key";
                case VERDICT -> "Await the customs scan result";
                case DELIVER -> "Deliver to the "+planet()+" fixer at "+coords(marker());
                case CUSTOMS -> "Clear charges at "+coords(marker())+" or use a spoof";
            };
        }
    }

    public static FreightGuide guide(ServerPlayer p) {
        var job=PowerData.root(p).getCompound(KEY).getCompound(JOB);
        if (job.isEmpty()) {
            boolean flagged=charges(p)>0 && !spoofed(p);
            return new FreightGuide(Coruscant.CITY.equals(here(p)),flagged ? FreightStep.CUSTOMS : FreightStep.BOOK);
        }
        var step=job.contains("inspect") ? (job.getInt("pulse")>0 ? FreightStep.INSPECTION : FreightStep.VERDICT)
                : job.getBoolean("cleared") ? FreightStep.DELIVER
                : stash(job)==Stash.LOOSE ? FreightStep.PACK : FreightStep.FLY;
        return new FreightGuide(job.getBoolean("capital"),step);
    }

    private static Place place(ServerPlayer p) {
        if (FalconCabin.inside(p.level())) return Place.REMOTE;
        var id=here(p);
        var broker=Ports.broker(id);
        if (broker==null) return Place.REMOTE;
        var customs=Ports.customs(id);
        if (broker.closerToCenterThan(p.position(),6) && p.level().hasChunkAt(broker) && p.level().getBlockState(broker).is(SmugglingRegistry.BROKER.get()))
            return Place.BROKER;
        if (customs.closerToCenterThan(p.position(),6) && p.level().hasChunkAt(customs) && p.level().getBlockState(customs).is(SmugglingRegistry.CUSTOMS.get()))
            return Place.CUSTOMS;
        return Place.REMOTE;
    }

    static int charges(Player p) {
        return (int)PlayerIdentity.crimes(p).stream().filter(PlayerIdentity::spiceCharge).count();
    }

    private static int price(int crimes) { return crimes==0 ? 0 : 200+crimes*150; }

    public static boolean spoofed(ServerPlayer p) {
        return com.pinnacle.pop.power.Playtest.active(p) || PowerData.root(p).getCompound(KEY).getLong("aliasEnd")>now(p);
    }

    /** Ordinary sales, depositing chips and travel remain available even with a record. */
    public static boolean canPurchase(ServerPlayer p) {
        if (charges(p)==0 || spoofed(p)) return true;
        p.sendSystemMessage(Component.translatable("smuggling.pinnacleofpower.restricted").withStyle(ChatFormatting.RED));
        return false;
    }

    private static boolean falcon(ServerPlayer p) {
        return p.getVehicle() instanceof Starship s && s.isFalcon();
    }

    private static Stash stash(CompoundTag job) {
        int i=job.getInt("stash");
        return i<0 || i>=Stash.values().length ? Stash.LOOSE : Stash.values()[i];
    }

    // Both authorities publish probabilities. Botanical cargo draws closer scrutiny on Naboo,
    // while Judicial Customs is equipped to distinguish droid parts on Coruscant.
    static int risk(CompoundTag job, Stash stash) {
        return risk(null, job, stash);
    }

    static int risk(Player p, CompoundTag job, Stash stash) {
        boolean capital=job.getBoolean("capital");
        int base=switch (stash) {
            case LOOSE -> capital ? 53 : 49;
            case DROID -> capital ? 37 : 17;
            case BOTANICAL -> capital ? 16 : 39;
            case FALCON -> capital ? 8 : 6;
        };
        int delta = p != null ? com.pinnacle.pop.mmo.GalacticProfile.customsRiskDelta(p) : 0;
        int chance=Math.max(3, Math.min(95, base+2*(job.getInt("units")-3)+job.getInt("heat")+delta));
        if (job.getInt("pulse")!=HIT) return chance;
        int remaining=50-(p==null ? 0 : 10*FieldTraining.SIGNAL.rank(p));
        return (chance*remaining+99)/100;
    }

    public static void open(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator()) return;
        advance(p);
        new Reply(true,view(p,"")).send(p);
    }

    // Store the context of the last quote on this connection's player, not in a global player map.
    // A second click cannot spend again, and changing cities cannot redeem a different listing.
    static View view(ServerPlayer p,String notice) {
        var player=data(p);
        long clock=now(p);
        var id=here(p);
        Place at=place(p);
        boolean active=player.contains(JOB);
        var job=player.getCompound(JOB);
        boolean toCapital=active ? job.getBoolean("capital") : id.equals(Naboo.WORLD);
        int crimes=charges(p);
        var session=new CompoundTag();
        long stamp=p.getRandom().nextLong();
        session.putLong("stamp",stamp);
        session.putString("dimension",id.toString());
        session.putInt("place",at.ordinal());
        session.putLong("shift",clock/FreightBoard.PERIOD);
        session.putInt("charges",crimes);
        var board=FreightBoard.get(p.server,clock);
        session.putInt("heat",board.heat(toCapital));
        p.getPersistentData().put(SESSION,session);
        Offer booked=active ? new Offer(job.getString("name"),job.getInt("units"),job.getInt("pay"),
                seconds(job.getLong("deadline")-clock),0) : null;
        if (job.contains("inspect")) notice="Inspection in progress. Manifest sealed.";
        else if (notice.isEmpty() && !active && at==Place.BROKER && board.heat(toCapital)>0)
            notice="Port alert. Higher fees and inspection risk until rotation.";
        return new View(stamp,at,toCapital,city(id),coords(Ports.broker(id)),coords(Ports.customs(id)),
                Credits.get(p),crimes,price(crimes),com.pinnacle.pop.power.Playtest.active(p)?-1:seconds(player.getLong("aliasEnd")-clock),player.getInt("completed"),
                seconds(FreightBoard.PERIOD-clock%FreightBoard.PERIOD),
                at==Place.BROKER && !active ? board.offers(player,toCapital) : List.of(),
                booked,job.getBoolean("cleared") && id.equals(destination(job)),falcon(p),
                active ? Arrays.stream(Stash.values()).map(s -> risk(p,job,s)).toList() : List.of(),stash(job),
                (int)Math.max(0,job.getLong("inspect")-clock),job.getInt("pulse"),notice);
    }

    public static void request(ServerPlayer p,SpicePacket m) {
        if (!p.isAlive() || p.isSpectator()) return;
        var session=p.getPersistentData().getCompound(SESSION);
        if (!session.contains("stamp") || m.stamp()!=session.getLong("stamp")) return;
        p.getPersistentData().remove(SESSION);
        advance(p);
        Place at=place(p);
        String notice;
        if (m.action()==Action.PULSE) {
            // Ships move between port zones during landing. Validate the destination and live scan itself.
            var job=cargo(p);
            if (!job.contains("inspect") || !here(p).equals(destination(job)) || job.getInt("pulse")<=0) return;
            long elapsed=SCAN_TICKS-(job.getLong("inspect")-now(p));
            int start=job.getInt("pulse");
            // Small server-side allowance for the round trip. Never accept client timing or reroll the draw.
            boolean hit=elapsed>=start && elapsed<start+PULSE_WIDTH+4;
            job.putInt("pulse",hit ? HIT : MISSED);
            sound(p,hit);
            notice="";
        }
        else if (m.action()==Action.REFRESH) notice="";
        else if (!session.getString("dimension").equals(here(p).toString()) || session.getInt("place")!=at.ordinal()
                || charges(p)!=session.getInt("charges")) notice="Location or record changed. Check your selection.";
        else notice=act(p,at,m,session);
        new Reply(false,view(p,notice)).send(p);
    }

    private static String act(ServerPlayer p,Place at,SpicePacket m,CompoundTag session) {
        var player=data(p);
        var job=player.getCompound(JOB);
        long clock=now(p);
        if (job.contains("inspect")) return "Inspection in progress.";
        if (m.action()==Action.BRIBE) {
            int price=price(charges(p));
            if (at!=Place.CUSTOMS || price==0) return "Visit a customs station with an open charge.";
            if (!Credits.spend(p,price)) return "Insufficient credits.";
            PlayerIdentity.clearSpiceCharges(p);
            player.remove("aliasEnd");
            sound(p,true);
            return "Spice charges erased. Trading access restored.";
        }
        if (m.action()==Action.ABANDON || m.action()==Action.PACK) {
            if (!player.contains(JOB)) return "No active shipment.";
            if (m.action()==Action.ABANDON) {
                removeJob(p,player);
                return "Freight recalled. Booking forfeited.";
            }
            if (job.getBoolean("cleared") || here(p).equals(destination(job))) return "Packing is closed at destination.";
            return pack(p,job,m.index());
        }
        if (at!=Place.BROKER) return "Stand beside a freight fixer.";
        return switch (m.action()) {
            case ACCEPT -> {
                if (player.contains(JOB)) yield "Finish your current delivery first.";
                if (charges(p)>0 && !spoofed(p)) yield "Record flagged. Use a spoof or visit customs.";
                var board=FreightBoard.get(p.server,clock);
                boolean capital=here(p).equals(Naboo.WORLD);
                if (clock/FreightBoard.PERIOD!=session.getLong("shift") || board.heat(capital)!=session.getInt("heat"))
                    yield "Offers changed. Review the new terms.";
                var to=capital ? Coruscant.CITY : Naboo.WORLD;
                if (Galaxy.world(to)==null || !Galaxy.reachable(p.server).contains(Galaxy.world(to))) yield "Route unavailable.";
                var offer=board.reserve(player,capital,m.index());
                if (offer==null) yield "No slots left on that run.";
                job.putBoolean("capital",capital);
                job.putString("name",offer.name());
                job.putInt("pay",offer.credits());
                job.putInt("units",offer.units());
                job.putInt("heat",board.heat(capital));
                job.putLong("deadline",clock+offer.seconds()*20L);
                player.put(JOB,job);
                sound(p,true);
                yield "Spice loaded. Choose a cover before entering "+city(to)+".";
            }
            case DELIVER -> {
                if (!player.contains(JOB) || !job.getBoolean("cleared") || !here(p).equals(destination(job)))
                    yield "Deliver to the destination fixer after customs.";
                int pay=Math.round(job.getInt("pay")*com.pinnacle.pop.mmo.GalacticProfile.creditMultiplier(p,com.pinnacle.pop.mmo.GalacticFaction.CRIMSON_SYNDICATE));
                if (Credits.MAX-Credits.get(p)<pay) yield "Make room in your account first.";
                removeJob(p,player);
                player.putInt("completed",player.getInt("completed")+1);
                Credits.add(p,pay);
                GalacticLevel.Mission.FREIGHT.complete(p,job.getInt("pulse")==HIT);
                Reward.CONTRACT.send(p,"Freight delivered",Component.literal(job.getString("name")+"   ").append(Reward.paid(pay)));
                com.pinnacle.pop.mmo.GalacticProfile.addReputation(p,com.pinnacle.pop.mmo.GalacticFaction.CRIMSON_SYNDICATE,95,"Spice delivered");
                sound(p,true);
                yield job.getString("name")+" delivered. Earned "+pay+" credits.";
            }
            case SPOOF -> {
                if (charges(p)==0 || spoofed(p)) yield "No new cover ID needed.";
                if (!Credits.spend(p,SpicePacket.SPOOF_COST)) yield "Insufficient credits.";
                player.putLong("aliasEnd",clock+6000);
                player.putString("alias",PlayerIdentity.chainCode(java.util.UUID.randomUUID()));
                sound(p,true);
                yield "Cover ID active for five minutes. Record retained.";
            }
            case BUY_FALCON -> {
                int slot=p.getInventory().getFreeSlot();
                if (slot<0) yield "Free one inventory slot first.";
                if (!Credits.spend(p,SpicePacket.FALCON_COST)) yield "Insufficient credits.";
                p.getInventory().setItem(slot,new ItemStack(SpaceRegistry.FALCON.get()));
                p.containerMenu.broadcastChanges();
                sound(p,true);
                yield "Fillennium Falcon acquired. Deploy on open ground.";
            }
            default -> "";
        };
    }

    private static void removeJob(ServerPlayer p,CompoundTag player) {
        FalconCabin.release(p,player.getCompound(JOB));
        player.remove(JOB);
    }

    private static String pack(ServerPlayer p,CompoundTag job,int index) {
        if (index<0 || index>=Stash.values().length) return "Unknown compartment.";
        var cover=Stash.values()[index];
        if (job.contains("locker")) return "Retrieve your spice at its floor hatch first.";
        if (cover==Stash.FALCON) return "Sneak-use the Falcon, open a floor hatch and use the recess.";
        if (cover==stash(job)) return "Already packed there.";
        if (cover!=Stash.LOOSE) {
            var part=cover==Stash.DROID ? Items.REDSTONE : Items.FLOWERING_AZALEA;
            if (p.getInventory().clearOrCountMatchingItems(stack -> stack.is(part) && !stack.hasTag(),1,
                    p.inventoryMenu.getCraftSlots())!=1) return "Missing one "+part.getDescription().getString()+".";
            p.containerMenu.broadcastChanges();
        }
        job.remove("hull");
        job.putInt("stash",index);
        return "Cargo packed. Detection risk "+risk(p,job,cover)+"%.";
    }

    /** Called after remount, and on the first server tick for arrivals through another transport. */
    public static void arrive(ServerPlayer p) {
        if (PowerData.root(p).getCompound(KEY).contains(JOB)) advance(p);
    }

    // A single persisted draw. Inspection starts before the client can change the loadout.
    private static void inspect(ServerPlayer p, CompoundTag job, long clock) {
        var cover=stash(job);
        if (cover==Stash.FALCON && !(job.hasUUID("hull") && job.getUUID("hull").equals(FalconCabin.hull(p))) && (!(p.getVehicle() instanceof Starship s) || !s.isFalcon()
                || !job.hasUUID("hull") || !job.getUUID("hull").equals(s.vesselId()))) {
            FalconCabin.release(p,job);
            job.putInt("stash",Stash.LOOSE.ordinal());
            p.sendSystemMessage(Component.translatable("smuggling.pinnacleofpower.hull").withStyle(ChatFormatting.RED));
        }
        job.putInt("draw",p.getRandom().nextInt(100));
        job.putInt("pulse",38+p.getRandom().nextInt(26));
        job.putLong("inspect",clock+SCAN_TICKS);
        new Reply(false,view(p,"")).send(p);
        p.sendSystemMessage(Component.translatable("smuggling.pinnacleofpower.scan",authority(job),
                risk(p,job,stash(job))).withStyle(ChatFormatting.GOLD));
    }

    private static Component authority(CompoundTag job) {
        return Component.translatable(job.getBoolean("capital") ? "smuggling.pinnacleofpower.coruscant_inspector"
                : "smuggling.pinnacleofpower.naboo_inspector");
    }

    private static void sound(ServerPlayer p,boolean success) {
        p.playNotifySound(success ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.ANVIL_LAND,
                SoundSource.PLAYERS,.55f,success ? 1.15f : .7f);
    }

    private static void resolve(ServerPlayer p,CompoundTag player,CompoundTag job,long clock) {
        boolean caught=job.getInt("draw")<risk(p,job,stash(job));
        job.remove("inspect");
        job.remove("draw");
        var to=destination(job);
        sound(p,!caught);
        String result;
        if (caught) {
            removeJob(p,player);
            player.remove("aliasEnd");
            PlayerIdentity.chargeSpice(p,city(to));
            FreightBoard.get(p.server,clock).alert(job.getBoolean("capital"));
            p.sendSystemMessage(Component.translatable("smuggling.pinnacleofpower.bust",authority(job),
                    coords(Ports.customs(to)),price(charges(p))).withStyle(ChatFormatting.RED));
            result="Spice seized. Trading restricted. Visit customs or a fixer.";
            // Anonymous port bulletin. No crew names or private identities are disclosed.
            var level=Galaxy.level(p.server,to);
            if (level!=null) for (var nearby : level.players()) {
                if (nearby!=p && Ports.customs(to).closerToCenterThan(nearby.position(),160))
                    nearby.displayClientMessage(Component.translatable("smuggling.pinnacleofpower.alert",authority(job))
                            .withStyle(ChatFormatting.GOLD),true);
            }
        } else {
            if (clock>=job.getLong("deadline")) {
                removeJob(p,player);
                p.sendSystemMessage(Component.translatable("smuggling.pinnacleofpower.expired",job.getString("name")));
                new Reply(false,view(p,"Contract expired. Freight recalled.")).send(p);
                return;
            }
            job.putBoolean("cleared",here(p).equals(to));
            if (job.getInt("pulse")==HIT && job.getBoolean("cleared"))
                Reward.CONTRACT.send(p,"Signal matched","Deliver the shipment for 50% more Galactic XP.");
            result="Inspection passed. Report to the destination fixer.";
            p.sendSystemMessage(Component.translatable("smuggling.pinnacleofpower.passed",authority(job),
                    coords(Ports.broker(to))).withStyle(ChatFormatting.GREEN));
        }
        new Reply(false,view(p,result)).send(p);
    }

    static void advance(ServerPlayer p) {
        var player=data(p);
        long clock=now(p);
        if (player.contains("aliasEnd") && player.getLong("aliasEnd")<=clock) {
            player.remove("aliasEnd");
            p.sendSystemMessage(Component.translatable("smuggling.pinnacleofpower.expired_alias").withStyle(ChatFormatting.GOLD));
        }
        if (!player.contains(JOB)) return;
        var job=player.getCompound(JOB);
        // A pending inspection survives departure, timeout, reconnect and respawn.
        if (job.contains("inspect")) {
            if (clock>=job.getLong("inspect")) resolve(p,player,job,clock);
            return;
        }
        if (clock>=job.getLong("deadline")) {
            removeJob(p,player);
            p.sendSystemMessage(Component.translatable("smuggling.pinnacleofpower.expired",job.getString("name"))
                    .withStyle(ChatFormatting.RED));
        } else if (!here(p).equals(destination(job))) job.remove("cleared");
        else if (!job.getBoolean("cleared")) inspect(p,job,clock);
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isAlive()) return;
        var player=PowerData.root(p);
        if (!player.contains(KEY)) return;
        player=player.getCompound(KEY);
        if (!player.contains(JOB) && !player.contains("aliasEnd")) return;
        advance(p);
        if (!player.contains(JOB)) return;
        var job=player.getCompound(JOB);
        if (job.contains("inspect")) {
            long ticks=job.getLong("inspect")-now(p);
            if (job.getInt("pulse")>0 && ticks==SCAN_TICKS-job.getInt("pulse"))
                p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(),SoundSource.PLAYERS,.9f,1.65f);
            if (ticks%10!=0) return;
            int bars=(int)Math.min(10,Math.max(0,10-ticks/10));
            p.playNotifySound(SoundEvents.NOTE_BLOCK_PLING.value(),SoundSource.PLAYERS,.32f,.6f+bars*.1f);
        } else if (p.tickCount%120==0) {
            int left=seconds(job.getLong("deadline")-now(p));
            String target=job.getBoolean("cleared") ? coords(Ports.broker(here(p))) : city(destination(job));
            p.displayClientMessage(Component.translatable("smuggling.pinnacleofpower.track",job.getInt("units"),target,
                    left/60,String.format(java.util.Locale.ROOT,"%02d",left%60))
                    .withStyle(left<60 ? ChatFormatting.RED : ChatFormatting.GOLD),true);
        }
    }

    @SubscribeEvent public static void clone(PlayerEvent.Clone e) {
        var old=PowerData.root(e.getOriginal());
        if (old.contains(KEY)) PowerData.root(e.getEntity()).put(KEY,old.getCompound(KEY).copy());
    }

    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (e.getFrom().location().equals(FalconCabin.DECK) || e.getTo().location().equals(FalconCabin.DECK)) return;
        var player=PowerData.root(p).getCompound(KEY);
        if (player.contains(JOB)) player.getCompound(JOB).remove("cleared");
        if (Ports.broker(here(p))!=null && (player.contains(JOB) || !e.getFrom().location().equals(com.pinnacle.pop.fleet.FleetCommand.DECK)))
            p.sendSystemMessage(Component.translatable("smuggling.pinnacleofpower.directions",
                    coords(Ports.broker(here(p))),coords(Ports.customs(here(p)))).withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        // Never reuse a transaction from an earlier connection.
        p.getPersistentData().remove(SESSION);
        if (PowerData.root(p).getCompound(KEY).getCompound(JOB).contains("inspect")) {
            advance(p);
            new Reply(false,view(p,"")).send(p);
        }
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("spice").executes(ctx -> {
            open(ctx.getSource().getPlayerOrException());
            return 1;
        }));
    }

    public static String coverCode(ServerPlayer p) { return data(p).getString("alias"); }
    private Smuggling() {}
}
