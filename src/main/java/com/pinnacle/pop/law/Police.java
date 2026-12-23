package com.pinnacle.pop.law;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.fleet.FieldClone;
import com.pinnacle.pop.helmet.CustomHelmetItem;
import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.item.JediCloak;
import com.pinnacle.pop.law.WatchUpdate.Phase;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.smuggling.Smuggling;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The two authorities share warrants. A historical entry on an ID is never itself a warrant. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class Police {
    private Police() {}
    private static final String KEY="planetary_watch";
    static final int CLOAK=1, MASK=2, STUN_LIMIT=4;
    static final int VOLUNTARY=12*20, FORCED=22*20;

    static boolean capital(Level level) { return Coruscant.CITY.equals(level.dimension().location()); }
    static boolean jurisdiction(Level level) { return capital(level) || Naboo.WORLD.equals(level.dimension().location()); }
    // The Works and Night Line share the lower streets, including the public lifts between them.
    static boolean underworld(ServerPlayer p) { return capital(p.level()) && p.getY()<Coruscant.UNDERWORLD_CEILING; }

    static CompoundTag record(Player p) {
        var root=PowerData.root(p);
        if (!root.contains(KEY)) root.put(KEY,new CompoundTag());
        return root.getCompound(KEY);
    }

    static boolean eligible(ServerPlayer p) {
        return !com.pinnacle.pop.power.Playtest.active(p) && p.isAlive() && !p.isRemoved() && !p.isCreative() && !p.isSpectator() && !(p instanceof FakePlayer);
    }

    public static boolean detained(Player p) {
        return p instanceof ServerPlayer && !com.pinnacle.pop.power.Playtest.active(p) && PowerData.root(p).getCompound(KEY).getInt("custody")>0;
    }

    static int cover(Player p) {
        int cover=JediCloak.equipped(p) ? CLOAK : 0;
        if (p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof CustomHelmetItem) cover|=MASK;
        return cover;
    }

    static int burned(CompoundTag r) { return r.getInt("seen") | r.getInt("customsSeen"); }

    static int heat(CompoundTag r) {
        return Math.max(r.getInt("level"),r.getBoolean("spice") ? 1 : 0);
    }

    static boolean concealed(ServerPlayer player, CompoundTag r) {
        int wearing=cover(player);
        if ((wearing & burned(r))!=0) return false;
        return wearing!=0 || r.getInt("level")==0 && r.getBoolean("spice") && Smuggling.spoofed(player);
    }

    static boolean identifiable(ServerPlayer player) {
        if (!eligible(player) || !jurisdiction(player.level())) return false;
        var r=PowerData.root(player).getCompound(KEY);
        return heat(r)>0 && r.getInt("custody")==0 && !concealed(player,r);
    }

    static long clock(ServerPlayer player) { return player.server.overworld().getGameTime(); }
    private static int escape(ServerPlayer p,int rank) { return underworld(p) ? 4*20 : 20*(30+15*rank); }

    private static boolean protectedPerson(LivingEntity victim) {
        return victim instanceof com.pinnacle.pop.bounty.BountyActor || victim instanceof Constable || victim instanceof AbstractVillager || victim instanceof IronGolem
                || victim instanceof Inhabitant resident && resident.kind.citizen()
                || victim instanceof FieldClone
                || victim instanceof ServerPlayer other && !other.isCreative() && !other.isSpectator()
                    && heat(PowerData.root(other).getCompound(KEY))==0;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void assault(LivingDamageEvent e) {
        if (e.getAmount()>0 && e.getSource().getEntity() instanceof ServerPlayer attacker)
            charge(attacker,e.getEntity(),false);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void killing(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer attacker) charge(attacker,e.getEntity(),true);
    }

    private static void charge(ServerPlayer p, LivingEntity victim, boolean killed) {
        if (p==victim || !eligible(p) || victim.level()!=p.level() || !jurisdiction(p.level())
                || detained(p) || !protectedPerson(victim)) return;
        var r=record(p);
        boolean officer=victim instanceof Constable || victim instanceof FieldClone;
        int rank=killed ? 3 : officer ? 2 : 1;
        int worn=cover(p);
        int before=r.getInt("level");
        boolean newlySeen=(worn & ~burned(r))!=0;
        r.putInt("seen",r.getInt("seen") | worn);
        r.putInt("lost",0);
        long now=clock(p);
        // A volley against the same person is one incident. Never skip identifying new clothing.
        boolean repeat=r.hasUUID("lastVictim") && victim.getUUID().equals(r.getUUID("lastVictim"))
                && now-r.getLong("lastHit")<120;
        r.putLong("lastHit",now);
        r.putUUID("lastVictim",victim.getUUID());
        if (!repeat && before>0) rank=Math.max(rank,Math.min(3,before+1));
        rank=Math.max(rank,before);
        r.putInt("level",rank);
        String offense=killed ? "Homicide" : officer ? "Assault on an officer" : "Assault";
        if (before==0 || killed || !repeat && now>=r.getLong("logAfter")) {
            PlayerIdentity.addCrime(p,offense+" - "+(capital(p.level()) ? "Coruscant" : "Naboo"));
            com.pinnacle.pop.mmo.GalacticProfile.addReputation(p,com.pinnacle.pop.mmo.GalacticFaction.GALACTIC_AUTHORITY,
                    killed ? -35 : -15,offense);
            com.pinnacle.pop.mmo.GalacticProfile.addReputation(p,com.pinnacle.pop.mmo.GalacticFaction.CRIMSON_SYNDICATE,
                    killed ? 15 : 8,"");
            r.putLong("logAfter",now+100);
        }
        if (rank>before || newlySeen) alert(p,r,offense);
        else r.remove("located");
    }

    /** Customs also reports scans made while a passenger is below deck. */
    public static void customs(ServerPlayer p) {
        var r=record(p);
        r.putBoolean("spice",true);
        r.putInt("customsSeen",r.getInt("customsSeen") | cover(p));
        r.putInt("lost",0);
        if (eligible(p)) alert(p,r,"Spice trafficking");
    }

    public static void clearCustoms(Player p) {
        var root=PowerData.root(p);
        if (!root.contains(KEY)) return;
        var r=root.getCompound(KEY);
        r.remove("spice");
        r.remove("customsSeen");
        if (heat(r)==0 && !detained(p)) clear(p);
    }

    public static void clear(Player p) {
        PowerData.root(p).remove(KEY);
        if (p instanceof ServerPlayer sp) WatchUpdate.clear(sp);
    }

    private static Component surrenderLink() {
        return Component.literal("[Surrender]").withStyle(s -> s.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/surrender")));
    }

    private static void alert(ServerPlayer p, CompoundTag r, String reason) {
        p.sendSystemMessage(Component.literal("Warrant "+heat(r)+"/3   "+reason)
                .withStyle(ChatFormatting.RED).append(Component.literal("   /law   ").withStyle(ChatFormatting.GRAY))
                .append(surrenderLink()));
        if ((cover(p)&burned(r))!=0)
            p.sendSystemMessage(Component.literal("Disguise identified. Remove flagged gear before using fresh cover.")
                    .withStyle(ChatFormatting.GOLD));
        p.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(),SoundSource.PLAYERS,.72f,.67f);
        r.remove("located");
        if (!r.contains("dispatch")) r.putLong("dispatch",clock(p)+20);
    }

    public static int warrant(ServerPlayer p) {
        return detained(p) || com.pinnacle.pop.power.Playtest.active(p) ? 0 : heat(PowerData.root(p).getCompound(KEY));
    }

    public static int postedReward(ServerPlayer p) { return 250*warrant(p); }

    /** A citizen can report a visible suspect. The Watch still needs to make an arrest. */
    public static int report(ServerPlayer witness) {
        if (!eligible(witness) || !jurisdiction(witness.level()) || wanted(witness) || detained(witness))
            return tell(witness,"Only uncharged witnesses on Coruscant or Naboo can file a tip.");
        long now=clock(witness);
        if (now<PowerData.root(witness).getLong("watch_tip_until"))
            return tell(witness,"Only one reward per standard day.");
        var suspect=witness.serverLevel().players().stream()
                .filter(p->p!=witness && identifiable(p) && witness.distanceToSqr(p)<24*24 && witness.hasLineOfSight(p))
                .min(java.util.Comparator.comparingDouble(p->witness.distanceToSqr(p))).orElse(null);
        if (suspect==null) return tell(witness,"No identifiable suspect within sight and 24 blocks.");
        var r=record(suspect);
        if (r.getLong("tipUntil")>now) return tell(witness,"The Watch already has a tip on this suspect.");
        r.putUUID("tip",witness.getUUID());
        r.putLong("tipUntil",now+1200);
        r.remove("located");
        r.remove("dispatch");
        tell(witness,"Tip filed on "+suspect.getScoreboardName()+". Stay nearby for the next minute.");
        return 1;
    }

    static void settleTip(ServerPlayer suspect,CompoundTag r) {
        if (!r.hasUUID("tip") || r.getLong("tipUntil")<=clock(suspect)) return;
        var witness=suspect.serverLevel().getPlayerByUUID(r.getUUID("tip"));
        r.remove("tip");
        r.remove("tipUntil");
        if (!(witness instanceof ServerPlayer p) || p==suspect || !eligible(p) || wanted(p)
                || detained(p) || p.distanceToSqr(suspect)>48*48 || clock(p)<PowerData.root(p).getLong("watch_tip_until")) return;
        int paid=com.pinnacle.pop.space.Credits.add(p,postedReward(suspect));
        PowerData.root(p).putLong("watch_tip_until",clock(p)+24000);
        tell(p,"Watch tip confirmed. Arrest bounty   +"+paid+" cr");
    }

    static boolean wanted(ServerPlayer p) {
        return heat(PowerData.root(p).getCompound(KEY))>0;
    }

    static int surrender(ServerPlayer p) {
        var r=PowerData.root(p).getCompound(KEY);
        if (!eligible(p) || !jurisdiction(p.level()) || heat(r)==0 || detained(p))
            return tell(p,"No active warrant to surrender to here.");
        if (!Custody.canHold(p)) return tell(p,"Dismount and stand on safe ground before surrendering.");
        Custody.begin(p,r,VOLUNTARY);
        return 1;
    }

    private static int tell(ServerPlayer p,String message) {
        p.sendSystemMessage(Component.literal(message).withStyle(ChatFormatting.GOLD));
        return 0;
    }

    private static int status(ServerPlayer p) {
        var r=PowerData.root(p).getCompound(KEY);
        int active=heat(r);
        if (detained(p)) {
            if (r.contains("prison")) {
                Prison.brief(p,r);
                return 1;
            }
            return tell(p,"In custody. Release in "+(r.getInt("custody")+19)/20+"s.");
        }
        String authority=jurisdiction(p.level()) ? capital(p.level()) ? "Coruscant Guard" : "Royal Naboo Security" : "Outside jurisdiction";
        p.sendSystemMessage(Component.literal(authority+"   "+(active==0 ? "Clear" : "Wanted "+active+"/3"))
                .withStyle(active==0 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        int bad=burned(r), worn=cover(p);
        for (int item : new int[]{CLOAK,MASK}) {
            String name=item==CLOAK ? "Jedi cloak" : "Forged Helmet";
            String state=(bad & item)!=0 ? "identified" : "clean";
            p.sendSystemMessage(Component.literal(name+"   "+state+((worn & item)!=0 ? "   (worn)" : "")));
        }
        if (r.getInt("level")>0) {
            tell(p,"Lose sight of patrols or wear clean cover for "+Math.max(0,(escape(p,active)-r.getInt("lost")+19)/20)+"s to escape.");
            if (capital(p.level())) tell(p,"Underworld • Below Y "+Coruscant.UNDERWORLD_CEILING+
                    ", stay over five blocks from inspectors or break sight for 4s.");
        }
        if (r.getBoolean("spice")) tell(p,"Customs charges persist until bribed or served. A spoof hides only spice charges.");
        if (active>0 && jurisdiction(p.level())) {
            int forced=capital(p.level()) ? Prison.seconds(active,false) : FORCED/20;
            int surrender=capital(p.level()) ? Prison.seconds(active,true) : VOLUNTARY/20;
            p.sendSystemMessage(Component.literal("Four stuns mean "+forced+"s in custody. Volunteer for "+surrender+"s. ").append(surrenderLink()));
        } else if (capital(p.level())) Prison.directions(p);
        return 1;
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("law").executes(c->status(c.getSource().getPlayerOrException()))
                .then(Commands.literal("riot").executes(c->PrisonAlert.signal(c.getSource().getPlayerOrException(),false)))
                .then(Commands.literal("leave").executes(c->Prison.leave(c.getSource().getPlayerOrException())))
                .then(Commands.literal("surrender").executes(c->surrender(c.getSource().getPlayerOrException()))));
        e.getDispatcher().register(Commands.literal("surrender").executes(c->surrender(c.getSource().getPlayerOrException())));
    }

    @SubscribeEvent public static void clone(PlayerEvent.Clone e) {
        var old=PowerData.root(e.getOriginal());
        if (old.contains(Breakout.FRIENDS))
            PowerData.root(e.getEntity()).put(Breakout.FRIENDS,old.getCompound(Breakout.FRIENDS).copy());
        if (old.contains(KEY)) {
            var copy=old.getCompound(KEY).copy();
            copy.remove("located");
            if (e.isWasDeath()) {
                copy.remove("anchor");
                copy.remove("stun");
                copy.remove("lost");
            }
            PowerData.root(e.getEntity()).put(KEY,copy);
        }
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            var root=PowerData.root(p);
            if (root.contains(KEY)) root.getCompound(KEY).remove("located");
            if (PlayerIdentity.crimes(p).stream().anyMatch(PlayerIdentity::spiceCharge)) record(p).putBoolean("spice",true);
        }
    }

    @SubscribeEvent public static void arrive(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            var root=PowerData.root(p);
            if (root.contains(KEY)) root.getCompound(KEY).remove("located");
        }
    }

    /** Officers can subdue their own suspect. No health damage or area effect on bystanders. */
    static void stun(ServerPlayer p) {
        if (!identifiable(p)) return;
        var r=record(p);
        long now=clock(p);
        if (now<r.getLong("nextStun")) return;
        r.putLong("nextStun",now+15);
        r.putLong("decay",now+85);
        int hits=Math.min(STUN_LIMIT,r.getInt("stun")+1);
        r.putInt("stun",hits);
        p.playNotifySound(SoundEvents.BEACON_DEACTIVATE,SoundSource.PLAYERS,.45f,.7f+.14f*hits);
        if (hits>=STUN_LIMIT && Custody.canHold(p)) Custody.begin(p,r,FORCED);
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || !p.isAlive()) return;
        var root=PowerData.root(p);
        if (root.contains(KEY) && detained(p)) {
            Custody.hold(p,root.getCompound(KEY));
            return;
        }
        if (p.tickCount%10!=0 || !jurisdiction(p.level()) || !eligible(p)) return;
        if (!root.contains(KEY)) {
            if (p.tickCount%100==0) Constable.peacePatrol(p);
            return;
        }
        pulse(p,root.getCompound(KEY));
    }

    static void pulse(ServerPlayer p,CompoundTag r) {
        long now=clock(p);
        int rank=heat(r);
        if (rank==0) { clear(p); return; }
        boolean hidden=concealed(p,r);
        if (hidden) r.remove("located");
        if (r.getInt("stun")>0 && now>=r.getLong("decay")) {
            r.putInt("stun",r.getInt("stun")-1);
            r.putLong("decay",now+30);
        }
        // A guard must still see you at close range to arrest you as you step off a lift below the city.
        boolean landing=!hidden && r.getInt("stun")>=STUN_LIMIT && Custody.canHold(p);
        boolean lower=underworld(p);
        boolean contact=!hidden && (!landing || lower) && Constable.dispatch(p,rank,r,now);
        if (lower && !contact) r.remove("stun");
        else if (landing) {
            Custody.begin(p,r,FORCED);
            return;
        }
        int limit=escape(p,rank);
        int lost=contact ? 0 : r.getInt("lost")+10;
        r.putInt("lost",Math.min(lost,limit));
        if (lost>=limit && r.getInt("level")>0) {
            r.remove("level");
            r.remove("located");
            r.remove("seen");
            r.remove("lastVictim");
            r.remove("stun");
            p.sendSystemMessage(Component.literal("Pursuit ended. "+(r.getBoolean("spice") ?
                    "Customs warrant still open." : "Your record remains on file.")).withStyle(ChatFormatting.GREEN));
            if (!lower) com.pinnacle.pop.mmo.GalacticProfile.addReputation(p,com.pinnacle.pop.mmo.GalacticFaction.CRIMSON_SYNDICATE,35,"Pursuit evaded");
            if (!r.getBoolean("spice")) clear(p);
            return;
        }
        if (r.getInt("level")==0 && lost>=limit) {
            // A customs warrant outlasts the search. Schedule another sweep.
            r.remove("located");
            r.remove("lost");
        }
        Phase phase=hidden ? Phase.HIDDEN : contact ? Phase.PURSUIT : Phase.SEARCH;
        int remaining=contact || r.getInt("level")==0 ? 0 : (limit-lost+19)/20;
        WatchUpdate.show(p,phase,rank,r.getInt("stun"),remaining,(burned(r)&cover(p))!=0);
    }
}
