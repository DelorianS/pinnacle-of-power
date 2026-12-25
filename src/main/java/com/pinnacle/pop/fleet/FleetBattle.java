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
    private static final int[] MAX={5000,280,1750,95,1600};
    // Keep the old 0..8 berths and every legacy hostile ID valid.
    private static final int FIRST_CRUISER=9, FIRST_DRONE=14, FIRST_ESCORT=39, ESCORTS=4;
    private static final int LAUNCH=46;
    private static final int FIRST_VENATOR=FIRST_ESCORT+ESCORTS;
    private final Craft[] fleet=new Craft[FIRST_VENATOR+2];
    private boolean squadron;
    boolean providence;
    String designation() { return providence ? "PROVIDENCE" : "VENATOR"; }
    private final ArrayList<Flash> flashes=new ArrayList<>();
    private final int[] repairs=new int[9];
    private int tick, wave, order, phase, wait, helm, target=-1, heat, shield=2000, surge, doors, lastDamage, nextGun;
    private int lock,torpedo=-1,flight,siege=-1,windup;
    private Vec3 origin=Vec3.ZERO;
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
        boolean enemy(){return hostile(kind);}
        boolean capital(){return kind==FLAGSHIP || kind==CRUISER || kind==ESCORT;}
    }

    // Only a new commission or a new engagement replaces a lost carrier. Retaking the helm
    // or reloading a save must preserve each ship's position, damage and losses.
    void squadron(boolean enabled) {
        if(squadron==enabled) return;
        squadron=enabled;
        if(enabled) muster();
        else Arrays.fill(fleet,FIRST_VENATOR,fleet.length,null);
    }
    private void muster() {
        for(int i=FIRST_VENATOR;i<fleet.length;i++) {
            int side=i==FIRST_VENATOR?-1:1;
            fleet[i]=new Craft(i,FLAGSHIP,carrier.view().local(side*540,95,55),carrier.yaw);
        }
    }
    int venators() {
        int n=1;
        for(int i=FIRST_VENATOR;i<fleet.length;i++) if(fleet[i]!=null) n++;
        return n;
    }
    boolean won() { return phase==WON; }
    boolean visibleFromSurface() { return phase!=LOST && carrier.hp>0; }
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
        lock=0;
        helm=bay;
        if(bay!=0) launch(bay);
        turn=0;
        return true;
    }
    public void standDown() {
        if(helm!=0) fleet[helm]=null;
        helm=0;
        lock=0;
        carrier.speed=0;
        carrier.drive.tick(false);
        turn=carrier.bank=carrier.pitch=0;
    }
    // Four lanes per side, evenly spaced along each recessed launch gallery.
    private Vec3 gallery(int id, double distance) {
        return carrier.view().local((id%2==0?1:-1)*distance,0,-142+23*((id-1)/2));
    }
    private void launch(int id) {
        var c=fleet[id]=new Craft(id,INTERCEPTOR,providence ? gallery(id,48) : carrier.view().local((id%2==0?8:-8),7,-31),carrier.yaw);
        c.launch=LAUNCH;
        flash(LIFT,c.pos,c.pos,id);
    }
    private void wave() {
        phase=ACTIVE;
        wave++;
        if(wave==1) deployEscorts();
        var v=carrier.view();
        // A staggered line of battle above the bow. All spawn offsets, including the
        // forward fighter screens, follow the carrier through a bank or pitch.
        for(int i=0;i<wave+2;i++) {
            int column=column(i);
            int id=FIRST_CRUISER+i;
            double x=column*432, y= i==0?128:i%2==1?78:238, z=i==0?1030:1060+175*Math.abs(column);
            float heading=Mth.wrapDegrees(v.yaw()+180-column*13);
            fleet[id]=new Craft(id,CRUISER,v.local(x,y,z),heading);
            for(int j=0;j<5;j++) {
                int slot=FIRST_DRONE+i*5+j;
                var at=v.local(x+(j-2)*60,y+((j+1)%3-1)*52,z-190-62*Math.abs(j-2));
                fleet[slot]=new Craft(slot,DRONE,at,heading);
            }
        }
        target=FIRST_CRUISER;
        // One telegraphed heavy gun per wave. Alternate sides of the formation.
        siege=FIRST_CRUISER+(wave%2==1?1:2);
        windup=SIEGE_TICKS;
    }

    private static int column(int n) {
        return n%2==0?n/2:-(n+1)/2;
    }

    private void deployEscorts() {
        var v=carrier.view();
        for(int i=0;i<ESCORTS;i++) {
            int side=i%2==0?1:-1;
            int id=FIRST_ESCORT+i;
            var at=v.local(side*(i<2?355:612),i<2?93+46*i:170+38*(i-2),i<2?415:716);
            fleet[id]=new Craft(id,ESCORT,at,Mth.wrapDegrees(v.yaw()+side*24));
        }
    }

    /** Only accept input for the occupied console. Discrete commands are coalesced once per tick. */
    public void step(int keys,int commands,int selected,float steer,float tilt) {
        tick++;
        if((commands&ENGAGE)!=0 && (phase==READY || phase==WON || phase==LOST)) {
            if(phase!=READY) {
                Arrays.fill(fleet,9,fleet.length,null);
                Arrays.fill(repairs,0);
                carrier.hp=5000;shield=2000;heat=surge=wave=0;
                order=SCREEN;
                if(squadron) muster();
            }
            wave();
        }
        if(phase==LOST) return;
        if((commands&WING)!=0) wing=!wing;
        if((commands&ORDER)!=0) order=order==FLANK?SCREEN:order+1;
        if((commands&SURGE)!=0 && surge==0) {
            surge=460;
            shield=Math.min(2000,shield+850);
            flash(BARRIER,carrier.pos,carrier.pos,0);
        }
        if(surge>0) surge--;
        if(heat>0) heat--;
        if(tick-lastDamage>65 && shield<2000) shield=Math.min(2000,shield+4);
        if(phase!=ACTIVE && tick%4==0) carrier.hp=Math.min(5000,carrier.hp+3);
        if(phase==REFORM && --wait<=0) wave();
        int oldTarget=target;
        if(enemyAt(selected)) target=selected;
        if((commands&CYCLE)!=0 || !enemyAt(target)) cycle();
        if(target!=oldTarget) lock=0;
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
                if(providence) {
                    // Move abeam first so even the forward pair clears the lip before banking.
                    float turnOut=Mth.clamp((t-.55f)/.45f,0,1);
                    float arc=turnOut*turnOut;
                    Vec3 exit=gallery(i,48+65*rise(t));
                    c.pos=exit.add(carrier.view().local(0,22*arc,86*arc).subtract(carrier.pos));
                    c.yaw=carrier.yaw+(i%2==0?-90:90)*(1-turnOut);
                    c.pitch=-18*Mth.sin(turnOut*Mth.PI);
                    c.bank=(i%2==0?22:-22)*Mth.sin(turnOut*Mth.PI);
                } else {
                    c.pos=carrier.view().local((i%2==0?8:-8),7+55*rise(t),-31+144*t*t);
                    c.yaw=carrier.yaw;
                    c.pitch=-28*Mth.sin(t*Mth.PI);
                }
                c.speed=t*5;
            } else if(i==helm) drive(c,keys,steer,tilt);
            else if((!wing || c.launch<0) && i<9) recover(c);
            else autopilot(c);
        }
        separateHulls();
        // The bridge crew covers the carrier while the player is out on a sortie.
        if(helm!=0 && enemyAt(target) && tick%24==0
                && carrier.pos.distanceToSqr(fleet[target].pos)<1800*1800)
            shoot(carrier,fleet[target],tick%48==0?46:-46,25,-46,55,GUN);
        Craft source=fleet[helm];
        boolean firing=(keys&FIRE)!=0 && source.launch==0;
        Craft mark=firing && enemyAt(target) && inRange(source.view(),fleet[target].view()) ? fleet[target] : null;
        if(firing && tick>=nextGun && heat<=87) {
            int side=(tick/2%2==0?1:-1);
            if(helm==0) {
                for(int i=0;i<4;i++) shoot(source,mark,side*46,25,-46-i*23,23,GUN);
            } else {
                for(int s:new int[]{-1,1}) shoot(source,mark,s*4,.5,4,24,BLUE);
            }
            nextGun=tick+(helm==0?9:4);
            heat+=helm==0?13:6;
        }
        if(phase==ACTIVE) {
            ordnance(source,mark);
            if(carrier.hp<=0) {
                phase=LOST;
                standDown();wing=false;
                clearVolley();
                siege=-1;windup=0;
            } else if(!enemyAt(target)) cycle();
            if(phase==ACTIVE && target==-1) {
                phase=wave==3?WON:REFORM;
                wait=135;shield=Math.min(2000,shield+600);
                if(phase==WON) wing=false;
            }
        }
    }

    private void clearVolley() {
        torpedo=-1;
        origin=Vec3.ZERO;
        flight=0;
    }

    private void ordnance(Craft source,Craft mark) {
        if(flight>0 && --flight==0) {
            Craft victim=fleet[torpedo];
            if(victim!=null) {
                Vec3 hit=victim.view().local(0,18,-36);
                flash(TORPEDO_HIT,origin,hit,torpedo);
                damage(victim,340,victim.pos,victim.pos);
            }
            clearVolley();
        }
        // Holding fire builds a lock independently of the existing gun heat/cadence.
        if(mark==null || mark.hp<=0 || mark.kind!=CRUISER) lock=0;
        else if(++lock==LOCK_TICKS) {
            lock=0;
            torpedo=mark.id;
            flight=FLIGHT_TICKS;
            origin=source.view().local(0,source==carrier?27:1,source==carrier?126:5);
            flash(TORPEDO_LAUNCH,origin,mark.pos,torpedo);
        }
        // Resolve the pilot's last shot before the siege gun. A kill on the
        // discharge tick cancels it, and the gun never transfers to another ship.
        if(windup>0 && --windup==0) {
            shoot(fleet[siege],carrier,0,1,42,400,SIEGE_BEAM);
            siege=-1;
        }
    }

    private static float rise(float t) {
        float x=Mth.clamp((t-.25f)*1.75f,0,1);
        return x*x*(3-2*x);
    }
    private boolean enemyAt(int id) {
        return id>=FIRST_CRUISER && id<FIRST_ESCORT && fleet[id]!=null && fleet[id].enemy();
    }
    private boolean cruiser(int id) {
        return enemyAt(id) && fleet[id].kind==CRUISER;
    }
    private void cycle() {
        int start=target<FIRST_CRUISER?0:target-FIRST_CRUISER+1;
        target=-1;
        for(int i=0;i<FIRST_ESCORT-FIRST_CRUISER;i++) {
            int id=FIRST_CRUISER+(start+i)%(FIRST_ESCORT-FIRST_CRUISER);
            if(enemyAt(id)){target=id;break;}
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
        Vec3 mouth=providence ? gallery(c.id,87) : carrier.view().local(x,47,z);
        double d=mouth.distanceTo(c.pos);
        if(d<17 && c.launch==0) c.launch=-1;
        if(c.launch<0) {
            c.speed=0;
            c.pos=c.pos.lerp(providence ? gallery(c.id,48) : carrier.view().local(x,7,z),.2);
            c.yaw=Mth.rotLerp(.24f,c.yaw,carrier.yaw);
            c.pitch*=.74f;c.bank*=.74f;
            if(--c.launch< -22) fleet[c.id]=null;
        } else c.fly(mouth,16,(float)Math.min(11,d*.15+2));
    }

    /** Keep orbital traffic out of solid hulls without testing voxel chunks at flight speed.
     * Reserved launch and recovery corridors are controlled separately by the deck crew. */
    private void separateHulls() {
        for(Craft body:fleet) {
            if(body==null || !body.capital()) continue;
            boolean flagship=body.kind==FLAGSHIP;
            for(Craft craft:fleet) {
                if(craft==null || craft==carrier || body==craft || craft.launch!=0) continue;
                boolean large=craft.capital();
                if(large && body.id>craft.id) continue;
                Vec3 delta=craft.pos.subtract(body.pos);
                if(delta.lengthSqr()>540*540) continue;
                if(large) {
                    double limit=flagship && craft.kind==FLAGSHIP ? 530 :
                            flagship || craft.kind==FLAGSHIP ? 410 : 295;
                    if(delta.lengthSqr()<limit*limit)
                        craft.pos=body.pos.add(delta.lengthSqr()<.01 ? new Vec3(limit,0,0) : delta.normalize().scale(limit));
                    continue;
                }
                if(!wing && craft.kind==INTERCEPTOR && craft.id!=helm && body==carrier) continue;
                Vec3 p=delta.yRot(body.yaw*Mth.DEG_TO_RAD).xRot(body.pitch*Mth.DEG_TO_RAD)
                        .zRot(body.bank*Mth.DEG_TO_RAD);
                double length=flagship?258:154;
                double beam=flagship && providence ? (p.z<0 ? 72 : 58) : flagship?Mth.clamp(86-.33*p.z,14,124):74;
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

    private Craft priority(Craft c) {
        if(!c.enemy() && order==FOCUS && enemyAt(target)) return fleet[target];
        Craft best=null;
        double bestScore=Double.MAX_VALUE;
        for(Craft o:fleet) {
            if(o==null || o.enemy()==c.enemy() || o.launch!=0 || o.hp<=0) continue;
            double d=c.pos.distanceToSqr(o.pos);
            if(c.kind==CRUISER) {
                if(o==carrier) d*=.13;
                if(!o.capital()) d*=5;
            } else if(c.kind==DRONE) {
                if(o==carrier && c.id%3==0) d*=.12;
            } else if(order==SCREEN) {
                // Protect the flagship's approach corridor first.
                if(o.kind==DRONE && o.pos.distanceToSqr(carrier.pos)<730*730) d*=.16;
            } else if(o.kind==CRUISER) {
                d*=.12;
            }
            if(d<bestScore){bestScore=d;best=o;}
        }
        return best;
    }

    /** Capital ships use lateral thrusters to hold their slots while tracking a target.
     * They bank gently across the formation instead of looping like interceptors. */
    private void formation(Craft c,Vec3 station,Craft victim,float limit) {
        Vec3 offset=station.subtract(c.pos);
        double distance=offset.length();
        c.speed=Mth.approach(c.speed,(float)Math.min(limit,distance*.035),.13f);
        if(distance>.01) c.pos=c.pos.add(offset.scale(Math.min(1,c.speed/distance)));
        Vec3 bearing=victim==null?carrier.forward():victim.pos.subtract(c.pos);
        float course=(float)Math.toDegrees(Math.atan2(-bearing.x,bearing.z));
        float elevation=(float)-Math.toDegrees(Math.atan2(bearing.y,bearing.horizontalDistance()));
        c.yaw=Mth.wrapDegrees(Mth.approachDegrees(c.yaw,course,.54f));
        c.pitch=Mth.approach(c.pitch,Mth.clamp(elevation,-13,13),.23f);
        float slide=(float)offset.yRot(c.yaw*Mth.DEG_TO_RAD).x;
        c.bank=Mth.lerp(.055f,c.bank,Mth.clamp(slide*.052f,-8,8));
    }

    private void escort(Craft c,Craft victim) {
        int index=c.id-FIRST_ESCORT;
        int side=index%2==0?1:-1;
        boolean rear=index<2;
        float arc=tick*.010f+index;
        var v=carrier.view();
        Vec3 station;
        if(victim==null || order==SCREEN) {
            station=v.local(side*((rear?282:565)+66*Mth.cos(arc)),(rear?115:192)+56*Mth.sin(arc),rear?375:635);
        } else if(order==FOCUS) {
            station=v.local(side*(rear?275:710),rear?95:238,rear?340:525).lerp(victim.pos,.32);
        } else {
            // Pair the escorts on opposite sides of their chosen hostile and encircle it.
            var offset=v.local(side*(rear?450:685),rear?92:-34,rear?-225:145).subtract(carrier.pos);
            station=victim.pos.add(offset);
        }
        formation(c,station,victim,6.5f);
        if(victim==null) return;
        double range=c.pos.distanceToSqr(victim.pos);
        int delay=order==FOCUS?27:33;
        if((tick+c.id*11)%delay!=0 || range>1780*1780) return;
        boolean broadside=order==FLANK && range<860*860;
        double port=victim.pos.subtract(c.pos).yRot(c.yaw*Mth.DEG_TO_RAD).x;
        for(int i=0;i<2;i++) {
            shoot(c,victim,Math.copySign(28,port),13,-54+42*i,broadside?23:14,BLUE);
        }
    }

    /** The two sister ships screen the bow, converge on a lock or split for a crossfire. */
    private void venator(Craft c,Craft victim) {
        int side=c.id==FIRST_VENATOR?-1:1;
        var v=carrier.view();
        Vec3 station=switch(order) {
            case FOCUS -> victim==null ? v.local(side*450,175,340) :
                    v.local(side*520,175,330).lerp(victim.pos,.22);
            case FLANK -> victim==null ? v.local(side*780,80,-135) :
                    victim.pos.add(v.local(side*780,80,-135).subtract(carrier.pos));
            default -> v.local(side*560,125,victim==null ? 55 : 255);
        };
        formation(c,station,victim,7.5f);
        if(victim==null || (tick+side*6)%26!=0 || c.pos.distanceToSqr(victim.pos)>2300*2300) return;
        double port=victim.pos.subtract(c.pos).yRot(c.yaw*Mth.DEG_TO_RAD).x;
        for(int i=0;i<4;i++) shoot(c,victim,Math.copySign(46,port),25,-46-i*23,19,GUN);
    }

    private void autopilot(Craft c) {
        var victim=priority(c);
        if(c.kind==FLAGSHIP) {
            venator(c,victim);
            return;
        }
        if(c.kind==ESCORT) {
            escort(c,victim);
            return;
        }
        if(c.kind==CRUISER) {
            int lane=column(c.id-FIRST_CRUISER);
            float arc=tick*.004f+c.id*1.9f;
            var slot=carrier.view().local(lane*360+155*Mth.sin(arc),
                    154+105*Mth.cos(arc),765+101*Math.abs(lane)+130*Mth.cos(arc*.7f));
            formation(c,slot,victim,3.5f);
            if(victim!=null && (tick+c.id*13)%37==0 && c.pos.distanceToSqr(victim.pos)<1920*1920) {
                shoot(c,victim,18,1,140,25,RED);
                shoot(c,victim,-18,1,140,25,RED);
            }
            return;
        }
        float arc=tick*.019f+c.id*2.4f;
        if(victim==null) {
            c.fly(carrier.view().local(240*Mth.sin(arc),100+35*Mth.cos(arc),270*Mth.cos(arc)),5,6);
            return;
        }
        // Attack runs across the prow stay clear of the central bridge while weaving in altitude.
        boolean drone=c.kind==DRONE;
        Vec3 waypoint;
        if(victim==carrier) {
            waypoint=carrier.view().local(295*Mth.sin(arc),106+50*Mth.cos(arc*1.7f),211+210*Mth.cos(arc));
        } else {
            double r=victim.capital()?192:68;
            waypoint=victim.pos.add(r*Mth.sin(arc),62*Mth.cos(arc*1.7f),r*Mth.cos(arc));
        }
        c.fly(waypoint,drone?7.4f:9f,drone?7.3f:8.6f);
        int delay=drone?29:19;
        if((tick+c.id*11)%delay==0 && c.pos.distanceToSqr(victim.pos)<620*620) {
            shoot(c,victim,1,0,4,drone?8:15,drone?RED:BLUE);
        }
    }

    private void shoot(Craft s,Craft victim,double x,double y,double z,int amount,int color) {
        Vec3 muzzle=s.view().local(providence && s.kind==FLAGSHIP ? Math.copySign(55,x) : x,y,z);
        Vec3 hit=victim==null?muzzle.add(s.forward().scale(1300)):victim.pos;
        if(victim==carrier) {
            // Incoming fire converges on the dorsal screen, then the exposed hull.
            hit=carrier.view().local(42*Math.sin(tick+x),shield>0?74:30,70+73*Math.cos(tick+z));
        } else if(victim!=null && victim.capital()) {
            hit=victim.view().local(35*Math.sin(tick+x),16,85*Math.cos(tick+z));
        }
        flash(color,muzzle,hit,victim==null?-1:victim.id);
        if(victim!=null && victim.hp>0) damage(victim,amount,muzzle,hit);
    }

    private void damage(Craft victim,int amount,Vec3 muzzle,Vec3 hit) {
        if(victim==carrier) {
            flash(shield>0?IMPACT:HULL_HIT,muzzle,hit,0);
            lastDamage=tick;
            if(surge>385) amount/=4;
            int absorbed=Math.min(shield,amount);
            shield-=absorbed;amount-=absorbed;
        }
        victim.hp=Math.max(0,victim.hp-amount);
        if(victim.hp!=0) return;
        flash(victim.capital()?SHATTER:BLAST,muzzle,victim.pos,victim.id);
        if(victim==carrier) return;
        fleet[victim.id]=null;
        if(victim.id==target) lock=0;
        if(victim.id==torpedo) clearVolley();
        if(victim.id==siege) {siege=-1;windup=0;}
        if(victim.id==helm) {helm=0;turn=0;lock=0;}
        if(victim.kind==INTERCEPTOR) repairs[victim.id]=340;
    }

    private void flash(int kind,Vec3 a,Vec3 b,int victim) {
        if(flashes.size()<100) flashes.add(new Flash(kind,a,b,victim));
    }

    private Ordnance ordnance() {
        return new Ordnance(lock,torpedo,flight,origin,siege,windup);
    }

    // A window update does not consume the helm's flash queue or send the whole battle.
    public FleetFrame window() {
        return new FleetFrame(tick,wave,phase,0,-1,shield,0,surge,carrier.drive.status(),doors,wing,order,providence,ordnance(),
                List.of(carrier.view()),List.of());
    }

    /** A joining passenger sees the current formation without replaying or stealing effects. */
    public FleetFrame snapshot() {
        return snapshot(List.of());
    }

    private FleetFrame snapshot(List<Flash> effects) {
        var ships=new ArrayList<Contact>();
        for(var c:fleet) if(c!=null) ships.add(c.view());
        return new FleetFrame(tick,wave,phase,helm,target,shield,heat,surge,fleet[helm].drive.status(),
                doors,wing,order,providence,ordnance(),List.copyOf(ships),effects);
    }

    public FleetFrame frame() {
        var result=snapshot(List.copyOf(flashes));
        flashes.clear();
        return result;
    }

    public CompoundTag save() {
        CompoundTag t=new CompoundTag();
        t.putIntArray("Ops",new int[]{tick,wave,phase,wait,target,heat,shield,surge,doors,lastDamage,nextGun});
        t.putIntArray("Ordnance",new int[]{lock,torpedo,flight,siege,windup});
        if(flight>0) {
            t.putDouble("LaunchX",origin.x);
            t.putDouble("LaunchY",origin.y);
            t.putDouble("LaunchZ",origin.z);
        }
        t.putBoolean("Squadron",squadron);
        t.putBoolean("Providence",providence);
        t.putFloat("Turn",turn);
        t.putInt("Order",order);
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
        battle.squadron=t.getBoolean("Squadron");
        battle.providence=t.getBoolean("Providence");
        battle.turn=t.getFloat("Turn");
        battle.order=Mth.clamp(t.getInt("Order"),SCREEN,FLANK);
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
        // Older saves resume with idle weapons. Never bind a salvo to a reused
        // berth or a drone if a saved target is missing.
        int[] guns=t.getIntArray("Ordnance");
        if(guns.length==5 && battle.phase==ACTIVE) {
            if(battle.cruiser(battle.target)) battle.lock=Mth.clamp(guns[0],0,LOCK_TICKS-1);
            if(battle.cruiser(guns[1]) && guns[2]>0) {
                battle.torpedo=guns[1];
                battle.flight=Math.min(guns[2],FLIGHT_TICKS);
                battle.origin=new Vec3(t.getDouble("LaunchX"),t.getDouble("LaunchY"),t.getDouble("LaunchZ"));
            }
            if(battle.cruiser(guns[3]) && guns[4]>0) {
                battle.siege=guns[3];
                battle.windup=Math.min(guns[4],SIEGE_TICKS);
            }
        }
        // Existing engagements have no escort slots. Only reinforce them once, so
        // reloading a new save cannot bring back lost ships.
        if(!t.contains("Order") && (battle.phase==ACTIVE || battle.phase==REFORM)) battle.deployEscorts();
        return battle;
    }
}
