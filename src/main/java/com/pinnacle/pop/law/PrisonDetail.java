package com.pinnacle.pop.law;

import com.pinnacle.pop.city.Coruscant;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import static com.pinnacle.pop.law.Prison.say;
import static net.minecraft.ChatFormatting.*;

/** The duty roster, workshop puzzle and laundry tunnel. No inventory objects or shared redstone state. */
final class PrisonDetail {
    private PrisonDetail() {}

    private static final String[] COLORS={"Orange","Cyan","Pink"};
    private static final BlockPos[] PADS={Prison.at(16,10,-3),Prison.at(16,10,0),Prison.at(16,10,3)};
    private static final int RUN=25*20;

    static String next(ServerPlayer p,CompoundTag s) {
        if (s.getInt("run")>0) return covered(p,s) ? "Scanners down • Run through the vent west of laundry. Use the grate at the end." :
                "Vent west of laundry • Crouch on red, run on green. Use the grate at the end.";
        if (s.getBoolean("kit")) return "Carry the medkit to the south laundry console.";
        if (PrisonAlert.phase(p.serverLevel())==PrisonAlert.Phase.RIOT && Breakout.ready(s,true))
            return "Guards distracted • Use the south laundry console and run!";
        if (s.contains("order")) return "East workshop • Step on the pads in order. "+sequence(s);
        if (Breakout.Ally.NIX.joined(s) && !s.getBoolean("override") && !s.getBoolean("incited")
                && PrisonAlert.waitSeconds(p.serverLevel())==0)
            return "Take the wrench to south laundry and signal a riot, or solve the east workshop circuit for a quiet exit.";
        if (s.getBoolean("favor")) return "Report to Officer Tarn by the central tower, west side.";
        if (s.getBoolean("tool")) return s.getBoolean("override") ?
                "Wrench + override • Use the south laundry console to open the vent." :
                "Wrench secured • Use the east workshop console to override the lock.";
        if (s.getBoolean("ration")) return "Spare ration • Speak to Nix in the northeast cell.";
        return "Looking for a way out? Pick up a spare ration at the north mess.";
    }

    static void use(ServerPlayer p,CompoundTag r,Prison.Station station) {
        var s=r.getCompound("prison");
        boolean riot=PrisonAlert.phase(p.serverLevel())==PrisonAlert.Phase.RIOT;
        switch (station) {
            case MESS -> {
                if (p.isShiftKeyDown()) PrisonAlert.signal(p,true);
                else if (s.getBoolean("tool")) say(p,next(p,s),GOLD);
                else {
                    s.putBoolean("ration",true);
                    say(p,"Spare ration • Speak to Nix in the northeast cell.",GOLD);
                }
            }
            case INFIRMARY -> {
                if (s.getBoolean("credited")) say(p,"Medical run complete. No more kits this shift.",GRAY);
                else {
                    if (!s.getBoolean("favor")) s.putBoolean("kit",true);
                    say(p,next(p,s),AQUA);
                }
            }
            case WORKSHOP -> workshop(p,s);
            case LAUNDRY -> {
                if (s.getBoolean("kit")) {
                    s.remove("kit");
                    s.putBoolean("favor",true);
                    say(p,"Medkit delivered. Report to Officer Tarn west of the tower for 20s off.",GREEN);
                } else if (Breakout.ready(s,riot)) {
                    s.putInt("run",RUN);
                    s.putLong("ventStart",p.serverLevel().getGameTime());
                    Breakout.depart(p,s);
                    say(p,"Face the screen and go right behind the dryers. "+(riot ? "Beat the lockdown!" :
                            covered(p,s) ? "Scanners down for 25s. Run!" : "Fans off for 25s. Sneak during red scans!"),GOLD);
                    p.playNotifySound(SoundEvents.IRON_TRAPDOOR_OPEN,SoundSource.BLOCKS,.6f,.62f);
                } else if (Breakout.Ally.NIX.joined(s)) say(p,next(p,s),GOLD);
                else say(p,"Laundry • Bring a medkit from the west, or a wrench and a workshop override.",AQUA);
            }
            case GRATE -> {
                if (s.getInt("run")>0 && Breakout.ready(s,riot)
                        && !PrisonAlert.get(p.serverLevel()).sealed(p.serverLevel().getGameTime(),s)
                        && p.getBlockY()==Coruscant.PRISON.getY()+11 && p.getBlockZ()>=Coruscant.PRISON.getZ()+30) {
                    if (!caught(p,s)) Prison.escape(p,r);
                } else say(p,"Fan lock engaged. Start at the laundry console.",RED);
            }
            default -> {}
        }
    }

