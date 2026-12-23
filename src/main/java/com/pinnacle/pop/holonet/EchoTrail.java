package com.pinnacle.pop.holonet;

import com.pinnacle.pop.city.NightLine;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.space.Credits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

import static com.pinnacle.pop.holonet.Dockwire.*;
import static com.pinnacle.pop.mmo.GalacticFaction.*;

/** A private receiver. Only complete recordings and the final transmission survive a trip. */
final class EchoTrail {
    enum Tape {
        ILUM(Port.ILUM,1,"jedi","The frozen bell","Halfway down the lantern pass east of the outpost. Face the rising sun, the setting sun, then the stars.",
                "A bell rings under the ice. A child counts sixteen names into the silence. “If the lights go out, will you still know which one is mine?”"),
        BESPIN(Port.BESPIN,2,"fleet","A dead drop","The upper lift in Cloud City’s central rotunda. Carry the carrier wave down to the lower deck.",
                "In the hiss of the lift, a dispatcher whispers. “Dockmaster, there’s a mistake. These sixteen tibanna cells are breathing.” A stamp falls. The lift keeps moving."),
        KESSEL(Port.KESSEL,4,"forge","The missing shift","Pick up the signal at the rim gate. Descend the mine ramp and listen at the rock face.",
                "Sixteen picks fall silent. One last tap spells a station. “Coil & Coupler. We made it out, but our families are still paying the debt. Tell them we’re alive.”");

