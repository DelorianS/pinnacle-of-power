package com.pinnacle.pop.client;

import com.pinnacle.pop.fleet.FleetCommand;
import static com.pinnacle.pop.fleet.FleetFrame.*;
import com.pinnacle.pop.fleet.FleetFrame.Contact;
import com.pinnacle.pop.net.FleetPacket.View;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.util.Locale;

/** The walkable deck is in a separate dimension. Project the berth's orbit through the bridge. */
final class DeckView {
    private static FleetScene sky=new FleetScene();
    private static BlockPos origin;
    private static ResourceLocation surface;
    private static Contact carrier;
    private static String location, telemetry, destination;
    private static int charge;
    private static float lastMotion=-100;

    static void clear() {
        origin=null;
        surface=null;
        charge=0;
        lastMotion=-100;
        sky=new FleetScene();
        BridgeFeedback.reset();
        ObservationGlass.release();
    }

    static boolean inFlight() {
        return origin!=null && (FleetScreen.clock()-lastMotion<6 || Minecraft.getInstance().screen instanceof FleetScreen);
    }

    static boolean providence() { return sky.frame!=null && sky.frame.providence(); }
    static String designation() { return providence() ? "PROVIDENCE" : "VENATOR"; }

    static FleetScene scene() { return sky; }

    static String name(ResourceLocation id) {
        return id.equals(Galaxy.HOME) ? "EARTH" : GalaxyScreen.name("planet",id).getString().toUpperCase(Locale.ROOT);
    }

    static String position(Contact ship) {
        var p=ship.pos();
        int heading=Math.floorMod(Math.round(ship.yaw())+180,360);
        return "X "+Mth.floor(p.x)+"   Y "+Mth.floor(p.y)+"   Z "+Mth.floor(p.z)+"    HDG "+heading+"\u00b0";
    }

    static void receive(View view) {
        var berth=BlockPos.of(view.berth());
        float now=FleetScreen.clock();
        if(!berth.equals(origin) || now<sky.received-3) {
            sky=new FleetScene();
            surface=null;
            BridgeFeedback.reset();
        }
        origin=berth;
        carrier=view.frame().find(0);
        if(view.mode()!=View.WINDOW || view.charge()>0 || sky.frame!=null && sky.frame.time()!=view.frame().time())
            lastMotion=now;
        charge=view.charge();
        if(charge==0 && !view.planet().equals(surface)) {
            surface=view.planet();
            sky.orbit(surface);
            location=name(surface)+"  /  ORBIT";
        }
        if(charge>0) destination=name(view.planet());
        sky.accept(view.frame(),now);
        telemetry=position(carrier);
        BridgeFeedback.receive(view,now);
    }

    // The centre of the bridge is enclosed by the floor and blast screen.
    // Keep the side stairwells open and cull only models on the hangar floor.
    static boolean hiddenHangar(net.minecraft.world.entity.Entity entity,double x,double y,double z) {
        if(origin==null || !entity.level().dimension().location().equals(FleetCommand.DECK)) return false;
        if(FleetScreen.coversDeck()) return true;
        double depth=z-origin.getZ();
        return y>=origin.getY()+14 && y<origin.getY()+22 && Math.abs(x-origin.getX()-.5)<10
                && depth>=-9 && depth<10 && entity.getY()<origin.getY()+8
                && entity.getZ()>=origin.getZ()+18 && entity.getZ()<origin.getZ()+86;
    }

    static boolean projectedPane(BlockPos pos) {
        if(origin==null) return false;
        var local=pos.subtract(origin);
        return local.getZ()==10 && local.getY()>=15 && local.getY()<20 && Math.abs(local.getX())<=12
                || local.getZ()==399 && local.getY()>=2 && local.getY()<9
                || LandingScene.open() && local.getZ()==-9 && Math.abs(local.getX()+6)<=1;
    }

