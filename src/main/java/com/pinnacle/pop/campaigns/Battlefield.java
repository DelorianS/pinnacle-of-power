package com.pinnacle.pop.campaigns;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Survey the loaded, walkable surface once. No tickets, block edits or player relocation. */
record Battlefield(BlockPos rally, List<Post> posts, BlockPos intel) {
    record Post(BlockPos at, List<BlockPos> pads) {}

    static boolean clear(ServerLevel level, BlockPos feet) {
        if (!level.hasChunkAt(feet) || !level.getWorldBorder().isWithinBounds(feet)
                || level.isOutsideBuildHeight(feet.above())) return false;
        var floor = level.getBlockState(feet.below());
        return floor.isFaceSturdy(level, feet.below(), Direction.UP) && !floor.is(BlockTags.LEAVES)
                && floor.getFluidState().isEmpty() && level.getFluidState(feet).isEmpty()
                && level.getBlockState(feet).getCollisionShape(level,feet).isEmpty()
                && level.getFluidState(feet.above()).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level,feet.above()).isEmpty();
    }

    private static final int R = 45, W = 2*R+1;
    static Battlefield survey(ServerLevel level, BlockPos home, Random random) {
        if (!clear(level,home) || !level.canSeeSky(home)) return null;
        // A failed step from one height may be accessible around the other side of a cliff.
        boolean[] reached = new boolean[W*W];
        var queue = new ArrayDeque<BlockPos>();
        var sites = new ArrayList<BlockPos>();
        var inner = new ArrayList<BlockPos>();
        reached[R*W+R] = true;
        queue.add(home);
        while (!queue.isEmpty()) {
            BlockPos from = queue.remove();
            for (var dir : Direction.Plane.HORIZONTAL) {
                var p = from.relative(dir);
                int dx=p.getX()-home.getX(), dz=p.getZ()-home.getZ(), d=dx*dx+dz*dz;
                if (d>R*R) continue;
                int index=(dz+R)*W+dx+R;
                if (reached[index] || !level.hasChunkAt(p)) continue;
                int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.getX(),p.getZ());
                if (Math.abs(y-from.getY())>1 || Math.abs(y-home.getY())>13) continue;
                reached[index]=true;
                p=p.atY(y);
                if (!clear(level,p)) continue;
                queue.add(p);
                if (!level.canSeeSky(p)) continue;
                if (d>=24*24 && d<=40*40) sites.add(p);
                if (d>=14*14 && d<24*24) inner.add(p);
            }
        }
        Collections.shuffle(sites, random);
        Collections.shuffle(inner, random);
        var posts = new ArrayList<Post>();
        for (var point : sites) {
            if (posts.stream().anyMatch(post -> post.at.closerThan(point,27))) continue;
            var pads = new ArrayList<BlockPos>();
            for (int x=-6;x<=6;x++) for (int z=-6;z<=6;z++) {
                if (x*x+z*z<9 || x*x+z*z>36) continue;
                var p=point.offset(x,0,z);
                if (!level.hasChunkAt(p)) continue;
                int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.getX(),p.getZ());
                if (Math.abs(y-point.getY())<=2 && clear(level,p.atY(y))) pads.add(p.atY(y));
            }
            if (pads.size()<12) continue;
            Collections.shuffle(pads,random);
            posts.add(new Post(point,List.copyOf(pads)));
            if (posts.size()==4) break;
        }
        if (posts.size()<4) return null;
        for (var p:inner) if (posts.stream().noneMatch(post->post.at.closerThan(p,13)))
            return new Battlefield(home,List.copyOf(posts),p);
        return null;
    }
}
