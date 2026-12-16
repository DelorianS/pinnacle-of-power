package com.pinnacle.pop.smuggling;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;

import static net.minecraft.core.Direction.*;
import static net.minecraft.world.level.block.Blocks.*;

/** Coordinates are relative to the central access well. North points to the bow. */
final class FalconDeck {
    static final BlockPos EXIT = new BlockPos(-11,1,0), HELM = new BlockPos(8,1,-14);
    static final BlockPos[] PANELS = {new BlockPos(-5,0,-2),new BlockPos(6,0,4),new BlockPos(-2,0,8)};
    private final ServerLevel level;
    private final BlockPos base;
    private FalconDeck(ServerLevel level,BlockPos base) { this.level=level; this.base=base; }

    static void build(ServerLevel level,BlockPos base) {
        new FalconDeck(level,base).build();
    }

    /** Refurnish only original fixtures, including decks generated before the expansion was installed. */
    static void furnish(ServerLevel level, BlockPos base) {
        var deck = new FalconDeck(level, base);
        for (int x : new int[]{7, 9}) {
            deck.replace(x, 1, -12, POLISHED_BLACKSTONE_STAIRS, "modern_chair", NORTH);
            deck.console(x, -14, DEEPSLATE_TILES, COMPARATOR, "computer_station", SOUTH);
            deck.console(x, -10, IRON_BLOCK, BLACK_CARPET, "control_panel", SOUTH);
        }
        for (int side : new int[]{-1, 1}) {
            deck.replace(side, 2, 9, SEA_LANTERN, "modern_lantern", NORTH);
            deck.replace(side * 4, 2, 8, SEA_LANTERN, "imperial_lantern", NORTH);
            for (int z = -11; z <= -5; z++) {
                deck.replace(8 + side * 2, 1, z, GRAY_CONCRETE, "metal_block", NORTH);
            }
            for (int k : new int[]{-9,-6,-3,3,6,9}) {
                deck.replace(k, 2, side * 2, QUARTZ_PILLAR, "modern_pillar", NORTH);
                deck.replace(side * 2, 2, k, QUARTZ_PILLAR, "modern_pillar", NORTH);
            }
        }
        for (int k = -9; k <= 9; k++) {
            deck.replace(k, 0, 0, SMOOTH_STONE, "grid_metal_block", NORTH);
            deck.replace(0, 0, k, SMOOTH_STONE, "grid_metal_block", NORTH);
        }
        String[] crates = {"modern_crate", "modern_crate_2", "modern_crate_3", "modern_crate_4"};
        for (int i = 0; i < 5; i++) {
            for (int y = 1; y <= 1 + i % 3; y++) {
                Block original = (i+y)%2 == 0 ? STRIPPED_SPRUCE_LOG : WAXED_CUT_COPPER;
                deck.replace(4+i, y, 8-i, original, crates[(i+y)%4], NORTH);
            }
        }
        deck.replace(-8, 2, -7, SHROOMLIGHT, "modern_lantern", EAST);
        deck.replace(-6, 1, -7, POLISHED_BLACKSTONE_STAIRS, "modern_chair", SOUTH);
        deck.replace(-8, 1, -5, POLISHED_BLACKSTONE_STAIRS, "modern_chair", EAST);
    }

    private void console(int x, int z, Block cabinet, Block top, String id, Direction facing) {
        var upper = level.getBlockState(base.offset(x, 2, z));
        if (upper.is(top) && replace(x, 1, z, cabinet, id, facing)) {
            put(x, 2, z, AIR);
        } else if (upper.isAir() && level.isEmptyBlock(base.offset(x, 1, z))) {
            put(x, 1, z, cabinet);
            put(x, 2, z, top);
        }
    }

    private boolean replace(int x, int y, int z, Block original, String id, Direction facing) {
        var current = level.getBlockState(base.offset(x, y, z));
        // Forge turns missing mod blocks into air. Restore the deck surface and fittings on re-entry.
        if (current.isAir()) {
            if (original == POLISHED_BLACKSTONE_STAIRS) seat(x, z, facing.getOpposite());
            else put(x, y, z, original);
            return false;
        }
        if (!current.is(original)) return false;
        var key = ResourceLocation.fromNamespaceAndPath("star_wars_expansion", id);
        var block = ForgeRegistries.BLOCKS.getValue(key);
        if (block == null || block == AIR) return false;
        var state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        set(x, y, z, state);
        return true;
    }

