package com.pinnacle.pop.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.relic.Relic;
import com.pinnacle.pop.relic.SpoilsWire;
import com.pinnacle.pop.relic.SpoilsWire.Page;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

import static com.pinnacle.pop.relic.SpoilsWire.Mode.*;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class SpoilsScreen extends DatapadPage {
    private static final int GOLD=0xFFFFD693, PAPER=0xFFFFF5DD, DIM=0xFFACBDD5, INK=0xFF111526;
    private static final KeyMapping OPEN=new KeyMapping("key.pinnacleofpower.spoils",InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_COMMA,"key.categories.pinnacleofpower");
    private static Page notice;
    private static long since;
    private final Page page;
    private final boolean catalog,claimed;
    private final long start=Util.getMillis();
    private float scale;
    private int selected,cardW,cardLeft,cues;
    private long waiting;
    private double priorX=Double.NaN,priorY;

    @Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class SpoilsKey {
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e) { e.register(OPEN); }
    }

    private SpoilsScreen(Page page) {
        super(Component.literal(page.mode()==COLLECTION ? "Relic collection" :
                page.mode()==OBTAINED ? "Obtained" : "Spoils of victory"));
        this.page=page;
        catalog=page.mode()==COLLECTION;
        claimed=page.mode()==OBTAINED;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { notice=null; }

    @SubscribeEvent public static void key(TickEvent.ClientTickEvent e) {
        var mc=Minecraft.getInstance();
        if (e.phase==TickEvent.Phase.END && mc.screen==null && mc.player!=null && OPEN.consumeClick())
            SpoilsWire.request(0);
    }

    @SubscribeEvent public static void tooltip(ItemTooltipEvent e) {
        var stack=e.getItemStack();
        var relic=Relic.of(stack);
        if (relic==null) return;
        var lines=e.getToolTip();
        lines.add(1,relic.title());
        String mark=Relic.lineage(stack);
        if (!mark.isEmpty()) lines.add(2,Component.literal("Original finder  "+mark).withStyle(s->s.withColor(GOLD)));
        if (relic==Relic.HELM) {
            lines.add(2,Component.literal("§6Rule of Two  §7•  Strike from 4+ blocks out."));
            lines.add(3,Component.literal("§7Melee inside 4 within 6s to drain life. 12s cooldown."));
        }
    }

    public static void accept(Page page) {
        var mc=Minecraft.getInstance();
        if (mc.player==null || mc.level==null) return;
        if (page.mode()==NOTICE) {
            // Announce the actual roll without opening a menu or intercepting combat inputs.
            notice=page;
            since=Util.getMillis();
            var best=Relic.of(page.items().get(0));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(best.numbered ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE :
                    SoundEvents.AMETHYST_BLOCK_CHIME,1.04f,.65f));
        } else if (mc.screen instanceof SpoilsScreen || (mc.screen==null || mc.screen instanceof DatapadScreen) && (page.mode()==READY || page.mode()==COLLECTION)) {
            notice=null;
            mc.setScreen(new SpoilsScreen(page));
            if (page.mode()==OBTAINED)
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP,.85f,.7f));
        }
    }

    @SubscribeEvent public static void banner(RenderGuiEvent.Post e) {
        if (notice==null) return;
        var mc=Minecraft.getInstance();
        long age=Util.getMillis()-since;
        if (age>6500) { notice=null; return; }
        if (mc.screen!=null || mc.player==null || mc.options.hideGui) return;
        var g=e.getGuiGraphics();
        int cx=e.getWindow().getGuiScaledWidth()/2, count=notice.items().size();
        int tint=Relic.of(notice.items().get(0)).color;
        int w=144+count*22, left=cx-w/2;
        int top=10;
        if (StoryHud.showing() && left<224) {
            if (cx>w+12) left=cx*2-w-8;
            else top=64;
        }
        int y=top-(int)((top+40)*Math.pow(1-Mth.clamp(Math.min(age,6500-age)/310f,0,1),3));
        g.pose().pushPose();
        g.pose().translate(0,0,200);
        g.fillGradient(left,y,left+w,y+36,0xFE191D32,0xFA090E1B);
        g.fill(left,y,left+w,y+1,tint);
        g.fill(left,y+35,left+w,y+36,0xFF706352);
        for (int i=0;i<count;i++) {
            var s=notice.items().get(i);
            int x=left+8+i*22;
            g.fill(x,y+27,x+16,y+28,Relic.of(s).color);
            if (age>=i*95) g.renderItem(s,x,y+8);
        }
        String key=OPEN.isUnbound() ? "/spoils" : OPEN.matches(GLFW.GLFW_KEY_COMMA,0) ? "[Comma]" : "["+OPEN.getTranslatedKeyMessage().getString()+"]";
        int tx=left+count*22+12;
        g.drawString(mc.font,Relic.of(notice.items().get(0)).tier.toUpperCase(Locale.ROOT)+"  /  SPOILS",tx,y+8,tint,false);
        g.drawString(mc.font,mc.font.plainSubstrByWidth(key+"  Inspect & claim",126),tx,y+21,PAPER,false);
        g.pose().popPose();
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override protected void init() {
        scale=Math.min(1.35f,Math.min(width/478f,height/306f));
        cardW=catalog ? 82 : 96;
        cardLeft=-(page.items().size()*(cardW+8)-8)/2;
    }
    private Relic focused() { return Relic.of(page.items().get(selected)); }
    private boolean next() { return claimed && page.pending()>0; }
    private boolean closeButton() { return catalog || claimed && !next() || page.mode()==FULL; }
    private String button() {
        if (waiting!=0) return "Waiting for server";
        if (next()) return "Next cache  ("+page.pending()+")";
        if (page.mode()==FULL) return "Open inventory";
        if (catalog || claimed) return "Return";
        return page.pending()>1 ? "Claim   •   1 of "+page.pending() : "Claim spoils";
    }

    @Override public Component getNarrationMessage() {
        return title.copy().append(". ").append(page.items().get(selected).getHoverName())
                .append(". "+focused().tier+". "+focused().effect+" Enter. "+button());
    }

    private void activate() {
        if (waiting!=0) return;
        if (page.mode()==FULL) {
            minecraft.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(minecraft.player));
            return;
        }
        if (closeButton()) { onClose(); return; }
        waiting=Util.getMillis();
        SpoilsWire.request(next() ? 0 : page.ticket());
    }

    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_KP_ENTER || key==GLFW.GLFW_KEY_SPACE) {
            activate(); return true;
        }
        if (key==GLFW.GLFW_KEY_LEFT || key==GLFW.GLFW_KEY_RIGHT || key==GLFW.GLFW_KEY_TAB) {
            selected=Math.floorMod(selected+(key==GLFW.GLFW_KEY_LEFT || key==GLFW.GLFW_KEY_TAB && hasShiftDown() ? -1 : 1),page.items().size());
            return true;
        }
        return super.keyPressed(key,scan,mods);
    }

    private int hover(double x,double y) {
        int i=(int)((x-cardLeft)/(cardW+8));
        return x>=cardLeft && y>=-87 && y<=22 && i<page.items().size()
                && x-cardLeft-i*(cardW+8)<cardW ? i : -1;
    }

    @Override public boolean mouseClicked(double mx,double my,int button) {
        if (button!=0) return false;
        double x=(mx-width*.5)/scale,y=(my-height*.5)/scale;
        int i=hover(x,y);
        if (i>=0) { selected=i; return true; }
        if (Math.abs(x)<=78 && y>=103 && y<=126) { activate(); return true; }
        return false;
    }

    private void text(GuiGraphics g,String value,int x,int y,int color,float size) {
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(size,size,1);
        g.drawString(font,value,-font.width(value)/2,0,color,false);
        g.pose().popPose();
    }

    private static void diamond(GuiGraphics g,int x,int y,int radius,int color) {
        for (int j=-radius;j<=radius;j++) {
            int r=radius-Math.abs(j);
            g.fill(x-r,y+j,x+r+1,y+j+1,color);
        }
    }

    private static void rule(GuiGraphics g,int y,int tint) {
        for (int s:new int[]{-1,1}) {
            g.fill(s*8,y,s*135,y+1,0x60FFFFFF & tint);
            diamond(g,s*8,y,1,tint);
        }
        diamond(g,0,y,3,tint);
        diamond(g,0,y,1,INK);
    }

    private void card(GuiGraphics g,int index,float age) {
        var stack=page.items().get(index);
        var r=Relic.of(stack);
        boolean on=index==selected,known=r.known(page.found());
        float reveal=Mth.clamp((age-index*100)/360f,0,1);
        if (reveal<=0) return;
        int x=cardLeft+index*(cardW+8), y=-81+(int)(18*Math.pow(1-reveal,3))-(on ? 5 : 0);
        int mid=x+cardW/2, bottom=y+103, tint=r.color;
        int rgb=tint&0xFFFFFF;
        g.fill(x-2,y-2,x+cardW+2,bottom+3,0xAA040612);
        g.fillGradient(x,y,x+cardW,bottom,0xFF181D30,0xFF0C1021);
        g.fillGradient(x+1,y+1,x+cardW-1,y+68,(on?0x71000000:0x40000000)|rgb,0x10000000|rgb);
        g.renderOutline(x,y,cardW,103,on ? tint : 0x88000000|rgb);
        for (int s:new int[]{-1,1}) {
            int edge=mid+s*(cardW/2-2);
            g.fill(edge,y+1,edge-s*10,y+2,tint);
            g.fill(edge,y+1,edge+1,y+11,tint);
            g.fill(edge,bottom-2,edge-s*10,bottom-1,tint);
        }
        text(g,r.tier.toUpperCase(Locale.ROOT),mid,y+6,tint,.86f);
        for (int a=0;a<16;a++) {
            double angle=a*Math.PI/8+age*.00025;
            int d=18+(a%4)*3;
            int px=mid+(int)(Math.cos(angle)*d),py=y+40+(int)(Math.sin(angle)*d*.82);
            diamond(g,px,py,a%3==0 ? 1 : 0,0x66000000|rgb);
        }
        float zoom=(on ? 2.75f : 2.35f)*(.65f+.35f*reveal);
        g.pose().pushPose();
        g.pose().translate(mid,y+39+(on ? Math.sin(age*.003)*1.4 : 0),0);
        g.pose().scale(zoom,zoom,1);
        g.renderItem(stack,-8,-8);
        g.pose().popPose();
        g.fill(x+1,y+65,x+cardW-1,y+66,0x78000000|rgb);
        String badge=catalog ? known ? "COLLECTED" : "UNDISCOVERED" : !known ? "FIRST FIND" : r.chance();
        text(g,badge,mid,y+91,catalog && !known ? DIM : tint,.77f);
        var lines=font.split(stack.getHoverName(),cardW-6);
        int top=y+77-(lines.size()*9)/2;
        for (var line:lines) {
            g.drawString(font,line,mid-font.width(line)/2,top,PAPER,false);
            top+=9;
        }
        if (stack.getCount()>1) g.drawString(font,"×"+stack.getCount(),x+cardW-18,y+54,PAPER,true);
        if (on) diamond(g,mid,bottom,3,tint);
        if (r.numbered && !catalog) {
            // A moving glint traces the stamped piece even after its reveal has settled.
            int t=(int)(age*.067f)%(cardW+92);
            if (t<cardW) {
                diamond(g,x+t,y,2,PAPER);
                diamond(g,x+cardW-t,bottom-1,1,GOLD);
            }
            if (claimed && age<1650) {
                double f=age/1650.;
                for (int n=0;n<40;n++) {
                    double a=n*2.4,dist=Math.sin(f*Math.PI*.5)*(43+n%8*4);
                    int dx=(int)(Math.cos(a)*dist),dy=(int)(Math.sin(a)*dist);
                    if (Math.abs(dx)>cardW/2 && Math.abs(dy)<54 && (dx<0 ? index==0 : index==page.items().size()-1))
                        diamond(g,mid+dx,y+49+dy,n%4==0?1:0,((int)(255*(1-f))<<24)|rgb);
                }
            }
        }
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        long age=Util.getMillis()-start;
        if (waiting!=0 && Util.getMillis()-waiting>3000) waiting=0;
        double x=(mx-width*.5)/scale,y=(my-height*.5)/scale;
        int over=hover(x,y);
        if (!Double.isNaN(priorX) && (priorX!=mx || priorY!=my) && over>=0) selected=over;
        priorX=mx;
        priorY=my;
        var r=focused();
        if (!catalog && page.mode()==READY && cues<page.items().size() && age>=100L*cues) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME,.85f+.18f*cues++,.35f));
        }
        g.fillGradient(0,0,width,height,0xE9091023,0xFA080B18);
        int cx=width/2,cy=height/2;
        g.fillGradient(0,cy-95,width,cy,0x001F2539,0xAA2D324B);
        g.fillGradient(0,cy,width,cy+92,0xAA2D324B,0x001F2539);
        for (int i=1;i<=58;i++) {
            int px=Math.floorMod(i*i*5731+19,width);
            int py=height-1-Math.floorMod(i*3343+(int)(age*(i%3+1)*.008),height);
            diamond(g,px,py,i%9==0?1:0,i%4==0 ? 0xAAFFCA82 : 0x667E9CBA);
        }
        g.pose().pushPose();
        g.pose().translate(cx,cy,0);
        g.pose().scale(scale,scale,1);
        String origin=catalog ? "GALACTIC ARCHIVE   /   "+Integer.bitCount(page.found())+" OF "+page.items().size()
                : (r.world+"   /   "+r.boss).toUpperCase(Locale.ROOT);
        text(g,origin,0,-143,GOLD,.92f);
        text(g,title.getString(),0,-126,PAPER,1.85f);
        rule(g,-99,GOLD);
        for (int i=0;i<page.items().size();i++) card(g,i,age);
        String mark=Relic.lineage(page.items().get(selected));
        String detail=catalog ? r.world+"  /  "+r.boss+"  •  "+r.chance()
                : mark.isEmpty() ? r.chance() : mark+"  •  "+r.chance();
        text(g,r.art+"   /   "+detail,0,34,r.color,1);
        int row=50;
        for (var line:font.split(Component.literal(r.effect),374)) {
            g.drawString(font,line,-font.width(line)/2,row,PAPER,false);
            row+=11;
        }
        if (page.mode()==FULL) text(g,"Inventory full. Your spoils are safe. Reopen with /spoils.",0,87,0xFFFF9982,1);
        else if (page.items().size()>1) text(g,"‹   Select an item to inspect   ›",0,87,DIM,.88f);
        boolean lit=Math.abs(x)<78 && y>=103 && y<=126;
        g.fillGradient(-78,103,78,126,lit ? 0xFFFFF6DD : GOLD,lit ? GOLD : 0xFFEAB36D);
        g.renderOutline(-80,101,160,27,0x88FFCF8D);
        text(g,button(),0,111,INK,1);
        text(g,"ENTER  "+(page.mode()==FULL ? "Inventory" : closeButton() ? "Return" : "Confirm")+"       ESC  "+(claimed || catalog ? (fromDatapad() ? "Datapad" : "Close") : "Save for later"),0,136,DIM,.88f);
        g.pose().popPose();
    }
}
