package com.pinnacle.pop.trials;

import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.util.Reward;
import com.pinnacle.pop.compat.AdAstraCompat;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

import static com.pinnacle.pop.trials.TrialGenerator.*;

/** A player owns the quest, never the world. Channeling a shared prism doesn't consume it. */
public final class JediTrials {
    public enum Stage { FOCUS, KYBER, FORGE, STRIKE, GUARD, RETURN, SCOUT, COUNCIL, DEFENCE, KNIGHT }
    public enum Action { NONE, EMBARK, HALL, FORGE, SCOUT, VOW, CROSS, FIGHT, LEAVE, DOCK }
    static final BlockPos PORT = new BlockPos(0,96,32);
    static final BlockPos FONT = new BlockPos(0,96,26);
    private static final String DATA = "jedi_trials";
    private static final BlockPos[] PRISMS = {Ilum.FOCUS, Ilum.LEFT, Ilum.CENTER, Ilum.RIGHT};
    private static final int[] COLORS = {0xBFF7FF, 0x4EEAFF, 0xC889FF, 0xFFC459};
    private static final Map<ServerPlayer, Session> sessions = new WeakHashMap<>();

    private static final class Session {
        boolean jumped;
        final Gathering gathering = new Gathering();
        int pull, lastTarget = -1, cooldown, vows;
        TrialWire.View previous;
    }

    static CompoundTag data(Player p) {
        var root = PowerData.root(p);
        if (!root.contains(DATA)) root.put(DATA,new CompoundTag());
        return root.getCompound(DATA);
    }

    static Stage stage(Player p) {
        String name = data(p).getString("stage");
        if (!name.isEmpty()) for (var s : Stage.values()) if (s.name().equals(name)) return s;
        return Stage.FOCUS;
    }

    /** Ordinal of the player's current {@link Stage}, for the quest journal. */
    public static int progress(Player p) { return stage(p).ordinal(); }

