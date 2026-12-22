package com.pinnacle.pop.client;

import com.pinnacle.pop.entity.ReturningSaber;
import com.pinnacle.pop.item.SaberBelt;
import com.pinnacle.pop.item.SaberBelt.Hilt;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.WeakHashMap;

/** One reversible clock for shoulder, palm, belt and weapon. Never changes equipment. */
@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class SaberDraw {
    private static final WeakHashMap<Player,State> states=new WeakHashMap<>();
    private static final class State {
        SaberBelt belt;
        Hilt hand;
        Motion motion;
        Motion queued;
        boolean lit;
    }

    record Motion(Hilt hilt, boolean second, boolean drawing, boolean lit, int start) {
        float phase(Player p,float f) {
            float elapsed=p.tickCount-start+f;
            return drawing ? elapsed : 13-elapsed;
        }
    }

    static int dominant(Player p) { return p.getMainArm()==HumanoidArm.RIGHT?1:-1; }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if(!event.side.isClient() || event.phase!=TickEvent.Phase.END) return;
        if(event.player!=Minecraft.getInstance().player) update(event.player);
    }

    // Number keys and scrolling can change the selected stack after the player's tick.
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST) public static void local(TickEvent.ClientTickEvent event) {
        var p=Minecraft.getInstance().player;
        if(event.phase==TickEvent.Phase.END && p!=null) update(p);
    }

    private static void update(Player p) {
        State s=states.computeIfAbsent(p,k->new State());
        var stack=p.getMainHandItem();
        Hilt hand=stack.getItem() instanceof SaberItem saber && !ReturningSaber.away(stack)
                ? new Hilt(saber.design,saber.form==SaberForm.MERIDIAN,SaberStyle.read(stack)) : null;
        var belt=RobeScreen.belt(p);
        if(s.belt!=null && hand!=null && s.hand!=null && !hand.equals(s.hand)
                && (hand.equals(s.belt.first()) || hand.equals(s.belt.second()))
                && (s.hand.equals(belt.first()) || s.hand.equals(belt.second()))) {
            // A direct hotbar swap first returns the outgoing weapon to its new slot.
            s.motion=new Motion(s.hand,s.hand.equals(belt.second()),false,s.lit,p.tickCount);
            s.queued=new Motion(hand,hand.equals(s.belt.second()),true,SaberItem.lit(stack),p.tickCount+13);
        } else if(s.belt!=null && (s.hand==null)!=(hand==null)) {
            s.queued=null;
            boolean drawing=hand!=null;
            Hilt h=drawing?hand:s.hand;
            var source=drawing?s.belt:belt;
            boolean second=h.equals(source.second()) && (!h.equals(source.first()) ||
                    h.equals((drawing?belt:s.belt).first()));
            var old=s.motion;
            s.motion=null;
            if(second || h.equals(source.first())) {
                int start=p.tickCount;
                if(old!=null && old.hilt.equals(h) && old.second==second) {
                    int phase=Mth.clamp((int)old.phase(p,0),0,13);
                    start-=drawing?phase:13-phase;
                }
                s.motion=new Motion(h,second,drawing,drawing?SaberItem.lit(stack):s.lit,start);
            }
        }
        if(s.queued!=null && p.tickCount>=s.queued.start) {
            s.motion=s.queued;
            s.queued=null;
        }
        s.lit=SaberItem.lit(stack);
        s.hand=hand;
        s.belt=belt;
        if(s.motion!=null) {
            var m=s.motion;
            if(p.tickCount-m.start>=13 || !eligible(p)
                    || (m.drawing?!m.hilt.equals(hand):!m.hilt.equals(m.second?belt.second():belt.first())))
                s.motion=s.queued=null;
        }
    }

    private static boolean eligible(Player p) {
        return p.isAlive() && !p.swinging && !p.isUsingItem() && !p.isSwimming() && !p.isFallFlying()
                && !p.isSleeping() && !p.isPassenger() && !p.isSpectator() && p.hurtTime==0
                && !com.pinnacle.pop.client.fx.ForceVisuals.isChoked(p.getId());
    }

    static float ease(float t) {
        t=Mth.clamp(t,0,1);
        return t*t*(3-2*t);
    }

    record Pose(Hilt hilt, boolean second, int side, boolean lit, boolean drawing, float phase, float weight, float lift) {
        float pass() { return second?ease((phase-6)/3):0; }
        float pitch() { return -.18f-(1.01f-.39f*pass())*lift; }
        float roll() { return Mth.lerp(pass(),outward(),-.78f); }
        float x() { return side*(.35f+.56f*Mth.cos(pitch())*Mth.sin(roll())); }
        float y() { return .61f-.56f*Mth.cos(pitch())*Mth.cos(roll()); }
        float z() { return .56f*Mth.sin(pitch()); }
        float outward() { return .05f+.18f*Mth.sin(lift*Mth.PI)+.18f*Mth.sin(Math.min(phase,4)*Mth.PI/4); }
        float blade() { return lit?ease((phase-7)/3):0; }
        boolean carrying() { return !drawing || phase<10; }
    }

    static SaberBelt visibleBelt(Player p,SaberBelt belt) {
        var s=states.get(p);
        if(s==null || s.queued==null) return belt;
        var next=s.queued;
        return next.second ? new SaberBelt(belt.first(),next.hilt) : new SaberBelt(next.hilt,belt.second());
    }

    static Pose pose(Player p,float partial) {
        var s=states.get(p);
        if(s==null || s.motion==null || !eligible(p)) return null;
        var m=s.motion;
        float t=m.phase(p,partial);
        int side=dominant(p)*(m.second?-1:1);
        return new Pose(m.hilt,m.second,side,m.lit,m.drawing,t,ease(t/4)*ease((13-t)/3),ease((t-5)/5));
    }

    public static void vanilla(Player p,HumanoidModel<?> model,float f) {
        var a=pose(p,f);
        if(a==null) return;
        var arm=a.side>0?model.rightArm:model.leftArm;
        arm.xRot=Mth.lerp(a.weight,arm.xRot,a.pitch());
        arm.yRot=Mth.lerp(a.weight,arm.yRot,0);
        arm.zRot=Mth.lerp(a.weight,arm.zRot,a.side*a.roll());
        if(a.second) {
            var other=a.side>0?model.leftArm:model.rightArm;
            float weight=a.weight*a.pass();
            other.xRot=Mth.lerp(weight,other.xRot,a.pitch());
            other.yRot=Mth.lerp(weight,other.yRot,0);
            other.zRot=Mth.lerp(weight,other.zRot,-a.side*a.roll());
        }
        model.head.xRot+=.23f*a.weight*(1-a.lift);
        model.head.yRot-=a.side*.14f*a.weight*(1-a.lift);
        model.hat.copyFrom(model.head);
    }

    public static boolean replacesHand(Player p) {
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.player.distanceToSqr(p)>4096 || mc.screen!=null
                || mc.getCameraEntity()==p && mc.options.getCameraType().isFirstPerson()) return false;
        var a=pose(p,mc.getFrameTime());
        return a!=null && a.carrying();
    }

    @SubscribeEvent public static void firstPerson(RenderHandEvent event) {
        var p=Minecraft.getInstance().player;
        if(p==null || event.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND) return;
        var a=pose(p,event.getPartialTick());
        if(a==null) return;
        if(!a.carrying()) return;
        // The vanilla hand renderer keeps the previous stack for a few frames.
        // Draw the captured hilt instead, inside an isolated camera-space transform.
        event.setCanceled(true);
        if(a.lift<=0) return;
        float down=1-a.lift;
        var ps=event.getPoseStack();
        var h=a.hilt;
        ps.pushPose();
        ps.translate(dominant(p)*(.34+.14*down),-.32-.63*down,-.67+.12*down);
        ps.mulPose(com.mojang.math.Axis.ZP.rotation(.36f*a.side*down));
        ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-30));
        ps.scale(.7f,.7f,.7f);
        SaberRenderer.renderSaber(ps,event.getMultiBufferSource(),h.design(),h.style(),
                p.tickCount+event.getPartialTick(),1,a.blade(),0,h.meridian(),event.getPackedLight());
        ps.popPose();
    }
}
