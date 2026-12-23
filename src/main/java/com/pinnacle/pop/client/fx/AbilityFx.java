package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.net.CombatCue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.pinnacle.pop.net.CombatCue.*;

/** Short, depth-tested gestures drawn in the existing emissive batches. Never advance time while rendering. */
final class AbilityFx {
    private static final CombatCue[] TYPES=CombatCue.values();
    private static final List<Cue> active=new ArrayList<>();
    private static final double TAU=2*Math.PI;
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final int CORE=0xF3FAFF;

    private static final class Cue {
        final CombatCue kind;
        final int actor,color;
        final Vec3 at,end;
        final double radius;
        int age;

        Cue(double[] d) {
            kind=TYPES[(int)d[0]];
            actor=(int)d[1];
            at=new Vec3(d[2],d[3],d[4]);
            end=new Vec3(d[5],d[6],d[7]);
            radius=d[8];
            color=(int)d[9];
        }
    }

    static void receive(ClientLevel level,double[] data) {
        if (data.length!=10 || data[0]<0 || data[0]>=TYPES.length) return;
        var c=new Cue(data);
        if (c.actor>=0 && level.getEntity(c.actor)==null && c.kind!=DRAIN) return;
        if (c.kind==CONJURE || c.kind==PLATE || c.kind==SURGE || c.kind==MARK || c.kind==READ)
            active.removeIf(old -> old.actor==c.actor && old.kind==c.kind);
        if (active.size()>=48) {
            // Preserve field boundaries when a crowd takes simultaneous damage.
            int i=0;
            while (i<active.size() && active.get(i).radius>0) i++;
            if (i==active.size() && c.radius==0) return;
            active.remove(i==active.size() ? 0 : i);
        }
        active.add(c);
        if (c.kind==CONJURE && active.size()<=16 && Minecraft.getInstance().options.particles().get()==ParticleStatus.ALL)
            Witchfire.mist(level.getEntity(c.actor));
    }

    static void tick(ClientLevel level) {
        active.removeIf(c -> ++c.age>=c.kind.ticks || c.actor>=0 && level.getEntity(c.actor)==null);
    }
    static boolean active() { return !active.isEmpty(); }
    static void clear() { active.clear(); }

    private static double unit(double t) { return Mth.clamp(t,0,1); }
    private static double ease(double t) { return 1-Math.pow(1-unit(t),3); }
    private static Vec3 radial(double angle) { return new Vec3(Math.cos(angle),0,Math.sin(angle)); }

    static void light(GlowBatch g,float partial,Vec3 camera) {
        var mc=Minecraft.getInstance();
        var quality=mc.options.particles().get();
        if (quality==ParticleStatus.MINIMAL) return;
        for (var c:active) {
            if (c.kind==CONJURE) {
                Witchfire.draw(g,mc.level.getEntity(c.actor),camera,c.age+partial,partial,c.color,
                        quality==ParticleStatus.ALL && active.size()<=16);
                continue;
            }
            if (quality!=ParticleStatus.ALL) continue;
            float strength=1-(c.age+partial)/7;
            if (strength<=0 || c.kind==MARK || c.kind==READ || c.kind==CONTACT || c.kind==DRAIN || c.kind==SURGE || camera.distanceToSqr(c.at)>225) continue;
            if (c.kind==BANK || c.kind==CUT || c.kind==SHATTER) g.halo(c.at,.64f,c.color,.72f*strength);
            else if (c.kind!=PLATE && c.kind!=ICE && c.kind!=VENOM)
                g.spill(c.at.add(0,.3,0),c.color,.53f*strength);
        }
    }

