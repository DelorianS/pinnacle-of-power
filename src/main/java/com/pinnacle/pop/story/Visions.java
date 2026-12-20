package com.pinnacle.pop.story;

import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.trials.JediTrials;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.items.ItemHandlerHelper;
import org.joml.Vector3f;

import static com.pinnacle.pop.exile.ExileWorlds.*;
import static com.pinnacle.pop.story.Campaign.*;
import static com.pinnacle.pop.story.Campaign.Stage.*;

/** Personal projections are never saved, targeted by mobs, or visible in another player's story. */
final class Visions {
    private static final DustParticleOptions GOLD=new DustParticleOptions(new Vector3f(1f,.7f,.08f),1.65f);
    private static final int TRACK_TICKS=8;
    private enum Rite {
        ROOT("threads",0x53FFAF,"Breath","Bone","Blood"),
        ASH("echoes",0xFF433B,"Fear","Grief","Desire"),
        BEACON("signals",0x61CCFF,"West link","East link","Uplink"),
        VIGIL("vigil",0xFFDE80,"The last vow");

        final String key;
        final String[] names;
        final DustParticleOptions dust;
        Rite(String key,int color,String... names) {
            this.key=key; this.names=names;
            Vec3 rgb=Vec3.fromRGB24(color);
            dust=new DustParticleOptions(new Vector3f((float)rgb.x,(float)rgb.y,(float)rgb.z),1.32f);
        }
        BlockPos point(int i) {
            return switch(this) {
                case VIGIL -> JediTrials.council();
                case BEACON -> new BlockPos(i==0?-12:i==1?12:0,96,i==2?-12:6);
                case ROOT, ASH -> shrine(this==ROOT?DATHOMIR:MORABAND).south(i==0?28:i==1?14:0);
            };
        }
        int index(ServerPlayer p) { return Mth.clamp(data(p).getInt(key),0,names.length-1); }
    }
    private static Rite rite(ServerPlayer p,Stage step) {
        if ((step==WITCH || step==LEGACY) && p.level().dimension()==DATHOMIR && !sorcery(p)) return Rite.ROOT;
        if (step==KNIGHT && p.level().dimension()==MORABAND) return Rite.ASH;
        if (step==LIGHT) {
            if (at(p,TrialGenerator.ILUM) && defended(p)) return Rite.VIGIL;
            if (at(p,TrialGenerator.KAMINO) && p.level().getDifficulty()==Difficulty.PEACEFUL && !defended(p)) return Rite.BEACON;
        }
        return null;
    }
    static boolean hearSpirits(ServerPlayer p) {
        return stage(p)==KNIGHT && p.level().dimension()==MORABAND && data(p).getInt("echoes")>=3
                && shrine(MORABAND).closerToCenterThan(p.position(),4) && !p.isPassenger();
    }
    static String directions(ServerPlayer p) {
        Rite rite=rite(p,stage(p));
        if (rite==null) return "Open /story for passage.";
        int i=rite.index(p);
        var pos=rite.point(i);
        return (i+1)+" / "+rite.names.length+"   "+rite.names[i]+"  •  Hold Sneak at X "+pos.getX()+" Z "+pos.getZ();
    }
    // A slow weave across the path, visible before kneeling. Track it for a short, continuous interval.
    static Vec3 wisp(BlockPos at,int tick,int thread) {
        double angle=tick*(.036+thread*.009)+thread*2;
        return Vec3.atBottomCenterOf(at).add(Math.cos(angle)*1.45,1.65+.45*Math.sin(angle*2),-3.6);
    }

