package com.pinnacle.pop.racing;

import com.pinnacle.pop.util.Reward;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Credits;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;
import static com.pinnacle.pop.racing.Circuit.*;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class PodRacing {
    private static final String[] PARTS={"engine","steering","capacitor"};
    private static final String[] PILOTS={"Tavi Noll","Bex","Ruk Varo","Izo","Fenn"};
    private static final int[] PRIZES={500,325,220,140,100,75};
    private static final TicketType<ChunkPos> TICKET=TicketType.create("pop_circuit",Comparator.comparingLong(ChunkPos::toLong));
    private static final ChunkPos CENTER=new ChunkPos(new BlockPos(X,0,Z-17));
    private static Heat heat;

    private static int tier(ServerPlayer p,String part) {
        return Mth.clamp(PowerData.root(p).getInt("pod_"+part),0,3);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e) {
        for (String part : PARTS) {
            String key="pod_"+part;
            PowerData.root(e.getEntity()).putInt(key,PowerData.root(e.getOriginal()).getInt(key));
        }
    }
    private static void tell(ServerPlayer p,String text) {
        p.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.GOLD));
    }
    private static void link(ServerPlayer p,String text,String command) {
        p.sendSystemMessage(Component.literal(text).withStyle(s->s.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/pod "+command))));
    }
    private static int menu(ServerPlayer p) {
        tell(p,"Boonta Circuit  •  Mos Espa  X "+X+"  Z "+Z+"  •  "+Credits.get(p)+" cr");
        tell(p,"3 laps · free entry · 500 cr for first · 75 cr minimum for finishing");
        link(p,"[Join heat]","join");
        link(p,"[Leave heat]","leave");
        tell(p,"Engine adds speed, steering changes lanes faster, capacitor extends boosts.");
        for (String part: PARTS) {
            int t=tier(p,part);
            if (t==3) tell(p,part+"  III  MAX");
            else link(p,"[Upgrade "+part+"]  "+t+"/3  ·  "+price(t)+" cr","upgrade "+part);
        }
        return 1;
    }
    static int price(int tier) { return 250*(tier+1); }
    private static int upgrade(ServerPlayer p,String part) {
        if (heat!=null && heat.has(p)) { tell(p,"Leave your heat before changing parts."); return 0; }
        int t=tier(p,part);
        if (t==3 || !Credits.spend(p,price(t))) {
            tell(p,t==3 ? "Already fully upgraded." : "Insufficient credits.");
            return 0;
        }
        PowerData.root(p).putInt("pod_"+part,t+1);
        tell(p,"Installed "+part+" tier "+(t+1)+". Balance "+Credits.get(p)+" cr.");
        return 1;
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        var upgrades=Commands.literal("upgrade");
        for (String part : PARTS) upgrades.then(Commands.literal(part).executes(c->upgrade(c.getSource().getPlayerOrException(),part)));
        e.getDispatcher().register(Commands.literal("pod").executes(c->menu(c.getSource().getPlayerOrException()))
                .then(Commands.literal("join").executes(c->join(c.getSource().getPlayerOrException())))
                .then(Commands.literal("leave").executes(c->leave(c.getSource().getPlayerOrException())))
                .then(upgrades));
    }

    private static boolean nearby(ServerPlayer p) {
        return p.level().dimension().location().equals(TatooineTowns.WORLD)
                && Math.abs(p.getBlockX()-X)<=36 && Math.abs(p.getBlockZ()-Z)<=24;
    }
    @SubscribeEvent public static void stripe(PlayerInteractEvent.RightClickBlock e) {
        if (e.getEntity() instanceof ServerPlayer p && nearby(p) && e.getItemStack().isEmpty()
                && e.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND
                && Math.abs(e.getPos().getX()-X)<=1 && Math.abs(e.getPos().getZ()-Z)<=9) menu(p);
    }

    private static int join(ServerPlayer p) {
        if (!nearby(p) || p.isPassenger() || p.isSpectator() || !p.isAlive()) {
            tell(p,"Join on foot near the Mos Espa finish line at X "+X+", Z "+Z+"."); return 0;
        }
        if (heat!=null && (heat.time>=-60 || heat.entries.size()>=4 || heat.has(p))) {
            tell(p,"Already entered or grid closed. Try /pod after this heat."); return 0;
        }
        if (heat==null) {
            var level=p.serverLevel();
            int y=level.getChunkSource().getGenerator().getBaseHeight(X,TatooineTowns.LATITUDE,
                    net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,level,level.getChunkSource().randomState());
            if (!(level.getBlockState(new BlockPos(X,y-1,Z)).is(Blocks.WHITE_TERRACOTTA))
                    || Math.abs(p.getY()-y)>28) {
                tell(p,"No intact finish stripe here. Check the Mos Espa track."); return 0;
            }
            heat=new Heat(level,y);
        }
        heat.entries.add(p);
        for (ServerPlayer local : p.serverLevel().players()) if (nearby(local))
            link(local,p.getScoreboardName()+" joined  •  "+heat.entries.size()+"/4  [Join race]","join");
        tell(p,"Hold W to race, S to brake, A/D to steer. Hit cyan pads, avoid red. Shift retires.");
        return 1;
    }
    private static int leave(ServerPlayer p) {
        if (heat==null || !heat.has(p)) return 0;
        heat.retire(p);
        return 1;
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) leave(p);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e) {
        if (e.getLevel() instanceof ServerLevel && heat!=null && e.getLevel()==heat.level) { heat.close(); heat=null; }
    }
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel level)
                || !level.dimension().location().equals(TatooineTowns.WORLD)) return;
        if (heat!=null && heat.level==level && !heat.advance()) { heat.close(); heat=null; }
        if (level.getGameTime()%100==0 && heat==null)
            for (var p:level.players()) if (nearby(p) && !p.isPassenger())
                p.displayClientMessage(Component.literal("Boonta Circuit   •   /pod to race or upgrade").withStyle(ChatFormatting.AQUA),true);
    }

    private static final class Rider {
        final Pod pod;
        final ServerPlayer player;
        final Drive drive;
        final String name;
        final int slot;
        boolean finished;
        Rider(ServerLevel level, ServerPlayer p,int slot,int humans) {
            player=p;
            this.slot=slot;
            name=p==null ? PILOTS[slot-humans] : p.getScoreboardName();
            pod=new Pod(ModEntities.POD.get(),level);
            pod.color(slot);
            pod.setCustomName(Component.literal(name));
            pod.setCustomNameVisible(p==null);
            drive=new Drive((slot%3-1)*3.6, p==null ? 0 : tier(p,"engine"),
                    p==null ? 0 : tier(p,"steering"),p==null ? 0 : tier(p,"capacitor"));
            drive.distance=-5-(slot/3)*6;
        }
        void steer() {
            if (player!=null) drive.step(player.zza,player.xxa,1.24);
            else {
                // Faster pilots read more pads correctly, with occasional late changes.
                int gate=drive.gate;
                double goal=LANES[drive.target()];
                if ((gate*7+slot*3)%11<slot-1) goal=-goal;
                float turn=Mth.clamp((float)(goal-drive.lane),-1,1);
                drive.step(1,turn,1.30-.04*slot);
            }
        }
    }

    private static final class Heat {
        final ServerLevel level;
        final int y;
        final List<ServerPlayer> entries=new ArrayList<>();
        final List<Rider> grid=new ArrayList<>();
        int time=-300, places;
        final double[] lift=new double[(int)Math.ceil(LAP)];

        Heat(ServerLevel level,int y) {
            this.level=level;
            this.y=y;
            level.getChunkSource().addRegionTicket(TICKET,CENTER,7,CENTER);
        }
        boolean has(ServerPlayer p) { return entries.contains(p); }
        void retire(ServerPlayer p) {
            entries.remove(p);
            for (var r:grid) if (r.player==p) {
                r.finished=true;
                PowerData.setNoFallUntil(p,level.getGameTime()+100);
                r.pod.discard();
            }
            if (!p.isRemoved()) tell(p,"Retired from the heat.");
        }
        void close() {
            for (var r:grid) r.pod.discard();
            level.getChunkSource().removeRegionTicket(TICKET,CENTER,7,CENTER);
        }
        Vec3 location(Rider r) {
            var pt=point(r.drive.distance,r.drive.lane);
            double u=((r.drive.distance+LAP)%LAP)*lift.length/LAP;
            int i=(int)u;
            return pt.world(y+.32+Mth.lerp(u-i,lift[i],lift[(i+1)%lift.length]));
        }

        // Probe once per grid. Nearby chunks can decorate the course with rock after town generation.
        // Build gentle ramps over obstacles without cutting anything out of an existing save.
        void profile() {
            var pos=new BlockPos.MutableBlockPos();
            for (int i=0;i<lift.length;i++) {
                for (int lane=-6;lane<=6;lane++) {
                    var pt=point(i*LAP/lift.length,lane);
                    int x=X+(int)Math.round(pt.x()), z=Z+(int)Math.round(pt.z());
                    int top=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,x,z);
                    // The two gate lintels and flags sit well above the racing line.
                    if (Math.abs(Math.abs(x-X)-44)<=2 && Math.abs(z-Z)<=7) {
                        top=y;
                        for (int h=0;h<6;h++) if (!level.getBlockState(pos.set(x,y+h,z)).isAir()) top=y+h+1;
                    }
                    lift[i]=Math.max(lift[i],Math.min(24,top-y));
                }
            }
            for (int dir:new int[]{1,-1}) for (int k=0;k<2*lift.length;k++) {
                int i=Math.floorMod(dir*k,lift.length);
                lift[i]=Math.max(lift[i],lift[Math.floorMod(i-dir,lift.length)]-.48);
            }
        }
        boolean start() {
            profile();
            for (int i=0;i<6;i++) {
                var p=i<entries.size() ? entries.get(i) : null;
                var r=new Rider(level,p,i,entries.size());
                grid.add(r);
                var at=location(r);
                r.pod.moveTo(at.x,at.y,at.z,-90,0);
                if (!level.addFreshEntity(r.pod)) return false;
                if (p!=null) {
                    p.teleportTo(level,at.x,at.y,at.z,-90,5);
                    if (!p.startRiding(r.pod,true)) return false;
                }
            }
            return true;
        }
        boolean advance() {
            time++;
            for (var p:List.copyOf(entries)) {
                if (p.isRemoved() || p.isSpectator() || !p.isAlive() || p.level()!=level
                        || (time<=-60 && (!nearby(p) || p.isPassenger()))) retire(p);
            }
            if (entries.isEmpty()) return false;
            if (time==-60 && !start()) return false;
            if (time<=0 && time%20==0) {
                for (var p:entries) {
                    p.displayClientMessage(Component.literal(time==0 ? "GO!" : time<-60 ?
                            "Grid locks in "+(-time/20-3)+"s   •   "+entries.size()+" pilots" :
                            "Hold W   •   "+(-time/20)).withStyle(ChatFormatting.YELLOW),true);
                    if (time>=-60) p.playNotifySound(SoundEvents.NOTE_BLOCK_PLING.value(),SoundSource.PLAYERS,1,time==0 ? 2 : 1);
                }
            }
            if (time<=0) return true;
            if (time>2400) {
                for (var p:entries) tell(p,"Time limit reached. No finish recorded.");
                return false;
            }
            List<Rider> crossed=new ArrayList<>();
            for (var r:grid) {
                if (r.finished) continue;
                if (r.player!=null && r.player.getVehicle()!=r.pod) { retire(r.player); continue; }
                r.steer();
                Drive d=r.drive;
                Vec3 at=location(r);
                r.pod.setPos(at);
                r.pod.setYRot(point(d.distance,d.lane).yaw());
                r.pod.boost(d.boost>0);
                if (d.distance>=LAP*LAPS) crossed.add(r);
            }
            crossed.sort(Comparator.comparingDouble(r->(LAP*LAPS-r.drive.distance)/r.drive.speed));
            for (var r:crossed) {
                r.finished=true;
                int prize=PRIZES[places++];
                for (var p:entries) tell(p,"#"+places+"  "+r.name+"  •  "+(time/20.0)+" s");
                if (r.player!=null) {
                    entries.remove(r.player);
                    int paid=Credits.add(r.player,prize);
                    com.pinnacle.pop.quest.Quests.record(r.player,com.pinnacle.pop.quest.Deed.POD_RACE);
                    r.player.sendSystemMessage(Reward.link(Reward.VICTORY.line("Finish #"+places,
                            Reward.paid(paid).append("  [Tune pod]")), "/pod", "Tune your pod"));
                    r.player.stopRiding();
                    r.player.teleportTo(level,X+.5,y+1,Z+9.5,180,0);
                }
                r.pod.discard();
            }
            if (time%3==0) for (var r:grid) if (r.player!=null && !r.finished) {
                var d=r.drive;
                int rank=places+1;
                for (var other:grid) if (!other.finished && other.drive.distance>d.distance) rank++;
                String hint=d.gate>=PADS.length*LAPS ? "FINISH" : (LANES[d.target()]>0 ? "◀ LEFT " : "RIGHT ▶ ")+(int)d.ahead()+"m";
                String effect=d.drag>0 ? "§cDRAG" : d.boost>0 ? "§bBOOST" : Math.abs(d.lane)>4.95 ? "§cEDGE" : "§f"+(int)(72*d.speed)+" km/h";
                r.player.displayClientMessage(Component.literal("§6P"+rank+"/6   §fLap "+(1+(int)(d.distance/LAP))+"/3   "+effect+"   §b"+hint+"   §7"+(time/20)+"s"),true);
            }
            return !entries.isEmpty();
        }
    }
    private PodRacing() {}
}
