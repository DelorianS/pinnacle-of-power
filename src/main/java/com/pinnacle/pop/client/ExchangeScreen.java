package com.pinnacle.pop.client;

import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.net.ConsoleAction;
import com.pinnacle.pop.space.Exchange;
import com.pinnacle.pop.space.PortMarkets;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Optional;

/** Trade desk: sell goods on the left, buy stock on the right. Shift-click trades a stack. */
public final class ExchangeScreen extends Screen {
    private static final int ROW = 21, TOP = 46;
    private final List<Exchange.Offer> goods, stock;
    private final int[] scroll = new int[2];
    private Button withdraw;

    public ExchangeScreen(List<Exchange.Offer> offers) {
        super(Component.translatable("screen.pinnacleofpower.exchange"));
        goods = offers.stream().filter(o -> !o.buying()).toList();
        stock = offers.stream().filter(Exchange.Offer::buying).toList();
    }

    private int columnWidth() { return Math.min(190, (width - 30) / 2); }
    private int columnX(int c) { return c == 0 ? width / 2 - columnWidth() - 5 : width / 2 + 5; }
    private int rows() { return Math.max(1, (height - TOP - 40) / ROW); }
    private List<Exchange.Offer> column(int c) { return c == 0 ? goods : stock; }

    @Override protected void init() {
        boolean market=PortMarkets.port(minecraft.player.level().dimension().location())!=null;
        addRenderableWidget(Button.builder(Component.translatable("key.pinnacleofpower.freight"), b -> SpaceClient.freight())
                .bounds(width-97,9,87,19).build());
        int w = columnWidth();
        withdraw = addRenderableWidget(Button.builder(Component.translatable("screen.pinnacleofpower.withdraw", Exchange.CHIP),
                        b -> SpaceClient.send(new ConsoleAction(ConsoleAction.Kind.WITHDRAW, Galaxy.HOME, 1)))
                .bounds(columnX(0), height - 28, w, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.pinnacleofpower.apartments"), b -> ApartmentScreen.request())
                .bounds(market ? width-172 : columnX(1) + w - 70, 8, 70, 18).build());
        boolean aboard = minecraft.player != null && minecraft.player.getVehicle() instanceof Starship;
        addRenderableWidget(Button.builder(Component.translatable(aboard ? "screen.pinnacleofpower.galaxy" : "gui.done"), b -> {
            if (aboard) SpaceClient.send(new ConsoleAction(ConsoleAction.Kind.MAP)); else onClose();
        }).bounds(columnX(1), height - 28, w, 20).build());
    }

    private int held(Item item) {
        int count = 0;
        for (ItemStack s : minecraft.player.getInventory().items) if (s.is(item) && !s.hasTag()) count += s.getCount();
        return count;
    }

    private Exchange.Offer at(double mx, double my) {
        int i = Mth.floor((my - TOP) / ROW);
        if (i < 0 || i >= rows()) return null;
        for (int c = 0; c < 2; c++) {
            if (mx < columnX(c) || mx >= columnX(c) + columnWidth()) continue;
            int row = i + scroll[c];
            return row < column(c).size() ? column(c).get(row) : null;
        }
        return null;
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        g.fillGradient(0, 0, width, height, 0xB0081420, 0xD005080F);
        withdraw.active = SpaceClient.balance() >= Exchange.CHIP;
        var port=PortMarkets.port(minecraft.player.level().dimension().location());
        if (port!=null) {
            int x=columnX(0), end=columnX(1)+columnWidth();
            g.fillGradient(x-4,4,end+4,32,0xE0173341,0xB0091621);
            g.fill(x-4,31,end+4,32,0xFF488881);
            g.fill(x-4,31,x+28,32,0xFFFFBC66);
            g.drawString(font,font.plainSubstrByWidth("✦ "+port.name(),Math.max(50,width-180-x)),x,10,0xFFFFD58A);
        } else g.drawCenteredString(font, title, width / 2, 10, 0xFFE8FFFB);
        if (port!=null) g.drawString(font,SpaceClient.credits(SpaceClient.balance()),columnX(0),21,0xFF95F3DC);
        else g.drawCenteredString(font,SpaceClient.credits(SpaceClient.balance()),width/2,21,0xFFFFD58A);
        var hovered = at(mx, my);
        for (int c = 0; c < 2; c++) {
            int x = columnX(c), w = columnWidth();
            g.drawString(font, Component.translatable("screen.pinnacleofpower." + (c == 0 ? "sell" : "buy")), x, TOP - 12, 0xFF62E6D3);
            for (int r = 0; r < rows() && r + scroll[c] < column(c).size(); r++) {
                var offer = column(c).get(r + scroll[c]);
                int y = TOP + r * ROW, held = c == 0 ? held(offer.item()) : 0;
                boolean can = c == 0 ? held > 0 : SpaceClient.balance() >= offer.price();
                g.fill(x, y, x + w, y + ROW - 2, offer == hovered ? 0xD01D3344 : 0xC00D1722);
                if (offer.item()==SpaceRegistry.NUTRITION_BAR.get()) g.fill(x,y,x+2,y+ROW-2,0xFFFFBC66);
                g.renderItem(offer.item().getDefaultInstance(), x + 2, y + 1);
                String price = SpaceClient.credits(offer.price()).getString();
                String label = font.plainSubstrByWidth((held > 0 ? held + "x " : "") + offer.item().getDescription().getString(),
                        w - 30 - font.width(price));
                g.drawString(font, label, x + 22, y + 6, can ? 0xFFFFFFFF : 0xFF6E7B88);
                g.drawString(font, price, x + w - 4 - font.width(price), y + 6, can ? 0xFFFFD58A : 0xFF7A6B4E);
            }
            int total = column(c).size(), track = rows() * ROW - 2;
            if (total > rows()) {
                int bar = track * rows() / total, from = TOP + (track - bar) * scroll[c] / (total - rows());
                g.fill(x + w + 1, TOP, x + w + 3, TOP + track, 0x60000000);
                g.fill(x + w + 1, from, x + w + 3, from + bar, 0xFF62E6D3);
            }
        }
        super.render(g, mx, my, partial);
        if (hovered!=null && hovered.item()==SpaceRegistry.NUTRITION_BAR.get())
            g.renderTooltip(font,hovered.item().getDefaultInstance(),mx,my);
        else if (hovered != null) g.renderTooltip(font, List.of(hovered.item().getDescription(),
                Component.translatable("screen.pinnacleofpower.trade_hint").withStyle(ChatFormatting.GRAY)), Optional.empty(), mx, my);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        var offer = button == 0 ? at(mx, my) : null;
        if (offer == null) return super.mouseClicked(mx, my, button);
        SpaceClient.send(new ConsoleAction(offer.buying() ? ConsoleAction.Kind.BUY : ConsoleAction.Kind.SELL,
                ForgeRegistries.ITEMS.getKey(offer.item()), hasShiftDown() ? 64 : 1));
        return true;
    }

    @Override public boolean mouseScrolled(double mx, double my, double delta) {
        int c = mx < width / 2f ? 0 : 1;
        scroll[c] = Mth.clamp(scroll[c] - (int) Math.signum(delta), 0, Math.max(0, column(c).size() - rows()));
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (minecraft.options.keyInventory.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override public boolean isPauseScreen() { return false; }
}
