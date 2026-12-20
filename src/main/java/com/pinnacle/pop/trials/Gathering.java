package com.pinnacle.pop.trials;

import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import com.pinnacle.pop.story.Campaign;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import static com.pinnacle.pop.trials.JediTrials.*;

/** The crystal crossing is personal. The three lights are on the existing sun tiles in the ice. */
public final class Gathering {
    private static final BlockPos[] LIGHTS = {new BlockPos(-5,97,-8),new BlockPos(0,98,-16),new BlockPos(5,99,-24)};
    public static final BlockPos MIRROR=Ilum.DAIS.north(3), DAREN=MIRROR.west(3), SHARD=MIRROR.east(3);
    private static final String[] MEMORY = {
            "Sera  •  I hear someone counting. Are those your father's tools?",
            "Daren  •  Seven. He keeps saying seven. Wait for me!",
            "Jori  •  Let the engine fall. I can get out. I promise."
    };
    public enum Step {
        NONE("", "", ""),
        FIRST("The Gathering","West light  •  X −5  Z −8","Walk across the first sun tile. Tap Jump again in midair to leap. If you fall, the two lit ramps lead south."),
        SECOND("The Gathering","Middle light  •  X 0  Z −16","Follow the ledge back to the middle. Each light carries a sound from the yard where the engine fell."),
        THIRD("The Gathering","East light  •  X 5  Z −24","Cross to the eastern light. Daren is close behind you. The voice coming from the ice belongs to someone else."),
        MIRROR("The falling engine","Dais • Empty hand, face shade, Sneak","Stand still on the north dais. Face the red reflection with an empty main hand. Hold Sneak through three heartbeats. The engine can’t hurt you here."),
        BOND("The living crystal","Aim at a tip and hold Sneak","From the dais, look up at a crystal tip. Cyan to the left, violet ahead, amber to the right. Hold Sneak to bind your colour."),
        FRACTURE("One reach","Hold Sneak on Daren or the shard","The ice gives way. Aim at Daren on the left to pull him free and earn his help later, or at the gold shard on the right for a skill point now. Hold Sneak to commit.");

        public final String title, task, details;
        Step(String title,String task,String details) { this.title=title; this.task=task; this.details=details; }
        public BlockPos goal() {
            return switch (this) {
                case FIRST, SECOND, THIRD -> LIGHTS[ordinal()-1];
                default -> Ilum.DAIS;
            };
        }
    }

    public static Step step(ServerPlayer p) {
        if (Campaign.stage(p)!=Campaign.Stage.INITIATE || stage(p)!=Stage.KYBER) return Step.NONE;
        if (data(p).getInt("crystal")!=0) return Step.FRACTURE;
        return switch (data(p).getInt("crossing")) {
            case 0 -> Step.FIRST;
            case 1 -> Step.SECOND;
            case 2 -> Step.THIRD;
            case 3 -> Step.MIRROR;
            default -> Step.BOND;
        };
    }

    public static boolean helped(ServerPlayer p) { return data(p).getBoolean("daren"); }
    public static boolean keptShard(ServerPlayer p) { return data(p).getBoolean("shard"); }

    private int hold, side;
    private boolean release;
    private Vec3 still;
    private static final DustParticleOptions ICE=new DustParticleOptions(new Vector3f(.18f,.9f,1),.86f);
    private static final DustParticleOptions GOLD=new DustParticleOptions(new Vector3f(1,.64f,.04f),1.05f);
    private static final DustParticleOptions RED=new DustParticleOptions(new Vector3f(1,.065f,.09f),.85f);

    private static void glow(ServerPlayer p, Vec3 v, DustParticleOptions tint, double radius) {
        double a=p.tickCount*.15;
        for (int i=0;i<3;i++,a+=Math.PI*2/3)
            p.serverLevel().sendParticles(p,tint,true,v.x+Math.cos(a)*radius,v.y+.16*Math.sin(a*2),
                    v.z+Math.sin(a)*radius,1,.025,.025,.025,0);
    }

