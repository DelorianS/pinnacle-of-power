package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import static com.pinnacle.pop.fleet.FleetFrame.*;

/** One emissive batch in orbital metres. All paths are functions of the shared
 * battle clock, so changing cameras or looking through a second pane is free
 * of particle simulation, random reseeding and duplicate gameplay events. */
record FleetEffects(VertexConsumer out, Matrix4f mat, Vec3 right, Vec3 up) {
    private static final Vec3 Y=new Vec3(0,1,0), X=new Vec3(1,0,0);
    private static final int WHITE=0xfff9d9, GOLD=0xffbc46, FIREBALL=0xff541b, ICE=0x63eeff;

    void draw(Flash e,float age,Vec3 from,Vec3 hit,Contact victim) {
        if(age<0) {
            // A hit may be in the next telemetry frame. Finish the approach
            // during interpolation even though the volley has left that frame.
            if(e.kind()==TORPEDO_HIT) volley(from,hit,1+age/FLIGHT_TICKS);
            return;
        }
        float contact=age-e.travel();
        switch(e.kind()) {
            case GUN,BLUE,RED -> {
                int color=e.kind()==RED?0xff3922:e.kind()==BLUE?ICE:0x279fff;
                double size=e.kind()==GUN?10:6;
                if(age<3) flare(from,Math.min(size*1.6,from.length()*.055),color,1-age/3);
                if(contact<0) {
                    Vec3 head=from.lerp(hit,age/e.travel());
                    Vec3 tail=from.lerp(hit,Math.max(0,(age-2.2)/e.travel()));
                    beam(tail,head,size,color,1);
                    glow(head,Math.min(size*1.65,head.length()*.06),color,1);
                } else if(contact<5 && e.victim()>0) {
                    // A shot into empty space has no impact.
                    flare(hit,18,FIREBALL,1-contact/5);
                    fragments(hit,contact/6,22,5,e.victim());
                }
            }
            case IMPACT,HULL_HIT -> {
                if(contact<0 || contact>=12) return;
                float t=contact/12, fade=(1-t)*(1-t);
                if(e.kind()==IMPACT) {
                    var normal=from.subtract(hit).normalize();
                    double radius=120*Math.sqrt(t);
                    ripple(hit.subtract(normal.scale(radius*radius/350)),normal,radius,10,ICE,fade);
                    flare(hit,32,ICE,fade);
                } else {
                    flare(hit,36,FIREBALL,fade);
                    fragments(hit,t,72,12,0);
                }
            }
            case SIEGE_BEAM -> {
                if(contact>=7) return;
                float fade=1-Math.max(0,contact)/7;
                Vec3 head=from.lerp(hit,Math.min(1,age/e.travel()));
                beam(from,head,31,0xff2516,fade);
                beam(from,head,13,0xffab36,fade);
                flare(from,74,FIREBALL,fade);
                flare(head,49,GOLD,fade);
            }
            case TORPEDO_HIT -> {
                if(age>=22) return;
                float t=age/22;
                flare(hit,100*(1-t),GOLD,1-t);
                ripple(hit,from.subtract(hit).normalize(),127*Math.sqrt(t),9,GOLD,1-t);
                fragments(hit,t,110,21,e.victim());
            }
            case BLAST,SHATTER -> {
                if(contact>=0) detonate(hit,contact,e.kind()==SHATTER,victim);
            }
            case BARRIER -> {
                if(age<17) {
                    float t=age/17;
                    ripple(hit,Y,300*Math.sqrt(t),21,ICE,1-t);
                    glow(hit,410,ICE,.54f*(1-t));
                }
            }
        }
    }

    /** A gathering red corona sits between the two prongs of the charging cruiser. */
    void charge(Vec3 muzzle,float time,float progress) {
        float power=Mth.clamp(progress,0,1);
        double radius=23+52*power*power;
        flare(muzzle,radius,0xff2d0d,.74f+.21f*Mth.sin(time*.65f));
        for(int i=0;i<8;i++) {
            float phase=Mth.frac(time*.045f+i*.125f);
            var dir=direction(i,8,0);
            var tip=muzzle.add(dir.scale(100*(1-phase)));
            streak(tip,tip.add(dir.scale(32)),5,FIREBALL,phase);
        }
    }

