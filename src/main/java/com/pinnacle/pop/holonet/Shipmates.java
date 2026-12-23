package com.pinnacle.pop.holonet;

import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.space.Credits;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static com.pinnacle.pop.holonet.Dockwire.*;

/** A signed berth persists. Its actor exists only while the owner is ashore. */
final class Shipmates {
    static final String TAG="pop_ground_crew";
    enum Mate {
        TAVI("Tavi",Species.RODIAN_MECHANIC,"Rodian field medic. Restores 1 heart when wounded, 2 at trust 3. Once per 25s."),
        NIX("Nix",Species.DUROS_PILOT,"Duros pilot. Adds 35 cr to a freight quote, 75 at trust 3.");
        final String title,description;
        final Species species;
        Mate(String title,Species species,String description) {
            this.title=title;this.species=species;this.description=description;
        }
    }
    static Mate active(ServerPlayer p) {
        String name=data(p).getString("ashore");
        for (var m:Mate.values()) if (m.name().equals(name)) return m;
        return null;
    }
    static boolean hired(ServerPlayer p,Mate m) { return data(p).getBoolean("hired"+m); }
    static int cost(ServerPlayer p,Mate m) {
        return hired(p,m) || jobs(p)>0 && !hired(p,Mate.TAVI) && !hired(p,Mate.NIX)?0:120;
    }
    static int trust(ServerPlayer p,Mate m) { return data(p).getInt("trust"+m); }
    static boolean loyal(ServerPlayer p) { return active(p)!=null && trust(p,active(p))>=3; }
    static String voice(ServerPlayer p) {
        var m=active(p);
        if (m==null) return "Your first crewmate signs on free after a dock job. A hired hand can rejoin you at any port.";
        String line;
        if (decision(p)==1) line=m==Mate.TAVI?"Listen. They’re reading every name.":"Well, that’s one way to burn a client list.";
        else if (decision(p)==2) line=m==Mate.TAVI?"New names. Same debts. Who owns the list now?":"Sixteen clean transponders. Nobody can track them.";
        else if (echoes(p)>0) line=m==Mate.TAVI?"That’s no freight code. It’s a pulse.":"There’s a fortune in that recording. Keep a copy.";
        else line=m==Mate.TAVI?"We’re only as fast as our last stretcher.":"First rule of freight. Charge for the return trip.";
        return m.title+"  •  Trust "+trust(p,m)+"/5.  “"+line+"” "+m.description;
    }
    static void sign(ServerPlayer p,Mate m,int offered) {
        if (!atDock(p,Port.here(p.level())) || offered!=cost(p,m)) return;
        if (offered>0 && !Credits.spend(p,offered)) { message(p,"You need "+offered+" cr to hire "+m.title+".");return; }
        standDown(p);
        data(p).putBoolean("hired"+m,true);
        data(p).putString("ashore",m.name());
        message(p,m.title+" signed on. "+m.description);
    }
    static void standDown(ServerPlayer p) {
        var actor=actor(p);
        if (actor!=null) actor.discard();
        data(p).remove("ashore");
    }
    static void bond(ServerPlayer p,boolean crimson) {
        var m=active(p);
        if (present(p,m)) adjust(p,m,(m==Mate.NIX)==crimson?2:1);
    }
    static void verdict(ServerPlayer p,boolean crimson) {
        for (var m:Mate.values()) if (hired(p,m)) adjust(p,m,(m==Mate.NIX)==crimson?2:-2);
    }
    private static void adjust(ServerPlayer p,Mate m,int delta) {
        int old=trust(p,m),now=Math.max(0,Math.min(5,old+delta));
        if (now==old) return;
        data(p).putInt("trust"+m,now);
        message(p,m.title+"  •  Trust "+now+"/5"+(old<3 && now>=3?"  •  "+m.description:""));
    }

    private static UUID id(ServerPlayer p) {
        return UUID.nameUUIDFromBytes(("pop:shipmate/"+p.getUUID()).getBytes(StandardCharsets.UTF_8));
    }
    static Inhabitant actor(ServerPlayer p) {
        var e=p.serverLevel().getEntity(id(p));
        return e instanceof Inhabitant a && a.getTags().contains(TAG) && a.isAlive()?a:null;
    }
    static boolean present(ServerPlayer p,Mate m) {
        if (m==null || active(p)!=m) return false;
        var a=actor(p);
        return a!=null && a.kind==m.species && a.distanceToSqr(p)<=100;
    }
    static boolean retire(Mob actor,ServerLevel l) {
        var d=actor.getPersistentData();
        var p=d.hasUUID("owner")?l.getPlayerByUUID(d.getUUID("owner")):null;
        if (p instanceof ServerPlayer owner && available(owner) && active(owner)!=null
                && actor instanceof Inhabitant a && a.kind==active(owner).species && actor.distanceToSqr(owner)<32*32) return false;
        actor.discard();
        return true;
    }
    static void tick(ServerPlayer p) {
        var m=active(p);
        if (m==null || Port.here(p.level())==null || !available(p)) return;
        var l=p.serverLevel();
        var a=actor(p);
        if (a==null) {
            if (!p.onGround() || p.tickCount%40!=0) return;
            var mark=PortWork.safe(l,p.blockPosition().offset(2,0,1));
            if (mark==null) return;
            a=m.species.type().create(l);
            if (a==null) return;
            a.setUUID(id(p));
            a.setCustomName(Component.literal(m.title+" • "+p.getScoreboardName()));
            a.setPersistenceRequired();
            a.addTag(StreetLife.EXTRA);
            a.addTag(TAG);
            a.getPersistentData().putUUID("owner",p.getUUID());
            a.moveTo(mark.getX()+.5,mark.getY(),mark.getZ()+.5,0,0);
            if (!l.noCollision(a) || !l.getEntities(a,a.getBoundingBox()).isEmpty()) return;
            l.addFreshEntity(a);
            return;
        }
        if (a.kind!=m.species || a.distanceToSqr(p)>=32*32) { a.discard();return; }
        if (a.distanceToSqr(p)>9 && a.getPersistentData().getLong("talkUntil")<=l.getGameTime())
            a.getNavigation().moveTo(p,1.12);
        else a.getNavigation().stop();
        if (m!=Mate.TAVI || a.distanceToSqr(p)>36 || p.getHealth()>p.getMaxHealth()-2
                || data(p).getLong("nextAid")>l.getGameTime() || !a.hasLineOfSight(p)) return;
        data(p).putLong("nextAid",l.getGameTime()+500);
        p.heal(loyal(p)?4:2);
        a.getLookControl().setLookAt(p,45,40);
        l.sendParticles(ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY()+1,p.getZ(),9,.4,.3,.4,.01);
        p.playNotifySound(SoundEvents.BREWING_STAND_BREW,SoundSource.PLAYERS,.45f,1.25f);
        tip(p,"Tavi  •  Bacta applied");
    }
    private Shipmates() {}
}
