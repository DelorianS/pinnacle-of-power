package com.pinnacle.pop.fleet;

import com.pinnacle.pop.city.HolotableBlock;
import com.pinnacle.pop.city.SlopeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import java.util.List;
import static net.minecraft.world.level.block.Blocks.*;

/** Local z runs from the drive room at -100 to the observation blister at 399. */
final class ShipInterior {
    static final List<BlockPos> POSTS=List.of(
        at(-7,14,-77),at(7,14,-77),at(3,14,-62),at(-6,14,-34),at(6,14,-34),
        at(6,1,112),at(-6,1,112),at(3,1,139),at(-8,1,166),at(8,1,166),
        at(-7,1,202),at(7,1,202),at(3,1,224),at(-8,1,248),at(8,1,248),
        at(-4,1,281),at(4,1,281),at(3,1,313),at(-4,1,338),at(4,1,338),
        at(3,1,382),at(-3,1,382));
    static final List<BlockPos> STOPS=List.of(at(4,14,-56),at(4,14,-5),at(4,1,82),
            at(4,1,135),at(4,1,223),at(4,1,309),at(4,1,367));
    static final String[] NAMES={"Engineering","Bridge","Hangars","Tactical","Crew quarters","Conservatory","Observation"};
    static final String[] DUTIES={"Drive watch","Drive watch","Systems","Signals","Signals","Operations","Operations",
            "Traffic","Cargo","Cargo","Medical","Medical","Quartermaster","Watch","Watch","Galley","Galley","Life support",
            "Survey","Survey","Lookout","Lookout"};
    private final Block hull=FlightDeck.panel("titanium_panel"), dark=FlightDeck.panel("dark_panel"),
            ice=FlightDeck.panel("ice_windows"), heat=FlightDeck.panel("amber_windows"), gold=FlightDeck.panel("gold_panel");
    private final Block titanium=FlightDeck.panel("titanium_slope"), carbon=FlightDeck.panel("carbon_slope");
    private final Block holoConsole=FlightDeck.panel("holotable_console"), holoEmitter=FlightDeck.panel("holotable_emitter"),
            holoDeck=FlightDeck.panel("holotable_deck");
    private static final Block RED=RED_CONCRETE, DEEP=BLACK_CONCRETE, LIGHT=SEA_LANTERN;
    private final ServerLevel level;
    private final BlockPos origin;
    private final BlockPos.MutableBlockPos cursor=new BlockPos.MutableBlockPos();
    private static BlockPos at(int x,int y,int z){return new BlockPos(x,y,z);}
    ShipInterior(ServerLevel level,BlockPos origin){this.level=level;this.origin=origin;}

