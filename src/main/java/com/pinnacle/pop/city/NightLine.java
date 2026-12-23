package com.pinnacle.pop.city;

import com.pinnacle.pop.life.Species;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Station centres lie under successive 48-block city lots. Local y=0 is the street surface. */
public final class NightLine {
    public enum Stop {
        RELAY("Coil & Coupler","Workshop", Species.RODIAN_MECHANIC),
        CANOPY("Rootlight","Hydroponics", Species.ITHORIAN_BOTANIST),
        CENTRAL("Skyport Central","Public lift", null),
        DINER("Dexter's Diner","Hot meals", Species.AQUALISH_STEVEDORE),
        ORBIT("Violet Orbit","Curios", Species.DUROS_PILOT);

        public final String name, trade;
        public final Species vendor;
        Stop(String name, String trade, Species vendor) {
            this.name = name;
            this.trade = trade;
            this.vendor = vendor;
        }
        public int x() { return 48 * ordinal(); }
    }

    public static final Stop[] STOPS = Stop.values();
    public static final int FLOOR = -58;
    static final int FIRST = -9, LAST = 201;
    public static Stop shop(Player p) {
        if (!p.level().dimension().location().equals(Coruscant.CITY) || Math.abs(p.getY()+57)>4
                || p.getZ()<4 || p.getZ()>=18) return null;
        for (var stop : STOPS)
            if (stop.vendor!=null && Math.abs(p.getX()-stop.x()-.5)<9) return stop;
        return null;
    }

    // Lazy immutable palette. Both terrain workers and old-world upgrades use the same exported templates.
    private static final class Rooms {
        static final BlockState[][][][] ALL = java.util.Arrays.stream(STOPS).map(Rooms::read).toArray(BlockState[][][][]::new);
        static BlockState[][][] read(Stop stop) {
            return Underworld.read("night_line/"+stop.name().toLowerCase(java.util.Locale.ROOT),19,16,8);
        }
    }

    static boolean contains(int x,int z) {
        return x>=FIRST && x<=LAST && z>=4 && z<=27 && (z>=20 || Math.abs(Math.floorMod(x+24,48)-24)<=9);
    }

    /** Original storefronts are still needed to recognize untouched saves. */
    static void legacy(BlockState[] column,int x,int z) {
        if (!contains(x,z)) return;
        int station=(x+24)/48, dx=Math.abs(x-station*48), base=FLOOR-CityColumn.MIN;
        if (z<20) {
            var room=Rooms.ALL[station][x-station*48+9][z-4];
            System.arraycopy(room,0,column,base,room.length);
            return;
        }
        if (dx<=1 && station==2 && z>=26) return; // existing turbolift
        boolean track=z==21 || z==24;
        boolean edge=z==20 || z==25;
        for (int i=1;i<=5;i++) column[base+i]=Blocks.AIR.defaultBlockState();
        column[base] = (track ? x%6==0 ? Coruscant.DECK_LIGHT : Coruscant.TITANIUM :
                edge && dx<=8 ? dx<=1 ? Coruscant.CYAN : Coruscant.GOLD : Coruscant.DARK).get().defaultBlockState();
        if (dx<=8 || x%8==0) {
            column[base+6]=(edge ? Coruscant.GOLD : track && dx%3==0 ? Coruscant.DECK_LIGHT : Coruscant.DARK).get().defaultBlockState();
            if (z==27 && dx==8) for (int i=1;i<=5;i++)
                column[base+i]=(i==4 ? Coruscant.CYAN : Coruscant.TITANIUM).get().defaultBlockState();
        }
        if (dx<=5 && z==26) {
            column[base+5]=Coruscant.DARK.get().defaultBlockState();
            column[base+6]=Coruscant.ICE.get().defaultBlockState();
        }
    }

    private NightLine() {}
}
