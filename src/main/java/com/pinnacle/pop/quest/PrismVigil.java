package com.pinnacle.pop.quest;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.wish.Wishes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.WeakHashMap;

/** The four existing star seals in TemplePlan. Only completed stops survive leaving a star. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class PrismVigil {
    static final Place SOUTH=Place.at(Coruscant.CITY,"Coruscant","South star",192,12);
    private static final Place[] STARS={
            Place.at(Coruscant.CITY,"Coruscant","East star",204,0),
            Place.at(Coruscant.CITY,"Coruscant","North star",192,-12),
            Place.at(Coruscant.CITY,"Coruscant","West star",180,0), SOUTH};
    private static final WeakHashMap<ServerPlayer,Integer> holding=new WeakHashMap<>();

    static Place star(int i) { return STARS[Math.min(i,STARS.length-1)]; }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase==TickEvent.Phase.END && e.player instanceof ServerPlayer p) meditate(p);
    }

    static void meditate(ServerPlayer p) {
        if (!Wishes.atCrystal(p) || Wishes.performing(p.serverLevel())) { holding.remove(p); return; }
        boolean first=Quests.status(p,Quest.QUIET_LIGHT)==Quests.Status.ACTIVE;
        if (!first && Quests.status(p,Quest.FOUR_REFLECTIONS)!=Quests.Status.ACTIVE) {
            holding.remove(p);
            return;
        }
        Place target=first ? SOUTH : star(Quests.progress(p,Quest.FOUR_REFLECTIONS));
        Vec3 at=new Vec3(target.x()+.5,85,target.z()+.5);
        if (at.distanceToSqr(p.position())>2.25 || p.isPassenger()) {
            holding.remove(p);
            if (first && p.tickCount%180==0 && !p.isShiftKeyDown())
                p.displayClientMessage(Component.literal("The Prism Vigil   •   Kneel on the south star   192, 85, 12   •   /quests wishes"),true);
            return;
        }
        var aim=Vec3.atCenterOf(Wishes.TIP).subtract(p.getEyePosition()).normalize();
        if (!p.isShiftKeyDown() || p.getLookAngle().dot(aim)<.91) {
            holding.remove(p);
            if (p.tickCount%30==0) p.displayClientMessage(Component.literal("Look at the crystal tip and hold Sneak"),true);
            return;
        }
        int need=first ? 60 : 30;
        int n=holding.merge(p,1,Integer::sum);
        if (n%3==0) {
            double a=n*Math.PI*4/need;
            p.serverLevel().sendParticles(ParticleTypes.END_ROD,at.x+Math.sin(a),85.1+n*1.5/need,at.z+Math.cos(a),1,0,0,0,0);
            p.displayClientMessage(Component.literal(target.site()+"  •  "+n*100/need+"%"),true);
        }
        if (n<need) return;
        holding.remove(p);
        Quests.record(p,first ? Deed.PRISM_FOCUS : Deed.PRISM_STAR);
        p.level().playSound(null,p.blockPosition(),SoundEvents.AMETHYST_BLOCK_RESONATE,SoundSource.BLOCKS,.8f,1.3f);
        int next=Quests.progress(p,Quest.FOUR_REFLECTIONS);
        p.displayClientMessage(Component.literal(next<4 ? "Next  •  "+star(next).site()+"  "+star(next).x()+", "+star(next).z()
                : "Four stars awake  •  Claim your wish in /quests"),true);
    }
}
