package com.pinnacle.pop.city;

import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.bespin.CloudCity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.util.LinkedHashMap;

/** Retrofit only matching generator cells, never mine through somebody's base. */
final class LiftShaft {
    // A ride can precede the apartment survey when only the lobby chunks are loaded.
    static boolean residentialCell(int u,int v,int y,BlockState state) {
        if (Math.abs(u)>1 || Math.abs(v)>1 || y<=HomePlan.LOBBY || y>=HomePlan.DECKS[1] || y==HomePlan.DECKS[0]) return false;
        if (u==0 && v==0) return state.isAir();
        int floor=y>HomePlan.DECKS[0] ? HomePlan.DECKS[0] : HomePlan.LOBBY;
        if (y-floor<4) return false;
        boolean ring=Math.floorMod(y-HomePlan.LOBBY,6)==4;
        return state.is(u*v==0 ? ring ? Blocks.OCHRE_FROGLIGHT : Blocks.LIGHT_BLUE_STAINED_GLASS
                : ring ? Blocks.GOLD_BLOCK : Blocks.SMOOTH_QUARTZ);
    }
    static boolean prepare(ServerLevel level,BlockPos from,BlockPos to) {
        if (level.dimension().location().equals(com.pinnacle.pop.story.StorySite.ECLIPSE)) {
            if (from.getX()!=0 || from.getZ()!=26 || Math.abs(from.getY()-to.getY())!=16) return false;
            for (int y=97;y<112;y++) if (!level.getBlockState(from.atY(y)).isAir()) return false;
            return true;
        }
        boolean cloud=level.dimension().location().equals(Bespin.WORLD);
        boolean home=!cloud && from.getX()==HomePlan.X && from.getZ()==-HomePlan.Z;
        var frame=cloud || home ? Blocks.SMOOTH_QUARTZ : Blocks.POLISHED_DEEPSLATE;
        var glass=cloud ? Blocks.WHITE_STAINED_GLASS : home ? Blocks.LIGHT_BLUE_STAINED_GLASS : Blocks.CYAN_STAINED_GLASS;
        var band=cloud ? Blocks.WAXED_OXIDIZED_COPPER : home ? Blocks.GOLD_BLOCK : Blocks.CUT_COPPER;
        int low=Math.min(from.getY(),to.getY()), high=Math.max(from.getY(),to.getY());
        var edits=new LinkedHashMap<BlockPos,BlockState>();
        var city=cloud ? null : new CityColumn();
        var sky=cloud ? new CloudCity() : null;
        var stops=new java.util.HashSet<Integer>();
        for (int y=low;y<=high;y++) if (level.getBlockState(from.atY(y)).is(Coruscant.LIFT.get())) stops.add(y);
        for (int dx=-1;dx<=1;dx++) for (int dz=-1;dz<=1;dz++) {
            var base=from.offset(dx,0,dz);
            var original=cloud ? sky.build(base.getX(),base.getZ()) : city.build(base.getX(),base.getZ());
            for (int y=low+1;y<high;y++) {
                if (stops.contains(y)) continue;
                boolean core=dx==0 && dz==0;
                if (!core && (stops.contains(y-1)||stops.contains(y-2)||stops.contains(y-3))) continue;
                var pos=base.atY(y);
                var live=level.getBlockState(pos);
                boolean ring=Math.floorMod(y-(home ? HomePlan.LOBBY : low),6)==4;
                var next=(core ? Blocks.AIR : ring ? dx*dz==0 ? Blocks.OCHRE_FROGLIGHT : band
                        : dx*dz==0 ? glass : frame).defaultBlockState();
                if (live==next || core && live.isAir()) continue;
                if (live.hasBlockEntity() || !live.getFluidState().isEmpty() || live!=original[y+64]) {
                    if (core || live.isAir()) return false;
                    continue;
                }
                edits.put(pos,next);
            }
        }
        edits.forEach((pos,state)->level.setBlock(pos,state,2|16));
        return true;
    }
    private LiftShaft() {}
}
