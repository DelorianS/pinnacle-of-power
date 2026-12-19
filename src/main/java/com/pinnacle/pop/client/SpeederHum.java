package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

/** A whine that travels with each passing speeder and bends in pitch as it closes and recedes. */
final class SpeederHum extends AbstractTickableSoundInstance {
    private record Car(AirLane lane, long n) {}

    private static final double RANGE = 44;
    private static final int VOICES = 5;
    // Below the real speed of sound, so a pass at city speed bends by a clearly audible amount.
    private static final double SOUND_SPEED = 72;
    // Played only on the client, so it needs no registry entry and no matching server.
    private static final SoundEvent EVENT = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"speeder_hum"));
    private static final Map<Car,SpeederHum> ACTIVE = new HashMap<>();

    private final Car car;
    private final float tone;
    private float swell;

    private SpeederHum(Car car) {
        super(EVENT,SoundSource.AMBIENT,SoundInstance.createUnseededRandom());
        this.car = car;
        int id = car.lane.id(car.n);
        // Liners are the larger hulls in CapitalSky.
        tone = id%5 == 0 ? .74f : .94f + .05f*(id%7);
        looping = true;
        delay = 0;
        volume = .001f;
        attenuation = Attenuation.NONE;
        follow();
    }

    @Override public boolean canStartSilent() { return true; }

    @Override public void tick() {
        if (ACTIVE.get(car) != this) stop();
        else follow();
    }

    private void follow() {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 at = car.lane.position(car.n,mc.level.getGameTime());
        Vec3 from = at.subtract(mc.gameRenderer.getMainCamera().getPosition());
        double distance = Math.max(1,from.length());
        Vec3 motion = car.lane.velocity();
        if (mc.player != null && mc.player.isPassenger())
            motion = motion.subtract(mc.player.getRootVehicle().getDeltaMovement().scale(20));
        double closing = Mth.clamp(-motion.dot(from)/distance,-32,32);
        x = at.x; y = at.y; z = at.z;
        pitch = (float)Mth.clamp(tone*SOUND_SPEED/(SOUND_SPEED-closing),.5,2);
        swell = Math.min(1,swell+.12f);
        float near = (float)Math.max(0,1-distance/RANGE);
        volume = swell*.62f*near*Mth.sqrt(near);
    }

    /** Called once per client tick while the player is in the city. */
    static void update(Minecraft mc) {
        double time = mc.level.getGameTime();
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        ACTIVE.keySet().removeIf(car -> car.lane.position(car.n,time).distanceToSqr(cam) > (RANGE+4)*(RANGE+4));
        if (mc.player.tickCount%4 != 0) return;
        ACTIVE.values().removeIf(hum -> !mc.getSoundManager().isActive(hum) && hum.swell > .5f);
        if (ACTIVE.size() >= VOICES) return;
        var near = new ArrayList<Car>();
        scan(near,cam,time,true);
        scan(near,cam,time,false);
        near.removeIf(ACTIVE::containsKey);
        near.sort(Comparator.comparingDouble(car -> car.lane.position(car.n,time).distanceToSqr(cam)));
        for (Car car : near) {
            if (ACTIVE.size() >= VOICES) break;
            var hum = new SpeederHum(car);
            ACTIVE.put(car,hum);
            mc.getSoundManager().play(hum);
        }
    }

    static void silence() { ACTIVE.clear(); }

    private static void scan(ArrayList<Car> out, Vec3 cam, double time, boolean east) {
        double along = east ? cam.x : cam.z, across = east ? cam.z : cam.x;
        int low = Math.floorDiv(Mth.floor(across-RANGE)-24,48), high = Math.floorDiv(Mth.floor(across+RANGE)-24,48)+1;
        for (int road=low; road<=high; road++) for (int i=0; i<AirLane.COUNT; i++) {
            var lane = AirLane.of(road,i,east);
            if (lane == null || Math.abs(lane.height()-cam.y) > RANGE || Math.abs(lane.across()-across) > RANGE) continue;
            for (long n = lane.first(along,time,RANGE); n <= lane.first(along,time,RANGE) + 2*RANGE/lane.spacing() + 3; n++)
                if (lane.position(n,time).distanceToSqr(cam) < RANGE*RANGE) out.add(new Car(lane,n));
        }
    }
}