    static void draw(GlowBatch g,float partial,Vec3 camera) {
        if (!active()) return;
        var mc=Minecraft.getInstance();
        var quality=mc.options.particles().get();
        for (var c:active) {
            if (c.kind==CONJURE) continue;
            Entity actor=c.actor<0 ? null : mc.level.getEntity(c.actor);
            if (c.actor>=0 && actor==null) continue;
            boolean self=actor!=null && actor==mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
            if (actor!=null && !self && actor.isInvisible() && c.kind!=MARK) continue;
            Vec3 at=actor==null ? c.at : actor.getPosition(partial);
            double distance=camera.distanceToSqr(at);
            if (distance>64*64 || quality==ParticleStatus.MINIMAL && c.radius==0 && c.kind!=MARK && !self) continue;
            boolean fine=quality==ParticleStatus.ALL && distance<24*24 && active.size()<=16;
            var brush=new Brush(g,camera,c.color,fine);
            double age=c.age+partial, t=unit(age/c.kind.ticks);
            double fade=unit((1-t)*3);
            double height=actor!=null ? actor.getBbHeight() : 1.8;
            double width=actor!=null ? actor.getBbWidth() : .6;
            switch (c.kind) {
                case FROST, STASIS, SCAN, RALLY, SHELTER, REPULSE -> brush.field(c,age,t,fade);
                case DRAIN -> brush.siphon(c.at,at.add(0,height*.52,0),t,fade);
                case BLINK -> brush.blink(at,c.end,t,fade);
                case VEIL, DRESSING, FOCUS, SURGE, RELIC, VENOM -> brush.spiral(c.kind,at,height,age,t,fade,self);
                case BREAKAWAY -> brush.wake(c.at,at,c.end,t,fade);
                case WARD, PLATE, INSPIRE -> brush.armor(c.kind,at,height,width,t,fade,self);
                case CONTACT -> brush.contact(at.add(0,height*.58,0),width,height,t,fade);
                case COMMIT -> brush.lane(c.at,c.end,c.radius,t);
                case READ -> brush.guard(at.add(0,actor.getEyeHeight()-.35,0),c.end,c.radius,fade);
                case CUT, BANK, ICE, SHATTER -> brush.shards(c.kind,at,t,fade);
                case MARK -> brush.mark(at.add(0,height+.35,0),t);
            }
        }
    }

    /** Quads share the world's depth buffer. A colored feather around a thin core keeps the edge readable in daylight. */
    private record Brush(GlowBatch g,Vec3 eye,int color,boolean fine) {
        void line(Vec3 a,Vec3 b,double width,double alpha) {
            if (alpha<.02 || eye.distanceToSqr(a)<.26 || eye.distanceToSqr(b)<.26) return;
            Vec3 side=a.subtract(eye).cross(b.subtract(a)).normalize().scale(width);
            if (fine) {
                Vec3 halo=side.scale(3.4);
                g.fade(a.subtract(halo),b.subtract(halo),b,a,color,0,alpha*.52);
                g.fade(a.add(halo),b.add(halo),b,a,color,0,alpha*.52);
            }
            g.fade(a.subtract(side),b.subtract(side),b.add(side),a.add(side),color,alpha,alpha);
            if (fine && width>.014) {
                var core=side.scale(.33);
                g.fade(a.subtract(core),b.subtract(core),b.add(core),a.add(core),CORE,alpha*.85,alpha*.85);
            }
        }

