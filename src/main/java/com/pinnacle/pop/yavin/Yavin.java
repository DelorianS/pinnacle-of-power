package com.pinnacle.pop.yavin;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.ExarKun;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.util.Reward;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The seal belongs to the moon. The discovery and the staff belong to each player. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class Yavin {
    public static final ResourceLocation SYSTEM = ResourceLocation.parse("pinnacleofpower:yavin");
    public static final ResourceLocation WORLD = SYSTEM.withSuffix("_4");
    public static final ResourceLocation ORBIT = WORLD.withSuffix("_orbit");
    public static final BlockPos CLEARING = new BlockPos(0,81,69);
    public static final BlockPos SEAL = new BlockPos(0,100,14);
    public static final Vec3 HEART = new Vec3(.5,101,.5);
    private static final AABB COURT = new AABB(HEART, HEART).inflate(32);
    private static final String FOUND = "ReachedMassassi", VICTORY = "DefeatedExarKun";
    private Yavin() {}

    private static final class Binding extends SavedData {
        long ready;
        Binding() {}
        Binding(CompoundTag tag) { ready=tag.getLong("Ready"); }
        @Override public CompoundTag save(CompoundTag tag) {
            tag.putLong("Ready",ready);
            return tag;
        }
    }

    private static Binding binding(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Binding::new,Binding::new,"pop_massassi");
    }

    public static boolean defeated(ServerPlayer player) { return PowerData.root(player).getBoolean(VICTORY); }
    public static boolean discovered(ServerPlayer player) { return PowerData.root(player).getBoolean(FOUND) || defeated(player); }

    /** The entire surviving party receives credit, including the player who landed the last hit. */
    public static boolean recordVictory(ServerPlayer player) {
        boolean first=!defeated(player);
        PowerData.root(player).putBoolean(VICTORY,true);
        if (WORLD.equals(player.level().dimension().location())) {
            var award=player.server.getAdvancements().getAdvancement(SYSTEM.withSuffix("/banished"));
            if(award!=null) player.getAdvancements().award(award,"banished");
        }
        return first;
    }

    @SubscribeEvent public static void clone(PlayerEvent.Clone event) {
        var old=PowerData.root(event.getOriginal());
        for (String key : new String[]{FOUND,VICTORY})
            if(old.getBoolean(key)) PowerData.root(event.getEntity()).putBoolean(key,true);
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("yavin")
                .executes(ctx->{ guide(ctx.getSource().getPlayerOrException()); return 1; })
                .then(Commands.literal("awaken").executes(ctx->awaken(ctx.getSource().getPlayerOrException())?1:0)));
    }

    private static void guide(ServerPlayer p) {
        ResourceLocation here=p.level().dimension().location();
        String hint=here.equals(WORLD) ? "Climb the south stair. Use the glowing seal empty-handed at X 0, Y 100, Z 14."
                : here.equals(ORBIT) ? "Descend over X 0, Z 69. Look north for the stepped temple."
                : "Plot a course to the Yavin System. Land on Yavin 4 and climb the Massassi temple.";
        Reward.QUEST.send(p,"The Last Echo",hint);
    }

    @SubscribeEvent public static void arrive(PlayerEvent.PlayerChangedDimensionEvent e) {
        if(e.getEntity() instanceof ServerPlayer p && (WORLD.equals(e.getTo().location()) || ORBIT.equals(e.getTo().location())))
            guide(p);
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || p.tickCount%5!=0
                || p.isSpectator() || !WORLD.equals(p.level().dimension().location()) || p.isPassenger()) return;
        var level=p.serverLevel();
        double distance=Vec3.atBottomCenterOf(SEAL.above()).distanceToSqr(p.position());
        if(distance>38*38 || !level.getEntitiesOfClass(ExarKun.class,COURT).isEmpty()) return;
        if(distance<8*8 && !discovered(p)) {
            PowerData.root(p).putBoolean(FOUND,true);
            Reward.DISCOVERY.send(p,"Massassi inscription","Exar Kun came here a Jedi. He left as Dark Lord of the Sith. Part of him stayed.");
            Quests.refresh(p);
        }
        long wait=binding(level).ready-level.getGameTime();
        if(wait<=0) {
            double a=level.getGameTime()*.085;
            for(int i=0;i<2;i++,a+=Math.PI)
                level.sendParticles(p,ParticleTypes.SOUL_FIRE_FLAME,false,.5+.42*Math.cos(a),
                        101.2+.13*Math.sin(a*2),14.5+.42*Math.sin(a),2,.018,.04,.018,.004);
        }
        if(distance<=5*5 && p.tickCount%20==0)
            Reward.QUEST.flash(p,"Exar Kun",Component.literal(wait>0?"Seal recharging  •  "+((wait+19)/20)+"s":
                    "Use seal empty-handed  •  /yavin awaken"));
    }

    @SubscribeEvent public static void touch(PlayerInteractEvent.RightClickBlock event) {
        if(event.getHand()!=InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()
                || !WORLD.equals(event.getLevel().dimension().location()) || !SEAL.equals(event.getPos())) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if(event.getEntity() instanceof ServerPlayer p) awaken(p);
    }

    private static boolean deny(ServerPlayer p,String detail) {
        Reward.QUEST.send(p,"Massassi seal",detail);
        return false;
    }

    static boolean awaken(ServerPlayer p) {
        var level=p.serverLevel();
        if(!WORLD.equals(level.dimension().location()) || !p.isAlive() || p.isPassenger() || !p.onGround()
                || !SEAL.closerToCenterThan(p.position(),5)) {
            guide(p);
            return false;
        }
        if(p.isCreative() || p.isSpectator() || level.getDifficulty()==Difficulty.PEACEFUL)
            return deny(p,"Enter Survival or Adventure and set the difficulty above Peaceful.");
        if(!level.getEntitiesOfClass(ExarKun.class,COURT).isEmpty())
            return deny(p,"The spirit is already here. Enter the circle to join the fight.");
        long remaining=binding(level).ready-level.getGameTime();
        if(remaining>0) return deny(p,"The seal will open again in "+((remaining+19)/20)+" seconds.");
        var spirit=ModEntities.EXAR_KUN.get().create(level);
        if(spirit==null) return false;
        spirit.moveTo(HEART.x,HEART.y,HEART.z,0,0);
        if(!level.noCollision(spirit) || !level.addFreshEntity(spirit))
            return deny(p,"Clear the center of the temple platform.");
        level.playSound(null,SEAL, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.HOSTILE,1.3f,.62f);
        for(int j=0;j<29;j++)
            level.sendParticles(ParticleTypes.SOUL,.5,101.1,14.5-j*.5,2,.12,.03,.06,.025);
        return true;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void banished(LivingDeathEvent event) {
        if(!(event.getEntity() instanceof ExarKun kun) || !(kun.level() instanceof ServerLevel level)
                || !WORLD.equals(level.dimension().location()) || !COURT.contains(kun.position())
                || !(event.getSource().getEntity() instanceof ServerPlayer killer) || !kun.inside(killer)) return;
        var lock=binding(level);
        lock.ready=level.getGameTime()+1200;
        lock.setDirty();
    }
}
