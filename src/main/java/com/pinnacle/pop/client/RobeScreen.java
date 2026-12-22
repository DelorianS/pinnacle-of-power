package com.pinnacle.pop.client;

import com.pinnacle.pop.item.JediCloak.Style;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.RobePacket;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.UUID;
import com.pinnacle.pop.item.SaberBelt;

@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class RobeScreen extends Screen {
    private static final HashMap<UUID,Style> outfits=new HashMap<>();
    private static final String[] DYES={"Umber","Ash","Dawn","Orchid","Jade","Midnight","Crimson","Obsidian","Olive"};
    private static final String[] ART={"Crest","Plain","Solar"};
    private static final String[] LENGTH={"Long","Knee","Short"};
    private static final String[] CUT={"Full robe","Sleeveless","Cloak"};
    private static final int[] TINT={0x925533,0x393448,0xe8d6b5,0x522441,0x144549,0x273e69,0x672123,0x262529,0x576144};
    private final CameraType original;
    private Style preview;
    private int top;

    private static final HashMap<UUID,SaberBelt> belts=new HashMap<>();

    static SaberBelt belt(Player p) {
        return p==Minecraft.getInstance().player ? SaberBelt.of(p) : belts.getOrDefault(p.getUUID(),SaberBelt.EMPTY);
    }

    public static void sync(UUID id,int style,SaberBelt belt) {
        if(belt.empty()) belts.remove(id);
        else belts.put(id,belt);
        if(style<0) outfits.remove(id);
        else outfits.put(id,Style.read(style));
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { outfits.clear(); belts.clear(); }

    static Style style(Player p) {
        var mc=Minecraft.getInstance();
        if(mc.player==p && mc.screen instanceof RobeScreen screen) return screen.preview;
        return outfits.get(p.getUUID());
    }

    static boolean control(Minecraft mc) {
        Style current=style(mc.player);
        if(current==null) mc.player.displayClientMessage(Component.translatable("robe.pop.empty"),true);
        else if(hasControlDown() && !hasShiftDown()) Network.CH.sendToServer(new RobePacket(-1));
        else if(mc.options.keyShift.isDown() || hasShiftDown()) mc.setScreen(new RobeScreen(mc,current));
        else Network.CH.sendToServer(new RobePacket(-2));
        return true;
    }

    public RobeScreen(Minecraft mc,Style current) {
        super(Component.literal("Robe atelier"));
        original=mc.options.getCameraType();
        preview=current;
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
    }

    private void button(int x,int y,int w,String label,Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(x,top+y,w,18).build(HoloButton::new));
    }

    private void apply(int value) {
        Network.CH.sendToServer(new RobePacket(value));
        onClose();
    }

    @Override protected void init() {
        top=(height-222)/2;
        button(12,42,122,"Cloth   "+DYES[preview.dye()],()->update(0));
        button(12,62,122,"Stitch   "+ART[preview.motif()],()->update(1));
        button(12,82,122,"Hem   "+LENGTH[preview.hem()],()->update(2));
        button(12,102,122,CUT[preview.cut()],()->update(3));
        button(12,122,122,preview.hood()?"Hood up":"Hood down",()->update(4));
        button(12,145,122,"Turn around",()->minecraft.options.setCameraType(
                minecraft.options.getCameraType()==CameraType.THIRD_PERSON_BACK?CameraType.THIRD_PERSON_FRONT:CameraType.THIRD_PERSON_BACK));
        button(12,173,59,"Apply",()->apply(preview.pack()));
        button(75,173,59,"Cancel",this::onClose);
        button(12,194,122,"Remove robe",()->apply(-1));
    }

    private void update(int index) {
        int[] values={preview.dye(),preview.motif(),preview.hem(),preview.cut(),preview.hood()?1:0};
        int count=index==0?DYES.length:index==4?2:3;
        values[index]=Math.floorMod(values[index]+(hasShiftDown()?-1:1),count);
        preview=new Style(values[0],values[1],values[2],values[3],values[4]==1);
        rebuildWidgets();
    }

    @Override public void render(GuiGraphics g,int mx,int my,float f) {
        g.fillGradient(5,top,141,top+220,0xf41d202d,0xeb0b0d16);
        g.renderOutline(5,top,136,220,0xffb59a6e);
        g.drawCenteredString(font,"R O B E   A T E L I E R",73,top+10,0xffffdea8);
        for(int i=0;i<9;i++) {
            int x=12+i*14;
            g.fill(x,top+26,x+10,top+35,0xff000000|TINT[i]);
            if(i==preview.dye()) g.renderOutline(x-1,top+25,12,11,0xffffdea8);
        }
        super.render(g,mx,my,f);
    }

    @Override public boolean mouseClicked(double x,double y,int button) {
        if(x>=12 && x<138 && y>=top+24 && y<top+38) {
            preview=new Style((int)(x-12)/14,preview.motif(),preview.hem(),preview.cut(),preview.hood());
            rebuildWidgets();
            return true;
        }
        return super.mouseClicked(x,y,button);
    }

    @Override public void removed() { minecraft.options.setCameraType(original); }
    @Override public boolean isPauseScreen() { return false; }
}
