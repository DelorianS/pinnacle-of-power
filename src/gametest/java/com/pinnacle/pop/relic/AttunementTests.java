package com.pinnacle.pop.relic;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Credits;
import net.minecraft.util.RandomSource;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.Quests;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;

import static com.pinnacle.pop.relic.ForceRelic.*;
import static com.pinnacle.pop.relic.RelicWire.Action.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class AttunementTests {
    private static ServerPlayer actor(GameTestHelper h,boolean veteran) {
        var l=h.getLevel();
        var p=new ServerPlayer(l.getServer(),l,new GameProfile(UUID.randomUUID(),"Keeper"));
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND),p) {
            @Override public void send(Packet<?> packet) {}
        };
        if (veteran) PowerData.root(p).putInt("galactic_xp",Integer.MAX_VALUE);
        return p;
    }

    @GameTest(template="arena",batch="attunement")
    public static void loadout(GameTestHelper h) {
        var p=actor(h,false);
        var s=Attunement.get(p);
        h.assertTrue(slots(1)==3 && slots(50)==15 && slots(49)==14,"Slot curve");
        float health=p.getMaxHealth();
        h.assertTrue(!s.change(p,EQUIP,CHAIN,0).isEmpty(),"Bypassed quest requirement");
        h.assertTrue(s.change(p,EQUIP,WELL,0).isEmpty() && p.getMaxHealth()==health+2,"Missing heart");
        h.assertTrue(!s.change(p,EQUIP,WELL,0).isEmpty() && s.has(WELL),"Replayed request");
        h.assertTrue(!s.change(p,IMPRINT,WELL,1).isEmpty(),"Unlearned imprint");
        s.change(p,EQUIP,IRON,1);
        s.change(p,EQUIP,EDGE,2);
        h.assertTrue(!s.change(p,EQUIP,HAWK,3).isEmpty() && !s.has(HAWK),"Capacity exceeded");
        var damage=p.damageSources().playerAttack(p);
        RelicCombat.defeat(new LivingDeathEvent(EntityType.COW.create(h.getLevel()),damage));
        h.assertTrue(s.mastery(WELL)==0,"Civilian mastery");
        for (int i=0;i<4;i++) RelicCombat.defeat(new LivingDeathEvent(EntityType.ZOMBIE.create(h.getLevel()),damage));
        h.assertTrue(s.mastery(WELL)==4 && s.mastery(EDGE)==4 && s.mastery(HAWK)==0,"Shared mastery");
        s.change(p,IMPRINT,WELL,3);
        h.assertTrue(p.getMaxHealth()==health && s.has(WELL) && !WELL.in(s.gear) && RelicCombat.regen(p)>1,"Imprint lost or duplicate stats");
        var copy=actor(h,false);
        Attunement.clone(new PlayerEvent.Clone(copy,p,true));
        var after=Attunement.get(copy);
        h.assertTrue(after.gear==s.gear && after.echo==s.echo && after.mastery(WELL)==4,"Death lost progress");
        after.change(copy,EQUIP,WELL,after.revision);
        h.assertTrue(after.echo==0 && copy.getMaxHealth()==health+2,"Move back into equipment");
        h.succeed();
    }

    @GameTest(template="arena",batch="attunement")
    public static void limits(GameTestHelper h) {
        var p=actor(h,false);
        var s=Attunement.get(p);
        for (var r:new ForceRelic[]{WELL,IRON,EDGE,STILL}) {
            s.data.putInt(r.name(),4);
            s.change(p,IMPRINT,r,s.revision);
        }
        h.assertTrue(spent(s.echo)==3 && !s.has(STILL),"Excess Focus accepted");
        Quests.progress(p,Quest.PRISON_BREAK);
        PowerData.root(p).getCompound("quests").getCompound("progress").putInt("PRISON_BREAK",4);
        h.assertTrue(s.change(p,EQUIP,CHAIN,s.revision).isEmpty(),"Prison Break reward");
        var max=actor(h,true);
        var end=Attunement.get(max);
        for (var r:ALL) end.change(max,EQUIP,r,end.revision);
        h.assertTrue(Integer.bitCount(end.gear)==15 && end.level==50,"Veteran slots");
        h.succeed();
    }

    @GameTest(template="arena",batch="attunement")
    public static void bossPools(GameTestHelper h) {
        var l=h.getLevel();
        var bosses=java.util.List.of(ModEntities.BANE_SPIRIT.get().create(l),
                ModEntities.MANDALORE_SPIRIT.get().create(l),ModEntities.ACKLAY.get().create(l));
        var expected=new ForceRelic[]{BANE,MANDO,ACKLAY};
        var random=RandomSource.create(4567);
        int common=WATCH.bit()|DAWN.bit()|WIND.bit();
        for (int index=0;index<3;index++) {
            var boss=bosses.get(index);
            var special=BossRelics.signature(boss);
            h.assertTrue(special==expected[index],"Wrong boss signature");
            int ordinary=0,rare=0,both=0;
            for (int i=0;i<100000;i++) {
                int drop=BossRelics.draw(random,special,0);
                h.assertTrue((drop&~(common|special.bit()))==0 && Integer.bitCount(drop&common)<=1,"Invalid pool");
                if ((drop&common)!=0) ordinary++;
                if (special.in(drop)) rare++;
                if (Integer.bitCount(drop)==2) both++;
            }
            h.assertTrue(Math.abs(ordinary-60000)<800 && Math.abs(rare-7000)<400 && Math.abs(both-4200)<350,
                    "Independent rolls "+ordinary+" / "+rare+" / "+both);
            var p=actor(h,true);
            var s=Attunement.get(p);
            h.assertTrue(!s.change(p,EQUIP,special,0).isEmpty(),"Level bypassed drop");
            for (int i=0;i<200;i++) BossRelics.roll(p,boss,random);
            int mask=s.page(p,"",true).owned();
            h.assertTrue((mask&common)==common && special.in(mask) && Credits.get(p)>0,"Unlock and duplicate credits");
            for (var other:expected) if (other!=special) h.assertTrue(!other.in(mask),"Wrong signature unlock");
            var copy=actor(h,true);
            Attunement.clone(new PlayerEvent.Clone(copy,p,true));
            h.assertTrue(Attunement.get(copy).change(copy,EQUIP,special,0).isEmpty(),"Lost boss drop after death");
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="attunement")
    public static void prism(GameTestHelper h) {
        for (var route:new Quest[]{Quest.MASTER_OF_DAWN,Quest.LORD_OF_ASH}) {
            var p=actor(h,true);
            var s=Attunement.get(p);
            Quests.progress(p,route);
            PowerData.root(p).getCompound("quests").getCompound("progress").putInt(route.name(),route.need);
            h.assertTrue(s.change(p,EQUIP,VAULT,0).isEmpty(),"Vault unlock for "+route);
            p.setHealth(5);
            PowerData.setMana(p,0);
            for (int i=1;i<=4;i++) {
                RelicCombat.defeat(new LivingDeathEvent(EntityType.ZOMBIE.create(h.getLevel()),p.damageSources().playerAttack(p)));
                h.assertTrue(p.getHealth()==(i<3?5:11) && PowerData.mana(p)==(i<3?0:25),"Prism trigger "+i);
            }
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="attunement")
    public static void dockwireRelics(GameTestHelper h) {
        var p=actor(h,false);
        var s=Attunement.get(p);
        h.assertTrue(!s.change(p,EQUIP,CHORUS,0).isEmpty(),"Ledger bypass");
        for (var q:new Quest[]{Quest.LOST_FREQUENCY,Quest.QUIET_MANIFEST}) {
            Quests.progress(p,q);
            PowerData.root(p).getCompound("quests").getCompound("progress").putInt(q.name(),q.need);
        }
        h.assertTrue(s.change(p,EQUIP,LIFELINE,0).isEmpty() && s.change(p,EQUIP,CHORUS,1).isEmpty()
                && CHORUS.in(s.page(p,"",true).equipped()),"High relic bits lost");
        p.setHealth(5);
        PowerData.setMana(p,0);
        RelicCombat.parry(p);
        RelicCombat.parry(p);
        h.assertTrue(p.getHealth()==7 && PowerData.mana(p)==6,"Bell cooldown");
        RelicCombat.defeat(new LivingDeathEvent(EntityType.ZOMBIE.create(h.getLevel()),p.damageSources().playerAttack(p)));
        h.assertTrue(p.getAbsorptionAmount()==4 && s.combo.chorus==0,"Chorus did not spend the echo");
        h.succeed();
    }

    @GameTest(template="arena",batch="attunement")
    public static void combat(GameTestHelper h) {
        var p=actor(h,true);
        var s=Attunement.get(p);
        for (var r:new ForceRelic[]{SURGE,SECOND,IRON}) s.change(p,EQUIP,r,s.revision);
        var mob=EntityType.ZOMBIE.create(h.getLevel());
        for (int i=1;i<=3;i++) {
            var hit=new LivingHurtEvent(mob,p.damageSources().playerAttack(p),10);
            RelicCombat.strike(hit);
            h.assertTrue(Math.abs(hit.getAmount()-(i==3?13.5:10))<.01,"Third hit timing");
        }
        h.assertTrue(!s.change(p,EQUIP,SURGE,s.revision).isEmpty(),"Combat swap");
        var src=p.damageSources().mobAttack(mob);
        var hit=new LivingHurtEvent(p,src,10);
        RelicCombat.strike(hit);
        h.assertTrue(Math.abs(hit.getAmount()-9.2)<.01,"Iron Vow");
        var lethal=new LivingDamageEvent(p,src,50);
        RelicCombat.protect(lethal);
        h.assertTrue(p.getHealth()-lethal.getAmount()==2,"Second Sun threshold");
        var repeat=new LivingDamageEvent(p,src,50);
        RelicCombat.protect(repeat);
        h.assertTrue(repeat.getAmount()==50,"Second Sun cooldown");
        h.succeed();
    }
}
