package com.pinnacle.pop.fleet;

import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.space.ArrivalChunks;
import net.minecraft.world.level.ChunkPos;
import com.pinnacle.pop.net.Approach;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import com.pinnacle.pop.registry.ShipSounds;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.planet.TatooineTowns;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;

import java.io.IOException;
import java.util.*;

/** Raised piers at Naboo and Coruscant, a graded airfield at Mos Eisley. */
public final class Starport extends SavedData {
    final ServerLevel level;
    BlockPos origin;
    final BlockPos town;
    private final boolean desert;
    private boolean legacy;
    private int oldPierRemaining;
    private final BlockState trim;
    private int built;
    private boolean requested;
    static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    Starport(ServerLevel level, CompoundTag tag) {
        this.level = level;
        var id = level.dimension().location();
        trim=trim(id);
        desert=id.equals(TatooineTowns.WORLD);
        built = tag.getInt("Pier");
        legacy = desert && built>0 && !tag.getBoolean("Grounded");
        oldPierRemaining = desert && tag.contains("OldPier") ? Math.min(tag.getInt("OldPier"), Plans.PIER.size()) : 0;
        if (id.equals(Coruscant.CITY)) {
            origin = new BlockPos(66, 148, -240);
            town = Coruscant.PORT;
        } else if (id.equals(Naboo.WORLD)) {
            origin = new BlockPos(-37, 117, 256);
            town = Naboo.PORT;
        } else {
            int y = TatooineTowns.portFloor(level);
            origin = new BlockPos(TatooineTowns.EISLEY-37, legacy ? y+30 : TatooineTowns.stripFloor(level), TatooineTowns.STRIP_Z);
            town = TatooineTowns.APPROACH.atY(y+1);
        }
        requested = built > 0 || oldPierRemaining > 0;
    }

    public static Starport get(ServerLevel level) {
        var id = level.dimension().location();
        if (!id.equals(Naboo.WORLD) && !id.equals(Coruscant.CITY) && !id.equals(TatooineTowns.WORLD)) return null;
        return level.getDataStorage().computeIfAbsent(t -> new Starport(level,t),
                () -> new Starport(level,new CompoundTag()), "pop_starport");
    }

    @Override public CompoundTag save(CompoundTag tag) {
        tag.putInt("Pier",built);
        if (desert && !legacy) {
            tag.putBoolean("Grounded",true);
            tag.putInt("OldPier",oldPierRemaining);
        }
        return tag;
    }

    // Immutable local coordinates for the client mesh, identical to the blocks installed on touchdown.
    public static BlockState trim(net.minecraft.resources.ResourceLocation id) {
        return (id.equals(Coruscant.CITY)?Blocks.CYAN_CONCRETE:
                id.equals(Naboo.WORLD)?Blocks.WAXED_OXIDIZED_COPPER:Blocks.CUT_SANDSTONE).defaultBlockState();
    }
    public static List<Cell> model(boolean hull, net.minecraft.resources.ResourceLocation world) {
        return !hull && world.equals(TatooineTowns.WORLD) ? Desert.FIELD : model(hull);
    }
    public static List<Cell> model(boolean hull) { return hull ? Plans.HULL : Plans.PIER; }
    public static List<Cell> carrier(boolean providence) { return providence ? Plans.PROVIDENCE : Plans.HULL; }
    private static final class Desert {
        static final List<Cell> FIELD = EisleyStrip.pave(Plans.PIER);
        static final List<BlockPos> SHOULDERS = EisleyStrip.shoulders();
    }
    public record Cell(BlockPos pos, BlockState state) {}
    private static final class Plans {
        static final List<Cell> PIER = read("starport", -37,-7,-81);
        static final List<Cell> HULL = read("docked_venator", -34,1,-77);
        static final List<Cell> PROVIDENCE = read("docked_providence", -20,1,-77);
        static final Map<BlockPos,BlockState> SKIN = index(HULL), DREADNAUGHT = index(PROVIDENCE);

        static Map<BlockPos,BlockState> index(List<Cell> model) {
            var map = new HashMap<BlockPos,BlockState>();
            for (var cell : model) map.put(cell.pos,cell.state);
            return map;
        }

