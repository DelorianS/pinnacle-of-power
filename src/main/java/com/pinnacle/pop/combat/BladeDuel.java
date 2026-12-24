package com.pinnacle.pop.combat;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.SaberClash;
import com.pinnacle.pop.entity.ReturningSaber;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.net.*;
import com.pinnacle.pop.util.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.WeakHashMap;

/**
 * Saber against saber. A ready blade meets every cut it can see, and each meeting costs poise.
 * Damage needs an opening: a broken guard, a turned blade, a wasted swing or a flank.
 * Fights where either side has no lit saber never reach these rules.
 */
@Mod.EventBusSubscriber(modid = "pinnacleofpower")
public final class BladeDuel {
    // ---- Tuning. Times are ticks, poise runs 0 to 100. ----

    /** Automatic catch: base + damage * scale. Holding guard is cheaper, see {@link #guardCost}. */
    static final float CATCH_BASE = 6, CATCH_PER_DAMAGE = 1.3f;
    static final int CATCH_MIN = 6, CATCH_MAX = 30;
    /** Each catch in a row without swinging or guarding costs this much more. */
    static final float PASSIVE = .12f, PASSIVE_CAP = .6f;

    /** A raised guard pays this share of the automatic price and gives half the ground. Heavy forms still press in full. */
    static final float GUARD_SHARE = .55f;
    static final int GUARD_MIN = 5;
    /** Every cut stopped by a raised guard also costs the attacker, though it never breaks them. */
    static final int BITE = 7;
    /** Then the defender has this long to cut back. A riposte weighs more and cannot be read. */
    static final int RIPOSTE = 24;
    static final float RIPOSTE_WEIGHT = 1.7f;

    /** Duelists catch for a living. */
    static final float PRACTICED = .86f;
    /** Two blades meeting mid-swing tire both fighters and never break a guard on their own. */
    static final int CROSSING_COST = 8;
    static final int THROWN_COST = 20;
    static final int KICK_COST = 25;

    /** A perfect parry costs the attacker this much and turns their blade away for a moment. */
    static final int PARRY_COST = 26, HEAVY_PARRY_COST = 34;
    static final int EXPOSED = 16;

    /** Guard break: the blow that breaks a guard is still caught, then the body is open. */
    static final int BREAK_TICKS = 38, BREAK_GRACE = 3;
    static final int POISE_AFTER_BREAK = 45, POISE_AFTER_HIT = 55;
    /** One clean hit ends the opening. Shelter covers the hit reaction that follows it. */
    static final int HIT_CLOSES = 4, SHELTER = 30;
    static final float CLEAN_HIT = 1.35f;
    static final int HIT_REWARD = 15;

    static final int REST = 26, REST_IDLE = 12;
    static final float REGEN = .4f, REGEN_IDLE = 3;
    /** Long exchanges wear the ceiling down, so a duel between equals still ends. */
    static final float WEAR = 2, WORN = 45, FRESH = 80;
    static final int CALM = 240;

    /** Repeated contacts inside this window are one strike. */
    static final int DEBOUNCE = 6;
    static final double FRONT = .2, REACH_SQ = 18;
    static final int LOCK_COOLDOWN = 200;
    static final int LOCK_POISE = 70, LOCK_SUM = 110;
    /** A strike is heavy from this pressure up. Heavy strikes beat an opponent's read. */
    static final int HEAVY = 9, HEAVY_DAMAGE = 14;
    static final int CHAIN = 42;
    static final float DUEL_FLOOR = 4, DUEL_SCALE = .25f, DUEL_CAP = 8;

    private BladeDuel() {}

    private static final class Stance {
        float poise = 100, ceiling = 100;
        int settled, restAt, brokenAt = -100, brokenUntil = -100, exposedUntil = -100, exposedTo;
        int foe, metAt = -100, contactAt = -1000, beat, shelter = -100, dazedUntil = -100, lockReady = -100;
        int caughtBy, caughtAt = -100, passive;
        int riposteTo, riposteUntil = -100;
        int contacts, caught, flurryReady = -100;
        BladeForm form = BladeForm.RIGHT;
        long touched = -1000;
        boolean duel, reopen;

