package com.pinnacle.pop.story;

import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.registry.Sabers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import static com.pinnacle.pop.item.SaberTuning.Dial.*;

/** Both keepsakes are normal workshop-compatible stacks. The original Ilum blade stays with its maker. */
final class LegacyBlade {
    static ItemStack create(boolean dark) {
        var design=dark ? Sabers.Design.CINDERWAKE : Sabers.Design.SOLSTICE;
        var blade=new ItemStack(design.item.get());
        var style=dark ? new SaberStyle(5,2,3,3)
                .with(TONE,-270).with(CROWN,2).with(SPLAY,28).with(FIN_LENGTH,142).with(PULSE,188)
                .with(GUARDS,124).with(IGNITION,11).with(ACCENT,9).with(EDGE_BLUE,100)
                : new SaberStyle(8,3,1,1)
                .with(TONE,115).with(CROWN,1).with(BANDS,3).with(TAPER,70).with(COLLAR,2)
                .with(WIDTH,89).with(ACCENT,42).with(EDGE_RED,255).with(EDGE_GREEN,184).with(EDGE_BLUE,64);
        style.apply(blade);
        blade.setHoverName(Component.literal(dark ? "§cAshfall" : "§6Daybreak"));
        return blade;
    }
    private LegacyBlade() {}
}
