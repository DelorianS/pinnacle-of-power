package com.pinnacle.pop.story;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.Droideka;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.trials.Gathering;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

import static com.pinnacle.pop.story.Campaign.*;
import static com.pinnacle.pop.story.Starlight.*;
import static com.pinnacle.pop.story.Starlight.Beat.*;
import static com.pinnacle.pop.story.StarlightEncounter.*;

/** Real saber combat with per-player credit. A defeated actor yields instead of paying normal mob loot. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class StarlightDuel {
    private static final String OWNER="starlightDuel", DOWN="starlightYield";
    private final ServerPlayer player;
    private final Beat beat;
    private final List<Mob> opponents=new ArrayList<>();
    private final ServerBossEvent bar;
    private int age,active=-1;
    private float health;
    private Vec3 strike;

    StarlightDuel(ServerPlayer p,Beat b) {
        player=p;
        beat=b;
        bar=new ServerBossEvent(Component.literal(b.objective),sith(p) ? BossEvent.BossBarColor.PURPLE :
                BossEvent.BossBarColor.YELLOW,BossEvent.BossBarOverlay.NOTCHED_10);
        bar.addPlayer(p);
        spawn();
    }

    private void spawn() {
        age=0;
        health=0;
        active=-1;
        strike=null;
        var ash=ModEntities.ASH.get();
        var knight=ModEntities.JEDI_KNIGHT.get();
        var master=ModEntities.JEDI_MASTER.get();
        var lord=ModEntities.SITH_LORD.get();
        switch (beat) {
            case MARKSMAN -> add(ModEntities.SCOUT.get(),"Glass Needle  /  Assassin",28,0);
            case DESERTER -> add(knight,"Daren Vos  /  Deserter Knight",56,0);
            case BOARDERS -> {
                add(ModEntities.B1.get(),"Breach team",22,-2);
                if (chose(player,MEDICS) && !practiced(player)) add(ModEntities.B1.get(),"Breach team",22,2);
                add(ash,"Praxis  /  Captain Orra",38,0);
            }
            case RYN -> add(ash,"Acolyte Ryn",practiced(player)?32:44,0);
            case PATROL -> add(ash,"Praxis  /  Bridge Guard",chose(player,RYN_ALIVE)?40:30,0);
            case LEVIATHAN -> add(ModEntities.DROIDEKA.get(),"Leviathan  /  Siege engine",chose(player,RYN_ALIVE)?68:52,0);
            case MASTER -> add(master,"Master Irin",chose(player,TRACE)?66:52,0);
            case USURPER -> add(lord,"Vaelis  /  The last master",chose(player,LEGION)?84:58,0);
            case ASCENDANT -> add(ash,"Vaelis  /  Ascendant of Ash",Shatterpoint.published(player)?38:48,0);
            case STORM -> add(lord,"Vaelis  /  Force storm",46,0);
            case OVERLOAD -> add(lord,"Vaelis  /  Vault overload",chose(player,IRIN)?60:42,0);
            case FRIENDS -> {
                add(master,"Sera Korr",chose(player,IRIN)?38:52,-3);
                add(knight,"Daren Vos",Gathering.helped(player)?32:46,3);
            }
            default -> throw new IllegalStateException("No duel at "+beat);
        }
    }

    private void add(EntityType<? extends Mob> type,String name,int hp,int x) {
        var mob=type.create(player.level());
        if (mob==null) throw new IllegalStateException("Unregistered combatant "+name);
        mob.getPersistentData().putUUID(OWNER,player.getUUID());
        mob.setCustomName(Component.literal(name));
        mob.setCustomNameVisible(true);
        if (mob instanceof SaberDuelist duelist && !duelist.scout()) hp = Math.round(hp * 1.15f);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
        mob.setHealth(hp);
        mob.setPersistenceRequired();
        mob.moveTo(Vec3.atBottomCenterOf(beat.pos.offset(x,0,-2)));
        mob.setTarget(player);
        if (player.serverLevel().addFreshEntity(mob)) {
            opponents.add(mob);
            health+=hp;
        }
    }

    boolean tick() {
        if (opponents.isEmpty() || opponents.stream().anyMatch(m->m.isRemoved() && !yielded(m))) {
            // Chunk unload, administrative removal or failed spawn never count as a victory.
            for (var mob:opponents) mob.discard();
            opponents.clear();
            spawn();
            return false;
        }
        age++;
        if (beat==DESERTER && trusted(player) && opponents.get(0).getHealth()<=health*.5) return true;
        if (opponents.stream().allMatch(StarlightDuel::yielded)) return true;
        float remaining=0;
        for (var mob:opponents) {
            if (yielded(mob)) { if (!mob.isRemoved()) mob.discard(); continue; }
            remaining+=mob.getHealth();
            if (!beat.pos.closerToCenterThan(mob.position(),25) || mob.getY()<beat.pos.getY()-3)
                mob.teleportTo(beat.pos.getX()+.5,beat.pos.getY(),beat.pos.getZ()-1.5);
            if (mob.getTarget()!=player) mob.setTarget(player);
        }
        bar.setProgress(Math.min(1,remaining/health));
        if (beat==FRIENDS) tag();
        if (beat==LEVIATHAN && age%100==56 && opponents.get(0) instanceof Droideka d) {
            d.disruptShield(46);
            flash(player,"§6Vents open  •  strike now");
        }
        if (beat==OVERLOAD) overload();
        if (beat==STORM || beat==USURPER || beat==LEVIATHAN
                || beat==FRIENDS && chose(player,TRACE)) barrage();
        support();
        return false;
    }

    private static boolean yielded(Mob mob) { return mob.getPersistentData().getBoolean(DOWN); }

    private void tag() {
        if (opponents.size()!=2) return;
        int period=Gathering.helped(player)?120:80;
        int index=age/period%2;
        if (yielded(opponents.get(index))) index=1-index;
        if (index==active) return;
        active=index;
        var lead=opponents.get(index);
        for (var mob:opponents) {
            if (yielded(mob)) continue;
            boolean idle=mob!=lead;
            mob.setNoAi(idle);
            mob.setInvulnerable(idle);
            mob.setGlowingTag(!idle);
            if (idle) mob.teleportTo(index==0 ? 8.5 : -7.5,97,-4.5);
            else {
                Vec3 delta=Vec3.atBottomCenterOf(beat.pos).subtract(player.position()).normalize();
                Vec3 pos=player.position().add(delta.scale(4));
                if (beat.pos.closerToCenterThan(pos,13)) mob.teleportTo(pos.x,97,pos.z);
            }
        }
        bar.setName(Component.literal("Sera & Daren  /  "+lead.getName().getString()+" leads"));
        flash(player,"§bSwitch  •  strike "+lead.getName().getString());
        bell(player,1.5f);
    }

    // The last phase repeats the rhythm Rook taught on the siege deck.
    private void overload() {
        int t=age%54;
        if (t<24 || t>44) return;
        if (t==24) {
            strike=player.position();
            bell(player,.65f);
        }
        ring(player,strike.add(0,.2,0),.5+(44-t)*.28,RED);
        flash(player,t<35 ? "§cOverload  •  wait for Rook" : "§6Rook  •  Jump now!");
        if (t==44 && player.getY()<strike.y+.35)
            player.hurt(player.damageSources().magic(),4);
    }

    private void barrage() {
        int period=beat==STORM && !chose(player,IRIN) ? 60 : 84;
        int t=age%period;
        if (t==15) {
            strike=player.position();
            bell(player,.5f);
        }
        if (strike==null) return;
        if (t<41) {
            if (t%3==0) ring(player,strike.add(0,.18,0),3,RED);
            flash(player,"§cVacate the red circle");
        } else {
            player.serverLevel().sendParticles(player,ParticleTypes.ELECTRIC_SPARK,true,strike.x,strike.y+1,
                    strike.z,70,1.1,1.6,1.1,.3);
            if (strike.distanceToSqr(player.position())<9) player.hurt(player.damageSources().magic(),4);
            strike=null;
        }
    }

    private void support() {
        if (age%90!=60) return;
        boolean late=beat==ASCENDANT || beat==STORM || beat==OVERLOAD;
        if (late && chose(player,MEDICS) || beat==FRIENDS && chose(player,IRIN)) player.heal(2);
        String ally=switch (beat) {
            case ASCENDANT -> "Sera";
            case STORM -> chose(player,DAREN) ? "Daren" : null;
            case OVERLOAD -> !chose(player,IRIN) || practiced(player) ? "Rook" : chose(player,DAREN) ? "Daren" : null;
            case MASTER, USURPER -> chose(player,LEGION) ? "Legion" : null;
            case LEVIATHAN, FRIENDS -> chose(player,RYN_ALIVE) ? "Ryn" : null;
            default -> null;
        };
        if (ally==null) return;
        for (var mob:opponents) if (!yielded(mob) && !mob.isInvulnerable()) {
            // Cover fire can stagger but cannot finish a fight for a player.
            if (mob.getHealth()>5) mob.setHealth(mob.getHealth()-4);
            player.serverLevel().sendParticles(player,ParticleTypes.CRIT,true,mob.getX(),mob.getY()+1,mob.getZ(),15,.3,.3,.3,.1);
            flash(player,"§b"+ally+"  •  Cover fire");
            break;
        }
    }

    List<Mob> opponents() { return List.copyOf(opponents); }

    void close() {
        bar.removeAllPlayers();
        for (var mob:opponents) if (!mob.isRemoved()) mob.discard();
        opponents.clear();
    }

    @SubscribeEvent public static void target(LivingChangeTargetEvent e) {
        if (e.getNewTarget()!=null && e.getEntity().getPersistentData().hasUUID(OWNER)
                && !e.getNewTarget().getUUID().equals(e.getEntity().getPersistentData().getUUID(OWNER))) e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void hit(LivingAttackEvent e) {
        var victim=e.getEntity();
        var source=e.getSource().getEntity();
        if (victim.getPersistentData().hasUUID(OWNER) && (source==null
                || !source.getUUID().equals(victim.getPersistentData().getUUID(OWNER)))) e.setCanceled(true);
        if (source instanceof Mob m && m.getPersistentData().hasUUID(OWNER)
                && !victim.getUUID().equals(m.getPersistentData().getUUID(OWNER))) e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void yieldDuel(LivingDeathEvent e) {
        var mob=e.getEntity();
        if (!mob.getPersistentData().hasUUID(OWNER)) return;
        e.setCanceled(true);
        mob.setHealth(1);
        if (e.getSource().getEntity() instanceof ServerPlayer p && p.getUUID().equals(mob.getPersistentData().getUUID(OWNER))) {
            mob.getPersistentData().putBoolean(DOWN,true);
            mob.setInvulnerable(true);
            if (mob instanceof Mob m) m.setNoAi(true);
        }
    }
    @SubscribeEvent public static void discardOrphan(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() && e.getEntity() instanceof Mob m && m.getPersistentData().hasUUID(OWNER)) e.setCanceled(true);
    }
}
