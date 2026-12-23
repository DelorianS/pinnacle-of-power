package com.pinnacle.pop.story;

import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.space.Credits;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** A personal recording of the yard accident. No spawned mobs, forced camera turns or quest locks. */
final class FirstWatch {
    static final int FIRST=40*20, INTERVAL=160*20, WINDOW=20*20, COUNT=6;
    private static final String[] VOICE={
            "Jori  /  The yard recorder survived. See that spark? Hold it in your sights.",
            "Dockhand  /  Fuel line’s gone! Get behind the blue shield!",
            "Tower  /  The gantry’s swinging loose. Duck under the sparks!",
            "Jori  /  Hear the short in the cable? Jump the pulse as it passes.",
            "Daren  /  I’m under the engine! Follow the blue sparks back to me!",
            "Jori  /  The last signal is yours. Kneel to send a rescue flare."
    };
    private static final String[] PROMPT={
            "Track the drifting spark", "Move into the blue ring", "Crouch as the sparks pass",
            "Jump as the wave reaches you", "Touch both blue signals", "Kneel in place to transmit"
    };
    private static final String[] FOUND={
            "An engine whines. Someone has cut the safety cable.",
            "A shield opens over the workers. One child is still outside.",
            "You hear metal strike stone. Then a voice, counting breaths.",
            "Between two bursts of static, a second heartbeat.",
            "Daren  /  I knew someone would come.",
            "Tower  /  Signal received. We have them both."
    };
    static void tick(ServerPlayer p) {
        var d=Campaign.data(p);
        if (!d.contains("watch") || d.getInt("watch")>=FIRST+(COUNT-1)*INTERVAL+WINDOW) return;
        // The recording asks the player to move to a target, which a sealed cell may put out of reach.
        if (Police.detained(p)) {
            d.remove("watchWorld");
            return;
        }
        int clock=d.getInt("watch"), elapsed=clock-FIRST;
        int i=elapsed/INTERVAL, t=elapsed%INTERVAL;
        if (elapsed<0 || t>=WINDOW || d.getInt("played")>i) {
            d.putInt("watch",clock+1);
            return;
        }
        // Hold the cue during flight or combat, and recenter a recording after a dimension change.
        if (p.isPassenger() || p.isSleeping() || p.getLastHurtByMob()!=null
                && p.tickCount-p.getLastHurtByMobTimestamp()<60) return;
        d.putInt("watch",clock+1);
        if (t==0 || !p.level().dimension().location().toString().equals(d.getString("watchWorld"))) {
            d.putString("watchWorld",p.level().dimension().location().toString());
            d.putDouble("wx",p.getX()); d.putDouble("wy",p.getY()); d.putDouble("wz",p.getZ());
            d.putFloat("heading",p.getYRot());
            d.putInt("lock",0);
            Campaign.hint(p,"§bYard recorder 0"+(i+1)+"  §7•  §f"+VOICE[i]);
            sound(p,switch (i) {
                case 0 -> SoundEvents.AMETHYST_BLOCK_RESONATE;
                case 1 -> SoundEvents.BEACON_ACTIVATE;
                case 2 -> SoundEvents.CHAIN_BREAK;
                case 3 -> SoundEvents.RESPAWN_ANCHOR_CHARGE;
                case 4 -> SoundEvents.WARDEN_HEARTBEAT;
                default -> SoundEvents.NOTE_BLOCK_CHIME.value();
            },.86f);
        }
        Vec3 base=new Vec3(d.getDouble("wx"),d.getDouble("wy"),d.getDouble("wz"));
        Vec3 ahead=Vec3.directionFromRotation(0,d.getFloat("heading"));
        Vec3 side=new Vec3(-ahead.z,0,ahead.x);
        int lock=d.getInt("lock");
        boolean success=false;
        int phase=t%70;
        if (p.distanceToSqr(base)<24*24) {
            switch (i) {
                case 0 -> {
                    Vec3 spark=base.add(ahead.scale(3)).add(side.scale(Math.sin(t*.04)*1.3)).add(0,1.5+.42*Math.sin(t*.08),0);
                    if (t%2==0) dots(p,ParticleTypes.ELECTRIC_SPARK,spark,7);
                    lock=spark.subtract(p.getEyePosition()).normalize().dot(p.getLookAngle())>.974 ? lock+1 : 0;
                    success=lock>=20;
                }
                case 1,4 -> {
                    Vec3 target=base.add(ahead.scale(i==1 ? 4 : 2)).add(side.scale(i==1 ? 0 : lock==0 ? -2.8 : 2.8));
                    if (t%4==0) ring(p,target.add(0,.32,0),1,ParticleTypes.SOUL_FIRE_FLAME);
                    if (Math.hypot(target.x-p.getX(),target.z-p.getZ())<1.15 && Math.abs(target.y-p.getY())<2) {
                        sound(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.4f);
                        success=++lock>=(i==1 ? 1 : 2);
                    }
                }
                case 2,3 -> {
                    Vec3 line=base.add(ahead.scale((48-phase)*.12)).add(0,i==2 ? 1.65 : .22,0);
                    if (phase==32) sound(p,SoundEvents.NOTE_BLOCK_HAT.value(),1.3f);
                    if (phase%2==0) for (int k=-5;k<=5;k++)
                        dots(p,i==2 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.END_ROD,line.add(side.scale(k*.4)),1);
                    success=Math.abs(p.position().subtract(line).dot(ahead))<.45
                            && Math.abs(p.position().subtract(base).dot(side))<=2 && phase>15
                            && (i==2 ? p.isShiftKeyDown() && p.onGround() : !p.onGround() && p.getY()>base.y+.5);
                }
                case 5 -> {
                    lock=p.isShiftKeyDown() && p.onGround() && p.position().distanceToSqr(base)<2 ? lock+1 : 0;
                    if (t%5==0) ring(p,base.add(0,.18,0),1.7-lock*.025,ParticleTypes.END_ROD);
                    success=lock>=50;
                }
            }
        }
        d.putInt("lock",lock);
        if (t%12==0) p.displayClientMessage(Component.literal("§b♫  §f"+PROMPT[i]+"   §7"+((WINDOW-t+19)/20)+"s"),true);
        if (!success && t<WINDOW-1) return;
        d.putInt("played",i+1);
        if (success) {
            d.putInt("recovered",d.getInt("recovered")+1);
            Credits.add(p,25);
            sound(p,SoundEvents.EXPERIENCE_ORB_PICKUP,1.1f+i*.12f);
            Campaign.hint(p,FOUND[i]+"  §6+25 credits");
            if (i==5) for (int h=1;h<=15;h++) dots(p,ParticleTypes.FIREWORK,base.add(0,h,0),8);
        } else Campaign.hint(p,"§7Yard recorder  /  Fragment lost to static.");
        if (i==5) {
            int n=d.getInt("recovered");
            if (n>=4) Credits.add(p,100);
            Campaign.hint(p,"Jori  /  "+n+"/6  •  "+(n>=4
                    ? "Enough to prove it was sabotage. The yard crew sent their share.  §6+100 credits"
                    : "I’ll keep working on the gaps. You keep moving."));
        }
    }
    private static void ring(ServerPlayer p,Vec3 center,double radius,SimpleParticleType kind) {
        for (int k=0;k<12;k++) {
            double a=k*Math.PI/6;
            dots(p,kind,center.add(radius*Math.cos(a),0,radius*Math.sin(a)),1);
        }
    }
    private static void dots(ServerPlayer p,SimpleParticleType kind,Vec3 v,int n) {
        p.serverLevel().sendParticles(p,kind,true,v.x,v.y,v.z,n,.04,.05,.04,.018);
    }
    private static void sound(ServerPlayer p,SoundEvent sound,float pitch) {
        p.playNotifySound(sound,SoundSource.PLAYERS,.7f,pitch);
    }
    private FirstWatch() {}
}
