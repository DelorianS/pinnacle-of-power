package com.pinnacle.pop.planet;

import com.pinnacle.pop.racing.Circuit;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static com.pinnacle.pop.planet.PlanetMaterials.*;
import static net.minecraft.core.Direction.*;
import static net.minecraft.world.level.block.Blocks.*;

/** Town-local metres, with street level at y=0 and north at negative z. Bake each plan only on first visit. */
final class TownPlan {
    static final class Eisley { static final TownPlan PLAN = new TownPlan(true); }
    static final class Espa { static final TownPlan PLAN = new TownPlan(false); }
    private final int rx, north;
    private static final Block PLASTER = SMOOTH_SANDSTONE, TRIM = CUT_SANDSTONE, CLAY = TERRACOTTA;
    private static final Block RUST = WAXED_EXPOSED_CUT_COPPER, TEAL = OXIDIZED_CUT_COPPER;
    private static final Block GLASS = GRAY_STAINED_GLASS, LIGHT = OCHRE_FROGLIGHT;
    private static final Block[] CLOTH = {RED_WOOL, CYAN_WOOL, ORANGE_WOOL, BROWN_WOOL, YELLOW_WOOL};
    private final boolean port;
    private final Column[][] columns;

    static final class Column {
        private final BlockState[] blocks = new BlockState[48];
        int bottom, top;

        void set(int y, BlockState state) {
            blocks[y+6] = state;
            bottom = Math.min(bottom, y);
            top = Math.max(top, y);
        }

        BlockState get(int y, BlockState fallback) {
            var state = blocks[y+6];
            return state == null ? fallback : state;
        }
    }

    Column column(int x, int z) { return columns[x+rx][z+north]; }

    void set(int x, int y, int z, BlockState state) {
        Column col = column(x, z);
        if (col == null) columns[x+rx][z+north] = col = new Column();
        col.set(y, state);
    }

    private void put(int x, int y, int z, Block block) { set(x,y,z,block.defaultBlockState()); }

    private void fill(int x1,int y1,int z1,int x2,int y2,int z2,Block block) {
        for (int x=x1;x<=x2;x++) for (int z=z1;z<=z2;z++)
            for (int y=y1;y<=y2;y++) put(x,y,z,block);
    }

    private void post(int x,int z,int from,int to,Block block) { fill(x,from,z,x,to,z,block); }