    static void advance(ServerPlayer p, Stage step) {
        boolean advanced = step.ordinal() > progress(p);
        data(p).putString("stage",step.name());
        if (advanced) GalacticLevel.award(p, switch (step) {
            case STRIKE, DEFENCE -> 80;
            case KNIGHT -> 120;
            default -> 25;
        });
        p.serverLevel().sendParticles(ParticleTypes.END_ROD,p.getX(),p.getY()+1,p.getZ(),24,.42,.6,.42,.05);
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,1.8f,.9f);
        sync(p, false);
    }

    public static int paint(ServerPlayer p) {
        var data = PowerData.root(p).getCompound(DATA);
        return data.getBoolean("dock") ? 0 : data.getInt("paint");
    }

    private static boolean on(ServerPlayer p, ResourceLocation id) {
        return p.level().dimension().location().equals(id);
    }

    private static boolean near(Player p, BlockPos at, int radius) {
        return p.distanceToSqr(Vec3.atCenterOf(at)) <= radius*radius;
    }

    static boolean trainingActive(ServerPlayer p, int round) {
        return round >= 0 && round < 3 && com.pinnacle.pop.story.Campaign.canTrain(p) && p.isAlive() && !p.isSpectator() && !p.isPassenger() && on(p,ILUM)
                && stage(p).ordinal() == Stage.STRIKE.ordinal()+round && near(p,Sanctuary.RING,10);
    }

    static void trainingSuccess(ServerPlayer p, int round) {
        if (!trainingActive(p,round)) return;
        advance(p,Stage.values()[Stage.STRIKE.ordinal()+round+1]);
        p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(),SoundSource.PLAYERS,.65f,1+round*.25f);
    }

    private static Action action(ServerPlayer p) {
        if (p.isPassenger() || p.isSpectator() || !p.isAlive() || p.isSleeping()) return Action.NONE;
        if (p.level().dimension().equals(Level.OVERWORLD)) {
            return p.getAbilities().instabuild || p.getInventory().hasAnyOf(java.util.Set.of(TrialBlocks.HOLOCRON.get()))
                    ? Action.EMBARK : Action.NONE;
        }
        Stage step = stage(p);
        if (step.ordinal() >= Stage.DEFENCE.ordinal() && !com.pinnacle.pop.story.Campaign.mayDefend(p))
            return Action.NONE;
        if (on(p,KAMINO))
            return step.ordinal() >= Stage.DEFENCE.ordinal() && near(p,FONT,6) && !StormSiege.fighting(p)
                    ? Action.FIGHT : Action.NONE;
        if (!on(p,ILUM)) return Action.NONE;
        if (step == Stage.FORGE && near(p,Sanctuary.BENCH,5)) return Action.FORGE;
        if (step == Stage.SCOUT && near(p,Sanctuary.BENCH,5)) return Action.SCOUT;
        if (step == Stage.COUNCIL && near(p,Sanctuary.SEAL,5)) return Action.VOW;
        if (step.ordinal() >= Stage.DEFENCE.ordinal() && (near(p,Sanctuary.SEAL,6) || near(p,FONT,7))) return Action.CROSS;
        if (step.ordinal() >= Stage.FORGE.ordinal() && (near(p,Ilum.DAIS,7) || near(p,FONT,7))) return Action.HALL;
        return Action.NONE;
    }

    public static boolean inBattle(ServerPlayer p) { return StormSiege.fighting(p); }
    public static BlockPos landing(Player p) {
        return progress(p) >= Stage.STRIKE.ordinal() ? Sanctuary.ENTRY : PORT;
    }
    public static BlockPos council() { return Sanctuary.SEAL; }
    public static void open(ServerPlayer p) {
        if (!com.pinnacle.pop.story.Campaign.guideTrials(p)) sync(p,true);
    }

    private static void sync(ServerPlayer p, boolean open) {
        Session s = sessions.computeIfAbsent(p,k -> new Session());
        var d = data(p);
        var v = new TrialWire.View(stage(p),action(p),Gathering.step(p),d.getInt("crystal"),d.getInt("paint"),d.getBoolean("dock"),
                StormSiege.score(p),StormSiege.seconds(p),d.getInt("best"),StormSiege.wave(p),open,
                isSite(p.level()) && (d.contains("home") || (on(p,KAMINO) && d.getBoolean("shuttle"))
                        || (on(p,ILUM) && p.getX()>110 && p.getX()<210 && Math.abs(p.getZ())<65)));
        if (open || !v.equals(s.previous)) {
            v.send(p);
            s.previous = v;
        }
    }

    static void request(ServerPlayer p, Action requested, int choice) {
        if (p.hasDisconnected() || !p.isAlive() || p.isSpectator() || p.isPassenger() || p.isSleeping()) return;
        if (!com.pinnacle.pop.story.Campaign.canTrain(p) && requested != Action.LEAVE && requested != Action.DOCK) {
            tip(p,"Follow the Jedi in /story to train on Ilum.");
            return;
        }
        Session session = sessions.computeIfAbsent(p,k -> new Session());
        if (session.cooldown > p.tickCount || choice < 0 || choice > 2 || session.vows > 0) return;
        session.cooldown = p.tickCount+6;
        CompoundTag d = data(p);
        if (requested == Action.DOCK && d.getInt("paint") != 0) {
            d.putBoolean("dock",!d.getBoolean("dock"));
            sync(p,false);
            return;
        }
        if (requested == Action.LEAVE && isSite(p.level())) {
            if (!d.contains("home")) {
                if (d.getBoolean("shuttle") && on(p,KAMINO) && travel(p,ILUM,PORT)) d.remove("shuttle");
                else if (on(p,ILUM) && p.getX()>110 && p.getX()<210 && Math.abs(p.getZ())<65) travel(p,ILUM,PORT);
                return;
            }
            if (StormSiege.fighting(p)) StormSiege.leave(p);
            BlockPos pos = BlockPos.of(d.getLong("home"));
            if (!travel(p,Galaxy.HOME,pos)) {
                ServerLevel level = p.server.overworld();
                BlockPos spawn = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        level.getSharedSpawnPos());
                travel(p,Galaxy.HOME,spawn);
            }
            if (p.level().dimension().equals(Level.OVERWORLD)) d.remove("home");
            return;
        }
        if (requested != action(p)) return;
        switch (requested) {
            case EMBARK -> {
                long home = p.blockPosition().asLong();
                if (!p.onGround() && !p.isCreative()) { tip(p,"Stand on solid ground to embark."); return; }
                if (travel(p,ILUM,PORT)) d.putLong("home",home);
            }
            case HALL -> travel(p,ILUM,Sanctuary.ENTRY);
            case CROSS -> {
                if (travel(p,KAMINO,PORT) && !d.contains("home")) d.putBoolean("shuttle",true);
            }
            case FORGE -> {
                if (!give(p,blade(choice,d.getInt("crystal")))) return;
                d.putString("design",Sabers.Design.values()[choice].id);
                advance(p,Stage.STRIKE);
                com.pinnacle.pop.mmo.GalacticProfile.addReputation(p,com.pinnacle.pop.mmo.GalacticFaction.JEDI_ORDER,80,"Lightsaber forged");
                p.playNotifySound(Sabers.IGNITE.get(),SoundSource.PLAYERS,.7f,1.2f);
            }
            case SCOUT -> {
                d.putInt("paint",choice+1);
                advance(p,Stage.COUNCIL);
                ScoutDroid.follow(p,choice+1);
            }
            case VOW -> session.vows = 64;
            case FIGHT -> StormSiege.join(p);
            default -> { }
        }
        sync(p,false);
    }

    static ItemStack blade(int choice, int crystal) {
        ItemStack saber = new ItemStack(Sabers.Design.values()[choice].item.get());
        new SaberStyle(crystal, choice+1, 1, choice).apply(saber);
        return saber;
    }

    private static boolean give(ServerPlayer p, ItemStack reward) {
        if (p.addItem(reward)) return true;
        tip(p,"Make room in your inventory, then try again.");
        return false;
    }

    static void tip(ServerPlayer p, String line) { p.displayClientMessage(Component.literal(line),true); }

    public static boolean travel(ServerPlayer p, ResourceLocation world, BlockPos at) {
        var level = Galaxy.level(p.server,world);
        if (level == null || (!world.equals(Galaxy.HOME) && AdAstraCompat.hiddenWorlds().contains(world.toString())) || !level.getWorldBorder().isWithinBounds(at)) {
            tip(p,"That route is unavailable here.");
            return false;
        }
        level.getChunkAt(at);
        for (int i=0; i<8; i++) {
            var pos = at.above(i);
            if (!level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP)
                    || !level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.above()).isEmpty()
                    || !level.noCollision(new AABB(pos).expandTowards(0,1,0).deflate(.08))) continue;
            p.teleportTo(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5,180,-5);
            p.setDeltaMovement(Vec3.ZERO);
            p.resetFallDistance();
            p.playNotifySound(SoundEvents.BEACON_ACTIVATE,SoundSource.PLAYERS,.6f,1.25f);
            return p.level()==level;
        }
        tip(p,"The landing is obstructed.");
        return false;
    }

    public static boolean leap(ServerPlayer p) {
        if (!com.pinnacle.pop.story.Campaign.canTrain(p) || !on(p,ILUM) || p.getX() > 90 || p.onGround() || p.onClimbable() || p.isInWaterOrBubble()
                || p.isInLava() || p.isFallFlying() || p.getAbilities().flying || p.isSleeping()) return false;
        var session = sessions.computeIfAbsent(p,k -> new Session());
        if (session.jumped) return false;
        session.jumped = true;
        Vec3 v = p.getLookAngle().multiply(1,0,1).normalize().scale(.27);
        p.setDeltaMovement(p.getDeltaMovement().multiply(.6,0,.6).add(v).add(0,.53,0));
        p.hurtMarked = true;
        p.resetFallDistance();
        p.serverLevel().sendParticles(ParticleTypes.CLOUD,p.getX(),p.getY(),p.getZ(),9,.21,.05,.21,.04);
        p.playSound(SoundEvents.PLAYER_ATTACK_SWEEP,.35f,1.6f);
        return true;
    }

    static int target(ServerPlayer p, Stage step) {
        boolean first = step == Stage.FOCUS;
        if (!first && (step != Stage.KYBER || !near(p,Ilum.DAIS,6))) return -1;
        Vec3 eye = p.getEyePosition();
        for (int i=first ? 0 : 1; i<(first ? 1 : 4); i++) {
            Vec3 aim = Vec3.atCenterOf(PRISMS[i]);
            Vec3 ray = aim.subtract(eye);
            if (ray.lengthSqr() > 21*21 || ray.normalize().dot(p.getLookAngle()) < .974) continue;
            var hit = p.level().clip(new ClipContext(eye,aim,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            if (hit.getType()==HitResult.Type.BLOCK && hit.getBlockPos().equals(PRISMS[i])) return i;
        }
        return -1;
    }

    private static void channel(ServerPlayer p, Session s, Stage step) {
        int i = target(p,step);
        if (i != s.lastTarget || !p.isShiftKeyDown()) s.pull=0;
        s.lastTarget=i;
        if (i < 0) return;
        Vec3 start = Vec3.atCenterOf(PRISMS[i]);
        var color = Vec3.fromRGB24(COLORS[i]);
        var dust = new DustParticleOptions(new Vector3f((float)color.x,(float)color.y,(float)color.z),1.25f);
        if (p.tickCount%4==0) p.serverLevel().sendParticles(p,dust,false,start.x,start.y,start.z,6,.35,.6,.35,.01);
        if (!p.isShiftKeyDown()) return;
        double f = ++s.pull / 32d;
        Vec3 end = p.getEyePosition().add(p.getLookAngle().scale(.72)).add(0,-.27,0);
        Vec3 point = start.lerp(end,f*f).add(0,Math.sin(Math.PI*f)*1.25,0);
        p.serverLevel().sendParticles(dust,point.x,point.y,point.z,8,.09,.12,.09,0);
        p.serverLevel().sendParticles(ParticleTypes.END_ROD,point.x,point.y,point.z,1,.08,.08,.08,.01);
        if (s.pull%8==0) p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,1.5f,(float)(f+0.7));
        tip(p,(i==0 ? "Resonance" : "Kyber pull")+"   "+"◆".repeat(s.pull/4)+"◇".repeat(8-s.pull/4));
        if (s.pull >= 32) {
            s.pull=0;
            if (i>0) {
                boolean gathering=Gathering.step(p)==Gathering.Step.BOND;
                data(p).putInt("crystal",i==1 ? 1 : i==2 ? 3 : 6);
                if (gathering) {
                    s.gathering.releaseFirst();
                    p.playNotifySound(SoundEvents.GLASS_BREAK,SoundSource.PLAYERS,.9f,.55f);
                    p.sendSystemMessage(Component.literal("§bDaren  •  The ledge! Pull me up!   §7Aim left for Daren or right for the shard. Hold Sneak."));
                    sync(p,false);
                    return;
                }
            }
            advance(p,i==0 ? Stage.KYBER : Stage.FORGE);
            if (i>0) open(p);
        }
    }

    private static void ceremony(ServerPlayer p, Session s) {
        if (stage(p)!=Stage.COUNCIL || !near(p,Sanctuary.SEAL,6) || !on(p,ILUM)) { s.vows=0; return; }
        int ticks=--s.vows;
        double a=ticks*.19;
        for (int i=0; i<4; i++,a+=Math.PI/2) {
            double r=.48+ticks*.064;
            p.serverLevel().sendParticles(ParticleTypes.END_ROD,p.getX()+r*Math.cos(a),p.getY()+3-ticks*.042,
                    p.getZ()+r*Math.sin(a),2,.04,.05,.04,.014);
        }
        if (ticks%16==0) p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(),SoundSource.PLAYERS,.8f,1.7f-ticks*.014f);
        if (ticks==0 && give(p,new ItemStack(Arsenal.DAWN.get()))) {
            advance(p,Stage.DEFENCE);
            com.pinnacle.pop.mmo.GalacticProfile.addReputation(p,com.pinnacle.pop.mmo.GalacticFaction.JEDI_ORDER,250,"Jedi Knighthood");
            if (com.pinnacle.pop.mmo.GalacticProfile.pledged(p)==null) {
                com.pinnacle.pop.mmo.GalacticProfile.pledge(p,com.pinnacle.pop.mmo.GalacticFaction.JEDI_ORDER,true);
            }
            if (com.pinnacle.pop.story.Campaign.active(p)) {
                Reward.LOOT.send(p,"Dawn cloak","Sera has a lead on a stolen star chart. Open /story for your first assignment.");
            } else {
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.literal("§6Jedi Knight")));
                Reward.LOOT.send(p,"Dawn cloak","A distress signal rises from Kamino.");
            }
        }
    }

    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isAlive()) return;
        boolean site=isSite(p.level());
        if (p.tickCount%20==0 && !p.isSpectator() && !p.isPassenger()) {
            int paint=paint(p);
            if (paint>0) ScoutDroid.follow(p,paint);
        }
        if (!site || p.isSpectator() || p.isPassenger() || !com.pinnacle.pop.story.Campaign.canTrain(p)) return;
        Session s=sessions.computeIfAbsent(p,k -> new Session());
        if (p.onGround()) s.jumped=false;
        if (s.vows>0) ceremony(p,s);
        Stage step=stage(p);
        if (on(p,ILUM)) {
            if (step==Stage.FOCUS || step==Stage.KYBER && !s.gathering.tick(p,Gathering.step(p))) channel(p,s,step);
            if (p.tickCount%20==0) {
                int round=step.ordinal()-Stage.STRIKE.ordinal();
                if (trainingActive(p,round)) TrainingRemote.train(p,Sanctuary.RING,round);
            }
        }
        if (p.tickCount%10==0) {
            sync(p,false);
            // Only the person tracking this objective sees its orbit of golden motes.
            BlockPos goal = on(p,KAMINO) ? FONT : switch (step) {
                case FOCUS -> Ilum.FOCUS;
                case KYBER -> Gathering.step(p).goal();
                case FORGE, SCOUT -> p.getX()<100 ? (near(p,Ilum.DAIS,7) ? Ilum.DAIS : FONT) : Sanctuary.BENCH;
                case STRIKE, GUARD, RETURN -> Sanctuary.RING;
                default -> p.getX()<100 ? FONT : Sanctuary.SEAL;
            };
            int hideWithin = goal.equals(Sanctuary.RING) ? 10 : 3;
            if ((step.ordinal()<Stage.DEFENCE.ordinal() || com.pinnacle.pop.story.Campaign.mayDefend(p))
                    && !StormSiege.fighting(p) && near(p,goal,32) && !near(p,goal,hideWithin)) {
                double a=p.tickCount*.08;
                p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,false,goal.getX()+.5+.35*Math.cos(a),
                        goal.getY()+1.75,goal.getZ()+.5+.35*Math.sin(a),2,.07,.06,.07,.012);
            }
        }
    }

    static void finish(ServerPlayer p, int kills) {
        var d=data(p);
        d.putInt("best",Math.max(kills,d.getInt("best")));
        if (stage(p)==Stage.DEFENCE && kills>=8) {
            advance(p,Stage.KNIGHT);
            com.pinnacle.pop.mmo.GalacticProfile.addReputation(p,com.pinnacle.pop.mmo.GalacticFaction.JEDI_ORDER,180,"Kamino secured");
            com.pinnacle.pop.mmo.GalacticProfile.addReputation(p,com.pinnacle.pop.mmo.GalacticFaction.GALACTIC_AUTHORITY,120,"Kamino defense");
            Reward.VICTORY.send(p,"Kamino secured",Reward.paid(Credits.add(p,350)).append("   Your scout remains at your side."));
        } else tip(p,"Droids disabled   "+kills+"    •    Best   "+d.getInt("best"));
    }

    @SubscribeEvent public void protect(BlockEvent.BreakEvent e) {
        if (e.getPlayer().isCreative() || !e.getPlayer().level().dimension().location().equals(ILUM)) return;
        for (BlockPos pos : PRISMS) if (pos.distSqr(e.getPos())<=4) {e.setCanceled(true);return;}
    }

    @SubscribeEvent public void changed(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            StormSiege.leave(p);
            sessions.remove(p);
            if (!isSite(p.level()) && PowerData.root(p).contains(DATA)) {
                var d=data(p);
                d.remove("shuttle");
                d.remove("home");
            }
            if (isSite(p.level())) sync(p,false);
        }
    }
    @SubscribeEvent public void clone(PlayerEvent.Clone e) {
        var d=PowerData.root(e.getOriginal());
        if (d.contains(DATA)) PowerData.root(e.getEntity()).put(DATA,d.getCompound(DATA).copy());
    }
    @SubscribeEvent public void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("trials").executes(ctx -> {
            open(ctx.getSource().getPlayerOrException());
            return 1;
        }));
    }
}