    static boolean watchingBattle(Minecraft mc) {
        return atWindow(mc) && (LandingScene.aboard(origin) || inFlight() || sky.frame.phase()==ACTIVE || sky.frame.phase()==REFORM);
    }

    static boolean atWindow(Minecraft mc) {
        if(origin==null || mc.player==null || !mc.player.level().dimension().location().equals(FleetCommand.DECK)) return false;
        var p=mc.player.position();
        double z=p.z-origin.getZ(), y=p.y-origin.getY();
        return Math.abs(p.x-origin.getX())<=21 && (z>354 && z<401 || z>=-10 && z<=12 && y>=13 && y<=22);
    }

    static void hud(Minecraft mc,GuiGraphics g,int width) {
        if(origin==null || mc.screen!=null) return;
        BridgeFeedback.edges(g,width,mc.getWindow().getGuiScaledHeight());
        if(!atWindow(mc)) return;
        boolean landing=LandingScene.aboard(origin);
        if(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit) {
            var local=hit.getBlockPos().subtract(origin);
            String use=mc.options.keyUse.getTranslatedKeyMessage().getString();
            String sneak=mc.options.keyShift.getTranslatedKeyMessage().getString();
            String hint=null;
            if(com.pinnacle.pop.fleet.FlightDeck.isDropTable(local))
                hint="GROUND OPS   "+use+"  Report   /   "+sneak+" + "+use+"  Deploy";
            else if(local.equals(com.pinnacle.pop.fleet.FlightDeck.HELM) || local.equals(new BlockPos(0,13,5)))
                hint=landing?(LandingScene.open()?"HELM   "+use+"  Takeoff / crew":"HELM   Autopilot engaged"):
                        "HELM   "+use+"  Pilot    /    "+sneak+" + "+use+"  Landing / crew";
            if(hint!=null) {
                int y=mc.getWindow().getGuiScaledHeight()/2+16;
                hint=mc.font.plainSubstrByWidth(hint,width-18);
                int half=mc.font.width(hint)/2+6;
                g.fill(width/2-half,y-4,width/2+half,y+12,0xe0081422);
                g.drawCenteredString(mc.font,hint,width/2,y,0xff86eafe);
            }
        }
        boolean bow=mc.player.getZ()-origin.getZ()>354;
        String label=(bow?"BOW":"BRIDGE")+"    "+(charge>0?"JUMP  /  "+destination:location);
        var f=sky.frame;
        boolean battle=f.phase()==ACTIVE || f.phase()==REFORM;
        String line=battle?"WAVE "+f.wave()+"    "+orderName(f.order())+"    SHIELD "+f.shield()/20+"%":telemetry;
        if(landing) {
            label=(bow?"BOW":"BRIDGE")+"    "+name(surface)+"   /   STARPORT";
            line=LandingScene.status();
        }
        int w=Math.min(width-16,Math.max(mc.font.width(label),mc.font.width(line))+14);
        g.fill(8,8,8+w,35,0xb4081422);
        g.fill(8,8,10,35,0xff55e1d4);
        g.drawString(mc.font,mc.font.plainSubstrByWidth(label,w-14),15,12,0xff79e5d8);
        g.drawString(mc.font,mc.font.plainSubstrByWidth(line,w-14),15,23,0xffe5f2ff);
        if(charge>0) g.fill(8,34,8+(int)(w*progress(FleetScreen.clock())),36,0xff9cdcff);
    }

    private static float progress(float now) {
        return charge==0?0:Mth.clamp(1-(charge-Mth.clamp(now-sky.received,0,2))/FleetCommand.CHARGE,0,1);
    }

    static void render(RenderLevelStageEvent event,MultiBufferSource.BufferSource buffers) {
        if(origin==null || sky.frame==null) return;
        float now=FleetScreen.clock();
        sky.markers.clear();
        ObservationGlass.draw(event,buffers,origin,sky,now,progress(now));
    }
}
