package com.pinnacle.pop.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pinnacle.pop.entity.Rancor;
import com.pinnacle.pop.item.BlasterItem;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.net.GuardInput;
import com.pinnacle.pop.net.Maneuver;
import com.pinnacle.pop.net.Network;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.WeakHashMap;

/** Per-player interpolation. Only server acknowledgements raise the defensive pose. */
@Mod.EventBusSubscriber(modid="pinnacleofpower", value=Dist.CLIENT)
public final class WeaponMotion {
    static final KeyMapping GUARD = key("guard",GLFW.GLFW_KEY_Z);
    static final KeyMapping HEAVY = new KeyMapping("key.pinnacleofpower.heavy",InputConstants.Type.MOUSE,
            GLFW.GLFW_MOUSE_BUTTON_4,"key.categories.pinnacleofpower");
    static final KeyMapping KICK = new KeyMapping("key.pinnacleofpower.strike_kick",InputConstants.Type.MOUSE,
            GLFW.GLFW_MOUSE_BUTTON_5,"key.categories.pinnacleofpower");
    static final KeyMapping STEP = key("footwork",GLFW.GLFW_KEY_LEFT_ALT);
    static final KeyMapping MODE = key("precision",GLFW.GLFW_KEY_Y);
    private static KeyMapping key(String name, int key) {
        return new KeyMapping("key.pinnacleofpower."+name,InputConstants.Type.KEYSYM,key,"key.categories.pinnacleofpower");
    }

    private static final WeakHashMap<Player, Motion> players = new WeakHashMap<>();
    private static Player last;
    private static boolean manual;
    private static float x,y,roll,yaw,pitch;
    private static int sent;
    private static GuardInput previous = GuardInput.DOWN;
    private static int scopeTier = 1;
    private static float scopeBlend, oldScopeBlend;
    private static final float[] SCOPE_ZOOM = {2.5f, 4.0f, 6.0f};
    private static final double[] SCOPE_FOV = {0.40, 0.25, 0.165};

    // Set when the game actually uses the sniper, so opening a door or talking to someone doesn't scope.
    private static boolean useScope;
    public static void scopeUsed() { useScope = true; }

    private static boolean sniperInHand(Player p) {
        return !(p.getVehicle() instanceof Rancor) && p.getMainHandItem().getItem() instanceof BlasterItem gun && gun.sniper;
    }

    private static boolean useHeld(Player p) {
        var mc = Minecraft.getInstance();
        if (!mc.options.keyUse.isDown() || mc.screen != null || !sniperInHand(p)) return false;
        // The client skips item use during a cooldown, but a recovering rifle can still be aimed.
        return useScope || p.getCooldowns().isOnCooldown(p.getMainHandItem().getItem());
    }

    public static boolean isScoping(Player p) {
        var mc = Minecraft.getInstance();
        if (p == null || p != mc.player || mc.screen != null || !p.isAlive() || p.isSpectator()) return false;
        if (!mc.options.getCameraType().isFirstPerson()) return false;
        if (!sniperInHand(p)) return false;
        return GUARD.isDown() || mc.options.keyShift.isDown() || useHeld(p);
    }

    public static float scopeAmount(float partial) {
        return Mth.lerp(partial, oldScopeBlend, scopeBlend);
    }

    public static float scopeZoom() {
        return SCOPE_ZOOM[Mth.clamp(scopeTier, 0, SCOPE_ZOOM.length - 1)];
    }

    static final class Motion {
        /** Zero, or the BladeForm of the last catch. */
        int braceAt = -100, beat, caughtUntil;
        int aimUntil, raisedUntil, shotAt=-100, shotAtR=-100, shotAtL=-100, hitAt=-100, contact, reserve=100, broken;
        float power, horizontal, vertical, angle, oldX, oldY, oldRoll, oldAim, oldGuard, aim, guard;
        // A reflex can lift the lead blade, but only a raised guard should bring both wrists together.
        float oldHeld, held;
        float targetX, targetY, targetRoll, oldShoulder, shoulder;
        boolean precise;
        int releaseAt=-100,catchAt=-100;
        boolean thrown;
        float aim(float frame) { return Mth.lerp(frame,oldAim,aim); }
        float held(float frame) { return Mth.lerp(frame,oldHeld,held); }
        float guard(float frame) { return Mth.lerp(frame,oldGuard,guard); }
        float kick(float time) { return Math.max(kick(time, 1), kick(time, -1)); }
        float kick(float time, int side) {
            int at = side > 0 ? shotAtR : side < 0 ? shotAtL : shotAt;
            float age = time - at;
            return age<0 || age>=7 ? 0 : (.65f+power*.5f)*Mth.sin(Math.min(1,age*.85f)*1.57f)
                    *(float)Math.exp(-.49f*Math.max(0,age-1));
        }
    }
    static Motion get(Player p) { return players.get(p); }
    private static Motion state(Player p) { return players.computeIfAbsent(p,k->new Motion()); }

