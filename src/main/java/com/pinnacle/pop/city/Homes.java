package com.pinnacle.pop.city;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.pinnacle.pop.Config;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.HomePlan.Tier;
import com.pinnacle.pop.city.HomePlan.Unit;
import com.pinnacle.pop.net.HomePacket;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingDestroyBlockEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.PistonEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

/** Deeds for the Coruscant apartments: who owns which home, how one is bought and what nobody else may touch. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class Homes extends SavedData {
    private static final double REACH = 8;

    record Deed(UUID owner, String name, UUID guest) {}

    /** Why a purchase went through or not. Only {@link #SOLD} moves any credits. */
    public enum Deal { SOLD, UNKNOWN, AWAY, UNFINISHED, YOURS, TAKEN, LIMIT, REPRICED, POOR, BLOCKED, PARCEL }

    private final Map<Integer, Deed> deeds = new TreeMap<>();
    /** Towers whose rooms are complete, by signed lot Z. Homes elsewhere are neither sold nor protected. */
    private final TreeSet<Integer> standing = new TreeSet<>();

    static Homes load(CompoundTag tag) {
        var data = new Homes();
        for (Tag entry : tag.getList("Deeds",Tag.TAG_COMPOUND)) {
            var deed = (CompoundTag) entry;
            if (deed.hasUUID("Owner")) data.deeds.put(deed.getInt("Unit"),new Deed(
                    deed.getUUID("Owner"),deed.getString("Name"),deed.hasUUID("Guest") ? deed.getUUID("Guest") : null));
        }
        for (int lot : tag.getIntArray("Standing")) data.standing.add(lot);
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        var list = new ListTag();
        deeds.forEach((unit,deed) -> {
            var entry = new CompoundTag();
            entry.putInt("Unit",unit);
            entry.putUUID("Owner",deed.owner);
            entry.putString("Name",deed.name);
            if (deed.guest != null) entry.putUUID("Guest",deed.guest);
            list.add(entry);
        });
        tag.put("Deeds",list);
        tag.putIntArray("Standing",standing.stream().mapToInt(i -> i).toArray());
        return tag;
    }

    static Homes get(ServerLevel city) {
        return city.getDataStorage().computeIfAbsent(Homes::load,Homes::new,"pinnacle_homes");
    }

    private static ServerLevel city(MinecraftServer server) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION,Coruscant.CITY));
    }

    private static boolean inCity(Level level) { return level.dimension().location().equals(Coruscant.CITY); }

    public static int price(Tier tier) { return (tier == Tier.CHEAP ? Config.HOME_CHEAP : Config.HOME_LUXURY).get(); }

    boolean stands(int lot) { return standing.contains(lot); }
    void stand(int lot) { if (standing.add(lot)) setDirty(); }

    // ---- Buying ----

    /** Every rule except the player's position. The deal is decided before any balance or deed changes. */
    Deal judge(UUID buyer, Unit unit, int offered, int price, int balance) {
        if (!stands(unit.lot())) return Deal.UNFINISHED;
        var deed = deeds.get(unit.id());
        if (deed != null) return deed.owner.equals(buyer) ? Deal.YOURS : Deal.TAKEN;
        for (Unit other : HomePlan.UNITS) {
            var held = deeds.get(other.id());
            if (other.tier() == unit.tier() && held != null && held.owner.equals(buyer)) return Deal.LIMIT;
        }
        return offered != price ? Deal.REPRICED : balance < price ? Deal.POOR : Deal.SOLD;
    }

    void grant(Unit unit, UUID owner, String name) {
        deeds.put(unit.id(),new Deed(owner,name,null));
        setDirty();
    }

    public static Deal buy(ServerPlayer p, int id, int offered) {
        if (id < 0 || id >= HomePlan.UNITS.size() || p instanceof FakePlayer) return Deal.UNKNOWN;
        if (!atTerminal(p)) return Deal.AWAY;
        Unit unit = HomePlan.UNITS.get(id);
        int list = price(unit.tier());
        int discount = HomePacket.discount(list,WorksDispatch.fund(p));
        int price = list-discount;
        var level = p.serverLevel();
        var data = get(level);
        var deal = data.judge(p.getUUID(),unit,offered,price,Credits.get(p));
        if (deal != Deal.SOLD) return deal;
        if (!Credits.spend(p,price)) return Deal.POOR;
        WorksDispatch.spend(p,discount);
        data.grant(unit,p.getUUID(),p.getGameProfile().getName());
        // Logging out saves the new balance straight away, so the deed must not wait for the next autosave.
        level.getDataStorage().save();
        p.server.getPlayerList().saveAll();
        level.playSound(null,p.blockPosition(),SoundEvents.PLAYER_LEVELUP,SoundSource.PLAYERS,.6f,1.3f);
        p.sendSystemMessage(Component.translatable("homes.pinnacleofpower.bought",name(unit),Credits.amount(price)).withStyle(ChatFormatting.AQUA));
        return deal;
    }

    /** A terminal car stops in the public hallway. Re-check ownership and the landing on every request. */
    public static Deal visit(ServerPlayer p, int id) {
        if (id < 0 || id >= HomePlan.UNITS.size() || p instanceof FakePlayer) return Deal.UNKNOWN;
        if (!atTerminal(p) || p.isPassenger() || p.isSleeping() || com.pinnacle.pop.law.Police.detained(p)) return Deal.AWAY;
        if (WorksDispatch.destination(p) != 0) return Deal.PARCEL;
        var level = p.serverLevel();
        var data = get(level);
        var unit = HomePlan.UNITS.get(id);
        if (!data.stands(unit.lot())) return Deal.UNFINISHED;
        if (!data.admits(p,unit)) return Deal.TAKEN;
        BlockPos hall = new BlockPos(unit.doorX(),unit.doorY(),unit.doorZ()-unit.sv());
        var dest = net.minecraft.world.phys.Vec3.atBottomCenterOf(hall);
        var box = p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(dest);
        if (!level.getWorldBorder().isWithinBounds(hall)
                || !level.getBlockState(hall.below()).isFaceSturdy(level,hall.below(),net.minecraft.core.Direction.UP)
                || !level.noCollision(p,box) || level.containsAnyLiquid(box)) return Deal.BLOCKED;
        p.teleportTo(level,dest.x,dest.y,dest.z,unit.sv()>0 ? 0 : 180,0);
        p.resetFallDistance();
        level.playSound(null,hall,SoundEvents.BEACON_ACTIVATE,SoundSource.BLOCKS,.5f,1.6f);
        p.displayClientMessage(Component.translatable("homes.pinnacleofpower.arrived",name(unit)),true);
        return null;
    }

    private static boolean atTerminal(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator() || !inCity(p.level())) return false;
        for (int[] at : HomePlan.terminals()) {
            var pos = new BlockPos(at[0],at[1],at[2]);
            if (p.getEyePosition().distanceToSqr(pos.getCenter()) <= REACH*REACH
                    && p.level().getBlockState(pos).getBlock() instanceof Furnishings.Terminal) return true;
        }
        return false;
    }

    /** The home whose door is closest to a terminal. */
    static int nearest(BlockPos from) {
        int best = 0;
        double near = Double.MAX_VALUE;
        for (Unit unit : HomePlan.UNITS) {
            double d = from.distToCenterSqr(unit.doorX(),unit.doorY(),unit.doorZ());
            if (d < near) { near = d; best = unit.id(); }
        }
        return best;
    }

    public static Component name(Unit unit) {
        return Component.translatable("homes.pinnacleofpower."+(unit.tier() == Tier.CHEAP ? "cheap" : "luxury"),unit.number());
    }

    /** Opens the listings. Away from a terminal they can be read but not bought from. */
    public static void open(ServerPlayer p, int selected) { show(p,selected,null); }

    public static void show(ServerPlayer p, int selected, Deal deal) {
        var level = city(p.server);
        if (level == null) return;
        var data = get(level);
        var rows = new ArrayList<HomePacket.Row>();
        for (Unit unit : HomePlan.UNITS) {
            var deed = data.deeds.get(unit.id());
            boolean mine = deed != null && deed.owner.equals(p.getUUID());
            if (mine && !deed.name.equals(p.getGameProfile().getName())) {
                deed = new Deed(deed.owner,p.getGameProfile().getName(),deed.guest);
                data.deeds.put(unit.id(),deed);
                data.setDirty();
            }
            rows.add(new HomePacket.Row(deed == null ? "" : deed.name,mine,data.stands(unit.lot()),
                    deed != null && p.getUUID().equals(deed.guest)));
        }
        HomePacket.send(p,new HomePacket(selected,deal == null ? -1 : deal.ordinal(),Credits.get(p),
                price(Tier.CHEAP),price(Tier.LUXURY),WorksDispatch.fund(p),atTerminal(p),rows));
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("apartments")
                .executes(ctx -> { open(ctx.getSource().getPlayerOrException(),-1); return 1; })
                .then(Commands.literal("invite").then(Commands.argument("guest",EntityArgument.player())
                        .executes(ctx -> guestKey(ctx.getSource().getPlayerOrException(),EntityArgument.getPlayer(ctx,"guest")))))
                .then(Commands.literal("lock").executes(ctx -> guestKey(ctx.getSource().getPlayerOrException(),null)))
                .then(Commands.literal("cancel").executes(ctx -> WorksDispatch.cancel(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("release").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("listing",IntegerArgumentType.integer(1,HomePlan.UNITS.size())).executes(ctx -> {
                            var unit = HomePlan.UNITS.get(IntegerArgumentType.getInteger(ctx,"listing")-1);
                            var level = city(ctx.getSource().getServer());
                            var old = level == null ? null : get(level).deeds.remove(unit.id());
                            if (old == null) {
                                ctx.getSource().sendFailure(Component.translatable("homes.pinnacleofpower.vacant",name(unit)));
                                return 0;
                            }
                            get(level).setDirty();
                            ctx.getSource().sendSuccess(() -> Component.translatable("homes.pinnacleofpower.released",name(unit),old.name),true);
                            return 1;
                        }))));
    }

    // A spare key only opens the entrance. Storage and building permissions always follow the deed.
    static int guestKey(ServerPlayer owner, ServerPlayer guest) {
        Unit unit = HomePlan.roomAt(owner.getBlockX(),owner.getBlockY(),owner.getBlockZ());
        if (!inCity(owner.level()) || !get(owner.serverLevel()).owns(owner,unit) || !owner.isAlive()
                || owner.isSpectator() || owner instanceof FakePlayer) {
            owner.sendSystemMessage(Component.translatable("homes.pinnacleofpower.inside"));
            return 0;
        }
        if (guest == owner) {
            owner.sendSystemMessage(Component.translatable("homes.pinnacleofpower.yours"));
            return 0;
        }
        var data = get(owner.serverLevel());
        data.deeds.put(unit.id(),new Deed(owner.getUUID(),owner.getGameProfile().getName(),guest == null ? null : guest.getUUID()));
        data.setDirty();
        if (guest != null) {
            guest.sendSystemMessage(Component.translatable("homes.pinnacleofpower.key",owner.getName(),name(unit)));
            owner.sendSystemMessage(Component.translatable("homes.pinnacleofpower.given",guest.getName(),name(unit)));
        } else owner.sendSystemMessage(Component.translatable("homes.pinnacleofpower.locked",name(unit)));
        return 1;
    }

    boolean admits(Player p, Unit unit) {
        var deed = deeds.get(unit.id());
        return deed == null || deed.owner.equals(p.getUUID()) || p.getUUID().equals(deed.guest);
    }

    // ---- Living there ----

    /** Finished apartment buildings, including the rooms inside them. */
    public static boolean shielded(ServerLevel level, BlockPos pos) {
        if (!inCity(level)) return false;
        int lot = HomePlan.lot(pos.getX(),pos.getZ());
        return lot != 0 && HomePlan.covers(lot,pos.getX()-HomePlan.X,pos.getZ()-lot,pos.getY()) && get(level).stands(lot);
    }

    private static boolean manages(Player p) { return p.isCreative() && p.hasPermissions(2); }

    private boolean owns(Player p, Unit unit) {
        var deed = unit == null ? null : deeds.get(unit.id());
        return deed != null && deed.owner.equals(p.getUUID());
    }

    static boolean denies(ServerLevel level, BlockPos pos, Entity who) {
        if (!shielded(level,pos)) return false;
        return !(who instanceof Player p) || !manages(p) && !get(level).owns(p,HomePlan.roomAt(pos.getX(),pos.getY(),pos.getZ()));
    }

    private static void refuse(Entity who, ServerLevel level, BlockPos pos) {
        if (!(who instanceof ServerPlayer p)) return;
        var unit = HomePlan.roomAt(pos.getX(),pos.getY(),pos.getZ());
        if (unit == null) unit = HomePlan.doorAt(pos.getX(),pos.getY(),pos.getZ());
        var deed = unit == null ? null : get(level).deeds.get(unit.id());
        p.displayClientMessage(unit == null ? Component.translatable("homes.pinnacleofpower.building")
                : deed == null ? Component.translatable("homes.pinnacleofpower.viewing",name(unit))
                : Component.translatable("homes.pinnacleofpower.private",name(unit),deed.name),true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH) public static void use(PlayerInteractEvent.RightClickBlock e) {
        if (!inCity(e.getLevel())) return;
        var pos = e.getPos();
        var door = HomePlan.doorAt(pos.getX(),pos.getY(),pos.getZ());
        if (door != null && e.getLevel().getBlockState(pos).is(Blocks.IRON_DOOR)) {
            // Cancelled on both sides: the held item must not be used on the door.
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (e.getHand() == InteractionHand.MAIN_HAND && e.getEntity() instanceof ServerPlayer p && !p.isSpectator()) knock(p,door);
            return;
        }
        if (e.getLevel() instanceof ServerLevel level && HomePlan.roomAt(pos.getX(),pos.getY(),pos.getZ()) != null
                && denies(level,pos,e.getEntity())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
            refuse(e.getEntity(),level,pos);
        }
    }

    /** Homes for sale are open to view. A sold one admits its owner, and anyone inside can always leave. */
    private static void knock(ServerPlayer p, Unit unit) {
        var level = p.serverLevel();
        var at = new BlockPos(unit.doorX(),unit.doorY(),unit.doorZ());
        var data = get(level);
        if (!data.admits(p,unit) && !manages(p)
                && HomePlan.roomAt(p.getBlockX(),p.getBlockY(),p.getBlockZ()) != unit) {
            refuse(p,level,at);
            level.playSound(null,at,SoundEvents.DISPENSER_FAIL,SoundSource.BLOCKS,.6f,.7f);
            return;
        }
        var state = level.getBlockState(at);
        if (!(state.getBlock() instanceof DoorBlock block)) return;
        boolean opening = !state.getValue(DoorBlock.OPEN);
        block.setOpen(p,level,state,at,opening);
        if (opening) Scheduler.later(70,() -> {
            if (!level.isLoaded(at)) return;
            var now = level.getBlockState(at);
            if (now.getBlock() instanceof DoorBlock shut && now.getValue(DoorBlock.OPEN)) shut.setOpen(null,level,now,at,false);
        });
    }

    private static ServerLevel server(LevelAccessor level) { return level instanceof ServerLevel s && inCity(s) ? s : null; }

    @SubscribeEvent public static void onBreak(BlockEvent.BreakEvent e) {
        var level = server(e.getLevel());
        if (level == null || !denies(level,e.getPos(),e.getPlayer())) return;
        e.setCanceled(true);
        refuse(e.getPlayer(),level,e.getPos());
    }

    @SubscribeEvent public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        var level = server(e.getLevel());
        if (level == null) return;
        boolean denied = denies(level,e.getPos(),e.getEntity());
        if (e instanceof BlockEvent.EntityMultiPlaceEvent many)
            for (var spot : many.getReplacedBlockSnapshots()) denied |= denies(level,spot.getPos(),e.getEntity());
        if (!denied) return;
        e.setCanceled(true);
        refuse(e.getEntity(),level,e.getPos());
    }

    @SubscribeEvent public static void onTool(BlockEvent.BlockToolModificationEvent e) {
        var level = server(e.getLevel());
        if (level != null && denies(level,e.getPos(),e.getPlayer())) e.setCanceled(true);
    }

    @SubscribeEvent public static void onBucket(FillBucketEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getTarget() instanceof BlockHitResult hit)
                || hit.getType() == HitResult.Type.MISS) return;
        if (!denies(level,hit.getBlockPos(),e.getEntity()) && !denies(level,hit.getBlockPos().relative(hit.getDirection()),e.getEntity())) return;
        // Owners may still pour onto their own shared walls and floor.
        var spill = hit.getBlockPos().relative(hit.getDirection());
        if (get(level).owns(e.getEntity(),HomePlan.roomAt(spill.getX(),spill.getY(),spill.getZ()))) return;
        e.setCanceled(true);
        refuse(e.getEntity(),level,hit.getBlockPos());
    }

    @SubscribeEvent public static void onExplosion(ExplosionEvent.Detonate e) {
        if (e.getLevel() instanceof ServerLevel level && inCity(level)) e.getAffectedBlocks().removeIf(pos -> shielded(level,pos));
    }

    @SubscribeEvent public static void onMobBreak(LivingDestroyBlockEvent e) {
        if (e.getEntity().level() instanceof ServerLevel level && shielded(level,e.getPos())) e.setCanceled(true);
    }

    /** Pistons may move things around inside one home but never reach through its walls. */
    @SubscribeEvent public static void onPiston(PistonEvent.Pre e) {
        var level = server(e.getLevel());
        if (level == null) return;
        BlockPos from = e.getPos(), reach = from.relative(e.getDirection(),13);
        if (HomePlan.lot(from.getX(),from.getZ()) == 0 && HomePlan.lot(reach.getX(),reach.getZ()) == 0) return;
        var moved = e.getStructureHelper();
        if (moved == null || !moved.resolve()) return;
        var home = HomePlan.roomAt(from.getX(),from.getY(),from.getZ());
        var touched = new ArrayList<BlockPos>(moved.getToPush());
        for (BlockPos pos : moved.getToPush()) touched.add(pos.relative(moved.getPushDirection()));
        touched.addAll(moved.getToDestroy());
        touched.add(e.getFaceOffsetPos());
        for (BlockPos pos : touched)
            if (shielded(level,pos) && (home == null || HomePlan.roomAt(pos.getX(),pos.getY(),pos.getZ()) != home)) {
                e.setCanceled(true);
                return;
            }
    }

    @SubscribeEvent public static void onSpawn(MobSpawnEvent.PositionCheck e) {
        if (e.getSpawnType() == MobSpawnType.NATURAL && shielded(e.getLevel().getLevel(),
                BlockPos.containing(e.getX(),e.getY(),e.getZ()))) e.setResult(Event.Result.DENY);
    }
}
