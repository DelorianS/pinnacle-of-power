package vale;

import static vale.LightGrid.*;

/** Exercise the actual client flood without OpenGL or a running game. */
public final class GridCheck {
    public static void main(String[] args) {
        LightGrid grid = new LightGrid();
        int start = SIZE/2 + SLICE/2 + W/2;
        grid.clear();
        grid.put(start, 0xf00);
        grid.put(start+1, 0);
        grid.put(start+2, 0x00f);
        grid.put(start+4, 0);
        grid.spread();
        expect(grid, start+1, 0xd0d); // two sources, equal distance
        expect(grid, start+4, 0);     // sealed wall

        grid.clear();
        grid.put(start, 0x0f0);
        for (int offset : new int[]{W,W+1,W+2,2}) grid.put(start+offset, 0);
        grid.spread();
        expect(grid, start+2, 0x070); // four steps around the corner

        grid.clear();
        grid.put(start, 0xf00);
        grid.resetQueue(); // cached frame
        grid.clear();
        grid.put(start, 0x00f);
        for (int i=1; i<=8; i++) grid.put(start+i*SLICE, 0);
        grid.spread();
        expect(grid, start+SLICE, 0x00d);
        expect(grid, start+8*SLICE, 0);
    }

    private static void expect(LightGrid grid, int i, int value) {
        if (grid.rgb[i] != value) throw new AssertionError(grid.rgb[i] + " != " + value);
    }
}