    private static void workshop(ServerPlayer p,CompoundTag s) {
        if (s.getBoolean("override")) {
            if (!s.getBoolean("repair") && p.isShiftKeyDown()) {
                s.putBoolean("repair",true);
                s.remove("override");
                Prison.reduce(p,30);
                say(p,"Repair logged • 30s off. Rewire the board again if you need an override.",GREEN);
            } else say(p,s.getBoolean("repair") ? "Override ready. Nix has the wrench." :
                    "Sneak + use this panel to turn in the repair for 30s off, or keep the override.",GOLD);
            return;
        }
        if (!s.contains("order")) {
            int a=p.getRandom().nextInt(3);
            int b=(a+1+p.getRandom().nextInt(2))%3;
            s.putIntArray("order",new int[]{a,b,3-a-b});
        }
        say(p,"Reroute power • Step on the three floor pads in order. "+sequence(s),AQUA);
    }

    private static String sequence(CompoundTag s) {
        int[] order=s.getIntArray("order");
        return COLORS[order[0]]+" → "+COLORS[order[1]]+" → "+COLORS[order[2]];
    }

    private static void pads(ServerPlayer p,CompoundTag s) {
        var feet=p.blockPosition().below();
        int pad=-1;
        for (int i=0;i<PADS.length;i++) if (PADS[i].equals(feet)) pad=i;
        if (pad<0 || !p.onGround()) {
            s.remove("pressed");
            return;
        }
        if (s.getInt("pressed")==pad+1) return;
        s.putInt("pressed",pad+1);
        int step=s.getInt("step");
        if (s.getIntArray("order")[step]!=pad) {
            s.remove("step");
            p.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(),SoundSource.BLOCKS,.7f,.5f);
            say(p,"Circuit tripped. Try again • "+sequence(s),RED);
            return;
        }
        p.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.BLOCKS,.8f,1+.25f*step);
        p.serverLevel().sendParticles(p,ParticleTypes.ELECTRIC_SPARK,false,
                feet.getX()+.5,feet.getY()+1.2,feet.getZ()+.5,8,.25,.12,.25,.07);
        if (step<2) {
            s.putInt("step",step+1);
            return;
        }
        s.remove("step");
        s.remove("order");
        s.remove("pressed");
        s.putBoolean("override",true);
        say(p,"Circuit live • Keep the override for the laundry vent.",GREEN);
        if (!s.getBoolean("repair")) say(p,"Or sneak + use the workshop console for 30s off.",AQUA);
    }

    /** A visitor can cover one vent run per inmate per sentence. */
    static void divert(ServerPlayer visitor) {
        if (!visitor.isShiftKeyDown() || Police.wanted(visitor)) {
            say(visitor,"Visitors • Sneak + use to cover nearby inmates for one vent run.",GOLD);
            return;
        }
        int helped=0;
        for (var p:visitor.serverLevel().players()) {
            if (!Police.detained(p) || !Prison.inside(p.blockPosition()) || visitor.distanceToSqr(p)>16*16) continue;
            var s=Police.record(p).getCompound("prison");
            if (!Breakout.ready(s,false) || Breakout.Ally.PELL.joined(s) || s.getBoolean("helped")) continue;
            s.putBoolean("helped",true);
            s.putInt("cover",RUN);
            say(p,"A visitor jammed the scanners for 25s. Use the laundry console and run!",GREEN);
            helped++;
        }
        say(visitor,helped==0 ? "No nearby inmate with a wrench and override needs cover." :
                "Scanner feed looped for 25s. Get out of sight!",AQUA);
    }

    private static boolean covered(ServerPlayer p,CompoundTag s) {
        return s.getInt("cover")>0 || Breakout.Ally.PELL.joined(s) || PrisonAlert.phase(p.serverLevel())==PrisonAlert.Phase.RIOT;
    }

    private static boolean caught(ServerPlayer p,CompoundTag s) {
        if (covered(p,s) || p.isShiftKeyDown() || s.getInt("run")%120>=40) return false;
        s.remove("run");
        Prison.toCell(p);
        p.playNotifySound(SoundEvents.ANVIL_LAND,SoundSource.BLOCKS,.4f,.6f);
        say(p,"Spotted! Return to laundry to retry. Hold sneak on red.",RED);
        return true;
    }

    private static void hint(ServerPlayer p,String text,ChatFormatting color) {
        p.displayClientMessage(Component.literal(text).withStyle(color),true);
    }

    static void tick(ServerPlayer p,CompoundTag s) {
        if (s.contains("order")) pads(p,s);
        if (s.getInt("cover")>0) s.putInt("cover",s.getInt("cover")-1);
        int run=s.getInt("run");
        if (run>0) {
            run--;
            s.putInt("run",run);
            boolean tunnel=p.getBlockZ()>=Coruscant.PRISON.getZ()+22;
            if (run==0) {
                if (tunnel) Prison.toCell(p);
                say(p,"Fans restarted. Use the laundry console to try again.",GOLD);
                return;
            }
            if (tunnel && caught(p,s)) return;
            if (run%5==0) {
                Breakout.guide(p,s);
                int cycle=run%120;
                boolean muted=covered(p,s);
                boolean scan=!muted && cycle<40, warn=!muted && cycle>=40 && cycle<70;
                if (!muted && cycle==65) p.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(),SoundSource.BLOCKS,.65f,.8f);
                if (PrisonAlert.phase(p.serverLevel())==PrisonAlert.Phase.RIOT)
                    hint(p,"Scanners down • Use the grate before lockdown!",GOLD);
                else hint(p,"Vent "+((run+19)/20)+"s  •  "+(muted ? "Scanner jammed • Run" : scan ? "RED • Hold sneak" :
                        warn ? "Scan coming • Start sneaking" : "Green • Run"),scan ? RED : warn ? GOLD : GREEN);
            }
            return;
        }
        if (p.tickCount%10!=0) return;
        if (s.contains("order") && p.distanceToSqr(PADS[1].getCenter())<64) {
            hint(p,"Circuit "+s.getInt("step")+"/3  •  "+sequence(s),AQUA);
            return;
        }
        if (p.getBlockZ()>=Coruscant.PRISON.getZ()+22) {
            hint(p,"Fan lock • Return to the south laundry console",RED);
            return;
        }
        if (PrisonAlert.phase(p.serverLevel())!=PrisonAlert.Phase.RIOT) rollCall(p,s);
    }

    /** Calls run on the same clock for the whole block. Catch one on the elevated guard bridge. */
    private static void rollCall(ServerPlayer p,CompoundTag s) {
        long phase=Police.clock(p)%600;
        if (phase>=200 || s.getBoolean("reported")) return;
        if (phase<10) p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(),SoundSource.BLOCKS,.6f,1.15f);
        var pos=p.blockPosition().subtract(Coruscant.PRISON);
        if (pos.getY()==17 && Math.abs(pos.getX())<=2 && Math.abs(pos.getZ())<=12 && p.onGround()) {
            s.putBoolean("reported",true);
            Prison.reduce(p,15);
            say(p,"Present at roll call • 15s off.",GREEN);
        } else hint(p,"Roll call "+((219-phase)/20)+"s • Take the stairs to the upper bridge for 15s off",GOLD);
    }
}
