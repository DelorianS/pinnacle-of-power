package com.pinnacle.pop.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.fleet.CloneOrders;
import com.pinnacle.pop.fleet.FieldClone;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Compact radio overlay. The world and aiming point remain visible between the two banks. */
public final class CloneOrdersScreen extends Screen {
    private static final KeyMapping OPEN=new KeyMapping("key.pinnacleofpower.clones",
            InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_COMMA,"key.categories.pinnacleofpower");
    private static final int BLUE=0xFF80D6FF, GOLD=0xFFFFCB71, TEXT=0xFFEAF6FF;
    private static final String[] ACTIONS={"follow","hold","move","focus"};
    private static final String[] TITLES={"Follow me","Hold here","Move to mark","Focus fire"};
    private static final String[] HINTS={"Form two pairs","Guard current posts","Aim at ground • 36 m","Aim at a droid • 10 s"};
    private final List<FieldClone> squad;
    private String group;

    private CloneOrdersScreen(List<FieldClone> squad,String group) {
        super(Component.translatable("key.pinnacleofpower.clones"));
        this.squad=squad;
        this.group=group;
    }

    @Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static class Setup {
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent event) { event.register(OPEN); }
    }

    @Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
    public static class Input {
        @SubscribeEvent public static void key(TickEvent.ClientTickEvent event) {
            if(event.phase!=TickEvent.Phase.END) return;
            var mc=Minecraft.getInstance();
            while(OPEN.consumeClick()) {
                if(mc.player==null || mc.screen!=null || mc.player.isSpectator()) continue;
                var list=CloneOrders.squad(mc.player);
                if(list.isEmpty()) mc.gui.setOverlayMessage(Component.literal("No squad in range • deploy a transport first"),false);
                else mc.setScreen(new CloneOrdersScreen(list,"all"));
            }
        }

        @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract event) {
            var mc=Minecraft.getInstance();
            if(event.getHand()==InteractionHand.MAIN_HAND && event.getEntity()==mc.player
                    && event.getTarget() instanceof FieldClone clone && mc.player.getUUID().equals(clone.commander()))
                mc.setScreen(new CloneOrdersScreen(CloneOrders.squad(mc.player),Integer.toString(clone.slot()+1)));
        }
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        if(minecraft.player==null || !minecraft.player.isAlive() || squad.stream().noneMatch(FieldClone::isAlive)) onClose();
    }

    @Override protected void init() {
        int top=height/2-64;
        for(int i=0;i<3;i++) {
            String key=List.of("all","blue","gold").get(i);
            String label=List.of("All","Blue","Gold").get(i);
            addRenderableWidget(new RadioButton(9+39*i,top+15,37,17,label,key,null,-1));
        }
        for(var member:squad) {
            int slot=member.slot();
            addRenderableWidget(new RadioButton(9,top+35+slot*24,115,23,member.callSign(),
                    Integer.toString(slot+1),member,-1));
        }
        for(int i=0;i<4;i++) addRenderableWidget(new RadioButton(width-124,top+15+i*29,115,28,TITLES[i],null,null,i));
    }

    private void send(int action) {
        if(minecraft.player!=null) minecraft.player.connection.sendCommand("clones "+ACTIONS[action]+" "+group);
        onClose();
    }

    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if(OPEN.matches(key,scan)) onClose();
        else if(key>=GLFW.GLFW_KEY_1 && key<=GLFW.GLFW_KEY_4) group=Integer.toString(key-GLFW.GLFW_KEY_0);
        else if(key==GLFW.GLFW_KEY_0) group="all";
        else if(key==GLFW.GLFW_KEY_B) group="blue";
        else if(key==GLFW.GLFW_KEY_G) group="gold";
        else {
            int action="FHMX".indexOf(key);
            if(action<0) return super.keyPressed(key,scan,modifiers);
            send(action);
        }
        return true;
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        int y=height/2-64;
        for(int x:new int[]{7,width-126}) {
            g.fill(x,y-2,x+119,y+132,0xD604101C);
            g.fill(x,y-2,x+119,y-1,BLUE);
        }
        g.drawString(font,"SQUAD",14,y+3,TEXT);
        g.drawString(font,"ORDERS",width-119,y+3,TEXT);
        int x=width/2;
        g.fill(x-4,height/2,x+5,height/2+1,TEXT);
        g.fill(x,height/2-4,x+1,height/2+5,TEXT);
        super.render(g,mx,my,partial);
    }

    private final class RadioButton extends Button {
        private final String key;
        private final FieldClone member;
        private final int action;

        RadioButton(int x,int y,int w,int h,String text,String key,FieldClone member,int action) {
            super(x,y,w,h,Component.literal(text),b->{
                if(action>=0) send(action);
                else group=key;
            },DEFAULT_NARRATION);
            this.key=key;
            this.member=member;
            this.action=action;
        }

        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial) {
            int x=getX(), y=getY(), w=getWidth();
            boolean selected=member!=null ? CloneOrders.selected(member,group) : group.equals(key);
            int tint=member!=null ? (member.slot()<2 ? BLUE : GOLD) : "gold".equals(key) ? GOLD : BLUE;
            boolean alive=member==null || member.isAlive();
            active=alive;
            g.fill(x,y,x+w,y+getHeight(),isHoveredOrFocused() ? 0xFF2E526E : selected ? 0xFF1C3A50 : 0xE2152332);
            if(selected) g.fill(x,y,x+2,y+getHeight(),tint);
            if(member!=null) {
                g.drawString(font,key+"   "+member.callSign(),x+5,y+3,tint);
                String state=!alive ? "Lost" : member.focusing() ? "Focus" : member.following() ? "Follow" : "Guard";
                g.drawString(font,state,x+w-font.width(state)-4,y+3,TEXT);
                float hp=alive ? member.getHealth()/member.getMaxHealth() : 0;
                g.fill(x+5,y+15,x+w-5,y+18,0xFF08121A);
                g.fill(x+5,y+15,x+5+Math.round((w-10)*hp),y+18,hp<.35f ? 0xFFFF8475 : tint);
            } else if(action>=0) {
                g.drawString(font,"FHMX".substring(action,action+1),x+5,y+4,BLUE);
                g.drawString(font,getMessage(),x+19,y+4,TEXT);
                g.drawString(font,HINTS[action],x+5,y+16,0xFFADC4D7);
            } else g.drawCenteredString(font,getMessage(),x+w/2,y+5,tint);
        }
    }
}
