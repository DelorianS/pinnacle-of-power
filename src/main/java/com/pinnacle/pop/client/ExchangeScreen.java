package com.pinnacle.pop.client;

import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.city.NightLine;
import com.pinnacle.pop.net.ConsoleAction;
import com.pinnacle.pop.space.Exchange;
import com.pinnacle.pop.space.Credits;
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
import java.util.Locale;
import java.util.Optional;

/** Trade desk: sell goods on the left, buy stock on the right. Shift-click trades a stack. */
public final class ExchangeScreen extends Screen {
    private static final int ROW = 22, GOLD = 0xFFFFCE70, CYAN = 0xFF6DE6D4;
    private final List<Exchange.Offer> offers;
    private boolean supplies, split;
    private int top, bottom;
    private int lastBalance = -1, change;
    private long changeUntil;
    private Button galactic, provisions;
    private List<Exchange.Offer> goods, stock;
    private final int[] scroll = new int[2];
    private Button withdraw;

    public ExchangeScreen(List<Exchange.Offer> offers) {
        super(Component.translatable("screen.pinnacleofpower.exchange"));
        this.offers = List.copyOf(offers);
    }

    private static boolean supply(Exchange.Offer offer) {
        var id = ForgeRegistries.ITEMS.getKey(offer.item());
        return id != null && id.getNamespace().equals("minecraft");
    }

    private void page(boolean basic) {
        supplies = basic;
        var visible = offers.stream().filter(o -> !split || supply(o)==basic).toList();
        goods = visible.stream().filter(o -> !o.buying()).toList();
        stock = visible.stream().filter(Exchange.Offer::buying).toList();
        scroll[0] = scroll[1] = 0;

    }

    private int columnWidth() { return Math.min(219, (width - 34) / 2); }
    private int columnX(int c) { return c == 0 ? width / 2 - columnWidth() - 5 : width / 2 + 5; }
    private int rows() { return Math.max(1, (Math.min(360,height) - 112) / ROW); }
    private List<Exchange.Offer> column(int c) { return c == 0 ? goods : stock; }

    @Override protected void init() {
        top = (height - rows()*ROW - 110)/2;
        bottom = top+75+rows()*ROW;
        int start = columnX(0), end = columnX(1) + columnWidth();
        // Night Line merchants have deliberately small, specialized menus.
        split = NightLine.shop(minecraft.player)==null && offers.stream().anyMatch(ExchangeScreen::supply)
                && offers.stream().anyMatch(o -> !supply(o));
        int half = (end-start-158)/2;
        galactic = addRenderableWidget(Button.builder(Component.literal("Galactic"), b -> page(false))
                .bounds(start,top+34,half,18).build(HoloButton::new));
        provisions = addRenderableWidget(Button.builder(Component.literal("Supplies"), b -> page(true))
                .bounds(start+half+2,top+34,half,18).build(HoloButton::new));
        galactic.visible = provisions.visible = split;
        page(supplies);
        addRenderableWidget(Button.builder(Component.translatable("key.pinnacleofpower.freight"), b -> SpaceClient.freight())
                .bounds(end-74,top+34,74,18).build(HoloButton::new));
        int w = columnWidth();
        withdraw = addRenderableWidget(Button.builder(Component.translatable("screen.pinnacleofpower.withdraw", Exchange.CHIP),
                        b -> SpaceClient.send(new ConsoleAction(ConsoleAction.Kind.WITHDRAW, Galaxy.HOME, 1)))
                .bounds(columnX(0), bottom + 6, w, 20).build(HoloButton::new));
        addRenderableWidget(Button.builder(Component.translatable("screen.pinnacleofpower.apartments"), b -> ApartmentScreen.request())
                .bounds(end-151, top+34, 75, 18).build(HoloButton::new));
        boolean aboard = minecraft.player != null && minecraft.player.getVehicle() instanceof Starship;
        addRenderableWidget(Button.builder(Component.translatable(aboard ? "screen.pinnacleofpower.galaxy" : "gui.done"), b -> {
            if (aboard) SpaceClient.send(new ConsoleAction(ConsoleAction.Kind.MAP)); else onClose();
        }).bounds(columnX(1), bottom + 6, w, 20).build(HoloButton::new));
    }

    private int held(Item item) {
        int count = 0;
        for (ItemStack s : minecraft.player.getInventory().items) if (s.is(item) && !s.hasTag()) count += s.getCount();
        var crafting = minecraft.player.inventoryMenu.getCraftSlots();
        for (int i = 0; i < crafting.getContainerSize(); i++) {
            var stack = crafting.getItem(i);
            if (stack.is(item) && !stack.hasTag()) count += stack.getCount();
        }
        return count;
    }

