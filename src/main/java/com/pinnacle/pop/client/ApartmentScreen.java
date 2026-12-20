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

/** Apartment listings: homes on the left, the chosen one with its price and directions on the right. */
public final class ApartmentScreen extends Screen {
    private static final int ROW = 13, LIST = 126;
    private static final ResourceLocation CHEAP = picture("cheap"), LUXURY = picture("luxury");
    private HomePacket view;
    private int selected, left, top, w, h;
    private boolean confirming;
    private Button buy;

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
        // A purchase answer that arrives after the player has closed the page should not open it again.
        else if (view.deal() < 0) mc.setScreen(new ApartmentScreen(view));
    }

    public static void request() { Network.CH.sendToServer(new HomePacket.Request(false,-1,0)); }

    private void accept(HomePacket next) {
        view = next;
        confirming = false;
        if (next.selected() >= 0 && next.selected() < HomePlan.UNITS.size()) selected = next.selected();
    }

    @Override protected void init() {
        w = Math.min(width-12,410);
        h = Math.min(height-12,228);
        left = (width-w)/2;
        top = (height-h)/2;
        int x = left+LIST+8, room = w-LIST-16;
        buy = addRenderableWidget(Button.builder(Component.empty(),b -> {
            if (!confirming) {
                confirming = true;
                return;
            }
            confirming = false;
            Network.CH.sendToServer(new HomePacket.Request(true,selected,view.price(unit().tier())));
        }).bounds(x,top+h-24,room-44,18).build(HoloButton::new));
        addRenderableWidget(Button.builder(Component.translatable("gui.done"),b -> onClose()).bounds(x+room-40,top+h-24,40,18).build(HoloButton::new));
    }

    private Unit unit() { return HomePlan.UNITS.get(selected); }
    private int rowY(Unit unit) { return top+34+unit.id()*ROW+(unit.tier() == Tier.LUXURY ? 16 : 0); }

    private static Component text(String key, Object... args) { return Component.translatable("homes.pinnacleofpower."+key,args); }

    private static Component status(HomePacket.Row row) {
        return row.mine() ? text("yours") : !row.owner().isEmpty() ? text("owner",row.owner()) : row.open() ? text("free") : text("closed");
    }
    private static int tint(HomePacket.Row row) {
        return row.mine() ? 0xFF62E6D3 : !row.owner().isEmpty() ? 0xFFD08A72 : row.open() ? 0xFF9BE08A : 0xFF8B98A4;
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        g.fillGradient(left,top,left+w,top+h,0xF0101B26,0xF0070C13);
        g.fill(left,top,left+w,top+1,0xFF62E6D3);
        g.drawString(font,title,left+8,top+6,0xFFE8FFFB);
        var money = SpaceClient.credits(view.balance());
        g.drawString(font,money,left+w-8-font.width(money),top+6,0xFFFFD58A);

        for (Unit unit : HomePlan.UNITS) {
            int y = rowY(unit);
            if (unit.number() == 1) g.drawString(font,text(unit.tier() == Tier.CHEAP ? "tier.cheap" : "tier.luxury"),left+8,y-11,0xFF62E6D3);
            boolean over = mx >= left+4 && mx < left+LIST && my >= y && my < y+ROW;
            if (unit.id() == selected || over) g.fill(left+4,y,left+LIST,y+ROW-1,unit.id() == selected ? 0xC01F4454 : 0x801D3344);
            g.fill(left+8,y+4,left+12,y+8,tint(view.rows().get(unit.id())));
            g.drawString(font,font.plainSubstrByWidth(Homes.name(unit).getString(),LIST-20),left+16,y+2,0xFFDDE8EA);
        }

        var unit = unit();
        var row = view.rows().get(selected);
        int x = left+LIST+8, room = w-LIST-16, y = top+20;
        // Three lines of directions, the outcome line and the buttons keep their place on small windows.
        int tall = Math.min(room*9/16,h-124), wide = tall*16/9;
        g.blit(unit.tier() == Tier.CHEAP ? CHEAP : LUXURY,x+(room-wide)/2,y,wide,tall,0,0,480,270,480,270);
        g.renderOutline(x+(room-wide)/2-1,y-1,wide+2,tall+2,0xFF36505C);
        y += tall+5;
        var price = SpaceClient.credits(view.price(unit.tier()));
        g.drawString(font,font.plainSubstrByWidth(Homes.name(unit).getString(),room-font.width(price)-4),x,y,0xFFFFFFFF);
        g.drawString(font,price,x+room-font.width(price),y,0xFFFFD58A);
        g.drawString(font,status(row),x,y+11,tint(row));
        g.drawWordWrap(font,text(unit.tier() == Tier.CHEAP ? "way.cheap" : "way.luxury",
                text(unit.lot() > 0 ? "south" : "north"),HomePlan.X,unit.lot()),x,y+23,room,0xFF9FB4BA);

        boolean sale = row.open() && row.owner().isEmpty();
        boolean afford = view.balance() >= view.price(unit.tier());
        buy.active = sale && afford && view.counter();
        if (!buy.active) confirming = false;
        buy.setMessage(confirming ? text("confirm",price) : !sale ? text(row.mine() ? "yours" : row.owner().isEmpty() ? "unavailable" : "sold")
                : !view.counter() ? text("counter") : afford ? text("buy",price) : text("deal.poor"));
        var deals = Homes.Deal.values();
        if (view.deal() >= 0 && view.deal() < deals.length && view.selected() == selected)
            g.drawString(font,text("deal."+deals[view.deal()].name().toLowerCase(Locale.ROOT)),x,top+h-36,
                    deals[view.deal()] == Homes.Deal.SOLD ? 0xFF62E6D3 : 0xFFFF9A7A);
        super.render(g,mx,my,partial);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && mx >= left+4 && mx < left+LIST) for (Unit unit : HomePlan.UNITS) {
            if (my < rowY(unit) || my >= rowY(unit)+ROW) continue;
            selected = unit.id();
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