    private void set(int x,int y,int z,BlockState state) {
        level.setBlock(base.offset(x,y,z),state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
    }
    private void put(int x,int y,int z,Block block) { set(x,y,z,block.defaultBlockState()); }
    private void seat(int x,int z,Direction back) {
        set(x,1,z,POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,back));
    }
    private void rib(int x,int z,Direction dir) {
        set(x,3,z,SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,dir)
                .setValue(StairBlock.HALF,Half.TOP));
    }
    private void pipe(int x,int y,int z,Direction.Axis axis) {
        set(x,y,z,POLISHED_BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS,axis));
    }
    private static boolean deck(int x,int z) {
        return x*x+z*z<=144 || (Math.abs(x-8)<=2 && z>=-15 && z<=-5);
    }
    private void build() {
        // Double skin, recessed perimeter lighting and a radial floor inlay.
        for(int x=-12;x<=12;x++) for(int z=-15;z<=12;z++) {
            if(!deck(x,z)) continue;
            int a=Math.abs(x), b=Math.abs(z);
            boolean rim=!deck(x-1,z)||!deck(x+1,z)||!deck(x,z+1)||!deck(x,z-1);
            int r=(int)Math.round(Math.hypot(a,b));
            boolean lane=a==2 || b==2 || r==8;
            put(x,0,z,lane ? POLISHED_BLACKSTONE : r==9 ? WAXED_CUT_COPPER :
                    (a+b)%4==0 ? POLISHED_ANDESITE : SMOOTH_STONE);
            boolean light=(a==1 && b%3!=0 || b==1 && a%3!=0 || r==8 && (a+b)%3==0);
            put(x,4,z,light ? SEA_LANTERN : lane ? DEEPSLATE_TILES : SMOOTH_QUARTZ);
            if(rim) {
                boolean window=z<=-13 && x>=6 && (x!=8 || z==-15);
                put(x,1,z,DEEPSLATE_TILES);
                put(x,2,z,window ? BLACK_STAINED_GLASS : (x+z)%3==0 ? CHISELED_QUARTZ_BLOCK : LIGHT_GRAY_CONCRETE);
                put(x,3,z,window ? GRAY_STAINED_GLASS : (x+z)%4==0 ? OCHRE_FROGLIGHT : SMOOTH_QUARTZ);
            }
        }
        // Padded passage rings and copper service rails.
        for(int k:new int[]{-9,-6,-3,3,6,9}) for(int sign:new int[]{-1,1}) {
            for(int y=1;y<=3;y++) {
                Block frame=y==2 ? QUARTZ_PILLAR : y==1 ? POLISHED_DEEPSLATE : SMOOTH_QUARTZ;
                put(k,y,2*sign,frame);
                put(2*sign,y,k,frame);
            }
            rib(k,sign,sign>0 ? SOUTH : NORTH);
            rib(sign,k,sign>0 ? EAST : WEST);
            pipe(k,3,0,Direction.Axis.Z);
            pipe(0,3,k,Direction.Axis.X);
        }
        for(int i=-9;i<=9;i++) for(int s:new int[]{-1,1}) {
            if(Math.abs(i)<3 || Math.abs(i)>8) continue;
            pipe(i,3,3*s,Direction.Axis.X);
            pipe(3*s,3,i,Direction.Axis.Z);
        }
        // Central overhead turret bearing and navigation rose.
        for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++) {
            boolean corner=x*z!=0;
            put(x,0,z,corner ? POLISHED_ANDESITE : x==0 && z==0 ? LODESTONE : WAXED_CUT_COPPER);
            put(x,4,z,corner ? DEEPSLATE_TILES : SEA_LANTERN);
            if(!corner) set(x,3,z,IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF,Half.TOP));
        }
        // Port lounge with a sunken light table, game pieces and wraparound bench.
        for(int i=-1;i<=1;i++) {
            seat(-6+i,-7,NORTH);
            seat(-8,-5+i,WEST);
            seat(-4,-5+i,EAST);
        }
        put(-6,1,-5,SEA_LANTERN);
        put(-6,2,-5,BLACK_CARPET);
        for(int i:new int[]{-1,1}) {
            put(-6+i,1,-5,POLISHED_BLACKSTONE);
            put(-6+i,2,-5,i<0 ? SMALL_AMETHYST_BUD : RED_CANDLE);
        }
        put(-8,1,-7,WAXED_CUT_COPPER);
        put(-8,2,-7,SHROOMLIGHT);
        // Galley, med station and two recessed bunks.
        for(int i=-8;i<=-4;i++) {
            put(i,1,7,i==-5 ? SMOKER : i==-6 ? CAULDRON : QUARTZ_BRICKS);
            put(i,3,7,i%2==0 ? OCHRE_FROGLIGHT : POLISHED_ANDESITE);
        }
        put(-7,2,7,FLOWER_POT);
        put(-4,2,7,RED_CANDLE);
        for(int x:new int[]{-8,-5}) {
            for(int z=3;z<=5;z++) {
                put(x,1,z,POLISHED_DEEPSLATE);
                put(x,2,z,z==5 ? WHITE_CARPET : CYAN_CARPET);
            }
            put(x,1,6,IRON_BLOCK);
            put(x,2,6,RED_CONCRETE);
        }
        // Starboard freight bay. Ratchet straps, stack heights and hazard markings.
        for(int i=0;i<5;i++) {
            int x=4+i, z=8-i;
            for(int y=1;y<=1+i%3;y++) {
                put(x,y,z,(i+y)%2==0 ? STRIPPED_SPRUCE_LOG : WAXED_CUT_COPPER);
                if(y==1) put(x,y,z+1,i%2==0 ? YELLOW_CONCRETE : POLISHED_BLACKSTONE);
            }
        }
        // Reactor and two luminous coolant feeds flanking the aft service walk.
        for(int x=-5;x<=5;x++) for(int y=1;y<=3;y++) {
            int a=Math.abs(x), z=a>=4 ? 9 : 10;
            put(x,y,z,a==0 ? SEA_LANTERN : a==2 ? WAXED_CUT_COPPER : DEEPSLATE_TILES);
            if(a==1 || a==4) put(x,y,z-1,y==2 ? SEA_LANTERN : POLISHED_BASALT);
            if(a==0) put(x,y,z-1,CYAN_STAINED_GLASS);
        }
        // Avionics racks, striped cockpit neck, pilot and navigator stations.
        for(int z=-9;z<=-4;z++) {
            put(4,1,z,POLISHED_BLACKSTONE);
            put(4,2,z,z%2==0 ? OBSERVER : CYAN_GLAZED_TERRACOTTA);
            put(4,3,z,z%2==0 ? SHROOMLIGHT : IRON_BLOCK);
        }
        for(int z=-14;z<=-5;z++) {
            put(8,4,z,z%3==0 ? SEA_LANTERN : BLACK_CONCRETE);
            if(z>=-11) for(int x:new int[]{6,10}) {
                put(x,1,z,GRAY_CONCRETE);
                put(x,2,z,z%3==0 ? WAXED_CUT_COPPER : QUARTZ_PILLAR);
                put(x,3,z,SMOOTH_QUARTZ);
                if(z%3==0) rib(x==6 ? 7 : 9,z,x==6 ? WEST : EAST);
            }
        }
        for(int x:new int[]{7,9}) {
            seat(x,-12,SOUTH);
            put(x,1,-14,DEEPSLATE_TILES);
            set(x,2,-14,COMPARATOR.defaultBlockState().setValue(ComparatorBlock.POWERED,true));
            put(x,1,-10,IRON_BLOCK);
            put(x,2,-10,BLACK_CARPET);
        }
        // A dark star field behind the forward glazing. Keep it within the deck instance.
        var rng=new java.util.Random(base.asLong());
        for(int i=0;i<94;i++) {
            int x=8+rng.nextInt(31)-15, y=rng.nextInt(15)-5;
            set(x,y,-24-rng.nextInt(8),END_ROD.defaultBlockState().setValue(EndRodBlock.FACING,SOUTH));
        }
        for(int x:new int[]{6,10}) {
            put(x,2,-12,CYAN_GLAZED_TERRACOTTA);
            put(x,1,-12,WAXED_CUT_COPPER);
            put(x,3,-12,POLISHED_BLACKSTONE);
        }
        for(int x:new int[]{7,9}) {
            rib(x,-13,x==7 ? WEST : EAST);
            put(x,4,-13,SHROOMLIGHT);
        }
        put(8,1,-14,SEA_LANTERN);
        // Maintenance strips along the longitudinal conduits.
        for(int k:new int[]{-9,-6,-3,3,6,9}) {
            put(k,3,0,k%2==0 ? OCHRE_FROGLIGHT : SEA_LANTERN);
            put(0,3,k,k%2==0 ? OCHRE_FROGLIGHT : SEA_LANTERN);
        }
        put(-11,1,0,ORANGE_CONCRETE);
        put(-11,2,0,OCHRE_FROGLIGHT);
        for(BlockPos panel:PANELS) {
            level.setBlock(base.offset(panel),IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF,Half.TOP),18);
            level.setBlock(base.offset(panel).below(),POLISHED_BLACKSTONE.defaultBlockState(),18);
        }
    }
}
