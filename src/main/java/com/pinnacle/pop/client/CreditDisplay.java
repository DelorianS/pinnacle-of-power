package com.pinnacle.pop.client;

import net.minecraft.client.gui.GuiGraphics;

/** Fixed-pitch, clipped-corner numerals for the account readout. */
final class CreditDisplay {
    private static final int GOLD = 0xFFFFCE70;
    // Top, upper right, lower right, base, lower left, upper left, waist.
    private static final int[] SEGMENTS = {63, 6, 91, 79, 102, 109, 125, 7, 127, 111};

    static int width(int credits) {
        int digits = Integer.toString(credits).length();
        return 15 + digits * 9 + (digits - 1) / 3 * 4;
    }

    static void draw(GuiGraphics g, int x, int y, int credits) {
        String value = Integer.toString(credits);
        // A cut coin with two projecting rails. The same mark signs each price.
        g.fill(x+2,y+1,x+11,y+3,GOLD);
        g.fill(x,y+3,x+3,y+8,GOLD);
        g.fill(x+2,y+8,x+11,y+10,GOLD);
        g.fill(x+5,y,x+6,y+11,GOLD);
        g.fill(x+8,y,x+9,y+11,GOLD);
        x+=17;
        for (int i=0; i<value.length(); i++,x+=9) {
            if (i>0 && (value.length()-i)%3==0) {
                g.fill(x,y+9,x+2,y+11,0xFFBE9055);
                g.fill(x-1,y+11,x+1,y+12,0xFFBE9055);
                x+=4;
            }
            int digit = value.charAt(i)-'0', mask = SEGMENTS[digit];
            int top = 0xFFFFE8AD, base = 0xFFFFBD58;
            if (digit==1) {
                g.fill(x+3,y,x+5,y+11,GOLD);
                g.fill(x+1,y+1,x+3,y+3,top);
                g.fill(x+1,y+9,x+7,y+11,base);
                continue;
            }
            if ((mask&1)!=0) g.fill(x+1,y,x+6,y+2,top);
            if ((mask&2)!=0) g.fill(x+5,y+(digit==4?0:1),x+7,y+5,top);
            if ((mask&4)!=0) g.fill(x+5,y+5,x+7,y+((mask&8)==0?11:10),GOLD);
            if ((mask&8)!=0) g.fill(x+1,y+9,x+6,y+11,base);
            if ((mask&16)!=0) g.fill(x,y+5,x+2,y+10,GOLD);
            if ((mask&32)!=0) g.fill(x,y+(digit==4?0:1),x+2,y+5,top);
            if ((mask&64)!=0) g.fill(x+1,y+5,x+6,y+6,GOLD);
        }
    }

    static void mark(GuiGraphics g, int x, int y, int color) {
        g.fill(x,y+1,x+1,y+6,color);
        g.fill(x+1,y,x+6,y+1,color);
        g.fill(x+1,y+6,x+6,y+7,color);
        g.fill(x+2,y-1,x+3,y+8,color);
        g.fill(x+4,y-1,x+5,y+8,color);
    }

    private CreditDisplay() {}
}