    private static void say(ServerPlayer p,String line) {
        p.sendSystemMessage(Component.literal("§b✦  §f"+line));
    }
    void releaseFirst() { release=true; hold=side=0; }

    /** True when the normal crystal pull must wait. */
    boolean tick(ServerPlayer p, Step step) {
        if (step==Step.NONE) return false;
        if (!p.isShiftKeyDown()) release=false;
        if (step==Step.BOND) return release;
        var goal=step.goal();
        if (!goal.closerToCenterThan(p.position(),36)) { hold=0; return true; }
        if (step==Step.FIRST || step==Step.SECOND || step==Step.THIRD) {
            if (p.tickCount%3==0) glow(p,Vec3.atCenterOf(goal),GOLD,.55);
            if (!p.onGround() || !goal.closerToCenterThan(p.position(),1.96)) return true;
            int n=step.ordinal();
            data(p).putInt("crossing",n);
            say(p,MEMORY[n-1]);
            p.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.PLAYERS,.9f,.6f+n*.26f);
            p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,p.getX(),p.getY()+.4,p.getZ(),24,.5,.5,.5,.045);
            return true;
        }
        boolean mirror=step==Step.MIRROR;
        Vec3 left=Vec3.atBottomCenterOf(mirror?MIRROR:DAREN).add(0,1.15,0);
        Vec3 right=Vec3.atBottomCenterOf(SHARD).add(0,1.15,0);
        if (p.tickCount%4==0) {
            glow(p,left.add(0,mirror ? -.55 : -.96,0),mirror ? RED : ICE,.63);
            if (!mirror) glow(p,right,GOLD,.42);
        }
        if (!p.onGround() || !goal.closerToCenterThan(p.position(),3.2) || release) { hold=0; return true; }
        int aim=looking(p,left)?1:!mirror && looking(p,right)?2:0;
        if (aim!=side || !p.isShiftKeyDown() || (mirror && (still==null || still.distanceToSqr(p.position())>.045))) hold=0;
        side=aim;
        if (aim==0 || !p.isShiftKeyDown() || mirror && !p.getMainHandItem().isEmpty()) {
            hold=0;
            if (p.tickCount%8==0) tip(p,mirror ? "Empty main hand  •  Face the shade and hold Sneak" :
                    "§bLeft  •  Save Daren     §6Right  •  Shard (+1 SP)");
            return true;
        }
        if (hold==0) still=p.position();
        int duration=mirror ? 60 : 40;
        if (hold++%20==0) p.playNotifySound(mirror ? SoundEvents.WARDEN_HEARTBEAT : SoundEvents.AMETHYST_BLOCK_RESONATE,
                SoundSource.PLAYERS,.9f,.74f+hold*.012f);
        int n=hold*10/duration;
        tip(p,(mirror ? "Breathe" : aim==1 ? "Lift Daren" : "Claim shard")+"   "+"◆".repeat(n)+"◇".repeat(10-n));
        Vec3 point=(aim==1 ? left : right).lerp(p.getEyePosition(),hold/(double)duration);
        p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,point.x,point.y,point.z,3,.12,.12,.12,.01);
        if (hold<duration) return true;
        releaseFirst();
        if (mirror) {
            data(p).putInt("crossing",4);
            p.playNotifySound(SoundEvents.GLASS_BREAK,SoundSource.PLAYERS,.6f,.7f);
            say(p,"Irin  •  The engine is gone. Open your hand. Choose the voice you heard beneath it.");
        } else {
            if (aim==1) {
                data(p).putBoolean("daren",true);
                say(p,"Daren  •  You let the shard go for me? Here. Take my hand. We cross together.");
            } else {
                data(p).putBoolean("shard",true);
                PowerData.setSkillPoints(p,PowerData.skillPoints(p)+1);
                PowerManager.sync(p);
                say(p,"Sera  •  I’ve got Daren. He saw what you reached for.   §6+1 skill point");
            }
            advance(p,Stage.FORGE);
            open(p);
        }
        return true;
    }

    private static boolean looking(ServerPlayer p,Vec3 point) {
        return point.subtract(p.getEyePosition()).normalize().dot(p.getLookAngle())>.956;
    }
}
