package com.pinnacle.pop.trials;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.trials.TrialWire.View;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static com.pinnacle.pop.trials.JediTrials.*;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID, value=Dist.CLIENT)
public final class TrialJournal extends Screen {
    private static final ResourceLocation BANNERS = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID,"textures/gui/jedi_atlas.png");
    private static final int GOLD=0xFFFFCF7A, ICE=0xFF80F1EB, BONE=0xFFFFF3D6;
    private static final String[] TITLES = {"First light", "The crystal crossing", "Heart of the hilt",
            "First contact", "Read the pulse", "Return to sender", "A second pair of eyes",
            "The circle of vows", "The storm line", "Knight of the tide"};
    private static View latest;
    private static long receivedAt;
    public static View current() { return latest; }
    public static float pullTicks(double time) {
        return latest==null || latest.pull()==0 ? 0 : latest.pull() + (float)Math.max(0,time-receivedAt);
    }
    private final View view;
    private int left,top;
    private final net.minecraft.world.item.ItemStack[] previews = new net.minecraft.world.item.ItemStack[3];
    private static final String[] BLADES={"Duelist","Crossguard","Twinblade"};
    private static final int[] ENAMEL={0xFF4BDEFC,0xFFFF903E,0xFFBD83FF};
    private TrialJournal(View view) {
        super(Component.literal("Jedi trials"));
        this.view=view;
        if (view.action()==Action.FORGE) for (int i=0;i<3;i++) previews[i]=blade(i,view.crystal());
    }

    static void accept(View v) {
        latest=v;
        var level=Minecraft.getInstance().level;
        receivedAt=level==null ? 0 : level.getGameTime();
        if (v.open()) Minecraft.getInstance().setScreen(new TrialJournal(v));
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { latest=null; }

    private static String guard() { return Component.keybind("key.pinnacleofpower.guard").getString(); }
    private static String color(int crystal) {
        return switch (crystal) { case 1 -> "Cyan"; case 3 -> "Violet"; case 6 -> "Amber"; default -> "Unbound"; };
    }
    private static boolean ocean() {
        var level=Minecraft.getInstance().level;
        return level!=null && TrialGenerator.KAMINO.equals(level.dimension().location());
    }

    private static String title(View v) {
        return v.gathering()==Gathering.Step.NONE ? TITLES[v.stage().ordinal()] : v.gathering().title;
    }

    private static String task(View v) {
        if (!ocean() && v.gathering()!=Gathering.Step.NONE) return v.gathering().task;
        if (v.stage().ordinal()>=Stage.DEFENCE.ordinal() && !ocean()
                && com.pinnacle.pop.client.ClientState.path!=com.pinnacle.pop.power.ForcePath.LEGACY)
            return "Open /story for your assignment";
        if (v.seconds()>0) return v.wave()==0 ? "Incoming • Move to the pad" : "Wave "+v.wave()+"   /   "+v.score()+" down   /   "+v.seconds()+"s";
        if (!ocean() && Minecraft.getInstance().player.getX()<90 && v.stage().ordinal()>=Stage.FORGE.ordinal() && v.action()==Action.NONE) return "Exit south • Follow Z 48 east to X 160";
        if (v.action()==Action.HALL) return "South to Z 48 • East to X 160";
        if (v.action()==Action.CROSS) return "Open /trials for Kamino";
        if (v.action()==Action.FIGHT) return "Use the font to start defence";
        if (ocean()) return v.stage().ordinal() < Stage.DEFENCE.ordinal() ?
                "Continue your trials on Ilum" : "Return to the south font";
        return switch (v.stage()) {
            case FOCUS -> "Aim at blue lens • Hold Sneak";
            case KYBER -> "North dais • Sneak to pull";
            case FORGE -> "Open /trials to forge";
            case STRIKE -> "Three cyan strikes • X 160 Z 14";
            case GUARD -> "Two guards • Face amber • "+guard();
            case RETURN -> "Guard, then strike cyan";
            case SCOUT -> "Build a scout at the south font";
            case COUNCIL -> "Take vows in the north rotunda";
            case DEFENCE, KNIGHT -> "Use the council font for Kamino";
        };
    }

    private String details() {
        if (!TrialGenerator.isSite(minecraft.level)) {
            if (view.action()==Action.EMBARK)
                return "The archive has found a signal beneath the ice. Open /trials again on Ilum to follow its source or return home.";
            return "Carry a Trial Holocron in the Overworld. Place an amethyst shard in the middle, gold nuggets in the four corners and copper ingots along the four edges.";
        }
        if (ocean() && view.stage().ordinal()<Stage.DEFENCE.ordinal()) return "The defence needs a knight. Fly to Ilum and seek the blue light in the ice sanctuary before joining this crew.";
        if (view.gathering()!=Gathering.Step.NONE) return view.gathering().details;
        if (view.action()==Action.HALL) return color(view.crystal())+" kyber is bound to you. Exit south, walk east along Z 48 to X 160 and enter the hall from the south.";
        if (view.action()==Action.CROSS) return "A distress call cuts through the storm on Kamino. Cross to the landing pad and gather your crew around its font.";
        if (ocean()) return view.seconds()>0 ? "Stay on deck. After eight team kills, run through the three cyan rings to bring the shuttle up to 30 seconds early." :
                "Use the south font to join the defence on Easy or higher. Stay on deck. Eight kills earn your team a victory. Personal best • "+view.best();
        return switch (view.stage()) {
            case FOCUS -> "Walk north past the font. Look up at the suspended light and hold Sneak until the lens sings. Tap Jump again in midair to leap.";
            case KYBER -> "Follow the lit ledges north. From the far dais, look at a cyan, violet or amber spire and hold Sneak to pull your crystal free.";
            case FORGE -> "Your "+color(view.crystal()).toLowerCase(java.util.Locale.ROOT)+" kyber will power a swift dueling saber, a heavy crossguard or a double blade. Choose once at the dais or the hall forge.";
            case STRIKE -> "Take the lantern trail east at Z 48. In the ring, land three saber hits. Track the remote as it retreats and strike when the eye reopens.";
            case GUARD -> "Stay inside the ring and face the amber eye. Hold "+guard()+" with your saber lit to catch both pulses. The second shot comes early from a new angle.";
            case RETURN -> "Guard an incoming pulse and strike while the iris is cyan. A perfectly timed return can end the lesson instantly.";
            case SCOUT -> "Return to the south font. Choose an enamel for your Kestrel scout. Its twin rotors keep it aloft while it mends you on Kamino.";
            case COUNCIL -> "Walk north through the gallery. Start at the council font. Watch three lights, then face each in order and tap Sneak. Leave room for your cloak.";
            case DEFENCE, KNIGHT -> "The council has opened the way to Kamino. Use the northern font to depart for the ocean station.";
        };
    }

    private void button(String name,int x,int y,int w,Action action,int choice) {
        addRenderableWidget(new Button(left+x,top+y,w,19,Component.literal(name), b -> {
            if (action!=Action.NONE) Network.CH.sendToServer(new TrialWire.Request(action,choice));
            onClose();
        },message -> message.get()) {
            @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
                int a=getX(), b=getY();
                int tint=isHoveredOrFocused() ? BONE : action==Action.NONE || action==Action.LEAVE ? 0xFF9DB3CA : GOLD;
                g.fill(a,b,a+width,b+height,isHoveredOrFocused()?0xFF315365:0xFF182D42);
                g.fill(a,b+height-1,a+width,b+height,tint);
                g.drawCenteredString(font,getMessage(),a+width/2,b+6,tint);
            }
        });
    }

    @Override protected void init() {
        left=(width-300)/2;
        top=(height-218)/2;
        var a=view.action();
        if (a==Action.FORGE || a==Action.SCOUT) {
            String[] names=a==Action.FORGE ? new String[]{"Solstice","Cinderwake","Vesper"} :
                    new String[]{"Glacier","Tangerine","Iris"};
            for (int i=0;i<3;i++) button(names[i],12+93*i,159,90,a,i);
        } else {
            String name=switch (a) {
                case EMBARK -> "Chart Ilum";
                case HALL -> "Show walking route";
                case CROSS -> "Chart Kamino";
                case VOW -> "Begin the oath";
                case FIGHT -> "Defend the platform";
                default -> "Back to the trial";
            };
            button(name,12,159,276,a,0);
        }
        button("Close",12,187,57,Action.NONE,0);
        if (view.paint()>0) button(view.docked()?"Call scout":"Dock scout",75,187,96,Action.DOCK,0);
        if (view.canReturn()) button("Chart home",177,187,111,Action.LEAVE,0);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        g.fill(0,0,width,height,0x92020813);
        int x=left,y=top,idx=view.stage().ordinal();
        g.fill(x-1,y-1,x+301,y+219,0xFF9C825C);
        g.fill(x,y,x+300,y+218,0xFF0A1829);
        int row=ocean() || idx>=8 ? 2 : idx<2 ? 0 : 1;
        g.blit(BANNERS,x+2,y+2,0,row*56,296,56,296,168);
        g.fillGradient(x+2,y+19,x+298,y+58,0x0004111D,0xF00A1829);
        g.drawString(font,"J E D I   /   T R I A L S",x+12,y+40,BONE);
        String count=(idx+1)+"  /  10";
        g.drawString(font,count,x+288-font.width(count),y+40,GOLD);
        for (int i=0;i<10;i++) g.fill(x+12+28*i,y+61,x+36+28*i,y+63,i<idx ? ICE : i==idx ? GOLD : 0xFF374A60);
        g.drawString(font,title(view),x+12,y+74,GOLD);
        if (view.crystal()!=0) {
            String text=color(view.crystal())+" kyber";
            g.drawString(font,text,x+288-font.width(text),y+74,ICE);
        }
        g.drawWordWrap(font,Component.literal(details()),x+12,y+90,275,0xFFD6DEEA);
        String hint=TrialGenerator.isSite(minecraft.level)?task(view):"Ilum   /   Kamino";
        if (view.action()==Action.FORGE) {
            for (int i=0;i<3;i++) {
                int slot=x+12+93*i;
                g.renderItem(previews[i],slot+5,y+134);
                g.drawString(font,BLADES[i],slot+24,y+139,ICE);
            }
        } else if (view.action()==Action.SCOUT) {
            for (int i=0;i<3;i++) {
                int cx=x+57+93*i, cy=y+143;
                int c=ENAMEL[i];
                g.fill(cx-19,cy-3,cx+19,cy+2,0xFF596680);
                g.fill(cx-9,cy-7,cx+9,cy+7,0xFFCFD9DC);
                g.fill(cx-7,cy-4,cx+7,cy+4,0xFF132538);
                for (int sign : new int[]{-1,1}) {
                    int rotor=cx+16*sign, eye=cx+3*sign;
                    g.fill(rotor-5,cy-5,rotor+5,cy-1,c);
                    g.fill(rotor-3,cy-7,rotor+3,cy-5,0xFFAFC5CD);
                    g.fill(eye-1,cy-2,eye+1,cy+2,c);
                }
            }
        } else g.drawString(font,font.plainSubstrByWidth(hint,274),x+12,y+137,ICE);
        super.render(g,mx,my,partial);
    }

    @SubscribeEvent public static void draw(RenderGuiEvent.Post e) {
        var mc=Minecraft.getInstance();
        View v=latest;
        if (v==null || mc.player==null || mc.player.isSpectator() || mc.player.isPassenger()
                || mc.screen!=null || mc.options.hideGui || !TrialGenerator.isSite(mc.level)) return;
        // The story guide owns the oath, evacuation beacons and final vigil. Keep timed battles visible.
        if (v.seconds()<=0 && com.pinnacle.pop.client.StoryHud.showing()) return;
        var g=e.getGuiGraphics();
        String hint=task(v);
        String name=v.seconds()>0 ? "KAMINO  /  "+Math.min(8,v.score())+" OF 8" : title(v);
        int x=8,y=mc.getWindow().getGuiScaledHeight()/3;
        int w=Math.min(Math.max(mc.font.width(hint),mc.font.width(name))+16,mc.getWindow().getGuiScaledWidth()/2-14);
        var lines=mc.font.split(Component.literal(hint),w-12);
        int bottom=y+19+lines.size()*mc.font.lineHeight;
        g.fill(x,y,x+w,bottom,0xBF071423);
        g.fill(x,y,x+2,bottom,GOLD);
        g.drawString(mc.font,name,x+7,y+5,GOLD);
        for (int i=0;i<lines.size();i++) g.drawString(mc.font,lines.get(i),x+7,y+17+i*mc.font.lineHeight,BONE);
    }
}
