package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.campaigns.Briefing;
import com.pinnacle.pop.campaigns.WarTable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import static com.pinnacle.pop.campaigns.Briefing.*;
import static com.pinnacle.pop.campaigns.WarTable.Mode.*;

/** The datapad's operations board. The HUD and ground projections share one personal snapshot. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class CampaignScreen extends DatapadPage {
    private static final int W=474,H=270, WHITE=0xFFF0F6F8, GOLD=0xFFFFCC71, ICE=0xFF78E6ED,
            MUTED=0xFF95B9CC, DIM=0xFF294655, INK=0xFF06141F;
    private static WarTable.Pulse pulse;
    private final WarTable.Menu menu;
    private final Briefing plan;
    private Tier tier;
    private Side side;
    private boolean confirm;

    private CampaignScreen(WarTable.Menu menu) {
        super(Component.literal("Campaigns"));
        this.menu=menu;
        plan=Briefing.roll(menu.seed());
        side=menu.side();
        tier=menu.tier();
    }

    public static void open(WarTable.Menu menu) { Minecraft.getInstance().setScreen(new CampaignScreen(menu)); }
    public static void receive(WarTable.Pulse update) {
        pulse=update.seconds()==0 ? null : update;
        if (pulse==null && Minecraft.getInstance().screen instanceof CampaignScreen screen && screen.menu.mode()==ACTIVE)
            screen.exitToWorld();
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { pulse=null; }

    public static WarTable.Pulse current() {
        var mc=Minecraft.getInstance();
        return pulse!=null && mc.level!=null && mc.player!=null && mc.player.isAlive()
                && mc.level.dimension().location().equals(pulse.world()) ? pulse : null;
    }

    @Override public boolean isPauseScreen() { return false; }
    private float zoom() { return Math.min(.82f,Math.min(width*.82f/W,height*.82f/H)); }
    private int localX(double x) { return (int)((x-width*.5)/zoom()+W*.5); }
    private int localY(double y) { return (int)((y-height*.5)/zoom()+H*.5); }
    private void label(GuiGraphics g,String text,int x,int y,int space,int color) {
        float fit=Math.min(1f,space/(float)Math.max(1,font.width(text)));
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(fit,fit,1);
        g.drawString(font,text,0,0,color,false);
        g.pose().popPose();
    }
    private void chip(GuiGraphics g,int x,int y,int w,String text,boolean selected,boolean available,int mx,int my) {
        boolean hover=available && mx>=x && mx<x+w && my>=y && my<y+20;
        int accent=0xFF000000|side.color;
        g.fill(x,y,x+w,y+20,selected ? accent : hover ? 0xFF215067 : 0xFF0C2332);
        g.renderOutline(x,y,w,20,hover ? WHITE : selected ? accent : DIM);
        int length=Math.min(w-8,font.width(text));
        label(g,text,x+(w-length)/2,y+6,w-8,!available ? 0xFF7993A0 : selected ? INK : WHITE);
    }

    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial) {
        int mx=localX(mouseX),my=localY(mouseY);
        int accent=0xFF000000|side.color;
        boolean briefing=menu.mode()==BRIEF;
        g.fillGradient(0,0,width,height,0x44060911,0x86050710);
        g.pose().pushPose();
        g.pose().translate((width-W*zoom())/2f,(height-H*zoom())/2f,0);
        g.pose().scale(zoom(),zoom(),1);
        g.fillGradient(0,0,W,H,0xFF0D2434,INK);
        g.renderOutline(0,0,W,H,DIM);
        g.fill(0,0,98,2,accent);
        g.drawString(font,Wayfinder.type("CAMPAIGNS"),12,10,accent,false);
        g.drawString(font,"/   CLONE WARS",105,10,MUTED,false);
        String record=menu.wins()+" wins    /    best "+menu.best()+"    /    ESC  back";
        g.drawString(font,record,W-12-font.width(record),10,MUTED,false);
        g.fill(12,25,W-12,26,DIM);
        g.drawString(font,"OPERATION",13,34,GOLD,false);
        g.drawString(font,Wayfinder.type(plan.name()),13,47,WHITE,false);
        radar(g,87,127,accent);
        String call=menu.mode()==ACTIVE ? "LIVE   /   NORTH UP" : "FIELD SURVEY   /   SIM";
        g.drawCenteredString(font,call,87,194,MUTED);
        for (var army:Side.values()) {
            boolean allowed=menu.contract().allows(army);
            chip(g,175+146*army.ordinal(),33,141,army.label+(allowed ? "" : "  /  locked"),
                    side==army && allowed,allowed && (briefing || army==side),mx,my);
        }
        for (var t:Tier.values()) {
            boolean unlocked=menu.wins()>=t.wins;
            chip(g,175+97*t.ordinal(),58,93,unlocked ? t.title : t.title+" / "+t.wins+" win"+(t.wins==1?"":"s"),
                    t==tier,unlocked && (briefing || t==tier),mx,my);
        }
        var live=menu.mode()==ACTIVE ? current() : null;
        String blade=side==Side.REPUBLIC ? "PRAXIS" : "JEDI";
        boolean duel=live==null || live.secured()==0 || live.marks().stream().anyMatch(m->m.order()==Order.PRAXIS || m.order()==Order.JEDI);
        String goal=live==null || live.secured()<2 ? "TAKE TWO POSTS  /  " + (duel ? "FACE "+blade : "EXPOSE COMMAND")
                : live.marks().stream().noneMatch(m->m.order()==Order.COMMAND) ? "OFFICER DOWN  /  DEFEAT "+blade
                : "DEFEAT THE OFFICER"+(duel ? " AND "+blade : "");
        label(g,goal,175,88,282,GOLD);
        int i=0;
        for (var order:plan.orders()) {
            int y=102+i*24;
            boolean focus=mx>=175 && mx<462 && my>=y && my<y+23;
            boolean done=live!=null && live.marks().stream().noneMatch(m->
                    m.order()==order || order==Order.CELL && m.order()==Order.HQ);
            g.fill(175,y,462,y+21,focus ? 0xFF17384B : 0xFF0F293A);
            g.fill(175,y,177,y+21,accent);
            g.drawString(font,""+(char)('A'+i),181,y+7,accent,false);
            label(g,done ? order.title+"   /   SECURED" : order.title,196,y+2,262,done ? ICE : WHITE);
            label(g,focus || done ? order.perk : order.task,196,y+12,262,focus ? GOLD : MUTED);
            i++;
        }
        label(g,plan.condition().title+"   /   "+plan.condition().hint,175,178,285,0xFFFFAE87);
        label(g,tier.seconds/60+" min   •   "+tier.credits+"+ credits   •   "+tier.xp+"+ XP   •   armor salvage",175,194,285,ICE);
        g.fill(12,208,462,209,DIM);
        String note=menu.info().isEmpty() ? "Deploy here on open ground. Up to four players can fight together." : menu.info();
        if (menu.mode()==JOIN && menu.info().isEmpty()) note="Allied operation nearby. Join before the first objective falls.";
        if (live!=null) note=live.secured()+"/3 secured  •  "+live.squad()+"/4 players  •  "+clock(live.seconds())+
                " left  •  "+(live.contribution()<8 ? live.contribution()+"/8 damage for pay" : "Pay qualified");
        label(g,note,13,216,444,menu.info().isEmpty() || menu.mode()==ACTIVE ? WHITE : GOLD);
        String prize=switch (tier) {
            case PATROL -> "Scout   /   Rally Guards   •   Heal at first post";
            case ASSAULT -> "Veteran   /   Breach Visor   •   Win Assault";
            case SIEGE -> "Mythic   /   Siege Crown   •   All posts + cipher";
        };
        label(g,live==null ? prize : "S+   /   All posts, cipher and half the clock left",13,237,287,GOLD);
        label(g,live==null ? "Deal at least 8 damage to qualify for field pay." :
                "Hover over an order to see its tactical benefit.",13,250,285,MUTED);
        String action=switch(menu.mode()) {
            case ACTIVE -> confirm ? "Confirm withdrawal" : "Withdraw";
            case JOIN -> "Join squad";
            default -> "Deploy   >";
        };
        chip(g,314,235,148,action,enabled(),enabled(),mx,my);
        g.pose().popPose();
    }

    private void radar(GuiGraphics g,int x,int y,int accent) {
        g.fill(x-74,y-60,x+74,y+60,0xFF061620);
        for (int d=-48;d<=48;d+=16) {
            g.fill(x+d,y-60,x+d+1,y+60,0xFF0F2D39);
            g.fill(x-74,y+d,x+74,y+d+1,0xFF0F2D39);
        }
        double sweep=(minecraft.level.getGameTime()+minecraft.getFrameTime())*.045;
        for (int r:new int[]{23,40,55}) for (int i=0;i<160;i++) {
            double a=i*Math.PI/80;
            int u=x+(int)Math.round(r*Math.cos(a)), v=y+(int)Math.round(r*Math.sin(a));
            g.fill(u,v,u+1,v+1,DIM);
        }
        for (int i=0;i<55;i++) {
            int u=x+(int)(i*Math.cos(sweep)),v=y+(int)(i*Math.sin(sweep));
            g.fill(u,v,u+2,v+2,0x553BCECC);
        }
        QuestScreen.diamond(g,x,y,4,accent);
        var live=current();
        if (menu.mode()==ACTIVE && live!=null) {
            for (var m:live.marks()) {
                Vec3 d=Vec3.atCenterOf(m.at()).subtract(minecraft.player.position());
                double scale=Math.min(1,50/Math.max(1,d.horizontalDistance()));
                int u=x+(int)(d.x*scale),v=y+(int)(d.z*scale);
                QuestScreen.diamond(g,u,v,3,tint(m.order()));
                int index=plan.orders().indexOf(m.order());
                g.drawString(font,index<0?"*":""+(char)('A'+index),u+4,v-4,WHITE,false);
            }
        } else for (int i=0;i<3;i++) {
            double a=i*Math.PI*2/3+(menu.seed()&31)*.16;
            int u=x+(int)(42*Math.cos(a)),v=y+(int)(42*Math.sin(a));
            QuestScreen.diamond(g,u,v,4,GOLD);
            g.drawString(font,""+(char)('A'+i),u+6,v-4,WHITE,false);
        }
    }

    private boolean enabled() {
        return menu.mode()==ACTIVE || menu.info().isEmpty() && menu.contract().allows(side) && menu.wins()>=tier.wins;
    }
    private void act() {
        if (!enabled()) return;
        if (menu.mode()==ACTIVE && !confirm) { confirm=true; return; }
        String command=switch(menu.mode()) {
            case ACTIVE -> "leave";
            case JOIN -> "join";
            case BRIEF -> side.name().toLowerCase(Locale.ROOT)+" "+(tier.ordinal()+1);
        };
        exitToWorld();
        minecraft.player.connection.sendCommand("campaigns "+command);
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        if (button!=0) return false;
        int u=localX(x),v=localY(y);
        if (u>=314 && u<462 && v>=235 && v<255) { act(); return true; }
        if (menu.mode()!=BRIEF || u<175 || u>=462) return false;
        if (v>=33 && v<53) {
            var selected=Side.values()[(u-175)/146];
            if (menu.contract().allows(selected)) side=selected;
        } else if (v>=58 && v<78) {
            var selected=Tier.values()[(u-175)/97];
            if (menu.wins()>=selected.wins) tier=selected;
        }
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (key==GLFW.GLFW_KEY_ENTER) { act(); return true; }
        return super.keyPressed(key,scan,mods);
    }

    public static int tint(Order order) {
        return switch(order) {
            case INTEL -> 0xFFC396FF;
            case COMMAND -> 0xFFFF6854;
            case PRAXIS -> 0xFFFF4978;
            case JEDI -> 0xFF70CBFF;
            case HQ -> ICE;
            default -> GOLD;
        };
    }

    private static String clock(int seconds) {
        return seconds/60+":"+(seconds%60<10 ? "0" : "")+seconds%60;
    }

    @SubscribeEvent public static void hud(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        var live=current();
        if (live==null || mc.screen!=null || mc.options.hideGui || mc.options.renderDebug) return;
        var g=event.getGuiGraphics();
        int w=Math.min(168,event.getWindow().getGuiScaledWidth()/2-6);
        int x=8, y=8;
        var f=mc.font;
        String clock=clock(live.seconds());
        g.fill(x,y,x+w,y+30+live.marks().size()*12,0xCA051523);
        g.fill(x,y,x+2,y+30+live.marks().size()*12,0xFF000000|live.side().color);
        g.drawString(f,live.side().label+"  "+live.secured()+"/3",x+6,y+4,WHITE,false);
        g.drawString(f,clock,x+w-5-f.width(clock),y+4,live.seconds()<60 ? 0xFFFF664F : ICE,false);
        int line=y+17;
        WarTable.Mark nearest=null;
        double best=Double.MAX_VALUE;
        for (var mark:live.marks()) {
            Vec3 d=Vec3.atCenterOf(mark.at()).subtract(mc.player.position());
            String right=(mark.percent()>0 ? mark.percent()+"%  " : "")+(int)d.length()+"m";
            int col=tint(mark.order());
            g.drawString(f,f.plainSubstrByWidth(mark.order().title,w-26-f.width(right)),x+6,line,col,false);
            g.drawString(f,right,x+w-16-f.width(right),line,WHITE,false);
            QuestClient.pointer(g,x+w-8,line+4,d.x,d.z,mc.player.getViewYRot(event.getPartialTick()),col);
            if (d.length()<best) { best=d.length(); nearest=mark; }
            line+=12;
        }
        String stats=(live.contribution()<8 ? live.contribution()+"/8 damage" : live.kills()+" kills • "+live.squad()+"/4")
                +"  /  "+(live.intel()?"Intel OK":"Find intel");
        g.drawString(f,f.plainSubstrByWidth(stats,w-9),x+6,line,MUTED,false);
        boolean danger=live.danger().stream().anyMatch(pos->pos.closerToCenterThan(mc.player.position(),4));
        if (!danger && (nearest==null || best>9)) return;
        String hint=danger ? "ORBITAL STRIKE   /   MOVE" : nearest.order().task;
        // Keep objectives clear of the Force meter and the opponent's attack tells at high GUI scales.
        int top=line+13;
        var rows=f.split(Component.literal(hint),w-10);
        g.fill(x,top,x+w,top+5+rows.size()*f.lineHeight,danger ? 0xEF831E24 : 0xDE051523);
        for (int i=0;i<rows.size();i++) g.drawString(f,rows.get(i),x+6,top+3+i*f.lineHeight,WHITE,false);
    }
}
