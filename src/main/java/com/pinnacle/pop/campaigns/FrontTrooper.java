package com.pinnacle.pop.campaigns;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.registry.Arsenal;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import static com.pinnacle.pop.campaigns.Briefing.*;

/** Temporary combatants share the existing uniforms and weapon system, not civilian or fleet AI. */
public final class FrontTrooper extends PathfinderMob {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, PinnacleOfPower.MODID);
    public static final RegistryObject<EntityType<FrontTrooper>> CLONE = unit("campaign_clone"), DROID = unit("campaign_b1");
    private static RegistryObject<EntityType<FrontTrooper>> unit(String id) {
        return TYPES.register(id, () -> EntityType.Builder.of(FrontTrooper::new,MobCategory.MISC)
                .sized(.6f,1.95f).clientTrackingRange(10).noSave().noSummon().build(id));
    }
    public static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) -> {
            var stats = createMobAttributes().add(Attributes.MAX_HEALTH,18).add(Attributes.ARMOR,3)
                    .add(Attributes.FOLLOW_RANGE,48).add(Attributes.MOVEMENT_SPEED,.28)
                    .add(Attributes.KNOCKBACK_RESISTANCE,.14).build();
            event.put(CLONE.get(),stats);
            event.put(DROID.get(),stats);
        });
    }

    enum Role {
        RIFLE(18,2,23,31,3.2f), HEAVY(31,7,21,40,4.4f),
        MARKSMAN(16,1,35,56,5.5f), COMMANDER(82,10,29,24,4.6f);
        final int health, armor, range, delay;
        final float damage;
        Role(int hp,int armor,int range,int delay,float damage) {
            health=hp; this.armor=armor; this.range=range; this.delay=delay; this.damage=damage;
        }
    }
    Operation battle;
    Role role;
    private BlockPos post;
    private int nextFire, burst;
    private boolean mobile;

    private FrontTrooper(EntityType<? extends FrontTrooper> type,Level level) {
        super(type,level);
        setPersistenceRequired();
    }

    void assign(Operation op, Role duty, BlockPos home, boolean advance, String title) {
        battle=op;
        role=duty;
        post=home;
        mobile=advance;
        boolean friendly=ally();
        int scale=friendly ? 0 : op.tier.ordinal()+op.members.size()-1;
        double hp=duty.health+(duty==Role.COMMANDER ? scale*28 : scale*2);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
        setHealth((float)hp);
        getAttribute(Attributes.ARMOR).setBaseValue(duty.armor);
        nextFire=22+random.nextInt(18);
        if (getType()==DROID.get()) {
            setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(role==Role.MARKSMAN ? Arsenal.DLT19X_SNIPER.get() : Arsenal.KESTREL.get()));
            setDropChance(EquipmentSlot.MAINHAND,0);
        }
        int color=title!=null ? 0xFFCF58 : friendly ? 0x7CFFDA : 0xFF7867;
        String name=title!=null ? title : (getType()==CLONE.get() ? "CT-" : "B1-") + (1000+random.nextInt(9000));
        setCustomName(Component.literal(name).withStyle(s->s.withColor(color)));
        setCustomNameVisible(title!=null || friendly);
    }

    public boolean ally() { return battle!=null && (getType()==CLONE.get())==(battle.side==Side.REPUBLIC); }
    public boolean opposes(Entity other) {
        if (battle==null || battle.closed) return false;
        if (other instanceof FrontTrooper unit) return unit.battle==battle && unit.ally()!=ally();
        return !ally() && other instanceof ServerPlayer p && battle.contains(p);
    }
    @Override public boolean isAlliedTo(Entity other) {
        if (other instanceof FrontTrooper || other instanceof ServerPlayer) return !opposes(other);
        return super.isAlliedTo(other);
    }

    @Override public boolean hurt(DamageSource source,float amount) {
        if (!opposes(source.getEntity())) return false;
        float before=getHealth();
        boolean hit=super.hurt(source,amount);
        if (hit && getHealth()<before && source.getEntity() instanceof ServerPlayer p)
            battle.record(p,before-getHealth(),!isAlive());
        return hit;
    }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override protected void registerGoals() { goalSelector.addGoal(0,new FloatGoal(this)); }

    @Override protected void customServerAiStep() {
        if (battle==null || battle.closed || level()!=battle.level) { discard(); return; }
        if ((tickCount+getId())%10==0) {
            var victim=battle.target(this,role.range+5);
            setTarget(victim);
            Vec3 move=Vec3.atBottomCenterOf(post);
            if (mobile) {
                var leader=battle.closest(position());
                if (leader!=null) move=leader.position();
            }
            if (victim!=null && (mobile || post.closerToCenterThan(victim.position(),18))) {
                if (!hasLineOfSight(victim) || distanceToSqr(victim)>role.range*role.range)
                    move=victim.position();
                else move=position();
            }
            if (distanceToSqr(move)>16) getNavigation().moveTo(move.x,move.y,move.z,1.08);
            else getNavigation().stop();
        }
        LivingEntity victim=getTarget();
        boolean firing=victim!=null && victim.isAlive() && opposes(victim)
                && distanceToSqr(victim)<=role.range*role.range && hasLineOfSight(victim);
        setAggressive(firing);
        if (!firing) { burst=0; return; }
        getLookControl().setLookAt(victim,45,30);
        if (tickCount<nextFire) return;
        if (burst==0) burst=switch(role) { case COMMANDER -> 3; case HEAVY -> 2; default -> 1; };
        nextFire=tickCount+(--burst>0 ? 5 : role.delay+random.nextInt(8));
        boolean rifle=role==Role.MARKSMAN;
        boolean jammed=!ally() && battle.taken(Order.RELAY);
        Vec3 aim=victim.getBoundingBox().getCenter().subtract(getEyePosition().add(0,-.14,0)).normalize();
        float damage=role.damage*(ally() ? .83f : switch (battle.tier) {
            case PATROL -> .8f;
            case ASSAULT -> 1.13f;
            case SIEGE -> 1.26f;
        });
        PlasmaBolt.fire(this,aim,0,getType()==CLONE.get()?0x4AC6FF:0xFF4738,damage,
                rifle ? 2.4f : 1.55f,jammed ? 5.5f : rifle ? .8f : 2.4f,
                rifle ? Arsenal.DLT19X_SHOT.get() : Arsenal.PULSE.get(),0);
        swing(InteractionHand.MAIN_HAND);
    }
}