    /** Twin contrails split clear of the bow then converge on the moving reactor. */
    void volley(Vec3 origin,Vec3 hit,float progress) {
        if(progress<0) return;
        Vec3 course=hit.subtract(origin);
        double span=Math.min(150,course.length()*.18);
        Vec3 across=course.cross(Y).normalize().scale(span);
        for(int side=-1;side<=1;side+=2) {
            Vec3 arc=across.scale(side).add(0,span*.66,0);
            Vec3 head=path(origin,course,arc,progress);
            flare(head,Math.min(19,head.length()*.055),GOLD,1);
            for(int i=1;i<=12;i++) {
                float q=Math.max(0,progress-i*.025f);
                Vec3 tail=path(origin,course,arc,q);
                beam(tail,head,6*(1-i/16f),GOLD,1-i/13f);
                if(q==0) break;
                head=tail;
            }
        }
    }
    private static Vec3 path(Vec3 origin,Vec3 course,Vec3 arc,float t) {
        return origin.add(course.scale(t*(.55+.45*t))).add(arc.scale(4*t*(1-t)));
    }

    void burning(Contact c,Vec3 eye,float time) {
        Vec3 p=c.local(23,22,-72).subtract(eye);
        Vec3 aft=c.local(0,0,-1).subtract(c.pos());
        for(int i=0;i<7;i++) {
            float t=Mth.frac((time+c.id())*.055f+i/7f);
            Vec3 trail=p.add(aft.scale(109*t)).add(0,21*t,0);
            glow(trail,26+17*t,t<.35?FIREBALL:0x493740,1-t);
        }
        flare(p,17+5*Mth.sin(time),GOLD,.9f);
    }

    private void detonate(Vec3 p,float age,boolean capital,Contact ship) {
        float life=capital?58:22;
        if(age>=life) return;
        int seed=ship==null?0:ship.id();
        double scale=capital?(ship!=null && ship.kind()==FLAGSHIP?1.55:1):.22;
        if(capital && ship!=null) {
            // Walk secondary ruptures from bow to engine room before the core goes.
            for(int i=0;i<5;i++) {
                float t=(age-i*2)/16;
                if(t<0 || t>=1) continue;
                Vec3 pt=ship.local(i%2==0?26:-26,22,96-48*i).subtract(ship.pos()).add(p);
                flare(pt,scale*65,FIREBALL,1-t);
                fragments(pt,t,85*scale,8,seed+i);
            }
        }
        float t=(age-(capital?5:0))/(life-(capital?5:0));
        if(t<0) return;
        float fade=1-t;
        // A sharp core flash gives way to hot, expanding lobes, then cooling
        // ejecta. The shock front is a tilted disc in world space.
        double radius=scale*(31+135*Math.sqrt(t));
        if(t<.65f) {
            ripple(p,new Vec3(.1,1,.23).normalize(),scale*360*Math.sqrt(t),scale*15,GOLD,1-t/.65f);
        }
        if(t<.32f) flare(p,scale*218,WHITE,1-t/.32f);
        glow(p,radius*1.6,FIREBALL,fade*fade);
        int count=capital?28:10;
        for(int i=0;i<count;i++) {
            Vec3 normal=direction(i,count,seed);
            float drift=Mth.frac(i*.75488f+seed*.17f);
            Vec3 lobe=p.add(normal.scale(radius*(.33+.8*drift)));
            double size=radius*(.38+.6*(1-drift));
            float heat=Mth.clamp(1.25f-t*(1.5f+drift),0,1);
            glow(lobe,size,0x62241b,fade);
            glow(lobe,size*.84,FIREBALL,heat);
            glow(lobe,size*.54,GOLD,heat*heat);
            if(i%3!=0) glow(lobe,size*.29,WHITE,heat*heat);
        }
        fragments(p,t,scale*310,capital?52:16,seed);
    }