    private void set(int x,int y,int z,BlockState state){
        level.setBlock(cursor.setWithOffset(origin,x,y,z),state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
    }
    private void p(int x,int y,int z,Block b){set(x,y,z,b.defaultBlockState());}
    private void box(int x,int y,int z,int X,int Y,int Z,Block b){
        for(int a=Math.min(x,X);a<=Math.max(x,X);a++) for(int k=z;k<=Z;k++)
            for(int j=y;j<=Y;j++) p(a,j,k,b);
    }
    private void bevel(int x,int y,int z,int sign,boolean ceiling){
        set(x,y,z,SlopeBlock.state(ceiling?titanium:carbon,sign>0?Direction.EAST:Direction.WEST,ceiling));
    }
    void build(){
        passage(-100,-10,13,heat);
        hall(-79,19,18,13,16,heat);
        hall(-35,14,13,13,9,ice);
        passage(87,399,0,ice);
        hall(112,17,16,0,12,ice);
        hall(166,19,17,0,11,heat);
        hall(202,11,11,0,8,ice);
        hall(248,15,17,0,8,heat);
        hall(281,13,12,0,8,heat);
        hall(317,13,13,0,12,ice);
        hall(343,10,10,0,9,ice);
        hall(383,11,16,0,10,ice);
        // Seal the stern and frame the bow viewport.
        box(-6,14,-100,6,19,-100,dark);
        box(-9,2,399,9,8,399,BARRIER);
        box(-9,1,399,9,1,399,ice);
        box(-9,9,399,9,9,399,ice);
        for(int x=-8;x<=8;x+=4)box(x,2,399,x,8,399,dark);
        for(int s:new int[]{-1,1}){
            reactor(s);
            signals(s);
            logistics(s);
            infirmary(s);
            bunks(s);
            galley(s);
            garden(s);
            survey(s);
            bridge(s);
        }
        // Sunken projector plinths and a clear route around each.
        projector(0,13,-35,3);
        projector(0,0,112,5);
        projector(0,0,343,3);
        for(int i=0;i<STOPS.size();i++){
            BlockPos pos=STOPS.get(i);
            int y=pos.getY(),z=pos.getZ();
            box(4,y,z-1,4,y+2,z+1,dark);
            box(4,y+1,z,4,y+2,z,ice);
            p(4,y,z,LIGHT);
            box(3,y-1,z-1,3,y-1,z+1,gold);
            for(int k=-1;k<=1;k++)p(4,y+3,z+k,k==0?LIGHT:gold);
        }
        // The original aft window and forward blast shield become pressure doors.
        box(-2,14,-10,2,18,-9,AIR);
        box(-2,1,86,2,5,87,AIR);
        box(-2,0,87,2,0,87,dark);
    }

    private void passage(int from,int to,int floor,Block signal){
        for(int z=from;z<=to;z++){
            int t=Math.floorMod(z,9);
            for(int x=-6;x<=6;x++){
                int a=Math.abs(x);
                p(x,floor,z,a==3?(t==0?LIGHT:RED):a<=2?POLISHED_DEEPSLATE:dark);
                p(x,floor+7,z,a==2 && t<6?LIGHT:a<2?DEEP:dark);
            }
            for(int s:new int[]{-1,1}){
                int x=s*6;
                box(x,floor+1,z,x,floor+6,z,hull);
                p(x,floor+2,z,t<3?signal:dark);
                if(t==0){
                    box(s*5,floor+1,z,s*5,floor+6,z,dark);
                    box(s*5,floor+2,z,s*5,floor+4,z,LIGHT);
                    p(s*4,floor+6,z,dark);
                    bevel(s*4,floor+5,z,s,true);
                    bevel(s*3,floor+6,z,s,true);
                }
                bevel(s*5,floor+1,z,s,false);
                if(t!=0) bevel(s*5,floor+6,z,s,true);
                if(t>=4 && t<=6) p(s*(6-t),floor,z,t==6?LIGHT:hull);
            }
        }
    }

    private void hall(int center,int w,int r,int y,int height,Block signal){
        // Cut away passage ribs and ceiling before constructing each vaulted compartment.
        box(-6,y+1,center-r+1,6,y+7,center+r-1,AIR);
        for(int z=center-r;z<=center+r;z++){
            int d=Math.abs(z-center);
            boolean arch=d%6==0;
            for(int x=-w;x<=w;x++){
                int a=Math.abs(x);
                Block floor=a==w-3||a==3?(d%5==0?LIGHT:RED):a%6==0||d%6==0?dark:hull;
                p(x,y,z,floor);
                p(x,y+height,z,arch?DEEP:a==4||a==w-3?LIGHT:dark);
                if(d==r || a==w){
                    if(d==r && a<=2 && z!=399) {
                        box(x,y+1,z,x,y+5,z,AIR);
                        box(x,y+6,z,x,y+height-1,z,dark);
                        p(x,y+6,z,signal);
                    } else {
                        box(x,y+1,z,x,y+height-1,z,dark);
                        box(x,y+2,z,x,y+4,z,a==w && d%6<4?signal:hull);
                        p(x,y+5,z,RED);
                        if(d==r && a>3 && height>=9){
                            // Slotted exhaust panels above the pressure doors.
                            p(x,y+height-2,z,a%4==0?gold:DEEP);
                            if(a%4==0)box(x,y+6,z,x,y+height-3,z,DEEP);
                            if(a%4==1)p(x,y+6,z,signal);
                        }
                        if(a==3 && d==r)box(x,y+1,z,x,y+5,z,LIGHT);
                    }
                }
            }
            for(int s:new int[]{1,-1}){
                if(arch){
                    box(s*(w-1),y+1,z,s*(w-1),y+height-1,z,DEEP);
                    box(s*(w-1),y+2,z,s*(w-1),y+height-3,z,LIGHT);
                    for(int i=2;i<=4;i++){
                        int x=s*(w-i);
                        box(x,y+height-5+i,z,x,y+height-1,z,hull);
                        bevel(x,y+height-6+i,z,s,true);
                    }
                    box(-w+4,y+height-1,z,w-4,y+height-1,z,dark);
                } else if(d<r) {
                    bevel(s*(w-1),y+height-1,z,s,true);
                    bevel(s*(w-1),y+1,z,s,false);
                }
                if(d==r && z!=399) bevel(s*2,y+5,z,s,true);
            }
        }
    }

    private void projector(int cx,int floor,int cz,int r){
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            double d=Math.hypot(x,z);
            if(d>r+.2)continue;
            p(cx+x,floor+2,cz+z,AIR);
            if(d<1.6) p(cx+x,floor+1,cz+z,holoEmitter);
            else if(d>r-.85){
                Direction facing=Math.abs(x)>=Math.abs(z)?(x>0?Direction.EAST:Direction.WEST):(z>0?Direction.SOUTH:Direction.NORTH);
                boolean corner=d>r||(Math.abs(Math.abs(x)-Math.abs(z))<=1&&Math.abs(x)>=r-1);
                set(cx+x,floor+1,cz+z,HolotableBlock.state(holoConsole,facing,corner));
            } else {
                p(cx+x,floor+1,cz+z,holoDeck);
            }
        }
    }
    private void reactor(int s){
        int x=s*10;
        for(int y=14;y<29;y++){
            int r=y%4==0?5:4;
            for(int i=-r;i<=r;i++)for(int k=-r;k<=r;k++){
                double d=Math.hypot(i,k);
                if(d<=2)p(x+i,y,-82+k,y%4==2?LIGHT:ice);
                else if(d>=r-1 && d<r)p(x+i,y,-82+k,r==5?dark:CYAN_STAINED_GLASS);
            }
        }
        for(int i=0;i<3;i++) {
            int a=s*(8+3*i);
            box(a,23,-97,a+1,24,-84,i==1?gold:CUT_COPPER);
            box(a,18,-95,a+1,19,-86,DEEP);
        }
        for(int k=-92;k<=-67;k+=5) {
            box(s*16,14,k,s*17,15,k+2,dark);
            box(s*17,16,k,s*17,16,k+2,heat);
        }
        box(s*5,14,-70,s*14,14,-69,dark);
        box(s*5,15,-70,s*14,15,-70,ice);
    }
    private void signals(int s){
        for(int z=-44;z<=-26;z+=6){
            box(s*9,14,z,s*12,19,z+2,dark);
            box(s*9,15,z,s*9,18,z+2,ice);
            box(s*8,14,z,s*8,14,z+2,DEEP);
            for(int i=0;i<3;i++) bevel(s*8,15,z+i,s,false);
            box(s*9,17,z+1,s*9,17,z+1,heat);
        }
        for(int z=102;z<=122;z+=5){
            box(s*10,2,z,s*14,2,z+1,AIR);
            for(int x=Math.min(s*10,s*14);x<=Math.max(s*10,s*14);x++){
                set(x,1,z,HolotableBlock.state(holoConsole,Direction.NORTH,Math.abs(x)==14));
                p(x,1,z+1,holoDeck);
            }
            p(s*12,1,z-1,POLISHED_DEEPSLATE_SLAB);
            box(s*15,2,z,s*15,4,z+2,z==112?heat:ice);
        }
    }
    private void logistics(int s){
        for(int j=0;j<3;j++)for(int k=0;k<4;k++){
            int x=s*(6+j*5),z=152+k*8,h=2+Math.floorMod(k*7+j*3,5);
            if(k==2 && j==0)continue;
            box(x,1,z,x+s*2,h,z+3,j==1?CUT_COPPER:dark);
            box(x,h,z,x+s*2,h,z+3,hull);
            box(x,1,z+1,x,h,z+1,gold);
            p(x,2,z+2,heat);
        }
        box(s*4,8,151,s*5,9,181,gold);
        box(s*4,4,163,s*4,7,163,CHAIN);
        p(s*4,3,163,SHROOMLIGHT);
    }
    private void infirmary(int s){
        for(int z=194;z<213;z+=5){
            box(s*5,1,z,s*9,1,z+1,SMOOTH_QUARTZ);
            box(s*6,2,z,s*8,2,z+1,LIGHT_BLUE_CARPET);
            box(s*9,2,z,s*9,3,z+1,ice);
            box(s*6,2,z-1,s*6,5,z-1,hull);
            box(s*6,5,z,s*6,5,z+1,LIGHT);
        }
        box(s*5,4,192,s*9,4,192,RED);
        box(s*7,2,192,s*7,6,192,RED);
    }
    private void bunks(int s){
        for(int z=234;z<262;z+=5){
            for(int y:new int[]{1,4}){
                box(s*10,y,z,s*13,y,z+2,dark);
                box(s*10,y+1,z,s*12,y+1,z+1,GRAY_CARPET);
                box(s*13,y+1,z,s*13,y+1,z+1,WHITE_CARPET);
                box(s*10,y,z+3,s*13,y+2,z+3,hull);
                p(s*10,y+1,z+3,ice);
            }
            box(s*5,1,z,s*6,3,z+1,dark);
            p(s*5,2,z,RED);
        }
    }
    private void galley(int s){
        for(int z=272;z<=288;z+=5){
            for(int x=5;x<=10;x++){
                p(s*x,1,z,SMOOTH_QUARTZ);
                p(s*x,1,z-1,POLISHED_DEEPSLATE_SLAB);
                p(s*x,1,z+1,POLISHED_DEEPSLATE_SLAB);
                if(x%3==0)p(s*x,2,z,GRAY_CARPET);
            }
        }
        box(4*s,1,291,11*s,1,291,dark);
        box(4*s,2,292,11*s,3,292,heat);
    }
    private void garden(int s){
        for(int z=308;z<327;z+=7){
            int x=s*8;
            box(x-2,1,z-2,x+2,1,z+2,SMOOTH_QUARTZ);
            for(int side:new int[]{-1,1}) for(int i=-1;i<=1;i++){
                bevel(x+side*2,2,z+i,-side,false);
                set(x+i,2,z+side*2,SlopeBlock.state(titanium,side>0?Direction.NORTH:Direction.SOUTH,false));
            }
            box(x-1,2,z-1,x+1,2,z+1,MOSS_BLOCK);
            box(x,3,z,x,7,z,STRIPPED_DARK_OAK_LOG);
            for(int i=-3;i<=3;i++)for(int k=-3;k<=3;k++)for(int y=5;y<=9;y++)
                if(i*i+k*k+(y-7)*(y-7)*2<11 && (i!=0||k!=0||y>7))
                    set(x+i,y,z+k,CHERRY_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT,true));
            p(x,5,z-2,SHROOMLIGHT);
        }
    }
    private void survey(int s){
        box(5*s,2,336,8*s,2,350,AIR);
        Direction deskFace=s>0?Direction.WEST:Direction.EAST;
        for(int z=336;z<=350;z++){
            set(5*s,1,z,HolotableBlock.state(holoConsole,deskFace,z==336||z==350));
            for(int k=6;k<=7;k++) p(k*s,1,z,holoDeck);
            p(8*s,1,z,z%4==0?holoEmitter:holoDeck);
        }
        for(int x=2;x<=8;x++){
            p(s*x,1,394,dark);p(s*x,2,395,ice);
            set(s*x,2,394,SlopeBlock.state(carbon,Direction.SOUTH,false));
            box(s*x,9,398,s*x,9,398,LIGHT);
        }
        for(int z=371;z<395;z+=5){
            box(s*7,2,z,s*11,6,z+3,LIGHT_BLUE_STAINED_GLASS);
            box(s*6,1,z,s*6,1,z+3,dark);
        }
    }
    private void bridge(int s){
        box(s*2,15,6,s*2,16,6,dark);
        p(s*2,16,5,heat);
        p(s,15,5,ice);
        for(int x=3;x<=11;x++){
            p(x*s,19,9,x%3==0?LIGHT:dark);
            p(x*s,20,9,x%3==0?dark:RED);
        }
        box(s*4,15,8,s*4,18,8,dark);
        box(s*4,16,7,s*4,17,7,ice);
        for(int z=-7;z<5;z++){
            p(s*2,13,z,z%4==0?LIGHT:dark);
            p(s*3,13,z,RED);
        }
        for(int x=5;x<=15;x++)p(s*x,13,3,x%3==0?LIGHT:gold);
        for(int z=21;z<=81;z+=5){
            p(s*2,0,z,ice);
            p(s,0,z+1,hull);
            p(0,0,z+2,LIGHT);
        }
    }
}
