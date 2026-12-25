package com.pinnacle.pop.smuggling;

import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/** The ship keeps moving while its crew walk on a private, gravity-stable block deck. */
@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class FalconCabin extends SavedData {
    public static final ResourceLocation DECK=ResourceLocation.fromNamespaceAndPath("pinnacleofpower","falcon_deck");
    private static final String ABOARD="falcon_aboard";
    private static final int LAYOUT = 1; // Unversioned rooms used the original single deck.
    private final CompoundTag rooms;
    private FalconCabin(CompoundTag rooms) { this.rooms=rooms; }
    private static FalconCabin get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FalconCabin::new,
                () -> new FalconCabin(new CompoundTag()),"pop_falcon_decks");
    }
    @Override public CompoundTag save(CompoundTag tag) { return rooms.copy(); }
    public static boolean inside(Level level) { return level.dimension().location().equals(DECK); }

    static UUID hull(ServerPlayer p) {
        var data=p.getPersistentData();
        return inside(p.level()) && data.hasUUID(ABOARD) ? data.getUUID(ABOARD) : null;
    }

    private static BlockPos origin(CompoundTag room) {
        int id=room.getInt("index");
        return new BlockPos(8+(id%2048)*256,80,8+(id/2048)*256);
    }

    static CompoundTag room(ServerPlayer p) {
        var id=hull(p);
        return id==null ? new CompoundTag() : get(p.server).rooms.getCompound(id.toString());
    }

    static ResourceLocation location(ServerPlayer p) {
        if(inside(p.level())) {
            var id=ResourceLocation.tryParse(room(p).getString("world"));
            if(id!=null) return id;
        }
        return p.level().dimension().location();
    }

    public static boolean hasDeck(Starship ship) {
        return ship.vesselId()!=null && get(ship.level().getServer()).rooms.contains(ship.vesselId().toString());
    }

    public static void track(Starship ship) {
        if(!(ship.level() instanceof ServerLevel level) || ship.vesselId()==null) return;
        var book=get(level.getServer());
        var room=book.rooms.getCompound(ship.vesselId().toString());
        if(!room.contains("index")) return;
        long pos=ship.blockPosition().asLong();
        String world=level.dimension().location().toString();
        int integrity=Math.round(ship.hull()*100), charge=ship.driveStatus() & 127;
        if(room.getLong("pos")==pos && world.equals(room.getString("world"))
                && room.getInt("integrity")==integrity && room.getInt("charge")==charge
                && room.hasUUID("ship") && ship.getUUID().equals(room.getUUID("ship"))) return;
        room.putString("world",world);
        room.putLong("pos",pos);
        room.putInt("integrity",integrity);
        room.putInt("charge",charge);
        room.putUUID("ship",ship.getUUID());
        book.setDirty();
    }

    private static void say(ServerPlayer p,String s) { p.sendSystemMessage(Component.literal(s)); }

    private boolean prepare(ServerLevel deck, CompoundTag room) {
        boolean expansion = net.minecraftforge.fml.ModList.get().isLoaded("star_wars_expansion");
        if (room.getInt("layout") != LAYOUT || room.getBoolean("expansion") != expansion) {
            if (!FalconDeck.build(deck,origin(room),expansion)) return false;
            room.putInt("layout",LAYOUT);
            room.putBoolean("expansion",expansion);
            setDirty();
        }
        // The saved manifest, not the template, determines the contents of each recess.
        for (int i=0; i<FalconDeck.PANELS.length; i++) refresh(deck.getServer(),room,i);
        return true;
    }

    private static void atAirlock(ServerPlayer p,ServerLevel deck,CompoundTag room) {
        var at=origin(room);
        p.teleportTo(deck,at.getX()-9.5,at.getY()+1,at.getZ()+.5,-90,0);
        p.resetFallDistance();
    }

    @SubscribeEvent public static void rejoin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || hull(p)==null) return;
        var room=room(p);
        if (!room.contains("index")) return;
        // Another crewmate may have upgraded the deck while this player was offline.
        if (get(p.server).prepare(p.serverLevel(),room) && !p.level().noCollision(p))
            atAirlock(p,p.serverLevel(),room);
    }

    public static void enter(ServerPlayer p,Starship ship) {
        var deck=Galaxy.level(p.server,DECK);
        if(deck==null || inside(p.level()) || p.level().dimension().location().equals(com.pinnacle.pop.fleet.FleetCommand.DECK)
                || !ship.isFalcon() || (p.isPassenger() && p.getVehicle()!=ship) || p.isSpectator()
                || ship.level()!=p.level() || ship.jumpTicks()!=0) return;
        if (ship.getControllingPassenger()==p && (ship.getPassengers().size()>1 || !ship.resting())) {
            say(p,"Land first and have your passengers enter the cabin before leaving the controls.");
            return;
        }
        if(ship.vesselId()==null) ship.claim(p);
        var book=get(p.server);
        UUID id=ship.vesselId();
        var room=book.rooms.getCompound(id.toString());
        boolean first = !room.contains("index");
        if (first) room.putInt("index",book.rooms.getInt("next"));
        if (!book.prepare(deck,room)) {
            say(p,"Falcon cabin unavailable. Check the ship structure data.");
            return;
        }
        if (first) {
            book.rooms.putInt("next",room.getInt("index")+1);
            book.rooms.put(id.toString(),room);
            book.setDirty();
        }
        track(ship);
        if (p.isPassenger()) p.stopRiding();
        p.getPersistentData().putUUID(ABOARD,id);
        atAirlock(p,deck,room);
        say(p,"Falcon | Cyan tiles to cockpit | Copper to engineering | Central ladder to lookout");
        say(p,"Use the cyan helm to fly. Exit at the orange airlock or with /falconexit.");
        say(p,"Lift an iron floor hatch by the lounge, freight stacks or reactor. Use the recess to stow or retrieve spice.");
    }

    static void leave(ServerPlayer p,boolean pilot) {
        leave(p,pilot,0);
    }

    private static void leave(ServerPlayer p,boolean pilot,int attempt) {
        if(!inside(p.level())) return;
        var room=room(p);
        var level=room.hasUUID("ship") ? Galaxy.level(p.server,location(p)) : null;
        // A docked hull cannot bypass the carrier's crew and launch checks.
        if(level!=null && level.dimension().location().equals(com.pinnacle.pop.fleet.FleetCommand.DECK)) {
            if(pilot) { say(p,"Docked. Use the airlock to evacuate."); return; }
            level=null;
        }
        Starship ship=null;
        if(level!=null && !inside(level)) {
            var pos=BlockPos.of(room.getLong("pos"));
            // Block data is synchronous, but entities become available on later server ticks.
            level.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.POST_TELEPORT,
                    new net.minecraft.world.level.ChunkPos(pos),2,p.getId());
            level.getChunkAt(pos);
            if(level.getEntity(room.getUUID("ship")) instanceof Starship s && hull(p).equals(s.vesselId())) ship=s;
        }
        if(ship==null) {
            if(attempt<10 && level!=null && room.hasUUID("ship")) {
                var current=hull(p);
                com.pinnacle.pop.util.Scheduler.later(4,() -> {
                    if(!p.isRemoved() && current.equals(hull(p))) leave(p,pilot,attempt+1);
                });
                return;
            }
            if(pilot) { say(p,"Helm offline. Use the airlock to evacuate."); return; }
            level=p.server.overworld();
            var spawn=level.getSharedSpawnPos();
            p.teleportTo(level,spawn.getX()+.5,level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                    spawn.getX(),spawn.getZ())+1,spawn.getZ()+.5,0,0);
            say(p,"Hull unavailable. Emergency return to world spawn.");
        } else {
            if(pilot && ship.isVehicle()) { say(p,"Pilot seat occupied."); return; }
            var out=ship.getDismountLocationForPassenger(p);
            p.teleportTo(level,out.x,out.y,out.z,ship.getYRot(),0);
            if(pilot) p.startRiding(ship,true);
        }
        if(!inside(p.level())) {
            p.getPersistentData().remove(ABOARD);
            PowerData.setNoFallUntil(p,p.level().getGameTime()+900);
            p.resetFallDistance();
        }
    }

    private static boolean occupied(CompoundTag room,int i,long now) {
        return room.hasUUID("owner"+i) && room.getLong("expires"+i)>now;
    }

    // A seal mirrors the server manifest. No duplicate inventory stack is issued.
    private static void refresh(MinecraftServer server,CompoundTag room,int i) {
        var level=Galaxy.level(server,DECK);
        var pos=origin(room).offset(FalconDeck.PANELS[i]).below();
        if(level!=null && level.hasChunkAt(pos)) {
            boolean full=occupied(room,i,server.overworld().getGameTime());
            level.setBlock(pos,(full ? SmugglingRegistry.SPICE_CASE.get() : Blocks.POLISHED_BLACKSTONE).defaultBlockState(),18);
        }
    }

    static void release(ServerPlayer p,CompoundTag job) {
        if(!job.contains("locker") || !job.hasUUID("hull")) return;
        var book=get(p.server);
        var room=book.rooms.getCompound(job.getUUID("hull").toString());
        int i=job.getInt("locker");
        if(i>=0 && i<FalconDeck.PANELS.length && room.hasUUID("owner"+i)
                && room.getUUID("owner"+i).equals(p.getUUID())) {
            room.remove("owner"+i);
            room.remove("expires"+i);
            book.setDirty();
            refresh(p.server,room,i);
        }
        job.remove("locker");
    }

    static void locker(ServerPlayer p,int i) {
        var room=room(p);
        if(p.isSpectator() || !room.contains("index") || i<0 || i>=FalconDeck.PANELS.length) return;
        var at=origin(room).offset(FalconDeck.PANELS[i]);
        if(!at.closerToCenterThan(p.position(),5) || !p.level().getBlockState(at).is(Blocks.IRON_TRAPDOOR) || !p.level().getBlockState(at).getValue(TrapDoorBlock.OPEN)) return;
        Smuggling.advance(p);
        var job=Smuggling.cargo(p);
        long now=p.server.overworld().getGameTime();
        refresh(p.server,room,i);
        if(job.isEmpty()) { say(p,"No spice aboard. Take a shipment at a freight fixer."); return; }
        if(job.contains("inspect") || job.getBoolean("cleared")) { say(p,"Manifest sealed by customs."); return; }
        if(occupied(room,i,now)) {
            if(!room.getUUID("owner"+i).equals(p.getUUID())) { say(p,"Sealed for another runner."); return; }
            release(p,job);
            job.remove("hull");
            job.putInt("stash",com.pinnacle.pop.net.SpicePacket.Stash.LOOSE.ordinal());
            say(p,"Spice retrieved. Cargo is now loose.");
        } else {
            if(job.contains("locker")) { say(p,"Retrieve your existing shipment first."); return; }
            room.putUUID("owner"+i,p.getUUID());
            room.putLong("expires"+i,job.getLong("deadline"));
            job.putInt("locker",i);
            job.putUUID("hull",hull(p));
            job.putInt("stash",com.pinnacle.pop.net.SpicePacket.Stash.FALCON.ordinal());
            get(p.server).setDirty();
            refresh(p.server,room,i);
            say(p,job.getInt("units")+" spice stowed. Close the hatch and arrive aboard this Falcon.");
        }
        p.level().playSound(null,at,SoundEvents.BARREL_OPEN,SoundSource.BLOCKS,1,.7f);
    }

    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickBlock e) {
        if(!inside(e.getLevel()) || e.getLevel().isClientSide) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if(e.getHand()!=InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || p.isSpectator()
                || !e.getPos().closerToCenterThan(p.position(),6)) return;
        var pos=e.getPos();
        var room=room(p);
        if (!room.contains("index")) return;
        var relative=pos.subtract(origin(room));
        if(relative.equals(FalconDeck.EXIT) || relative.equals(FalconDeck.EXIT.above())
                || relative.equals(FalconDeck.EXIT.above().north()) || relative.equals(FalconDeck.EXIT.above().south())) {
            leave(p,false);
            return;
        }
        if(relative.equals(FalconDeck.HELM)) { leave(p,true); return; }
        if (relative.equals(FalconDeck.CHART) || relative.equals(FalconDeck.LOOKOUT)) {
            var world=location(p);
            var name=Component.translatableWithFallback(world.toLanguageKey("planet"),world.getPath().replace('_',' '));
            var at=BlockPos.of(room.getLong("pos"));
            p.displayClientMessage(Component.translatable("starship.pinnacleofpower.falcon_fix",
                    name,at.getX(),at.getY(),at.getZ()),true);
            return;
        }
        if (relative.equals(FalconDeck.DRIVE)) {
            if (!room.contains("integrity")) say(p,"Waiting for a signal from the hull.");
            else p.displayClientMessage(Component.translatable("starship.pinnacleofpower.falcon_drive",
                    room.getInt("integrity"),room.getInt("charge")),true);
            return;
        }
        for(int i=0;i<FalconDeck.PANELS.length;i++) {
            var panel=FalconDeck.PANELS[i];
            if(relative.equals(panel)) {
                var state=p.level().getBlockState(pos);
                if(!state.is(Blocks.IRON_TRAPDOOR)) return;
                refresh(p.server,room,i);
                p.level().setBlock(pos,state.cycle(TrapDoorBlock.OPEN),18);
                p.level().playSound(null,pos,state.getValue(TrapDoorBlock.OPEN) ? SoundEvents.IRON_TRAPDOOR_CLOSE
                        : SoundEvents.IRON_TRAPDOOR_OPEN,SoundSource.BLOCKS,1,1);
                return;
            }
            if(relative.equals(panel.below())) { locker(p,i); return; }
        }
    }

    @SubscribeEvent public static void block(BlockEvent.BreakEvent e) {
        if(inside(e.getPlayer().level())) e.setCanceled(true);
    }
    @SubscribeEvent public static void place(BlockEvent.EntityPlaceEvent e) {
        if(e.getLevel() instanceof Level level && inside(level)) e.setCanceled(true);
    }
    @SubscribeEvent public static void blast(net.minecraftforge.event.level.ExplosionEvent.Detonate e) {
        if(inside(e.getLevel())) e.getAffectedBlocks().clear();
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("falcondeck").executes(ctx -> {
            var p=ctx.getSource().getPlayerOrException();
            if (!(p.getVehicle() instanceof Starship ship) || !ship.isFalcon()) {
                say(p,"Sneak and right-click the Falcon hull to board on foot.");
                return 0;
            }
            if (ship.jumpTicks()!=0) {
                say(p,"Wait for the jump to finish before leaving your seat.");
                return 0;
            }
            enter(p,ship);
            return inside(p.level()) ? 1 : 0;
        }));
        e.getDispatcher().register(Commands.literal("falconexit").executes(ctx -> {
            leave(ctx.getSource().getPlayerOrException(),false);
            return 1;
        }));
    }
}