        // Pulse fronts stay at the cast position, including after the caster moves.
        void field(Cue c,double age,double t,double fade) {
            boolean stasis=c.kind==STASIS, frost=c.kind==FROST, scan=c.kind==SCAN;
            double reach=stasis ? 1 : frost ? unit((age+1)/10) : ease(t*1.44);
            double r=Math.max(.1,c.radius*reach);
            double lift=stasis ? .24+.07*Math.sin(age*.14) : scan ? .16 : .09;
            Vec3 center=c.at.add(0,lift,0);
            double rise=switch(c.kind) {
                case STASIS -> .55+.2*Math.cos(age*.17);
                case REPULSE -> 1.2*(1-t);
                case SHELTER -> .72;
                case RALLY -> .34;
                default -> .22;
            };
            int n=fine ? 96 : 48;
            Vec3 prev=center.add(r,0,0);
            if (stasis) fade=unit((c.kind.ticks-age)/8)*(.72+.16*Math.cos(age*.22));
            for (int i=1;i<=n;i++) {
                double a=TAU*i/n;
                Vec3 dir=radial(a);
                Vec3 next=center.add(dir.scale(r));
                double pulse=.5+.5*Math.cos(a*4-age*.36);
                double alpha=fade*(.5+.49*pulse);
                if (!scan || i%(n/8)!=0) line(prev,next,scan ? .027 : .041,alpha);
                if (fine || stasis) {
                    var slope=dir.scale(c.kind==REPULSE ? -.6*(1-t) : 0).add(0,rise,0);
                    g.fade(prev,next,next.add(slope),prev.add(slope),color,alpha*.45,0);
                }
                if (i%(n/16)==0) {
                    if (stasis || c.kind==RALLY) {
                        Vec3 cap=next.add(0,(i%(n/4)==0 ? 1.6 : .62)*rise,0);
                        line(next,cap,.023,alpha);
                        line(cap,cap.add(dir.scale(-.25)),.018,alpha);
                    } else if (frost) {
                        Vec3 tip=next.add(dir.scale(.32)).add(0,(.38+.36*pulse)*fade,0);
                        Vec3 side=dir.cross(UP).scale(.14);
                        g.fade(next.add(side),next.subtract(side),tip,tip,color,alpha*.15,alpha);
                        line(next,tip,.022,alpha);
                    } else if (scan) line(next,next.add(dir.scale(-.47)),.024,alpha);
                }
                prev=next;
            }
            if (scan || frost || stasis) {
                double inner=r-(stasis ? .22 : .12+.72*reach);
                for (int i=0;i<4 && inner>0;i++)
                    arc(center,inner,TAU*i/4+age*.035,.94,0,.018,fade*.82);
            }
        }

        void arc(Vec3 center,double r,double start,double sweep,double lift,double width,double opacity) {
            int n=fine ? 16 : 8;
            Vec3 prev=center.add(radial(start).scale(r));
            for (int j=1;j<=n;j++) {
                double f=(double)j/n;
                Vec3 next=center.add(radial(start+sweep*f).scale(r)).add(0,lift*f,0);
                line(prev,next,width*(.2+.8*f),opacity*(.19+.81*f));
                prev=next;
            }
        }

        void spiral(CombatCue kind,Vec3 p,double height,double age,double t,double fade,boolean self) {
            boolean cloak=kind==VEIL, surge=kind==SURGE, heal=kind==DRESSING;
            double phase=surge ? age*.17 : ease(t*.93)*5;
            double r=cloak ? .84*(1-t)+.09 : surge ? .47 : .74-.31*t;
            if (self) r=Math.max(r,.95);
            double y=height*(surge ? .16+.06*Math.cos(age*.25) : cloak ? .89*(1-t) : .08+.62*t);
            double lift=surge ? .36 : cloak ? -.49*(1-t) : .56;
            if (surge) fade*=.45+.34*Math.pow(Math.cos(age*.16),4);
            int n=kind==FOCUS || cloak ? 3 : 2;
            for (int i=0;i<n;i++) {
                double a=phase+i*TAU/n;
                arc(p.add(0,y,0),r,a,2.6,lift,.036,fade);
                if (fine && !surge) arc(p.add(0,y+.095,0),r+.045,a+.4,2.15,lift,.012,fade*.73);
                if (heal || kind==RELIC) {
                    Vec3 end=p.add(radial(a+2.6).scale(r)).add(0,y+lift,0);
                    Vec3 side=radial(a+2.6).cross(UP).scale(.105);
                    line(end.add(0,-.13,0),end.add(0,.13,0),.028,fade);
                    line(end.add(side),end.subtract(side),.028,fade);
                }
            }
        }

