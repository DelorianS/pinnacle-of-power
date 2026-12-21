package com.pinnacle.pop.client;

import com.pinnacle.pop.fleet.FleetCommand;
import com.pinnacle.pop.net.BridgeMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Comparator;

/** A small helm-only panel. Crew actions are one page down so the glass stays clear. */
public final class BridgeControls extends Screen {
    private final BridgeMenu state;
    private int page=-1;
    private boolean confirm;

    private BridgeControls(BridgeMenu state) {
        super(Component.literal("Fleet controls"));
        this.state=state;
    }

    public static void open(BridgeMenu state) {
        var mc=Minecraft.getInstance();
        if(mc.player!=null && mc.level.dimension().location().equals(FleetCommand.DECK) && mc.screen==null)
            mc.setScreen(new BridgeControls(state));
    }

    private void command(String action) {
        onClose();
        if(minecraft.getConnection()!=null) minecraft.getConnection().sendCommand("venator "+action);
    }

    private Button key(int x,int y,int w,String text,Runnable run) {
        return addRenderableWidget(new Button(x,y,w,20,Component.literal(text),b->run.run(),s->s.get()) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial) {
                int x=getX(),y=getY();
                boolean lit=active && isHoveredOrFocused();
                g.fill(x,y,x+getWidth(),y+20,lit?0xff225465:0xff132c3e);
                g.fill(x,y,x+2,y+20,lit?0xffa2ffff:0xff347285);
                g.drawCenteredString(font,getMessage(),x+getWidth()/2,y+6,active?lit?0xffffff:0xc2ebed:0x8894a3);
            }
        });
    }

    @Override protected void init() {
        clearWidgets();
        int x=width/2-104,y=height/2-32;
        if(page<0) {
            String flight=state.landed()?confirm?"Confirm takeoff":"Take off":state.strip()?"Land at starport":"No capital strip";
            key(x,y,208,flight,()->{
                if(state.ashore()>0 && !confirm) {confirm=true;init();}
                else command(state.landed()?"takeoff":"land");
            }).active=state.strip();
            key(x,y+24,102,"Crew  /  "+state.aboard().size(),()->{page=0;confirm=false;init();});
            key(x+106,y+24,102,state.landed()?"Exit to pier":"Pilot",()->command(state.landed()?"leave":"helm"));
            key(x,y+48,208,"Back to deck",this::onClose);
            return;
        }
        var roster=minecraft.getConnection().getOnlinePlayers().stream().map(i->i.getProfile())
                .filter(p->!p.getId().equals(minecraft.player.getUUID()) && p.getName().matches("[A-Za-z0-9_]{1,16}"))
                .sorted(Comparator.comparing(p->p.getName(),String.CASE_INSENSITIVE_ORDER)).toList();
        page=Math.min(page,Math.max(0,(roster.size()-1)/2));
        if(roster.isEmpty()) key(x,y,208,"No other players online",()->{}).active=false;
        for(int i=0;i<2 && page*2+i<roster.size();i++) {
            var p=roster.get(page*2+i);
            boolean aboard=state.aboard().contains(p.getId());
            key(x,y+24*i,208,(aboard?"Dismiss   ":"Invite   ")+p.getName(),
                    ()->command((aboard?"dismiss ":"invite ")+p.getName()));
        }
        key(x,y+48,36,"<",()->{page--;init();}).active=page>0;
        key(x+40,y+48,128,"Back to helm",()->{page=-1;init();});
        key(x+172,y+48,36,">",()->{page++;init();}).active=page*2+2<roster.size();
    }

    @Override public boolean isPauseScreen() {return false;}
    @Override public void tick() {
        if(minecraft.player==null || !minecraft.player.isAlive() || !DeckView.atWindow(minecraft)) onClose();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        int x=width/2-114,y=height/2-72;
        g.fill(x,y,x+228,y+144,0xf1091625);
        g.fill(x,y,x+228,y+2,0xff72eddd);
        g.drawString(font,DeckView.designation()+(page<0?"   /   FLIGHT DECK":"   /   CREW"),x+10,y+10,0x73e8d7);
        String status=DeckView.name(state.planet())+(state.landed()?"   /   DOCKED":"   /   ORBIT");
        g.drawString(font,font.plainSubstrByWidth(status,208),x+10,y+24,0xc3d5df);
        String hint=page>=0?"Invitations last two minutes":state.ashore()>0?
                state.ashore()+" ashore   /   Takeoff ends passes":state.landed()?"Walk out via the gold hatch":"Esc returns to the bridge";
        g.drawString(font,hint,x+10,y+121,state.ashore()>0?0xffc278:0x96b8c8);
        super.render(g,mx,my,partial);
    }
}
