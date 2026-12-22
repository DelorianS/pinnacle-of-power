package com.pinnacle.pop.city;

import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/** Peaceful, non-persistent temple residents. Never enter duelist targeting or loot logic. */
@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class TempleJedi extends PathfinderMob {
    private static final EntityDataAccessor<Integer> ROLE =
            SynchedEntityData.defineId(TempleJedi.class,EntityDataSerializers.INT);

    public enum Resident {
        TALA("Knight Tala Venn", "The long bronze lines lead back to the skyport. Follow the setting sun.",
                "I walk this hall before every flight. It helps me leave the noise of the city behind.",
                -35,-2, -20,-2, -10,-2, -10,3, -25,3, -42,3, -42,-2),
        ORIS("Master Oris Tal", "The three rings above us follow the paths of worlds we lost.",
                "Stand twelve paces west of the crystal and look up. Even a stolen memory leaves a trace.",
                -14,2, -9,8, 0,10, 9,8, 10,0, 9,-8, 0,-10, -9,-8),
        YARA("Archivist Yara Sen", "The turquoise stacks hold the oldest charts. Will you help me find one?",
                "Someone shelved a love letter under orbital mechanics. I left it there.",
                19,-23, 30,-23, 33,-23, 33,-18, 24,-18, 24,-28, 15,-28, 15,-23),
        KEL("Padawan Kel Iro", "My master says I rush the third strike. The posts seem to agree.",
                "The floor marks my reach. I try to finish each form on the same star.",
                -19,20, -24,20, -27,25, -22,28, -18,27),
        SENN("Healer Senn Rai", "I grew this tree from a cutting no longer than your thumb.",
                "Watch the leaves in the pool. When you can see each one, begin again.",
                -23,-16, -15,-15, -16,-23, -19,-23, -16,-23, -15,-15, -23,-16, -23,-19),
        ISKA("Councillor Iska Ren", "We keep a seat for the member still away on patrol.",
                "Stand here during a vote. You can hear a whisper from the far side of the table.",
                18,23, 19,19, 23,18, 27,19, 28,23, 27,27, 23,28, 19,27),
        NOVA("Knight Nova Kes", "On archive duty we count the lights as well as the people.",
                "The reading desks are beyond the stacks. Take the north aisle and turn right.",
                29,-3, 41,-3, 41,2, 26,2, 12,2, 12,-3),
        DORU("Temple Guard Doru", "You can hear the trains below us through the stone.",
                "The south gate is open. Spare a moment for the students practising to the west.",
                2,31, 2,16, -3,16, -3,32, -3,42, 2,42);

        public final String skin=name().toLowerCase(java.util.Locale.ROOT);
        final String name;
        final UUID id;
        final List<String> lines;
        final BlockPos[] steps;

        Resident(String name,String greeting,String reply,int... route) {
            this.name=name;
            id=UUID.nameUUIDFromBytes(("pinnacleofpower:temple/"+name()).getBytes(StandardCharsets.UTF_8));
            lines=List.of(greeting,reply);
            steps=new BlockPos[route.length/2];
            for (int i=0;i<steps.length;i++) steps[i]=new BlockPos(192+route[i*2],85,route[2*i+1]);
        }
    }

    private static final Resident[] ROSTER=Resident.values();
    private int next=1, pause, retry, line;

    public TempleJedi(EntityType<? extends TempleJedi> type,Level level) {
        super(type,level);
        setInvulnerable(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED,.23)
                .add(Attributes.FOLLOW_RANGE,28).add(Attributes.KNOCKBACK_RESISTANCE,1);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ROLE,0);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1,new LookAtPlayerGoal(this,Player.class,5));
    }

    public int role() { return entityData.get(ROLE); }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeLeashed(Player player) { return false; }

    @Override protected InteractionResult mobInteract(Player player,InteractionHand hand) {
        if (!level().isClientSide) {
            var resident=ROSTER[role()];
            getNavigation().stop();
            pause=65;
            getLookControl().setLookAt(player,45,45);
            player.displayClientMessage(Component.literal(resident.name+"  ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(resident.lines.get(line)).withStyle(ChatFormatting.WHITE)),false);
            line=(line+1)%resident.lines.size();
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (pause>0) { pause--; return; }
        var route=ROSTER[role()].steps;
        BlockPos goal=route[next];
        if (goal.closerToCenterThan(position(),1.15)) {
            getNavigation().stop();
            next=(next+1)%route.length;
            pause=12+random.nextInt(34);
            retry=0;
        } else if (getNavigation().isDone() && tickCount%10==0) {
            // Skip a closed passage instead of repeatedly pathfinding into a player's build.
            if (++retry>3) {
                next=(next+1)%route.length;
                retry=0;
            } else if (level().hasChunkAt(goal)) {
                getNavigation().moveTo(goal.getX()+.5,goal.getY(),goal.getZ()+.5,.69+role()*.025);
            }
        }
    }

    @SubscribeEvent public static void visit(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || level.getGameTime()%40!=8 || !Coruscant.CITY.equals(level.dimension().location())
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
                || !level.hasNearbyAlivePlayer(192,85,0,88)) return;
        populate(level);
    }

    static void populate(ServerLevel level) {
        for (var resident:ROSTER) {
            var pos=resident.steps[0];
            if (level.getEntity(resident.id)!=null || !level.isPositionEntityTicking(pos)
                    || !level.getBlockState(pos.below()).isSolid()) continue;
            var type=ModEntities.TEMPLE_JEDI.get();
            var at=Vec3.atBottomCenterOf(pos);
            var box=type.getDimensions().makeBoundingBox(at);
            if (!level.noCollision(box) || !level.getEntities(null,box).isEmpty()) continue;
            var jedi=type.create(level);
            if (jedi==null) continue;
            jedi.setUUID(resident.id);
            jedi.entityData.set(ROLE,resident.ordinal());
            jedi.setCustomName(Component.literal(resident.name));
            jedi.moveTo(at.x,at.y,at.z,0,0);
            level.addFreshEntity(jedi);
        }
    }
}
