package com.pinnacle.pop.city;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.*;

/** Offline checks of the apartment plan against the real block classes. No world, server or client is started. */
public final class Audit {
    static int failures;

    static void check(boolean ok, String what) {
        if (!ok) failures++;
        System.out.println((ok ? "ok    " : "FAIL  ")+what);
    }

    /** Vanilla blocks come from the bootstrap. It then stops at Forge networking, which nothing here needs. */
    static void boot() throws Exception {
        SharedConstants.tryDetectVersion();
        try { Bootstrap.bootStrap(); } catch (Throwable networking) { /* expected outside the mod loader */ }
        ((net.minecraft.core.MappedRegistry<?>) BuiltInRegistries.BLOCK).unfreeze();
        ((net.minecraft.core.MappedRegistry<?>) BuiltInRegistries.ITEM).unfreeze();
        ((net.minecraftforge.registries.ForgeRegistry<?>) ForgeRegistries.BLOCKS).unfreeze();
        var field = Coruscant.class.getDeclaredField("BLOCKS");
        field.setAccessible(true);
        var entries = net.minecraftforge.registries.DeferredRegister.class.getDeclaredField("entries");
        entries.setAccessible(true);
        var update = RegistryObject.class.getDeclaredMethod("updateReference",net.minecraftforge.registries.IForgeRegistry.class);
        update.setAccessible(true);
        @SuppressWarnings("unchecked") var map = (Map<RegistryObject<Block>, java.util.function.Supplier<? extends Block>>) entries.get(field.get(null));
        for (var e : map.entrySet()) {
            ForgeRegistries.BLOCKS.register(e.getKey().getId(),e.getValue().get());
            update.invoke(e.getKey(),ForgeRegistries.BLOCKS);
        }
        for (Block b : BuiltInRegistries.BLOCK) for (var s : b.getStateDefinition().getPossibleStates()) s.initCache();
    }

    /** The finished city, with beds and storage, cached by column. */
    static final class World {
        private final Map<Long, BlockState[]> columns = new HashMap<>();
        private final CityColumn city;
        World(CityColumn city) { this.city = city; }
        BlockState[] column(int x, int z) {
            return columns.computeIfAbsent((long) x << 32 ^ z & 0xffffffffL,k -> city.build(x,z).clone());
        }
        BlockState get(int x, int y, int z) {
            return y < -64 || y >= 320 ? Blocks.AIR.defaultBlockState() : column(x,z)[y+64];
        }
        void set(int x, int y, int z, BlockState s) { column(x,z)[y+64] = s; }
        World furnish() {
            for (var unit : HomePlan.UNITS) for (var f : HomePlan.fittings(unit))
                set(HomePlan.X+f.u(),f.y(),unit.lot()+f.v(),Furnishings.state(f.state()));
            return this;
        }
        boolean open(int x, int y, int z) {
            var s = get(x,y,z);
            return s.is(Blocks.IRON_DOOR) || s.getCollisionShape(EmptyBlockGetter.INSTANCE,BlockPos.ZERO).max(net.minecraft.core.Direction.Axis.Y) < .1;
        }
        boolean stand(int x, int y, int z) { return open(x,y,z) && open(x,y+1,z) && !open(x,y-1,z); }
    }

