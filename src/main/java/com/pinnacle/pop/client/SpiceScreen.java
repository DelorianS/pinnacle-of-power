package com.pinnacle.pop.client;

import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.SpicePacket;
import com.pinnacle.pop.net.SpicePacket.Action;
import com.pinnacle.pop.net.SpicePacket.Offer;
import com.pinnacle.pop.net.SpicePacket.Place;
import com.pinnacle.pop.net.SpicePacket.Stash;
import com.pinnacle.pop.net.SpicePacket.View;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** Live freight manifest. All rates, access checks and inventory mutations belong to the server. */
public final class SpiceScreen extends Screen {
    private static final net.minecraft.resources.ResourceLocation SPICE_ICON =
            new net.minecraft.resources.ResourceLocation("pinnacleofpower", "textures/gui/spice.png");
    private static final int PANEL_H=228;
    private static final int INK=0xFFE4F1F6, DIM=0xFF91ABB8, GOLD=0xFFFFC36C, AQUA=0xFF74E4DE;
    private static final int RED=0xFFFF9483, BLACK=0xFF08111A, RULE=0xFF294351, WELL=0xFF0D1F29;
    private enum Page { JOBS, RECORD, HANGAR }
    private enum Style { TAB, ROW, PRIMARY, SECONDARY, CLOSE }
    private View view;
    private int left, top, w, split, age, selection, waiting;
    private Page page;
    private Action confirm;

    private SpiceScreen(View view) {
        super(text("title"));
        this.view=view;
        page=view.place()==Place.CUSTOMS ? Page.RECORD : Page.JOBS;
        selectDefault();
    }

    private static View inspection;
    private static long finishes;
    private static boolean sent;

    static void clearScan() { inspection=null; sent=false; }

    static boolean pulse() {
        var mc=Minecraft.getInstance();
        if (inspection==null || mc.level==null || mc.level.getGameTime()>=finishes) return false;
        if (!sent && inspection.pulse()>0) {
            sent=true;
            Network.CH.sendToServer(new SpicePacket(Action.PULSE,0,inspection.stamp()));
        }
        return true;
    }

    public static void scan(View next) {
        var level=Minecraft.getInstance().level;
        sent=false;
        inspection=level!=null && next.scanTicks()>0 ? next : null;
        if (inspection!=null) finishes=level.getGameTime()+next.scanTicks();
    }

    /** The port issues one manifest when the ship arrives. Animate locally until the verdict. */
    static void drawScan(GuiGraphics g,int width,float partial) {
        var mc=Minecraft.getInstance();
        if (inspection==null || mc.level==null || mc.player==null || mc.screen!=null || mc.options.hideGui) return;
        float left=finishes-mc.level.getGameTime()-partial;
        if (left< -20 || left>110) { inspection=null; return; }
        float elapsed=Math.min(SpicePacket.SCAN_TICKS,Math.max(0,SpicePacket.SCAN_TICKS-left));
        int start=inspection.pulse();
        boolean inside=start>0 && elapsed>=start && elapsed<start+SpicePacket.PULSE_WIDTH;
        int x=width/2-92, y=mc.player.isPassenger() ? 51 : 63, color=inspection.coruscant() ? AQUA : GOLD;
        int risk=inspection.risks().get(inspection.stash().ordinal());
        var office=Component.translatable(inspection.coruscant() ? "smuggling.pinnacleofpower.coruscant_inspector"
                : "smuggling.pinnacleofpower.naboo_inspector");
        String riskText=risk+"%";
        g.pose().pushPose();
        g.pose().translate(0,0,350);
        g.fill(x,y,x+184,y+32,BLACK);
        g.fill(x,y,x+2,y+32,color);
        g.drawString(mc.font,office,x+7,y+4,color,false);
        g.drawString(mc.font,riskText,x+177-mc.font.width(riskText),y+4,risk>40 ? RED : GOLD,false);
        String key=SpaceClient.FREIGHT.getTranslatedKeyMessage().getString();
        String prompt=switch (start) {
            case SpicePacket.HIT -> "Matched  •  Risk down, +50% XP";
            case SpicePacket.MISSED -> "Missed  •  Normal scan";
            case 0 -> label("scanning");
            default -> sent ? "Transmitting…" : inside ? "["+key+"]  TRANSMIT NOW" :
                    elapsed<start ? "["+key+"]  Match the bright band" : "Window closed  •  Normal scan";
        };
        g.drawString(mc.font,mc.font.plainSubstrByWidth(prompt,170),x+7,y+15,inside ? GOLD : INK,false);
        int cursor=x+7+Math.round(168*elapsed/SpicePacket.SCAN_TICKS);
        g.fill(x+7,y+26,x+177,y+29,RULE);
        g.fill(x+7,y+26,cursor,y+29,color);
        if (start>0) {
            int band=x+7+168*start/SpicePacket.SCAN_TICKS;
            g.fill(band,y+24,band+168*SpicePacket.PULSE_WIDTH/SpicePacket.SCAN_TICKS,y+30,
                    inside ? 0xFF70FFA9 : 0xFFCE8C38);
        }
        g.fill(cursor-1,y+23,cursor+3,y+31,BLACK);
        g.fill(cursor,y+23,cursor+2,y+31,0xFFFFFFFF);
        g.pose().popPose();
    }

