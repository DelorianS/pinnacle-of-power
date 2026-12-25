package com.pinnacle.pop.client;

import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.wish.Prism;
import com.pinnacle.pop.wish.WishWire;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Hover a rarity to inspect the same finish on all three keepsakes. */
public final class WishScreen extends Screen {
    private static final int PAPER=0xFFFFF0D1, GOLD=0xFFFFCD72, ICE=0xFF85E9FF, MUTED=0xFF9BB4CE;
    private final long ticket;
    private final ItemStack[][] previews=new ItemStack[Prism.Grade.values().length][3];
    private int selected=1,age;
    private float scale;

    public WishScreen(long ticket) {
        super(Component.literal("Wish at the Temple Crystal"));
        this.ticket=ticket;
        for(var grade:Prism.Grade.values()) for(var kind:Prism.Kind.values())
            previews[grade.ordinal()][kind.ordinal()]=kind.stack(new Prism.Finish(grade,.035f,333));
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override protected void init() { scale=Math.min(1.7f,Math.min(width/438f,height/272f)); }
    @Override public void tick() { age++; }
    @Override public Component getNarrationMessage() {
        return getTitle().copy().append(". "+Prism.Kind.values()[selected].title+
                ". Left or right to choose. Enter spends one Prismatic Jedi Holocron. Escape cancels.");
    }
    private int local(double p,int size) { return (int)Math.floor((p-size*.5)/scale); }
    private static int card(int x,int y) {
        if(y< -78 || y>=26 || x< -192 || x>=192 || (x+192)%130>=124) return -1;
        return (x+192)/130;
    }
    private static boolean button(int x,int y) { return Math.abs(x)<=113 && y>=87 && y<111; }
    private void confirm() {
        Network.CH.sendToServer(new WishWire.Choice(ticket,Prism.Kind.values()[selected]));
        onClose();
    }
    @Override public boolean mouseClicked(double mx,double my,int b) {
        int x=local(mx,width),y=local(my,height);
        if (b!=0) return false;
        if (button(x,y)) { confirm(); return true; }
        int i=card(x,y);
        if (i>=0) { selected=i; return true; }
        return super.mouseClicked(mx,my,b);
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_KP_ENTER) { confirm(); return true; }
        if (key==GLFW.GLFW_KEY_LEFT || key==GLFW.GLFW_KEY_RIGHT) {
            selected=(selected+(key==GLFW.GLFW_KEY_LEFT ? 2 : 1))%3;
            return true;
        }
        return super.keyPressed(key,scan,mods);
    }

    private void label(GuiGraphics g,String s,int x,int y,int color,float zoom) {
        var ps=g.pose();
        ps.pushPose(); ps.translate(x,y,0); ps.scale(zoom,zoom,1);
        g.drawString(font,s,-font.width(s)/2,0,color,false);
        ps.popPose();
    }
    private static void star(GuiGraphics g,int x,int y,int r,int tint) {
        for(int i=1-r;i<r;i++) g.fill(x-r+Math.abs(i),y+i,x+r-Math.abs(i),y+i+1,tint);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        int x=local(mx,width),y=local(my,height);
        int grade=x>=-190 && x<190 && y>=40 && y<=68 ? (x+190)/76 : -1;
        int sample=Math.max(0,grade);
        float time=age+partial;
        g.fillGradient(0,0,width,height,0xA8071227,0xCC050811);
        var ps=g.pose();
        ps.pushPose(); ps.translate(width*.5,height*.5,0); ps.scale(scale,scale,1);
        g.fillGradient(-208,-130,208,130,0xF417273D,0xFA080D1F);
        for(int sign:new int[]{-1,1}) {
            g.fill(-208,sign*129,208,sign*129+1,0xACDAAB58);
            g.fill(sign*207,-129,sign*207+1,129,0x608396A4);
            for(int v:new int[]{-1,1}) {
                int a=sign*202,b=v*124;
                g.fill(a,b,a-sign*19,b+1,GOLD); g.fill(a,b,a+1,b-v*16,GOLD);
                star(g,a,b,2,GOLD);
            }
            g.fill(sign*92,-104,sign*170,-103,0x807F795F);
            star(g,sign*96,-104,3,GOLD);
        }
        label(g,"J E D I   T E M P L E     /     C O R U S C A N T",0,-121,GOLD,.7f);
        label(g,"Make a wish",0,-111,PAPER,1.55f);
        label(g,"Choose your gear. The crystal decides its finish, pattern and wear.",0,-91,MUTED,.86f);
        for(var k:Prism.Kind.values()) {
            int i=k.ordinal(),cx=130*(i-1);
            boolean active=i==selected,hot=card(x,y)==i;
            int tint=active?GOLD:hot?ICE:0xFF425873;
            g.fill(cx-62,-78,cx+62,26,tint);
            g.fillGradient(cx-61,-77,cx+61,25,active?0xFF254868:0xFF192A43,0xFF0C1527);
            for(int j=0;j<36;j++) {
                double a=j*Math.PI/18+time*.009;
                int dx=(int)Math.round(Math.sin(a)*30),dy=(int)Math.round(Math.cos(a)*30);
                star(g,cx+dx,-41+dy,j%9==0?2:1,j%9==0?tint:0x60648CA6);
            }
            if(active) { star(g,cx,-77,4,GOLD); star(g,cx,-77,2,0xFF152138); }
            ps.pushPose();
            ps.translate(cx,-41+Math.sin(time*.064+i)*1.55,0);
            ps.scale(3.65f,3.65f,1);
            g.renderItem(previews[sample][i],-8,-8);
            ps.popPose();
            label(g,k.title,cx,-4,active?GOLD:PAPER,1.12f);
            label(g,k.description,cx,10,MUTED,.8f);
        }
        label(g,grade<0?"FINISH ODDS    /    Hover a rarity to preview":"PREVIEW    /    "+Prism.Grade.values()[sample].name,0,31,ICE,.78f);
        for(var rarity:Prism.Grade.values()) {
            int cx=(rarity.ordinal()-2)*76, rgb=rarity.color;
            g.fill(cx-36,44,cx+36,67,(grade==rarity.ordinal()?0x48000000:0x16000000)|rgb);
            g.fill(cx-36,44,cx+36,45,0xFF000000|rgb);
            label(g,rarity.title,cx,47,0xFF000000|rgb,.82f);
            label(g,rarity.chance+"%",cx,57,PAPER,.88f);
        }
        label(g,"Lower float means less wear. All three rewards are cosmetic.",0,73,MUTED,.8f);
        g.fill(-113,87,113,111,button(x,y)?0xFFFFE5A9:GOLD);
        label(g,"Wish for "+Prism.Kind.values()[selected].title+"   •   1 Holocron",0,95,0xFF20182A,1);
        label(g,"Esc   Cancel      /      Enter   Confirm",0,116,MUTED,.76f);
        ps.popPose();
    }
}
