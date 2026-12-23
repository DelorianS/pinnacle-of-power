package com.pinnacle.pop.planet;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;

import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.Rotation.*;

/** Streets outside Dock 94. Assemble once in town coordinates, never write across chunk borders. */
final class EisleyDistricts {
    private static final int WEST_X=-110, WEST_Z=-21, EAST_X=108, EAST_Z=-97;

    static boolean freight(int x,int z) {
        return Math.hypot(x-WEST_X,z-WEST_Z)<=21 || Math.hypot(x-EAST_X,z-EAST_Z)<=21;
    }

    private record Module(TownPlan.Column[][] cells) {
        Module(String name,int rx,int rz,int cellar) {
            this(TatooineTowns.read("eisley/"+name,rx,rz,cellar));
        }
        Module(String name) { this(name,7,7,0); }

        void place(TownPlan town,int x,int z,Rotation turn) {
            for (int i=0;i<cells.length;i++) for (int j=0;j<cells[i].length;j++) {
                var column=cells[i][j];
                if (column==null) continue;
                int u=i-cells.length/2, v=j-cells[i].length/2;
                var offset=new BlockPos(u,0,v).rotate(turn);
                for (int y=column.bottom;y<=column.top;y++) {
                    var state=column.get(y,null);
                    if (state!=null) town.set(x+offset.getX(),y,z+offset.getZ(),state.rotate(turn));
                }
            }
        }
    }

    static void build(TownPlan town) {
        // The main caravan road continues through both wings. The old north exit opens onto a cross street.
        for (int side:new int[]{-1,1}) {
            road(town,side*71,8,side*150,8);
            road(town,side*72,8,side*72,-69);
            road(town,0,-69,side*148,-69);
        }
        road(town,0,-45,0,-135);
        road(town,WEST_X,-68,WEST_X,62);
        road(town,EAST_X,-126,EAST_X,8);
        road(town,77,38,145,38);
        road(town,-141,-21,-71,-21);
        road(town,70,-97,143,-97);

        var dock=new Module("freight",20,20,4);
        var tower=new Module("cistern",8,8,0);
        var market=new Module("souk",13,7,0);
        var garage=new Module("garage");
        var tea=new Module("tea");
        var lodge=new Module("lodge");
        var dye=new Module("dyehouse");
        dock.place(town,WEST_X,WEST_Z,NONE);
        dock.place(town,EAST_X,EAST_Z,NONE);

        // Western repair yards and the shaded forecourt on the freight road.
        garage.place(town,-139,-37,COUNTERCLOCKWISE_90);
        garage.place(town,-138,-7,COUNTERCLOCKWISE_90);
        lodge.place(town,-81,-34,CLOCKWISE_90);
        town.house(-81,-7,5,6,7,3);
        market.place(town,-91,-55,NONE);
        town.house(-123,-55,6,5,8,5);
        town.tower(-140,-56,19,WAXED_EXPOSED_CUT_COPPER);
        tower.place(town,-129,23,NONE);
        tea.place(town,-96,22,CLOCKWISE_180);
        dye.place(town,-79,24,CLOCKWISE_180);
        town.house(-139,46,6,6,9,2);
        lodge.place(town,-121,47,COUNTERCLOCKWISE_90);
        market.place(town,-95,49,COUNTERCLOCKWISE_90);
        town.house(-77,54,6,6,6,4);
        town.vaporator(-104,35);
        town.vaporator(-118,34);

        // Eastern dyers' lane and the cross-shaped market square.
        tower.place(town,91,-47,NONE);
        market.place(town,128,-50,CLOCKWISE_90);
        dye.place(town,140,-24,CLOCKWISE_90);
        garage.place(town,121,-18,CLOCKWISE_90);
        town.house(86,-22,7,5,8,4);
        tea.place(town,95,-3,NONE);
        lodge.place(town,135,-3,NONE);
        town.vaporator(117,-33);
        town.vaporator(114,-30);
        market.place(town,107,23,NONE);
        town.house(80,23,6,6,7,2);
        town.house(137,21,6,7,6,5);
        lodge.place(town,82,50,COUNTERCLOCKWISE_90);
        dye.place(town,103,53,CLOCKWISE_180);
        town.house(123,54,7,6,9,4);
        town.tower(140,49,16,OXIDIZED_CUT_COPPER);

        // Stagger the north quarter around the well. Keep the palace route clear down the centre.
        tower.place(town,-24,-91,NONE);
        market.place(town,28,-87,NONE);
        garage.place(town,69,-84,NONE);
        tea.place(town,54,-103,COUNTERCLOCKWISE_90);
        lodge.place(town,17,-110,COUNTERCLOCKWISE_90);
        town.house(36,-120,7,5,8,1);
        town.house(73,-118,6,6,6,2);
        garage.place(town,138,-85,CLOCKWISE_90);
        town.house(139,-111,6,6,9,5);
        town.vaporator(54,-120);
        town.vaporator(56,-124);
        market.place(town,-61,-116,CLOCKWISE_90);
        tea.place(town,-47,-84,NONE);
        lodge.place(town,-19,-117,COUNTERCLOCKWISE_90);
        town.house(-39,-117,6,6,8,2);
        town.house(-69,-86,6,7,7,4);
        dye.place(town,-92,-85,NONE);
        garage.place(town,-117,-83,NONE);
        town.house(-138,-91,6,7,9,1);
        town.house(-125,-115,6,6,7,4);
        town.house(-103,-110,7,5,6,2);
        lodge.place(town,-83,-116,CLOCKWISE_90);
        town.vaporator(-85,-100);
        town.vaporator(-89,-99);
    }

    private static void road(TownPlan town,int x,int z,int endX,int endZ) {
        int dx=Integer.signum(endX-x), dz=Integer.signum(endZ-z);
        for (int i=0;i<=Math.abs(endX-x)+Math.abs(endZ-z);i++) {
            for (int offset=-3;offset<=3;offset++) {
                int u=x+i*dx+offset*dz, v=z+i*dz+offset*dx;
                int lane=Math.abs(offset);
                if (lane==0 || lane==2 && i%7<5) continue;
                var material=lane==3 ? (i%16==3 ? PlanetRegistry.COURT_LAMP.get() : CUT_SANDSTONE)
                        : PlanetRegistry.HARDPAN.get();
                town.set(u,0,v,material.defaultBlockState());
            }
        }
    }

    private EisleyDistricts() {}
}
