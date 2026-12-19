package com.pinnacle.pop.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderPlayerEvent;
import org.joml.Quaternionf;

import java.util.WeakHashMap;

/** Rotate around the hips, independent of the view and the active Epic Fight animation layer. */
public final class WallFlip {
    private record Spin(int tick, Vec3 axis, int duration, boolean low) {
        float phase(Player p,float partial) { return (p.tickCount-tick+partial)/duration; }
    }
    private static final WeakHashMap<Player, Spin> spins = new WeakHashMap<>();

    public static void start(Player player) {
        Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
        spins.put(player, new Spin(player.tickCount, forward.cross(new Vec3(0, 1, 0)),12,false));
    }

    public static void step(Player player,int kind,double x,double z) {
        Vec3 axis = kind==2 ? new Vec3(0,1,0) : new Vec3(z,0,-x);
        spins.put(player,new Spin(player.tickCount,axis,kind==0 ? 12 : kind==1 ? 8 : 7,kind==1));
    }

    private static float drop(Player player,float partial) {
        Spin spin=spins.get(player);
        if (spin==null || !spin.low) return 0;
        float t=spin.phase(player,partial);
        return t<=0 || t>=1 ? 0 : .36f*(float)Math.pow(Math.sin(t*Math.PI),2);
    }

    // Wrist sampling, late robe batches and the player renderer share the same pivot.
    public static Vec3 tip(Player player,float partial,Vec3 point) {
        if (point==null) return null;
        var q=rotation(player,partial);
        if (q==null) return point;
        Vec3 center=player.getPosition(partial).add(0,pivot(player),0);
        var rotated=q.transform(point.subtract(center).toVector3f());
        return center.add(rotated.x,rotated.y-drop(player,partial),rotated.z);
    }

    static void render(RenderPlayerEvent.Pre event) {
        var player = event.getEntity();
        var rotation = rotation(player, event.getPartialTick());
        if (rotation == null) return;
        var pose = event.getPoseStack();
        double pivot = pivot(player);
        pose.translate(0, pivot-drop(player,event.getPartialTick()), 0);
        pose.mulPose(rotation);
        pose.translate(0, -pivot, 0);
    }

    private static float pivot(Player player) { return player.getBbHeight() * .53f; }

    // The robe is batched after entities, with its vertices already relative to the camera.
    static org.joml.Matrix4f robeMatrix(Player player, float partial, Vec3 origin, org.joml.Matrix4f view) {
        var rotation = rotation(player, partial);
        if (rotation == null) return view;
        return new org.joml.Matrix4f(view).translate(0,-drop(player,partial),0).rotateAround(rotation, (float)origin.x,
                (float)origin.y + pivot(player), (float)origin.z);
    }

    private static Quaternionf rotation(Player player, float partial) {
        Spin spin = spins.get(player);
        if (spin == null) return null;
        float t = spin.phase(player,partial);
        if (t >= 1 || t < 0 || player.isPassenger() || !player.isAlive()) {
            spins.remove(player);
            return null;
        }
        var mc = Minecraft.getInstance();
        if (player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) return null;
        if (mc.screen != null && (partial == 0 || partial == 1)) return null;
        float angle = (float)(Math.PI * 2 * t * t * (3 - 2 * t));
        return new Quaternionf().rotationAxis(angle, (float)spin.axis.x, (float)spin.axis.y, (float)spin.axis.z);
    }

    private WallFlip() {}
}