        void settle(int now) {
            if (reopen && now >= brokenUntil) {
                reopen = false;
                poise = Math.max(poise, POISE_AFTER_BREAK);
                settled = Math.max(settled, brokenUntil);
            }
            if (now - contactAt > CALM) {
                ceiling = 100;
                contacts = caught = 0;
            }
            int from = Math.max(settled, restAt);
            if (now > from && now >= brokenUntil)
                poise = Math.min(ceiling, poise + (now - from) * (duel && now - contactAt < CALM ? REGEN : REGEN_IDLE));
            poise = Math.min(poise, ceiling);
            settled = Math.max(settled, now);
        }
    }

    private static final WeakHashMap<LivingEntity, Stance> stances = new WeakHashMap<>();

    private static Stance stance(LivingEntity fighter) {
        var s = stances.computeIfAbsent(fighter, e -> new Stance());
        s.settle(fighter.tickCount);
        return s;
    }

    public static int poise(LivingEntity fighter) {
        return stances.containsKey(fighter) ? Math.round(stance(fighter).poise) : 100;
    }

    /** Keep a raised guard from resting. */
    static void hold(LivingEntity fighter) {
        var s = stances.get(fighter);
        if (s == null) return;
        s.settle(fighter.tickCount);
        s.restAt = Math.max(s.restAt, fighter.tickCount + 1);
    }

    public static boolean broken(LivingEntity fighter) {
        var s = stances.get(fighter);
        return s != null && fighter.tickCount < s.brokenUntil;
    }

    static int breakTicks(LivingEntity fighter) {
        var s = stances.get(fighter);
        return s == null ? 0 : Math.max(0, s.brokenUntil - fighter.tickCount);
    }

    /** Ticks left in which this attacker's cuts reach the body from the front. */
    public static int opening(LivingEntity fighter, Entity attacker) {
        var s = stances.get(fighter);
        if (s == null) return 0;
        int open = s.brokenUntil;
        if (attacker != null && s.exposedTo == attacker.getId()) open = Math.max(open, s.exposedUntil);
        return Math.max(0, open - fighter.tickCount);
    }

    public static void expose(LivingEntity fighter, LivingEntity foe, int ticks) {
        var s = stance(fighter);
        s.exposedTo = foe.getId();
        s.exposedUntil = fighter.tickCount + ticks;
        report(foe, fighter);
    }

    /** Powers that stagger a fighter also pull the blade out of line. */
    public static void daze(LivingEntity fighter, int ticks) {
        if (fighter.level().isClientSide || !SaberItem.lit(fighter.getMainHandItem())) return;
        var s = stance(fighter);
        if (fighter.tickCount >= s.shelter) s.dazedUntil = Math.max(s.dazedUntil, fighter.tickCount + ticks);
    }

    // ---- What counts as a saber cut ----

    private record Swing(int target, long tick) {}
    private static final WeakHashMap<Player, Swing> swings = new WeakHashMap<>();

    /** Force powers share the player attack damage type. Only a real swing may be parried by reflex. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void swing(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && SaberItem.lit(p.getMainHandItem()))
            swings.put(p, new Swing(event.getTarget().getId(), p.level().getGameTime()));
    }

    public static boolean blades(LivingEntity a, LivingEntity b) {
        return a != b && a.distanceToSqr(b) <= REACH_SQ && a.isAlive() && b.isAlive()
                && SaberItem.lit(a.getMainHandItem()) && SaberItem.lit(b.getMainHandItem());
    }

    public static boolean hostile(LivingEntity a, LivingEntity b) {
        return !a.isSpectator() && !b.isSpectator() && !a.isAlliedTo(b)
                && (!(a instanceof ServerPlayer p) || !(b instanceof ServerPlayer other)
                || p.server.isPvpAllowed() && p.canHarmPlayer(other));
    }

    public static boolean opponents(LivingEntity a, LivingEntity b) { return blades(a, b) && hostile(a, b); }

    /** A melee hit between two lit sabers, including sources that carry no animation. */
    public static boolean contact(LivingEntity defender, DamageSource source) {
        return source != null && source.getDirectEntity() instanceof LivingEntity attacker && attacker == source.getEntity()
                && opponents(attacker, defender) && defender.hasLineOfSight(attacker)
                && !(Compat.epicFight() && SaberClash.kick(source));
    }

    private static boolean cut(LivingEntity defender, DamageSource source) {
        if (!contact(defender, source)) return false;
        if (Compat.epicFight() && SaberClash.animated(source)) return true;
        if (source.getEntity() instanceof ServerPlayer p) {
            var swing = swings.get(p);
            return source.is(DamageTypes.PLAYER_ATTACK) && swing != null && swing.tick == p.level().getGameTime();
        }
        return source.is(DamageTypes.MOB_ATTACK);
    }

