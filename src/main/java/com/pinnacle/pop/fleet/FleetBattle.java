package com.pinnacle.pop.fleet;

import com.pinnacle.pop.space.IonDrive;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.pinnacle.pop.fleet.FleetFrame.*;

/** An orbital encounter ticks on the server even where no terrain chunks are loaded. */
public final class FleetBattle {
    private static final int[] MAX={5000,280,1750,95};
    private static final int LAUNCH=46;
    private final Craft[] fleet=new Craft[36];
    private final ArrayList<Flash> flashes=new ArrayList<>();
    private final int[] repairs=new int[9];
    private int tick, wave, phase, wait, helm, target=-1, heat, shield=2000, surge, doors, lastDamage, nextGun;
    private boolean wing;
    private float turn;
    private final Craft carrier;

    public FleetBattle(Vec3 position,float yaw) {
        carrier=fleet[0]=new Craft(0,FLAGSHIP,position,yaw);
    }
    private static final class Craft {
        final int id,kind;
        final IonDrive drive = new IonDrive();
        Vec3 pos;
        float yaw,pitch,bank,speed;
        int hp,launch;
        Craft(int id,int kind,Vec3 pos,float yaw) {
            this.id=id;this.kind=kind;this.pos=pos;this.yaw=yaw;hp=MAX[kind];
        }
        Contact view() {return new Contact(id,kind,pos,yaw,pitch,bank,speed,hp);}
        Vec3 forward(){return Vec3.directionFromRotation(pitch,yaw);}
        void fly(Vec3 to,float rate,float velocity) {
            var d=to.subtract(pos);
            float dy=Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(-d.x,d.z))-yaw);
            yaw=Mth.wrapDegrees(yaw+Mth.clamp(dy,-rate,rate));
            pitch=Mth.approach(pitch,(float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())),rate*.8f);
            bank=Mth.lerp(.12f,bank,Mth.clamp(-dy,-38,38));
            speed=Mth.lerp(.12f,speed,velocity);
            pos=pos.add(forward().scale(speed));
        }
        void offset(double x,double y,double z) {pos=view().local(x,y,z);}
        boolean enemy(){return kind>=CRUISER;}
    }

    public Vec3 position(){return carrier.pos;}
    public boolean jumpReady() {
        if(helm!=0 || wing || (phase!=READY && phase!=WON)) return false;
        for(int i=1;i<=8;i++) if(fleet[i]!=null) return false;
        return true;
    }
    public int seat(){return helm;}
    public boolean parked(int bay){return bay>=1 && bay<=8 && repairs[bay]==0 && fleet[bay]==null;}
    public int parkedMask(){
        int mask=0;
        for(int i=1;i<=8;i++) if(parked(i)) mask|=1<<(i-1);
        return mask;
    }
    public boolean pilot(int bay) {
        if(bay!=0 && (!parked(bay) || phase==LOST)) return false;
        helm=bay;
        if(bay!=0) launch(bay);
        turn=0;
        return true;
    }
    public void standDown() {
        if(helm!=0) fleet[helm]=null;
        helm=0;
        carrier.speed=0;
        carrier.drive.tick(false);
        turn=carrier.bank=carrier.pitch=0;
    }
    private void launch(int id) {
        var c=fleet[id]=new Craft(id,INTERCEPTOR,carrier.view().local((id%2==0?8:-8),7,-31),carrier.yaw);
        c.launch=LAUNCH;
        flash(LIFT,c.pos,c.pos);
    }
    private void wave() {
        phase=ACTIVE;
        wave++;
        var v=carrier.view();
        for(int i=0;i<wave+1;i++) {
            double side=(i%2==0?1:-1)*(340+(i/2)*420);
            var c=fleet[9+i]=new Craft(9+i,CRUISER,v.local(side,45+70*(i%2),890+(i/2)*285),carrier.yaw+180);
            c.yaw=Mth.wrapDegrees(c.yaw);
            for(int j=0;j<5;j++) {
                int id=13+i*5+j;
                fleet[id]=new Craft(id,DRONE,c.pos.add((j-2)*37,(j%3-1)*45,-30*j),c.yaw);
            }
        }
        target=9;
    }

    /** Only accept input for the occupied console. Discrete commands are coalesced once per tick. */
    public void step(int keys,int commands,int selected,float steer,float tilt) {
        tick++;
        if((commands&ENGAGE)!=0 && (phase==READY || phase==WON || phase==LOST)) {
            if(phase!=READY) {
                Arrays.fill(fleet,9,fleet.length,null);
                Arrays.fill(repairs,0);
                carrier.hp=5000;shield=2000;heat=surge=wave=0;
            }
            wave();
        }
        if(phase==LOST) return;
        if((commands&WING)!=0) wing=!wing;
        if((commands&SURGE)!=0 && surge==0) {
            surge=460;
            shield=Math.min(2000,shield+850);
            flash(BARRIER,carrier.pos,carrier.pos);
        }
        if(surge>0) surge--;
        if(heat>0) heat--;
        if(tick-lastDamage>65 && shield<2000) shield=Math.min(2000,shield+4);
        if(phase!=ACTIVE && tick%4==0) carrier.hp=Math.min(5000,carrier.hp+3);
        if(phase==REFORM && --wait<=0) wave();
        if(selected>=9 && selected<fleet.length && fleet[selected]!=null) target=selected;
        if((commands&CYCLE)!=0 || target<9 || fleet[target]==null) cycle();
        if(helm==0) drive(carrier,keys,steer,tilt);
        boolean open=wing;
        for(int i=1;i<=8;i++) {
            if(repairs[i]>0) repairs[i]--;
            if(wing && parked(i) && tick%76==(i-1)*9) launch(i);
            if(fleet[i]!=null && (fleet[i].launch>0 || !wing && i!=helm)) open=true;
        }
        doors=Mth.clamp(doors+(open?1:-1),0,16);
        for(int i=1;i<fleet.length;i++) {
            Craft c=fleet[i];
            if(c==null) continue;
            if(c.launch>0) {
                float t=(LAUNCH-c.launch--)/(LAUNCH-1f);
                c.pos=carrier.view().local((i%2==0?8:-8),7+55*rise(t),
                        -31+144*t*t);
                c.yaw=carrier.yaw;c.pitch=-28*Mth.sin(t*Mth.PI);c.speed=t*5;
            } else if(i==helm) drive(c,keys,steer,tilt);
            else if((!wing || c.launch<0) && i<9) recover(c);
            else autopilot(c);
        }
        separateHulls();
        // The bridge crew covers the carrier while the player is out on a sortie.
        if(helm!=0 && target>=9 && fleet[target]!=null && tick%24==0
                && carrier.pos.distanceToSqr(fleet[target].pos)<1800*1800)
            shoot(carrier,fleet[target],tick%48==0?46:-46,25,-46,55,GUN);
        if((keys&FIRE)!=0 && tick>=nextGun && heat<=87 && fleet[helm].launch==0) {
            var source=fleet[helm];
            var mark=target<0?null:fleet[target];
            boolean heavy=helm==0;
            if(mark!=null && (source.pos.distanceTo(mark.pos)>(heavy?2300:1050) ||
                    !heavy && source.forward().dot(mark.pos.subtract(source.pos).normalize())<.65)) mark=null;
            int side=(tick/2%2==0?1:-1);
            if(heavy) {
                for(int i=0;i<4;i++) shoot(source,mark,side*46,25,-46-i*23,23,GUN);
            } else {
                for(int s:new int[]{-1,1}) shoot(source,mark,s*4,.5,4,24,BLUE);
            }
            nextGun=tick+(heavy?9:4);
            heat+=heavy?13:6;
        }
        if(phase==ACTIVE) {
            if(carrier.hp<=0) {
                phase=LOST;
                standDown();wing=false;
                flash(SHATTER,carrier.pos,carrier.pos);
            } else if(Arrays.stream(fleet,9,fleet.length).allMatch(java.util.Objects::isNull)) {
                phase=wave==3?WON:REFORM;
                wait=135;shield=Math.min(2000,shield+600);
                if(phase==WON) wing=false;
            }
        }
    }

    private static float rise(float t) {
        float x=Mth.clamp((t-.25f)*1.75f,0,1);
        return x*x*(3-2*x);
    }
    private void cycle() {
        int start=Math.max(0,target-8);
        target=-1;
        for(int i=0;i<fleet.length-9;i++) {
            int id=9+(start+i)%(fleet.length-9);
            if(fleet[id]!=null){target=id;break;}
        }
    }
    private static int axis(int keys,int plus,int minus) {
        return ((keys&plus)==0?0:1)-((keys&minus)==0?0:1);
    }
    private void drive(Craft s,int keys,float steer,float tilt) {
        boolean big=s==carrier;
        int thrust=axis(keys,FORWARD,BACK);
        boolean brake=(keys&(FORWARD|BACK))==(FORWARD|BACK);
        boolean boost=s.drive.tick(thrust>0 && (keys&AFTERBURNER)!=0);
        float limit=(big?1.22f:5.25f)*(brake?1.48f:boost?.82f:1);
        turn=Mth.lerp(big?.09f:.23f,turn,limit*Mth.clamp(axis(keys,RIGHT,LEFT)+steer,-1,1));
        s.yaw=Mth.wrapDegrees(s.yaw+turn);
        s.bank=Mth.lerp(.1f,s.bank,-turn*(big?6:10));
        s.pitch=Mth.lerp(big?.075f:.17f,s.pitch,tilt*(big?22:78));
        float vmax=big?3.6f:10f;
        float impulse=big?.086f:.55f;
        if (brake || thrust*s.speed<0) impulse=big?.44f:1.55f;
        else if (boost) impulse=big?.28f:1.28f;
        else if (Math.abs(s.speed)>vmax) impulse=big?.18f:.78f;
        s.speed=Mth.approach(s.speed,thrust*vmax*(thrust<0?.5f:boost?1.68f:1),impulse);
        var left=Vec3.directionFromRotation(0,s.yaw-90);
        var p=s.pos.add(s.forward().scale(s.speed)).add(left.scale(axis(keys,PORT,STARBOARD)*vmax*.5))
                .add(0,axis(keys,UP,DOWN)*vmax*.52,0);
        if(!big && p.distanceToSqr(carrier.pos)>2600*2600)
            p=carrier.pos.add(p.subtract(carrier.pos).normalize().scale(2600));
        s.pos=new Vec3(Mth.clamp(p.x,-29999000,29999000),Mth.clamp(p.y,90,1700),Mth.clamp(p.z,-29999000,29999000));
    }
    private void recover(Craft c) {
        // Two approach lanes with a separate lift slot for each pair.
        double x=c.id%2==0?8:-8, z=90-30*((c.id-1)/2);
        Vec3 mouth=carrier.view().local(x,47,z);
        double d=mouth.distanceTo(c.pos);
        if(d<17 && c.launch==0) c.launch=-1;
        if(c.launch<0) {
            c.speed=0;
            c.pos=c.pos.lerp(carrier.view().local(x,7,z),.2);
            c.yaw=Mth.rotLerp(.24f,c.yaw,carrier.yaw);
            c.pitch*=.74f;c.bank*=.74f;
            if(--c.launch< -22) fleet[c.id]=null;
        } else c.fly(mouth,16,(float)Math.min(11,d*.15+2));
    }

    /** Keep orbital traffic out of solid hulls without testing voxel chunks at flight speed.
     * Reserved launch and recovery corridors are controlled separately by the deck crew. */
    private void separateHulls() {
        for(Craft body:fleet) {
            if(body==null || body!=carrier && body.kind!=CRUISER) continue;
            boolean flagship=body==carrier;
            for(Craft craft:fleet) {
                if(craft==null || craft==carrier || body==craft || craft.launch!=0) continue;
                boolean large=craft.kind==CRUISER;
                if(large && !flagship && body.id>craft.id) continue;
                Vec3 delta=craft.pos.subtract(body.pos);
                if(delta.lengthSqr()>430*430) continue;
                if(large) {
                    double limit=flagship?400:295;
                    if(delta.lengthSqr()<limit*limit)
                        craft.pos=body.pos.add(delta.lengthSqr()<.01 ? new Vec3(limit,0,0) : delta.normalize().scale(limit));
                    continue;
                }
                if(!wing && craft.kind==INTERCEPTOR && craft.id!=helm && flagship) continue;
                Vec3 p=delta.yRot(body.yaw*Mth.DEG_TO_RAD).xRot(body.pitch*Mth.DEG_TO_RAD)
                        .zRot(body.bank*Mth.DEG_TO_RAD);
                double length=flagship?258:154;
                double beam=flagship?Mth.clamp(86-.33*p.z,14,124):74;
                double ceiling=flagship && p.z< -120 && p.z> -195 && Math.abs(p.x)<37?90:44;
                if(Math.abs(p.z)>=length || Math.abs(p.x)>=beam || p.y>=ceiling || p.y<=-40) continue;
                double dy=Math.min(ceiling-p.y,p.y+40);
                if(length-Math.abs(p.z)<Math.min(beam-Math.abs(p.x),dy))
                    p=new Vec3(p.x,p.y,Math.copySign(length,p.z));
                else if(beam-Math.abs(p.x)<dy) p=new Vec3(Math.copySign(beam,p.x),p.y,p.z);
                else p=new Vec3(p.x,ceiling-p.y<p.y+40?ceiling:-40,p.z);
                craft.pos=body.view().local(p.x,p.y,p.z);
            }
        }
    }

    private void autopilot(Craft c) {
        boolean capital=c.kind==CRUISER;
        Craft victim=null;
        double best=Double.MAX_VALUE;
        for(Craft o:fleet) {
            if(o==null || o.enemy()==c.enemy() || o.launch!=0 || o.hp<=0) continue;
            double score=c.pos.distanceToSqr(o.pos);
            if(capital && o==carrier) score*=.22;
            if(c.kind==INTERCEPTOR && o.kind==DRONE) score*=.46;
            if(score<best){best=score;victim=o;}
        }
        float orbit=tick*(capital?.0018f:.019f)+c.id*2.4f;
        if(victim==null) {
            c.fly(carrier.pos.add(240*Mth.sin(orbit),100+35*Mth.cos(orbit),270*Mth.cos(orbit)),5,6);
            return;
        }
        double d=victim.pos.distanceTo(c.pos);
        double radius=capital?690:victim==carrier || victim.kind==CRUISER?270:70;
        Vec3 waypoint=victim.pos.add(radius*Mth.sin(orbit),65*Mth.cos(orbit*1.7f),radius*Mth.cos(orbit));
        c.fly(waypoint,capital?.57f:6.8f,capital?1.58f:c.kind==DRONE?5.9f:7.1f);
        int delay=capital?38:c.kind==DRONE?31:19;
        if((tick+c.id*11)%delay==0 && d<(capital?1750:620)) {
            int hit=capital?41:c.kind==DRONE?8:15;
            shoot(c,victim,capital?32:1,capital?8:0,capital?86:4,hit,c.enemy()?RED:BLUE);
        }
    }

    private void shoot(Craft s,Craft victim,double x,double y,double z,int amount,int color) {
        Vec3 muzzle=s.view().local(x,y,z);
        Vec3 hit=victim==null?muzzle.add(s.forward().scale(1300)):victim.pos;
        if(victim!=null && (victim==carrier || victim.kind==CRUISER))
            hit=victim.view().local(35*Math.sin(tick+x),16,85*Math.cos(tick+z));
        flash(color,muzzle,hit);
        if(victim==null || victim.hp<=0) return;
        if(victim==carrier) {
            lastDamage=tick;
            if(surge>385) amount/=4;
            int absorbed=Math.min(shield,amount);
            shield-=absorbed;amount-=absorbed;
        }
        victim.hp=Math.max(0,victim.hp-amount);
        if(victim.hp==0 && victim!=carrier) {
            fleet[victim.id]=null;
            flash(victim.kind==CRUISER?SHATTER:BLAST,victim.pos,victim.pos);
            if(victim.id==helm) {helm=0;turn=0;}
            if(!victim.enemy()) repairs[victim.id]=340;
        }
    }
    private void flash(int kind,Vec3 a,Vec3 b) {
        if(flashes.size()<100) flashes.add(new Flash(kind,a,b));
    }
    // A window update does not consume the helm's flash queue or send the whole battle.
    public FleetFrame window() {
        return new FleetFrame(tick,wave,phase,0,-1,shield,0,surge,carrier.drive.status(),doors,wing,
                List.of(carrier.view()),List.of());
    }

    public FleetFrame frame() {
        var ships=new ArrayList<Contact>();
        for(var c:fleet) if(c!=null) ships.add(c.view());
        FleetFrame result=new FleetFrame(tick,wave,phase,helm,target,shield,heat,surge,fleet[helm].drive.status(),doors,wing,List.copyOf(ships),List.copyOf(flashes));
        flashes.clear();
        return result;
    }

    public CompoundTag save() {
        CompoundTag t=new CompoundTag();
        t.putIntArray("Ops",new int[]{tick,wave,phase,wait,target,heat,shield,surge,doors,lastDamage,nextGun});
        t.putFloat("Turn",turn);
        t.putIntArray("Repairs",repairs.clone());t.putBoolean("Wing",wing);
        ListTag craft=new ListTag();
        for(var c:fleet) if(c!=null) {
            var tag=new CompoundTag();
            c.drive.save(tag);
            tag.putInt("Id",c.id);tag.putInt("Kind",c.kind);tag.putInt("Hp",c.hp);tag.putInt("Launch",c.launch);
            tag.putDouble("X",c.pos.x);tag.putDouble("Y",c.pos.y);tag.putDouble("Z",c.pos.z);
            tag.putFloat("Bank",c.bank);tag.putFloat("Yaw",c.yaw);tag.putFloat("Pitch",c.pitch);tag.putFloat("Speed",c.speed);
            craft.add(tag);
        }
        t.put("Craft",craft);
        return t;
    }
    public static FleetBattle load(CompoundTag t) {
        var battle=new FleetBattle(Vec3.ZERO,0);
        int[] state=t.getIntArray("Ops");
        if(state.length<11) return battle;
        battle.turn=t.getFloat("Turn");
        battle.tick=state[0];battle.wave=state[1];battle.phase=state[2];battle.wait=state[3];
        battle.target=state[4];battle.heat=state[5];battle.shield=state[6];battle.surge=state[7];
        battle.doors=state[8];battle.lastDamage=state[9];battle.nextGun=state[10];
        battle.wing=t.getBoolean("Wing");
        int[] repairs=t.getIntArray("Repairs");
        System.arraycopy(repairs,0,battle.repairs,0,Math.min(repairs.length,9));
        for(var entry:t.getList("Craft",10)) {
            var tag=(CompoundTag)entry;
            int index=tag.getInt("Id");
            var c=index==0?battle.carrier:(battle.fleet[index]=new Craft(index,tag.getInt("Kind"),Vec3.ZERO,0));
            c.pos=new Vec3(tag.getDouble("X"),tag.getDouble("Y"),tag.getDouble("Z"));
            c.bank=tag.getFloat("Bank");c.yaw=tag.getFloat("Yaw");c.pitch=tag.getFloat("Pitch");c.speed=tag.getFloat("Speed");
            c.drive.load(tag);
            c.hp=tag.getInt("Hp");c.launch=tag.getInt("Launch");
        }
        return battle;
    }
}