    private void stair(int x,int y,int z,Block block,Direction facing) {
        set(x,y,z,block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,facing));
    }

    private void stairTop(int x,int y,int z,Block block,Direction facing) {
        set(x,y,z,block.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING,facing)
                .setValue(BlockStateProperties.HALF,net.minecraft.world.level.block.state.properties.Half.TOP));
    }

    private Block sun() { return port ? PlanetRegistry.SUNBAKED.get() : PLASTER; }
    private Block salt() { return port ? PlanetRegistry.SALTWORN.get() : PLASTER; }
    private Block soot() { return port ? PlanetRegistry.SMOKED.get() : OCHRE; }
    private Block iron() { return port ? PlanetRegistry.COURT_IRON.get() : GRILLE; }
    private Block fluted() { return port ? PlanetRegistry.FLUTED.get() : RUST; }
    private Block amber() { return port ? PlanetRegistry.COURT_LAMP.get() : LIGHT; }
    private Block watch() { return port ? PlanetRegistry.WATCH_LIGHT.get() : SEA_LANTERN; }
    private Block grate() { return port ? PlanetRegistry.GRILLE.get() : GRILLE; }
    private Block boss() { return port ? PlanetRegistry.MEDALLION.get() : CHISELED_SANDSTONE; }

    private void disk(int x,int y,int z,double radius,Block block) {
        int r = (int)radius;
        for (int i=-r;i<=r;i++) for (int j=-r;j<=r;j++)
            if (i*i+j*j <= radius*radius) put(x+i,y,z+j,block);
    }

    private void dome(int x,int y,int z,int r,Block block) {
        int height = (r*2+2)/3;
        for (int h=0;h<height;h++) {
            double rad = Math.sqrt(1-Math.pow((h+.5)/height,2))*r+.25;
            Block layer = port && h >= height - 2 ? salt() : block;
            disk(x,y+h,z,rad,layer);
            if (port && h == 0) {
                int ir = (int)Math.ceil(rad + 1);
                for (int i=-ir;i<=ir;i++) for (int j=-ir;j<=ir;j++) {
                    double d = Math.hypot(i,j);
                    if (d > rad && d <= rad + 0.72) put(x+i,y,z+j,SMOOTH_SANDSTONE_SLAB);
                }
            }
        }
        disk(x,y+height,z,1.1,port ? iron() : TRIM);
        if (port) put(x,y+height+1,z,SMOOTH_SANDSTONE_SLAB);
    }

    private TownPlan(boolean port) {
        this.port = port;
        rx=port ? TatooineTowns.EISLEY_RADIUS : TatooineTowns.EDGE;
        north=port ? TatooineTowns.NORTH : TatooineTowns.EDGE;
        columns=new Column[2*rx+1][north+TatooineTowns.EDGE+1];
        // Worn cart tracks through the central souk and the east-west caravan road.
        for (int z=port ? 6 : -10;z<=71;z++) for (int x=-6;x<=6;x++) {
            int a=Math.abs(x);
            if (a==6 || a==3 || Math.floorMod(17*x+z*z,11)<3)
                put(x,0,z,a==6 ? (port ? MUD_BRICKS : TRIM) : (port && Math.floorMod(x*7+z*3,9)==0 ? PACKED_MUD : OCHRE));
            if (port && a==5 && z>=12 && z<=58 && z%12==0) put(x,0,z,grate());
        }
        for (int x=-71;x<=71;x++) for (int z=6;z<=10;z++)
            if (z==6 || z==10 || (x+z)%4==0) put(x,0,z,port && (z==6 || z==10) && x%3==0 ? MUD_BRICKS : OCHRE);

        if (port) spaceport();
        else raceway();

        // Broken roof lines and service alleys behind the market frontage.
        for (int side : new int[]{-1,1}) {
            for (int i=0;i<3;i++) {
                int z=19+i*17;
                house(side*(56+i%2*3), z, 6+i%2, 5+i, 5+(i*3+(side+1))%5, i+side+2);
                // Leave a service alley behind the wider cantina.
                if (port && side<0 && i==0) house(-42,z+2,5,6,6,i+4);
                else if (!port || i==0) house(side*39, z+2, 6, 6, 6+i%2*3, i+4);
                else {
                    int u=side*41;
                    fill(u-4,0,z-3,u+4,0,z+3,TRIM);
                    for (int k=-3;k<=3;k+=3) fill(u+k,1,z-2,u+k+1,2+(k==0 ? 2 : 0),z+2,CRATE);
                    vaporator(u,z+5);
                }
            }
            if (port) workshop(side*22,51,side);
            else {
                house(side*21,51,8,7,6,side+3);
                tower(side*10,62,15,TEAL);
            }
            if (!port) vaporator(side*31,42);
            vaporator(side*48,28);
            for (int i=0;i<4;i++) {
                if (port && (i==3 || (side<0 && i==1))) continue;
                stall(side*11,15+8*i,i+(side+1));
            }
        }
        if (port) {
            cantina(-24,25);
            EisleyDistricts.build(this);
            house(24,21,7,8,9,3);
            vaporator(20,35);
            vaporator(24,34);
            vaporator(28,35);
            // Sculpted Mos Eisley southern spaceport gateway arch with buttressed pylons & lanterns
            for (int side : new int[]{-1,1}) {
                int px = side * 9;
                fill(px-1,1,61,px+1,13,64,sun());
                fill(px-1,1,61,px+1,2,64,soot());
                fill(px-1,11,61,px+1,12,64,salt());
                fill(px-1,14,61,px+1,14,64,MUD_BRICKS);
                put(px,15,62,SMOOTH_SANDSTONE_SLAB);
                put(px,15,63,SMOOTH_SANDSTONE_SLAB);
                post(px-side,62,2,10,fluted());
                post(px-side,63,2,10,fluted());
                put(px-side,5,61,amber());
                put(px-side,5,64,amber());
                put(px,8,61,boss());
                put(px,8,64,boss());
                post(px-side*2,62,1,6,MUD_BRICK_WALL);
                post(px-side*2,63,1,6,MUD_BRICK_WALL);
                stairTop(px-side*2,7,62,MUD_BRICK_STAIRS,side>0 ? EAST : WEST);
                stairTop(px-side*2,7,63,MUD_BRICK_STAIRS,side>0 ? EAST : WEST);
            }
            for (int i=-7;i<=7;i++) {
                int height=13-Math.max(0,Math.abs(i)-3);
                fill(i,height,61,i,14,64,sun());
                fill(i,14,61,i,14,64,salt());
                put(i,15,61,Math.abs(i)%2==0 ? MUD_BRICK_SLAB : SMOOTH_SANDSTONE_SLAB);
                put(i,15,64,Math.abs(i)%2==0 ? MUD_BRICK_SLAB : SMOOTH_SANDSTONE_SLAB);
                put(i,height,61,i==0 ? watch() : i%3==0 ? amber() : iron());
                put(i,height,64,i==0 ? watch() : i%3==0 ? amber() : iron());
            }
        } else {
            for (int side : new int[]{-1,1}) {
                house(side*24,21,7,7,8,3+side);
                house(side*24,37,6,5,5,4+side);
                for (int i=0;i<4;i++) stall(side*(18+12*i),1,i+2);
            }
            // Suspended silk sails, with staggered gaps admitting shafts of sunlight.
            for (int i=0;i<4;i++) {
                int z=13+i*8;
                for (int x=-10;x<=10;x++) {
                    int y=7+Math.abs(x)/5;
                    fill(x,y,z,x,y,z+4,Math.abs(x)%6==0 ? WHITE_WOOL : CLOTH[i]);
                }
                for (int side : new int[]{-1,1}) post(side*10,z,1,10,STRIPPED_ACACIA_LOG);
            }
        }
    }


    private void workshop(int x,int z,int side) {
        // Barrel vaults open to the centre lane. Ribbed roof panels double as skylights.
        for (int j=-11;j<=11;j++) {
            int rise=(int)Math.round(6*Math.sqrt(1-j*j/121.0));
            for (int i=-10;i<=10;i++) {
                int u=x+side*i, v=z+j;
                put(u,0,v,Math.abs(j)==4 ? YELLOW_TERRACOTTA : (port && (i+j)%5==0 ? PACKED_MUD : SMOOTH_STONE));
                boolean rib=i%5==0;
                int roof=6+rise;
                put(u,roof,v,rib ? iron() : Math.abs(j)==3 ? GLASS : (port ? sun() : OCHRE));
                if (port && rib && rise>=4) put(u,roof+1,v,MUD_BRICK_SLAB);
                if (Math.abs(j)==11 || i==10 || (i==-10 && (Math.abs(j)>7 || rise>0))) {
                    int base=i==-10 && Math.abs(j)<=7 ? 6+rise/2 : 1;
                    post(u,v,base,roof-1,rib ? fluted() : sun());
                    if (port && base==1) post(u,v,1,2,soot());
                    if (i==-10) put(u,base,v,rise>4 ? amber() : MUD_BRICKS);
                }
            }
        }
        for (int s : new int[]{-1,1}) {
            int v=z+s*9;
            fill(x-7,1,v,x+7,1,v,grate());
            for (int k=-6;k<=6;k+=4) {
                post(x+k,v,2,3,CRATE);
                post(x+k,v,4,6,CHAIN);
                put(x+k,7,v,amber());
            }
            fill(x-8,8,v,x+8,8,v,iron());
            post(x-11*side,v,1,6,fluted());
            put(x-11*side,7,v,watch());
            if (port) put(x-11*side,8,v,MUD_BRICK_SLAB);
        }
        // Repair cradle, ion coils and spare parts.
        for (int i=-3;i<=4;i++) {
            Block sleeve=i%3==0 ? RUST : i%3==1 ? iron() : grate();
            post(x+i,z,1,4,sleeve);
            fill(x+i,2,z-1,x+i,3,z+1,sleeve);
        }
        put(x-4*side,2,z,watch());
        fill(x-5,1,z+5,x-3,2,z+6,CRATE);
        fill(x+3,1,z-6,x+5,1,z-5,CRATE);
        post(x+side*8,z,1,17,iron());
        put(x+side*8,18,z,fluted());
        post(x+side*8,z,19,22,IRON_BARS);
        put(x+side*8,23,z,LIGHTNING_ROD);
    }

    void vaporator(int x,int z) {
        disk(x,1,z,1.25,port ? MUD_BRICKS : TRIM);
        put(x,2,z,iron());
        if (VAPORATOR != LIGHTNING_ROD) put(x,3,z,VAPORATOR);
        else {
            post(x,z,3,5,QUARTZ_PILLAR);
            put(x,6,z,RUST);
            put(x,7,z,LIGHTNING_ROD);
        }
    }

    void tower(int x,int z,int h,Block band) {
        disk(x,1,z,4.4,soot());
        if (port) {
            for (int i=-4;i<=4;i++) for (int j=-4;j<=4;j++) {
                double d=Math.hypot(i,j);
                if (d>3.6 && d<=4.4) put(x+i,2,z+j,MUD_BRICK_SLAB);
            }
        }
        for (int y=2;y<=h;y++) {
            Block mat = y==5 || y==h ? band : (y<=3 ? soot() : y>=h-2 ? salt() : sun());
            disk(x,y,z,y<6 ? 3.5 : 2.65,mat);
        }
        disk(x,h+1,z,3.7,port ? MUD_BRICKS : TRIM);
        disk(x,h+2,z,4.3,port ? iron() : band);
        disk(x,h+3,z,3.65,GLASS);
        disk(x,h+3,z,2.6,watch());
        disk(x,h+4,z,4.3,salt());
        dome(x,h+5,z,3,sun());
        post(x,z,h+8,h+10,IRON_BARS);
        put(x,h+11,z,port ? LIGHTNING_ROD : REDSTONE_TORCH);
        for (int side : new int[]{-1,1}) {
            post(x+side*2,z+2,6,h-1,fluted());
            post(x+side*2,z-2,6,h-1,fluted());
            if (port) {
                put(x+side*3,h+2,z+3,amber());
                put(x+side*3,h+2,z-3,amber());
            }
        }
    }

    void house(int x,int z,int w,int d,int h,int style) {
        Block skin = port ? switch (style%4) {
            case 0 -> salt();
            case 1 -> sun();
            default -> sun();
        } : switch (style%4) {
            case 0 -> WHITE_TERRACOTTA;
            case 1 -> OCHRE;
            default -> PLASTER;
        };
        for (int i=-w;i<=w;i++) for (int j=-d;j<=d;j++) {
            int a=Math.abs(i), b=Math.abs(j);
            if (a+b>w+d-2) continue;
            boolean wall=a==w || b==d || a+b==w+d-2;
            put(x+i,0,z+j,port && !wall ? PACKED_MUD : (port ? MUD_BRICKS : TRIM));
            if (wall) {
                post(x+i,z+j,1,h-1,skin);
                put(x+i,1,z+j,port ? soot() : OCHRE);
                if (port && h>=6) put(x+i,h-1,z+j,salt());
                if ((a==w && b==2) || (b==d && a==w-2)) {
                    post(x+i,z+j,3,4,port ? TINTED_GLASS : GLASS);
                    put(x+i,2,z+j,port ? MUD_BRICKS : CHISELED_SANDSTONE);
                    if (port && a==w) {
                        int sx = i > 0 ? 1 : -1;
                        stairTop(x+i+sx,2,z+j,MUD_BRICK_STAIRS,sx>0 ? WEST : EAST);
                        put(x+i+sx,5,z+j,SMOOTH_SANDSTONE_SLAB);
                    }
                }
                if (b==d && a<=1) post(x+i,z+j,1,a==0 ? 4 : 3,AIR);
            }
            put(x+i,h,z+j,wall ? (port ? MUD_BRICKS : TRIM) : skin);
            if (wall && (a+b)%3!=0) put(x+i,h+1,z+j,port && (a+b)%2==0 ? MUD_BRICK_SLAB : SMOOTH_SANDSTONE_SLAB);
        }
        dome(x,h+1,z,Math.min(w,d)-1,style%3==0 ? salt() : sun());
        for (int side : new int[]{-1,1}) {
            for (int k : new int[]{-1,1}) {
                int px=x+2*k, pz=z+side*(d+1);
                post(px,pz,1,h-1,port ? MUD_BRICKS : TRIM);
                if (port) {
                    put(px,h,pz,MUD_BRICK_SLAB);
                    stairTop(x+k,4,pz,MUD_BRICK_STAIRS,k>0 ? EAST : WEST);
                } else {
                    put(x+k,4,pz,SMOOTH_SANDSTONE_SLAB);
                }
                put(px,3,pz,amber());
            }
            fill(x-2,5,z+side*(d+1),x+2,5,z+side*(d+1),port ? iron() : (style%2==0 ? CLAY : RUST));
            if (port) {
                fill(x-2,6,z+side*(d+1),x+2,6,z+side*(d+1),SMOOTH_SANDSTONE_SLAB);
                // Side exterior corner buttress
                int bx = x + side * (w + 1);
                post(bx,z,1,h-2,soot());
                put(bx,h-1,z,MUD_BRICK_SLAB);
            }
            post(x+side*(w-1),z,1,2,CRATE);
            put(x+side*(w-1),3,z,port ? LANTERN : LIGHT);
        }
        // A recessed sleeping bench, low table, utility counter and patterned floor.
        fill(x-2,1,z-2,x+2,1,z+2,style%2==0 ? CYAN_CARPET : RED_CARPET);
        for (int j=-2;j<=2;j++) stair(x-w+2,1,z+j,port ? MUD_BRICK_STAIRS : ACACIA_STAIRS,WEST);
        fill(x-w+1,1,z-2,x-w+1,1,z+2,STRIPPED_ACACIA_LOG);
        fill(x-2,1,z-1,x-2,1,z+1,DARK_OAK_SLAB);
        fill(x+w-2,1,z-2,x+w-2,1,z+2,PACKED_MUD);
        put(x+w-2,2,z-2,port ? DECORATED_POT : FLOWER_POT);
        put(x+w-2,2,z+2,CAULDRON);
        put(x,h-1,z,amber());
    }

    private void stall(int x,int z,int style) {
        for (int i=-3;i<=3;i++) for (int j=-3;j<=3;j++) {
            if (Math.abs(i)==3 && Math.abs(j)==3) post(x+i,z+j,1,5,DARK_OAK_FENCE);
            put(x+i,Math.abs(i)==3 ? 4 : 5,z+j,Math.abs(j)==2 ? WHITE_WOOL : CLOTH[style%5]);
        }
        int front=x<0 ? 1 : -1;
        fill(x+2*front,1,z-2,x+2*front,1,z+2,STRIPPED_DARK_OAK_LOG);
        if (port) {
            put(x+2*front,1,z-2,BARREL);
            put(x+2*front,1,z+2,BARREL);
        }
        put(x+2*front,2,z-1,style%2==0 ? DECORATED_POT : MELON);
        put(x+2*front,2,z+1,style%2==0 ? LANTERN : PUMPKIN);
        fill(x-2*front,1,z-2,x-2*front,1,z+1,CRATE);
        put(x-2*front,2,z-2,CRATE);
        put(x-2*front,2,z+1,port ? LANTERN : LAMP);
    }

    private void spaceport() {
        for (int side : new int[]{-1,1}) {
            for (int i=0;i<3;i++) {
                house(side*(51+i%2*6),-6-i*20,8,7,6+(i+1)%3*2,i+3);
                house(side*(12+i*17),-57,6,6,6+i,2+i);
            }
            house(side*33,-39,6,7,6,3);
            house(side*34,-5,6,7,8,2);
            tower(side*31,-22,side<0 ? 28 : 16,RUST);
            vaporator(side*41,-22);
        }
        // Sunken circular berth (Docking Bay 94), with weathered blast walls, bronze ribs & terraced aprons.
        for (int x=-24;x<=24;x++) for (int j=-24;j<=24;j++) {
            double d=Math.hypot(x,j);
            if (d>24.5) continue;
            int z=j-20;
            put(x,0,z,MUD_BRICKS);
            if (d>22.5) {
                if (Math.abs(x)>4 && Math.abs(j)>3) {
                    post(x,z,1,2,(Math.abs(x)+Math.abs(j))%4==0 ? fluted() : sun());
                    put(x,1,z,soot());
                    put(x,3,z,(Math.abs(x)+Math.abs(j))%2==0 ? MUD_BRICK_SLAB : SMOOTH_SANDSTONE_SLAB);
                }
            } else {
                post(x,z,-4,0,AIR);
                boolean stripe=d>15 && d<16 || Math.abs(x)==6 && Math.abs(j)<9;
                put(x,-5,z,stripe ? YELLOW_TERRACOTTA : d>19 ? grate() : SMOOTH_STONE);
                if (d>21.3) {
                    post(x,z,-4,0,sun());
                    put(x,-4,z,soot());
                    put(x,-2,z,(Math.abs(x)+Math.abs(j))%3==0 ? fluted() : MUD_BRICKS);
                    if ((Math.abs(x)+Math.abs(j))%5==0) put(x,-3,z,amber());
                }
                if (d>15 && d<16 && (Math.abs(x)<2 || Math.abs(j)<2)) put(x,-5,z,amber());
            }
        }
        for (int s : new int[]{-1,1}) {
            for (int j=0;j<5;j++) for (int x=-4;x<=4;x++) {
                int z=-20+s*(17+j);
                post(x,z,-4,0,AIR);
                post(x,z,-4,j-5,MUD_BRICKS);
                stair(x,j-4,z,SMOOTH_SANDSTONE_STAIRS,s>0 ? SOUTH : NORTH);
            }
            for (int j=-7;j<=7;j+=7) {
                fill(s*18-1,-4,j-22,s*18+1,-3,j-19,CRATE);
                put(s*18,-2,j-22,amber());
            }
            for (int j : new int[]{-1,1}) {
                int x=s*17,z=-20+j*17;
                post(x,z,1,7,fluted());
                put(x,8,z,watch());
                put(x,9,z,iron());
                put(x,10,z,MUD_BRICK_SLAB);
            }
        }
        // Cantilevered freight crane with a hanging magnetic coupler.
        fill(20,1,-31,22,12,-29,iron());
        fill(8,12,-31,25,13,-29,YELLOW_TERRACOTTA);
        fill(19,14,-32,24,14,-28,iron());
        fill(20,15,-31,23,16,-29,GLASS);
        fill(19,17,-32,24,17,-28,RUST);
        put(21,18,-30,watch());
        for (int i=9;i<20;i+=3) put(i,13,-29,BLACK_CONCRETE);
        post(9,-30,4,11,CHAIN);
        disk(9,3,-30,1.2,iron());
    }

    // Same NBT as /fixture preview cantina. Anchor the east door at the original bounty desk.
    private void cantina(int x,int z) {
        try (var file=TownPlan.class.getResourceAsStream("/data/pinnacleofpower/structures/cantina.nbt")) {
            var root=net.minecraft.nbt.NbtIo.readCompressed(java.util.Objects.requireNonNull(file));
            var size=root.getList("size",3);
            if (size.getInt(0)!=25 || size.getInt(1)>40 || size.getInt(2)!=28)
                throw new IllegalStateException("Unexpected cantina footprint "+size);
            var palette=new java.util.ArrayList<BlockState>();
            for (var entry:root.getList("palette",10))
                palette.add(net.minecraft.nbt.NbtUtils.readBlockState(
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(),(net.minecraft.nbt.CompoundTag)entry));
            for (var entry:root.getList("blocks",10)) {
                var cell=(net.minecraft.nbt.CompoundTag)entry;
                var p=cell.getList("pos",3);
                set(x-10+p.getInt(0),p.getInt(1),z-14+p.getInt(2),palette.get(cell.getInt("state")));
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Unreadable cantina",e);
        }
    }

    private void raceway() {
        // Grandstand with three stair aisles, judges' box, and twin fabric sunshades.
        circuit();
        for (int x=-39;x<=39;x++) {
            for (int i=0;i<11;i++) {
                int z=-38-i;
                post(x,z,1,i,OCHRE);
                boolean aisle=Math.abs(x)<=2 || Math.abs(Math.abs(x)-26)<=1;
                if (aisle) stair(x,i+1,z,SMOOTH_SANDSTONE_STAIRS,NORTH);
                else put(x,i+1,z,i%4==0 ? CLAY : TRIM);
            }
            fill(x,1,-52,x,11,-49,PLASTER);
            post(x,-52,12,13,OCHRE);
            if (Math.abs(x)%9==0) {
                post(x,-51,12,21,RUST);
                post(x,-38,1,17,CHISELED_SANDSTONE);
                put(x,18,-38,LIGHT);
            }
            if (Math.abs(x)>=9 && Math.abs(x)<=36) for (int z=-51;z<=-38;z++)
                put(x,18+(-38-z)/4,z,Math.abs(x)%9<=1 ? WHITE_WOOL : x<0 ? RED_WOOL : CYAN_WOOL);
        }
        fill(-8,12,-51,8,14,-44,TRIM);
        fill(-8,15,-51,8,17,-44,GLASS);
        fill(-9,18,-52,9,18,-43,CLAY);
        dome(0,19,-47,6,OCHRE);
        fill(-9,14,-44,9,14,-42,RUST);
        for (int i=-8;i<=8;i++) {
            put(i,15,-42,i%4==0 ? LIGHT : TRIM);
            if (Math.abs(i)==7) post(i,-44,15,17,CHISELED_SANDSTONE);
        }
        for (int i=-36;i<=36;i+=9) {
            if (i==0) continue;
            fill(i-1,11,-37,i+1,17,-37,i<0 ? RED_WOOL : CYAN_WOOL);
            put(i,10,-37,WHITE_WOOL);
            put(i,14,-37,WHITE_WOOL);
        }
        for (int side : new int[]{-1,1}) {
            // Track portals and fluttering team colours.
            int x=side*44;
            tower(side*11,-9,21,side<0 ? RUST : TEAL);
            for (int j=-12;j<=12;j++) {
                int start=Math.abs(j)>=10 ? 1 : 13-Math.max(0,Math.abs(j)-5);
                fill(x-2,start,-27+j,x+2,15,-27+j,PLASTER);
                fill(x-2,15,-27+j,x+2,15,-27+j,CLAY);
                put(x-2*side,start,-27+j,LAMP);
            }
            for (int i=-9;i<=9;i+=6) {
                post(x,-27+i,16,23,DARK_OAK_FENCE);
                fill(x,20,-26+i,x,22,-23+i,side<0 ? RED_WOOL : CYAN_WOOL);
                put(x,21,-23+i,WHITE_WOOL);
            }
            for (int i=0;i<4;i++) {
                int u=side*(21+12*i);
                fill(u-4,1,-13,u+4,2,-12,TRIM);
                fill(u-4,3,-13,u+4,3,-12,SMOOTH_SANDSTONE_SLAB);
                post(u,-12,1,5,RUST);
                put(u,6,-12,LIGHT);
                fill(u-3,1,-10,u-2,2,-9,CRATE);
            }
        }
    }

    private void circuit() {
        // The oval passes through both archways, behind the stands and back to the start.
        for (int x=-72;x<=72;x++) for (int z=-68;z<=-20;z++) {
            double radius=Math.hypot(Math.max(0,Math.abs(x)-48),z+44);
            if (radius<10 || radius>24.5) continue;
            put(x,0,z,Math.abs(radius-17)<1 && Math.floorMod(x+z,8)<4 ? TRIM : OCHRE);
            if (radius<11 || radius>23) {
                put(x,0,z,CLAY);
                if (Math.abs(x)>48 || z<-52) put(x,1,z,(x+z)%7==0 ? LIGHT : SMOOTH_SANDSTONE_SLAB);
            }
            if (Math.abs(x)<=1 && z>-35) put(x,0,z,(x+z+27)%2==0 ? WHITE_TERRACOTTA : BLACK_CONCRETE);
        }
        for (int i=0;i<Circuit.PADS.length;i++) for (int side : new int[]{-1,1}) {
            for (int j=-2;j<=2;j++) for (int lane=2;lane<=5;lane++) {
                var at=Circuit.point(Circuit.PADS[i]+j,side*Integer.signum(Circuit.LANES[i])*lane);
                Block plate=side>0 ? CYAN_CONCRETE : RED_CONCRETE;
                if (j==1-Math.abs(lane-3)) plate=side>0 ? SEA_LANTERN : ORANGE_CONCRETE;
                put((int)Math.round(at.x()),0,(int)Math.round(at.z()),plate);
            }
        }
    }
}
