package com.pinnacle.pop.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Remember the launching pad across server replies, including replacement relic pages. */
abstract class DatapadPage extends Screen {
    private final DatapadScreen home;

    protected DatapadPage(Component title) {
        super(title);
        Screen previous = Minecraft.getInstance().screen;
        home = previous instanceof DatapadScreen pad ? pad :
                previous instanceof DatapadPage page ? page.home : null;
    }

    protected boolean fromDatapad() { return home != null; }

    protected Component backHint(Component standalone) {
        return fromDatapad() ? Component.literal("Esc  •  Back to datapad") : standalone;
    }

    protected void exitToWorld() { super.onClose(); }

    @Override public void onClose() {
        if (home != null && minecraft.player != null && minecraft.player.isAlive())
            minecraft.setScreen(home);
        else exitToWorld();
    }
}
