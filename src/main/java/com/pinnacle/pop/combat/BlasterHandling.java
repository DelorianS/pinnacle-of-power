package com.pinnacle.pop.combat;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.item.BlasterItem;
import com.pinnacle.pop.item.BlasterItem.Profile;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.WeakHashMap;

/** Movement is sampled from actual travel. Client guard packets only express intent. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class BlasterHandling {
    private static final WeakHashMap<ServerPlayer,BlasterHandling> shooters=new WeakHashMap<>();
    private int until=-1;
    private Vec3 previous;
    private Profile profile;
    private float focus,travel;

    public static boolean scoped(ServerPlayer p) {
        var state=shooters.get(p);
        return state!=null && state.profile!=null && state.profile.sniper && state.focus>=1f;
    }

    public float focus() { return focus; }
    static void aim(ServerPlayer p,boolean held) {
        shooters.computeIfAbsent(p,k->new BlasterHandling()).until=held?p.tickCount+10:-1;
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (!(p.getMainHandItem().getItem() instanceof BlasterItem gun) || !p.isAlive()) {
            shooters.remove(p);
            return;
        }
        var state=shooters.computeIfAbsent(p,k->new BlasterHandling());
        state.update(p,gun,p.tickCount<state.until || gun.sniper && p.isShiftKeyDown());
    }

    public void update(Player p,BlasterItem gun,boolean aiming) {
        if (profile!=gun.profile) {
            profile=gun.profile;
            focus=travel=0;
            previous=null;
        }
        if (previous!=null) {
            float speed=(float)p.position().subtract(previous).horizontalDistance();
            travel=Math.max(Mth.clamp(speed*5,0,1),travel*.55f);
        }
        previous=p.position();
        boolean steady=aiming && !p.isSprinting() && BlasterItem.venting(p).isEmpty();
        focus=Mth.approach(focus,steady?1:0,steady?1f/(gun.sniper?8:gun.twoHanded?5:4):.33f);
    }

    // Recover between bursts. Tags travel with the weapon, so swapping slots cannot reset bloom.
    public static float bloom(ItemStack stack,long time) {
        var tag=stack.getTag();
        if (tag==null) return 0;
        return Mth.clamp((tag.getLong("PopSteadyAt")-time)/24f,0,1);
    }

    public float cone(Player p,ItemStack stack,Profile gun,boolean dual) {
        float raised=(profile==gun || dual)?focus:0;
        float hip=gun.sniper?4.8f:gun.twoHanded?1.85f:1.45f;
        float angle=Mth.lerp(raised,hip,gun.spread);
        if (dual) angle+=.8f;
        if (!p.onGround() && !p.isPassenger()) angle+=2.8f;
        else if (p.isSprinting()) angle+=2.1f;
        else {
            angle+=travel*(1.25f-.65f*raised);
            if (p.isShiftKeyDown()) angle*=.68f;
        }
        float drift=bloom(stack,p.level().getGameTime());
        angle+=drift*(dual?3.3f:2.1f)*(1-.5f*raised);
        return angle;
    }

    /** Sample a uniform disk in the plane perpendicular to the sight line. */
    public static Vec3 shot(ServerPlayer p,ItemStack stack,Profile gun,boolean dual) {
        var state=shooters.computeIfAbsent(p,k->new BlasterHandling());
        double radius=Math.tan(state.cone(p,stack,gun,dual)*Mth.DEG_TO_RAD)*Math.sqrt(p.getRandom().nextDouble());
        double phi=p.getRandom().nextDouble()*2*Math.PI;
        Vec3 forward=p.getLookAngle();
        Vec3 side=Vec3.directionFromRotation(0,p.getYRot()+90);
        Vec3 up=side.cross(forward);
        long now=p.level().getGameTime();
        int impulse=dual?9:gun.sniper?24:gun.twoHanded?12:gun.cadence+5;
        stack.getOrCreateTag().putLong("PopSteadyAt",now+Math.min(24,Math.round(bloom(stack,now)*24)+impulse));
        return forward.add(side.scale(radius*Math.cos(phi))).add(up.scale(radius*Math.sin(phi))).normalize();
    }
}