        static List<Cell> read(String name, int x, int y, int z) {
            try (var file = Starport.class.getResourceAsStream("/data/pinnacleofpower/structures/"+name+".nbt")) {
                var root = NbtIo.readCompressed(Objects.requireNonNull(file,name));
                var palette = new ArrayList<BlockState>();
                for (var entry : root.getList("palette",10))
                    palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),(CompoundTag)entry));
                var cells = new ArrayList<Cell>();
                for (var entry : root.getList("blocks",10)) {
                    var block = (CompoundTag)entry;
                    var state = palette.get(block.getInt("state"));
                    if (state.isAir()) continue;
                    var p = block.getList("pos",3);
                    cells.add(new Cell(new BlockPos(x+p.getInt(0),y+p.getInt(1),z+p.getInt(2)),state));
                }
                // Keep neighbours together so one batch never needs the entire footprint loaded.
                cells.sort(Comparator.comparingInt(c -> ((c.pos.getX()>>4)*32 + (c.pos.getZ()>>4))));
                return List.copyOf(cells);
            } catch (IOException e) {
                throw new IllegalStateException(name,e);
            }
        }
    }

    private boolean fits() {
        int margin=desert ? TatooineTowns.STRIP_BLEND : 0;
        return level.getWorldBorder().isWithinBounds(origin.offset(-37-margin,0,-81-margin))
                && level.getWorldBorder().isWithinBounds(origin.offset(95+margin,0,81+margin))
                && origin.getY()+37 < level.getMaxBuildHeight();
    }

    boolean request() {
        if(!fits()) return false;
        requested = true;
        return true;
    }

    private int size() {
        return desert && !legacy ? Desert.FIELD.size()+Desert.SHOULDERS.size() : Plans.PIER.size();
    }

    public boolean ready() { return requested && built >= size(); }

    // Keep a saved carrier and its boarding ramp at their original height through departure.
    void lowerIfVacant() {
        if (!legacy || FleetCommand.get(level.getServer()).occupied(this)) return;
        var deck=new AABB(origin.offset(-38,-8,-82),origin.offset(97,50,83));
        if (level.players().stream().anyMatch(p -> deck.intersects(p.getBoundingBox()))) return;
        for (int i=0;i<8;i++) level.getChunkAt(pad(i));
        if (!level.getEntitiesOfClass(Starship.class,deck).isEmpty()) return;
        oldPierRemaining=Math.min(built,Plans.PIER.size());
        built=0;
        legacy=false;
        origin=origin.atY(TatooineTowns.stripFloor(level));
        setDirty();
    }

    private void removeOldCell(Cell cell) {
        var pos=origin.atY(town.getY()+29).offset(cell.pos);
        var expected=cell.state.is(Blocks.WAXED_OXIDIZED_COPPER) ? trim : cell.state;
        if (!level.getBlockState(pos).equals(expected)) return;
        level.setBlock(pos,Blocks.AIR.defaultBlockState(),FLAGS);
        if (cell.pos.getY()==-7 && support(cell.pos)) {
            for (var p=pos.below();p.getY()>level.getMinBuildHeight()
                    && level.getBlockState(p).is(Blocks.POLISHED_DEEPSLATE);p=p.below())
                level.setBlock(p,Blocks.AIR.defaultBlockState(),FLAGS);
        }
    }

    // Ask for the next two batches in advance. Only write the consecutive, ready prefix,
    // keeping the persisted construction cursor valid even when chunks complete out of order.
    private int readyBatch() {
        int limit=Math.min(size()-built,1600);
        int count=Math.min(limit,800);
        boolean field=desert && !legacy;
        var cells=field ? Desert.FIELD : Plans.PIER;
        var checked=new HashSet<ChunkPos>();
        for(int i=0;i<limit;i++) {
            int index=built+i;
            var local=index<cells.size() ? cells.get(index).pos : Desert.SHOULDERS.get(index-cells.size());
            var pos=new ChunkPos(origin.offset(local));
            if(checked.add(pos) && !ArrivalChunks.available(level,pos)) count=Math.min(count,i);
        }
        return count;
    }

    void build() {
        if (!requested || ready()) return;
        long until = System.nanoTime()+5_000_000;
        int budget=oldPierRemaining>0 ? Math.min(800,oldPierRemaining) : readyBatch();
        if (budget<=0) return;
        do {
            if (oldPierRemaining>0) {
                removeOldCell(Plans.PIER.get(--oldPierRemaining));
                continue;
            }
            if (desert && !legacy) {
                int index=built++;
                if (index>=Desert.FIELD.size()) {
                    EisleyStrip.grade(level,origin,Desert.SHOULDERS.get(index-Desert.FIELD.size()),null);
                } else {
                    Cell cell=Desert.FIELD.get(index);
                    if (cell.pos.getY()==0) EisleyStrip.grade(level,origin,cell.pos,cell.state);
                    else if (level.isEmptyBlock(origin.offset(cell.pos))) level.setBlock(origin.offset(cell.pos),cell.state,FLAGS);
                }
                continue;
            }
            var cell = Plans.PIER.get(built++);
            var pos = origin.offset(cell.pos);
            if (!level.isEmptyBlock(pos)) continue;
            var state = cell.state.is(Blocks.WAXED_OXIDIZED_COPPER) ? trim : cell.state;
            level.setBlock(pos,state,FLAGS);
            // The five-wide foot narrows into a three-wide column. Stop at any roof or water.
            if (cell.pos.getY()==-7 && support(cell.pos)) {
                for (var p=pos.below(); p.getY()>level.getMinBuildHeight() && level.isEmptyBlock(p); p=p.below())
                    level.setBlock(p,Blocks.POLISHED_DEEPSLATE.defaultBlockState(),FLAGS);
            }
        } while (--budget>0 && !ready() && System.nanoTime() < until);
        setDirty();
    }

    private static boolean support(BlockPos pos) {
        int x=pos.getX(), z=Math.abs(pos.getZ());
        if (x<40) return (Math.abs(Math.abs(x)-26)<=1 || Math.abs(x)<=1)
                && (Math.abs(z-21)<=1 || Math.abs(z-63)<=1);
        return (Math.abs(x-53)<=1 || Math.abs(x-81)<=1) && (Math.abs(z-14)<=1 || Math.abs(z-42)<=1);
    }

    BlockPos gate() { return origin.offset(37,1,0); }
    public BlockPos origin() { return origin; }
    public BlockPos pad(int i) { return origin.offset(i<4?53:81,1,(i%4)*28-42); }

    public int number(BlockPos target) {
        for (int i=0;i<8;i++) if (target.equals(pad(i))) return i+1;
        return 0;
    }

    private static final int[] ORDER={1,2,0,3,5,6,4,7};

    /** Forecast a berth without requesting construction, loading a chunk or reserving anything. */
    public BlockPos preview(Starship ship) {
        if(!fits()) return null;
        for(int i:ORDER) {
            var at=pad(i);
            for(int x=(at.getX()-12)>>4;x<=(at.getX()+12)>>4;x++)
                for(int z=(at.getZ()-12)>>4;z<=(at.getZ()+12)>>4;z++)
                    if(level.getChunkSource().getChunkNow(x,z)==null) return at;
            if(clear(ship,at)) return at;
        }
        return null;
    }

    public BlockPos assign(Starship ship) {
        if (!request()) return null;
        for (int i : ORDER) {
            var at = pad(i);
            // Restore saved vehicles before checking a previously unattended pad.
            for (int x : new int[]{-12,0,12}) for (int z : new int[]{-12,0,12})
                level.getChunkAt(at.offset(x,0,z));
            if (clear(ship,at)) return at;
        }
        return null;
    }

    public boolean clear(Starship ship, BlockPos at) {
        var column = new AABB(at).inflate(10.4,0,10.4).expandTowards(0,49,0);
        if (!level.getEntitiesOfClass(Starship.class,column,s -> s!=ship).isEmpty()) return false;
        for (var player:level.players())
            if (player.getVehicle() instanceof Starship other && other!=ship && other.inbound(at)) return false;
        if (!level.getEntitiesOfClass(ServerPlayer.class,column,p -> !p.isSpectator() && p.getVehicle()!=ship).isEmpty()) return false;
        return (!ready() || level.getBlockState(at.below()).isSolidRender(level,at.below()))
                && !level.getBlockCollisions(null,column.deflate(.02)).iterator().hasNext();
    }

    boolean transfer(ServerPlayer p) {
        if (p.isPassenger() || !p.isAlive() || p.isSpectator()) return false;
        boolean leaving = p.blockPosition().closerThan(gate(),85);
        if (!leaving && !p.blockPosition().closerThan(town,24)) {
            p.sendSystemMessage(Component.literal("Transit stops at "+town.toShortString()+" and "+gate().toShortString()));
            return false;
        }
        if (!request() || !ready()) {
            p.sendSystemMessage(Component.literal("Waiting for the pier. Retry /spaceport shortly."));
            return false;
        }
        return walk(p,leaving ? town : gate());
    }

    boolean walk(ServerPlayer p, BlockPos at) {
        for (int i=0;i<=4;i++) {
            var dest=at.south(i);
            level.getChunkAt(dest);
            if (!level.getWorldBorder().isWithinBounds(dest) || !level.getBlockState(dest.below()).isSolidRender(level,dest.below())
                    || !level.noCollision(new AABB(dest).expandTowards(0,1,0))) continue;
            p.teleportTo(level,dest.getX()+.5,dest.getY(),dest.getZ()+.5,at.equals(town)?180:90,0);
            p.resetFallDistance();
            if (p.level()!=level) return false;
            p.sendSystemMessage(Component.literal(at.equals(town) ? "Use /spaceport here to return to the bays."
                    : "Gold gate  /venator board     •     Local transit  /spaceport"));
            return true;
        }
        p.sendSystemMessage(Component.literal("Transit stop obstructed at "+at.toShortString()));
        return false;
    }

    /** The cursor is also the ownership record. Never erase a cell beyond the last successful write. */
    boolean runwayOccupied() {
        var apron=new AABB(origin.offset(-34,1,-77),origin.offset(35,38,78));
        return level.players().stream().anyMatch(p->!p.isSpectator() && p.getBoundingBox().intersects(apron));
    }

    static final class Docking {
        private boolean providence;
        private int count = -1;
        private boolean departing;
        private int flight;
        int phase() {
            if (!reserved()) return Approach.END;
            if (landed()) return Approach.LANDED;
            if (departing) return count>0 ? Approach.RELEASE : Approach.CLIMB;
            return flight>0 ? Approach.DESCENT : Approach.MOORING;
        }

        Approach view(Starport port,BlockPos berth) {
            return new Approach(port.level.dimension().location(),port.origin,berth,flight,phase(),port.level.getDayTime(),providence);
        }
        boolean reserved() { return count >= 0; }
        boolean landed() { return reserved() && !departing && count == carrier(providence).size(); }
        boolean moving() { return reserved() && !landed(); }
        void start() { start(false); }
        void start(boolean providence) { this.providence=providence; count=0; departing=false; flight=Approach.FLIGHT; }
        void depart() { departing=true; }

        void save(CompoundTag tag) {
            if (!reserved()) return;
            tag.putBoolean("StripProvidence",providence);
            tag.putInt("FlightTicks",flight);
            tag.putInt("StripBlocks",count);
            tag.putBoolean("Departing",departing);
        }

        void load(CompoundTag tag) {
            if (!tag.contains("StripBlocks")) return;
            providence=tag.getBoolean("StripProvidence");
            count=Math.min(tag.getInt("StripBlocks"),carrier(providence).size());
            flight=count==0 ? net.minecraft.util.Mth.clamp(tag.getInt("FlightTicks"),0,Approach.FLIGHT) : 0;
            departing=tag.getBoolean("Departing");
        }

        String advance(Starport port) {
            if (!moving() || !port.ready()) return null;
            var level = port.level;
            if (count==0 && departing) {
                if (++flight>=Approach.FLIGHT) {
                    count=-1;
                    return "Back in orbit. Helm and shuttle launch available.";
                }
                effects(port);
                return null;
            }
            if (port.runwayOccupied()) {
                if (departing) return null;
                depart();
                return "Runway occupied by a player. Landing aborted.";
            }
            if (flight>0) {
                --flight;
                effects(port);
                return null;
            }
            long until = System.nanoTime()+5_000_000;
            int budget = 1200;
            do {
                if (departing) {
                    if (count==0) return null;
                    var cell = carrier(providence).get(count-1);
                    var pos = port.origin.offset(cell.pos);
                    if (level.getBlockState(pos).equals(cell.state))
                        level.setBlock(pos,Blocks.AIR.defaultBlockState(),FLAGS);
                    count--;
                } else {
                    var cell = carrier(providence).get(count);
                    var pos = port.origin.offset(cell.pos);
                    if (!level.isEmptyBlock(pos) || !level.getEntitiesOfClass(Starship.class,new AABB(pos)).isEmpty()
                            || !level.setBlock(pos,cell.state,FLAGS)) {
                        depart();
                        return "Strip obstructed at "+pos.toShortString()+". Returning to orbit.";
                    }
                    if (++count==carrier(providence).size()) return "Ramp open. Walk through the illuminated hatch left of engineering to disembark.";
                }
            } while (--budget>0 && System.nanoTime()<until);
            return null;
        }
        private void effects(Starport port) {
            if (flight>70) return;
            var level=port.level;
            var centre=port.origin;
            if (flight==0 || flight==1 && departing)
                level.playSound(null,centre,departing?ShipSounds.FALCON_TAKEOFF.get():ShipSounds.FALCON_LANDING.get(),
                        SoundSource.BLOCKS,6,.58f);
            if (flight%3!=0) return;
            for (int side:new int[]{-1,1}) for (int z:new int[]{-35,0,35}) {
                var foot=centre.offset(side*(19+flight%8),2,z);
                level.sendParticles(ParticleTypes.CLOUD,foot.getX(),foot.getY(),foot.getZ(),8,4,.4,5,.13);
            }
        }
    }

    boolean hull(BlockPos pos) {
        var local=pos.subtract(origin);
        var dock=FleetCommand.get(level.getServer()).dockedAt(this);
        if(dock==null) return false;
        var expected=(dock.providence ? Plans.DREADNAUGHT : Plans.SKIN).get(local);
        return expected!=null && level.getBlockState(pos).equals(expected);
    }
}
