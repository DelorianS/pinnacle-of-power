package com.pinnacle.pop.holonet;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.bounty.Bounties;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.city.NightLine;
import com.pinnacle.pop.holonet.HoloFeed.Card;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.mmo.GalacticFaction;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.space.Exchange;
import com.pinnacle.pop.space.PortMarkets;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** The relay archive belongs to the world. Warrants, local programming and offers are live inserts only. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class HoloNet extends SavedData {
    private static final int LIMIT=8;
    private final Deque<Report> reports=new ArrayDeque<>();
    private final Map<ServerPlayer,HoloFeed> last=new WeakHashMap<>();
    record Report(long tick,String core,String rim,String story,String face) {}

    static HoloNet get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(HoloNet::load,HoloNet::new,"pop_holonet");
    }
    static HoloNet load(CompoundTag tag) {
        HoloNet wire=new HoloNet();
        var items=tag.getList("News",10);
        for (int i=0;i<Math.min(items.size(),LIMIT);i++) {
            var t=items.getCompound(i);
            wire.reports.add(new Report(t.getLong("Time"),t.getString("Core"),t.getString("Rim"),t.getString("Story"),t.getString("Face")));
        }
        return wire;
    }
    @Override public CompoundTag save(CompoundTag tag) {
        var items=new ListTag();
        for (var r:reports) {
            var t=new CompoundTag();
            t.putLong("Time",r.tick);
            t.putString("Core",r.core);
            t.putString("Rim",r.rim);
            t.putString("Story",r.story);
            t.putString("Face",r.face);
            items.add(t);
        }
        tag.put("News",items);
        return tag;
    }

    static void file(ServerLevel level,String face,String core,String rim,String text) {
        var net=get(level);
        net.reports.addFirst(new Report(level.getGameTime(),core,rim,text,face));
        if (net.reports.size()>LIMIT) net.reports.removeLast();
        net.setDirty();
    }
    public static void battle(ServerLevel level,String site,String news) {
        file(level,"","Fleet dispatch • "+site,"Dock traffic • "+site,news);
    }
    public static void hit(ServerPlayer p,String name,String site) {
        file(p.serverLevel(),p.getScoreboardName(),"Killing at "+site,"Guild confirms hit on "+name,
                "Witnesses report "+name+" dead. A guild transponder logged "+p.getScoreboardName()+" at the scene.");
    }
    public static void escape(ServerPlayer p) {
        file(p.serverLevel(),p.getScoreboardName(),"Breach at the spice mines","Three walk free on Kessel",
                "West relay cut. East alarm silent. Three Wookiees crossed the blue gate with "+p.getScoreboardName()+". The shift bosses refuse to release the manifest.");
    }
    public static void convoy(ServerPlayer p,boolean relief) {
        file(p.serverLevel(),p.getScoreboardName(),relief?"Medics diverted to the Rim":"Escort reinforced",
                relief?"Nine hospitals hear Sera’s call":"Relief flight rerouted",
                "Sera Korr has filed the flight plan signed by "+p.getScoreboardName()+". "+
                        (relief?"Field teams are outbound for the hospitals.":"The convoy will shield Rook’s ships."));
    }
    public static void vault(ServerPlayer p,String title) {
        file(p.serverLevel(),p.getScoreboardName(),"Starlight transmission","The Vault falls silent",
                "A final signal broke through the interference. The last entry names "+p.getScoreboardName()+" as "+title+".");
    }

    static List<BlockPos> relays(ServerLevel level) {
        var list=new ArrayList<BlockPos>();
        var id=level.dimension().location();
        var port=PortMarkets.port(id);
        if (port!=null) list.add(PortMarkets.anchor(level,port).offset(5,3,-4));
        if (id.equals(Coruscant.CITY))
            for (var stop:NightLine.STOPS) list.add(new BlockPos(stop.x()+5,-54,20));
        if (id.equals(TatooineTowns.WORLD))
            list.add(new BlockPos(TatooineTowns.EISLEY-16,TatooineTowns.portFloor(level)+3,TatooineTowns.LATITUDE+25));
        if (id.equals(Kessel.WORLD)) list.add(Kessel.GATE.offset(5,3,0));
        return List.copyOf(list);
    }

    HoloFeed edition(ServerPlayer p,boolean open) {
        var level=p.serverLevel();
        var id=level.dimension().location();
        boolean rim=id.equals(Kessel.WORLD)||id.equals(TatooineTowns.WORLD)||Reputation.dark(p)
                || GalacticProfile.pledged(p)==GalacticFaction.CRIMSON_SYNDICATE;
        var cards=new ArrayList<Card>();
        // Never publish a player's location, or carry an expired warrant in the archive.
        var fugitive=Police.warrant(p)>0?p:p.server.getPlayerList().getPlayers().stream()
                .filter(other->Police.warrant(other)>0).findFirst().orElse(null);
        if (fugitive!=null) {
            String name=fugitive.getScoreboardName();
            int heat=Police.warrant(fugitive);
            cards.add(new Card("PLANETARY WATCH","Wanted • "+name,
                    "Coruscant and Theed   /   Alert "+heat+"\n"+Police.postedReward(fugitive)+" cr posted. "+
                            (fugitive==p?"Turn yourself in to the Watch with /surrender.":
                            "Use /holonet report within sight. Stay nearby for a Watch arrest within one minute."),
                    name,0));
        }
        int i=0;
        for (var report:reports) {
            cards.add(new Card(rim?"FREE RIM RADIO":"REPUBLIC WIRE",rim?report.rim:report.core,report.story,report.face,report.tick));
            if (++i==2) break;
        }
        cards.add(Dockwire.card(p));
        var now=LocalCycle.at(level,0);
        if (now!=null) {
            var next=LocalCycle.at(level,1);
            cards.add(new Card("LOCAL   /   ON AIR",now.title,now.detail+"\nNext   "+next.hour()+"   "+next.title));
        }
        StringBuilder listings=new StringBuilder();
        for (var stop:List.of(Coruscant.CITY,TatooineTowns.WORLD,Naboo.WORLD,Kessel.WORLD)) {
            var remote=Galaxy.level(p.server,stop);
            if (remote==null || stop.equals(id)) continue;
            String name=stop.getPath();
            listings.append(Character.toUpperCase(name.charAt(0))).append(name.substring(1))
                    .append("   /   ").append(LocalCycle.at(remote,0).title).append("\n");
        }
        if (!listings.isEmpty()) cards.add(new Card("SUBSPACE RELAY","Across the galaxy",listings.toString()));
        var port=PortMarkets.port(id);
        if (port!=null) {
            var bar=SpaceRegistry.NUTRITION_BAR.get();
            int price=Exchange.offers(p).stream().filter(o->o.buying() && o.item()==bar).mapToInt(Exchange.Offer::price).findFirst().orElse(0);
            var shop=NightLine.shop(p);
            if (price>0) cards.add(new Card("PORT EXCHANGE",shop==null?port.name():shop.name,"Nutrition bars   /   "+price+" cr each. "+
                    Reputation.promotion(p)+(shop==null?"\nFind our broker at the landing apron.":"\nAsk at the counter.")));
        }
        if (id.equals(Coruscant.CITY)) {
            var stop=NightLine.STOPS[(int)(level.getGameTime()/1200%5)];
            cards.add(new Card("NIGHT LINE",stop.name,stop.trade+"   /   Station 0"+(stop.ordinal()+1)+
                    "\nRide the centre car. Transfer for the surface at Skyport Central."));
        }
        if (Galaxy.level(p.server,TatooineTowns.WORLD)!=null) {
            var job=Bounties.current(p);
            if (job==null) {
                var offer=Bounties.offer(p,false,Reputation.dark(p));
                cards.add(new Card("HUNTERS GUILD",offer.name+"   /   "+Bounties.reward(p,offer)+" cr",
                        offer.brief+"\nSign at the Mos Eisley cantina. Ask for /bounty."));
            } else cards.add(new Card("GUILD DISPATCH",Bounties.returning(p)?"Proof secured":"Contract in progress",
                    "Consult /bounty for the current assignment and handover point."));
        }
        cards.add(new Card("SHIPYARDS","Tern shuttle","Make the run in a Tern. Open Vault + Hangar on your datapad to inspect the flight line."));
        reports.stream().skip(2).forEach(r->cards.add(new Card(rim?"RIM ARCHIVE":"CORE ARCHIVE",rim?r.rim:r.core,r.story,r.face,r.tick)));
        return new HoloFeed(id,open,LivingForce.sensitive(p),LivingForce.shadow(p),relays(level),List.copyOf(cards));
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("holonet").executes(ctx->{
            var p=ctx.getSource().getPlayerOrException();
            get(p.serverLevel()).edition(p,true).send(p);
            return 1;
        }).then(Commands.literal("project").executes(ctx->Holocast.toggle(ctx.getSource().getPlayerOrException())))
          .then(Commands.literal("report").executes(ctx->Police.report(ctx.getSource().getPlayerOrException()))));
        e.getDispatcher().register(Commands.literal("meditate").executes(ctx->LivingForce.begin(ctx.getSource().getPlayerOrException())));
    }

    @SubscribeEvent public static void update(TickEvent.PlayerTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || p instanceof FakePlayer
                || !p.isAlive() || p.tickCount%10!=1) return;
        LivingForce.tick(p);
        if (p.tickCount%80!=1) return;
        var net=get(p.serverLevel());
        var feed=net.edition(p,false);
        if (!feed.equals(net.last.put(p,feed))) feed.send(p);
        Reputation.whispers(p);
    }
}
