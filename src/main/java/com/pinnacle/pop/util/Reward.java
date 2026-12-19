package com.pinnacle.pop.util;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.space.Credits;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** System messages keep their original components, including translated item names and links.
 * Only the icon uses the bitmap font. Ordinary chat and other mods are never intercepted. */
public enum Reward {
    QUEST("Q",0x70ECE1), SERIES("L",0xFFCA61), CREDITS("H",0xFFD377), RANK("R",0xFFC971),
    CONTRACT("B",0xFFAD68), SKILL("S",0xBDA7FF), VICTORY("V",0xFFDB84),
    LOOT("I",0xA3E282), DISCOVERY("F",0x8ED9FF), CLAIM("C",0x87E8FF);

    private static final ResourceLocation FONT = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"rewards");
    private final String mark;
    private final int color;

    Reward(String mark, int color) { this.mark=mark; this.color=color; }

    public MutableComponent line(String heading, Component detail) {
        return Component.empty()
                .append(Component.literal(mark).withStyle(s -> s.withFont(FONT).withColor(color)))
                .append(Component.literal(" "+heading).withStyle(s -> s.withColor(color).withBold(true)))
                .append(Component.literal("  /  ").withStyle(s -> s.withColor(0x9AABBE)))
                .append(detail.copy().withStyle(s -> s.getColor()==null ? s.withColor(0xFFF3DA) : s));
    }

    public void send(ServerPlayer p, String heading, String detail) { send(p,heading,Component.literal(detail)); }
    public void send(ServerPlayer p, String heading, Component detail) { p.sendSystemMessage(line(heading,detail)); }
    public void flash(ServerPlayer p, String heading, Component detail) { p.displayClientMessage(line(heading,detail),true); }

    public static MutableComponent paid(int n) {
        return Component.literal("+").withStyle(s -> s.withColor(0xFFD377)).append(Credits.amount(n));
    }

    public static MutableComponent link(MutableComponent text, String command, String tooltip) {
        return text.withStyle(s -> s.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,Component.literal(tooltip))));
    }
}
