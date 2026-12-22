package com.pinnacle.pop.fleet;

import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.net.BridgeMenu;
import com.pinnacle.pop.net.ConsolePacket;
import com.pinnacle.pop.net.FleetPacket.View;
import com.pinnacle.pop.net.FleetPacket;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.OrbitalTraffic;
import com.pinnacle.pop.net.FlightTransit;
import com.pinnacle.pop.quest.Deed;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.story.Campaign;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class FleetCommand extends SavedData {
    public static final ResourceLocation DECK=ResourceLocation.fromNamespaceAndPath("pinnacleofpower","venator");
    public static final int CHARGE=100;
    private static final int DOCK_RANGE=550;
    private static final BlockPos CAPTAIN=new BlockPos(0,14,5);
    private final HashMap<UUID,Berth> ships=new HashMap<>();
    private final FleetCrew crew=new FleetCrew();
    private final HashMap<UUID,Integer> idleGuests=new HashMap<>();

    // Refit was a boolean byte before the sloped deck. Version 6 fits continuous glazing and a flush helm.
    static final int DECK_VERSION=6;

    /** Walking spaces stay fixed on their own grid. Only the fleet in orbit moves. */
    private static class Berth {
        final BlockPos origin;
        final HashMap<UUID,FleetCrew.Visit> ashore=new HashMap<>();
        boolean rampOpen;
        final Starport.Docking strip=new Starport.Docking();
        FleetBattle battle;
        ResourceLocation orbit,home;
        Vec3 returnTo;
        UUID shuttle; // Legacy return craft outside the carrier.
        UUID docked;
        boolean issued, jumped, onSortie;
        int windowPilot=-1;
        FleetFrame broadcast;
        ResourceLocation course;
        int charge;
        BlockPos pad(){return origin.offset(0,1,51);}
        float yaw,pitch;
        boolean live;
        int deckVersion;
        int keys,action,timeout,mask=-1,selected=-1,evacuation;
        float steer,tilt;
        BlockPos console;

        Berth(BlockPos origin){this.origin=origin;}
        boolean authorized(ServerPlayer p) {
            return com.pinnacle.pop.power.Playtest.active(p) || (battle.providence ? Campaign.sith(p) : Campaign.general(p));
        }
        void pads(ServerLevel deck) {
            if(mask==battle.parkedMask()) return;
            mask=battle.parkedMask();
            var box=new AABB(origin.offset(-55,0,0),origin.offset(55,10,87));
            for(var pad:deck.getEntitiesOfClass(DockedFighter.class,box))
                pad.parked(battle.parked(pad.bay));
        }
        void install(ServerLevel deck,boolean existing) {
            FlightDeck.build(deck,origin);
            if (existing) {
                // A player may have logged out where a new partition now stands.
                var bridge = new AABB(origin.offset(-20,9,-9),origin.offset(21,23,11));
                for (var clone : deck.getEntitiesOfClass(CloneCrew.class,bridge,CloneCrew::bridge)) {
                    var post=origin.offset(FlightDeck.CREW.get(clone.post()));
                    clone.station(clone.post(),post);
                    clone.moveTo(post.getX()+.5,post.getY(),post.getZ()+.5,180,0);
                }
                var hall = new AABB(origin.offset(-53,0,-100),origin.offset(54,30,400));
                for (var player : deck.getEntitiesOfClass(ServerPlayer.class, hall)) {
                    if (deck.getBlockCollisions(player, player.getBoundingBox().deflate(.001)).iterator().hasNext()) {
                        var entry = origin.offset(FlightDeck.ENTRY);
                        player.teleportTo(entry.getX()+.5,entry.getY(),entry.getZ()+.5);
                    }
                }
            }
            if(!existing) for(int i=0;i<FlightDeck.BAYS.size();i++) {
                var pad=ModEntities.FIGHTER.get().create(deck);
                var at=origin.offset(FlightDeck.BAYS.get(i));
                pad.bay=i+1;
                pad.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
                deck.addFreshEntity(pad);
            }
            int base=FlightDeck.CREW.size();
            if(deckVersion<1) for(int i=existing?base:0;i<base+ShipInterior.POSTS.size();i++) {
                var crew=ModEntities.CLONE_CREW.get().create(deck);
                var at=origin.offset(i<base?FlightDeck.CREW.get(i):ShipInterior.POSTS.get(i-base));
                crew.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,180,0);
                crew.station(i,at);
                deck.addFreshEntity(crew);
            }
            deckVersion=DECK_VERSION;
        }
        void send(ServerPlayer p,int mode,FleetFrame frame) {
            Network.CH.send(PacketDistributor.PLAYER.with(()->p),new View(mode,origin.asLong(),orbit,
                    course==null?Galaxy.surface(orbit):course,charge,frame));
        }
        boolean contains(ServerPlayer p) {
            var local=p.blockPosition().subtract(origin);
            return onDeck(p) && Math.abs(local.getX())<=64 && local.getZ()>=-109 && local.getZ()<=410
                    && local.getY()>=-26 && local.getY()<=64;
        }

        void stationCaptain(ServerPlayer p) {
            var deck=p.serverLevel();
            var feet=origin.offset(CAPTAIN);
            var space=new AABB(feet).expandTowards(0,1,0);
            if(!deck.noCollision(p,space) || !deck.getEntitiesOfClass(ServerPlayer.class,space,q->q!=p).isEmpty()) return;
            p.teleportTo(deck,feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,-15);
            p.setDeltaMovement(Vec3.ZERO);
            p.resetFallDistance();
        }
        void open(ServerPlayer p,int seat,BlockPos pos) {
            if(strip.reserved()) {tell(p,"Surface moorings engaged. Use /venator takeoff first.");return;}
            if(live || evacuation>0 || !p.isAlive() || p.isSpectator() || p.isPassenger() || !contains(p)
                    || !p.blockPosition().closerThan(pos,14) || !battle.pilot(seat)) return;
            battle.squadron(carriers(p)>1);
            if(seat==0) stationCaptain(p);
            console=pos;live=true;timeout=120;
            keys=action=0;steer=tilt=0;selected=-1;
            pads(p.serverLevel());
            // Keep launch flashes for the first update shared with the passengers.
            send(p,View.OPEN,battle.snapshot());
        }
        void close(ServerPlayer p) {
            if(!live) return;
            live=false;course=null;charge=0;
            windowPilot=-1;
            broadcast=null;
            battle.standDown();
            get(p.server).setDirty();
            if(onDeck(p)) pads(p.serverLevel());
            if(!p.hasDisconnected()) send(p,View.CLOSE,null);
        }
    }
    private static boolean onDeck(ServerPlayer p){return p.level().dimension().location().equals(DECK);}
    static FleetCommand get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FleetCommand::load,FleetCommand::new,"pop_venators");
    }

    /** Owning a ship never gives a visitor the right to command the ship they are visiting. */
    private Berth ownedDeck(ServerPlayer p) {
        var ship=ships.get(p.getUUID());
        return ship!=null && crew.visit(p.getUUID())==null && ship.contains(p) ? ship : null;
    }
    private Berth command(ServerPlayer p) {
        var b=ownedDeck(p);
        return b!=null && b.authorized(p) ? b : null;
    }
    private static int carriers(ServerPlayer p) {
        return com.pinnacle.pop.power.Playtest.active(p) ? 3 : Campaign.carriers(p);
    }

    private static int locked(ServerPlayer p) {
        return tell(p,"Fleet locked. Take the Sith oath on Moraband or earn a Jedi commission by saving Kamino.");
    }
    private Berth current(ServerPlayer p) {
        var visit=crew.visit(p.getUUID());
        return ships.get(visit==null?p.getUUID():visit.captain());
    }

    // Redirect to the shared command tree, including the ground operations added by GroundBattle.
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void providenceCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("providence").redirect(e.getDispatcher().getRoot().getChild("venator")));
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("spaceport").executes(ctx->transit(ctx.getSource().getPlayerOrException())));
        e.getDispatcher().register(Commands.literal("dock").executes(ctx->Starship.dock(ctx.getSource().getPlayerOrException(),false))
                .then(Commands.literal("cancel").executes(ctx->Starship.dock(ctx.getSource().getPlayerOrException(),true))));
        e.getDispatcher().register(Commands.literal("venator")
            .then(Commands.literal("controls").executes(ctx->controls(ctx.getSource().getPlayerOrException())))
            .then(Commands.literal("land").executes(ctx->land(ctx.getSource().getPlayerOrException())))
            .then(Commands.literal("takeoff").executes(ctx->takeoff(ctx.getSource().getPlayerOrException())))
            .then(Commands.literal("board").executes(ctx->board(ctx.getSource().getPlayerOrException())))
            .then(Commands.literal("leave").executes(ctx->leave(ctx.getSource().getPlayerOrException())))
            .then(Commands.literal("launch").executes(ctx->launchShuttle(ctx.getSource().getPlayerOrException(),null)))
            .then(Commands.literal("invite").then(Commands.argument("player",EntityArgument.player())
                    .executes(ctx->invite(ctx.getSource().getPlayerOrException(),EntityArgument.getPlayer(ctx,"player")))))
            .then(Commands.literal("join").then(Commands.argument("captain",EntityArgument.player())
                    .executes(ctx->join(ctx.getSource().getPlayerOrException(),EntityArgument.getPlayer(ctx,"captain")))))
            .then(Commands.literal("dismiss").then(Commands.argument("player",EntityArgument.player())
                    .executes(ctx->dismiss(ctx.getSource().getPlayerOrException(),EntityArgument.getPlayer(ctx,"player")))))
            .then(Commands.literal("locate").executes(ctx->{
                var p=ctx.getSource().getPlayerOrException();
                var b=get(p.server).current(p);
                if(b==null && carriers(p)==0) return locked(p);
                if(b==null) return tell(p,"Commission your carrier with /venator board from orbit.");
                if(b.strip.reserved()) {
                    var port=homePort(p.server,b);
                    return tell(p,b.battle.designation()+"  /  "+Galaxy.surface(b.orbit)+"  "+(b.strip.moving()?"In transit":"Gold gate")+
                            (port==null?"":"  "+port.gate().toShortString()));
                }
                tell(p,b.battle.designation()+"  /  "+b.orbit+"   XYZ  "+BlockPos.containing(b.battle.position()).toShortString());
                return 1;
            }))
            .then(Commands.literal("helm").executes(ctx->{
                var p=ctx.getSource().getPlayerOrException();
                if(carriers(p)==0) return locked(p);
                var b=get(p.server).command(p);
                if(b==null) return tell(p,"Only the captain can take the helm aboard their own carrier.");
                var pos=b.origin.offset(FlightDeck.HELM);
                if(!p.blockPosition().closerThan(pos,14)) return tell(p,"Go to the bridge and use the lit helm.");
                b.open(p,0,pos);return 1;
            })));
    }

    private static Starport homePort(MinecraftServer server,Berth b) {
        var world=Galaxy.level(server,Galaxy.surface(b.orbit));
        return world==null ? null : Starport.get(world);
    }

    boolean occupied(Starport port) {
        return dockedAt(port)!=null;
    }

    Starport.Docking dockedAt(Starport port) {
        for(var b:ships.values()) {
            if(b.strip.reserved() && Galaxy.surface(b.orbit).equals(port.level.dimension().location())) return b.strip;
        }
        return null;
    }

    private static int controls(ServerPlayer p) {
        var data=get(p.server);
        var b=data.command(p);
        if(b==null || !p.isAlive() || p.isSpectator() || p.isPassenger()
                || !p.blockPosition().closerThan(b.origin.offset(FlightDeck.HELM),14))
            return tell(p,"Only the captain can operate the bridge controls.");
        if(b.strip.moving() || b.charge>0 || b.evacuation>0)
            return tell(p,"Wait for the current manoeuvre to finish.");
        b.close(p);
        var aboard=p.server.getPlayerList().getPlayers().stream()
                .filter(q->q!=p && onDeck(q) && data.current(q)==b).map(ServerPlayer::getUUID).toList();
        Network.CH.send(PacketDistributor.PLAYER.with(()->p),new BridgeMenu(Galaxy.surface(b.orbit),
                b.strip.landed(),homePort(p.server,b)!=null,b.ashore.size(),aboard));
        return 1;
    }

    static int land(ServerPlayer p) {
        var data=get(p.server);
        var b=data.command(p);
        if(b==null || !p.isAlive() || p.isSpectator() || p.isPassenger()) return tell(p,"Board your carrier as captain first.");
        if(b.strip.reserved()) return tell(p,"Already assigned to this strip. Use /venator leave after touchdown.");
        if(b.charge>0 || b.evacuation>0 || !b.battle.jumpReady())
            return tell(p,"Finish the jump or battle and recover your fighters first.");
        var port=homePort(p.server,b);
        if(port==null || !port.request()) return tell(p,"Capital strips are available at Naboo, Coruscant and Tatooine only.");
        if(data.occupied(port)) return tell(p,"Capital strip occupied. Stay in orbit or launch a shuttle.");
        b.close(p);
        b.strip.start(b.battle.providence);
        b.stationCaptain(p);
        data.setDirty();
        p.displayClientMessage(Component.literal(port.ready()?"Landing clearance granted":"Preparing the landing strip"),true);
        return 1;
    }

    static int takeoff(ServerPlayer p) {
        var data=get(p.server);
        // Automated departure clears a legacy berth so its owner can retrieve the shuttle.
        // Neither this nor launchShuttle gives the owner control of the helm.
        var b=data.ownedDeck(p);
        if(b==null || !p.isAlive() || p.isSpectator() || !b.strip.landed())
            return tell(p,"Board your landed Venator at the gold gate first.");
        var port=homePort(p.server,b);
        if(port==null || port.runwayOccupied()) return tell(p,"Runway occupied. Wait for everyone to board or clear the strip.");
        ramp(b,p.serverLevel(),false);
        b.ashore.clear();
        b.strip.depart();
        b.stationCaptain(p);
        data.setDirty();
        p.displayClientMessage(Component.literal("Ramp sealed    /    Departure cleared"),true);
        return 1;
    }

    private static int transit(ServerPlayer p) {
        var port=Starport.get(p.serverLevel());
        if(port==null) return tell(p,"No spaceport on this world.");
        return port.transfer(p)?1:0;
    }

    /** Surface +X is the bridge hatch's local -Z. Preserve view, lateral offset and forward motion. */
    boolean crossRamp(ServerPlayer p) {
        if(!p.isAlive() || p.isPassenger() || p.isSpectator() || p.isSleeping()) return false;
        if(onDeck(p)) {
            var b=current(p);
            if(b==null || !b.strip.landed()) return false;
            double z=p.getZ()-b.origin.getZ(), side=p.getX()-b.origin.getX()+5.5;
            if(z> -7.53 || z< -9 || Math.abs(side)>1.22 || Math.abs(p.getY()-b.origin.getY()-14)>1.1) return false;
            var port=homePort(p.server,b);
            if(port==null) return false;
            var ramp=port.origin.offset(23,9,0);
            port.level.getChunkAt(ramp);
            if(!port.hull(ramp)) return false;
            var ticket=crew.visit(p.getUUID());
            if(!cross(p,port.level,Vec3.atBottomCenterOf(ramp.above()).add(.42,0,side),90,b.battle.providence)) return false;
            if(ticket!=null) {
                b.ashore.put(p.getUUID(),ticket);
                setDirty();
            }
            return true;
        }
        var port=Starport.get(p.serverLevel());
        if(port==null) return false;
        double x=p.getX()-port.origin.getX(), side=p.getZ()-port.origin.getZ()-.5;
        if(x<23 || x>23.78 || Math.abs(side)>1.22 || Math.abs(p.getY()-port.origin.getY()-10)>1.1) return false;
        for(var entry:ships.entrySet()) {
            var b=entry.getValue();
            if(!b.strip.landed() || homePort(p.server,b)!=port) continue;
            var id=p.getUUID();
            var pass=b.ashore.get(id);
            if(pass==null && (!entry.getKey().equals(id) || !b.authorized(p))) return false;
            var deck=Galaxy.level(p.server,DECK);
            if(deck==null) return false;
            var at=Vec3.atBottomCenterOf(b.origin.offset(-6,14,-7)).add(side,0,0);
            if(!cross(p,deck,at,-90,b.battle.providence)) return false;
            if(pass!=null) {
                crew.resume(id,pass);
                b.ashore.remove(id);
                setDirty();
            }
            b.windowPilot=-1;
            if(p.server.getPlayerList().getPlayer(id)==p)
                Network.CH.send(PacketDistributor.PLAYER.with(()->p),b.strip.view(port,b.origin));
            return true;
        }
        return false;
    }

    private static boolean cross(ServerPlayer p,ServerLevel dest,Vec3 at,float turn,boolean providence) {
        var feet=BlockPos.containing(at);
        dest.getChunkAt(feet);
        if(!dest.getWorldBorder().isWithinBounds(feet) ||
                !dest.noCollision(p,p.getBoundingBox().move(at.subtract(p.position())).deflate(.001))) return false;
        var motion=p.getDeltaMovement();
        if(p.server.getPlayerList().getPlayer(p.getUUID())==p)
            Network.CH.send(PacketDistributor.PLAYER.with(()->p),new FlightTransit(dest.dimension().location(),feet,
                    onDeck(p)?Starport.get(dest).origin:BlockPos.ZERO,FlightTransit.Kind.RAMP,providence));
        p.teleportTo(dest,at.x,at.y,at.z,p.getYRot()+turn,p.getXRot());
        if(p.level()!=dest) return false;
        p.setDeltaMovement(motion.yRot(-turn*net.minecraft.util.Mth.DEG_TO_RAD));
        p.resetFallDistance();
        return true;
    }

    private static void ramp(Berth b,ServerLevel deck,boolean open) {
        if(!open) {
            var doorway=new AABB(b.origin.offset(-7,14,-8),b.origin.offset(-4,17,-7));
            for(var p:deck.getEntitiesOfClass(ServerPlayer.class,doorway))
                p.teleportTo(p.getX(),b.origin.getY()+14,b.origin.getZ()-6.5);
        }
        FlightDeck.ramp(deck,b.origin,open);
        b.rampOpen=open;
    }

    private void ports(MinecraftServer server,int now) {
        for(var level:server.getAllLevels()) {
            var port=Starport.get(level);
            if(port==null) continue;
            if(now%40==0 && !port.ready() && level.players().stream().anyMatch(p ->
                    p.blockPosition().closerThan(port.town,96) || p.blockPosition().closerThan(port.origin,180))) port.request();
            if (now%100==0) port.lowerIfVacant();
            port.build();
        }
        ships.forEach((id,b)->{
            if(!b.strip.reserved()) return;
            var port=homePort(server,b);
            if(port==null || !port.request() || !port.ready()) return;
            int previous=b.strip.phase();
            if(b.strip.moving()) {
                var result=b.strip.advance(port);
                setDirty();
                var captain=server.getPlayerList().getPlayer(id);
                if(captain!=null && result!=null) {
                    if(b.strip.landed()) captain.displayClientMessage(Component.literal("Ramp open    /    Gold hatch aft"),true);
                    else tell(captain,result);
                }
            }
            if(b.strip.landed() && !b.rampOpen) {
                var deck=Galaxy.level(server,DECK);
                if(deck!=null) ramp(b,deck,true);
            }
            if(previous==b.strip.phase() && now%(b.strip.moving()?4:16)!=0) return;
            var packet=b.strip.view(port,b.origin);
            for(var p:server.getPlayerList().getPlayers()) {
                if(onDeck(p) ? current(p)==b : (p.level()==port.level && port.origin.closerThan(p.blockPosition(),480)
                        && (!b.strip.landed() || previous!=b.strip.phase())))
                    Network.CH.send(PacketDistributor.PLAYER.with(()->p),packet);
            }
        });
        for(var p:server.getPlayerList().getPlayers()) crossRamp(p);
    }

    private static int tell(ServerPlayer p,String text) {
        if(Campaign.sith(p)) text=text.replace("/venator ", "/providence ");
        p.sendSystemMessage(Component.literal(text));
        return 0;
    }
    static int invite(ServerPlayer p,ServerPlayer guest) {
        var data=get(p.server);
        if(data.command(p)==null || !p.isAlive() || p.isSpectator())
            return tell(p,"Invite crew from aboard your own carrier.");
        if(onDeck(guest) || !data.crew.invite(p.getUUID(),guest.getUUID(),p.server.overworld().getGameTime()))
            return tell(p,"That player is already on a flight deck.");
        String captain=p.getGameProfile().getName();
        String root=Campaign.sith(p)?"/providence":"/venator";
        String command=root+" join "+captain;
        guest.sendSystemMessage(Component.literal(captain+" invites you aboard their carrier. ")
                .append(Component.literal("[Board]").withStyle(style->style.withColor(ChatFormatting.AQUA)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,command))))
                .append(" or use "+command+" within 2 minutes. "+root+" leave returns you here."));
        tell(p,"Invited "+guest.getGameProfile().getName()+" to the bridge.");
        return 1;
    }

    static int join(ServerPlayer guest,ServerPlayer captain) {
        var data=get(guest.server);
        var b=data.command(captain);
        if(b==null || !captain.isAlive() || captain.isSpectator())
            return tell(guest,"The captain is no longer aboard.");
        if(!guest.isAlive() || onDeck(guest) || guest.isPassenger() || guest.isVehicle() || guest.isSleeping()
                || com.pinnacle.pop.smuggling.FalconCabin.inside(guest.level()))
            return tell(guest,"Leave your vehicle or cabin before boarding as crew.");
        var ticket=new FleetCrew.Visit(captain.getUUID(),guest.level().dimension().location(),
                guest.position(),guest.getYRot(),guest.getXRot());
        if(!data.crew.accept(guest.getUUID(),ticket,guest.server.overworld().getGameTime()))
            return tell(guest,"Ask the captain for a fresh /venator invite.");
        var deck=captain.serverLevel();
        var start=b.origin.offset(FlightDeck.ENTRY);
        Vec3 entry=null;
        for(int x:new int[]{1,-1,2,-2,0}) {
            var space=new AABB(start.offset(x,0,0)).expandTowards(0,1,0);
            if(!deck.noCollision(guest,space)) continue;
            entry=Vec3.atBottomCenterOf(start.offset(x,0,0));
            if(deck.getEntitiesOfClass(ServerPlayer.class,space).isEmpty()) break;
        }
        if(entry==null) {
            data.crew.leave(guest.getUUID());
            return tell(guest,"The bridge entrance is obstructed. Contact the captain.");
        }
        guest.teleportTo(deck,entry.x,entry.y,entry.z,0,-9);
        if(guest.level()!=deck) {
            data.crew.leave(guest.getUUID());
            return tell(guest,"Could not board the carrier.");
        }
        guest.setDeltaMovement(Vec3.ZERO);
        guest.resetFallDistance();
        b.ashore.remove(guest.getUUID());
        data.setDirty();
        tell(guest,"Welcome aboard. Watch the battle from the bridge or take a blue and gold terminal to Observation. /venator leave returns you home.");
        tell(captain,guest.getGameProfile().getName()+" joined the crew.");
        return 1;
    }

    private static int dismiss(ServerPlayer captain,ServerPlayer guest) {
        var data=get(captain.server);
        var ticket=data.crew.visit(guest.getUUID());
        if(ticket==null || !ticket.captain().equals(captain.getUUID()) || !onDeck(guest))
            return tell(captain,"That player is not aboard your ship.");
        tell(guest,"The captain has ended your visit.");
        return data.disembark(guest,ticket);
    }

    private int disembark(ServerPlayer guest,FleetCrew.Visit ticket) {
        var level=Galaxy.level(guest.server,ticket.world());
        var dest=ticket.position();
        if(level==null || level==guest.serverLevel() || !level.getWorldBorder().isWithinBounds(BlockPos.containing(dest))
                || !level.noCollision(guest,guest.getBoundingBox().move(dest.subtract(guest.position())))) {
            level=guest.server.overworld();
            dest=Vec3.atBottomCenterOf(level.getHeightmapPos(
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,level.getSharedSpawnPos()));
            tell(guest,"Return site unavailable. Evacuated to world spawn.");
        }
        guest.teleportTo(level,dest.x,dest.y,dest.z,ticket.yaw(),ticket.pitch());
        if(onDeck(guest)) return tell(guest,"Departure cancelled. Please try /venator leave again.");
        guest.setDeltaMovement(Vec3.ZERO);
        guest.resetFallDistance();
        com.pinnacle.pop.power.PowerData.setNoFallUntil(guest,level.getGameTime()+200);
        forgetGuest(guest.getUUID());
        return 1;
    }

    private void forgetGuest(UUID id) {
        idleGuests.remove(id);
        if(crew.leave(id)) setDirty();
    }

    public static int board(ServerPlayer p) {
        if(onDeck(p) || !p.isAlive() || p.isSpectator()) return 0;
        var deck=Galaxy.level(p.server,DECK);
        if(deck==null) return tell(p,"Flight deck unavailable. Check the server dimension data.");
        boolean orbit=Galaxy.isOrbit(p.level());
        Starship shuttle=p.getVehicle() instanceof Starship s?s:null;
        var registry=get(p.server);
        var b=registry.ships.get(p.getUUID());
        // A captain from an older save may still need to collect a docked shuttle.
        boolean recovery=b!=null && b.docked!=null && shuttle==null;
        if(carriers(p)==0 && !recovery && (b==null || !b.strip.landed())) return locked(p);
        registry.forgetGuest(p.getUUID());
        if(b!=null && b.strip.reserved()) {
            var port=homePort(p.server,b);
            if(!b.strip.landed()) return tell(p,"Landing or takeoff in progress.");
            if(port==null || port.level!=p.level() || p.isPassenger() || !p.blockPosition().closerThan(port.gate(),18))
                return tell(p,"Board on foot at your gold gate. Use /venator locate.");
            var entry=b.origin.offset(FlightDeck.ENTRY);
            deck.getChunkAt(entry);
            if(!deck.noCollision(new AABB(entry).expandTowards(0,1,0))) return tell(p,"Bridge entrance obstructed.");
            p.teleportTo(deck,entry.getX()+.5,entry.getY(),entry.getZ()+.5,0,0);
            p.resetFallDistance();
            b.windowPilot=-1;
            tell(p,b.authorized(p) ? "Surface berth. /venator takeoff for orbit or /venator leave for the pier." :
                    "Recovery only. Use /venator takeoff, then /venator leave to collect your shuttle.");
            return 1;
        }
        if(!p.isCreative() && (!orbit || shuttle==null && !recovery))
            return tell(p,"Fly a Wayfarer into orbit, then use /venator board.");
        if(p.isPassenger() && (shuttle==null || shuttle.getPassengers().size()!=1 || shuttle.jumpTicks()!=0))
            return tell(p,"Board from a solo Wayfarer with no jump in progress.");
        if(shuttle!=null && shuttle.owner()!=null && !shuttle.owner().equals(p.getUUID()))
            return tell(p,"Only the registered pilot can dock this Wayfarer.");
        if(b!=null && !p.isCreative() && (!b.orbit.equals(p.level().dimension().location())
                || p.position().distanceTo(b.battle.position())>DOCK_RANGE))
            return tell(p,"Approach within "+DOCK_RANGE+" m of your carrier. Use /venator locate.");
        if(b!=null && b.docked!=null && shuttle!=null)
            return tell(p,"Hangar occupied. Board without a ship to recover your docked Wayfarer.");
        if(b==null) {
            int i=registry.ships.size();
            b=new Berth(new BlockPos((i%128)*1024,96,(i/128)*1024));
            if(!deck.getWorldBorder().isWithinBounds(b.origin.offset(60,0,100))) return tell(p,"No berths within the world border.");
            b.install(deck,false);
            registry.ships.put(p.getUUID(),b);
        }
        if(b.deckVersion<DECK_VERSION) b.install(deck,true);
        b.evacuation=0;
        b.onSortie=false;
        b.home=p.level().dimension().location();
        b.yaw=p.getYRot();b.pitch=p.getXRot();
        b.returnTo=shuttle==null?p.position():shuttle.position();
        b.shuttle=null;
        b.jumped=false;
        b.windowPilot=-1;
        if(b.battle==null) {
            b.orbit=orbit?b.home:Coruscant.ORBIT;
            var offset=Vec3.directionFromRotation(0,b.yaw).scale(425);
            b.battle=new FleetBattle(new Vec3(p.getX()+offset.x,205,p.getZ()+offset.z),b.yaw);
        }
        registry.setDirty();
        if(shuttle!=null) {
            p.stopRiding();
            if(shuttle.transferEmpty(deck,Vec3.atBottomCenterOf(b.pad()),0)==null) {
                p.startRiding(shuttle,true);
                return tell(p,"Hangar approach obstructed. Docking cancelled.");
            }
            b.docked=shuttle.getUUID();
            b.issued=true;
        } else provision(p,deck,b);
        // Keep the same hangar and return pass if a legacy captain takes a different oath.
        if(carriers(p)>0) {
            b.battle.providence=Campaign.sith(p);
            b.battle.squadron(carriers(p)>1);
        }
        var entry=b.origin.offset(FlightDeck.ENTRY);
        p.teleportTo(deck,entry.getX()+.5,entry.getY(),entry.getZ()+.5,0,0);
        p.resetFallDistance();
        p.displayClientMessage(Component.literal(b.authorized(p) ?
                "White helm light ahead    /    Sneak + use for landing and crew" :
                "Recovery only    /    Use /venator leave to collect your shuttle"),true);
        return 1;
    }

    private static void provision(ServerPlayer p,ServerLevel deck,Berth b) {
        if(!p.isCreative() || b.issued || b.docked!=null || b.shuttle!=null) return;
        deck.getChunkAt(b.pad());
        var ship=ModEntities.STARSHIP.get().create(deck);
        if(ship==null) return;
        ship.moveTo(b.pad(),0,0);
        if(!deck.noCollision(ship) || !deck.addFreshEntity(ship)) return;
        ship.claim(p);
        b.docked=ship.getUUID();
        b.issued=true;
        get(p.server).setDirty();
    }

    public static Component beacon(ServerPlayer p) {
        var b=get(p.server).ships.get(p.getUUID());
        if(b==null) return Campaign.sith(p) ? Component.literal("Y 48 to descend  •  /providence board")
                : Component.translatable("starship.pinnacleofpower.orbit");
        String root=b.battle.providence?"/providence":"/venator";
        if(b.strip.reserved()) return Component.literal(b.battle.designation()+"  /  Surface berth    "+root+" locate");
        if(!b.orbit.equals(p.level().dimension().location()))
            return Component.literal(b.battle.designation()+"  /  "+b.orbit.getPath()+"    "+root+" locate");
        Vec3 delta=b.battle.position().subtract(p.position());
        int distance=(int)Math.ceil(delta.length());
        int yaw=(int)Math.round(Math.toDegrees(Math.atan2(-delta.x,delta.z)));
        return Component.literal(b.battle.designation()+"   "+distance+" m    "+(distance<=DOCK_RANGE?root+" board":
                "Yaw "+yaw+"   Y "+(int)b.battle.position().y));
    }

    public static int launchShuttle(ServerPlayer p,Starship clicked) {
        var data=get(p.server);
        var b=data.ownedDeck(p);
        if(b==null || !p.isAlive() || p.isSpectator() || p.isPassenger() || b.live) return 0;
        if(b.strip.reserved()) return tell(p,"Use /venator takeoff before launching a shuttle.");
        if(b.docked==null) return tell(p,"No shuttle docked. Use /venator leave.");
        var deck=p.serverLevel();
        deck.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.POST_TELEPORT,
                new net.minecraft.world.level.ChunkPos(b.pad()),1,p.getId());
        deck.getChunkAt(b.pad());
        if(!(deck.getEntity(b.docked) instanceof Starship ship))
            return tell(p,"Waiting for the hangar. Approach the central pad and retry.");
        if(clicked!=null && clicked!=ship) return 0;
        var orbit=Galaxy.level(p.server,b.orbit);
        if(orbit==null) return tell(p,"Orbit unavailable.");
        Vec3 at=b.battle.position().add(0,96,0);
        var next=ship.transferEmpty(orbit,at,0);
        if(next==null) return tell(p,"Launch corridor blocked. Move the carrier and retry.");
        b.docked=null;
        data.setDirty();
        p.teleportTo(orbit,at.x,at.y,at.z,0,32);
        if(p.level()==orbit) p.startRiding(next,true);
        p.resetFallDistance();
        p.playNotifySound(SoundEvents.FIREWORK_ROCKET_LAUNCH,SoundSource.PLAYERS,1,.6f);
        tell(p,"Descend to Y 48 for atmospheric entry. Return to orbit and follow /venator locate to dock.");
        return 1;
    }

    private static ServerLevel route(MinecraftServer server,ResourceLocation surface) {
        var world=Galaxy.level(server,surface);
        return world==null || Galaxy.isOrbit(world)?null:Galaxy.boundary(world,Double.MAX_VALUE);
    }

    public static void chart(ServerPlayer p) {
        var b=get(p.server).command(p);
        if(b==null || !b.live || b.battle.seat()!=0 || b.charge>0) return;
        if(!b.battle.jumpReady()) {
            tell(p,"Secure the sector and recover the wing before jumping.");
            return;
        }
        b.close(p);
        if(b.docked==null) tell(p,"Dock a Wayfarer first. Use /venator leave to retrieve it.");
        else {
            var entries=Galaxy.reachable(p.server).stream().filter(w->route(p.server,w.dimension())!=null)
                    .map(w->new Galaxy.Entry(w,0,0,w.dimension().equals(Galaxy.surface(b.orbit)))).toList();
            Network.CH.send(PacketDistributor.PLAYER.with(()->p),new ConsolePacket(ConsolePacket.Page.CARRIER,
                    Credits.get(p),entries,java.util.List.of()));
        }
    }

    public static void jump(ServerPlayer p,ResourceLocation target) {
        var b=get(p.server).command(p);
        if(b==null || b.live || b.docked==null || !b.battle.jumpReady()
                || Galaxy.surface(b.orbit).equals(target) || route(p.server,target)==null
                || Galaxy.reachable(p.server).stream().noneMatch(w->w.dimension().equals(target))) return;
        b.open(p,0,b.origin.offset(FlightDeck.HELM));
        if(!b.live) return;
        b.course=target;
        b.charge=CHARGE;
        p.playNotifySound(SoundEvents.BEACON_ACTIVATE,SoundSource.PLAYERS,1,.55f);
    }

    private static void advanceJump(ServerPlayer p,Berth b) {
        if(--b.charge==15) p.playNotifySound(SoundEvents.TRIDENT_RIPTIDE_3,SoundSource.PLAYERS,1,.65f);
        if(b.charge!=0) return;
        var orbit=route(p.server,b.course);
        if(orbit==null || !orbit.getWorldBorder().isWithinBounds(BlockPos.containing(b.battle.position()))) {
            tell(p,"Jump aborted. Destination unavailable.");
        } else {
            b.orbit=orbit.dimension().location();
            b.jumped=true;
            b.windowPilot=-1;
            p.playNotifySound(SoundEvents.ENDERMAN_TELEPORT,SoundSource.PLAYERS,.85f,.55f);
            tell(p,"Orbit established."+(homePort(p.server,b)==null?" Use /venator launch for surface flight.":" Press V at the helm for landing and crew."));
        }
        b.course=null;
        b.keys=0;b.steer=b.tilt=0;
    }

    // A sortie keeps the captain's Wayfarer and original return coordinates aboard.
    static ResourceLocation surfaceForDrop(ServerPlayer p) {
        var b=get(p.server).command(p);
        return b==null || b.strip.reserved() || b.live || b.evacuation>0 ? null : Galaxy.surface(b.orbit);
    }

    static boolean dropCaptain(ServerPlayer p,ServerLevel level,BlockPos feet) {
        var data=get(p.server);
        var b=data.command(p);
        if(b==null || !level.dimension().location().equals(surfaceForDrop(p))) return false;
        p.teleportTo(level,feet.getX()+.5,feet.getY(),feet.getZ()+.5,180,5);
        if(p.level()!=level) return false;
        b.onSortie=true;
        b.windowPilot=-1;
        p.resetFallDistance();
        data.setDirty();
        return true;
    }

    static boolean awaitingExtraction(ServerPlayer p) {
        var b=get(p.server).ships.get(p.getUUID());
        return b!=null && b.onSortie && Galaxy.surface(b.orbit).equals(p.level().dimension().location());
    }

    static int recoverDrop(ServerPlayer p) {
        var data=get(p.server);
        if(!awaitingExtraction(p)) return tell(p,"Extraction is for captains deployed from their carrier.");
        var b=data.ships.get(p.getUUID());
        var level=Galaxy.level(p.server,DECK);
        var entry=b.origin.offset(FlightDeck.ENTRY);
        if(level==null || !level.getWorldBorder().isWithinBounds(entry)) return tell(p,"Flight deck unavailable.");
        level.getChunkAt(entry);
        if(!level.noCollision(new AABB(entry).expandTowards(0,1,0))) return tell(p,"Bridge entrance obstructed.");
        p.teleportTo(level,entry.getX()+.5,entry.getY(),entry.getZ()+.5,0,0);
        if(p.level()!=level) return 0;
        p.resetFallDistance();
        b.onSortie=false;
        b.windowPilot=-1;
        data.setDirty();
        return 1;
    }

    public static int leave(ServerPlayer p) {
        var data=get(p.server);
        if(!onDeck(p)) return 0;
        var visit=data.crew.visit(p.getUUID());
        if(visit!=null) return data.disembark(p,visit);
        var b=data.ships.get(p.getUUID());
        if(b==null) return 0;
        b.close(p);
        if(b.strip.moving()) return tell(p,"Wait for docking operations to finish.");
        if(b.strip.landed()) {
            var port=homePort(p.server,b);
            return port!=null && port.walk(p,port.gate())?1:0;
        }
        if(b.docked!=null && (!p.isCreative() || b.jumped || b.orbit.equals(b.home)))
            return launchShuttle(p,null);
        var world=Galaxy.level(p.server,b.home);
        Vec3 dest=b.returnTo;
        Starship ride=null;
        if(world!=null && b.shuttle!=null) {
            var chunk=new net.minecraft.world.level.ChunkPos(BlockPos.containing(dest));
            world.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.POST_TELEPORT,chunk,1,p.getId());
            world.getChunkAt(BlockPos.containing(dest));
            // Empty ship chunks may still be loading their saved entities.
            if(world.getEntity(b.shuttle) instanceof Starship s && !s.isVehicle()) {
                ride=s;dest=s.position();
            } else if(b.evacuation!=1) {
                if(b.evacuation==0) {
                    b.evacuation=61;
                    tell(p,"Locating your Wayfarer…");
                }
                return 0;
            } else world=null;
        }
        b.evacuation=0;
        if(world==null || ride==null && !world.noCollision(p,p.getBoundingBox().move(dest.subtract(p.position())))) {
            world=p.server.overworld();
            BlockPos spawn=world.getSharedSpawnPos();
            dest=Vec3.atBottomCenterOf(world.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,spawn));
            tell(p,"Return berth unavailable. Evacuated to world spawn.");
        }
        p.teleportTo(world,dest.x,dest.y,dest.z,b.yaw,b.pitch);
        if(ride!=null && p.level()==world) p.startRiding(ride,true);
        p.resetFallDistance();
        data.setDirty();
        return 1;
    }

    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickBlock e) {
        if(e.getHand()!=InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)) return;
        var data=get(p.server);
        if(!onDeck(p)) {
            if(!p.blockPosition().closerThan(e.getPos(),7)) return;
            var port=Starport.get(p.serverLevel());
            if(port==null || !port.ready()) return;
            var local=e.getPos().subtract(port.origin);
            if(Math.abs(local.getZ())>3) return;
            if(Math.abs(local.getX()-40)<=1 && local.getY()>=0 && local.getY()<=6) transit(p);
            else if(data.occupied(port) && (port.hull(e.getPos()) ||
                    Math.abs(local.getX()-32)<=1 && local.getY()>=0 && local.getY()<=6)) {
                var own=data.ships.get(p.getUUID());
                if(own==null || !own.strip.landed() || homePort(p.server,own)!=port) return;
                board(p);
            } else return;
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
            return;
        }
        var b=data.current(p);
        if(b==null || !b.contains(p)) return;
        var local=e.getPos().subtract(b.origin);
        var stations=ShipInterior.STOPS;
        int station=stations.indexOf(new BlockPos(local.getX(),local.getZ()<0?14:1,local.getZ()));
        if(station>=0 && local.getY()>=stations.get(station).getY() &&
                local.getY()<=stations.get(station).getY()+2 && p.blockPosition().closerThan(e.getPos(),7)) {
            int next=Math.floorMod(station+(p.isShiftKeyDown()?-1:1),stations.size());
            BlockPos at=b.origin.offset(stations.get(next)).offset(-2,0,0);
            p.teleportTo(p.serverLevel(),at.getX()+.5,at.getY(),at.getZ()+.5, -90,0);
            p.playNotifySound(net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE,net.minecraft.sounds.SoundSource.PLAYERS,.48f,1.48f);
            p.displayClientMessage(Component.literal("◆  "+ShipInterior.NAMES[next]+"   /   "+(next+1)+" of "+stations.size()),true);
        } else if(FlightDeck.isDropTable(local) && p.blockPosition().closerThan(e.getPos(),7)) {
            if(p.isShiftKeyDown() && data.command(p)==b) GroundBattle.deploy(p);
            else GroundBattle.status(p);
        } else if(local.equals(FlightDeck.HELM) || local.equals(CAPTAIN.below())) {
            if(data.command(p)!=b) tell(p,"The helm is reserved for the captain.");
            else if(p.isShiftKeyDown() || b.strip.reserved()) controls(p);
            else b.open(p,0,e.getPos());
        } else if(local.equals(FlightDeck.EXIT) && p.blockPosition().closerThan(e.getPos(),8)) leave(p);
        else return;
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }
    private static boolean hull(Starport port,BlockPos pos) {
        return port!=null && get(port.level.getServer()).occupied(port) && port.hull(pos);
    }
    @SubscribeEvent public static void blast(net.minecraftforge.event.level.ExplosionEvent.Detonate e) {
        if(e.getLevel() instanceof ServerLevel level) {
            var port=Starport.get(level);
            if(port!=null && get(level.getServer()).occupied(port)) e.getAffectedBlocks().removeIf(port::hull);
        }
    }
    @SubscribeEvent public static void protect(BlockEvent.BreakEvent e){
        if(e.getLevel() instanceof ServerLevel level && hull(Starport.get(level),e.getPos())) e.setCanceled(true);
        if(e.getPlayer().level().dimension().location().equals(DECK)) e.setCanceled(true);
    }
    @SubscribeEvent public static void protect(BlockEvent.EntityPlaceEvent e){
        if(e.getLevel() instanceof Level level && level.dimension().location().equals(DECK)) e.setCanceled(true);
    }
    // Docked hulls leave through launchShuttle. Cabin and third-party mounts must not pilot them in place.
    @SubscribeEvent public static void dockedMount(EntityMountEvent event) {
        if(event.isMounting() && event.getEntityBeingMounted() instanceof Starship ship
                && ship.level().dimension().location().equals(DECK)) event.setCanceled(true);
    }
    static void launch(ServerPlayer p,DockedFighter pad) {
        var b=get(p.server).command(p);
        if(b==null || pad.bay<1 || pad.bay>8 || !pad.blockPosition().equals(b.origin.offset(FlightDeck.BAYS.get(pad.bay-1)))) return;
        b.open(p,pad.bay,pad.blockPosition());
    }
    public static void input(ServerPlayer p,FleetPacket m) {
        var b=get(p.server).command(p);
        if(b==null || !b.live) return;
        if((m.action()&FleetFrame.EXIT)!=0){b.close(p);return;}
        b.keys=m.keys();b.action|=m.action();b.timeout=30;
        b.steer=m.steer()/127f;b.tilt=Math.max(-1,m.pitch()/127f);
        if(m.target()>=9) b.selected=m.target();
    }
    @SubscribeEvent public static void logoff(PlayerEvent.PlayerLoggedOutEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) {
            var data=get(p.server);
            var b=data.ships.get(p.getUUID());
            data.idleGuests.remove(p.getUUID());
            data.crew.clearInvites(p.getUUID());
            if(b!=null) {
                b.windowPilot=-1;
                b.close(p);
            }
        }
    }

    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent e) {
        if(!e.getFrom().location().equals(DECK) || !(e.getEntity() instanceof ServerPlayer p)) return;
        var data=get(p.server);
        data.crew.clearInvites(p.getUUID());
        data.forgetGuest(p.getUUID());
        var own=data.ships.get(p.getUUID());
        if(own!=null) own.close(p);
    }

    private static void stayAboard(ServerPlayer p,Berth b) {
        if(!b.contains(p) && p.isAlive()) {
            var v=Vec3.atBottomCenterOf(b.origin.offset(FlightDeck.ENTRY));
            p.teleportTo(v.x,v.y,v.z);
            p.setDeltaMovement(Vec3.ZERO);
            p.resetFallDistance();
        }
    }

    // A second pass lets every window use the exact pilot snapshot, regardless of login order.
    // Never call battle.frame() here. It drains flashes and would hide impacts from later observers.
    private void observe(ServerPlayer p) {
        var visit=crew.visit(p.getUUID());
        if(visit==null || !onDeck(p) || !p.isAlive()) return;
        var b=ships.get(visit.captain());
        if(b==null) {disembark(p,visit);return;}
        stayAboard(p,b);
        if(b.live) {
            idleGuests.remove(p.getUUID());
            if(b.broadcast!=null) b.send(p,View.WINDOW,b.broadcast);
        } else if(idleGuests.getOrDefault(p.getUUID(),-1)!=p.getId()) {
            b.send(p,View.WINDOW,b.battle.snapshot());
            idleGuests.put(p.getUUID(),p.getId());
        }
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END) return;
        var server=e.getServer();
        get(server).ports(server,server.getTickCount());
        update(server,server.getTickCount(),server.getPlayerList().getPlayers());
    }

    static void update(MinecraftServer server,int now,List<ServerPlayer> players) {
        var data=get(server);
        for(var p:players) {
            if(data.crew.visit(p.getUUID())!=null) {
                if(onDeck(p)) continue;
                data.forgetGuest(p.getUUID()); // death or a return through another mod
            }
            var b=data.ships.get(p.getUUID());
            if(b==null) continue;
            b.broadcast=null;
            if(onDeck(p) && !b.live) {
                stayAboard(p,b);
                if(b.windowPilot!=p.getId()) {
                    b.windowPilot=p.getId();
                    b.send(p,View.WINDOW,b.battle.snapshot());
                }
            }
            if(onDeck(p) && b.deckVersion<DECK_VERSION) {
                b.install(p.serverLevel(),true);
                data.setDirty();
            }
            if(b.live) {
                data.setDirty();
                if(!onDeck(p) || !b.authorized(p) || !p.isAlive() || p.isSpectator() || --b.timeout<=0 || !p.blockPosition().closerThan(b.console,15)) {
                    b.close(p);continue;
                }
                if(b.charge>0) advanceJump(p,b);
                else {
                    boolean won=b.battle.won();
                    b.battle.step(b.keys,b.action,b.selected,b.steer,b.tilt);
                    if(!won && b.battle.won()) Quests.record(p,Deed.FLEET_VICTORY);
                }
                b.action=0;b.selected=-1;
                b.pads(p.serverLevel());
                if(now%2==0) {
                    b.broadcast=b.battle.frame();
                    b.send(p,View.UPDATE,b.broadcast);
                    nearby(server,b,b.broadcast);
                }
            } else if(onDeck(p)) {
                if(now%40==0) provision(p,p.serverLevel(),b);
                if(b.evacuation>1 && --b.evacuation%5==1) {leave(p);continue;}
                if(now%40==0){b.mask=-1;b.pads(p.serverLevel());}
            }
        }
        if(!data.crew.empty()) for(var p:players) data.observe(p);
        if(now%20==0) {
            for(var b:data.ships.values()) if(!b.live) nearby(server,b,null);
            data.surfaceTraffic(players);
        }
    }

    // Read the committed orbit, not the jump course. Saved, unattended ships remain visible.
    HashMap<ResourceLocation,Integer> surfaceCounts() {
        var counts=new HashMap<ResourceLocation,Integer>();
        for(var berth:ships.values()) {
            if(berth.strip.reserved() || !berth.battle.visibleFromSurface()) continue;
            var surface=Galaxy.surface(berth.orbit);
            if(!surface.equals(berth.orbit)) counts.merge(surface,berth.battle.venators(),Integer::sum);
        }
        return counts;
    }

    private void surfaceTraffic(List<ServerPlayer> players) {
        if(players.isEmpty()) return;
        var counts=surfaceCounts();
        var dreadnaughts=new HashMap<ResourceLocation,Integer>();
        for(var b:ships.values()) {
            if(b.battle.providence && !b.strip.reserved() && b.battle.visibleFromSurface())
                dreadnaughts.merge(Galaxy.surface(b.orbit),b.battle.venators(),Integer::sum);
        }
        var messages=new HashMap<ResourceLocation,OrbitalTraffic>();
        for(var player:players) {
            var id=player.level().dimension().location();
            var planet=Galaxy.world(id);
            if(planet==null) continue;
            // Include empty formations so departures also clear quiet outer planets.
            var message=messages.computeIfAbsent(id,key->OrbitalTraffic.above(planet,counts.getOrDefault(key,0),dreadnaughts.getOrDefault(key,0)));
            Network.CH.send(PacketDistributor.PLAYER.with(()->player),message);
        }
    }
    private static void nearby(MinecraftServer server,Berth b,FleetFrame frame) {
        if(b.strip.reserved()) return;
        var orbit=Galaxy.level(server,b.orbit);
        if(orbit==null) return;
        for(var player:orbit.players()) if(player.position().distanceToSqr(b.battle.position())<1800*1800) {
            if(frame==null) frame=b.battle.frame();
            b.send(player,View.OUTSIDE,frame);
        }
    }
    @Override public CompoundTag save(CompoundTag t) {
        ListTag list=new ListTag();
        ships.forEach((id,b)->{
            CompoundTag ship=new CompoundTag();
            ship.putByte("Refit",(byte)b.deckVersion);ship.putUUID("Owner",id);ship.putLong("Origin",b.origin.asLong());
            ship.putString("Orbit",b.orbit.toString());ship.putString("Home",b.home.toString());
            ship.putDouble("X",b.returnTo.x);ship.putDouble("Y",b.returnTo.y);ship.putDouble("Z",b.returnTo.z);
            ship.putFloat("Yaw",b.yaw);ship.putFloat("Pitch",b.pitch);
            if(b.shuttle!=null) ship.putUUID("Shuttle",b.shuttle);
            ship.putBoolean("Jumped",b.jumped);
            ship.putBoolean("OnSortie",b.onSortie);
            ship.putBoolean("Issued",b.issued);
            if(b.docked!=null) ship.putUUID("Docked",b.docked);
            b.strip.save(ship);
            if(!b.ashore.isEmpty()) ship.put("ShorePasses",FleetCrew.saveVisits(b.ashore));
            ship.put("Battle",b.battle.save());list.add(ship);
        });
        t.put("Ships",list);
        crew.save(t);
        return t;
    }
    static FleetCommand load(CompoundTag t) {
        var data=new FleetCommand();
        data.crew.load(t);
        for(var raw:t.getList("Ships",10)) {
            var s=(CompoundTag)raw;
            var b=new Berth(BlockPos.of(s.getLong("Origin")));
            b.deckVersion=s.getByte("Refit");
            b.orbit=ResourceLocation.parse(s.getString("Orbit"));
            b.home=ResourceLocation.parse(s.getString("Home"));
            b.returnTo=new Vec3(s.getDouble("X"),s.getDouble("Y"),s.getDouble("Z"));
            b.yaw=s.getFloat("Yaw");b.pitch=s.getFloat("Pitch");
            if(s.hasUUID("Shuttle")) b.shuttle=s.getUUID("Shuttle");
            b.jumped=s.getBoolean("Jumped");
            b.onSortie=s.getBoolean("OnSortie");
            b.issued=s.getBoolean("Issued");
            if(s.hasUUID("Docked")) b.docked=s.getUUID("Docked");
            b.strip.load(s);
            if(b.strip.landed()) FleetCrew.loadVisits(s.getList("ShorePasses",10),b.ashore);
            b.battle=FleetBattle.load(s.getCompound("Battle"));
            data.ships.put(s.getUUID("Owner"),b);
        }
        return data;
    }
}