    private static int pressure(DamageSource source) {
        return Compat.epicFight() ? SaberClash.pressure(source) : 0;
    }

    private static float catchCost(float damage) {
        return Mth.clamp(CATCH_BASE + CATCH_PER_DAMAGE * damage, CATCH_MIN, CATCH_MAX);
    }

    static int guardCost(DamageSource source, float damage) {
        return Math.max(GUARD_MIN, Math.round(catchCost(damage) * GUARD_SHARE) + pressure(source));
    }

    /** The opponent whose cut this player just stopped on a raised guard, while there is still time to answer. */
    public static LivingEntity riposteTarget(LivingEntity fighter) {
        var s = stances.get(fighter);
        return s != null && fighter.tickCount < s.riposteUntil
                && fighter.level().getEntity(s.riposteTo) instanceof LivingEntity foe && opponents(fighter, foe) ? foe : null;
    }

    private static int riposteTicks(LivingEntity fighter, LivingEntity foe) {
        var s = stances.get(fighter);
        return s == null || s.riposteTo != foe.getId() ? 0 : Math.max(0, s.riposteUntil - fighter.tickCount);
    }

    // Duelists already answer on their own. This is the player's reward for holding the line.
    private static void readyRiposte(LivingEntity fighter, LivingEntity foe) {
        if (!(fighter instanceof Player)) return;
        var s = stance(fighter);
        s.riposteTo = foe.getId();
        s.riposteUntil = fighter.tickCount + RIPOSTE;
    }

    /** One answer per catch, whatever it meets. */
    private static boolean spendRiposte(LivingEntity fighter, LivingEntity foe) {
        boolean ready = riposteTicks(fighter, foe) > 0;
        if (ready) stance(fighter).riposteUntil = -100;
        return ready;
    }

    private static BladeForm form(LivingEntity defender, DamageSource source, int beat) {
        return BladeForm.answer(Compat.epicFight() ? SaberClash.line(source) : BladeForm.ANY, beat, defender.getRandom());
    }

    private static boolean facing(LivingEntity fighter, Vec3 from) {
        Vec3 line = from.subtract(fighter.position()).multiply(1, 0, 1).normalize();
        float yaw = fighter instanceof Player ? fighter.getYRot() : fighter.getYHeadRot();
        return line.dot(Vec3.directionFromRotation(0, yaw)) > FRONT;
    }

    // Reflexes need a free blade. Everything else here is an earned opening.
    private static boolean open(LivingEntity defender, LivingEntity attacker, Vec3 from, Stance s) {
        int now = defender.tickCount;
        if (now < s.brokenUntil || attacker != null && s.exposedTo == attacker.getId() && now < s.exposedUntil) return true;
        if (!facing(defender, from) || defender.isUsingItem() || defender.isSleeping() || defender.isFallFlying()
                || BladeBind.locked(defender)) return true;
        if (now >= s.shelter && (now < s.dazedUntil || Compat.epicFight() && SaberClash.stunned(defender))) return true;
        return spent(defender, s);
    }

    // A cut that touched nothing leaves the blade behind until it recovers.
    private static boolean spent(LivingEntity fighter, Stance s) {
        if (Compat.epicFight() && SaberClash.epic(fighter)) return SaberClash.spent(fighter, s.touched);
        if (!(fighter instanceof ServerPlayer p)) return false;
        float charge = p.getAttackStrengthScale(0);
        float elapsed = charge * p.getCurrentItemAttackStrengthDelay();
        return p.swinging && p.swingTime >= 3 && charge < .62f && elapsed >= 3
                && p.level().getGameTime() - s.touched > p.swingTime + 1;
    }

    // ---- Resolution ----