    public static float kick(Player p, float time, int side) {
        var m = get(p);
        return m == null ? 0f : m.kick(time, side);
    }

    public static void fired(Player p,float power) { fired(p, power, 0); }

    public static void fired(Player p, float power, int handSide) {
        var m = state(p);
        m.shotAt = p.tickCount;
        if (handSide!=0 && p==Minecraft.getInstance().player) BlasterSight.kick(p,handSide,power);
        if (handSide > 0) m.shotAtR = p.tickCount;
        else if (handSide < 0) m.shotAtL = p.tickCount;
        else m.shotAtR = p.tickCount;
        m.power = power;
        // A quick tap may be entirely between two item-use syncs.
        m.aim = m.oldAim = 1;
    }

    public static void brace(Player player, int form) {
        var m = state(player);
        m.beat = form;
        m.braceAt = player.tickCount;
    }

    public static void guard(ClientLevel level, double[] data) {
        if (!(level.getEntity((int)data[0]) instanceof Player p)) return;
        var m = state(p);
        if (data[1]==2 || data[1]==-1) {
            m.aimUntil = data[1]==2 ? p.tickCount+12 : 0;
            return;
        }
        m.raisedUntil = data[1]>0 ? p.tickCount+15 : 0;
        if (data[1]>0) {
            m.precise = data[2]>0;
            m.targetX = (float)data[3]/100;
            m.targetY = (float)data[4]/100;
            m.targetRoll = (float)data[5]*Mth.DEG_TO_RAD;
        }
        m.reserve = (int)data[6];
        m.broken = p.tickCount+(int)data[7];
        if (data[8]>2) {
            // Caught without a raised guard. The arms answer, the camera and the held pose do not.
            m.caughtUntil = p.tickCount+9;
            m.targetX = m.targetY = m.targetRoll = 0;
            m.precise = false;
            m.hitAt = p.tickCount;
            m.contact = 1;
            brace(p,(int)data[8]-2);
        } else if (data[8]!=0) {
            m.hitAt = p.tickCount;
            m.contact = (int)data[8];
        }
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (!event.side.isClient() || event.phase!=TickEvent.Phase.END) return;
        Player p = event.player;
        boolean blaster = p.getMainHandItem().getItem() instanceof BlasterItem
                || p.getOffhandItem().getItem() instanceof BlasterItem;
        boolean thrown=com.pinnacle.pop.entity.ReturningSaber.away(p.getMainHandItem());
        if (!blaster && !thrown && !players.containsKey(p)) return;
        var m = state(p);
        if(thrown!=m.thrown) {
            if(thrown) m.releaseAt=p.tickCount;
            else m.catchAt=SaberItem.lit(p.getMainHandItem())?p.tickCount:-100;
            m.thrown=thrown;
        }
        m.oldAim = m.aim;
        m.oldGuard = m.guard;
        m.oldHeld = m.held;
        m.oldShoulder = m.shoulder;
        m.oldX = m.horizontal;
        m.oldY = m.vertical;
        m.oldRoll = m.angle;
        boolean aim = blaster && (p.getUseItem().getItem() instanceof BlasterItem || p.tickCount-m.shotAt < 9 || p.tickCount<m.aimUntil
                || p == Minecraft.getInstance().player && (GUARD.isDown() || useHeld(p) || (p.getMainHandItem().getItem() instanceof BlasterItem g && g.sniper && Minecraft.getInstance().options.keyShift.isDown()))
                && Minecraft.getInstance().screen==null && p.getMainHandItem().getItem() instanceof BlasterItem);
        boolean defending = p.tickCount<m.raisedUntil && SaberItem.lit(p.getMainHandItem());
        m.aim = Mth.approach(m.aim,aim?1:0,aim?.32f:.17f);
        boolean caught = p.tickCount<m.caughtUntil && SaberItem.lit(p.getMainHandItem());
        m.held = Mth.approach(m.held, defending ? 1 : 0, defending ? .39f : .25f);
        m.guard = Mth.approach(m.guard,defending||caught?1:0,caught&&!defending?.55f:defending?.39f:.25f);
        m.shoulder = Mth.approach(m.shoulder,defending?1:0,defending?.16f:.19f);
        m.horizontal += (m.targetX-m.horizontal)*.58f;
        m.vertical += (m.targetY-m.vertical)*.58f;
        m.angle += (m.targetRoll-m.angle)*.58f;
        if (p == Minecraft.getInstance().player) {
            oldScopeBlend = scopeBlend;
            boolean scoping = isScoping(p);
            scopeBlend = Mth.approach(scopeBlend, scoping ? 1f : 0f, scoping ? 0.28f : 0.34f);
        }
    }

