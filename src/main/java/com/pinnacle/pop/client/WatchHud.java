package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.law.WatchUpdate;
import com.pinnacle.pop.law.WatchUpdate.Phase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class WatchHud {
    private static WatchUpdate status;
    private static int received;

    public static void accept(WatchUpdate update) {
        var player=Minecraft.getInstance().player;
        status=player==null || update.phase()==Phase.CLEAR ? null : update;
        if (player!=null) received=player.tickCount;
    }

    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) { status=null; }

    private static boolean active() {
        var p=Minecraft.getInstance().player;
        if (status==null || p==null || !p.isAlive()) return false;
        int elapsed=p.tickCount-received;
        if (elapsed<0 || elapsed>35) status=null;
        return status!=null;
    }

    @SubscribeEvent public static void restrain(MovementInputUpdateEvent event) {
        if (!active() || status.phase()!=Phase.HELD || status.inPrison()) return;
        var keys=event.getInput();
        keys.forwardImpulse=keys.leftImpulse=0;
        keys.up=keys.down=keys.left=keys.right=keys.jumping=false;
    }

    static void draw(GuiGraphics g,int width) {
        if (!active()) return;
        var mc=Minecraft.getInstance();
        if (mc.options.hideGui) return;
        var font=mc.font;
        int x=width-142, y=mc.player.isPassenger() || !mc.player.getActiveEffects().isEmpty() ? 58 : 9;
        int color=switch(status.phase()) {
            case HIDDEN -> 0xFF71E4C9;
            case HELD -> 0xFF8EDDFF;
            case SEARCH -> 0xFFFFC66A;
            default -> 0xFFFF7469;
        };
        boolean held=status.phase()==Phase.HELD;
        int alert=status.alertSeconds();
        int height=alert>0 ? 53 : 39;
        String title=status.inPrison() ? "REPUBLIC PRISON" : held ? "IN CUSTODY" : status.capital() ? "CORUSCANT" : "NABOO";
        g.fill(x,y,x+134,y+height,0xDF0C1623);
        g.fill(x,y,x+2,y+height,color);
        g.drawString(font,title,x+7,y+5,0xFFEAF2FB);
        if (!held) for (int i=0;i<3;i++) {
            int l=x+88+i*14;
            g.fill(l,y+6,l+11,y+11,i<status.rank() ? color : 0xFF394558);
        }
        String label=switch(status.phase()) {
            case HELD -> "Release in";
            case HIDDEN -> "Cover intact";
            case SEARCH -> "Searching";
            default -> "In pursuit";
        };
        g.drawString(font,label,x+7,y+16,color);
        if (status.seconds()>0) {
            var timer=status.seconds()+"s";
            g.drawString(font,timer,x+126-font.width(timer),y+16,0xFFF6F7FD);
        }
        if (alert>0) {
            boolean locked=status.lockdown();
            int accent=locked ? 0xFFFF8074 : 0xFFFFC66A;
            g.fill(x,y+27,x+134,y+height,locked ? 0x613E131A : 0x61452D09);
            g.fill(x,y+27,x+2,y+height,accent);
            g.drawString(font,locked ? "LOCKDOWN" : "RIOT",x+7,y+30,accent);
            String timer=alert+"s";
            g.drawString(font,timer,x+126-font.width(timer),y+30,accent);
            g.drawString(font,locked ? "Confined to cell" : "Guards distracted",x+7,y+41,0xFFEAF2FB);
        } else if (held) {
            g.drawString(font,status.inPrison() ? "/law  •  Jobs & exits" : "Movement restricted",x+7,y+27,0xFFA2BBCD);
        } else {
            String detail=status.identified() ? "Cover flagged"
                    : status.phase()==Phase.HIDDEN ? "/law" : "/surrender";
            g.drawString(font,detail,x+7,y+27,0xFFB9C8D7);
            for (int i=0;i<4;i++) {
                int l=x+90+i*10;
                g.fill(l,y+29,l+8,y+34,i<status.stun() ? 0xFF91DCFF : 0xFF35485C);
            }
        }
    }

    private WatchHud() {}
}