    static Set<BlockPos> walk(World w, int x, int y, int z, int limit) {
        var seen = new LinkedHashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        queue.add(new BlockPos(x,y,z));
        while (!queue.isEmpty() && seen.size() < limit) {
            var p = queue.poll();
            if (!w.stand(p.getX(),p.getY(),p.getZ()) || !seen.add(p)) continue;
            for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) queue.add(p.relative(d));
        }
        return seen;
    }

    public static void main(String[] args) throws Exception {
        boot();
        var w = new World(new CityColumn()).furnish();
        var bare = new World(new CityColumn(false,false));

        boolean same = true;
        for (int x=0; x<200; x+=1) for (int z=-160; z<=160; z++)
            if (HomePlan.lot(x,z) == 0) same &= Arrays.equals(w.column(x,z),bare.column(x,z));
        check(same,"city unchanged outside both towers");
        boolean axis = true;
        for (int z=-118; z<=154; z++) axis &= !w.open(96,84,z) && w.get(96,85,z).isAir() && w.get(96,86,z).isAir();
        check(axis,"walkway through both galleries stays clear");

        // Public pad, corridor, front door, rooms. Then the residents' lift.
        for (var unit : HomePlan.UNITS) {
            boolean cheap = unit.tier() == HomePlan.Tier.CHEAP;
            int sx = cheap ? 116 : 96, sz = unit.lot();
            check(w.get(sx,unit.floor(),sz).is(Coruscant.LIFT.get()),unit.tier()+" "+unit.number()+" has a lift pad");
            var reach = walk(w,sx,unit.floor()+1,sz,20000);
            int rooms = 0, total = 0, dark = 0;
            var light = light(w,sz);
            for (int u=-21; u<=21; u++) for (int v=-21; v<=21; v++) if (HomePlan.room(unit.lot(),u,v,unit.floor()+1) == unit) {
                var at = new BlockPos(96+u,unit.floor()+1,sz+v);
                if (!w.stand(at.getX(),at.getY(),at.getZ())) continue;
                total++;
                if (reach.contains(at)) rooms++;
                if (light.getOrDefault(at,0) == 0) dark++;
            }
            check(rooms > 60 && rooms >= total*.95,"  walkable floor "+rooms+" of "+total);
            check(dark == 0,"  no unlit floor ("+dark+")");
            check(sealed(w,unit),"  closed except for the door");
            boolean bed = false;
            for (var f : HomePlan.fittings(unit)) {
                boolean free = new World(new CityColumn()).get(96+f.u(),f.y(),sz+f.v()).isAir();
                check(free,"  room for "+f.state().replaceAll("\\[.*",""));
                if (f.state().contains("bed[")) for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL)
                    bed |= reach.contains(new BlockPos(96+f.u(),f.y(),sz+f.v()).relative(d));
            }
            check(bed,"  bed can be reached");
            check(HomePlan.UNITS.get(Homes.nearest(nearestTerminal(unit))) == unit,"  terminal beside the door selects it");
        }
        int[] at = {101,84,-91};
        for (int floor : new int[]{148,157,84}) {
            at = HomePlan.nextLift(at[0],at[1],at[2]);
            check(at[1] == floor && w.get(at[0],at[1],at[2]).is(Coruscant.LIFT.get()) && w.stand(at[0],at[1]+1,at[2]),"residents' lift to "+floor);
        }
        check(HomePlan.nextLift(116,84,-96) == null && HomePlan.nextLift(96,84,0) == null,"public turbolifts keep their own stops");
        check(walk(w,101,85,-91,30000).contains(new BlockPos(96,85,-74)),"penthouse lobby opens onto the Skyport walkway");
        System.out.println("      "+HomePlan.terminals().size()+" terminals");
        boolean protectedAll = true;
        for (var unit : HomePlan.UNITS) for (var f : HomePlan.fittings(unit)) protectedAll &= HomePlan.room(unit.lot(),f.u(),f.v(),f.y()) == unit;
        check(protectedAll,"beds and storage belong to their owner");

        // Upgrading older worlds.
        for (int lot : new int[]{96,-96}) {
            for (int k=0; k<4; k++) {
                var old = new World(new CityColumn(k >= 2,false));
                int kk = k;
                var past = new HashMap<Long, BlockState[]>();
                java.util.function.BiFunction<Integer,Integer,BlockState[]> source = (x,z) -> past.computeIfAbsent((long) x << 32 ^ z & 0xffffffffL,
                        q -> new CityColumn(kk >= 2,false).build(x,z,true,kk%2 == 0).clone());
                var plan = ApartmentUpgrade.plan(lot,p -> source.apply(p.getX(),p.getZ())[p.getY()+64]);
                if (plan == null) { check(false,"old tower "+lot+" variant "+k+" recognised"); continue; }
                int half = plan.size()/2;
                for (var c : plan.subList(0,half)) source.apply(c.pos().getX(),c.pos().getZ())[c.pos().getY()+64] = c.state();
                var rest = ApartmentUpgrade.plan(lot,p -> source.apply(p.getX(),p.getZ())[p.getY()+64]);
                boolean resumed = rest != null && rest.size() == plan.size()-half;
                if (rest != null) for (var c : rest) source.apply(c.pos().getX(),c.pos().getZ())[c.pos().getY()+64] = c.state();
                boolean done = true;
                var fresh = new CityColumn();
                for (int u=-21; u<=21; u++) for (int v=-21; v<=21; v++) {
                    var column = fresh.build(96+u,lot+v);
                    for (int y=-64; y<320; y++) if (HomePlan.covers(lot,u,v,y)) done &= source.apply(96+u,lot+v)[y+64] == column[y+64];
                }
                check(resumed && done,"old tower "+lot+" variant "+k+" converts "+plan.size()+" blocks, also after an interruption");
                source.apply(96+6,lot+6)[-13+64] = Blocks.OAK_PLANKS.defaultBlockState();
                check(ApartmentUpgrade.plan(lot,p -> source.apply(p.getX(),p.getZ())[p.getY()+64]) == null,"  a player's block there stops it");
            }
        }

        // Deeds.
        var homes = new Homes();
        UUID a = new UUID(1,2), b = new UUID(3,4);
        var flat = HomePlan.UNITS.get(0);
        var other = HomePlan.UNITS.get(1);
        var high = HomePlan.UNITS.get(8);
        check(homes.judge(a,flat,1500,1500,9999) == Homes.Deal.UNFINISHED,"nothing sold in an unfinished tower");
        homes.stand(96);
        homes.stand(-96);
        check(homes.judge(a,flat,1500,1500,1499) == Homes.Deal.POOR && homes.judge(a,flat,1,1500,9999) == Homes.Deal.REPRICED,"balance and price checked");
        check(homes.judge(a,flat,1500,1500,1500) == Homes.Deal.SOLD,"exact balance buys");
        homes.grant(flat,a,"A");
        check(homes.judge(a,flat,1500,1500,9999) == Homes.Deal.YOURS && homes.judge(b,flat,1500,1500,9999) == Homes.Deal.TAKEN
                && homes.judge(a,other,1500,1500,9999) == Homes.Deal.LIMIT && homes.judge(a,high,12000,12000,12000) == Homes.Deal.SOLD,"no double sale, one home per tier");
        var copy = Homes.load(homes.save(new net.minecraft.nbt.CompoundTag()));
        check(copy.judge(b,flat,1500,1500,9999) == Homes.Deal.TAKEN && copy.judge(a,flat,1500,1500,9999) == Homes.Deal.YOURS
                && copy.stands(-96),"deeds survive a save and load");
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        var sent = new com.pinnacle.pop.net.HomePacket(-1,-1,7,1500,12000,true,List.of(new com.pinnacle.pop.net.HomePacket.Row("A",true,false)));
        com.pinnacle.pop.net.HomePacket.encode(sent,buf);
        check(com.pinnacle.pop.net.HomePacket.decode(buf).equals(sent) && buf.readableBytes() == 0,"listing packet round trip");
        System.out.println(failures+" failures");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static BlockPos nearestTerminal(HomePlan.Unit unit) {
        BlockPos best = null;
        var door = new BlockPos(unit.doorX(),unit.doorY(),unit.doorZ());
        for (int[] t : HomePlan.terminals()) {
            var p = new BlockPos(t[0],t[1],t[2]);
            if (best == null || p.distSqr(door) < best.distSqr(door)) best = p;
        }
        return best;
    }

    private static boolean sealed(World w, HomePlan.Unit unit) {
        var seen = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        int sv = unit.sv();
        queue.add(new BlockPos(unit.doorX(),unit.doorY(),unit.doorZ()+sv*2));
        while (!queue.isEmpty()) {
            var p = queue.poll();
            var s = w.get(p.getX(),p.getY(),p.getZ());
            boolean wall = s.is(Blocks.IRON_DOOR) || s.getBlock() instanceof Furnishings.Viewport
                    || Block.isShapeFullBlock(s.getCollisionShape(EmptyBlockGetter.INSTANCE,BlockPos.ZERO)) && !s.is(Coruscant.LIFT.get());
            if (wall || !seen.add(p)) continue;
            int v = p.getZ()-unit.lot(), u = p.getX()-96;
            boolean sill = unit.tier() == HomePlan.Tier.CHEAP && Math.max(Math.max(Math.abs(u),Math.abs(v)),(Math.abs(u)+Math.abs(v))*7/10) == 17;
            if (HomePlan.room(unit.lot(),u,v,p.getY()) != unit && !sill) {
                System.out.println("      leaks at "+p.toShortString());
                return false;
            }
            for (var d : net.minecraft.core.Direction.values()) queue.add(p.relative(d));
        }
        return seen.size() > 300;
    }

    private static final Map<Integer, Map<BlockPos, Integer>> LIGHT = new HashMap<>();

    /** Block light around one tower, by the game's flood rule. */
    static Map<BlockPos, Integer> light(World w, int lot) {
        return LIGHT.computeIfAbsent(lot,k -> {
            var out = new HashMap<BlockPos, Integer>();
            var queue = new ArrayDeque<BlockPos>();
            for (int u=-23; u<=23; u++) for (int v=-23; v<=23; v++) for (int y=-16; y<=168; y++) {
                int l = w.get(96+u,y,lot+v).getLightEmission();
                if (l > 0) { var p = new BlockPos(96+u,y,lot+v); out.put(p,l); queue.add(p); }
            }
            while (!queue.isEmpty()) {
                var p = queue.poll();
                int l = out.get(p);
                for (var d : net.minecraft.core.Direction.values()) {
                    var n = p.relative(d);
                    if (Math.abs(n.getX()-96) > 24 || Math.abs(n.getZ()-lot) > 24 || n.getY() < -18 || n.getY() > 170) continue;
                    int next = l-Math.max(1,w.get(n.getX(),n.getY(),n.getZ()).getLightBlock(EmptyBlockGetter.INSTANCE,BlockPos.ZERO));
                    if (next > out.getOrDefault(n,0)) { out.put(n,next); queue.add(n); }
                }
            }
            return out;
        });
    }
}
