package com.pinnacle.pop.relic;

import com.pinnacle.pop.net.CombatCue;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.power.PowerData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static com.pinnacle.pop.relic.ForceRelic.*;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class RelicCombat {
    private RelicCombat() {}

    static final class Combo {
        int retaliation=-1,target=-1,weapon,hits,kills,still;
        long drum,spine,last,swap,blade,bolt,firstKill,chorus;
        void reset() {
            retaliation=target=-1;
            drum=spine=chorus=0;
            weapon=hits=kills=still=0;
            last=swap=blade=bolt=firstKill=0;
        }
    }

    public static float regen(ServerPlayer p) {
        return Attunement.get(p).has(WELL)?1.2f:1;
    }
    public static void parry(ServerPlayer p) {
        var s=Attunement.get(p);
        long now=p.level().getGameTime();
        s.lockUntil=now+100;
        if (s.has(WIND)) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,80,1,false,false,true));
        if (s.has(CHORUS)) s.combo.chorus=now+120;
        if (s.has(LIFELINE) && p.getHealth()<p.getMaxHealth() && now>=s.data.getLong("bellReady")) {
            s.data.putLong("bellReady",now+240);
            p.heal(2);
            PowerData.addMana(p,6);
            flash(p,LIFELINE);
        }
        if (s.has(CHIME)) PowerData.addMana(p,12);
        if (s.has(REPLY)) s.combo.blade=now+80;
        if (s.has(MANDATE)) s.combo.bolt=now+100;
    }

    private static boolean valid(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !(p instanceof FakePlayer);
    }
    private static boolean hostile(ServerPlayer p,LivingEntity e) {
        return e instanceof Enemy && !e.isAlliedTo(p) && !p.isAlliedTo(e);
    }
    private static void flash(ServerPlayer p,ForceRelic r) {
        p.displayClientMessage(Component.literal("✦  "+r.title).withStyle(s->s.withColor(r.stat.color&0xFFFFFF)),true);
        CombatCue.RELIC.burst(p.serverLevel(),p.position(),r.stat.color);
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.42f,1.65f);
    }

    @SubscribeEvent(priority=EventPriority.LOW)
    public static void strike(LivingHurtEvent event) {
        if (event.getAmount()<=0) return;
        var source=event.getSource();
        if (event.getEntity() instanceof ServerPlayer defender && valid(defender)) {
            var s=Attunement.get(defender);
            s.lockUntil=defender.level().getGameTime()+100;
            if (source.getEntity() instanceof LivingEntity foe && hostile(defender,foe)
                    && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                float scale=1;
                if (s.has(ACKLAY) && source.getDirectEntity()==foe) {
                    s.combo.retaliation=foe.getId();
                    s.combo.spine=defender.level().getGameTime()+100;
                }
                if (s.has(WATCH) && defender.getHealth()<defender.getMaxHealth()*.5f) scale-=.15f;
                if (s.has(IRON)) scale-=.08f;
                if (s.has(BULWARK) && source.getDirectEntity() instanceof PlasmaBolt) scale-=.25f;
                if (s.has(VEIL) && defender.getHealth()>=defender.getMaxHealth()) scale-=.30f;
                if (s.has(SINGULARITY)) scale+=.15f;
                event.setAmount(event.getAmount()*scale);
            }
        }
        if (!(source.getEntity() instanceof ServerPlayer p) || !valid(p)) return;
        var foe=event.getEntity();
        var s=Attunement.get(p);
        long now=p.level().getGameTime();
        s.lockUntil=now+100;
        if (!hostile(p,foe) || (s.gear|s.echo)==0) return;
        var c=s.combo;
        boolean shot=source.getDirectEntity() instanceof PlasmaBolt;
        boolean saber=source.getDirectEntity()==p && SaberItem.lit(p.getMainHandItem());
        float scale=1;
        if (s.has(DAWN) && p.getHealth()>=p.getMaxHealth()) scale+=.12f;
        if (c.spine>now && c.retaliation==foe.getId()) { scale+=.40f;c.spine=0;flash(p,ACKLAY); }
        if (saber && c.drum>now) { scale+=.60f;c.drum=0;flash(p,MANDO); }
        if (shot && s.has(HAWK)) scale+=.1f;
        if (shot && s.has(HORIZON) && p.distanceToSqr(foe)>=256) scale+=.2f;
        if (saber && s.has(EDGE)) scale+=.1f;
        if (s.has(OPENING) && foe.getHealth()>=foe.getMaxHealth()) scale+=.2f;
        if (s.has(MARK) && foe.getHealth()<foe.getMaxHealth()*.3f) scale+=.25f;
        if (s.has(EMBER) && p.getHealth()<p.getMaxHealth()*.5f) scale+=.18f;
        if (s.has(SINGULARITY)) scale+=.22f;
        if (c.target!=foe.getId()) {
            c.target=foe.getId();
            c.weapon=c.hits=0;
        }
        if (s.has(SURGE)) {
            if (now-c.last>80) c.hits=0;
            c.last=now;
            if (++c.hits==3) {
                c.hits=0;
                scale+=.35f;
                flash(p,SURGE);
            }
        }
        if (s.has(SWITCH) && (shot || saber)) {
            int weapon=shot?1:2;
            if (c.weapon!=0 && c.weapon!=weapon && now<c.swap) {
                scale+=.30f;
                PowerData.addMana(p,4);
                flash(p,SWITCH);
            }
            c.weapon=weapon;
            c.swap=now+100;
        }
        if (saber && c.blade>now) { scale+=.45f;c.blade=0;flash(p,REPLY); }
        if (shot && c.bolt>now) { scale+=.50f;c.bolt=0;flash(p,MANDATE); }
        event.setAmount(event.getAmount()*scale);
    }

    /** After mitigation, so blocked hits and ordinary chip damage cannot consume Second Sun. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void protect(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !valid(p) || event.getAmount()<=0
                || !(event.getSource().getEntity() instanceof LivingEntity foe) || !hostile(p,foe)
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        var s=Attunement.get(p);
        long now=p.level().getGameTime();
        if (s.has(SECOND) && event.getAmount()>=p.getHealth() && now>=s.data.getLong("secondReady")) {
            s.data.putLong("secondReady",now+1800);
            event.setAmount(Math.max(0,p.getHealth()-2));
            if (p.getHealth()<2) p.setHealth(2);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,80,1,false,false,true));
            flash(p,SECOND);
        } else if (s.has(CARAPACE) && now>=s.data.getLong("shellReady")) {
            s.data.putLong("shellReady",now+600);
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,120,0,false,false,true));
            flash(p,CARAPACE);
        }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void defeat(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || !valid(p) || !hostile(p,event.getEntity())
                || event.getEntity() instanceof Mob m && m.getSpawnType()==MobSpawnType.SPAWNER) return;
        var s=Attunement.get(p);
        s.win(p);
        if (s.has(MANDO) && event.getSource().getDirectEntity() instanceof PlasmaBolt)
            s.combo.drum=p.level().getGameTime()+160;
        if (s.has(BANE) && p.getHealth()<p.getMaxHealth()*.5f) {
            p.heal(4);
            PowerData.addMana(p,10);
            flash(p,BANE);
        }
        if (s.has(CHORUS) && s.combo.chorus>p.level().getGameTime()) {
            s.combo.chorus=0;
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,160,0));
            flash(p,CHORUS);
        }
        if (s.has(TIDE)) PowerData.addMana(p,5);
        if (s.has(HUNGER)) p.heal(1);
        if (s.has(COMET)) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,80,1,false,false,true));
        if (s.has(CHAIN)) {
            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            p.removeEffect(MobEffects.WEAKNESS);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,60,0,false,false,true));
        }
        if (s.has(VAULT)) {
            var c=s.combo;
            long now=p.level().getGameTime();
            if (now-c.firstKill>240) c.kills=0;
            if (c.kills==0) c.firstKill=now;
            if (++c.kills==3) {
                c.kills=0;
                p.heal(6);
                PowerData.addMana(p,25);
                flash(p,VAULT);
            }
        }
    }
}
