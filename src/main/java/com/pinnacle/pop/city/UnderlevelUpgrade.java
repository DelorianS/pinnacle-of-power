package com.pinnacle.pop.city;

import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Arrays;

/** Stagger the independent street and civic upgrades, checking for edits before each pass. */
@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class UnderlevelUpgrade extends SavedData {
    private static final int BOTTOM = -58, TOP = -7;
    private static final LongLinkedOpenHashSet QUEUE = new LongLinkedOpenHashSet();
    private final LongOpenHashSet visited = new LongOpenHashSet();
    private final LongOpenHashSet civic = new LongOpenHashSet();

    private final LongOpenHashSet stations = new LongOpenHashSet();

    private final LongOpenHashSet originalBazaars = new LongOpenHashSet();
    private final LongOpenHashSet bazaars = new LongOpenHashSet();
    private final LongOpenHashSet temple = new LongOpenHashSet();

    private static boolean temple(long pos) {
        return ChunkPos.getX(pos)>=7 && ChunkPos.getX(pos)<=16 && ChunkPos.getZ(pos)>=-5 && ChunkPos.getZ(pos)<=4;
    }

    private static boolean rail(long pos) {
        return ChunkPos.getX(pos)>=-1 && ChunkPos.getX(pos)<=12 && ChunkPos.getZ(pos)>=0 && ChunkPos.getZ(pos)<=1;
    }

    private static boolean precinct(long pos) {
        int x=ChunkPos.getX(pos), z=ChunkPos.getZ(pos);
        return x>=-4 && x<=16 && z>=-5 && z<=4;
    }

    private static UnderlevelUpgrade load(CompoundTag tag) {
        var data = new UnderlevelUpgrade();
        for (long pos : tag.getLongArray("Visited")) data.visited.add(pos);
        for (long pos : tag.getLongArray("Temple")) data.temple.add(pos);
        for (long pos : tag.getLongArray("Civic")) data.civic.add(pos);
        for (long pos : tag.getLongArray("Stations")) data.stations.add(pos);
        for (long pos : tag.getLongArray("Bazaars")) data.originalBazaars.add(pos);
        for (long pos : tag.getLongArray("NeonBazaars")) data.bazaars.add(pos);
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        tag.putLongArray("Visited",visited.toLongArray());
        tag.putLongArray("Temple",temple.toLongArray());
        tag.putLongArray("Civic",civic.toLongArray());
        tag.putLongArray("Stations",stations.toLongArray());
        tag.putLongArray("Bazaars",originalBazaars.toLongArray());
        tag.putLongArray("NeonBazaars",bazaars.toLongArray());
        return tag;
    }

    /** True once a chunk was generated with its street furniture or has had its upgrade pass. */
    static boolean settled(ServerLevel level, long pos) {
        return data(level).visited.contains(pos);
    }

    private static UnderlevelUpgrade data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(UnderlevelUpgrade::load,UnderlevelUpgrade::new,"pinnacle_underlevels");
    }

    @SubscribeEvent public static void onLoad(ChunkEvent.Load e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !level.dimension().location().equals(Coruscant.CITY)
                || !(e.getChunk() instanceof LevelChunk chunk)
                || !(level.getChunkSource().getGenerator() instanceof CapitalGenerator)) return;
        long pos = chunk.getPos().toLong();
        boolean fresh = e.isNewChunk();
        level.getServer().execute(() -> {
            var data = data(level);
            if (!fresh) {
                if (!data.visited.contains(pos) || !data.bazaars.contains(pos) || precinct(pos) && !data.civic.contains(pos)
                        || temple(pos) && !data.temple.contains(pos)
                        || rail(pos) && !data.stations.contains(pos)) QUEUE.add(pos);
            } else {
                if (data.bazaars.add(pos)) data.setDirty();
                if (data.visited.add(pos)) data.setDirty();
                if (temple(pos) && data.temple.add(pos)) data.setDirty();
                if (precinct(pos) && data.civic.add(pos)) data.setDirty();
                if (rail(pos) && data.stations.add(pos)) data.setDirty();
            }
        });
    }

    /** One chunk per tick keeps a large view distance from arriving as a single long pause. */
    @SubscribeEvent public static void onTick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || QUEUE.isEmpty() || !(e.level instanceof ServerLevel level)
                || !level.dimension().location().equals(Coruscant.CITY)) return;
        while (!QUEUE.isEmpty()) {
            long pos = QUEUE.removeFirstLong();
            // An unloaded chunk joins the queue again on its next visit.
            LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(pos),ChunkPos.getZ(pos));
            if (chunk == null) continue;
            var data = data(level);
            if (data.visited.add(pos)) {
                data.setDirty();
                retrofit(level,chunk,false);
            }
            if (rail(pos) && !data.stations.contains(pos)) {
                if (level.players().stream().anyMatch(p -> p.getY() < -48 && p.chunkPosition().equals(chunk.getPos()))) {
                    QUEUE.add(pos);
                    return;
                }
                retrofitRail(level,chunk);
                data.stations.add(pos);
                data.setDirty();
            }
            if (!data.bazaars.contains(pos)) {
                if (level.players().stream().anyMatch(p -> p.getBoundingBox().intersects(
                        chunk.getPos().getMinBlockX(),BOTTOM,chunk.getPos().getMinBlockZ(),
                        chunk.getPos().getMaxBlockX()+1,BOTTOM+Underworld.HEIGHT,chunk.getPos().getMaxBlockZ()+1))) {
                    QUEUE.add(pos);
                    return;
                }
                retrofitBazaar(level,chunk,data.originalBazaars.remove(pos));
                data.bazaars.add(pos);
                data.setDirty();
            }
            boolean renewTemple = temple(pos) && !data.temple.contains(pos);
            if (renewTemple || (precinct(pos) && !data.civic.contains(pos))) {
                // Defer construction around a player returning to a save inside a building.
                if (level.players().stream().anyMatch(p -> p.getBoundingBox().intersects(
                        chunk.getPos().getMinBlockX(),82,chunk.getPos().getMinBlockZ(),
                        chunk.getPos().getMaxBlockX()+1,310,chunk.getPos().getMaxBlockZ()+1))) {
                    QUEUE.add(pos);
                    return;
                }
                boolean expanded = data.civic.contains(pos);
                if (renewTemple) data.temple.add(pos);
                data.civic.add(pos);
                data.setDirty();
                retrofit(level,chunk,true,expanded);
            }
            return;
        }
    }

    @SubscribeEvent public static void onStopped(ServerStoppedEvent e) { QUEUE.clear(); }

    // Validate the previous furnished street, including the walls that become interiors.
    static void retrofitRail(ServerLevel level, LevelChunk chunk) {
        var old = new CityColumn(false,false);
        var fresh = new CityColumn();
        var cursor = new BlockPos.MutableBlockPos();
        var pos = chunk.getPos();
        for (int pass=0; pass<2; pass++)
            for (int x=pos.getMinBlockX(); x<=pos.getMaxBlockX(); x++)
                for (int z=pos.getMinBlockZ(); z<=pos.getMaxBlockZ(); z++) {
                    if (!NightLine.contains(x,z)) continue;
                    var column = pass==0 ? old.build(x,z) : fresh.beforeBazaar(x,z);
                    for (int y=-58; y<=-51; y++) {
                        var state=column[y-CityColumn.MIN];
                        cursor.set(x,y,z);
                        if (chunk.getBlockState(cursor)==state) continue;
                        if (pass==0) return;
                        level.setBlock(cursor,state,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
    }

    /** Check every affected column before writing any of them. Reuse the old cross section
     * for the new layout so upgrades never have to generate the skyline twice. */
    static void retrofitBazaar(ServerLevel level, LevelChunk chunk, boolean previousBazaar) {
        var city = new CityColumn();
        var cursor = new BlockPos.MutableBlockPos();
        var pos = chunk.getPos();
        var plan = new BlockState[256][];
        int base = BOTTOM-CityColumn.MIN;
        for (int n=0;n<256;n++) {
            int x=pos.getMinBlockX()+(n&15), z=pos.getMinBlockZ()+(n>>4);
            int i=Math.floorDiv(x+24,48), j=Math.floorDiv(z+24,48);
            int u=x-i*48, v=z-j*48;
            int edge=Math.max(Math.abs(u),Math.abs(v)), line=Math.min(Math.abs(u),Math.abs(v));
            if (!Underworld.concourse(x,z) && !(edge<=20 && Underworld.court(i,j))
                    && !(line>=20 && line<=21 && edge>=21 && !StreetMarks.portal(i,j))) continue;
            var old=city.beforeBazaar(x,z);
            if (previousBazaar) Underworld.build(old,x,z,i,j,u,v,edge,line,CityColumn.hash(i,j),true);
            var next=Arrays.copyOf(old,base+Underworld.HEIGHT);
            Underworld.build(next,x,z,i,j,u,v,edge,line,CityColumn.hash(i,j));
            if (Arrays.equals(old,base,next.length,next,base,next.length)) continue;
            for (int y=base;y<next.length;y++) {
                if (chunk.getBlockState(cursor.set(x,y+CityColumn.MIN,z))!=old[y]) return;
            }
            plan[n]=next;
        }
        for (int n=0;n<256;n++) {
            if (plan[n]==null) continue;
            int x=pos.getMinBlockX()+(n&15), z=pos.getMinBlockZ()+(n>>4);
            for (int y=base;y<plan[n].length;y++) {
                var state=plan[n][y];
                if (chunk.getBlockState(cursor.set(x,y+CityColumn.MIN,z))!=state)
                    level.setBlock(cursor,state,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    private static boolean civicColumn(int x,int z) {
        if (x<72) return Math.abs(x)<=56 && Math.abs(z)<=56;
        if (x<120) return Math.abs(x-96)>=8 && Math.abs(x-96)<=12 && Math.abs(z)>=32 && Math.abs(z)<=60;
        return Math.abs(x-192)<=66 && Math.abs(z)<=66;
    }

    static void retrofit(ServerLevel level, LevelChunk chunk, boolean civic) {
        retrofit(level,chunk,civic,false);
    }

    static void retrofit(ServerLevel level, LevelChunk chunk, boolean civic, boolean expanded) {
        ChunkPos pos = chunk.getPos();
        // Old civic chunks use the previous temple and roof shapes. For streets only
        // the lower-level furnishing flag differs, independent of the buildings above.
        // ApartmentUpgrade adds the homes once this pass has settled.
        var before = new CityColumn(civic && !expanded,false,expanded);
        var after = new CityColumn(false,false);
        var cursor = new BlockPos.MutableBlockPos();
        // Check the whole chunk first. Any mined or placed block on these levels vetoes the upgrade.
        for (int pass=0; pass<2; pass++)
            for (int x=pos.getMinBlockX(); x<=pos.getMaxBlockX(); x++)
                for (int z=pos.getMinBlockZ(); z<=pos.getMaxBlockZ(); z++) {
                    if (civic ? !civicColumn(x,z) : !CityColumn.street(x,z)) continue;
                    var old = civic ? before.build(x,z) : before.build(x,z,true,false);
                    var states = pass == 0 ? old : after.build(x,z);
                    int bottom = !civic ? BOTTOM : x<72 ? 110 : x<120 ? 92 : 83;
                    int top = !civic ? TOP : x<72 ? 147 : x<120 ? 98 : 309;
                    for (int y=bottom; y<=top; y++) {
                        var state = states[y-CityColumn.MIN];
                        cursor.set(x,y,z);
                        if (pass == 0) {
                            if (chunk.getBlockState(cursor) != state) return;
                        } else if (old[y-CityColumn.MIN] != state)
                            level.setBlock(cursor,state,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
    }
}
