package com.pinnacle.pop.power;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/** Per-player state stored in the player's persistent NBT (survives restarts; copied on death). */
public class PowerData {
    public static final String ROOT = "pinnacleofpower";

    public static CompoundTag root(Player p) {
        CompoundTag data = p.getPersistentData();
        if (!data.contains(ROOT)) data.put(ROOT, new CompoundTag());
        return data.getCompound(ROOT);
    }

    public static int selected(Player p) { return Math.floorMod(root(p).getInt("selected"), Powers.count()); }
    public static void setSelected(Player p, int i) { root(p).putInt("selected", Math.floorMod(i, Powers.count())); }

    public static float energy(Player p, float max) {
        CompoundTag r = root(p);
        return r.contains("energy") ? Math.min(r.getFloat("energy"), max) : max;
    }
    public static void setEnergy(Player p, float v) { root(p).putFloat("energy", v); }

    public static int cooldownLeft(Player p, Power power) {
        long end = root(p).getLong("cd_" + power.id);
        return (int) Math.max(0, end - p.level().getGameTime());
    }
    public static void setCooldown(Player p, Power power, int ticks) {
        root(p).putLong("cd_" + power.id, p.level().getGameTime() + ticks);
    }

    public static long noFallUntil(Player p) { return root(p).getLong("nofall_until"); }
    public static void setNoFallUntil(Player p, long t) { root(p).putLong("nofall_until", t); }

    public static long surgeUntil(Player p) { return root(p).getLong("surge_until"); }
    public static void setSurgeUntil(Player p, long t) { root(p).putLong("surge_until", t); }
}