        void siphon(Vec3 a,Vec3 b,double t,double fade) {
            Vec3 chord=b.subtract(a);
            if (chord.lengthSqr()>32*32 || chord.lengthSqr()<.01) return;
            Vec3 side=chord.cross(UP).normalize();
            for (int i=0;i<(fine ? 2 : 1);i++) {
                double head=unit(1.42*t+.06-i*.09), tail=unit(1.48*t-.55-i*.09);
                Vec3 prev=null, previousEdge=null;
                double lift=i==0 ? .52 : -.31;
                Vec3 curve=side.scale(i==0 ? .36 : -.27).add(0,lift,0);
                for (int j=0;j<=18;j++) {
                    double u=j/18., f=Mth.lerp(u,tail,head), bend=Math.sin(f*Math.PI);
                    Vec3 next=a.lerp(b,f).add(curve.scale(bend));
                    Vec3 tangent=chord.add(curve.scale(Math.PI*Math.cos(f*Math.PI)));
                    Vec3 edge=next.subtract(eye).cross(tangent).normalize().scale(.007+.029*u);
                    if (prev!=null && next.distanceToSqr(eye)>.44 && prev.distanceToSqr(eye)>.44) {
                        if (edge.dot(previousEdge)<0) edge=edge.reverse();
                        if (fine) ribbon(prev,next,previousEdge.scale(2.6),edge.scale(2.6),color,fade*u*.28);
                        ribbon(prev,next,previousEdge,edge,color,fade*u);
                        ribbon(prev,next,previousEdge.scale(.31),edge.scale(.31),CORE,fade*u*u);
                    }
                    prev=next;
                    previousEdge=edge;
                }
            }
        }

        void blink(Vec3 from,Vec3 to,double t,double fade) {
            Vec3 side=to.subtract(from).cross(UP).normalize();
            for (int i=-1;i<=1;i++) {
                Vec3 offset=side.scale(i*.32).add(0,.76+i*.32,0);
                Vec3 a=from.add(offset), b=to.add(offset);
                line(a.lerp(b,t*t*.95),b,i==0 ? .045 : .019,fade*(1-t));
            }
            arc(to.add(0,.09,0),.55+.65*t,t*3,4.6,.43,.038,fade);
        }

        void wake(Vec3 from,Vec3 to,Vec3 look,double t,double fade) {
            if (from.distanceToSqr(to)>144) return;
            Vec3 dir=new Vec3(look.x,0,look.z).normalize();
            Vec3 side=dir.cross(UP);
            Vec3 trail=from.lerp(to,t*t).subtract(dir.scale(.4+1.3*t));
            for (int i=-1;i<=1;i+=2) {
                Vec3 edge=side.scale(.34*i);
                Vec3 heel=to.add(edge).add(0,.22,0);
                line(trail.add(edge.scale(1.5)).add(0,.07,0),heel,.045,fade);
                line(trail.add(edge.scale(1.3)).add(0,.33,0),heel.add(0,.17,0),.019,fade*.8);
                line(heel,heel.add(dir.scale(.38)).subtract(edge).add(0,-.12,0),.033,fade);
            }
        }

        void armor(CombatCue kind,Vec3 at,double height,double width,double t,double fade,boolean self) {
            int n=kind==PLATE ? 6 : 8;
            double r=(self ? .92 : width*.68+.32)*(.72+.28*ease(t*3));
            double h=height*(kind==PLATE ? .3 : .61)*ease(t*4+.18);
            if (self) {
                h*=.61;
                fade*=.57;
            }
            for (int i=0;i<n;i++) {
                double a=i*TAU/n+t*.38;
                Vec3 base=at.add(radial(a).scale(r)).add(0,height*.2+(kind==INSPIRE ? (self ? .28 : .62)*t : 0),0);
                Vec3 across=radial(a).cross(UP).scale(r*.31);
                Vec3 left=base.add(across).add(0,h*.83,0), right=base.subtract(across).add(0,h*.83,0);
                Vec3 peak=base.add(0,h,0);
                if (kind!=INSPIRE) {
                    g.fade(left,right,base.subtract(across),base.add(across),color,.25*fade,0);
                    line(left,left.add(0,-h*.42,0),.012,.68*fade);
                    line(right,right.add(0,-h*.42,0),.012,.68*fade);
                }
                line(left,peak,.023,fade);
                line(peak,right,.023,fade);
            }
        }

