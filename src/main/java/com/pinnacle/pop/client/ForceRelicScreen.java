package com.pinnacle.pop.client;

import com.pinnacle.pop.relic.ForceRelic;
import com.pinnacle.pop.relic.RelicWire.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import static com.pinnacle.pop.relic.ForceRelic.*;

/** One page keeps the equipped set, collection and the cost of the selected swap in view. */
public final class ForceRelicScreen extends DatapadPage {
    private static final int ICE=0xFF8CEBFE,GOLD=0xFFFFCC7A,PAPER=0xFFE3F5FF,DIM=0xFF97B8CD,
            LINE=0xFF28516B,FOCUS=0xFFD5A5FF;
    private Page page;
    private ForceRelic selected=WELL;
    private int x,y,w,h,pitch,grid,top,detail;
    private Button equip,imprint;
    private String message="";
    private boolean waiting,mouseMode;

    private ForceRelicScreen(Page page) {
        super(Component.literal("Force Relics"));
        this.page=page;
        for (var r:ALL) if (r.in(page.equipped())) { selected=r;break; }
    }
    public static void accept(Page page) {
        var mc=Minecraft.getInstance();
        if (mc.player==null) return;
        if (mc.screen instanceof ForceRelicScreen s) {
            s.page=page;
            s.waiting=false;
            s.message=page.notice();
            s.controls();
        } else if (page.open()) mc.setScreen(new ForceRelicScreen(page));
    }
    @Override public boolean isPauseScreen() { return false; }

