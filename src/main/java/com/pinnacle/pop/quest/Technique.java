package com.pinnacle.pop.quest;

import com.pinnacle.pop.net.CombatCue;
import com.pinnacle.pop.armor.Plating;
import com.pinnacle.pop.campaigns.FrontTrooper;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import com.pinnacle.pop.registry.QuestSounds;
import com.pinnacle.pop.util.Reward;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;

/** One field ability, outside the saved Force power list. Swapping never resets recovery. */
public enum Technique {
    BREAKAWAY(Quest.FIRST_POSTING,"Breakaway",12,Items.FEATHER,
            "The first lesson on the docks was knowing which way to run.",
            "Gain Speed III and Jump Boost II for 4s. Use it to escape a charge."),
    TRIAGE(Quest.FIELD_TEST,"Field Dressing",24,Items.HONEY_BOTTLE,
            "A clone medic showed you how to seal a wound under fire.",
            "Heal 3 hearts and clear poison. Requires injury or poison."),
    VEIL(Quest.MATCHED_PAIR,"Ghost Walk",35,Items.PHANTOM_MEMBRANE,
            "Gingar teaches one rule for live work. Leave the armor. Lose the silhouette.",
            "Become invisible for 6s. Crouch with empty hands for a silent capture."),
    TRACE(Quest.SHIELD_BREAKER,"Echo Sweep",15,Items.COMPASS,
            "A Droideka sees motion as a ripple in its shield. You kept the sensor.",
            "Reveal visible enemies within 16m for 8s. Slow them for 3s."),
    SHELTER(Quest.STORM_OVER_KAMINO,"Shelter",30,Items.PRISMARINE_CRYSTALS,
            "On Kamino you learned to hold a line by protecting the person beside you.",
            "Extinguish allies within 10m, including you. Grant Fire Resistance and Resistance II for 7s."),
    DRAIN(Quest.NO_MASTERS,"Hollow Grasp",26,Items.WITHER_ROSE,
            "The first breath you stole on Moraband still burns in your lungs.",
            "Strike up to 3 visible foes within 6m for 4 magic damage. Heal a heart per hit."),
    FOCUS(Quest.PRISON_BREAK,"Second Wind",22,Items.AMETHYST_SHARD,
            "A miner taught you to breathe in time with the lifts.",
            "Restore 30 mana and gain Regeneration II for 4s."),
    STAND(Quest.IRON_LEGACY,"Hold the Line",32,Items.SHIELD,
            "Mandalore stood where the shield wall broke. Now it is your turn.",
            "Gain Resistance II for 6s and knock back visible foes within 5m."),
    SIGNAL(Quest.SPEARHEAD,"Rally Beacon",45,Items.BEACON,
            "Three captured transmitters now answer a single call.",
            "Heal yourself and nearby teammates for 3 hearts. Grant Speed II and Resistance I for 8s within 10m.");

    public final Quest quest;
    public final String title,lore,effect;
    public final int seconds;
    public final Item icon;
    private static final String SLOT="fieldArt", READY="fieldArtReady";

    Technique(Quest quest,String title,int seconds,Item icon,String lore,String effect) {
        this.quest=quest;
        this.title=title;
        this.seconds=seconds;
        this.icon=icon;
        this.lore=lore;
        this.effect=effect;
    }

    public static Technique forQuest(Quest q) {
        for (var t:values()) if (t.quest==q) return t;
        return null;
    }

    public int recoveryTicks(LivingEntity wearer) {
        return seconds*(Plating.Link.RELAY.active(wearer) ? 18 : 20);
    }

    public String tier() {
        return switch(this) {
            case BREAKAWAY, TRIAGE -> "Scout";
            case TRACE, FOCUS, VEIL, SHELTER, DRAIN -> "Veteran";
            case STAND, SIGNAL -> "Mythic";
        };
    }

    static Technique selected(ServerPlayer p) {
        var q=Quest.byName(Quests.data(p).getString(SLOT));
        return q!=null && Quests.status(p,q)==Quests.Status.CLAIMED ? forQuest(q) : null;
    }

    static long ready(ServerPlayer p) { return Quests.data(p).getLong(READY); }

    static boolean equip(ServerPlayer p,Quest q) {
        var art=forQuest(q);
        if (art==null || Quests.status(p,q)!=Quests.Status.CLAIMED || !p.isAlive() || p.isSpectator()) return false;
        Quests.data(p).putString(SLOT,q.name());
        Reward.SKILL.flash(p,art.title,Component.literal("Equipped   •   [").append(Component.keybind("key.pinnacleofpower.technique")).append("]"));
        p.playNotifySound(QuestSounds.PIN.get(),SoundSource.PLAYERS,.6f,1.1f);
        Quests.sync(p,false);
        return true;
    }

    static boolean hostile(ServerPlayer p,LivingEntity target) {
        if (!target.isAlive() || target.isInvulnerable() || target.isAlliedTo(p) || p.isAlliedTo(target)) return false;
        return target instanceof FrontTrooper unit ? unit.opposes(p) : target instanceof Enemy && target.canAttack(p);
    }