    @SubscribeEvent public static void input(TickEvent.ClientTickEvent event) {
        if (event.phase!=TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        var p = mc.player;
        if (last!=p) {
            last = p;
            previous = GuardInput.DOWN;
            x=y=roll=0;
            scopeBlend = oldScopeBlend = 0f;
            scopeTier = 1;
        }
        if (p==null || mc.isPaused()) return;
        if (!mc.options.keyUse.isDown() || !sniperInHand(p)) useScope = false;
        if (!(p.getMainHandItem().getItem() instanceof BlasterItem bg) || !bg.sniper) {
            oldScopeBlend = scopeBlend = 0f;
        }
        boolean active = mc.screen==null && mc.isWindowActive() && !p.isSpectator() && p.isAlive();
        if (active && mc.options.keyAttack.isDown()) snipe(p);
        BlasterSight.tick(p,active && (GUARD.isDown() || isScoping(p)));
        boolean live = active && SaberItem.lit(p.getMainHandItem());
        while (GUARD.consumeClick()) { /* continuous input */ }
        while (MODE.consumeClick()) {
            if (active && p.getMainHandItem().getItem() instanceof BlasterItem) {
                Network.CH.sendToServer(Maneuver.VENT);
                continue;
            }
            if (!live) continue;
            manual = !manual;
            x=y=roll=0;
            p.displayClientMessage(Component.translatable("hud.pinnacleofpower."+(manual?"manual":"auto")),true);
        }
        boolean canMove = live && !p.isUsingItem() && !DuelCamera.inDuel(mc) && !p.isPassenger();
        while (KICK.consumeClick()) if (canMove)
            Network.CH.sendToServer(mc.options.keyDown.isDown() ? Maneuver.PUSH_KICK : Maneuver.STRIKE_KICK);
        while (HEAVY.consumeClick()) if (canMove)
            Network.CH.sendToServer(mc.options.keyShift.isDown() ? Maneuver.BACKSPIN : Maneuver.HEAVY);
        while (STEP.consumeClick()) if (canMove) {
            Maneuver step = mc.options.keyLeft.isDown() ? Maneuver.ROLL_LEFT
                    : mc.options.keyRight.isDown() ? Maneuver.ROLL_RIGHT
                    : mc.options.keyDown.isDown() ? Maneuver.RETREAT
                    : mc.options.keyShift.isDown() ? Maneuver.DIVE
                    : mc.options.keyUp.isDown() ? Maneuver.LUNGE : Maneuver.VAULT;
            Network.CH.sendToServer(step);
        }
        boolean held = live && GUARD.isDown() && !p.isUsingItem() && !mc.options.keyAttack.isDown()
                && !mc.options.keyUse.isDown() && !DuelCamera.inDuel(mc);
        if (held && manual) {
            if (previous.raised() && !mc.options.keyShift.isDown()) {
                x += Mth.wrapDegrees(p.getYRot()-yaw)*3.8f;
                y -= (p.getXRot()-pitch)*4.5f;
            }
            x = Mth.clamp(x,-100,100);
            y = Mth.clamp(y,-100,100);
        }
        yaw = p.getYRot();
        pitch = p.getXRot();
        var next = !held ? GuardInput.DOWN : new GuardInput(true,manual,Math.round(x),Math.round(y),Math.round(roll));
        if (active && (GUARD.isDown() || useHeld(p)) && p.getMainHandItem().getItem() instanceof BlasterItem)
            next = new GuardInput(true,false,0,0,0);
        if (!next.equals(previous) || next.raised() && p.tickCount-sent>=5) {
            Network.CH.sendToServer(next);
            sent = p.tickCount;
            previous = next;
        }
    }

    private static void snipe(Player p) {
        if (!sniperInHand(p) || p.getCooldowns().isOnCooldown(p.getMainHandItem().getItem())
                || !BlasterItem.venting(p).isEmpty()) return;
        Network.CH.sendToServer(Maneuver.SNIPE);
    }

    // Drain clicks before vanilla or Epic Fight can turn them into a swing.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void trigger(TickEvent.ClientTickEvent event) {
        var mc = Minecraft.getInstance();
        if (event.phase!=TickEvent.Phase.START || mc.player==null || mc.screen!=null || mc.player.isSpectator()
                || !sniperInHand(mc.player)) return;
        boolean clicked = false;
        while (mc.options.keyAttack.consumeClick()) clicked = true;
        if (clicked) snipe(mc.player);
    }

