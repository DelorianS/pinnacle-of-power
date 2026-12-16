package com.pinnacle.pop.fleet;

import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.net.FleetPacket;
import com.pinnacle.pop.net.FleetPacket.View;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.registry.ModEntities;

import com.pinnacle.pop.space.Galaxy;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.UUID;

@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class FleetCommand extends SavedData {
    public static final ResourceLocation DECK=ResourceLocation.fromNamespaceAndPath("pinnacleofpower","venator");
    private final HashMap<UUID,Berth> ships=new HashMap<>();

    /** Walking spaces stay fixed on their own grid. Only the fleet in orbit moves. */
    private static class Berth {
        final BlockPos origin;
        FleetBattle battle;
        ResourceLocation orbit,home;
        Vec3 returnTo;
        UUID shuttle;
        float yaw,pitch;
        boolean live, refitted;
        int keys,action,timeout,mask=-1,selected=-1,evacuation;
        float steer,tilt;
        BlockPos console;

        Berth(BlockPos origin){this.origin=origin;}
        void pads(ServerLevel deck) {
            if(mask==battle.parkedMask()) return;
            mask=battle.parkedMask();
            var box=new AABB(origin.offset(-55,0,0),origin.offset(55,10,87));
            for(var pad:deck.getEntitiesOfClass(DockedFighter.class,box))
                pad.parked(battle.parked(pad.bay));
        }
        void install(ServerLevel deck,boolean existing) {
            FlightDeck.build(deck,origin);
            if(!existing) for(int i=0;i<FlightDeck.BAYS.size();i++) {
                var pad=ModEntities.FIGHTER.get().create(deck);
                var at=origin.offset(FlightDeck.BAYS.get(i));
                pad.bay=i+1;
                pad.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
                deck.addFreshEntity(pad);
            }
            int base=FlightDeck.CREW.size();
            for(int i=existing?base:0;i<base+ShipInterior.POSTS.size();i++) {
                var crew=ModEntities.CLONE_CREW.get().create(deck);
                var at=origin.offset(i<base?FlightDeck.CREW.get(i):ShipInterior.POSTS.get(i-base));
                crew.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,180,0);
                crew.station(i,at);
                deck.addFreshEntity(crew);
            }
            refitted=true;
        }
        void send(ServerPlayer p,int mode,FleetFrame frame) {
            Network.CH.send(PacketDistributor.PLAYER.with(()->p),new View(mode,origin.asLong(),orbit,frame));
        }
        void open(ServerPlayer p,int seat,BlockPos pos) {
            if(live || evacuation>0 || !p.isAlive() || p.isSpectator() || !onDeck(p) || !p.blockPosition().closerThan(pos,14)
                    || !battle.pilot(seat)) return;
            console=pos;live=true;timeout=120;
            keys=action=0;steer=tilt=0;selected=-1;
            pads(p.serverLevel());
            send(p,View.OPEN,battle.frame());
        }
        void close(ServerPlayer p) {
            if(!live) return;
            live=false;
            battle.standDown();
            if(onDeck(p)) pads(p.serverLevel());
            if(!p.hasDisconnected()) send(p,View.CLOSE,null);
        }
    }
    private static boolean onDeck(ServerPlayer p){return p.level().dimension().location().equals(DECK);}
    private static FleetCommand get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FleetCommand::load,FleetCommand::new,"pop_venators");
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("venator")
            .then(Commands.literal("board").executes(ctx->board(ctx.getSource().getPlayerOrException())))
            .then(Commands.literal("leave").executes(ctx->leave(ctx.getSource().getPlayerOrException())))
            .then(Commands.literal("helm").executes(ctx->{
                var p=ctx.getSource().getPlayerOrException();
                var b=get(p.server).ships.get(p.getUUID());
                if(!onDeck(p) || b==null) return 0;
                var pos=b.origin.offset(FlightDeck.HELM);
                if(!p.blockPosition().closerThan(pos,14)) return tell(p,"Go to the bridge and use the lit helm.");
                b.open(p,0,pos);return 1;
            })));
    }

    private static int tell(ServerPlayer p,String text){p.sendSystemMessage(Component.literal(text));return 0;}
    public static int board(ServerPlayer p) {
        if(onDeck(p) || !p.isAlive() || p.isSpectator()) return 0;
        var deck=Galaxy.level(p.server,DECK);
        if(deck==null) return tell(p,"Flight deck unavailable. Check the server dimension data.");
        boolean orbit=Galaxy.isOrbit(p.level());
        Starship shuttle=p.getVehicle() instanceof Starship s?s:null;
        if(!p.isCreative() && (!orbit || shuttle==null))
            return tell(p,"Fly a Wayfarer into orbit, then use /venator board.");
        if(p.isPassenger() && (shuttle==null || shuttle.getPassengers().size()!=1 || shuttle.jumpTicks()!=0))
            return tell(p,"Board from a solo Wayfarer with no jump in progress.");
        var registry=get(p.server);
        var b=registry.ships.get(p.getUUID());
        if(b==null) {
            int i=registry.ships.size();
            b=new Berth(new BlockPos((i%128)*1024,96,(i/128)*1024));
            if(!deck.getWorldBorder().isWithinBounds(b.origin.offset(60,0,100))) return tell(p,"No berths within the world border.");
            b.install(deck,false);
            registry.ships.put(p.getUUID(),b);
        }
        if(!b.refitted) b.install(deck,true);
        b.evacuation=0;
        b.home=p.level().dimension().location();
        b.yaw=p.getYRot();b.pitch=p.getXRot();
        b.returnTo=shuttle==null?p.position():shuttle.position();
        b.shuttle=shuttle==null?null:shuttle.getUUID();
        if(b.battle==null) {
            b.orbit=orbit?b.home:Coruscant.ORBIT;
            var offset=Vec3.directionFromRotation(0,b.yaw).scale(425);
            b.battle=new FleetBattle(new Vec3(p.getX()+offset.x,205,p.getZ()+offset.z),b.yaw);
        }
        registry.setDirty();
        p.stopRiding();
        var entry=b.origin.offset(FlightDeck.ENTRY);
        p.teleportTo(deck,entry.getX()+.5,entry.getY(),entry.getZ()+.5,0,0);
        p.resetFallDistance();
        tell(p,"VENATOR   /   Right-click the lit helm ahead or take the side stairs down to the fighters. Blue and gold terminals take you forward. Sneak to go back. Use /venator leave to disembark.");
        return 1;
    }

    public static int leave(ServerPlayer p) {
        var data=get(p.server);
        var b=data.ships.get(p.getUUID());
        if(b==null || !onDeck(p)) return 0;
        b.close(p);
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
        if(e.getHand()!=InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !onDeck(p)) return;
        var b=get(p.server).ships.get(p.getUUID());
        if(b==null) return;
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
        } else if(local.equals(FlightDeck.HELM)) b.open(p,0,e.getPos());
        else if(local.equals(FlightDeck.EXIT) && p.blockPosition().closerThan(e.getPos(),8)) leave(p);
        else return;
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }
    @SubscribeEvent public static void protect(BlockEvent.BreakEvent e){
        if(e.getPlayer().level().dimension().location().equals(DECK)) e.setCanceled(true);
    }
    @SubscribeEvent public static void protect(BlockEvent.EntityPlaceEvent e){
        if(e.getLevel() instanceof Level level && level.dimension().location().equals(DECK)) e.setCanceled(true);
    }
    static void launch(ServerPlayer p,DockedFighter pad) {
        var b=get(p.server).ships.get(p.getUUID());
        if(b==null || pad.bay<1 || pad.bay>8 || !pad.blockPosition().equals(b.origin.offset(FlightDeck.BAYS.get(pad.bay-1)))) return;
        b.open(p,pad.bay,pad.blockPosition());
    }
    public static void input(ServerPlayer p,FleetPacket m) {
        if(!onDeck(p)) return;
        var b=get(p.server).ships.get(p.getUUID());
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
            if(b!=null && b.live){b.close(p);data.setDirty();}
        }
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END) return;
        var server=e.getServer();
        var data=get(server);
        int now=server.getTickCount();
        for(var p:server.getPlayerList().getPlayers()) {
            var b=data.ships.get(p.getUUID());
            if(b==null) continue;
            if(onDeck(p) && !b.refitted) {
                b.install(p.serverLevel(),true);
                data.setDirty();
            }
            if(b.live) {
                data.setDirty();
                if(!onDeck(p) || !p.isAlive() || p.isSpectator() || --b.timeout<=0 || !p.blockPosition().closerThan(b.console,15)) {
                    b.close(p);continue;
                }
                b.battle.step(b.keys,b.action,b.selected,b.steer,b.tilt);
                b.action=0;b.selected=-1;
                b.pads(p.serverLevel());
                if(now%2==0) {
                    var frame=b.battle.frame();
                    b.send(p,View.UPDATE,frame);
                    nearby(server,b,frame);
                }
            } else if(onDeck(p)) {
                if(b.evacuation>1 && --b.evacuation%5==1) {leave(p);continue;}
                if(now%40==0){b.mask=-1;b.pads(p.serverLevel());}
                if(p.getY()<70) {
                    var v=Vec3.atBottomCenterOf(b.origin.offset(FlightDeck.ENTRY));
                    p.teleportTo(v.x,v.y,v.z);p.resetFallDistance();
                }
            }
        }
        if(now%20==0) for(var b:data.ships.values()) if(!b.live) nearby(server,b,null);
    }
    private static void nearby(MinecraftServer server,Berth b,FleetFrame frame) {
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
            ship.putBoolean("Refit",b.refitted);ship.putUUID("Owner",id);ship.putLong("Origin",b.origin.asLong());
            ship.putString("Orbit",b.orbit.toString());ship.putString("Home",b.home.toString());
            ship.putDouble("X",b.returnTo.x);ship.putDouble("Y",b.returnTo.y);ship.putDouble("Z",b.returnTo.z);
            ship.putFloat("Yaw",b.yaw);ship.putFloat("Pitch",b.pitch);
            if(b.shuttle!=null) ship.putUUID("Shuttle",b.shuttle);
            ship.put("Battle",b.battle.save());list.add(ship);
        });
        t.put("Ships",list);
        return t;
    }
    private static FleetCommand load(CompoundTag t) {
        var data=new FleetCommand();
        for(var raw:t.getList("Ships",10)) {
            var s=(CompoundTag)raw;
            var b=new Berth(BlockPos.of(s.getLong("Origin")));
            b.refitted=s.getBoolean("Refit");
            b.orbit=ResourceLocation.parse(s.getString("Orbit"));
            b.home=ResourceLocation.parse(s.getString("Home"));
            b.returnTo=new Vec3(s.getDouble("X"),s.getDouble("Y"),s.getDouble("Z"));
            b.yaw=s.getFloat("Yaw");b.pitch=s.getFloat("Pitch");
            if(s.hasUUID("Shuttle")) b.shuttle=s.getUUID("Shuttle");
            b.battle=FleetBattle.load(s.getCompound("Battle"));
            data.ships.put(s.getUUID("Owner"),b);
        }
        return data;
    }
}
