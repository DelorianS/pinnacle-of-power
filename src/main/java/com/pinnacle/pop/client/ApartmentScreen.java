package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.HomePlan;
import com.pinnacle.pop.city.HomePlan.Tier;
import com.pinnacle.pop.city.HomePlan.Unit;
import com.pinnacle.pop.city.Homes;
import com.pinnacle.pop.net.HomePacket;
import com.pinnacle.pop.net.Network;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/** The server quotes each purchase, including any earned housing credit. */
public final class ApartmentScreen extends Screen {
    private static final int ROW = 13, LIST = 110;
    private static final int AQUA = 0xFF72E7D8, GOLD = 0xFFFFCE81, DIM = 0xFFA2BDC7, RED = 0xFFFF9981;
    private static final ResourceLocation CHEAP = picture("cheap"), LUXURY = picture("luxury");
    private HomePacket view;
    private int selected, left, top, w, h;
    private boolean confirming, pending;
    private Button buy, tour;

    private static ResourceLocation picture(String name) {
        return ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"textures/gui/apartment_"+name+".png");
    }

    private ApartmentScreen(HomePacket view) {
        super(Component.translatable("screen.pinnacleofpower.apartments"));
        accept(view);
    }

    public static void show(HomePacket view) {
        SpaceClient.balance(view.balance());
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof ApartmentScreen open) open.accept(view);
        else if (view.deal() < 0) mc.setScreen(new ApartmentScreen(view));
    }

    public static void request() { Network.CH.sendToServer(new HomePacket.Request(HomePacket.Action.LIST,-1,0)); }

    private void accept(HomePacket next) {
        view = next;
        pending = confirming = false;
        if (next.selected() >= 0 && next.selected() < HomePlan.UNITS.size()) selected = next.selected();
        else for (Unit unit : HomePlan.UNITS) {
            if (next.rows().get(unit.id()).mine()) { selected = unit.id(); break; }
        }
    }

    @Override protected void init() {
        w = Math.min(width-12,432);
        h = Math.min(height-12,254);
        left = (width-w)/2;
        top = (height-h)/2;
        int x = left+LIST+8, room = w-LIST-16, bottom = top+h-24;
        tour = addRenderableWidget(Button.builder(text("tour"),b -> {
            if (confirming) { confirming = false; return; }
            Network.CH.sendToServer(new HomePacket.Request(HomePacket.Action.VISIT,selected,0));
            onClose();
        }).bounds(x,bottom,48,18).build(HoloButton::new));
        buy = addRenderableWidget(Button.builder(Component.empty(),b -> {
            if (pending) return;
            if (!confirming) { confirming = true; return; }
            pending = true;
            confirming = false;
            Network.CH.sendToServer(new HomePacket.Request(HomePacket.Action.BUY,selected,view.price(unit().tier())));
        }).bounds(x+52,bottom,room-52,18).build(HoloButton::new));
        addRenderableWidget(Button.builder(Component.translatable("gui.done"),b -> onClose())
                .bounds(left+7,bottom,LIST-14,18).build(HoloButton::new));
    }

    private Unit unit() { return HomePlan.UNITS.get(selected); }
    private int rowY(Unit unit) { return top+32+unit.id()*ROW+(unit.tier() == Tier.LUXURY ? 14 : 0); }
    private static Component text(String key, Object... args) { return Component.translatable("homes.pinnacleofpower."+key,args); }

    private static Component status(HomePacket.Row row) {
        return row.mine() ? text("yours") : !row.owner().isEmpty() ? text("owner",row.owner()) : row.open() ? text("free") : text("closed");
    }
    private static int tint(HomePacket.Row row) {
        return row.mine() ? AQUA : !row.owner().isEmpty() ? 0xFFD08A72 : row.open() ? 0xFF9BE08A : 0xFF8B98A4;
    }

    private void line(GuiGraphics g, Component label, int x, int y, int room, int color) {
        String value = label.getString();
        if (font.width(value)>room) value = font.plainSubstrByWidth(value,room-7)+"…";
        g.drawString(font,value,x,y,color,false);
    }

    private void amount(GuiGraphics g, String key, int value, int x, int y, int room, int color) {
        var money = SpaceClient.credits(value);
        int end = x+room-font.width(money);
        line(g,text(key),x,y,end-x-4,DIM);
        g.drawString(font,money,end,y,color,false);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        g.fillGradient(left,top,left+w,top+h,0xFC112634,0xFC070F18);
        g.fill(left,top,left+w,top+1,AQUA);
        g.fill(left+LIST,top+18,left+LIST+1,top+h-5,0xFF294453);
        g.drawString(font,title,left+8,top+6,0xFFE8FFFB);
        var money = SpaceClient.credits(view.balance());
        g.drawString(font,money,left+w-8-font.width(money),top+6,GOLD);
        for (Unit u : HomePlan.UNITS) {
            int y = rowY(u);
            if (u.number() == 1) g.drawString(font,text(u.tier() == Tier.CHEAP ? "tier.cheap" : "tier.luxury"),left+8,y-11,AQUA,false);
            boolean over = mx >= left+4 && mx < left+LIST && my >= y && my < y+ROW;
            if (u.id() == selected || over) g.fill(left+4,y,left+LIST-3,y+ROW-1,u.id() == selected ? 0xFF205069 : 0xFF1D3344);
            g.fill(left+8,y+4,left+12,y+8,tint(view.rows().get(u.id())));
            line(g,text(u.tier() == Tier.CHEAP ? "flat" : "suite",u.number()),left+16,y+2,LIST-21,0xFFDDE8EA);
        }
        Unit u = unit();
        var row = view.rows().get(selected);
        boolean flat = u.tier() == Tier.CHEAP;
        boolean sale = row.open() && row.owner().isEmpty();
        boolean limit = HomePlan.UNITS.stream().anyMatch(other -> other.tier()==u.tier() && view.rows().get(other.id()).mine());
        int list = view.listPrice(u.tier()), due = view.price(u.tier()), after = view.balance()-due;
        int x = left+LIST+8, room = w-LIST-16, y = top+20, tall = h-146;
        int crop = Math.min(270,480*tall/room);
        g.blit(flat ? CHEAP : LUXURY,x,y,room,tall,0,(270-crop)/2,480,crop,480,270);
        g.fillGradient(x,y+tall-28,x+room,y+tall,0,0xFA050E16);
        line(g,Homes.name(u),x+5,y+tall-12,room-10,0xFFFFFFFF);
        y += tall+5;
        line(g,row.guest() ? text("visiting",row.owner()) : status(row),x,y,room,tint(row));
        line(g,text("address",text(u.lot()>0 ? "south" : "north"),u.doorX(),u.doorY(),u.doorZ()),x,y+11,room,DIM);
        line(g,text(flat ? "flatFeatures" : "suiteFeatures"),x,y+22,room,DIM);
        g.fill(x,y+34,x+room,y+35,0xFF2D4858);
        if (row.owner().isEmpty()) {
            amount(g,"list",list,x,y+39,room,0xFFFFFFFF);
            amount(g,"applied",list-due,x,y+50,room,AQUA);
            amount(g,after<0 ? "short" : "after",Math.abs(after),x,y+61,room,after<0 ? RED : GOLD);
            if (mx>=x && mx<x+room && my>=y+49 && my<y+60)
                setTooltipForNextRenderPass(font.split(text("fund",SpaceClient.credits(view.fund())),Math.min(220,width-24)));
        } else {
            g.drawWordWrap(font,text(row.mine() ? "living" : "occupied"),x,y+39,room,DIM);
        }
        buy.active = !pending && sale && !limit && after>=0 && view.counter();
        if (!buy.active) confirming = false;
        tour.active = !pending && view.counter() && row.open() && (sale || row.mine() || row.guest());
        tour.setMessage(confirming ? Component.translatable("gui.cancel") : text(row.mine() ? "ride" : row.guest() ? "visit" : "tour"));
        buy.setMessage(confirming ? text("confirm",SpaceClient.credits(due)) : pending ? text("pending")
                : !sale ? text(row.mine() ? "yours" : row.owner().isEmpty() ? "unavailable" : "sold")
                : limit ? text("held") : !view.counter() ? text("counter") : text("buy",SpaceClient.credits(due)));
        Component hint = confirming ? text("final") : !view.counter() || !row.open() ? text("terminal",u.lot())
                : row.mine() ? text("revoke") : limit && sale ? text("deal.limit") : sale ? text("earn") : text("inspect");
        int color = confirming ? GOLD : DIM;
        if (!confirming && view.deal() >= 0 && view.deal() < Homes.Deal.values().length && view.selected() == selected) {
            var result = Homes.Deal.values()[view.deal()];
            hint = text("deal."+result.name().toLowerCase(Locale.ROOT));
            color = result == Homes.Deal.SOLD ? AQUA : RED;
        }
        line(g,hint,x,top+h-36,room,color);
        super.render(g,mx,my,partial);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && mx >= left+4 && mx < left+LIST) for (Unit unit : HomePlan.UNITS) {
            if (my < rowY(unit) || my >= rowY(unit)+ROW) continue;
            if (!pending) selected = unit.id();
            confirming = false;
            return true;
        }
        return super.mouseClicked(mx,my,button);
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (minecraft.options.keyInventory.matches(key,scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key,scan,mods);
    }

    @Override public boolean isPauseScreen() { return false; }
}