    // Raised guards and Epic Fight crossings are settled at HIGHEST. The reflex sees what they let through.
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void meet(LivingAttackEvent event) {
        var defender = event.getEntity();
        var source = event.getSource();
        if (!(defender.level() instanceof ServerLevel) || event.getAmount() <= 0 || !defender.isAlive()
                || !SaberItem.lit(defender.getMainHandItem()) || defender.isInvulnerableTo(source)
                || defender instanceof Player p && p.getAbilities().invulnerable) return;
        if (source.getDirectEntity() instanceof ReturningSaber thrown && source.getEntity() instanceof LivingEntity owner) {
            if (thrown(defender, owner, thrown)) event.setCanceled(true);
            return;
        }
        if (!cut(defender, source)) return;
        var attacker = (LivingEntity) source.getEntity();
        // Epic Fight's own guard skill answers at NORMAL and spends stamina instead.
        if (defender instanceof ServerPlayer p && Compat.epicFight() && SaberClash.skillGuard(p)) return;
        var s = stance(defender);
        int now = defender.tickCount;
        if (s.caughtBy == attacker.getId() && now >= s.caughtAt && now - s.caughtAt < DEBOUNCE) {
            event.setCanceled(true);
            return;
        }
        // Blades still springing apart, or held together, have nothing left for a second cut.
        if (BladeBind.recoveringFrom(defender, attacker)) {
            event.setCanceled(true);
            return;
        }
        if (open(defender, attacker, attacker.position(), s)) {
            // The breaking blow spends its force on the blade. The next one finds the body.
            if (now < s.brokenUntil && now - s.brokenAt <= BREAK_GRACE) event.setCanceled(true);
            return;
        }
        event.setCanceled(true);
        s.caughtBy = attacker.getId();
        s.caughtAt = now;
        if (!Compat.epicFight() && defender.swinging && defender.swingTime <= 4 && defender.swingTime >= 0
                && BladeBind.cross(attacker, defender, false)) return;
        int pressure = pressure(source);
        boolean plain = !Compat.epicFight() || !SaberClash.animated(source);
        boolean riposte = spendRiposte(attacker, defender);
        boolean heavy = riposte || pressure >= HEAVY || plain && event.getAmount() >= HEAVY_DAMAGE;
        if (defender instanceof SaberDuelist duelist) {
            if (duelist.reads(attacker, heavy)) {
                guarded(defender, source, true);
                return;
            }
        }
        // A duelist's strings mix in heavy forms for variety. Only a player's are meant to batter a guard down.
        float cost = catchCost(event.getAmount()) + (attacker instanceof SaberDuelist ? pressure / 3 : pressure);
        if (riposte) cost *= RIPOSTE_WEIGHT;
        if (defender instanceof SaberDuelist duelist) cost *= duelist.mettle() * PRACTICED;
        cost *= 1 + Math.min(PASSIVE_CAP, PASSIVE * s.passive++);
        stance(attacker).passive = 0;
        int beat = beat(defender, attacker, s);
        s.form = form(defender, source, heavy ? 3 : beat);
        if (spend(defender, attacker, cost, true)) return;
        boolean spin = beat == 2 && !heavy && defender instanceof SaberDuelist duelist && duelist.spins();
        catching(defender, attacker, s.form, spin);
        if (beat == 3 && tired(defender, attacker) && BladeBind.canLock(attacker, defender)) {
            BladeBind.lock(attacker, defender);
            return;
        }
        if (beat >= 2 && BladeFlurry.ready(attacker, defender)) {
            BladeFlurry.begin(attacker, defender);
            return;
        }
        BladeBind.touch(attacker, defender, BladeLock.GUARD, -1, heavy ? 3 : beat, s.form);
        BladeBind.giveGround(defender, attacker, beat, 1);
        if (defender instanceof SaberDuelist duelist) duelist.caught(attacker);
        if (attacker instanceof SaberDuelist duelist) duelist.pressGuard(defender, beat);
    }

    private static boolean tired(LivingEntity a, LivingEntity b) {
        float one = stance(a).poise, two = stance(b).poise;
        return one < LOCK_POISE && two < LOCK_POISE && one + two < LOCK_SUM;
    }

    private static int beat(LivingEntity defender, LivingEntity attacker, Stance s) {
        int now = defender.tickCount;
        boolean chain = s.foe == attacker.getId() && now >= s.metAt && now - s.metAt <= CHAIN;
        s.beat = chain ? s.beat % 3 + 1 : 1;
        s.foe = attacker.getId();
        s.metAt = now;
        s.contacts++;
        stance(attacker).contacts++;
        return s.beat;
    }

    private static void catching(LivingEntity defender, LivingEntity attacker, BladeForm form, boolean spin) {
        if (defender instanceof ServerPlayer p) {
            BladeGuard.reflex(p, form);
        }
        if (Compat.epicFight()) SaberClash.act(defender, spin ? SaberClash.Act.SPIN : SaberClash.Act.CATCH, form.code());
        else BladeBind.recover(attacker);
    }