        void shards(CombatCue kind,Vec3 p,double t,double fade) {
            boolean ice=kind==ICE, shatter=kind==SHATTER;
            for (int i=0;i<(fine ? 9 : 5);i++) {
                Vec3 dir=radial(i*2.4);
                Vec3 base=ice ? p.add(dir.scale(.48)).add(0,.07,0) : shatter ? p.add(dir.scale(1.03)) : p;
                Vec3 axis=dir.scale(ice ? .24 : shatter ? -.95 : .77).add(0,ice ? .55+.08*i : .17*(i-4),0);
                Vec3 tip=base.add(axis.scale(ease(t+.1)));
                Vec3 foot=base.add(axis.scale(t*t));
                Vec3 side=dir.cross(UP).scale(ice || shatter ? .115 : .032);
                g.fade(foot.add(side),foot.subtract(side),tip,tip,color,.21*fade,fade);
                line(foot,tip,ice ? .022 : .013,fade);
            }
        }

        void ribbon(Vec3 a,Vec3 b,Vec3 u,Vec3 v,int tint,double alpha) {
            g.fade(a.subtract(u),a.add(u),b.add(v),b.subtract(v),tint,alpha,alpha);
        }

        void contact(Vec3 p,double width,double height,double t,double fade) {
            Vec3 across=p.subtract(eye).cross(UP).normalize();
            double r=width*.59+.13+.32*(1-ease(t*3));
            for (int i=-1;i<=1;i+=2) {
                Vec3 side=across.scale(i*r);
                Vec3 edge=p.add(side);
                for (int j=-1;j<=1;j+=2) {
                    Vec3 top=edge.add(0,height*.26*j,0);
                    line(top,top.add(0,-j*.17,0),.019,fade);
                    line(top,top.subtract(side.scale(.28)),.019,fade);
                }
            }
        }

        void lane(Vec3 origin,Vec3 direction,double width,double t) {
            Vec3 side=direction.cross(UP).scale(width);
            for (int i=-1;i<=1;i+=2) {
                var edge=origin.add(side.scale(i));
                line(edge,edge.add(direction.scale(2.5)),.021,.88);
                for (int j=0;j<3;j++) {
                    var point=origin.add(direction.scale(.42+j*.74+.5*t));
                    line(point,point.add(side.scale(.44*i)).subtract(direction.scale(.28)),.03,.93);
                }
            }
        }

        void guard(Vec3 anchor,Vec3 aim,double radius,double fade) {
            Vec3 center=anchor.add(aim.scale(.7));
            Vec3 across=aim.cross(UP).normalize(), vertical=across.cross(aim);
            for (int i=0;i<4;i++) {
                double start=TAU*i/4+.16;
                Vec3 prev=null;
                for (int j=0;j<=8;j++) {
                    double angle=start+j*.157;
                    Vec3 p=center.add(across.scale(radius*Math.cos(angle))).add(vertical.scale(radius*Math.sin(angle)));
                    if (prev!=null) line(prev,p,.023,fade);
                    prev=p;
                }
            }
        }

        void mark(Vec3 p,double t) {
            var side=p.subtract(eye).cross(UP).normalize().scale(.23);
            var tip=p.add(0,-.17-.06*Math.sin(t*TAU),0);
            line(p.add(side),tip,.028,.9);
            line(p.subtract(side),tip,.028,.9);
        }
    }
}