    private static boolean trackWisp(ServerPlayer p,Session s,BlockPos at,int i) {
        Vec3 point=wisp(at,p.tickCount,i);
        boolean aimed=point.subtract(p.getEyePosition()).normalize().dot(p.getLookAngle())>.985;
        if (p.tickCount%2==0) {
            p.serverLevel().sendParticles(p,GOLD,true,point.x,point.y,point.z,5,.085,.085,.085,0);
            p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,point.x,point.y,point.z,aimed?5:1,.055,.055,.055,.015);
        }
        s.focus=s.hold>0 && aimed ? s.focus+1 : 0;
        return s.focus>=TRACK_TICKS;
    }

    static void tick(ServerPlayer p,Stage step,Session s) {
        if (step==CALL && at(p,TatooineTowns.WORLD)) {
            if (p.tickCount%10==0 && !data(p).getBoolean("arrival")) {
                var gate=BlockPos.of(data(p).getLong("gate"));
                if (gate.closerToCenterThan(p.position(),13)) {
                    if (s==null || s.actors==null) {
                        s=visuals(p);
                        s.actors=new int[]{
                                actor(p,Species.SELN_SURVEYOR,gate.offset(-2,0,-4),"§6Mara", -32,false),
                                actor(p,Species.ORRI_BROKER,gate.offset(0,0,-4),"§6Jori",-8,false),
                                actor(p,Species.VELI_GUIDE,gate.offset(2,0,-4),"§bMaster Irin",32,false)};
                        p.playNotifySound(Species.VELI_GUIDE.speech(0),SoundSource.VOICE,.55f,.96f);
                    }
                } else if (s!=null) dismiss(p,s);
            }
            return;
        }
        if (needsEscort(step)) {
            if (p.tickCount%10!=0) return;
            boolean arrival=p.level().dimension()==MORABAND && s!=null && p.tickCount<s.escortUntil
                    && landing(MORABAND).closerToCenterThan(p.position(),12);
            if (arrival || atEscort(p)) {
                if (s==null) s=visuals(p);
                if (s.actors==null) {
                    var spot=arrival ? landing(MORABAND).offset(2,0,-2) : escortPosition(p);
                    s.actors=new int[]{actor(p,Species.VELI_GUIDE,spot,"§6Varo  §8/  §cCorrupt Jedi",arrival?45:0,false)};
                    p.playNotifySound(Species.VELI_GUIDE.speech(0),SoundSource.VOICE,.6f,.76f);
                }
            } else if (s!=null) dismiss(p,s);
            return;
        }
        var rite=rite(p,step);
        if (rite==null || p.isPassenger() || p.isSleeping()) {
            if (s!=null) { s.hold=s.focus=0; dismiss(p,s); }
            return;
        }
        if (s==null) s=visuals(p);
        int i=rite.index(p);
        BlockPos pos=rite.point(i);
        boolean spirits=rite==Rite.ASH && i==2;
        if (spirits && pos.closerToCenterThan(p.position(),12)) {
            if (s.actors==null) {
                s.actors=new int[]{
                        actor(p,Species.VEYR_NAVIGATOR,pos.offset(-2,0,-2),"§cVeyr", -25,true),
                        actor(p,Species.ITHORIAN_BOTANIST,pos.offset(2,0,-2),"§4Ossar",25,true)};
                p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT,SoundSource.AMBIENT,.9f,.75f);
            }
            if (p.tickCount%4==0) for (int side:new int[]{-2,2})
                p.serverLevel().sendParticles(p,ParticleTypes.SOUL,false,pos.getX()+.5+side,pos.getY()+.6,pos.getZ()-1.5,3,.32,.5,.32,.02);
        } else dismiss(p,s);
        if (hearSpirits(p)) {
            if (p.tickCount%40==0) p.displayClientMessage(Component.literal("§cThe buried are listening  •  /story"),true);
            return;
        }
        if (!pos.closerToCenterThan(p.position(),72)) { s.hold=s.focus=0; return; }
        boolean close=pos.closerToCenterThan(p.position(),rite==Rite.VIGIL?4:2.7);
        boolean kneeling=close && p.onGround() && p.isShiftKeyDown();
        // A timed release must happen on the shrine. Walking off it never counts.
        int beat=14+i*3;
        boolean release=rite==Rite.ASH && close && p.onGround() && !p.isShiftKeyDown()
                && s.hold>=beat && s.hold<beat+12;
        if (kneeling) s.hold++;
        else s.hold=s.focus=0;
        int duration=rite==Rite.VIGIL?80:40;
        boolean bonus=release || rite==Rite.ROOT && pos.closerToCenterThan(p.position(),8) && trackWisp(p,s,pos,i);
        if (bonus) s.hold=duration;
        boolean pulse=rite==Rite.ASH && s.hold>=beat && s.hold<beat+12;
        if (pulse && s.hold==beat) {
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,1,1.7f);
            p.serverLevel().sendParticles(p,GOLD,true,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,32,.65,.4,.65,.02);
        }
        double f=s.hold/(double)duration;
        if (p.tickCount%3==0) {
            var origin=Vec3.atBottomCenterOf(pos).add(0,rite==Rite.VIGIL?1.3:.55,0);
            var center=origin.lerp(p.position().add(0,1.4,0),f);
            double a=p.tickCount*.16;
            for (int side:new int[]{-1,1}) {
                double r=side*(1.25-f);
                p.serverLevel().sendParticles(p,rite.dust,false,center.x+r*Math.cos(a),
                        center.y+.28*Math.sin(a*2+side),center.z+r*Math.sin(a),3,.05,.07,.05,.01);
            }
            p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,false,center.x,center.y,center.z,2,.09,.38,.09,.012);
        }
        if (p.tickCount%10==0 || s.hold>0 && s.hold%4==0 || pulse && s.hold==beat) {
            int n=(int)(10*f);
            String task=s.hold>0 ? rite.names[i]+"   "+"◆".repeat(n)+"◇".repeat(10-n) : directions(p);
            if (close && rite==Rite.ROOT)
                task=s.hold==0 ? "Hold Sneak  •  Aim at the gold wisp for a bonus"
                        : task+"  §6Focus "+s.focus+"/"+TRACK_TICKS;
            if (close && rite==Rite.ASH && s.hold<beat) task="Hold Sneak  •  Release on gold for a bonus";
            if (pulse) task="§6◆  Release Sneak now  ◆";
            p.displayClientMessage(Component.literal((rite==Rite.ASH ? "§c" : rite==Rite.ROOT ? "§a" : "§b")+task),true);
        }
        if (s.hold==0 || s.hold%10!=0) return;
        p.playNotifySound(rite==Rite.ASH ? SoundEvents.WARDEN_HEARTBEAT : SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.AMBIENT,.8f,(float)(.68+f*.9));
        if (s.hold<duration) return;
        s.hold=s.focus=0;
        data(p).putInt(rite.key,i+1);
        if (bonus) {
            String key=rite.key+"Bonus";
            data(p).putInt(key,data(p).getInt(key)+1);
            p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(),SoundSource.PLAYERS,.9f,1.35f+i*.2f);
            hint(p,(release ? "You let the memory go." : "The wisp settles on your palm.")+"   §6+15 bonus XP");
        }
        GalacticLevel.award(p,(bonus ? 15 : 0)+switch (rite) {
            case ROOT, ASH -> i==2 ? 50 : 20;
            case BEACON -> 40;
            case VIGIL -> 120;
        });
        p.serverLevel().sendParticles(p,rite.dust,false,p.getX(),p.getY()+1,p.getZ(),50,.66,.75,.66,.08);
        if (i+1<rite.names.length) {
            hint(p,switch (rite) {
                case ASH -> i==0 ? "Veyr whispers, ‘You saw his hand beneath the wreck.’" : "Ossar whispers, ‘You still dream of letting go.’";
                case ROOT -> i==0 ? "Breathe in. Even the roots breathe with you." : "The ribs of the old tree bend towards your palm.";
                default -> "Beacon online. "+(2-i)+" to go.";
            });
            return;
        }
        switch (rite) {
            case ROOT -> {
                data(p).putBoolean("sorcery",true);
                promote(p,step,4);
                ItemHandlerHelper.giveItemToPlayer(p,new ItemStack(Arsenal.ASH.get()));
            }
            case BEACON -> { data(p).putBoolean("rescue",true); hint(p,"The last transport is away. Return to Ilum."); }
            case VIGIL -> {
                promote(p,MASTER,4);
                ItemHandlerHelper.giveItemToPlayer(p,LegacyBlade.create(false));
                ItemHandlerHelper.giveItemToPlayer(p,new ItemStack(Arsenal.CLOAK.get()));
            }
            case ASH -> { }
        }
        open(p,0);
    }
    private static int actor(ServerPlayer p,Species species,BlockPos pos,String title,float yaw,boolean spirit) {
        var actor=species.type().create(p.level());
        if (actor==null) throw new IllegalStateException("Missing story projection "+species);
        actor.moveTo(pos.getX()+.5,pos.getY()+(spirit?.47:0),pos.getZ()+.5,yaw,0);
        actor.setYHeadRot(yaw);
        actor.setYBodyRot(yaw);
        actor.setCustomName(Component.literal(title));
        actor.setCustomNameVisible(true);
        actor.setNoGravity(true);
        actor.setNoAi(true);
        actor.setGlowingTag(spirit);
        p.connection.send(new ClientboundAddEntityPacket(actor));
        var values=actor.getEntityData().getNonDefaultValues();
        if (values!=null) p.connection.send(new ClientboundSetEntityDataPacket(actor.getId(),values));
        return actor.getId();
    }
    static void dismiss(ServerPlayer p,Session s) {
        if (s.actors!=null && p.connection!=null) p.connection.send(new ClientboundRemoveEntitiesPacket(s.actors));
        s.actors=null;
    }
    private Visions() {}
}