    private static boolean thrown(LivingEntity defender, LivingEntity owner, ReturningSaber blade) {
        if (!hostile(owner, defender) || !defender.hasLineOfSight(blade)) return false;
        var s = stance(defender);
        if (open(defender, owner, blade.position(), s)) return false;
        spend(defender, owner, THROWN_COST, true);
        if (defender instanceof ServerPlayer p) BladeGuard.reflex(p, BladeForm.LEFT);
        else if (Compat.epicFight()) SaberClash.act(defender, SaberClash.Act.CATCH, BladeForm.LEFT.code());
        blade.batted(defender);
        return true;
    }

    /** Pay for a catch. Returns true when it broke the guard. */
    static boolean spend(LivingEntity defender, LivingEntity attacker, float cost, boolean saber) {
        var s = stance(defender);
        int now = defender.tickCount;
        s.duel = saber;
        s.contactAt = now;
        int pressure = com.pinnacle.pop.power.Powers.ONLY_THE_FORCE.active(attacker) ? 2 : 1;
        if (saber) {
            s.ceiling = Math.max(WORN, s.ceiling - WEAR * pressure);
            touched(defender);
            if (attacker != null) touched(attacker);
            // Arms tire. Two duelists who read each other perfectly would otherwise fence all day.
            if (defender instanceof SaberDuelist) cost *= 1 + Math.min(1, Math.max(0, ++s.caught - 12) * .07f);
        }
        s.restAt = now + (saber ? REST : REST_IDLE);
        s.poise = Math.max(0, Math.min(s.poise, s.ceiling) - cost * pressure);
        if (s.poise > 0) {
            if (saber && attacker != null) report(attacker, defender);
            return false;
        }
        shatter(defender, attacker, s);
        return true;
    }

    private static void touched(LivingEntity fighter) { stance(fighter).touched = fighter.level().getGameTime(); }

    static void crossed(LivingEntity a, LivingEntity b) {
        for (var fighter : new LivingEntity[]{a, b}) {
            var s = stance(fighter);
            s.poise = Math.max(1, s.poise - CROSSING_COST);
            s.ceiling = Math.max(WORN, s.ceiling - WEAR);
            s.restAt = fighter.tickCount + REST;
            s.contactAt = fighter.tickCount;
            s.duel = true;
            s.contacts++;
            s.passive = 0;
            s.touched = fighter.level().getGameTime();
        }
        report(a, b);
        report(b, a);
    }

    static boolean lockReady(LivingEntity fighter) { return fighter.tickCount >= stance(fighter).lockReady; }
    static void lockUsed(LivingEntity fighter) { stance(fighter).lockReady = fighter.tickCount + LOCK_COOLDOWN; }

    /** Enough blade work behind them, and enough breath left, for a flurry. */
    static boolean warm(LivingEntity fighter) {
        var s = stance(fighter);
        return s.contacts >= BladeFlurry.WARM && fighter.tickCount >= s.flurryReady && fighter.tickCount >= s.brokenUntil
                && s.poise >= 25 && !fighter.isUsingItem() && !fighter.isFallFlying();
    }

    static void flurried(LivingEntity fighter) {
        var s = stance(fighter);
        s.contacts = 0;
        s.flurryReady = fighter.tickCount + BladeFlurry.COOLDOWN;
        s.passive = 0;
        s.duel = true;
        s.contactAt = s.restAt = fighter.tickCount + BladeFlurry.END;
        s.touched = fighter.level().getGameTime() + BladeFlurry.END;
        s.riposteUntil = -100;
        s.beat = 0;
    }

    /** Lost a flurry on points: the blade is out of line for a moment and the guard pays for it. */
    static void outpaced(LivingEntity loser, LivingEntity winner, float cost, int ticks) {
        expose(loser, winner, ticks);
        if (loser instanceof SaberDuelist duelist) duelist.parried();
        spend(loser, winner, cost, true);
    }

    private static void shatter(LivingEntity defender, LivingEntity attacker, Stance s) {
        s.poise = 0;
        s.brokenAt = defender.tickCount;
        s.brokenUntil = defender.tickCount + BREAK_TICKS;
        s.reopen = true;
        s.beat = 0;
        s.shelter = -100;
        if (defender instanceof ServerPlayer p) BladeGuard.shatter(p);
        if (attacker == null) return;
        BladeBind.sunder(attacker, defender, s.form);
        if (defender instanceof SaberDuelist duelist) duelist.opened();
        if (Compat.epicFight()) SaberClash.act(defender, SaberClash.Act.STAGGER, s.form.code());
        report(attacker, defender);
    }

