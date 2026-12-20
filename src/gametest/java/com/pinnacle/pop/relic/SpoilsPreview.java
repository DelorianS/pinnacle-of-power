package com.pinnacle.pop.relic;

import com.pinnacle.pop.client.ChronicleScreen;
import com.pinnacle.pop.client.SpoilsScreen;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;

/** POP_STORY_PREVIEW=relics. A scripted triple drop and a pistol in a disposable world. */
public final class SpoilsPreview {
    private static int frame;
    public static void tick(Minecraft mc) {
        if (frame==0 && !(mc.screen instanceof ChronicleScreen)) return;
        switch (++frame) {
            case 1 -> mc.setScreen(null);
            case 10 -> {
                var id=mc.player.getUUID();
                var server=mc.getSingleplayerServer();
                server.execute(()->{
                    var p=server.getPlayerList().getPlayer(id);
                    var world=p.serverLevel();
                    var drops=new ArrayList<ItemEntity>();
                    for (var relic:new Relic[]{Relic.HELM,Relic.ESSENCE,Relic.BOOK,Relic.PISTOL})
                        drops.add(new ItemEntity(world,0,0,0,new ItemStack(relic.item.get())));
                    Spoils.seal(p,ModEntities.BANE_SPIRIT.get().create(world),drops).send(p);
                    Spoils.seal(p,ModEntities.MANDALORE_SPIRIT.get().create(world),drops);
                });
            }
            case 44 -> capture(mc,"banner");
            case 55, 240 -> SpoilsWire.request(0);
            case 90 -> capture(mc,"cache");
            case 100,145,188,220 -> {
                if (mc.screen instanceof SpoilsScreen screen) screen.keyPressed(GLFW.GLFW_KEY_ENTER,0,0);
            }
            case 135 -> capture(mc,"obtained");
            case 178 -> capture(mc,"pistol");
            case 276 -> capture(mc,"collection");
            case 294 -> mc.stop();
        }
    }
    private static void capture(Minecraft mc,String name) {
        Screenshot.grab(mc.gameDirectory,"spoils-"+name+".png",mc.getMainRenderTarget(),c->{});
    }
}
