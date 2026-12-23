package com.pinnacle.pop.trials;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** A three-note response at the council font, keyed to the student's crystal and choice on the ledge. */
final class CouncilEcho {
    private static final String[] NAME={"West","North","East"};
    private static final DustParticleOptions[] COLOR={
            new DustParticleOptions(new Vector3f(.15f,.85f,1),1.4f),
            new DustParticleOptions(new Vector3f(.76f,.32f,1),1.4f),
            new DustParticleOptions(new Vector3f(1,.65f,.1f),1.4f)};
    private int first, direction, clock, index, mistakes;
    private boolean held;

    void begin(ServerPlayer p) {
        first=switch (JediTrials.data(p).getInt("crystal")) { case 3 -> 1; case 6 -> 2; default -> 0; };
        direction=Gathering.keptShard(p) ? -1 : 1;
        clock=index=mistakes=0;
        held=p.isShiftKeyDown();
        p.sendSystemMessage(Component.literal("§6Irin  /  §fListen first. Then face each light in order and tap Sneak."
                +(Gathering.helped(p) ? " Daren will sing the first note with you." : "")));
    }

    static Vec3 light(int i) {
        return Vec3.atBottomCenterOf(Sanctuary.SEAL).add((i-1)*5,2.65,i==1 ? -5 : -2);
    }

    private int note(int n) { return Math.floorMod(first+n*direction,3); }

    boolean tick(ServerPlayer p) {
        boolean tap=p.isShiftKeyDown() && !held;
        held=p.isShiftKeyDown();
        int t=clock++, active=t<72 ? note(t/24) : -1;
        if (active>=0 && t%24==0) chime(p,active);
        int aim=-1;
        for (int i=0;i<3;i++) {
            Vec3 v=light(i);
            boolean looking=v.subtract(p.getEyePosition()).normalize().dot(p.getLookAngle())>.965;
            if (looking) aim=i;
            if (t%4!=0) continue;
            boolean lit=active==i || active<0 && mistakes>=2 && i==note(index);
            p.serverLevel().sendParticles(p,COLOR[i],true,v.x,v.y,v.z,lit ? 22 : 4,.18,.2,.18,0);
            if (lit || active<0 && looking) p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,
                    v.x,v.y,v.z,lit ? 10 : 2,.18,.28,.18,.025);
        }
        if (t%6==0) JediTrials.tip(p,active>=0 ? "§bListen   "+(1+t/24)+"/3   §f"+NAME[active]
                : "§6"+"◆".repeat(index)+"§7"+"◇".repeat(3-index)+"   §fFace a light • tap Sneak"
                +(aim>=0 ? "   §b"+NAME[aim] : ""));
        if (!tap || active>=0 || aim<0) return false;
        if (aim!=note(index)) {
            mistakes++;
            clock=index=0;
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_HIT,SoundSource.PLAYERS,.6f,.6f);
            return false;
        }
        chime(p,aim);
        Vec3 from=light(aim);
        for (int k=0;k<12;k++) {
            Vec3 at=from.lerp(p.getEyePosition(),k/12d);
            p.serverLevel().sendParticles(p,COLOR[aim],true,at.x,at.y,at.z,3,.06,.06,.06,0);
        }
        return ++index==3;
    }

    private static void chime(ServerPlayer p,int i) {
        p.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.PLAYERS,1,.75f+i*.375f);
    }
}
