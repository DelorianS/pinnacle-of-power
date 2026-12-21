package com.pinnacle.pop.client;

import com.pinnacle.pop.storage.Vault;
import com.pinnacle.pop.storage.VaultWire;
import com.pinnacle.pop.storage.VaultWire.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

import static com.pinnacle.pop.storage.VaultWire.Action.*;

@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class VaultScreen extends DatapadPage {
    private static final int GOLD=0xffffce80, ICE=0xff8ce8f5, MUTED=0xff99b7c8;
    private static final String[] TABS={"Vault","Hangar","Fleet"};
    private Page data;
    private EditBox search;
    private Button mode,auto;
    private final List<Row> rows=new ArrayList<>();
    private final List<Contact> contacts=new ArrayList<>();
    private int x,y,w,split,cols,lines,tab,page,flash;
    private boolean byCount;
    private int stored, units;

    private VaultScreen(Page data) {
        super(Component.literal("Vault & Hangar"));
        this.data=data;
    }

    @SubscribeEvent public static void inventoryTab(ScreenEvent.Init.Post e) {
        if (!(e.getScreen() instanceof InventoryScreen screen)) return;
        e.addListener(Button.builder(Component.literal("Vault + Hangar"),b->{
            if (Minecraft.getInstance().player.inventoryMenu.getCarried().isEmpty()) open();
        }).bounds(screen.width/2-45,screen.height/2-104,90,16).build(HoloButton::new));
    }

    @SubscribeEvent public static void shortcut(ScreenEvent.KeyPressed.Pre e) {
        if (e.getScreen() instanceof InventoryScreen view && !view.getRecipeBookComponent().isVisible() && PlayerIdClient.OPEN_ID.matches(e.getKeyCode(),e.getScanCode())
                && Minecraft.getInstance().player.inventoryMenu.getCarried().isEmpty()) {
            open();
            e.setCanceled(true);
        }
    }

    private static Contact beacon;

    private static String world(Contact c) {
        return c.world().substring(c.world().indexOf(':')+1).replace('_',' ');
    }

    @SubscribeEvent public static void clear(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) {
        beacon=null;
    }

    @SubscribeEvent public static void navigate(net.minecraftforge.client.event.RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if (beacon==null || p==null || mc.options.hideGui || mc.screen!=null || mc.options.renderDebug) return;
        var target=beacon.pos();
        double dx=target.getX()+.5-p.getX(), dz=target.getZ()+.5-p.getZ();
        int range=(int)Math.sqrt(p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(target)));
        boolean here=p.level().dimension().location().toString().equals(beacon.world());
        if (here && range<8) { beacon=null; return; }
        double angle=net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(Math.atan2(-dx,dz))-p.getYRot());
        String direction=Math.abs(angle)<8 ? "◆" : angle<0 ? "◀" : "▶";
        String line=here ? direction+"  "+range+"m   Y "+target.getY() : world(beacon);
        var g=event.getGuiGraphics();
        int mid=event.getWindow().getGuiScaledWidth()/2;
        int r=mc.font.width(line)/2+6;
        g.fill(mid-r,5,mid+r,19,0xdd081828);
        g.drawCenteredString(mc.font,line,mid,8,ICE);
    }

    static void open() { VaultWire.send(OPEN,0,null); }

    public static void accept(Page data) {
        var mc=Minecraft.getInstance();
        if (mc.screen instanceof VaultScreen screen) {
            screen.data=data;
            screen.flash=50;
            screen.filter();
        } else if (data.opening() && (mc.screen instanceof DatapadScreen || mc.screen instanceof InventoryScreen))
            mc.setScreen(new VaultScreen(data));
    }

    private Button button(int left,int top,int width,String label,String hint,Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label),b->action.run())
                .bounds(left,top,width,16).tooltip(Tooltip.create(Component.literal(hint))).build(HoloButton::new));
    }

    @Override protected void init() {
        w=Math.min(490,width-12);
        lines=Math.min(8,(height-124)/20);
        x=(width-w)/2;
        y=(height-lines*20-116)/2;
        split=x+w-174;
        cols=(split-x-10)/20;
        int left=split-x-10;
        for (int i=0;i<3;i++) {
            int t=i;
            button(x+4+i*left/3,y+22,left/3-1,TABS[i],
                    new String[]{"All stored items","Stored ships • click to retrieve","All deployed ships • click to refresh"}[i],()->{
                tab=t;
                page=0;
                search.setValue("");
                filter();
                if (t==2) open();
            });
        }
        String query=search==null ? "" : search.getValue();
        search=addRenderableWidget(new EditBox(font,x+5,y+43,left-46,14,Component.literal("Find by name")));
        search.setHint(Component.literal("Search…"));
        search.setValue(query);
        search.setResponder(s->{page=0; filter();});
        mode=button(split-48,y+42,42,"Name","Sort by name or quantity",()->{byCount=!byCount;page=0;filter();});
        int foot=y+lines*20+66;
        button(x+4,foot,23,"<","Previous page",()->turn(-1));
        button(split-29,foot,23,">","Next page",()->turn(1));
        button(split+5,y+22,79,"Tidy","Store plain stackable supplies and ships. Keep food, tagged gear, pins and hotbar.",()->send(TIDY,0));
        button(split+87,y+22,81,"Quick stack","Store exact matches already in the vault. Keep pins and hotbar.",()->send(MATCH,0));
        button(split+5,foot,64,"Restock","Refill partial stacks in place, including hotbar and pins.",()->send(RESTOCK,0));
        auto=button(split+72,foot,96,"","Send pickups to storage when your pack is full.",()->send(AUTO,0));
        filter();
    }

    private void filter() {
        String q=search.getValue().strip().toLowerCase(Locale.ROOT);
        stored=units=0;
        for (var r:data.rows()) {
            units+=r.count();
            if (Vault.ship(r.item())) stored+=r.count();
        }
        rows.clear();
        contacts.clear();
        for (var r:data.rows()) if ((tab==0 || Vault.ship(r.item())) && matches(r.item(),q)) rows.add(r);
        for (var c:data.deployed()) if (matches(c.icon(),q)) contacts.add(c);
        Comparator<Row> order=Comparator.comparing(r->r.item().getHoverName().getString(),String.CASE_INSENSITIVE_ORDER);
        if (byCount) order=Comparator.comparingInt(Row::count).reversed().thenComparing(order);
        rows.sort(order.thenComparingInt(Row::id));
        mode.active=tab!=2;
        mode.setMessage(Component.literal(tab==2 ? "Range" : byCount ? "Qty" : "Name"));
        auto.setMessage(Component.literal("Overflow  "+(data.auto() ? "§aON" : "§7OFF")));
        turn(0);
    }

    private boolean matches(ItemStack stack,String q) {
        return q.isEmpty() || stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q);
    }

    private int capacity() { return tab==0 ? cols*lines : lines*20/32; }
    private int size() { return tab==2 ? contacts.size() : rows.size(); }
    private int last() { return Math.max(0,(size()-1)/capacity()); }
    private void turn(int delta) { page=Math.max(0,Math.min(last(),page+delta)); }
    private void send(Action a,int i) { VaultWire.send(a,i,null); }
    @Override public boolean mouseScrolled(double mx,double my,double amount) { turn(amount>0?-1:1); return true; }
    @Override public void tick() {
        search.tick();
        if (flash>0) flash--;
        if (minecraft.player==null || !minecraft.player.isAlive()) exitToWorld();
    }
    @Override public boolean isPauseScreen() { return false; }

    private int bagSlot(int mx,int my) {
        int dx=mx-split-5, dy=my-(y+62+(lines*20-76)/2);
        if (dx<0 || dx>=162 || dy<0 || dy>=76 || dy>=54 && dy<58) return -1;
        return dx/18+(dy>=58 ? 0 : 9+dy/18*9);
    }

    private int cell(int mx,int my) {
        int dx=mx-x-5, dy=my-y-62;
        if (dx<0 || mx>=split-5 || dy<0 || dy>=lines*20) return -1;
        if (tab==0 && dx>=cols*20) return -1;
        int i=tab==0 ? dx/20+dy/20*cols : dy/32;
        int index=page*capacity()+i;
        return i<capacity() && index<size() ? index : -1;
    }

    @Override public boolean mouseClicked(double mx,double my,int button) {
        if (button!=0 && button!=1) return false;
        int slot=bagSlot((int)mx,(int)my), index=cell((int)mx,(int)my);
        if (beacon!=null && mx>=split && mx<split+90 && my>=y+50 && my<y+61) {
            beacon=null;
            return true;
        }
        if (slot>=0) send(button==1 ? PIN : STORE,slot);
        else if (index>=0 && tab==2) {
            var c=contacts.get(index);
            if (button==0 && c.range()<=32 && mx>=split-44) VaultWire.send(DOCK,0,c.id());
            else if (button==0 && c.known()) {
                beacon=c;
                exitToWorld();
            }
        } else if (index>=0) send(button==1 ? ONE : TAKE,rows.get(index).id());
        else return super.mouseClicked(mx,my,button);
        return true;
    }

    private void slot(GuiGraphics g,int a,int b,ItemStack s,int count,boolean hover,boolean pin) {
        int edge=pin ? GOLD : hover ? ICE : s.isEmpty() ? 0xff1c3547 : switch(s.getRarity()) {
            case EPIC -> 0xffcc91ff;
            case RARE -> 0xff65caff;
            case UNCOMMON -> GOLD;
            default -> 0xff3c6172;
        };
        g.fill(a,b,a+18,b+18,edge);
        g.fillGradient(a+1,b+1,a+17,b+17,hover ? 0xff306176 : 0xff112839,0xff071522);
        if (!s.isEmpty()) {
            g.renderItem(s,a+1,b+1);
            if (count<100) g.renderItemDecorations(font,s,a+1,b+1,count<=1 ? null : ""+count);
            else {
                g.pose().pushPose();
                g.pose().translate(a+18,b+12,250);
                g.pose().scale(.70f,.70f,1);
                g.fill(-font.width(""+count)-1,-1,0,9,0xbd041321);
                g.drawString(font,""+count,-font.width(""+count),0,0xffffffff);
                g.pose().popPose();
            }
        }
        if (pin) g.fill(a,b,a+4,b+4,GOLD);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        int foot=y+lines*20+66, right=x+w;
        g.fillGradient(0,0,width,height,0xbb04121e,0xed020710);
        g.fillGradient(x,y,right,foot+44,0xff10293c,0xff06111e);
        g.fill(x,y,right,y+1,0xff377386);
        int pulse=(int)((minecraft.level.getGameTime()%100+partial)*(w-20)/100);
        g.fill(x+pulse,y,x+pulse+20,y+1,ICE);
        g.fill(split,y,split+1,foot+19,0xff29506a);
        g.drawString(font,Wayfinder.type("Vault"),x+5,y+7,GOLD);
        String total=data.rows().size()+" / "+Vault.LIMIT;
        g.drawString(font,total,split-font.width(total)-6,y+7,ICE);
        if (beacon!=null) {
            String stop="Stop tracking";
            g.drawString(font,stop,split+6,y+51,GOLD);
        }
        int span=(split-x-10)/3;
        g.fill(x+4+span*tab,y+38,x+3+span*(tab+1),y+40,GOLD);
        var inv=minecraft.player.getInventory();
        int free=0, hot=bagSlot(mx,my), over=cell(mx,my);
        ItemStack tooltip=ItemStack.EMPTY;
        for (int i=0;i<36;i++) {
            var s=inv.getItem(i);
            if (s.isEmpty()) free++;
            slot(g,split+5+i%9*18,y+62+(lines*20-76)/2+(i<9 ? 58 : (i/9-1)*18),s,s.getCount(),hot==i,(data.pins()&(1L<<i))!=0);
            if (hot==i) tooltip=s;
        }
        g.drawString(font,Wayfinder.type("Field pack"),split+5,y+7,GOLD);
        g.drawString(font,free+" free",right-47,y+7,free<4 ? GOLD : ICE);
        for (int i=0;i<36;i++) g.fill(split+6+i*4,y+46,split+9+i*4,y+49,i<36-free ? ICE : 0xff274358);
        if (lines>=7) {
            int a=split+5, b=y+62+(lines*20-76)/2;
            g.drawString(font,"CARRIED",a,b-13,MUTED);
            String pins=Long.bitCount(data.pins())+" pinned";
            g.drawString(font,pins,right-7-font.width(pins),b-13,GOLD);
            g.fillGradient(a,b+82,right-7,foot-5,0xff112c3c,0xff091927);
            g.drawString(font,"Lv. "+LevelMeter.current().level(),a+4,b+86,ICE);
            String funds=SpaceClient.credits(SpaceClient.balance()).getString();
            g.drawString(font,funds,right-11-font.width(funds),b+86,GOLD);
            if (lines==8) {
                LevelMeter.bar(g,a+4,b+97,154,ICE);
                g.drawString(font,stored+" docked   /   "+data.deployed().size()+" deployed",a+4,b+106,MUTED);
            }
        }
        if (split-x>210) g.drawString(font,String.format(Locale.ROOT,"%,d items",units),x+67,y+7,MUTED);
        int start=page*capacity();
        for (int i=0;i<capacity() && start+i<size();i++) {
            int j=start+i;
            boolean hover=over==j;
            Contact c=tab==2 ? contacts.get(j) : null;
            ItemStack s=c!=null ? c.icon() : rows.get(j).item();
            int count=c!=null ? 1 : rows.get(j).count();
            if (hover) tooltip=s;
            if (tab==0) slot(g,x+5+i%cols*20,y+62+i/cols*20,s,count,hover,false);
            else {
                int a=x+5,b=y+62+i*32;
                g.fillGradient(a,b,split-6,b+30,hover ? 0xff245267 : 0xff163449,0xff0c2031);
                slot(g,a+2,b+5,s,1,hover,false);
                g.drawString(font,font.plainSubstrByWidth(s.getHoverName().getString(),split-a-29),a+23,b+4,0xffedfbff);
                boolean remote=c!=null && c.range()>32;
                String info=c==null ? "Stored ×"+count : remote ? world(c) : c.range()+"m "+c.hull()+"%";
                if (c==null && split-a>232) {
                    var state=s.getTagElement("Docked");
                    int health=state==null ? 100 : Math.round(100-2*state.getFloat("HullDamage"));
                    int drive=state==null ? 100 : state.getInt("IonCharge");
                    info+="   /   Hull "+health+"%   /   Ion "+drive+"%";
                }
                info=font.plainSubstrByWidth(info,split-a-65);
                g.drawString(font,info,a+23,b+17,ICE);
                if (c!=null && c.known()) {
                    g.fill(a+23,b+27,split-10,b+29,0xff2d4752);
                    g.fill(a+23,b+27,a+23+(split-33-a)*c.hull()/100,b+29,c.hull()<30 ? 0xffff8874 : ICE);
                }
                g.drawString(font,c==null ? "Take" : !c.known() ? "—" : remote ? "Find" : "Dock",split-37,b+17,hover ? GOLD : MUTED);
            }
        }
        if (tab==0 && size()>0) {
            for (int i=size()-start;i<capacity();i++) {
                int a=x+5+i%cols*20, b=y+62+i/cols*20;
                g.fill(a,b,a+18,b+18,0x38173044);
                g.fill(a,b,a+4,b+1,0x63315972);
                g.fill(a,b,a+1,b+4,0x63315972);
            }
        }
        if (size()==0) g.drawCenteredString(font,!search.getValue().isBlank() ? "No matches" :
                tab==2 ? "No deployed ships" : tab==1 ? "Hangar empty" : "Click a stack to store", (x+split)/2,y+lines*10+56,MUTED);
        g.drawCenteredString(font,(page+1)+" / "+(last()+1),(x+split)/2,foot+4,ICE);
        g.fill(x+4,foot+20,right-4,foot+21,0xff29506a);
        String hint=hot>=0 ? "Click to store   •   Right-click to pin / release slot" :
                tab==2 ? "Click a ship to track   •   Dock within 32m   •   Fleet to refresh" :
                "Click to take a stack   •   Right-click for one   •   Scroll pages";
        if (tab==2 && over>=0) {
            var c=contacts.get(over);
            hint=!c.known() ? "Visit this ship to update its beacon" :
                    world(c)+"  "+c.pos().toShortString()+"   •   "+(c.range()>32 ? "Track last signal" : "Track  /  Dock");
        }
        String line=flash>0 && !data.message().isEmpty() ? data.message() : hint;
        g.drawCenteredString(font,font.plainSubstrByWidth(line,w-10),x+w/2,foot+28,flash>0 ? GOLD : MUTED);
        super.render(g,mx,my,partial);
        if (!tooltip.isEmpty() && (over<0 || tab==0 || mx<x+26)) g.renderTooltip(font,tooltip,mx,my);
    }
}
