package com.pinnacle.pop.power;

import com.pinnacle.pop.Config;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** Per-player state stored in the player's persistent NBT (survives restarts; copied on death). */
public class PowerData {
    public static final String ROOT = "pinnacleofpower";

    public static CompoundTag root(Player p) {
        CompoundTag data = p.getPersistentData();
        if (!data.contains(ROOT)) data.put(ROOT, new CompoundTag());
        return data.getCompound(ROOT);
    }

    public static int selected(Player p) {
        var test=Playtest.session(p);
        return Math.floorMod(test==null?root(p).getInt("selected"):test.selection,Powers.count());
    }
    public static void setSelected(Player p, int i) {
        var test=Playtest.session(p);
        if (test!=null) test.selection=i;
        else root(p).putInt("selected", Math.floorMod(i, Powers.count()));
    }

    public static float energy(Player p, float max) {
        CompoundTag r = root(p);
        return r.contains("energy") ? Math.min(r.getFloat("energy"), max) : max;
    }
    public static void setEnergy(Player p, float v) { root(p).putFloat("energy", v); }

    public static float maxMana(Player p) {
        float bonus = com.pinnacle.pop.mmo.GalacticProfile.maxManaBonus(p);
        CompoundTag r = root(p);
        if (r.contains("max_mana")) {
            float v = r.getFloat("max_mana");
            if (v > 0f) return v + bonus;
        }
        return Config.MAX_ENERGY.get().floatValue() + bonus;
    }
    public static void setMaxMana(Player p, float v) {
        float clamped = Math.max(1f, v);
        root(p).putFloat("max_mana", clamped);
        if (mana(p) > clamped) setEnergy(p, clamped);
    }
    public static void clearMaxMana(Player p) {
        root(p).remove("max_mana");
        float def = maxMana(p);
        if (mana(p) > def) setEnergy(p, def);
    }

    public static float mana(Player p) { return Playtest.active(p)?maxMana(p):energy(p, maxMana(p)); }
    public static void setMana(Player p, float v) { if (!Playtest.active(p)) setEnergy(p, Mth.clamp(v, 0f, maxMana(p))); }
    public static float addMana(Player p, float delta) {
        float oldVal = mana(p);
        float newVal = Mth.clamp(oldVal + delta, 0f, maxMana(p));
        setEnergy(p, newVal);
        return newVal - oldVal;
    }

    public static float manaRegen(Player p) {
        CompoundTag r = root(p);
        if (r.contains("mana_regen")) {
            float v = r.getFloat("mana_regen");
            if (v >= 0f) return v;
        }
        return Config.ENERGY_REGEN_PER_TICK.get().floatValue();
    }
    public static void setManaRegen(Player p, float perTick) { root(p).putFloat("mana_regen", Math.max(0f, perTick)); }
    public static void clearManaRegen(Player p) { root(p).remove("mana_regen"); }

    public static long manaSurgeUntil(Player p) { return root(p).getLong("mana_surge_until"); }
    public static void setManaSurgeUntil(Player p, long gameTime) { root(p).putLong("mana_surge_until", gameTime); }

    public static float cooldownMult(Player p) {
        CompoundTag r = root(p);
        if (r.contains("cd_mult")) {
            float v = r.getFloat("cd_mult");
            if (v >= 0f) return v;
        }
        return 1.0f;
    }
    public static void setCooldownMult(Player p, float mult) { root(p).putFloat("cd_mult", Math.max(0f, mult)); }
    public static void clearCooldownMult(Player p) { root(p).remove("cd_mult"); }

    public static int cooldownLeft(Player p, Power power) {
        if (Playtest.active(p)) return 0;
        long end = root(p).getLong("cd_" + power.id);
        return (int) Math.max(0, end - p.level().getGameTime());
    }
    public static void setCooldown(Player p, Power power, int ticks) {
        if (Playtest.active(p)) return;
        if (ticks <= 0) clearCooldown(p, power);
        else root(p).putLong("cd_" + power.id, p.level().getGameTime() + ticks);
    }
    public static void clearCooldown(Player p, Power power) { root(p).remove("cd_" + power.id); }
    public static void clearAllCooldowns(Player p) {
        for (Power power : Powers.all()) clearCooldown(p, power);
    }

    public static boolean hasAnyCooldown(Player p) {
        CompoundTag r = root(p);
        long now = p.level().getGameTime();
        for (Power power : Powers.all()) {
            if (r.getLong("cd_" + power.id) > now) return true;
        }
        return false;
    }

    public static long noFallUntil(Player p) { return root(p).getLong("nofall_until"); }
    public static void setNoFallUntil(Player p, long t) { root(p).putLong("nofall_until", t); }

    // ---- skill tree ----

    public static boolean hasUnlocked(Player p, Power power) {
        return root(p).getCompound("unlocked").getBoolean(power.id);
    }
    public static void setUnlocked(Player p, Power power, boolean on) {
        CompoundTag r = root(p);
        CompoundTag u = r.getCompound("unlocked");
        if (on) u.putBoolean(power.id, true); else u.remove(power.id);
        r.put("unlocked", u);
    }

    public static int skillPoints(Player p) { return root(p).getInt("skill_points"); }
    public static void setSkillPoints(Player p, int v) { root(p).putInt("skill_points", Math.max(0, v)); }

    /** Highest XP level this player has ever reached (skill points are paid once per new level). */
    public static int peakLevel(Player p) { return root(p).getInt("peak_level"); }
    public static void setPeakLevel(Player p, int v) { root(p).putInt("peak_level", v); }

    public static long surgeUntil(Player p) { return root(p).getLong("surge_until"); }
    public static void setSurgeUntil(Player p, long t) { root(p).putLong("surge_until", t); }
}
