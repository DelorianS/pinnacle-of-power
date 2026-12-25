package com.pinnacle.pop.power;

import com.pinnacle.pop.Config;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** A castable power. Subclasses implement {@link #cast}; cost/cooldown are handled by {@link PowerManager}. */
public abstract class Power {
    public final String id;
    public final int cost;
    public final int cooldownTicks;
    /** ARGB accent colour used by the HUD. */
    public final int color;

    // Skill tree placement, assigned by {@link Powers} when the power is registered.
    public Tier tier = Tier.MORTAL;
    /** Row in the skill tree screen (0 = top). */
    public int row;
    /** Ids of powers that must be unlocked first. */
    public String[] requires = new String[0];
    /** Starter powers are unlocked for everyone, free. */
    public boolean starter;

    /** Skill points needed to unlock this power. */
    public int skillCost() { return starter ? 0 : tier.cost; }

    protected Power(String id, int cost, int cooldownTicks, int color) {
        this.id = id; this.cost = cost; this.cooldownTicks = cooldownTicks; this.color = color;
    }

    /** @return true if the power actually fired (so cost + cooldown are spent). */
    public abstract boolean cast(ServerPlayer p, ServerLevel level);

    /** @return true if holding the cast key continuously channels this power. */
    public boolean isChanneled() { return false; }

    public boolean isForce() { return id.startsWith("force_"); }

    public boolean isAssassin() { return this instanceof com.pinnacle.pop.power.impl.AssassinArt; }

    /** Selection cycling and the skill tree stay within one discipline. */
    public String disciplineKey() { return isForce() ? "force" : isAssassin() ? "assassin" : "sorcery"; }

    public Component discipline() {
        return Component.translatable("screen.pinnacleofpower." + disciplineKey());
    }

    public Component displayName() { return Component.translatable("power." + PinnacleOfPower.MODID + "." + id); }

    // ---- shared helpers ----
    // Scale offensive spells once, before armor and the existing PvP reductions.
    // Do not scale the underlying weapon hit, healing, movement or control.
    protected static float dmg(double base) { return configuredDamage(base * .5); }

    protected static float configuredDamage(double base) { return (float) (base * Config.DAMAGE_MULT.get()); }

    protected static void hurtMagic(ServerPlayer p, LivingEntity t, double amount) {
        DamageSource src = p.level().damageSources().indirectMagic(p, p);
        t.hurt(src, dmg(amount));
    }

    protected static void hurtMelee(ServerPlayer p, LivingEntity t, double amount) {
        t.hurt(p.level().damageSources().playerAttack(p), dmg(amount));
    }

    /** Excludes the caster, allies, the caster's pets, armor stands and players they can't harm. */
    public static boolean isValidTarget(ServerPlayer p, Entity e) {
        if (!(e instanceof LivingEntity le) || e == p || !le.isAlive() || le.isSpectator()) return false;
        if (e instanceof ArmorStand) return false;
        if (e instanceof com.pinnacle.pop.campaigns.FrontTrooper unit) return unit.opposes(p);
        if (e instanceof com.pinnacle.pop.entity.SaberDuelist fighter && !fighter.acceptsOpponent(p)) return false;
        if (p.isAlliedTo(e)) return false;
        if (e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID())) return false;
        if (e instanceof Player other && !p.canHarmPlayer(other)) return false;
        return true;
    }

    /** Jedi control techniques spare bystanders, pets and players protected by the server. */
    protected static boolean isForceThreat(ServerPlayer p, Entity target) {
        if (!isValidTarget(p, target) || target.isInvulnerable() || target instanceof OwnableEntity pet
                && pet.getOwnerUUID() != null) return false;
        if (target instanceof Player player) return p.server.isPvpAllowed() && !player.isCreative() && !player.getAbilities().invulnerable;
        return target instanceof com.pinnacle.pop.campaigns.FrontTrooper || target instanceof Enemy || target instanceof Mob mob && mob.getTarget() == p;
    }

    /** First threat under the reticle, stopping at solid cover. */
    protected static LivingEntity aimedThreat(ServerPlayer p, ServerLevel level, int reach) {
        Vec3 eye = p.getEyePosition(), end = p.pick(reach, 1, false).getLocation();
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1),
                e -> isForceThreat(p, e) && p.hasLineOfSight(e) && p.distanceToSqr(e) <= reach * reach
                        && e.getBoundingBox().inflate(.25).clip(eye, end).isPresent())
                .stream().min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
    }

    /** Valid targets whose centre lies within {@code radius} of {@code c} (vertical reach {@code height}). */
    public static List<LivingEntity> targetsAround(ServerPlayer p, ServerLevel level, Vec3 c, double radius, double height) {
        AABB box = new AABB(c, c).inflate(radius, height, radius);
        return level.getEntitiesOfClass(LivingEntity.class, box, e -> isValidTarget(p, e)
                && horizontalDist(e.position(), c) <= radius + e.getBbWidth() * 0.5);
    }

    public static double horizontalDist(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    protected static void knockFrom(Vec3 origin, LivingEntity t, double horizontal, double vertical) {
        Vec3 d = t.position().subtract(origin);
        Vec3 h = new Vec3(d.x, 0, d.z);
        h = h.lengthSqr() < 1e-4 ? new Vec3(0, 0, 0) : h.normalize();
        t.setDeltaMovement(t.getDeltaMovement().add(h.x * horizontal, vertical, h.z * horizontal));
        t.hurtMarked = true;
    }
}
