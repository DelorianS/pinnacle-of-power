package com.pinnacle.pop.fleet;

import com.pinnacle.pop.PinnacleOfPower;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import static com.pinnacle.pop.fleet.FleetFrame.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class OrdnanceTests {
    private static FleetBattle engage() {
        var battle=new FleetBattle(new Vec3(18300000.5,450,-20400000.5),0);
        battle.step(0,ENGAGE,-1,0,0);
        return battle;
    }

    private static void advance(FleetBattle battle,int ticks,int keys) {
        for(int i=0;i<ticks;i++) battle.step(keys,0,-1,0,0);
    }

    @GameTest(template="arena")
    public static void continuousLock(GameTestHelper h) {
        var battle=engage();
        advance(battle,LOCK_TICKS-1,FIRE);
        var charging=battle.snapshot().ordnance();
        h.assertTrue(charging.lock()==LOCK_TICKS-1 && charging.torpedo()==-1,"No early launch");
        battle.step(0,0,-1,0,0);
        h.assertTrue(battle.snapshot().ordnance().lock()==0,"Releasing fire breaks lock");
        advance(battle,10,FIRE);
        battle.step(FIRE,CYCLE,-1,0,0);
        var next=battle.snapshot();
        h.assertTrue(next.target()!=9 && next.ordnance().lock()<=1,"Cruisers cannot inherit a lock");
        int drone=next.ships().stream().filter(c->c.kind()==DRONE).findFirst().orElseThrow().id();
        battle.step(FIRE,0,drone,0,0);
        h.assertTrue(battle.snapshot().ordnance().lock()==0,"Drones do not charge torpedoes");

        var sortie=engage();
        sortie.pilot(1);
        advance(sortie,50,0);
        advance(sortie,5,FIRE);
        h.assertTrue(sortie.snapshot().ordnance().lock()>0,"Kite acquires a cruiser ahead");
        advance(sortie,25,FIRE|RIGHT);
        h.assertTrue(sortie.snapshot().ordnance().lock()==0,"Turning away breaks the Kite's lock");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void guidedSalvo(GameTestHelper h) {
        var battle=engage();
        advance(battle,LOCK_TICKS,FIRE);
        var launch=battle.frame();
        h.assertTrue(launch.ordnance().torpedo()==9 && launch.ordnance().flight()==FLIGHT_TICKS
                && launch.flashes().stream().filter(f->f.kind()==TORPEDO_LAUNCH).count()==1,
                "Sustained fire launches at the opening cruiser");
        battle.step(0,CYCLE,-1,0,0);
        var mid=battle.frame();
        var o=mid.ordnance();
        h.assertTrue(mid.target()!=9 && o.torpedo()==9 && o.flight()==FLIGHT_TICKS-1 && o.windup()>0,
                "Changing aim leaves the salvo tracking its original target");
        var restored=FleetBattle.load(battle.save());
        h.assertTrue(restored.snapshot().ordnance().equals(o),"Both weapon timers and launch point survive reload");
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try {
            mid.write(buf);
            var wire=FleetFrame.read(buf).ordnance();
            h.assertTrue(!buf.isReadable() && wire.lock()==o.lock() && wire.torpedo()==o.torpedo()
                    && wire.flight()==o.flight() && wire.siege()==o.siege() && wire.windup()==o.windup()
                    && wire.origin().distanceTo(o.origin())<.001,"Observers receive ordnance at world-border precision");
        } finally { buf.release(); }
        advance(restored,o.flight()-1,0);
        var before=restored.frame();
        h.assertTrue(before.ordnance().flight()==1 && before.flashes().stream().noneMatch(f->f.kind()==TORPEDO_HIT),
                "Salvo is still in flight one tick before contact");
        restored.step(0,0,-1,0,0);
        var hit=restored.frame();
        h.assertTrue(hit.ordnance().torpedo()==-1 && hit.ordnance().flight()==0
                && before.find(9).health()-hit.find(9).health()==340
                && hit.flashes().stream().filter(f->f.kind()==TORPEDO_HIT).count()==1,"Single hit on the original cruiser");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void surgeAgainstSiege(GameTestHelper h) {
        var battle=engage();
        var opening=battle.frame();
        var charge=opening.ordnance();
        h.assertTrue(charge.siege()!=opening.target() && opening.find(charge.siege())!=null
                && opening.find(charge.siege()).kind()==CRUISER
                && charge.windup()>=SIEGE_TICKS-1 && charge.windup()<=SIEGE_TICKS,"A flank cruiser telegraphs its beam");
        for(int i=1;i<charge.windup();i++) {
            battle.step(0,0,-1,0,0);
            h.assertTrue(battle.frame().flashes().stream().noneMatch(f->f.kind()==SIEGE_BEAM),"No beam during windup");
        }
        int shield=battle.snapshot().shield();
        var guarded=FleetBattle.load(battle.save());
        battle.step(0,0,-1,0,0);
        guarded.step(0,SURGE,-1,0,0);
        var hit=battle.frame();
        var blocked=guarded.frame();
        int damage=shield-hit.shield();
        int reduced=Math.min(2000,shield+850)-blocked.shield();
        // A drone can land an ordinary eight-point hit on the same tick.
        h.assertTrue(hit.flashes().stream().filter(f->f.kind()==SIEGE_BEAM).count()==1
                && (damage==400 || damage==408),"The beam fires once when the timer expires");
        h.assertTrue(blocked.flashes().stream().anyMatch(f->f.kind()==SIEGE_BEAM) && reduced==damage/4,
                "Last-tick surge absorbs three quarters of the volley");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void interruptSiege(GameTestHelper h) {
        var battle=engage();
        var charge=battle.frame().ordnance();
        for(int i=0;i<charge.windup();i++) {
            battle.step(FIRE,i==0?ORDER:0,i==0?charge.siege():-1,0,0);
            h.assertTrue(battle.frame().flashes().stream().noneMatch(f->f.kind()==SIEGE_BEAM),
                    "Destroying the charging ship cancels its shot");
        }
        var result=battle.snapshot();
        h.assertTrue(result.find(charge.siege())==null && result.ordnance().siege()!=charge.siege(),
                "Coordinated fire takes the marked cruiser out of action");
        h.succeed();
    }
}
