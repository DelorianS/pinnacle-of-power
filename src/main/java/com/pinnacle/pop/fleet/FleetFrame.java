package com.pinnacle.pop.fleet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Immutable telemetry in actual orbital block coordinates. Slot numbers survive docking and saves. */
public record FleetFrame(int time, int wave, int phase, int seat, int target, int shield, int heat,
                         int boost, int drive, int doors, boolean launching, int order, boolean providence,
                         Ordnance ordnance, List<Contact> ships, List<Flash> flashes) {
    public static final int FLAGSHIP=0, INTERCEPTOR=1, CRUISER=2, DRONE=3, ESCORT=4;
    public static final int READY=0, ACTIVE=1, REFORM=2, WON=3, LOST=4;
    public static final int GUN=1, RED=2, BLUE=3, BLAST=4, SHATTER=5, BARRIER=6, LIFT=7, IMPACT=8;
    public static final int HULL_HIT=9, TORPEDO_LAUNCH=10, TORPEDO_HIT=11, SIEGE_BEAM=12;
    public static final int LOCK_TICKS=50, FLIGHT_TICKS=20, SIEGE_TICKS=120;
    public static final int FORWARD=1, BACK=2, LEFT=4, RIGHT=8, UP=16, DOWN=32, PORT=64, STARBOARD=128, FIRE=256, AFTERBURNER=512;
    public static final int ENGAGE=1, WING=2, CYCLE=4, SURGE=8, EXIT=16, ORDER=32;
    public static final int SCREEN=0, FOCUS=1, FLANK=2;

    public static boolean hostile(int kind) {
        return kind==CRUISER || kind==DRONE;
    }
    public static boolean inRange(Contact source,Contact mark) {
        var bearing=mark.pos.subtract(source.pos);
        if(source.kind==FLAGSHIP) return bearing.lengthSqr()<=2300*2300;
        return bearing.lengthSqr()<=1050*1050 &&
                Vec3.directionFromRotation(source.pitch,source.yaw).dot(bearing.normalize())>=.65;
    }
    public static String orderName(int order) {
        return switch(order) {
            case FOCUS -> "FOCUS FIRE";
            case FLANK -> "FLANK";
            default -> "SCREEN";
        };
    }

    public record Contact(int id,int kind,Vec3 pos,float yaw,float pitch,float bank,float speed,int health) {
        public Vec3 local(double x,double y,double z) {
            return new Vec3(x,y,z).zRot((float)-Math.toRadians(bank))
                    .xRot((float)-Math.toRadians(pitch)).yRot((float)-Math.toRadians(yaw)).add(pos);
        }
    }
    // A volley belongs to its original target even if the captain switches locks.
    // Include the launch point so a spectator joining mid-flight can see the same arc.
    public record Ordnance(int lock,int torpedo,int flight,Vec3 origin,int siege,int windup) {}

    public record Flash(int kind,Vec3 from,Vec3 to,int victim) {
        public float travel() {
            return from.equals(to) ? 0 : Mth.clamp((float)from.distanceTo(to)/120,3,11);
        }
    }
    public Contact find(int id) {
        for(var s:ships) if(s.id==id) return s;
        return null;
    }

    public void write(FriendlyByteBuf b) {
        b.writeInt(time).writeByte(wave).writeByte(phase).writeByte(seat).writeByte(target)
                .writeShort(shield).writeByte(heat).writeShort(boost).writeShort(drive).writeByte(doors).writeBoolean(launching).writeByte(order).writeBoolean(providence);
        Vec3 center=ships.get(0).pos;
        b.writeDouble(center.x).writeDouble(center.y).writeDouble(center.z);
        b.writeByte(ordnance.lock).writeByte(ordnance.torpedo).writeByte(ordnance.flight)
                .writeByte(ordnance.siege).writeByte(ordnance.windup);
        if(ordnance.flight>0) relative(b,ordnance.origin,center);
        b.writeByte(ships.size());
        for(var s:ships) {
            b.writeByte(s.id).writeByte(s.kind);
            relative(b,s.pos,center);
            b.writeShort((int)(s.yaw*64)).writeShort((int)(s.pitch*64)).writeShort((int)(s.bank*64))
                    .writeShort((int)(s.speed*256)).writeShort(s.health);
        }
        b.writeByte(flashes.size());
        for(var e:flashes) {
            b.writeByte(e.kind).writeByte(e.victim);
            relative(b,e.from,center);
            relative(b,e.to,center);
        }
    }
    private static void relative(FriendlyByteBuf b,Vec3 v,Vec3 c) {
        b.writeFloat((float)(v.x-c.x)).writeFloat((float)(v.y-c.y)).writeFloat((float)(v.z-c.z));
    }
    private static Vec3 point(FriendlyByteBuf b,Vec3 c) {
        return c.add(b.readFloat(),b.readFloat(),b.readFloat());
    }
    public static FleetFrame read(FriendlyByteBuf b) {
        int t=b.readInt(),wave=b.readByte(),phase=b.readByte(),seat=b.readByte(),target=b.readByte();
        int shield=b.readShort(),heat=b.readByte(),boost=b.readShort(),drive=b.readUnsignedShort(),doors=b.readByte();
        boolean wing=b.readBoolean();
        int order=b.readUnsignedByte();
        boolean providence=b.readBoolean();
        var center=new Vec3(b.readDouble(),b.readDouble(),b.readDouble());
        int lock=b.readUnsignedByte(),torpedo=b.readByte(),flight=b.readUnsignedByte();
        int siege=b.readByte(),windup=b.readUnsignedByte();
        var ordnance=new Ordnance(lock,torpedo,flight,flight>0?point(b,center):Vec3.ZERO,siege,windup);
        var ships=new java.util.ArrayList<Contact>();
        for(int n=b.readUnsignedByte();n>0;n--)
            ships.add(new Contact(b.readUnsignedByte(),b.readByte(),point(b,center),b.readShort()/64f,
                    b.readShort()/64f,b.readShort()/64f,b.readShort()/256f,b.readShort()));
        var events=new java.util.ArrayList<Flash>();
        for(int n=b.readUnsignedByte();n>0;n--) {
            int kind=b.readByte(),victim=b.readByte();
            events.add(new Flash(kind,point(b,center),point(b,center),victim));
        }
        return new FleetFrame(t,wave,phase,seat,target,shield,heat,boost,drive,doors,wing,order,providence,ordnance,List.copyOf(ships),List.copyOf(events));
    }
}
