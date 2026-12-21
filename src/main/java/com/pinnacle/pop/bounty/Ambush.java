package com.pinnacle.pop.bounty;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.story.Campaign;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class Ambush {
    static final String WAIT="hunter_wait";
    private static final int MINUTE=60*20;
    static final int GRACE=20*MINUTE;

    static boolean vulnerable(ServerPlayer p) {
        return p.isAlive() && !p.isRemoved() && !p.isCreative() && !p.isSpectator() && !p.getAbilities().invulnerable
                && !p.isPassenger() && !p.isSleeping() && !Police.detained(p) && !Campaign.opening(p)
                && p.level().getDifficulty()!=Difficulty.PEACEFUL;
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount%20!=0
                || p instanceof FakePlayer || !vulnerable(p)) return;
        var level=p.serverLevel();
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING) || Galaxy.isOrbit(level)
                || level.dimension()!=Level.OVERWORLD && Galaxy.world(level.dimension().location())==null) return;
        var data=PowerData.root(p);
        int wait=data.contains(WAIT) ? data.getInt(WAIT) : 5*MINUTE;
        if (wait>20) { data.putInt(WAIT,wait-20); return; }
        if (!p.onGround() || HunterToxin.infected(p) || HunterToxin.inside(p)) return;
        if (level.random.nextInt(45)!=0 || !findAmbush(p)) data.putInt(WAIT,MINUTE);
    }

    static boolean findAmbush(ServerPlayer p) {
        var level=p.serverLevel();
        var hunter=ModEntities.ASSASSIN.get().create(level);
        if (hunter==null) return false;
        // Start behind the mark, then search both flanks. Never generate a chunk or dig a hideout.
        for (int i=0;i<18;i++) {
            float yaw=p.getYRot()+180+(i%2==0 ? i : -i)*7;
            Vec3 offset=Vec3.directionFromRotation(0,yaw).scale(15+level.random.nextInt(9));
            var column=BlockPos.containing(p.position().add(offset));
            if (!level.hasChunkAt(column) || !level.getWorldBorder().isWithinBounds(column)) continue;
            for (int j=0;j<=12;j++) {
                var feet=column.above((j%2==0 ? 1 : -1)*((j+1)/2));
                var floor=level.getBlockState(feet.below());
                if (!floor.isFaceSturdy(level,feet.below(),Direction.UP) || floor.is(Blocks.MAGMA_BLOCK)
                        || !level.isEmptyBlock(feet) || !level.isEmptyBlock(feet.above())) continue;
                hunter.moveTo(Vec3.atBottomCenterOf(feet));
                if (!level.noCollision(hunter) || !hunter.hasLineOfSight(p)
                        || level.hasNearbyAlivePlayer(hunter.getX(),hunter.getY(),hunter.getZ(),9)) continue;
                return dispatch(p,hunter);
            }
        }
        return false;
    }

    static boolean dispatch(ServerPlayer p,Assassin hunter) {
        var level=p.serverLevel();
        if (!vulnerable(p) || PowerData.root(p).getInt(WAIT)>20 || hunter.level()!=level) return false;
        boolean sense=Campaign.forceRank(p)>0;
        hunter.hunt(p,sense);
        if (!level.addFreshEntity(hunter)) return false;
        PowerData.root(p).putInt(WAIT,GRACE);
        if (sense) {
            var dir=Direction.getNearest(hunter.getX()-p.getX(),0,hunter.getZ()-p.getZ());
            p.displayClientMessage(Component.translatable("hunter.pinnacleofpower.sense",dir.getName())
                    .withStyle(ChatFormatting.LIGHT_PURPLE),true);
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,1,.55f);
        }
        return true;
    }

    private Ambush() {}
}