    public static void open(View view) {
        Minecraft.getInstance().setScreen(new SpiceScreen(view));
    }

    /** A late server reply must not reopen a terminal the pilot closed. */
    public static void update(View next) {
        if (Minecraft.getInstance().screen instanceof SpiceScreen s) {
            boolean changed=(s.view.job()==null)!=(next.job()==null) || next.place()!=s.view.place()
                    || s.view.stash()!=next.stash() || next.offers().size()!=s.view.offers().size();
            s.view=next;
            s.waiting=s.age=0;
            s.confirm=null;
            if (changed) s.selectDefault();
            s.rebuildWidgets();
        }
    }

    private void selectDefault() {
        selection=0;
        if (view.job()!=null) selection=view.stash().ordinal();
        else for (int i=0;i<view.offers().size();i++) {
            if (view.offers().get(i).slots()>0) { selection=i; break; }
        }
    }

    private static Component text(String key,Object... args) {
        return Component.translatable("screen.pinnacleofpower.spice."+key,args);
    }

    private static String label(String key,Object... args) { return text(key,args).getString(); }
    private static String credits(int n) { return SpaceClient.credits(n).getString(); }
    private static String planet(boolean coruscant) {
        return Component.translatable("planet.pinnacleofpower."+(coruscant ? "coruscant" : "naboo")).getString();
    }
    private int remaining(int sec) { return Math.max(0,sec-age/20); }
    private boolean locked() { return view.spoofSeconds()>=0 && view.charges()>0 && remaining(view.spoofSeconds())==0; }
    private boolean broker() { return view.place()==Place.BROKER; }
    private boolean offers() { return broker() && !view.offers().isEmpty(); }
    private int accent() { return view.place()==Place.CUSTOMS ? AQUA : GOLD; }
    private String time(int sec) { return sec/60+(sec%60<10 ? ":0" : ":")+sec%60; }
    private String stash(Stash st) { return label(st.name().toLowerCase(Locale.ROOT)); }
    private String stashDetail(Stash st) { return label(st.name().toLowerCase(Locale.ROOT)+".hint"); }
    private String customsHint() { return label(view.coruscant() ? "judicial" : "royal"); }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        age++;
        if (waiting>0 && --waiting==0) rebuildWidgets();
        if (age%20!=0 || waiting>0) return;
        int seconds=age/20;
        if (confirm==null && page==Page.JOBS && offers() && seconds>=10) {
            send(Action.REFRESH,0);
            return;
        }
        if (seconds==view.spoofSeconds() || seconds==view.refresh() && broker()
                || view.job()!=null && seconds==view.job().seconds()) send(Action.REFRESH,0);
    }

    private void send(Action action,int index) {
        if (waiting>0) return;
        Network.CH.sendToServer(new SpicePacket(action,index,view.stamp()));
        confirm=null;
        waiting=60;
        rebuildWidgets();
    }

    private void ask(Action action) {
        confirm=action;
        rebuildWidgets();
    }

    @Override public void onClose() {
        if (confirm!=null) ask(null);
        else super.onClose();
    }

    @Override protected void init() {
        w=Math.min(410,width-12);
        left=(width-w)/2;
        top=(height-PANEL_H)/2;
        split=10+(w-20)*46/100;
        if (confirm!=null) {
            int half=w/2;
            button(14,148,half-17,21,label("back"),Style.SECONDARY,()->ask(null));
            button(half+3,148,w-half-17,21,label("confirm"),Style.PRIMARY,()->send(confirm,0));
            return;
        }
        button(w-27,8,18,18,"x",Style.CLOSE,this::onClose);
        int tab=(w-20)/3;
        for (var p:Page.values()) {
            int x=10+p.ordinal()*tab;
            var b=button(x,34,tab-1,18,label(p.name().toLowerCase(Locale.ROOT)),Style.TAB,()->{
                page=p;
                selectDefault();
                rebuildWidgets();
            });
            b.selected=p==page;
        }
        button(w-74,201,64,19,label("refresh"),Style.SECONDARY,()->send(Action.REFRESH,0));
        switch (page) {
            case JOBS -> jobButtons();
            case RECORD -> recordButtons();
            case HANGAR -> purchase(Action.BUY_FALCON,SpicePacket.FALCON_COST,"buy",broker());
        }
    }

    private void purchase(Action action,int cost,String key,boolean local) {
        var b=button(split+8,171,w-split-18,20,label(key,credits(cost)),Style.PRIMARY,()->ask(action));
        if (!local || view.balance()<cost) b.disable(label(!local ?
                (action==Action.BRIBE ? "at_customs" : "at_broker") : "poor"));
    }

    private void recordButtons() {
        if (view.charges()==0 || view.spoofSeconds()<0) return;
        boolean station=view.place()==Place.CUSTOMS;
        if (station) purchase(Action.BRIBE,view.bribe(),"bribe",true);
        else if (remaining(view.spoofSeconds())==0) purchase(Action.SPOOF,SpicePacket.SPOOF_COST,"spoof",broker());
    }

    private void jobButtons() {
        Offer job=view.job();
        if (job==null) {
            if (!offers()) return;
            for (int i=0;i<view.offers().size();i++) {
                Offer offer=view.offers().get(i);
                var row=choice(i,83+i*37,34,offer.name());
                row.detail=label("units",offer.units());
                row.value=credits(offer.credits());
                row.tone=offer.slots()>0 ? GOLD : DIM;
            }
            boolean available=view.offers().get(selection).slots()>0;
            var accept=button(split+8,171,w-split-18,20,label(locked() ? "restricted" : available ? "accept" : "taken"),
                    Style.PRIMARY,()->send(Action.ACCEPT,selection));
            if (locked() || !available) accept.disable(label(locked() ? "lock_hint" : "taken_hint"));
            return;
        }
        var abandon=button(10,171,split-10,20,label("abandon"),Style.SECONDARY,()->ask(Action.ABANDON));
        if (view.scanTicks()>0) abandon.disable(label("scanning"));
        if (view.arrived()) {
            var b=button(split+8,171,w-split-18,20,label("deliver"),Style.PRIMARY,()->send(Action.DELIVER,0));
            if (!broker()) b.disable(label("at_broker"));
            return;
        }
        for (Stash st:Stash.values()) {
            var row=choice(st.ordinal(),81+st.ordinal()*22,20,stash(st));
            if (st.ordinal()<view.risks().size()) {
                int risk=view.risks().get(st.ordinal());
                row.value=risk+"%";
                row.tone=risk>40 ? RED : risk>20 ? GOLD : AQUA;
            }
            row.installed=st==view.stash();
            row.setTooltip(Tooltip.create(text("risk_hint",stash(st),row.value)));
        }
        Stash selected=Stash.values()[selection];
        boolean packed=selected==view.stash();
        var pack=button(split+8,171,w-split-18,20,label(packed ? "packed" : "pack"),
                Style.PRIMARY,()->send(Action.PACK,selection));
        if (view.scanTicks()>0) pack.disable(label("scanning"));
        else if (packed || selected==Stash.FALCON) pack.disable(stashDetail(selected));
    }

    private Control choice(int index,int y,int h,String label) {
        var row=button(10,y,split-10,h,label,Style.ROW,()->{
            selection=index;
            rebuildWidgets();
        });
        row.selected=index==selection;
        return row;
    }

    private Control button(int x,int y,int width,int height,String name,Style style,Runnable run) {
        var b=addRenderableWidget(new Control(x,y,width,height,name,style,run));
        b.active=waiting==0 || style==Style.CLOSE;
        return b;
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        g.fillGradient(0,0,width,height,0x96010710,0xCA040813);
        g.pose().pushPose();
        g.pose().translate(left,top,0);
        frame(g);
        if (confirm!=null) confirmPanel(g);
        else {
            switch (page) {
                case JOBS -> jobs(g,partial);
                case RECORD -> record(g);
                case HANGAR -> hangar(g,partial);
            }
            String status=status();
            if (paragraph(g,status,16,202,w-98,2,INK) && mx>=left+10 && mx<left+w-80 && my>=top+199 && my<top+224)
                setTooltipForNextRenderPass(font.split(Component.literal(status),Math.min(width-44,242)));
        }
        g.pose().popPose();
        super.render(g,mx,my,partial);
    }

    private String status() {
        if (waiting>0) return label("waiting");
        if (!view.notice().isEmpty() && age<180) return view.notice();
        if (page==Page.RECORD && view.charges()>0) return label("record_direction",view.customs(),view.broker());
        if (page==Page.HANGAR) return label("ship_direction",view.broker());
        if (view.job()!=null)
            return view.arrived() ? label("drop_hint") : label("departure",view.job().name(),planet(view.coruscant()),stash(view.stash()));
        return label("contacts",view.broker(),view.customs());
    }

    private void frame(GuiGraphics g) {
        int a=accent();
        g.fill(-3,0,w+3,PANEL_H+3,0x7201070B);
        g.fillGradient(0,0,w,PANEL_H,0xFC102330,0xFF08121C);
        g.renderOutline(0,0,w,PANEL_H,RULE);
        g.fill(0,0,32,2,a);
        g.fill(w-15,PANEL_H-2,w,PANEL_H,a);
        g.blit(SPICE_ICON, 7, 4, 24, 24, 0, 0, 32, 32, 32, 32);
        draw(g,label(view.place()==Place.CUSTOMS ? "authority" : "title"),34,7,a,split-24);
        draw(g,label("location",view.location(),view.completed()),34,20,DIM,w-72);
        int right=w-(confirm!=null ? 11 : 33);
        right(g,credits(view.balance()),right,12,GOLD);
        if (confirm!=null) return;
        g.fill(10,52,w-10,53,RULE);
        g.fill(10,199,w-79,222,0xFF0E222D);
        g.fill(10,199,12,222,view.charges()>0 && locked() ? RED : a);
    }

    private void jobs(GuiGraphics g,float partial) {
        if (view.job()==null && !offers()) {
            String headline=label("contact_title");
            draw(g,headline,11,63,GOLD,w-22);
            paragraph(g,label("contact_help"),11,79,w-22,3,INK);
            location(g,111,"broker",view.broker(),GOLD);
            location(g,153,"customs",view.customs(),AQUA);
            return;
        }
        route(g,partial);
        int x=split+8, room=w-x-10;
        Offer job=view.job();
        if (job==null) {
            Offer offer=view.offers().get(selection);
            draw(g,offer.name(),x,85,INK,room);
            draw(g,label("window",time(offer.seconds())),x,100,DIM,room);
            draw(g,label("slots",offer.slots()),x,113,offer.slots()==0 ? RED : AQUA,room);
            g.fill(x,127,x+room,128,RULE);
            paragraph(g,locked() ? label("lock_hint") : customsHint(),x,134,room,3,locked() ? RED : DIM);
        } else if (view.arrived()) {
            g.fill(10,84,w-10,162,WELL);
            draw(g,label("cleared"),17,93,AQUA,w-34);
            draw(g,label("load",job.name(),job.units(),credits(job.credits())),17,108,INK,w-34);
            paragraph(g,broker() ? label("handover") : label("meet",view.broker()),17,128,w-34,2,GOLD);
        } else {
            draw(g,label("cargo",job.units(),credits(job.credits())),x,84,GOLD,room);
            paragraph(g,stashDetail(Stash.values()[selection]),x,99,room,3,INK);
            g.fill(x,132,x+room,133,RULE);
            paragraph(g,customsHint(),x,138,room,3,DIM);
        }
    }

    private void route(GuiGraphics g,float partial) {
        String origin=planet(!view.coruscant()), destination=planet(view.coruscant());
        int end=w-10;
        boolean active=view.job()!=null;
        int seconds=remaining(active ? view.job().seconds() : view.refresh());
        String timer=label(active ? "left" : "resets",time(seconds));
        int clockX=end-font.width(timer)-10;
        draw(g,origin,12,63,DIM,76);
        int start=12+font.width(origin)+7, stop=clockX-10-font.width(destination)-7;
        if (stop-start>=12) {
            g.fill(start,66,stop,67,RULE);
            g.fill(start,65,start+3,68,AQUA);
            int moving=start+Math.round((stop-start-3)*((age%64+partial)/64f));
            g.fill(moving,65,moving+3,68,AQUA);
            for (int i=0;i<3;i++) g.fill(stop-i-1,66-i,stop-i,67+i,GOLD);
        }
        right(g,destination,clockX-10,63,GOLD);
        g.fill(clockX,58,end,75,BLACK);
        right(g,timer,end-5,63,active && seconds<90 ? RED : AQUA);
    }

    private void location(GuiGraphics g,int y,String kind,String pos,int color) {
        g.fill(10,y,w-10,y+37,WELL);
        g.fill(10,y,12,y+37,color);
        draw(g,label(kind),18,y+6,color,split-20);
        right(g,pos,w-17,y+6,INK);
        draw(g,label(kind+".hint"),18,y+21,DIM,w-36);
    }

    private void record(GuiGraphics g) {
        int x=split+8, room=w-x-10;
        boolean station=view.place()==Place.CUSTOMS;
        boolean masked=view.spoofSeconds()<0 || remaining(view.spoofSeconds())>0;
        draw(g,label("ledger"),10,63,AQUA,split-10);
        g.fill(10,80,split,191,WELL);
        // Chain-code bars are decorative, never used for access control.
        int seed=minecraft.player==null ? 0 : minecraft.player.getUUID().hashCode();
        for (int i=0;i<(split-29)/3;i++) {
            int bx=20+i*3;
            g.fill(bx,92,bx+1+((seed>>i)&1),i%5==0 ? 113 : 109,masked ? GOLD : AQUA);
        }
        draw(g,label("offenses",view.charges()),19,123,INK,split-27);
        draw(g,label(locked() ? "flagged" : masked ? "masked" : "clear"),19,138,locked() ? RED : AQUA,split-27);
        if (view.spoofSeconds()<0) draw(g,"Playtest",19,157,GOLD,split-27);
        else if (masked) draw(g,label("left",time(remaining(view.spoofSeconds()))),19,157,GOLD,split-27);
        else if (view.charges()>0) draw(g,label("fee",credits(view.bribe())),19,157,GOLD,split-27);
        else draw(g,label("trade_ok"),19,157,DIM,split-27);
        draw(g,label(station ? "station" : "alias"),x,63,GOLD,room);
        paragraph(g,label(view.charges()==0 ? "record_clear" : "restrictions"),x,83,room,4,INK);
        String details=view.charges()==0 ? label("avoid") : label(station ? "bribe_help" : "spoof_help");
        paragraph(g,details,x,128,room,4,DIM);
    }

    private void hangar(GuiGraphics g,float partial) {
        int x=split+8, room=w-x-10;
        draw(g,label("falcon_name"),10,64,GOLD,w-20);
        g.fill(10,81,split,191,BLACK);
        for (int i=18;i<split;i+=12) g.fill(i,81,i+1,191,0x381A4959);
        for (int i=86;i<191;i+=12) g.fill(10,i,split,i+1,0x381A4959);
        schematic(g,(split+10)/2,134);
        int scan=85+Math.round((age%90+partial)/90*100);
        g.fill(11,scan,split-1,scan+1,0x505BFFE8);
        draw(g,label(view.falcon() ? "aboard" : "craft"),x,85,AQUA,room);
        paragraph(g,label("hold"),x,101,room,3,INK);
        paragraph(g,label("deploy"),x,137,room,3,DIM);
    }

    /** Top-down wireframe with split mandibles, starboard cockpit and recessed engine arc. */
    private void schematic(GuiGraphics g,int cx,int cy) {
        g.pose().pushPose();
        g.pose().translate(cx,cy,0);
        for (int i=0;i<30;i++) {
            int outer=14+i/4;
            g.fill(-outer,-42+i,-4,-41+i,0xFF18414E);
            g.fill(4,-42+i,outer,-41+i,0xFF18414E);
            g.fill(-outer,-42+i,-outer+1,-41+i,AQUA);
            g.fill(outer-1,-42+i,outer,-41+i,AQUA);
        }
        for (int s:new int[]{-1,1}) {
            g.fill(4*s,-42,5*s,-18,AQUA);
            g.fill(4*s,-42,14*s,-41,AQUA);
        }
        for (int y=-28;y<=28;y++) {
            int r=(int)Math.round(Math.sqrt(28*28-y*y));
            g.fill(-r,y,r,y+1,0xFF174253);
            g.fill(-r,y,-r+1,y+1,AQUA);
            g.fill(r-1,y,r,y+1,AQUA);
        }
        g.renderOutline(24,-28,9,19,AQUA);
        g.fill(23,-11,31,-5,AQUA);
        g.fill(-32,-2,33,2,0xFF327586);
        g.fill(-2,-22,2,26,0xFF327586);
        g.renderOutline(-8,-7,16,15,AQUA);
        for (int i=-2;i<=2;i++) g.renderOutline(7*i-2,15-i*i,5,5,0xFF78B8D2);
        g.fill(-11,27,12,29,AQUA);
        g.fill(-14,30,15,31,0x5557E4FF);
        g.renderOutline(-21,0,11,9,GOLD);
        g.fill(-37,4,-21,5,GOLD);
        g.fill(-37,4,-36,11,GOLD);
        g.pose().popPose();
    }

    private void confirmPanel(GuiGraphics g) {
        g.fill(10,36,w-10,37,RULE);
        String question=switch (confirm) {
            case BRIBE -> label("bribe_confirm",credits(view.bribe()));
            case SPOOF -> label("spoof_confirm",credits(SpicePacket.SPOOF_COST));
            case BUY_FALCON -> label("buy_confirm",credits(SpicePacket.FALCON_COST));
            default -> label("abandon_confirm");
        };
        draw(g,label("check"),15,63,GOLD,w-30);
        paragraph(g,question,15,85,w-30,4,INK);
    }

    private void draw(GuiGraphics g,String s,int x,int y,int color,int room) {
        if (font.width(s)>room) s=font.plainSubstrByWidth(s,room-font.width("..."))+"...";
        g.drawString(font,s,x,y,color,false);
    }

    private void right(GuiGraphics g,String s,int end,int y,int color) {
        g.drawString(font,s,end-font.width(s),y,color,false);
    }

    private boolean paragraph(GuiGraphics g,String s,int x,int y,int room,int rows,int color) {
        var lines=font.split(Component.literal(s),room);
        for (int i=0;i<Math.min(rows,lines.size());i++)
            g.drawString(font,lines.get(i),x,y+10*i,color,false);
        return lines.size()>rows;
    }

    private final class Control extends Button {
        final Style style;
        boolean selected, installed;
        String value="", detail="";
        int tone=GOLD;

        Control(int x,int y,int width,int height,String label,Style style,Runnable click) {
            super(left+x,top+y,width,height,Component.literal(label),b->click.run(),DEFAULT_NARRATION);
            this.style=style;
        }

        void disable(String reason) {
            active=false;
            setTooltip(Tooltip.create(Component.literal(reason)));
        }

        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial) {
            int x=getX(), y=getY(), w=getWidth(), h=getHeight();
            int accent=accent();
            boolean over=active && isHoveredOrFocused();
            int fg=!active ? DIM : selected ? accent : INK;
            if (style==Style.ROW) {
                g.fill(x,y,x+w,y+h,over ? 0xFF234352 : selected ? 0xFF1D3440 : WELL);
                if (selected) g.fill(x,y,x+2,y+h,accent);
                if (installed) g.fill(x+5,y+h/2-2,x+9,y+h/2+2,AQUA);
                int tx=x+(detail.isEmpty() ? 12 : 8);
                draw(g,getMessage().getString(),tx,y+6,fg,w-(tx-x)-6-(detail.isEmpty() ? font.width(value)+5 : 0));
                if (!detail.isEmpty()) draw(g,detail,tx,y+19,DIM,w-font.width(value)-16);
                right(g,value,x+w-6,y+(detail.isEmpty() ? 6 : 19),tone);
                return;
            }
            if (style==Style.TAB) {
                if (selected || over) g.fill(x,y,x+w,y+h,over ? 0xFF233C48 : WELL);
                if (selected) g.fill(x,y+h-2,x+w,y+h,accent);
            } else if (style==Style.PRIMARY && active) {
                g.fill(x,y,x+w,y+h,over ? INK : accent);
                fg=BLACK;
            } else {
                g.fill(x,y,x+w,y+h,over ? 0xFF263D4C : WELL);
                g.renderOutline(x,y,w,h,over ? AQUA : RULE);
            }
            String s=font.plainSubstrByWidth(getMessage().getString(),w-4);
            g.drawString(font,s,x+(w-font.width(s))/2,y+(h-8)/2,fg,false);
        }
    }
}
