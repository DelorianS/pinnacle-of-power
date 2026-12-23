package com.pinnacle.pop.law;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.jetpack.JetpackFlight;
import com.pinnacle.pop.power.PowerManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/** Shared arrest rules. Keep inventory and game mode intact and count only online ticks. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class Custody {
    private static final DustParticleOptions FIELD=new DustParticleOptions(new Vector3f(.14f,.75f,1),.65f);
    private Custody() {}

    static boolean canHold(ServerPlayer p) {
        return !p.isPassenger() && !p.isFallFlying() && !p.isInWaterOrBubble() && !p.isInLava()
                && !p.isOnFire() && !p.isSleeping() && !p.isInWall()
                && p.level().noCollision(p,p.getBoundingBox())
                && !p.level().noCollision(p,p.getBoundingBox().move(0,-.08,0));
    }

    private static void anchor(ServerPlayer p, CompoundTag r) {
        var tag=new CompoundTag();
        tag.putDouble("x",p.getX());
        tag.putDouble("y",p.getY());
        tag.putDouble("z",p.getZ());
        tag.putString("world",p.level().dimension().location().toString());
        r.put("anchor",tag);
    }

    static void begin(ServerPlayer p,CompoundTag r,int duration) {
        com.pinnacle.pop.bounty.Bounties.arrested(p);
        if (duration==Police.FORCED) Police.settleTip(p,r);
        r.putInt("custody",duration);
        anchor(p,r);
        p.closeContainer();
        p.stopUsingItem();
        p.setSprinting(false);
        PowerManager.stopChannels(p);
        JetpackFlight.applyInput(p,false,false,false);
        if (Police.capital(p.level()) && Prison.book(p,r,duration==Police.VOLUNTARY)) return;
        p.sendSystemMessage(Component.literal("Detained for "+duration/20+"s. Your belongings stay with you.")
                .withStyle(ChatFormatting.AQUA));
        p.playNotifySound(SoundEvents.IRON_DOOR_CLOSE,SoundSource.PLAYERS,.7f,.72f);
        WatchUpdate.show(p,WatchUpdate.Phase.HELD,0,0,duration/20,false);
    }

    static void hold(ServerPlayer p,CompoundTag r) {
        int left=r.getInt("custody")-1;
        if (left<=0) {
            if (r.contains("prison")) Prison.release(p,r);
            // Resolve open warrants only. Historical crimes and ship registrations are untouched.
            PlayerIdentity.clearSpiceCharges(p);
            Police.clear(p);
            p.sendSystemMessage(Component.literal("Released. All outstanding warrants served.")
                    .withStyle(ChatFormatting.GREEN));
            p.playNotifySound(SoundEvents.IRON_DOOR_OPEN,SoundSource.PLAYERS,.65f,1.1f);
            return;
        }
        r.putInt("custody",left);
        if (r.contains("prison")) {
            Prison.tick(p,r);
            return;
        }
        var pos=r.getCompound("anchor");
        if (!p.level().dimension().location().toString().equals(pos.getString("world"))) {
            anchor(p,r);
            pos=r.getCompound("anchor");
        }
        var at=new Vec3(pos.getDouble("x"),pos.getDouble("y"),pos.getDouble("z"));
        if (p.isPassenger()) p.stopRiding();
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        if (at.distanceToSqr(p.position())>.16) {
            var box=p.getBoundingBox().move(at.subtract(p.position()));
            // Re-anchor if somebody built over the field or removed its floor.
            if (p.serverLevel().hasChunkAt(net.minecraft.core.BlockPos.containing(at))
                    && p.level().noCollision(p,box) && !p.level().noCollision(p,box.move(0,-.08,0)))
                p.connection.teleport(at.x,at.y,at.z,p.getYRot(),p.getXRot());
            else anchor(p,r);
        }
        if (left%10==0) WatchUpdate.show(p,WatchUpdate.Phase.HELD,0,0,(left+19)/20,false);
        if (left%4==0) {
            double angle=left*.097;
            for (int i=0;i<6;i++,angle+=Math.PI/3) {
                double x=at.x+.85*Math.cos(angle), z=at.z+.85*Math.sin(angle);
                p.serverLevel().sendParticles(FIELD,x,at.y+.12,z,1,0,0,0,0);
                p.serverLevel().sendParticles(FIELD,x,at.y+.95+.6*Math.sin(left*.1),z,1,0,0,0,0);
            }
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void protect(LivingAttackEvent e) {
        if ((e.getEntity() instanceof ServerPlayer p && Police.detained(p)
                && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))
                || (e.getSource().getEntity() instanceof ServerPlayer source && Police.detained(source)))
            e.setCanceled(true);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent e) {
        if (!e.isCancelable() || !(e.getEntity() instanceof ServerPlayer p)) return;
        boolean handled=false;
        if (e instanceof PlayerInteractEvent.RightClickBlock click && Police.capital(p.level()))
            handled=Prison.use(p,click.getPos(),click.getHand());
        if (e instanceof PlayerInteractEvent.EntityInteract click && PrisonCrew.member(click.getTarget())) {
            if (click.getHand()==InteractionHand.MAIN_HAND) PrisonCrew.talk(p,click.getTarget());
            handled=true;
        }
        if (handled) e.setCancellationResult(InteractionResult.SUCCESS);
        if (handled || Police.detained(p)) e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void attack(AttackEntityEvent e) {
        if (Police.detained(e.getEntity())) e.setCanceled(true);
    }
    @SubscribeEvent public static void use(LivingEntityUseItemEvent.Start e) {
        if (e.getEntity() instanceof Player p && Police.detained(p)) e.setCanceled(true);
    }
    @SubscribeEvent public static void mine(BlockEvent.BreakEvent e) {
        if (Police.detained(e.getPlayer())) e.setCanceled(true);
    }
    @SubscribeEvent public static void board(EntityMountEvent e) {
        if (e.isMounting() && e.getEntityMounting() instanceof Player p && Police.detained(p)) e.setCanceled(true);
    }
    @SubscribeEvent public static void teleport(EntityTeleportEvent e) {
        if (e.getEntity() instanceof Player p && Police.detained(p)) e.setCanceled(true);
    }
    @SubscribeEvent public static void travel(EntityTravelToDimensionEvent e) {
        if (e.getEntity() instanceof Player p && Police.detained(p)) e.setCanceled(true);
    }
    @SubscribeEvent public static void command(CommandEvent e) {
        var ctx=e.getParseResults().getContext();
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer p) || !Police.detained(p)
                || ctx.getNodes().isEmpty()) return;
        switch (ctx.getNodes().get(0).getNode().getName()) {
            case "law", "help", "msg", "tell", "w", "me", "teammsg", "tm" -> {}
            default -> {
                if (!ctx.getSource().hasPermission(2)) {
                    e.setCanceled(true);
                    p.displayClientMessage(Component.literal("In custody. Use /law for your release time."),true);
                }
            }
        }
    }
}