    /** End a blade lock. The loser is open with no blow left over to catch. */
    static void overpower(LivingEntity loser, LivingEntity winner) {
        var s = stance(loser);
        s.duel = true;
        s.contactAt = loser.tickCount;
        s.poise = 0;
        s.brokenAt = loser.tickCount - BREAK_GRACE;
        s.brokenUntil = loser.tickCount + BREAK_TICKS;
        s.reopen = true;
        s.shelter = -100;
        if (loser instanceof ServerPlayer p) BladeGuard.shatter(p);
        if (loser instanceof SaberDuelist duelist) duelist.opened();
        report(winner, loser);
    }

    /**
     * A deliberate guard met this cut. Shared by the held guard, Epic Fight's guard skill and duelists.
     * Returns false when the attack was not a saber cut, so the caller can show an ordinary block.
     */
    public static boolean guarded(LivingEntity defender, DamageSource source, boolean perfect) {
        if (!contact(defender, source)) return false;
        var attacker = (LivingEntity) source.getEntity();
        var s = stance(defender);
        // Multiple colliders can report one strike. Only advance the exchange once.
        boolean repeat = s.foe == attacker.getId() && s.metAt == defender.tickCount && s.beat > 0;
        if (repeat) return true;
        int beat = beat(defender, attacker, s);
        touched(defender);
        touched(attacker);
        s.passive = 0;
        s.contactAt = defender.tickCount;
        s.duel = true;
        s.caughtBy = attacker.getId();
        s.caughtAt = defender.tickCount;
        if (attacker instanceof SaberDuelist duelist) {
            if (perfect) duelist.parried();
            else duelist.pressGuard(defender, beat);
        }
        if (!perfect && beat >= 2 && BladeFlurry.ready(attacker, defender)) {
            BladeFlurry.begin(attacker, defender);
            return true;
        }
        if (!perfect) {
            BladeBind.giveGround(defender, attacker, beat, .5);
            s.form = form(defender, source, beat);
            BladeBind.touch(attacker, defender, BladeLock.GUARD, -1, beat, s.form);
            spendRiposte(attacker, defender);
            readyRiposte(defender, attacker);
            var spent = stance(attacker);
            spent.poise = Math.max(1, spent.poise - BITE);
            spent.restAt = Math.max(spent.restAt, attacker.tickCount + REST);
            spent.duel = true;
            spent.contactAt = attacker.tickCount;
            report(defender, attacker);
            report(attacker, defender);
            return true;
        }
        s.beat = 0;
        spendRiposte(attacker, defender);
        readyRiposte(defender, attacker);
        BladeBind.touch(attacker, defender, BladeLock.PARRY, -1, 0);
        if (Compat.epicFight()) {
            SaberClash.forget(attacker);
            if (defender instanceof ServerPlayer p) SaberClash.reversal(p, attacker);
            else SaberClash.act(defender, SaberClash.Act.PARRY, 1);
        }
        expose(attacker, defender, EXPOSED);
        if (!spend(attacker, defender, pressure(source) >= HEAVY ? HEAVY_PARRY_COST : PARRY_COST, true) && Compat.epicFight())
            SaberClash.act(attacker, SaberClash.Act.TURNED, 0);
        return true;
    }

    /** A kick shoves the guard aside without cutting. It also spoils an opponent's read. */
    public static void kicked(LivingEntity target, LivingEntity attacker) {
        if (!opponents(attacker, target)) return;
        var s = stance(target);
        if (target.tickCount < s.brokenUntil) return;
        s.shelter = target.tickCount + 20;
        if (target instanceof SaberDuelist duelist) duelist.unsettled();
        spend(target, attacker, KICK_COST, true);
    }

