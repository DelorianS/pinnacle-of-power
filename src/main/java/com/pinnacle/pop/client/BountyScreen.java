package com.pinnacle.pop.client;

import com.pinnacle.pop.bounty.Board;
import com.pinnacle.pop.bounty.BountyActor;
import com.pinnacle.pop.bounty.Contract;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

/** A pair of dossiers, one live and one lethal. No pause or remote redemption. */
public final class BountyScreen extends Screen {
    private final Board board;
    private final BountyActor[] models=new BountyActor[2];
    private static final int CYAN=0xFF75E6D3, AMBER=0xFFFFBD69, TEXT=0xFFF6F3DD, MUTED=0xFFA2BDCC;

    public static void open(Board board) {
        var mc=Minecraft.getInstance();
        if (mc.level!=null && mc.player!=null) mc.setScreen(new BountyScreen(board));
    }

    private BountyScreen(Board board) {
        super(Component.literal("Bounty contracts"));
        this.board=board;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override protected void init() {
        for (int i=0;i<2;i++) {
            var j=i==0 ? board.capture() : board.kill();
            models[i]=ModEntities.BOUNTY_ACTOR.get().create(minecraft.level);
            if (models[i]!=null) models[i].portrait(j.ordinal());
            addRenderableWidget(Button.builder(Component.literal(i==0 ? "Accept capture" : "Accept assassination"),b->{
                onClose();
                if (minecraft.getConnection()!=null)
                    minecraft.getConnection().sendCommand("bounty take "+board.contact()+" "+j.ordinal()+" "+board.serial());
            }).bounds(width/2-142+150*i,height/2+76,134,18).build(HoloButton::new));
        }
    }

    @Override public void tick() {
        var contact=minecraft.level==null ? null : minecraft.level.getEntity(board.contact());
        if (contact==null || minecraft.player==null || minecraft.player.distanceToSqr(contact)>36) onClose();
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        renderBackground(g);
        int x=width/2-154,y=height/2-113;
        boolean hard=board.capture().hard;
        g.fill(x,y,x+308,y+226,0xFA09131C);
        g.fill(x,y,x+308,y+2,hard ? AMBER : CYAN);
        g.drawString(font,hard ? "JABBA'S PALACE   /   HIGH RISK" : "GINGAR   /   LOCAL CONTRACTS",x+9,y+9,TEXT);
        String wins=board.wins()+" cleared";
        g.drawString(font,wins,x+298-font.width(wins),y+9,MUTED);
        for (int i=0;i<2;i++) {
            Contract j=i==0 ? board.capture() : board.kill();
            int left=x+6+i*150, col=i==0 ? CYAN : AMBER;
            g.fill(left,y+25,left+146,y+211,0xFF142534);
            g.fill(left,y+25,left+146,y+26,col);
            g.drawString(font,i==0 ? "CAPTURE" : "ASSASSINATE",left+6,y+31,col);
            String pay=(i==0 ? board.livePay() : board.killPay())+" cr";
            g.drawString(font,pay,left+140-font.width(pay),y+31,TEXT);
            g.fill(left+6,y+44,left+47,y+97,0xFF0A1722);
            if (models[i]!=null) InventoryScreen.renderEntityInInventoryFollowsMouse(g,left+26,y+93,22,-8,-4,models[i]);
            g.drawString(font,j.name,left+52,y+47,TEXT);
            g.drawString(font,j.kind(),left+52,y+59,MUTED);
            g.drawString(font,j.armed ? "Armed" : "Runner",left+52,y+71,col);
            g.drawString(font,j.planet(),left+52,y+83,TEXT);
            g.drawWordWrap(font,Component.literal(j.brief),left+6,y+102,134,MUTED);
            String rule=i==0 ? "Unseen beyond "+j.closeRange()+"m. Bind within 3m, empty hand. Avoid witnesses." :
                    "Make the kill. Death or arrest before payment voids the job.";
            g.drawWordWrap(font,Component.literal(rule),left+6,y+145,134,col);
        }
        g.drawCenteredString(font,"Return here within "+board.capture().minutes()+" min   /   ESC to leave",width/2,y+214,MUTED);
        super.render(g,mx,my,partial);
    }
}
