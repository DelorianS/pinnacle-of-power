package com.pinnacle.pop.relic;

import com.pinnacle.pop.exile.BaneRelics;
import com.pinnacle.pop.geonosis.AcklayScales;
import com.pinnacle.pop.registry.Arsenal;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;
import java.util.function.Supplier;

/** Stable names for the collection. The percentages describe the built-in tables, never a second roll. */
public enum Relic {
    HELM(BaneRelics.HELMET, "Darth Bane", "Moraband", "Mythic", 0xFFFF7461, 5,
            "Rule of Two", "Hit a hostile from 4+ blocks out, then strike it in melee inside 4 within 6s. Deal 8 extra damage and drain up to 3 hearts.", true),
    PISTOL(Arsenal.LAST_WORD, "Mandalore the Ultimate", "Mandalore", "Legendary", 0xFFFFC454, 6,
            "Bank shot", "Sneak and fire into a wall. The bolt banks once toward the closest hostile visible from the impact within 9 blocks.", true),
    BOOK(BaneRelics.HOLOCRON, "Darth Bane", "Moraband", "Epic", 0xFFC09AFF, 30,
            "Veil Step", "Study to learn Veil Step permanently and gain 2 skill points. Sneak-use Dark Essence to slip behind a hostile within 12 blocks.", false),
    ESSENCE(BaneRelics.ESSENCE, "Darth Bane", "Moraband", "Uncommon", 0xFF70E0BE, 80,
            "Vanish", "Break pursuit in a cloud of ash and recover half your mana. After studying a Sith Holocron, sneak-use to Veil Step instead.", false),
    SCALES(AcklayScales.ITEM, "Acklay", "Geonosis", "Trophy", 0xFF65CFFF, 100,
            "Chitin Guard", "Bind 3 to gain 2 armor permanently. Shed a spare scale to purge poison and slowness, repel nearby hostiles and gain Resistance.", false);

    public final Supplier<? extends Item> item;
    public final String boss,world,tier,art,effect;
    public final int color,odds;
    public final boolean numbered;

    Relic(Supplier<? extends Item> item,String boss,String world,String tier,int color,int odds,
          String art,String effect,boolean numbered) {
        this.item=item;
        this.boss=boss;
        this.world=world;
        this.tier=tier;
        this.color=color;
        this.odds=odds;
        this.art=art;
        this.effect=effect;
        this.numbered=numbered;
    }

    public String chance() { return odds==100 ? "3–5 per kill" : odds+"% drop"; }
    public boolean known(int mask) { return (mask & 1<<ordinal())!=0; }
    public static Relic of(ItemStack stack) {
        if (!stack.isEmpty()) for (var entry:values()) if (stack.is(entry.item.get())) return entry;
        return null;
    }

    public static String lineage(ItemStack stack) {
        var tag=stack.getTagElement("PopTrophy");
        return tag==null ? "" : String.format(Locale.ROOT,"#%04d  •  %s",tag.getLong("Serial"),tag.getString("Finder"));
    }

    public Component title() {
        return Component.literal(tier+"  •  "+world+"  /  "+boss).withStyle(s -> s.withColor(color));
    }
}
