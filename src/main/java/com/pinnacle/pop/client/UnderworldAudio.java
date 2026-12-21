package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.city.NightTrain;
import com.pinnacle.pop.life.Inhabitant;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

final class UnderworldAudio extends AbstractTickableSoundInstance {
    private static final SoundEvent VALVE=cue("relief_valve"), FREIGHT=cue("freight_flyby");
    private static final SoundEvent[] VOICES=new SoundEvent[8];
    static {
        for (int i=0;i<VOICES.length;i++) VOICES[i]=cue("commuter_"+i);
    }

    private static SoundEvent cue(String id) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,id));
    }

    private static UnderworldAudio active;
    private final ClientLevel world;
    private int nextMachinery=120;
    private static int nextVoice,lastVoice=-1;
    private static NightTrain carriage;
    private boolean turbine;
    private static EntityBoundSoundInstance voice;

    private UnderworldAudio(ClientLevel level) {
        super(cue("the_works"),SoundSource.AMBIENT,SoundInstance.createUnseededRandom());
        world=level;
        looping=true;
        relative=true;
        attenuation=Attenuation.NONE;
        volume=.001f;
    }

    static void update(Minecraft mc) {
        var manager=mc.getSoundManager();
        if (active!=null && (active.world!=mc.level || mc.player==null || active.isStopped())) {
            manager.stop(active);
            if (active.world!=mc.level) nextVoice=0;
            active=null;
        }
        var p=mc.player;
        NightTrain train=p!=null && p.getVehicle() instanceof NightTrain t?t:null;
        if (carriage!=train) {
            if (voice!=null) manager.stop(voice);
            voice=null;
            carriage=train;
            nextVoice=0;
        }
        if (p==null || mc.isPaused() || !Coruscant.CITY.equals(mc.level.dimension().location())
                || mc.options.getSoundSourceVolume(SoundSource.MASTER)==0) return;
        if (train!=null && mc.options.getSoundSourceVolume(SoundSource.NEUTRAL)>0) passengers(mc,train);
        if (p.getY()<27 && mc.options.getSoundSourceVolume(SoundSource.AMBIENT)>0
                && (active==null || p.tickCount%40==0 && !manager.isActive(active))) {
            active=new UnderworldAudio(mc.level);
            manager.play(active);
        }
    }

    @Override public void tick() {
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if (p==null || mc.level!=world || active!=this) { stop(); return; }
        var train=p.getVehicle() instanceof NightTrain t?t:null;
        float depth=Mth.clamp((27-(float)p.getY())/60,0,1);
        float target=depth*(train==null?.32f:.14f);
        volume=Mth.approach(volume,target,.006f);
        if (volume<=0 && depth==0) { stop(); return; }

        if (train==null) {
            if (--nextMachinery<=0 && depth>.35f) {
                turbine=!turbine;
                nextMachinery=240+random.nextInt(290);
                float angle=random.nextFloat()*Mth.TWO_PI;
                world.playLocalSound(p.getX()+Mth.cos(angle)*6,p.getY()+(turbine?5:0),p.getZ()+Mth.sin(angle)*6,
                        turbine?FREIGHT:VALVE,SoundSource.AMBIENT,.46f,.88f+random.nextFloat()*.24f,false);
            }
        }
    }

    private static void passengers(Minecraft mc,NightTrain train) {
        var p=mc.player;
        var random=mc.level.random;
        // Leave the platform announcement and both door chimes clear.
        int age=train.current().tick()-NightTrain.DWELL;
        if (age<10 || age>27 || p.tickCount<nextVoice) return;
        var riders=train.getPassengers().stream().filter(Inhabitant.class::isInstance).toList();
        if (riders.isEmpty()) return;
        var speaker=riders.get(random.nextInt(riders.size()));
        int index=random.nextInt(lastVoice<0?VOICES.length:VOICES.length-1);
        if (index>=lastVoice && lastVoice>=0) index++;
        lastVoice=index;
        nextVoice=p.tickCount+130;
        voice=new EntityBoundSoundInstance(VOICES[index],SoundSource.NEUTRAL,.47f,
                .94f+random.nextFloat()*.12f,speaker,random.nextLong());
        mc.getSoundManager().play(voice);
    }
}