    @Override protected void init() {
        w=Math.min(494,width-12);
        h=Math.min(320,height-8);
        x=(width-w)/2;
        y=(height-h)/2;
        pitch=Math.min((w-30)/12,(h-132)/5);
        top=y+38;
        grid=x+w-8-7*pitch;
        detail=top+5*pitch+6;
        equip=button(x+8,86,()->change(Action.EQUIP));
        imprint=button(x+99,109,()->change(Action.IMPRINT));
        button(x+w-68,60,this::onClose).setMessage(Component.literal(fromDatapad()?"Back":"Close"));
        controls();
    }
    private Button button(int left,int width,Runnable click) {
        return addRenderableWidget(Button.builder(Component.empty(),b->click.run())
                .bounds(left,y+h-24,width,18).build(HoloButton::new));
    }
    private void controls() {
        boolean gear=selected.in(page.equipped()),echo=selected.in(page.imprints());
        equip.setMessage(Component.literal(gear?"Unequip":echo?"Move to slot":"Equip"));
        imprint.setMessage(Component.literal(echo?"Release imprint":"Imprint   •   "+selected.cost+" Focus"));
        equip.active=!waiting && selected.in(page.owned()) && (gear || Integer.bitCount(page.equipped())<slots(page.level()));
        imprint.active=!waiting && page.wins()[selected.ordinal()]==4 &&
                (echo || spent(page.imprints())+selected.cost<=focus(page.level()));
    }
    private void change(Action action) {
        if (waiting || !(action==Action.EQUIP?equip:imprint).active) return;
        waiting=true;
        controls();
        new Change(action,selected,page.revision()).send();
    }
    private void select(ForceRelic relic) {
        selected=relic;
        message="";
        controls();
    }
    private ForceRelic slot(int index) {
        for (var r:ALL) if (r.in(page.equipped()) && index--==0) return r;
        return null;
    }
    private int rack() { return x+(grid-x-5*pitch)/2; }
    private static boolean inside(double mx,double my,int x,int y,int w,int h) {
        return mx>=x && my>=y && mx<x+w && my<y+h;
    }
    private ForceRelic at(double mx,double my) {
        if (inside(mx,my,grid,top,pitch*7,pitch*5)) {
            int index=(int)(mx-grid)/pitch+7*((int)(my-top)/pitch);
            return index<ALL.length?ALL[index]:null;
        }
        if (inside(mx,my,rack(),top,pitch*5,pitch*3))
            return slot((int)(mx-rack())/pitch+5*((int)(my-top)/pitch));
        return null;
    }
    @Override public boolean mouseClicked(double mx,double my,int b) {
        var r=at(mx,my);
        if (r==null) return super.mouseClicked(mx,my,b);
        select(r);
        if (b==1) change(Action.EQUIP);
        return true;
    }
    @Override public void mouseMoved(double mx,double my) { mouseMode=true; }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        mouseMode=false;
        int shift=switch(key) {
            case GLFW.GLFW_KEY_LEFT -> -1;
            case GLFW.GLFW_KEY_RIGHT -> 1;
            case GLFW.GLFW_KEY_UP -> -7;
            case GLFW.GLFW_KEY_DOWN -> 7;
            default -> 0;
        };
        if (shift!=0) { select(ALL[Math.floorMod(selected.ordinal()+shift,ALL.length)]);return true; }
        if (key==GLFW.GLFW_KEY_E || key==GLFW.GLFW_KEY_I) {
            change(key==GLFW.GLFW_KEY_E?Action.EQUIP:Action.IMPRINT);return true;
        }
        return super.keyPressed(key,scan,mods);
    }

    // Six emblems in six different settings. Small facets stay snapped to the GUI pixel grid.
    private static void seal(GuiGraphics g,ForceRelic r,int cx,int cy,int color,int size) {
        int style=r.ordinal()/6;
        int unit=size>=34?2:1;
        for (int j=-7;j<=7;j++) for (int i=-7;i<=7;i++) {
            int a=Math.abs(i),b=Math.abs(j),d=a+b;
            boolean frame=switch(style) {
                case 0 -> d==7;
                case 1 -> a==6 && b<=3 || b==6 && a<=3 || d==9 && a<=6 && b<=6;
                case 2 -> a==6 && b<=5 || b==6 && a<=2 || d==7 && a<=2;
                case 5 -> a==6 && b<=4 || a==4 && b<=2 || b==6 && a<=1;
                case 4 -> a*a+b*b>=35 && a*a+b*b<=48 || d==7 && a*b==0;
                default -> (d==7 || d==6) && a!=0 && b!=0 || a==0 && b==7;
            };
            boolean core=switch(r.ordinal()%6) {
                case 0 -> a*a+b*b<=5 || d==4 && a*b==0;
                case 1 -> b<=3 && (a==3 && j<=1 || j== -3 && a<=3 || j>=1 && a+j==4);
                case 2 -> j<=2 && j>=-2 && (a==j+2 || a==0) || j==3 && a==0;
                case 3 -> i+j==0 && a<=4 || i-j== -2 && a<=3 && b<=3;
                case 4 -> a<=3 && (j==a-3 || j==a || j==a+3 && a<=1);
                default -> d==3 || a==0 && b<=4 || b==0 && a<=1;
            };
            if (frame || core) g.fill(cx+i*unit,cy+j*unit,cx+(i+1)*unit,cy+(j+1)*unit,
                    core?color:(color&0xFFFFFF)|0xAB000000);
        }
    }
    private void tile(GuiGraphics g,int left,int at,ForceRelic r,boolean open,boolean hover) {
        int right=left+pitch-1,bottom=at+pitch-1;
        boolean chosen=r==selected;
        int edge=chosen?GOLD:hover?ICE:open?LINE:0xFF142D40;
        g.fill(left,at,right,bottom,edge);
        g.fillGradient(left+1,at+1,right-1,bottom-1,chosen?0xFF39404A:hover?0xFF225174:0xFF112C42,0xFF08121F);
        if (r==null) {
            g.drawCenteredString(font,open?"+":"·",left+pitch/2,at+pitch/2-4,open?ICE:0xFF496074);
            return;
        }
        seal(g,r,left+(pitch-1)/2,at+(pitch-1)/2,open?r.stat.color:0xFF425567,pitch);
        if (r.in(page.equipped()) || r.in(page.imprints()))
            g.fill(left+2,bottom-3,right-2,bottom-1,r.in(page.imprints())?FOCUS:ICE);
        if (page.wins()[r.ordinal()]==4) g.fill(right-5,at+2,right-2,at+5,GOLD);
    }
    private void right(GuiGraphics g,String label,int end,int at,int color) {
        g.drawString(font,label,end-font.width(label),at,color);
    }
    private String advice() {
        if (!message.isEmpty()) return message;
        if (!selected.in(page.owned())) return selected.source();
        if (selected.in(page.imprints())) return "Imprinted   •   Passive only. Equip for the stat bonus.";
        int wins=page.wins()[selected.ordinal()];
        if (wins<4) return "Mastery  "+wins+"/4   •   Defeat hostiles while equipped to imprint.";
        if (!imprint.active && !waiting) return "Mastered   •   Release another imprint for more Focus.";
        return "Mastered   •   Imprint keeps the passive and frees the slot.";
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        g.fillGradient(0,0,width,height,0xD6030914,0xF1040A13);
        g.fillGradient(x,y,x+w,y+h,0xFA0E2236,0xFF050E1B);
        g.fill(x,y,x+w,y+1,ICE);
        g.drawString(font,Wayfinder.type("Force Relics"),x+8,y+8,GOLD);
        right(g,(page.testing()?"TEST   /   ":"")+"Galactic Lv. "+page.level(),x+w-8,y+9,ICE);
        g.fill(x+7,y+21,x+w-7,y+22,LINE);
        int count=slots(page.level());
        g.drawString(font,"Equipped   "+Integer.bitCount(page.equipped())+" / "+count,rack(),top-12,ICE);
        g.drawString(font,"Collection   "+Integer.bitCount(page.owned())+" / "+ALL.length,grid,top-12,PAPER);
        for (int i=0;i<15;i++) {
            var r=slot(i);
            tile(g,rack()+i%5*pitch,top+i/5*pitch,r,i<count,r!=null && at(mx,my)==r);
        }
        var hover=mouseMode?at(mx,my):null;
        for (var r:ALL) tile(g,grid+r.ordinal()%7*pitch,top+r.ordinal()/7*pitch,r,r.in(page.owned()),hover==r);
        int fy=top+pitch*3+2;
        g.drawString(font,"Focus   "+spent(page.imprints())+" / "+focus(page.level()),rack(),fy,FOCUS);
        int cap=focus(page.level()),bar=5*pitch/cap;
        for (int i=0;i<cap;i++) g.fill(rack()+bar*i,fy+11,rack()+bar*(i+1)-1,fy+14,
                i<spent(page.imprints())?FOCUS:LINE);
        if (count<15) g.drawString(font,"Next slot   •   Lv. "+(count==14?50:(count-2)*4),rack(),fy+17,DIM);
        g.fill(x+7,detail-2,x+w-7,detail-1,LINE);
        int left=x+10;
        g.drawString(font,selected.title,left,detail+4,selected.stat.color);
        right(g,selected.in(page.equipped())?selected.stat.label+"  •  Active":"On equip  •  "+selected.stat.label,x+w-10,detail+4,DIM);
        g.drawWordWrap(font,Component.literal(selected.effect),left,detail+18,w-20,PAPER);
        int hint=y+h-39;
        g.drawString(font,font.plainSubstrByWidth(advice(),w-18),left,hint,message.isEmpty()?GOLD:0xFFFF8877);
        if (w>=390) right(g,"E  Equip    I  Imprint",x+w-78,y+h-19,DIM);
        super.render(g,mx,my,partial);
        if (hover!=null && hover!=selected) {
            String state=!hover.in(page.owned())?hover.source():hover.in(page.imprints())?"Imprinted":
                    hover.in(page.equipped())?"Equipped":hover.stat.label;
            g.renderComponentTooltip(font,java.util.List.of(Component.literal(hover.title).withStyle(s->s.withColor(hover.stat.color&0xFFFFFF)),
                    Component.literal(state)),mx,my);
        }
    }
}