    private Exchange.Offer at(double mx, double my) {
        int i = Mth.floor((my - top - 75) / ROW);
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
        int start = columnX(0), end = columnX(1) + columnWidth();
        g.fill(start-7,top-3,end+7,bottom+32,0xF5050F19);
        g.fillGradient(start-6,top-2,end+6,top+30,0xFF18374B,0xFF0A1929);
        g.fill(start-6,top-2,end+6,top-1,0xFF467188);
        g.fill(start-6,top-2,start+34,top-1,CYAN);
        g.fill(start-6,top+29,end+6,top+30,0xFF28485E);
        var shop = NightLine.shop(minecraft.player);
        String name = shop!=null ? shop.name : port == null ? "Outer Rim" : port.name();
        int amount = SpaceClient.balance();
        long now = net.minecraft.Util.getMillis();
        if (lastBalance>=0 && lastBalance!=amount) {
            change=amount-lastBalance;
            changeUntil=now+1900;
        }
        lastBalance=amount;
        String caption = now<changeUntil ? String.format(Locale.ROOT,"%+,d",change) : "CREDITS";
        int ledger = end-CreditDisplay.width(amount)-font.width(caption)-13;
        g.fill(ledger-6,top+3,end+2,top+26,0xFF101C25);
        g.fill(ledger-6,top+3,ledger-4,top+26,GOLD);
        int dx = end-3-CreditDisplay.width(amount);
        CreditDisplay.draw(g,dx,top+9,amount);
        g.drawString(font,caption,ledger,top+11,now>=changeUntil ? 0xFFDDB881 : change>0 ? CYAN : 0xFFFF986F,false);
        // Paired chevrons and a cyan transfer line.
        for (int i=0;i<5;i++) {
            int off=Math.abs(i-2);
            g.fill(start+14-off,top+6+i,start+16-off,top+7+i,CYAN);
            g.fill(start+off,top+14+i,start+off+2,top+15+i,GOLD);
        }
        g.fill(start+2,top+8,start+15,top+9,CYAN);
        g.fill(start+1,top+16,start+14,top+17,GOLD);
        String headingText = "GALACTIC  /  EXCHANGE";
        if (font.width(headingText)>ledger-start-34) headingText=title.getString().toUpperCase(Locale.ROOT);
        g.drawString(font,headingText,start+23,top+5,0xFFE6F6FF,false);
        g.drawString(font,font.plainSubstrByWidth(name,ledger-start-34),start+23,top+17,0xFF84C9D8,false);
        if (split) {
            int x = supplies ? provisions.getX() : galactic.getX();
            g.fill(x,top+52,x+galactic.getWidth(),top+54,CYAN);
        } else g.drawString(font,title,start,top+39,CYAN,false);
        int first = top+75;
        var hovered = at(mx, my);
        for (int c = 0; c < 2; c++) {
            int x = columnX(c), w = columnWidth();
            Component heading = shop==null ? Component.translatable("screen.pinnacleofpower." + (c == 0 ? "sell" : "buy"))
                    : Component.literal(c==0 ? "Sell supplies" : shop==NightLine.Stop.DINER ? "Order food" : "Buy goods");
            int accent=c==0 ? CYAN : GOLD;
            g.fill(x,first-17,x+w,first-2,c==0 ? 0xFF0D2E33 : 0xFF2A2521);
            g.fill(x,first-17,x+2,first-2,accent);
            g.drawString(font,heading.getString().toUpperCase(Locale.ROOT),x+6,first-13,accent,false);
            String range=column(c).isEmpty() ? "0" : (scroll[c]+1)+"–"+Math.min(scroll[c]+rows(),column(c).size())+" / "+column(c).size();
            g.drawString(font,range,x+w-5-font.width(range),first-13,0xFFB3CADA,false);
            if (column(c).isEmpty()) g.drawCenteredString(font,"No listings",x+w/2,first+10,0xFF889FB0);
            for (int r = 0; r < rows() && r + scroll[c] < column(c).size(); r++) {
                var offer = column(c).get(r + scroll[c]);
                int y = first + r * ROW, held = c == 0 ? held(offer.item()) : 0;
                boolean can = quantity(offer, held) > 0;
                g.fill(x,y,x+w,y+ROW-1,offer==hovered ? 0xFF244259 : r%2==0 ? 0xFF102130 : 0xFF0C1B29);
                g.fill(x,y,x+22,y+ROW-1,0xFF193042);
                if (offer==hovered) g.fill(x,y,x+2,y+ROW-1,accent);
                g.renderItem(offer.item().getDefaultInstance(), x + 3, y + 2);
                String price = String.format(Locale.ROOT,"%,d",offer.price());
                int priceX=x+w-5-font.width(price), room=priceX-x-39;
                String label=(held>0 ? held+"× " : "")+product(offer).getString();
                if (font.width(label)>room) label=font.plainSubstrByWidth(label,room-font.width("…"))+"…";
                g.drawString(font,label,x+26,y+7,can ? 0xFFF4FBFF : 0xFF98B2C4,false);
                int tint=can ? accent : 0xFF92A4AE;
                CreditDisplay.mark(g,priceX-9,y+7,tint);
                g.drawString(font,price,priceX,y+7,tint,false);
            }
            int total = column(c).size(), track = rows() * ROW - 2;
            if (total > rows()) {
                int bar = track * rows() / total, from = first + (track - bar) * scroll[c] / (total - rows());
                g.fill(x + w + 1, first, x + w + 3, first + track, 0x60000000);
                g.fill(x + w + 1, from, x + w + 3, from + bar, accent);
            }
        }
        super.render(g, mx, my, partial);
        if (hovered != null) {
            var lines = new java.util.ArrayList<Component>();
            lines.add(product(hovered));
            if (hovered.item() instanceof com.pinnacle.pop.item.BlasterItem)
                lines.add(Component.translatable(hovered.item().getDescriptionId()+".hint").withStyle(ChatFormatting.AQUA));
            if (!product(hovered).equals(hovered.item().getDescription()))
                lines.add(hovered.item().getDescription().copy().withStyle(ChatFormatting.GRAY));
            var plate = com.pinnacle.pop.armor.Plating.material(hovered.item().getDefaultInstance());
            if (plate!=null) lines.add(plate.effect());
            if (hovered.item() instanceof net.minecraft.world.item.ArmorItem armor) {
                lines.add(Component.translatable("plating.pinnacleofpower.armor",armor.getDefense(),armor.getToughness())
                        .withStyle(ChatFormatting.AQUA));
                var id=ForgeRegistries.ITEMS.getKey(armor);
                if (id!=null && id.getNamespace().equals("swplanets")) lines.add(Component.literal("SW Planets").withStyle(ChatFormatting.GRAY));
                if (id!=null && id.getNamespace().equals("star_wars_expansion")) lines.add(Component.literal("Star Wars Expansion").withStyle(ChatFormatting.GRAY));
            }
            if (hovered.item() == SpaceRegistry.NUTRITION_BAR.get())
                lines.add(Component.translatable(hovered.item().getDescriptionId() + ".hint").withStyle(ChatFormatting.GRAY));
            int owned = hovered.buying() ? 0 : held(hovered.item()), count = quantity(hovered, owned);
            if (count > 0) {
                String verb = hovered.buying() ? "Click to buy " : "Click to sell ";
                lines.add(Component.literal(verb + count + "  •  ").append(SpaceClient.credits(count * hovered.price()))
                        .withStyle(ChatFormatting.GOLD));
                if (!hasShiftDown()) lines.add(Component.literal("Hold Shift for bulk trade").withStyle(ChatFormatting.GRAY));
            } else {
                String reason = hovered.buying() ? "Insufficient credits" : owned == 0 ? "None to sell" : "Credit limit reached";
                lines.add(Component.literal(reason).withStyle(ChatFormatting.RED));
            }
            g.renderTooltip(font, lines, Optional.empty(), mx, my);
        }
    }

    private Component product(Exchange.Offer offer) {
        String dish = PortMarkets.dish(offer.item());
        if (dish!=null && offer.buying() && NightLine.shop(minecraft.player)==NightLine.Stop.DINER)
            return Component.literal(dish);
        return offer.item().getDescription();
    }

    private int quantity(Exchange.Offer offer, int owned) {
        int limit = offer.buying() ? Math.min(offer.item().getDefaultInstance().getMaxStackSize(), SpaceClient.balance() / offer.price())
                : Math.min(owned, (Credits.MAX - SpaceClient.balance()) / offer.price());
        return Math.min(hasShiftDown() ? 64 : 1, limit);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        var offer = button == 0 ? at(mx, my) : null;
        if (offer == null) return super.mouseClicked(mx, my, button);
        int count = quantity(offer, offer.buying() ? 0 : held(offer.item()));
        if (count == 0) return true;
        SpaceClient.send(new ConsoleAction(offer.buying() ? ConsoleAction.Kind.BUY : ConsoleAction.Kind.SELL,
                ForgeRegistries.ITEMS.getKey(offer.item()), count));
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