    // ---- Clean hits ----

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void land(LivingDamageEvent event) {
        var victim = event.getEntity();
        if (event.getAmount() <= 0 || victim.level().isClientSide) return;
        if (event.getSource().getEntity() instanceof LivingEntity attacker && SaberItem.lit(attacker.getMainHandItem()))
            touched(attacker);
        if (!cut(victim, event.getSource())) return;
        var attacker = (LivingEntity) event.getSource().getEntity();
        var s = stance(victim);
        int now = victim.tickCount;
        boolean opened = now < s.brokenUntil || s.exposedTo == attacker.getId() && now < s.exposedUntil;
        if (opened && !(victim instanceof Player)) event.setAmount(event.getAmount() * CLEAN_HIT * (1 + .06f * Mth.clamp(s.caught - 12, 0, 10)));
        if (now < s.brokenUntil) s.brokenUntil = Math.min(s.brokenUntil, now + HIT_CLOSES);
        s.exposedUntil = Math.min(s.exposedUntil, now + HIT_CLOSES);
        s.reopen = false;
        s.riposteUntil = -100;
        spendRiposte(attacker, victim);
        s.poise = Math.max(s.poise, POISE_AFTER_HIT);
        s.ceiling = Math.max(s.ceiling, FRESH);
        s.shelter = now + SHELTER;
        s.contactAt = now;
        s.duel = true;
        s.beat = 0;
        var winner = stance(attacker);
        winner.poise = Math.min(winner.ceiling, winner.poise + HIT_REWARD);
        report(attacker, victim);
    }

    /** The last cut of a duel gets a moment to breathe. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void won(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        var fallen = event.getEntity();
        if (!(fallen.level() instanceof ServerLevel level) || !(event.getSource().getEntity() instanceof LivingEntity winner)
                || winner == fallen || !SaberItem.lit(winner.getMainHandItem())) return;
        var s = stances.get(fallen);
        if (s == null || !s.duel || fallen.tickCount - s.contactAt > CALM) return;
        if (fallen instanceof SaberDuelist || fallen instanceof Player) finale(level, winner, fallen);
        com.pinnacle.pop.util.Scheduler.later(FINALE + 5, () -> {
            if (winner.isAlive() && !winner.isRemoved() && winner.level() == level && winner.hurtTime == 0
                    && SaberItem.lit(winner.getMainHandItem())) Flourish.CLOSE.play(winner);
        });
    }

    private static final int FINALE = 13;

    // Slow the last cut down for everyone watching. The winner's camera only moves when nobody else is waiting to strike.
    private static void finale(ServerLevel level, LivingEntity winner, LivingEntity fallen) {
        BladeLock.slow(winner, FINALE, .22f);
        BladeLock.slow(fallen, FINALE, .30f);
        // They drop where they stand.
        fallen.setDeltaMovement(fallen.getDeltaMovement().multiply(.25, 0, .25));
        fallen.hurtMarked = true;
        boolean alone = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, winner.getBoundingBox().inflate(14),
                mob -> mob != fallen && mob.isAlive() && mob.getTarget() == winner).isEmpty();
        Fx.send(level, fallen.position(), 56, FxKind.DUEL_FINALE, winner.getId(), fallen.getId(), alone ? 1 : 0);
        Fx.sound(level, fallen.getEyePosition(), com.pinnacle.pop.registry.ForceSounds.SUNDER.get(), 1.1f, .62f);
    }

    /** A fighter who gathers themself again gets most of their guard back. */
    public static void rally(LivingEntity fighter) {
        var s = stance(fighter);
        s.ceiling = Math.max(s.ceiling, 78);
        s.poise = Math.max(s.poise, 78);
        s.brokenUntil = Math.min(s.brokenUntil, fighter.tickCount);
        s.exposedUntil = Math.min(s.exposedUntil, fighter.tickCount);
        s.reopen = false;
        s.passive = 0;
    }

    // Epic Fight cuts are capped beside their own damage bonuses. This covers vanilla combat.
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void cap(LivingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer defender && event.getAmount() > DUEL_FLOOR
                && !(Compat.epicFight() && SaberClash.animated(event.getSource())) && cut(defender, event.getSource()))
            event.setAmount(limit(event.getAmount()));
    }

    public static float limit(float damage) {
        return Math.min(DUEL_CAP, DUEL_FLOOR + (damage - DUEL_FLOOR) * DUEL_SCALE);
    }

    // Tell a player how their opponent is holding up. Both sides of PvP receive their own view.
    private static void report(LivingEntity watcher, LivingEntity foe) {
        if (!(watcher instanceof ServerPlayer p)) return;
        var s = stance(foe);
        Network.CH.send(PacketDistributor.PLAYER.with(() -> p), new FxPacket(FxKind.DUEL_STATE,
                foe.getId(), Math.round(s.poise), Math.round(s.ceiling), opening(foe, p), riposteTicks(p, foe)));
    }
}
