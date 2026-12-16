package com.pinnacle.pop;

import com.pinnacle.pop.client.music.PlanetMusicConfig;
import com.pinnacle.pop.client.music.YouTubeAudioFetcher;
import com.pinnacle.pop.fleet.FleetBattle;
import com.pinnacle.pop.fleet.FleetFrame;
import com.pinnacle.pop.space.IonDrive;
import com.pinnacle.pop.fleet.FlightDeck;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.file.Files;
import java.nio.file.Path;

import static com.pinnacle.pop.fleet.FleetFrame.*;

/** Exercise the same authoritative simulation used by the fleet console, with no terrain dependencies. */
@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class FleetTests {
    private static final Vec3 START = new Vec3(1234.5,450,-4567.75);

    private static void advance(FleetBattle battle,int ticks,int keys) {
        for (int i=0;i<ticks;i++) battle.step(keys,0,-1,0,0);
    }

    @GameTest(template="arena")
    public static void jumpInterlocks(GameTestHelper h) {
        var battle=new FleetBattle(START,0);
        h.assertTrue(battle.jumpReady(),"Clear to jump");
        battle.pilot(1);
        h.assertTrue(!battle.jumpReady(),"No jumps from a fighter");
        battle.standDown();
        battle.step(0,WING,-1,0,0);
        h.assertTrue(!battle.jumpReady(),"Wait for recall");
        battle.step(0,WING,-1,0,0);
        advance(battle,400,0);
        h.assertTrue(battle.jumpReady(),"Fighters recovered");
        battle.step(0,ENGAGE,-1,0,0);
        h.assertTrue(!battle.jumpReady(),"Combat locks hyperdrive");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void ionHandling(GameTestHelper h) {
        for(boolean heavy:new boolean[]{true,false}) {
            var orbit=Vec3.ZERO;
            var surface=Vec3.ZERO;
            for(int i=0;i<50;i++) {
                orbit=IonDrive.velocity(orbit,0,0,1,0,false,false,heavy,true,true);
                surface=IonDrive.velocity(surface,0,0,1,0,false,false,heavy,false,true);
            }
            h.assertTrue(orbit.z>surface.z && surface.z>2.9 && orbit.length()<3.81,"Boost envelope respects networking limit");
            var drift=IonDrive.velocity(orbit,0,0,0,0,false,false,heavy,true,false);
            var air=IonDrive.velocity(orbit,0,0,0,0,false,false,heavy,false,false);
            h.assertTrue(drift.z>air.z,"Space coasts further");
            for(int i=0;i<16;i++) orbit=IonDrive.velocity(orbit,0,0,0,0,false,true,heavy,true,false);
            h.assertTrue(orbit.length()<.05,"Air brake holds station");
        }
        var drive=new IonDrive();
        drive.load(new net.minecraft.nbt.CompoundTag());
        for(int i=0;i<50;i++) h.assertTrue(drive.tick(true),"Legacy saves start with a full burn");
        var tag=new net.minecraft.nbt.CompoundTag();
        drive.save(tag);
        var loaded=new IonDrive();
        loaded.load(tag);
        for(int i=0;i<58;i++) h.assertTrue(!loaded.tick(true),"Empty drive has to cool and recharge");
        h.assertTrue(loaded.tick(true),"Drive restarts at 40 percent");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void fleetBoost(GameTestHelper h) {
        var battle=new FleetBattle(START,0);
        battle.step(FORWARD|AFTERBURNER,SURGE,-1,0,0);
        advance(battle,26,FORWARD|AFTERBURNER);
        var view=battle.window();
        h.assertTrue(view.ships().size()==1 && view.find(0).pos().equals(battle.position())
                && view.flashes().isEmpty(),"Window contains only the current carrier");
        var state=battle.frame();
        h.assertTrue(state.find(0).speed()>6 && (state.drive()&IonDrive.ACTIVE)!=0
                && state.boost()>0 && !state.flashes().isEmpty(),"Afterburner and shield surge are independent");
        var restored=FleetBattle.load(battle.save());
        h.assertTrue(restored.frame().drive()==46,"Charge persists without stuck throttle");
        advance(battle,16,FORWARD|BACK|AFTERBURNER);
        h.assertTrue(battle.frame().find(0).speed()==0,"Opposed throttle brakes to standstill");
        battle.standDown();
        h.assertTrue(battle.pilot(2),"Kite launch");
        advance(battle,70,0);
        advance(battle,18,FORWARD|AFTERBURNER);
        state=battle.frame();
        h.assertTrue(state.find(2).speed()>16 && state.drive()!=battle.window().drive(),"Kite has its own drive");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void carrierManeuvers(GameTestHelper h) {
        var battle=new FleetBattle(START,0);
        h.assertTrue(battle.pilot(0) && battle.frame().phase()==READY,"Bridge ready");
        advance(battle,60,FORWARD|UP|PORT);
        var p=battle.position();
        h.assertTrue(p.z>START.z+80 && p.x>START.x+80 && p.y>START.y+80,"Independent thrust, lift and strafe");
        for (int i=0;i<45;i++) battle.step(RIGHT|DOWN,0,-1,0,.5f);
        var ship=battle.frame().find(0);
        h.assertTrue(ship.yaw()>30 && ship.bank()<0 && ship.pitch()>5 && ship.pos().y<p.y,"Bank, pitch and descend");
        h.assertTrue(Math.abs(ship.local(0,0,-250).distanceTo(ship.local(0,0,250))-500)<.1,"Ship transform preserves length");
        battle.standDown();
        p=battle.position();
        advance(battle,20,0);
        h.assertTrue(p.equals(battle.position()) && battle.frame().find(0).speed()==0,"Console release stops the ship");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void hangarRotation(GameTestHelper h) {
        var battle=new FleetBattle(START,0);
        h.assertTrue(battle.parkedMask()==255 && FlightDeck.BAYS.stream().distinct().count()==8,"Eight occupied berths");
        battle.step(0,WING,-1,0,0);
        advance(battle,123,0);
        var full=battle.frame();
        h.assertTrue(full.launching() && full.doors()==16 && battle.parkedMask()==0,"All bays open and vacated");
        h.assertTrue(full.ships().stream().filter(c->c.kind()==INTERCEPTOR).count()==8,"Wing is airborne");
        h.assertFalse(battle.pilot(4),"Cannot duplicate a deployed ship");
        battle.step(0,WING,-1,0,0);
        advance(battle,400,0);
        var docked=battle.frame();
        h.assertTrue(docked.ships().size()==1 && battle.parkedMask()==255 && docked.doors()==0,"Wing returns and doors close");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void interceptorSortie(GameTestHelper h) {
        var battle=new FleetBattle(START,0);
        h.assertTrue(!battle.pilot(-1) && !battle.pilot(9) && battle.pilot(3),"Only a valid berth can launch");
        h.assertTrue(battle.seat()==3 && battle.parkedMask()==251,"One berth vacated");
        advance(battle,52,0);
        var launch=battle.frame().find(3);
        h.assertTrue(launch.pos().y>START.y+40 && launch.pos().z>START.z+90,"Launch clears the dorsal doors");
        for (int i=0;i<30;i++) battle.step(FORWARD|FIRE,0,-1,-.4f,-.2f);
        var state=battle.frame();
        var fighter=state.find(3);
        h.assertTrue(fighter.speed()>8 && fighter.pitch()<0 && fighter.yaw()<0 &&
                fighter.pos().distanceTo(launch.pos())>150 && START.equals(battle.position()),"Pilot turns the fighter independently");
        h.assertTrue(state.flashes().stream().anyMatch(e->e.kind()==BLUE),"Wing guns active after launch");
        advance(battle,330,FORWARD);
        h.assertTrue(battle.frame().find(3).pos().distanceTo(START)<2601,"Fighter stays within flight control range");
        battle.standDown();
        h.assertTrue(battle.parked(3) && battle.seat()==0,"Safe return to deck");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void bridgeEngagement(GameTestHelper h) {
        var battle=new FleetBattle(START,0);
        battle.step(0,ENGAGE,-1,0,0);
        var initial=battle.snapshot();
        h.assertTrue(initial.ships().stream().filter(c->c.kind()==ESCORT).count()==4 &&
                initial.ships().stream().filter(c->hostile(c.kind())).count()==18,"Opening battle groups");
        var eye=initial.find(0).local(18,69,-139);
        for(var ship:initial.ships()) {
            if(ship.kind()==FLAGSHIP) continue;
            var d=ship.pos().subtract(eye);
            h.assertTrue(d.z>0 && Math.abs(d.x)<1.73*d.z && d.y>-.087*d.z && d.y<.65*d.z,
                    "Opening contact visible from the bridge: "+ship.id());
        }
        advance(battle,38,0);
        var passenger=battle.snapshot();
        var pilot=battle.frame();
        h.assertTrue(passenger.ships().equals(pilot.ships()) && passenger.flashes().isEmpty(),
                "Joining the deck shares positions without consuming the pilot's contact effects");
        h.assertTrue(pilot.shield()<2000 && pilot.flashes().stream().anyMatch(e->e.kind()==IMPACT &&
                e.to().distanceTo(START)<170 && e.from().distanceTo(e.to())>150),
                "Enemy salvo reaches the local shield and produces a directional impact");
        h.assertTrue(pilot.flashes().stream().anyMatch(e->e.kind()==BLUE),"Escorts return fire");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void fleetOrders(GameTestHelper h) {
        var battle=new FleetBattle(START,0);
        battle.step(0,ENGAGE,-1,0,0);
        var original=battle.frame();
        var escort=original.ships().stream().filter(c->c.kind()==ESCORT).findFirst().orElseThrow();
        battle.step(0,0,escort.id(),0,0);
        h.assertTrue(battle.snapshot().target()==original.target(),"An escort cannot be selected as hostile");
        for(int i=0;i<original.ships().size();i++) {
            battle.step(0,CYCLE,-1,0,0);
            var frame=battle.frame();
            h.assertTrue(hostile(frame.find(frame.target()).kind()),"Cycle excludes allied ships");
        }
        int mark=original.target();
        battle.step(0,ORDER,mark,0,0);
        int hp=battle.snapshot().find(mark).health();
        advance(battle,28,0);
        var focused=battle.frame();
        h.assertTrue(focused.order()==FOCUS && focused.find(mark).health()<=hp-100,
                "All four escorts focus on the lock without pilot fire");
        var other=FleetBattle.load(battle.save());
        battle.step(0,ORDER,-1,0,0);
        advance(battle,110,0);
        advance(other,111,0);
        var flanking=battle.snapshot();
        h.assertTrue(flanking.order()==FLANK && flanking.find(escort.id()).pos()
                .distanceTo(other.snapshot().find(escort.id()).pos())>100,"Flank splits off from the focus line");
        battle.step(0,ORDER,-1,0,0);
        h.assertTrue(battle.snapshot().order()==SCREEN,"Order cycle returns to screening");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void fleetVictory(GameTestHelper h) {
        var battle=new FleetBattle(START,0);
        battle.step(0,ENGAGE|WING,-1,0,0);
        var state=battle.frame();
        int surges=0;
        for (int i=0;i<5000 && state.phase()!=WON && state.phase()!=LOST;i++) {
            int command=state.boost()==0 && state.shield()<1250 ? SURGE : 0;
            if (command!=0) surges++;
            // The bridge prioritizes cruisers. Fire only while targets are present.
            int mark=-1;
            for (var s:state.ships()) if (hostile(s.kind())) {mark=s.id();break;}
            battle.step(mark<0?0:FIRE,command,mark,0,0);
            state=battle.frame();
        }
        h.assertTrue(surges>0 && state.wave()==3 && state.phase()==WON,"Shield bursts and coordinated fire clear the third wave");
        h.assertTrue(state.ships().stream().noneMatch(s->hostile(s.kind())) && state.find(0).health()>0,"Flagship survives");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void defeatAndRestart(GameTestHelper h) {
        var battle=new FleetBattle(START,0);
        battle.step(0,ENGAGE,-1,0,0);
        advance(battle,4000,0);
        var lost=battle.frame();
        h.assertTrue(lost.phase()==LOST && lost.find(0).health()==0 && lost.shield()==0,"Unopposed enemy fire defeats the carrier");
        h.assertFalse(battle.pilot(1),"Destroyed carrier cannot launch");
        battle.step(0,ENGAGE,-1,0,0);
        var reset=battle.frame();
        h.assertTrue(reset.phase()==ACTIVE && reset.wave()==1 && reset.find(0).health()==5000 &&
                reset.shield()==2000 && reset.ships().size()==23,"Fresh engagement resets the fleet");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void fleetPersistence(GameTestHelper h) {
        var original=new FleetBattle(START,12);
        original.step(FORWARD,ENGAGE|WING,-1,0,0);
        advance(original,23,FORWARD);
        original.step(FIRE,CYCLE|SURGE|ORDER,-1,0,0);
        var saved=original.save().copy();
        var restored=FleetBattle.load(saved);
        h.assertTrue(saved.equals(restored.save()) && restored.snapshot().order()==FOCUS,
                "Active fleet, orders, launch countdowns and cooldowns round-trip");
        var prior=saved.copy();
        prior.getList("Craft",10).removeIf(t->((net.minecraft.nbt.CompoundTag)t).getInt("Kind")==ESCORT);
        h.assertTrue(FleetBattle.load(prior).snapshot().ships().stream().noneMatch(c->c.kind()==ESCORT),
                "Destroyed escorts stay destroyed on reload");
        prior.remove("Order");
        var legacy=FleetBattle.load(prior).snapshot();
        h.assertTrue(legacy.ships().stream().filter(c->c.kind()==ESCORT).count()==4 && legacy.order()==SCREEN,
                "Earlier saves gain a defensive formation on their first load");
        advance(original,90,FIRE);
        advance(restored,90,FIRE);
        h.assertTrue(original.save().equals(restored.save()),"Restored battle continues from the same launch sequence");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void fleetTelemetry(GameTestHelper h) {
        var battle=new FleetBattle(new Vec3(18524312.25,540.5,-21345000.75),-73.25f);
        battle.step(FIRE|RIGHT,ENGAGE|SURGE|WING|ORDER,-1,-.5f,.4f);
        advance(battle,20,FORWARD|AFTERBURNER);
        var sent=battle.frame();
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try {
            sent.write(buf);
            var got=FleetFrame.read(buf);
            h.assertTrue(buf.readableBytes()==0 && got.time()==sent.time() && got.wave()==sent.wave() &&
                    got.phase()==sent.phase() && got.seat()==sent.seat() && got.target()==sent.target() &&
                    got.shield()==sent.shield() && got.heat()==sent.heat() && got.boost()==sent.boost() && got.drive()==sent.drive() &&
                    got.doors()==sent.doors() && got.launching()==sent.launching() && got.order()==FOCUS,"Command status round-trips");
            h.assertTrue(got.ships().size()==sent.ships().size() && !got.flashes().isEmpty() &&
                    got.flashes().size()==sent.flashes().size(),"Preserve all craft and effects");
            for (var a:sent.ships()) {
                var b=got.find(a.id());
                h.assertTrue(b!=null && a.kind()==b.kind() && a.health()==b.health() &&
                        a.pos().distanceTo(b.pos())<.001 && Math.abs(a.yaw()-b.yaw())<.016 &&
                        Math.abs(a.pitch()-b.pitch())<.016 && Math.abs(a.bank()-b.bank())<.016 &&
                        Math.abs(a.speed()-b.speed())<.004,"Preserve contact "+a.id()+" near the world border");
            }
            for (int i=0;i<got.flashes().size();i++) {
                var a=sent.flashes().get(i);
                var b=got.flashes().get(i);
                h.assertTrue(a.kind()==b.kind() && a.from().distanceTo(b.from())<.001 &&
                        a.to().distanceTo(b.to())<.001,"Preserve effect endpoints");
            }
            h.assertTrue(battle.frame().flashes().isEmpty(),"Effects are sent once");
        } finally {
            buf.release();
        }
        h.succeed();
    }

    @GameTest(template="arena")
    public static void holotableAndMusic(GameTestHelper h) {
        // 1. Holotable custom blocks exist and are strictly single-block waist-high (< 1.0 block tall)
        for (String name : new String[]{"holotable_console", "holotable_emitter", "holotable_deck"}) {
            var block = ForgeRegistries.BLOCKS.getValue(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, name));
            h.assertTrue(block != null && block != net.minecraft.world.level.block.Blocks.AIR, "Registered " + name);
            var shape = block.defaultBlockState().getShape(h.getLevel(), BlockPos.ZERO);
            double maxY = shape.max(Direction.Axis.Y);
            h.assertTrue(maxY > 0.4 && maxY < 1.0, name + " must be waist-high single-block (maxY=" + maxY + ")");
        }

        // 2. YouTube URL matcher & deterministic cache keys
        h.assertTrue(YouTubeAudioFetcher.isYouTubeUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"), "Standard watch URL");
        h.assertTrue(YouTubeAudioFetcher.isYouTubeUrl("https://youtu.be/dQw4w9WgXcQ"), "Short youtu.be URL");
        h.assertTrue(YouTubeAudioFetcher.isYouTubeUrl("https://music.youtube.com/watch?v=dQw4w9WgXcQ"), "YouTube Music URL");
        h.assertFalse(YouTubeAudioFetcher.isYouTubeUrl("https://example.com/theme.ogg"), "Non-YouTube URL");
        String k1 = YouTubeAudioFetcher.cacheKey("https://youtu.be/abc");
        String k2 = YouTubeAudioFetcher.cacheKey("  https://youtu.be/abc  ");
        h.assertTrue(k1.length() == 16 && k1.equals(k2), "Deterministic cache key");

        // 3. PlanetMusicConfig save/load round-trip using a temporary file
        try {
            Path tmp = Files.createTempFile("pop-planet-music-", ".json");
            try {
                PlanetMusicConfig.clearAll();
                PlanetMusicConfig.setVolume(0.62f);
                PlanetMusicConfig.setTrack("pinnacleofpower:naboo", "https://www.youtube.com/watch?v=abc123");
                PlanetMusicConfig.setTrack("pinnacleofpower:coruscant", "C:\\music\\coruscant.ogg");
                PlanetMusicConfig.save(tmp);

                PlanetMusicConfig.clearAll();
                PlanetMusicConfig.load(tmp);
                h.assertTrue(Math.abs(PlanetMusicConfig.volume() - 0.62f) < 0.001f, "Volume round-trip");
                h.assertTrue("https://www.youtube.com/watch?v=abc123".equals(PlanetMusicConfig.getTrack("pinnacleofpower:naboo")),
                        "YouTube track round-trip");
                h.assertTrue("C:\\music\\coruscant.ogg".equals(PlanetMusicConfig.getTrack("pinnacleofpower:coruscant")),
                        "Local file track round-trip");
            } finally {
                PlanetMusicConfig.clearAll();
                Files.deleteIfExists(tmp);
            }
        } catch (Exception e) {
            h.fail("PlanetMusicConfig round-trip failed: " + e.getMessage());
        }
        h.succeed();
    }
}