    // Approximately uniform directions with a stable angular offset per hull.
    private static Vec3 direction(int i,int count,int seed) {
        float y=2*(i+.5f)/count-1;
        float angle=i*2.39996f+seed*.85f;
        double spread=Math.sqrt(1-y*y);
        return new Vec3(Mth.cos(angle)*spread,y,Mth.sin(angle)*spread);
    }

    private void fragments(Vec3 p,float t,double radius,int count,int seed) {
        float fade=1-t;
        for(int i=0;i<count;i++) {
            Vec3 dir=direction(i,count,seed);
            double speed=radius*(.42+.58*Mth.frac(i*.38197f+seed*.071f));
            Vec3 tip=p.add(dir.scale(speed*(1-fade*fade)));
            Vec3 tail=tip.subtract(dir.scale(speed*Math.min(t,.31*fade)));
            double size=1.6+radius*.017;
            int rgb=i%4==0?FIREBALL:GOLD;
            streak(tail,tip,size,rgb,fade);
            glow(tip,size*1.5,rgb,fade);
        }
    }

    private void ripple(Vec3 p,Vec3 normal,double radius,double width,int rgb,float fade) {
        Vec3 tangent=normal.cross(Math.abs(normal.y)>.95?X:Y).normalize();
        Vec3 across=tangent.cross(normal);
        for(int i=0;i<48;i++) {
            float a=i*Mth.TWO_PI/48;
            Vec3 radial=tangent.scale(Mth.cos(a)).add(across.scale(Mth.sin(a)));
            quad(p.add(radial.scale(radius)),radial.cross(normal).scale(radius*.27),radial.scale(width),rgb,fade);
        }
    }

    // Sample the centre row of the glow so adjacent trail segments join.
    // Keep both edges on the segment and taper near the eye. Extending past
    // the muzzle would project enormous triangles through a Kite cockpit.
    private void beam(Vec3 a,Vec3 b,double width,int rgb,float fade) {
        Vec3 side=a.cross(b).normalize();
        Vec3 start=side.scale(Math.min(width,a.length()*.018));
        Vec3 end=side.scale(Math.min(width,b.length()*.018));
        ribbon(a,b,start.scale(2),end.scale(2),rgb,fade*.48f);
        ribbon(a,b,start,end,rgb,fade);
        ribbon(a,b,start.scale(.36),end.scale(.36),WHITE,fade);
    }
    private void ribbon(Vec3 a,Vec3 b,Vec3 start,Vec3 end,int rgb,float fade) {
        int alpha=(int)(255*fade);
        FleetScene.vertex(out,mat,a.subtract(start),0,.5f,rgb,alpha);
        FleetScene.vertex(out,mat,a.add(start),1,.5f,rgb,alpha);
        FleetScene.vertex(out,mat,b.add(end),1,.5f,rgb,alpha);
        FleetScene.vertex(out,mat,b.subtract(end),0,.5f,rgb,alpha);
    }
    private void streak(Vec3 a,Vec3 b,double width,int rgb,float fade) {
        Vec3 side=a.cross(b).normalize().scale(width);
        Vec3 center=a.lerp(b,.5),half=b.subtract(a).scale(.75);
        quad(center,side.scale(2),half,rgb,fade*.5f);
        quad(center,side,half,rgb,fade);
        quad(center,side.scale(.42),half,WHITE,fade);
    }
    private void flare(Vec3 p,double size,int rgb,float fade) {
        quad(p,right.scale(size*4),up.scale(size*.13),rgb,fade*.83f);
        glow(p,size*1.65,rgb,fade);
        glow(p,size*.55,WHITE,fade);
    }
    private void glow(Vec3 p,double size,int rgb,float fade) {
        quad(p,right.scale(size),up.scale(size),rgb,fade);
    }
    private void quad(Vec3 p,Vec3 x,Vec3 y,int rgb,float fade) {
        if(fade>.01f) FleetScene.quad(out,mat,p,x,y,rgb,(int)(255*fade));
    }
}