        final Port port;
        final int bit;
        final String scene,title,hint,text;
        Tape(Port port,int bit,String scene,String title,String hint,String text) {
            this.port=port;this.bit=bit;this.scene=scene;this.title=title;this.hint=hint;this.text=text;
        }
        boolean found(ServerPlayer p) { return (data(p).getInt("fragments")&bit)!=0; }
        BlockPos mark(int step) {
            return switch (this) {
                case ILUM -> new BlockPos(80,96,48);
                case BESPIN -> new BlockPos(8,step==0?224:193,31);
                case KESSEL -> step==0?Kessel.GATE:Kessel.FACE;
            };
        }
    }
    private static final class Channel {
        int step,hold;
        boolean down;
        Vec3 start;
    }
    private static final Map<ServerPlayer,Channel> CHANNELS=new WeakHashMap<>();
    static void reset(ServerPlayer p) { CHANNELS.remove(p); }
    static boolean listening(ServerPlayer p) { return data(p).getBoolean("receiver"); }
    static void toggle(ServerPlayer p) {
        var d=data(p);
        d.putBoolean("receiver",!listening(p));
        reset(p);
        message(p,listening(p)?"Receiver on. Follow the chimes on Ilum, Bespin and Kessel.":"Receiver muted.");
    }
    static boolean relay(ServerPlayer p) {
        return available(p) && echoes(p)==3 && decision(p)==0 && NightLine.shop(p)==NightLine.Stop.RELAY;
    }
    static void tick(ServerPlayer p,Port port) {
        if (!listening(p) || decision(p)!=0) return;
        if (echoes(p)==3) {
            if (p.tickCount%60==0 && relay(p)) tip(p,"Coil & Coupler  •  Open Dockwire → The Quiet Manifest");
            return;
        }
        for (var tape:Tape.values()) if (port==tape.port && !tape.found(p)) {
            tune(p,tape,CHANNELS.computeIfAbsent(p,k->new Channel()));
            return;
        }
    }
    private static void tone(ServerPlayer p,float pitch) {
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.AMBIENT,.9f,pitch);
    }
    private static void tune(ServerPlayer p,Tape tape,Channel c) {
        var mark=tape.mark(c.step);
        boolean tap=p.isShiftKeyDown() && !c.down;
        c.down=p.isShiftKeyDown();
        var toward=Vec3.atCenterOf(mark).subtract(p.position());
        double distance=toward.length();
        if (distance>4) {
            c.hold=0;
            if (p.tickCount%60==0) {
                tip(p,tape.title+"  •  "+(int)distance+" m  •  "+mark.toShortString());
                if (distance<48) tone(p,1.5f-(float)distance/60);
            }
            if (distance<60 && p.tickCount%8==0) {
                var pos=p.position().add(0,1,0).add(toward.normalize().scale(2.5));
                p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,pos.x,pos.y,pos.z,3,.09,.09,.09,.01);
            }
            return;
        }
        if (p.tickCount%6==0) p.serverLevel().sendParticles(p,ParticleTypes.ENCHANT,true,
                mark.getX()+.5,mark.getY()+1,mark.getZ()+.5,16,1,.5,1,.18);
        if (!p.onGround()) return;
        switch (tape) {
            case ILUM -> {
                if (p.tickCount%10==0) tip(p,"Face "+switch (c.step) {
                    case 0 -> "east";case 1 -> "west";default -> "the sky";
                }+"  •  Tap Sneak  •  "+c.step+"/3");
                if (!tap) return;
                boolean match=c.step==2?p.getXRot()<-55:Math.abs(p.getXRot())<55
                        && p.getDirection()==(c.step==0?Direction.EAST:Direction.WEST);
                if (!match) { tone(p,.5f);return; }
                tone(p,.75f+.35f*c.step);
                if (++c.step<3) return;
            }
            case BESPIN -> {
                if (c.step==0) {
                    c.step=1;
                    tone(p,1.2f);
                    message(p,"Pressure seal locked. Ride the lift down and crouch at its foot.");
                    return;
                }
                if (p.tickCount%10==0) tip(p,"Crouch to open the pressure seal");
                if (!p.isShiftKeyDown()) return;
            }
            case KESSEL -> {
                if (c.step==0) {
                    c.step=1;
                    tone(p,1.2f);
                    message(p,"The picks are tapping in sequence. Follow the ramp to the rock face.");
                    return;
                }
                if (!p.isShiftKeyDown() || c.start==null || p.position().distanceToSqr(c.start)>.09) {
                    c.start=p.position();c.hold=0;
                }
                if (p.tickCount%10==0) tip(p,"Crouch and hold still for three hammer blows  •  "+c.hold/20+"/3");
                if (!p.isShiftKeyDown()) return;
                if (++c.hold%20==0) p.playNotifySound(SoundEvents.ANVIL_LAND,SoundSource.BLOCKS,.28f,.65f+c.hold/80f);
                if (c.hold<60) return;
            }
        }
        reset(p);
        data(p).putInt("fragments",data(p).getInt("fragments")|tape.bit);
        Quests.refresh(p);
        tone(p,1.95f);
        message(p,tape.title+"  •  "+echoes(p)+"/3 echoes recovered.");
        DockMenu.playback(p,tape);
    }
    static void transmit(ServerPlayer p,boolean crimson) {
        if (!relay(p)) return;
        data(p).putInt("outcome",crimson?2:1);
        data(p).putBoolean("receiver",false);
        Shipmates.verdict(p,crimson);
        GalacticProfile.addReputation(p,crimson?CRIMSON_SYNDICATE:GALACTIC_AUTHORITY,100,"The Quiet Manifest");
        Credits.add(p,crimson?550:300);
        Quests.refresh(p);
        String news=crimson?"Sixteen chain codes vanished at Coil & Coupler. Crimson issued fresh identities. The debt collectors still knock at the old addresses."
                :"A dockside broadcast linked sixteen missing workers to a forged freight manifest. The union has struck their families’ debts from the ledger.";
        HoloNet.file(p.serverLevel(),p.getScoreboardName(),crimson?"Witnesses disappear":"Inquiry at the docks",
                crimson?"Sixteen ghosts go free":"The missing shift comes home",news);
        message(p,news+"  +"+(crimson?550:300)+" cr");
        tone(p,crimson?.65f:1.75f);
    }
    private EchoTrail() {}
}
