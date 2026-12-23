package com.pinnacle.pop.holonet;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.geonosis.Geonosis;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.mandalore.Mandalore;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.space.PortMarkets;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class Dockwire {
    enum Port {
        TATOOINE(TatooineTowns.WORLD,"Tatooine","Vaporator coils"),
        CORUSCANT(Coruscant.CITY,"Coruscant","Transit relays"),
        NABOO(Naboo.WORLD,"Naboo","Theed silks"),
        BESPIN(Bespin.WORLD,"Bespin","Tibanna cells"),
        GEONOSIS(Geonosis.WORLD,"Geonosis","Foundry dies"),
        KESSEL(Kessel.WORLD,"Kessel","Scrubber filters"),
        MANDALORE(Mandalore.WORLD,"Mandalore","Dome seals"),
        ILUM(TrialGenerator.ILUM,"Ilum","Glacier cores");

        final ResourceLocation world;
        final String title,goods;
        Port(ResourceLocation world,String title,String goods) {
            this.world=world;this.title=title;this.goods=goods;
        }
        static Port here(Level l) {
            for (Port port:values()) if (port.world.equals(l.dimension().location())) return port;
            return null;
        }
        static Port read(String key) {
            for (Port port:values()) if (port.name().equals(key)) return port;
            return null;
        }
        PortMarkets.Port market() { return PortMarkets.port(world); }
        BlockPos anchor(ServerLevel l) { return PortMarkets.anchor(l,market()); }
        String address() {
            var pos=market().landing();
            return market().name()+" (X "+pos.getX()+", Z "+pos.getZ()+")";
        }
    }
    static CompoundTag data(ServerPlayer p) {
        var root=PowerData.root(p);
        if (!root.contains("dockwire",10)) root.put("dockwire",new CompoundTag());
        return root.getCompound("dockwire");
    }
    public static int jobs(ServerPlayer p) { return data(p).getInt("jobs"); }
    public static int runs(ServerPlayer p) { return data(p).getInt("runs"); }
    public static int echoes(ServerPlayer p) { return Integer.bitCount(data(p).getInt("fragments")&7); }
    public static int decision(ServerPlayer p) { return data(p).getInt("outcome"); }

    static long day(ServerPlayer p) { return p.server.overworld().getGameTime()/24000; }
    static boolean available(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isPassenger() && !(p instanceof FakePlayer) && !Police.detained(p);
    }
    static boolean atDock(ServerPlayer p,Port port) {
        if (port==null || !port.world.equals(p.level().dimension().location())) return false;
        var pos=port.market().landing();
        return Math.abs(p.getX()-pos.getX())<18 && Math.abs(p.getZ()-pos.getZ())<18
                && Math.abs(p.getY()-port.anchor(p.serverLevel()).getY())<7 && available(p);
    }
    static void message(ServerPlayer p,String text) {
        p.sendSystemMessage(Component.literal("§6Dockwire  §r"+text));
    }
    static void tip(ServerPlayer p,String text) { p.displayClientMessage(Component.literal("§b"+text),true); }

    static HoloFeed.Card card(ServerPlayer p) {
        var port=Port.here(p.level());
        var cargo=Manifest.cargo(p);
        String summary=port==null?"Listen for the next signal.":PortWork.schedule(p.serverLevel());
        if (cargo!=null) summary+="\nDeliver "+cargo.from().goods+" to "+cargo.to().title+".";
        else if (port!=null) summary+="\n"+port.address();
        return new HoloFeed.Card("DOCKWIRE",port==null || PortWork.paid(p,port)?"The Quiet Manifest":PortWork.job(p,port).title,
                summary+"\n/dockwire  •  "+echoes(p)+"/3 echoes");
    }

    @SubscribeEvent public static void clone(PlayerEvent.Clone event) {
        var old=PowerData.root(event.getOriginal());
        if (old.contains("dockwire",10)) PowerData.root(event.getEntity()).put("dockwire",old.getCompound("dockwire").copy());
    }
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) reset(p);
    }
    @SubscribeEvent public static void change(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) reset(p);
    }
    private static void reset(ServerPlayer p) {
        DockMenu.clear(p);
        EchoTrail.reset(p);
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        var port=Port.here(p.level());
        if (port==null || !available(p)) return;
        if (p.tickCount%10==0) Shipmates.tick(p);
        PortWork.tick(p,port);
        EchoTrail.tick(p,port);
    }
    @SubscribeEvent public static void command(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("dockwire").executes(ctx->{
            var p=ctx.getSource().getPlayerOrException();
            if (available(p)) DockMenu.open(p);
            else message(p,"Open the channel on foot when you are free.");
            return 1;
        }));
    }
    public static boolean choose(ServerPlayer p,int token,int index) { return DockMenu.choose(p,token,index); }

    @SubscribeEvent public static void talk(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(event.getTarget() instanceof Inhabitant actor)
                || !(actor.getTags().contains(PortWork.WORKER) || actor.getTags().contains(Shipmates.TAG))) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand()!=InteractionHand.MAIN_HAND || !available(p) || !actor.isAlive()
                || actor.distanceToSqr(p)>25 || !p.hasLineOfSight(actor)) return;
        var port=Port.here(p.level());
        if (actor.getTags().contains(Shipmates.TAG)) {
            if (actor!=Shipmates.actor(p)) { message(p,"That crew member is on another ship’s roster.");return; }
            DockMenu.crew(p);
        } else {
            int role=actor.getPersistentData().getInt("role");
            if (!atDock(p,port) || role<0 || role>2 || !actor.getUUID().equals(PortWork.id(port,role))) return;
            String line=PortWork.working(p,port) && PortWork.job(p,port)==PortWork.Job.CIPHER && !PortWork.ready(p,port)
                    ? PortWork.interview(p,port,role) : PortWork.name(port,role)+"  /  "+PortWork.schedule(p.serverLevel());
            DockMenu.job(p,line);
        }
        actor.getNavigation().stop();
        actor.getLookControl().setLookAt(p,50,40);
        actor.getPersistentData().putLong("talkUntil",actor.level().getGameTime()+65);
        actor.speakToVisitor();
    }
    private Dockwire() {}
}
