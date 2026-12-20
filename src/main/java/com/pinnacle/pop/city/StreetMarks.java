package com.pinnacle.pop.city;

import java.util.ArrayList;
import java.util.List;

/**
 * Where Galactic City's lower levels have been painted. Placement is a pure function of the city block, so the
 * generator can leave those bays clear and light them while the client draws the art without any saved data.
 */
public final class StreetMarks {
    /**
     * @param acrossX the wall faces along X; otherwise along Z
     * @param wall    block coordinate of the painted wall on that axis
     * @param sign    direction the wall faces
     * @param along   centre of the art on the other horizontal axis
     */
    public record Mark(boolean mural, int art, boolean acrossX, int wall, int sign,
                       double along, double bottom, double width, double height) {}

    static boolean capitol(int i, int j) { return i >= -1 && i <= 5 && Math.abs(j) <= 1; }

    static boolean portal(int i, int j) {
        return Math.hypot(i * 48 - CityColumn.PORTAL_X, j * 48 - CityColumn.PORTAL_Z) <= CityColumn.PORTAL_RADIUS + 28;
    }

    static boolean reserved(int i, int j) { return capitol(i, j) || portal(i, j); }

    static int bay(int i, int j, int face, int side) {
        return CityColumn.hash(CityColumn.hash(i,j) ^ (face*131+7), side*17+5);
    }

    /** Faces run +X, -X, +Z, -Z. Public lifts stand against the +X face outside the civic precinct. */
    static boolean lift(int i, int j, int face) { return face == 0 && !capitol(i,j); }

    static boolean painted(int i, int j, int face, int side) {
        return !lift(i,j,face) && (bay(i,j,face,side) & 7) < 5;
    }

    /** Every mark belonging to one 48 block city lot and the two gates on its far corner. */
    public static List<Mark> at(int i, int j) {
        if (portal(i, j)) return List.of();
        var out = new ArrayList<Mark>();
        for (int face=0; face<4; face++) {
            boolean acrossX = face < 2;
            int sign = face%2 == 0 ? 1 : -1;
            int wall = (acrossX ? i : j)*48, along = (acrossX ? j : i)*48;
            for (int side=-1; side<=1; side+=2) {
                int h = bay(i,j,face,side);
                // Bays lie between the pilasters at 0 and 6. Block centres shift the negative side by one.
                if (painted(i,j,face,side))
                    out.add(mural(h>>3,acrossX,wall+19*sign,sign,along+(side>0 ? 3.5 : -2.5),-56.75,5));
                if ((h>>6)%3 != 0)
                    out.add(tag(h>>8,acrossX,wall+19*sign,sign,along+(side>0 ? 8.5 : -7.5),-55.9+(h>>12 & 3)*.2,2.8));
                if ((h>>10 & 1) == 0)
                    out.add(mural(h>>15,acrossX,wall+19*sign,sign,along+(side>0 ? 3.5 : -2.5),-49.5,5));
                if (!capitol(i,j) && !lift(i,j,face) && (h>>13 & 1) == 0)
                    out.add(tag(h>>17,acrossX,wall+18*sign,sign,along+(side>0 ? 3 : -2),-13.7,3.6));
            }
        }
        // Gate walls close each street at the crossings. Both sides are too good to leave bare.
        for (int road=0; road<2; road++) for (int side=-1; side<=1; side+=2) {
            boolean acrossX = road == 1;
            int h = CityColumn.hash(i*2+road+4001, j*2+side);
            int wall = (acrossX ? i : j)*48, along = (acrossX ? j : i)*48;
            double middle = along+24.5;
            if ((h & 7) < 6) out.add(mural(h>>3,acrossX,wall+20*side,-side,middle,-56.8,6.2));
            if ((h>>9 & 3) != 0) out.add(tag(h>>11,acrossX,wall+21*side,side,middle+((h>>16)%5-2)*.2,-56,3.4));
        }
        // Station fronts and the opened gate walls no longer carry the old street murals.
        if (j==0 && i>=-1 && i<=4)
            out.removeIf(m -> m.bottom < -51 && (m.acrossX ? m.along>19 && m.wall>=-9 && m.wall<=201
                    : m.wall>=17 && m.along>=-9 && m.along<=201));
        return out;
    }

    private static Mark mural(int art, boolean acrossX, int wall, int sign, double along, double y, double width) {
        return new Mark(true,art%8,acrossX,wall,sign,along,y,width,width*.8);
    }

    private static Mark tag(int art, boolean acrossX, int wall, int sign, double along, double y, double width) {
        return new Mark(false,art%12,acrossX,wall,sign,along,y,width,width*2/3);
    }

    private StreetMarks() {}
}