    // A held trigger must not mine the block or club the target in front of the muzzle.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void noSwing(InputEvent.InteractionKeyMappingTriggered e) {
        var p = Minecraft.getInstance().player;
        if (!e.isAttack() || p==null || p.isSpectator() || !sniperInHand(p)) return;
        e.setSwingHand(false);
        e.setCanceled(true);
    }

    @SubscribeEvent public static void scroll(InputEvent.MouseScrollingEvent e) {
        var mc = Minecraft.getInstance();
        if (mc.screen == null && mc.player != null && isScoping(mc.player) && e.getScrollDelta() != 0) {
            scopeTier = Mth.clamp(scopeTier + (e.getScrollDelta() > 0 ? 1 : -1), 0, SCOPE_ZOOM.length - 1);
            e.setCanceled(true);
            return;
        }
        if (!manual || mc.screen!=null || !GUARD.isDown() || mc.player==null || !SaberItem.lit(mc.player.getMainHandItem())) return;
        if (mc.options.keyShift.isDown()) y = Mth.clamp(y+(float)e.getScrollDelta()*10,-100,100);
        else if (mc.options.keySprint.isDown()) x = Mth.clamp(x+(float)e.getScrollDelta()*10,-100,100);
        else roll = Mth.clamp(roll+(float)e.getScrollDelta()*8,-80,80);
        e.setCanceled(true);
    }

    @SubscribeEvent public static void focus(ViewportEvent.ComputeFov e) {
        var mc = Minecraft.getInstance();
        var p = mc.player;
        if (!e.usedConfiguredFov() || p==null || mc.screen!=null || p!=mc.getCameraEntity()
                || !(p.getMainHandItem().getItem() instanceof BlasterItem gun)) return;
        var m = get(p);
        float frame = (float)e.getPartialTick();
        if (gun.sniper) {
            float s = scopeAmount(frame);
            if (s > 0.001f) {
                s = s * s * (3f - 2f * s);
                double target = SCOPE_FOV[Mth.clamp(scopeTier, 0, SCOPE_FOV.length - 1)];
                double kick = m != null ? 0.025 * m.kick(p.tickCount + frame) : 0.0;
                e.setFOV(e.getFOV() * Mth.lerp(s, 1.0, target) * (1.0 + kick));
                return;
            }
        }
        if (m==null) return;
        double value = -(gun.twoHanded?.24:.16)*BlasterSight.focus(frame)+.016*m.kick(p.tickCount+frame);
        e.setFOV(e.getFOV()*(1+mc.options.fovEffectScale().get()*value));
    }

    static boolean draw(Minecraft mc, GuiGraphics g, int x, int y) {
        var p=mc.player;
        var m=get(p);
        if (m==null || !SaberItem.lit(p.getMainHandItem())) return false;
        boolean broken = m.broken>p.tickCount;
        boolean held = m.raisedUntil>p.tickCount;
        if (!held && m.reserve==100 && !broken) return false;
        int color = broken ? 0xFFFF5650 : m.reserve<30 ? 0xFFFFAE50 : 0xFF72E8FF;
        if (held && m.precise) {
            for (int i=0;i<16;i++) {
                float a=i*Mth.PI/8;
                int dx=Math.round(21*Mth.cos(a)), dy=Math.round(21*Mth.sin(a));
                g.fill(x+dx,y+dy,x+dx+1,y+dy+1,0xAFDAF6FF);
            }
            int cx=x+Math.round(m.horizontal*14), cy=y-Math.round(m.vertical*14);
            for (int i=-3;i<=9;i++) {
                int px=cx+Math.round(i*Mth.sin(m.angle)), py=cy-Math.round(i*Mth.cos(m.angle));
                g.fill(px-1,py-1,px+2,py+2,0x8020CADA);
                g.fill(px,py,px+1,py+1,0xFFFFFFFF);
            }
            g.fill(cx-2,cy-1,cx+3,cy+2,color);
        }
        CombatHud.meter(g,x,y+27,m.reserve,color);
        if (broken || p.tickCount-m.hitAt<10 && m.contact==2)
            g.drawCenteredString(mc.font,Component.translatable("hud.pinnacleofpower."+(broken?"broken":"perfect")),x,y+33,color);
        return held || broken;
    }

    private WeaponMotion() {}
}
