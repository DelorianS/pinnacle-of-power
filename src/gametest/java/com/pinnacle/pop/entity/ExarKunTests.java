package com.pinnacle.pop.entity;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.combat.BladeDuel;
import com.pinnacle.pop.combat.BladeGuard;
import com.pinnacle.pop.net.GuardInput;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.space.Credits;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static com.pinnacle.pop.entity.ExarKun.*;
import static com.pinnacle.pop.entity.ExarKun.Move.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class ExarKunTests {
    private static final class Fighter extends ServerPlayer implements AutoCloseable {
        int hits;
        boolean live;
        Fighter(ServerLevel level,Vec3 at) {
            super(level.getServer(),level,new GameProfile(UUID.randomUUID(),"YavinVisitor"));
            connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),this) {
                @Override public void send(Packet<?> packet) {}
            };
            setGameMode(GameType.SURVIVAL);
            moveTo(at);
            setOnGround(true);
            level.addNewPlayer(this);
        }
        @Override public boolean hasDisconnected() { return false; }
        @Override public boolean hurt(DamageSource source,float damage) {
            if (live) return super.hurt(source,damage);
            if (source.getEntity() instanceof ExarKun) hits++;
            return true;
        }
        @Override public void close() { serverLevel().removePlayerImmediately(this,Entity.RemovalReason.DISCARDED); }
    }

    private static void advance(ExarKun kun,int ticks) {
        for (int i=0;i<ticks;i++) kun.tick();
    }

    @GameTest(template="arena",batch="elite_balance")
    public static void eliteProgression(GameTestHelper h) {
        var world=h.getLevel();
        var home=Vec3.atCenterOf(h.absolutePos(new BlockPos(2,0,2)).atY(200));
        try (var p=new Fighter(world,home.add(0,0,2))) {
            var data=com.pinnacle.pop.power.PowerData.root(p);
            var source=p.damageSources().playerAttack(p);
            for (var type:java.util.List.of(ModEntities.JEDI_MASTER.get(),ModEntities.SITH_LORD.get(),
                    ModEntities.JEDI_KNIGHT.get(),ModEntities.EXAR_KUN.get())) {
                var enemy=type.create(world);
                enemy.moveTo(home);
                if (enemy instanceof ExarKun kun) advance(kun,RISE.ticks+1);
                else enemy.setNoAi(true);
                float[] loss=new float[3];
                for (int i=0;i<3;i++) {
                    data.putInt("galactic_xp",i==2 ? Integer.MAX_VALUE : 451);
                    h.assertTrue(GalacticLevel.at(GalacticLevel.total(p)).level()==(i==2?50:5),"Test level");
                    enemy.invulnerableTime=0;
                    enemy.setHealth(enemy.getMaxHealth());
                    if (i==1) BladeDuel.expose(enemy,p,10);
                    if (i==2) enemy.tickCount+=12;
                    h.assertTrue(enemy.hurt(source,1000),"Burst lands");
                    loss[i]=enemy.getMaxHealth()-enemy.getHealth();
                    if (type==ModEntities.JEDI_KNIGHT.get()) break;
                }
                if (type==ModEntities.JEDI_KNIGHT.get()) h.assertTrue(enemy.isDeadOrDying(),"Ordinary knight unchanged");
                else h.assertTrue(loss[0]>0 && loss[0]<10 && loss[1]>loss[0] && loss[2]>loss[0]*2,
                        "Level 5, exposed and level 50 damage "+type+" "+java.util.Arrays.toString(loss));
                if (enemy instanceof ExarKun kun) {
                    kun.setHealth(phaseFloor(kun));
                    advance(kun,ASCEND.ticks+1);
                    advance(kun,STORM.ticks);
                    h.assertTrue(kun.move()==SWEEP,"Phase two storm chains into close combat");
                    kun.setHealth(phaseFloor(kun));
                    advance(kun,ASCEND.ticks+1);
                    kun.begin(NOVA,p);
                    p.moveTo(home.add(0,0,6));
                    advance(kun,NOVA.ticks);
                    h.assertTrue(kun.move()==RUSH,"Final drain punishes retreat with a marked dash");
                }
                enemy.discard();
            }
            h.succeed();
        }
    }

    @GameTest(template="arena",batch="kun")
    public static void templeDuel(GameTestHelper h) {
        var world=h.getLevel();
        var home=Vec3.atCenterOf(h.absolutePos(new BlockPos(2,0,2)).atY(200));
        var kun=ModEntities.EXAR_KUN.get().create(world);
        kun.moveTo(home);
        try (var p=new Fighter(world,home.add(0,0,3)); var other=new Fighter(world,home.add(0,0,24))) {
            var source=p.damageSources().playerAttack(p);
            kun.tick();
            h.assertTrue(kun.move()==RISE && !kun.hurt(source,99),"Protected appearance");
            advance(kun,RISE.ticks);
            h.assertTrue(kun.move()==SWEEP && kun.getMaxHealth()>420,"Close opener and higher HP than Bane");
            h.assertTrue(!kun.hurt(other.damageSources().playerAttack(other),100),"Outside attacks rejected");
            advance(kun,CUT-1);
            h.assertTrue(p.hits==0,"No contact during windup");
            kun.tick();
            h.assertTrue(p.hits==1,"Leading edge connects on the authored tick");
            p.moveTo(home.add(0,0,5));
            advance(kun,SWEEP.ticks-CUT);
            h.assertTrue(p.hits==1 && kun.move()==IDLE,"Evade second edge for an opening");
            kun.begin(STORM,p);
            p.moveTo(home.add(5,0,0));
            advance(kun,BOLT);
            h.assertTrue(p.hits==1,"Bolt stays at the marked point");
            kun.begin(NOVA,p);
            other.moveTo(home.add(0,0,1));
            advance(kun,SLAM);
            h.assertTrue(p.hits==2 && other.hits==0,"Nova excludes the eye");
            p.moveTo(home.add(0,0,10));
            other.moveTo(home.add(0,0,5));
            kun.begin(RUSH,p);
            p.moveTo(home.add(4,0,10));
            advance(kun,STOP);
            h.assertTrue(p.hits==2 && other.hits==1,"Dash locks its lane and hits each player once");
            kun.setHealth(phaseFloor(kun)+1);
            h.assertTrue(kun.hurt(source,5000) && kun.getHealth()>=phaseFloor(kun),"Burst cannot skip a phase");
            kun.tick();
            h.assertTrue(kun.phase()==2 && kun.move()==ASCEND && !kun.hurt(source,5),"Second awakening");
            advance(kun,ASCEND.ticks);
            h.assertTrue(kun.move()==STORM && kun.seal(2).distanceTo(kun.seal(0))>SEAL,"Additional seals");
            kun.setHealth(phaseFloor(kun));
            kun.tick();
            h.assertTrue(kun.phase()==3 && kun.move()==ASCEND,"Final awakening");
            advance(kun,ASCEND.ticks);
            kun.setHealth(1);
            kun.hurt(source,100);
            h.assertTrue(kun.isDeadOrDying() && kun.move()==FALL,"Defeat");
            h.assertTrue(Credits.get(p)>=2500 && GalacticLevel.total(p)>=500,"Raid bounty");
            h.assertTrue(p.getInventory().items.stream().anyMatch(s->s.getItem() instanceof SaberItem saber
                    && saber.design==Sabers.Design.VESPER && SaberStyle.read(s).color(saber.design)==0x3eb8ff),"Unique blue staff");
            h.assertTrue(other.getInventory().items.stream().noneMatch(s->s.getItem() instanceof SaberItem),"Spectating yields no staff");
            var abandoned=ModEntities.EXAR_KUN.get().create(world);
            abandoned.moveTo(home.add(0,0,36));
            advance(abandoned,100);
            h.assertTrue(abandoned.isRemoved(),"An empty court releases the encounter");
        } finally {
            kun.discard();
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="kun")
    public static void sharedVictory(GameTestHelper h) {
        var world=h.getLevel();
        var home=Vec3.atCenterOf(h.absolutePos(new BlockPos(2,0,2)).atY(200));
        try (var a=new Fighter(world,home.add(0,0,3)); var b=new Fighter(world,home.add(3,0,0))) {
            // Start at rank 5 so the first payout doesn't also trigger the rank-5 credit bonus.
            GalacticLevel.award(a,500);
            int start=Credits.get(a);
            for (int fight=0;fight<2;fight++) {
                var boss=ModEntities.EXAR_KUN.get().create(world);
                boss.moveTo(home);
                try {
                    advance(boss,RISE.ticks+1);
                    h.assertTrue(boss.hurt(a.damageSources().playerAttack(a),10),"Assist lands");
                    for (int i=0;i<2;i++) {
                        boss.setHealth(phaseFloor(boss));
                        advance(boss,ASCEND.ticks+1);
                    }
                    boss.setHealth(1);
                    boss.hurt(b.damageSources().playerAttack(b),30);
                    h.assertTrue(boss.isDeadOrDying(),"Final blow lands");
                    for(var player:java.util.List.of(a,b)) {
                        h.assertTrue(player.getInventory().items.stream().filter(
                                stack->stack.getItem() instanceof SaberItem).count()==1,"One staff per contributor, even after a rematch");
                    }
                    h.assertTrue(Credits.get(a)==start+2500+fight*600,"Assist and rematch payouts");
                } finally {
                    boss.discard();
                }
            }
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="kun")
    public static void saberExchange(GameTestHelper h) {
        var world=h.getLevel();
        var home=Vec3.atCenterOf(h.absolutePos(new BlockPos(2,0,2)).atY(200));
        var kun=ModEntities.EXAR_KUN.get().create(world);
        kun.moveTo(home);
        world.addFreshEntity(kun);
        try (var p=new Fighter(world,home.add(0,0,2.5))) {
            // ServerPlayer ignores attacks before Forge guard events during spawn protection.
            for (int i=0;i<61;i++) p.tick();
            p.live=true;
            p.tickCount=200;
            p.setYRot(180);
            p.setYHeadRot(180);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Sabers.Design.SOLSTICE.item.get()));
            advance(kun,RISE.ticks+1);
            h.assertTrue(BladeDuel.opponents(p,kun),"Both blades must enter the duel");
            p.attack(kun);
            h.assertTrue(kun.getHealth()==kun.getMaxHealth() && BladeDuel.poise(kun)<100,"Frontal attack meets his staff");
            advance(kun,CUT-1);
            p.tickCount+=CUT;
            BladeGuard.input(p,new GuardInput(true,false,0,0,0));
            kun.tick();
            h.assertTrue(p.getHealth()==p.getMaxHealth() && kun.move()==IDLE,"Perfect guard cancels the return cut");
            BladeGuard.drop(p);
            p.attack(kun);
            h.assertTrue(kun.getHealth()<kun.getMaxHealth(),"Saber counter damages Exar Kun");
            kun.begin(STORM,p);
            advance(kun,BOLT);
            h.assertTrue(p.getHealth()<p.getMaxHealth(),"A lit blade cannot automatically catch lightning");
            h.succeed();
        } finally { kun.discard(); }
    }

    private static float phaseFloor(ExarKun kun) {
        return kun.getMaxHealth()*(3-kun.phase())/3;
    }
}