    static boolean activate(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator() || p instanceof FakePlayer || p.isPassenger() || Police.detained(p)) return false;
        var art=selected(p);
        long now=p.level().getGameTime();
        if (art==null || now<ready(p)) return false;
        if (!art.perform(p)) {
            Reward.SKILL.flash(p,art.title,Component.literal(art==TRACE || art==DRAIN ? "No vulnerable enemies in sight" : "Already healthy"));
            return false;
        }
        if (WeaponCache.read(p.getMainHandItem())==WeaponCache.GUILD)
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,100,0,false,false,true));
        int delay=art.recoveryTicks(p);
        if (Plating.Link.MEDIC.active(p)) p.heal(2);
        if (Plating.Link.GUARD.active(p) && !p.hasEffect(MobEffects.ABSORPTION) && p.getAbsorptionAmount()==0)
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,100,0,false,false,true));
        Quests.data(p).putLong(READY,now+delay);
        switch (art) {
            case BREAKAWAY -> CombatCue.BREAKAWAY.on(p);
            case TRIAGE -> CombatCue.DRESSING.on(p);
            case VEIL -> CombatCue.VEIL.burst(p.serverLevel(),p.position(),CombatCue.VEIL.color);
            case TRACE -> CombatCue.SCAN.field(p.serverLevel(),p.position(),16);
            case STAND -> CombatCue.REPULSE.field(p.serverLevel(),p.position(),5);
            case SHELTER -> CombatCue.SHELTER.field(p.serverLevel(),p.position(),10);
            case SIGNAL -> CombatCue.RALLY.field(p.serverLevel(),p.position(),10);
            case FOCUS -> CombatCue.FOCUS.on(p);
            case DRAIN -> { /* Only successful hits have a return trail. */ }
        }
        p.playNotifySound(SoundEvents.BEACON_POWER_SELECT,SoundSource.PLAYERS,.48f,1.4f);
        Reward.SKILL.flash(p,art.title,Component.literal("Recovery  "+(delay+19)/20+"s"));
        Quests.sync(p,false);
        return true;
    }

    private boolean perform(ServerPlayer p) {
        switch (this) {
            case BREAKAWAY -> {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,80,2,false,false,true));
                p.addEffect(new MobEffectInstance(MobEffects.JUMP,80,1,false,false,true));
            }
            case VEIL -> p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,120,0,false,false));
            case TRIAGE -> {
                if (p.getHealth()>=p.getMaxHealth() && !p.hasEffect(MobEffects.POISON)) return false;
                p.removeEffect(MobEffects.POISON);
                p.heal(6);
            }
            case FOCUS -> {
                if (p.getHealth()>=p.getMaxHealth() && PowerData.mana(p)>=PowerData.maxMana(p)) return false;
                PowerManager.grantMana(p,30,0,false);
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,80,1,false,false,true));
            }
            case TRACE, STAND, DRAIN -> {
                int radius=this==TRACE ? 16 : this==DRAIN ? 6 : 5;
                var targets=p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(radius),
                        m -> hostile(p,m) && m.distanceToSqr(p)<=radius*radius && p.hasLineOfSight(m));
                if (this==DRAIN) {
                    targets.sort(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(p)));
                    int hits=0;
                    for (var m:targets) {
                        if (!m.hurt(p.damageSources().indirectMagic(p,p),4)) continue;
                        CombatCue.DRAIN.drain(p,m);
                        if (++hits==3) break;
                    }
                    if (hits>0) p.heal(2*hits);
                    return hits>0;
                }
                if (this==TRACE && targets.isEmpty()) return false;
                if (this==STAND) p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,120,1,false,false,true));
                int marked=0;
                for (var m:targets) {
                    if (this==STAND) m.knockback(1.2,p.getX()-m.getX(),p.getZ()-m.getZ());
                    else {
                        if (marked++<12) CombatCue.CONTACT.mark(p,m);
                        m.addEffect(new MobEffectInstance(MobEffects.GLOWING,160,0,false,false,true));
                        m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,60,1,false,false,true));
                    }
                }
            }
            case SIGNAL, SHELTER -> {
                for (var ally:p.serverLevel().players()) {
                    if (!ally.isAlive() || ally.isSpectator() || ally.distanceToSqr(p)>100
                            || ally!=p && !p.isAlliedTo(ally) && !com.pinnacle.pop.campaigns.Campaigns.squadmates(p,ally)) continue;
                    if (this==SHELTER) {
                        ally.clearFire();
                        ally.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,140,0,false,false,true));
                        ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,140,1,false,false,true));
                        CombatCue.WARD.on(ally);
                        continue;
                    }
                    ally.heal(6);
                    ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,160,1,false,false,true));
                    ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,160,0,false,false,true));
                    CombatCue.INSPIRE.on(ally);
                }
            }
        }
        return true;
    }
}
