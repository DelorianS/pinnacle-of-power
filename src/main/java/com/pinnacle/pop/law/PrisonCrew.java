package com.pinnacle.pop.law;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.WeakHashMap;

/** The block has one shared crew. Trades and work receipts belong to each prisoner's sentence. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class PrisonCrew {
    static final String TAG="pop_prison_crew";
    private static final WeakHashMap<ServerPlayer,CompoundTag> GUEST_GAMES=new WeakHashMap<>();

    private PrisonCrew() {}

    enum Post {
        TARN("Officer Tarn",null,-6,0,Direction.WEST),
        WATCH("Officer Rill",null,6,0,Direction.EAST),
        NIX("Nix • Mechanic",Species.RODIAN_MECHANIC,15,-14,Direction.WEST),
        PILOT("Pell • Play Eleven",Species.DUROS_PILOT,-15,14,Direction.EAST),
        MEDIC("Dr. Lemm",Species.ITHORIAN_BOTANIST,-19,3,Direction.EAST),
        COOK("Odo • Cook",Species.AQUALISH_STEVEDORE,3,-19,Direction.SOUTH),
        FOREMAN("Vossa • Foreman",Species.SELN_SURVEYOR,19,3,Direction.WEST),
        LAUNDRY("Tevi • Laundry",Species.KESH_COURIER,3,19,Direction.NORTH);

        final String label;
        final Species kind;
        final UUID id;
        final BlockPos feet;
        final float yaw;

        Post(String label,Species kind,int x,int z,Direction face) {
            this.label=label;
            this.kind=kind;
            id=UUID.nameUUIDFromBytes(("republic_prison/"+name()).getBytes(StandardCharsets.UTF_8));
            feet=Prison.at(x,11,z);
            yaw=face.toYRot();
        }

        void station(ServerLevel level) {
            if (!level.isPositionEntityTicking(feet) || !level.getWorldBorder().isWithinBounds(feet)
                    || !level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP)) return;
            Mob actor=kind==null ? ModEntities.CORUSCANT_GUARD.get().create(level) : kind.type().create(level);
            if (actor==null) return;
            actor.moveTo(feet,yaw,0);
            if (!level.noCollision(actor) || !level.getEntities(actor,actor.getBoundingBox()).isEmpty()) return;
            actor.setUUID(id);
            actor.setYHeadRot(yaw);
            actor.setYBodyRot(yaw);
            // Keep their usual attention to passersby, but nobody wanders away from a job.
            actor.removeAllGoals(goal -> !(goal instanceof LookAtPlayerGoal || goal instanceof RandomLookAroundGoal));
            actor.setInvulnerable(true);
            actor.setPersistenceRequired();
            actor.addTag(TAG);
            actor.setCustomName(Component.literal(label).withStyle(kind==null ? ChatFormatting.AQUA : ChatFormatting.GOLD));
            actor.setCustomNameVisible(this==TARN || this==NIX || this==PILOT);
            level.addFreshEntity(actor);
        }
    }

    public static boolean member(Entity entity) {
        return entity.getTags().contains(TAG);
    }

    @SubscribeEvent public static void protect(LivingAttackEvent event) {
        if (member(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || !Police.capital(level)) return;
        PrisonAlert.tick(level);
        if (level.getGameTime()%10==0) {
            staff(level);
            PrisonReunion.tick(level);
        }
    }

    static void staff(ServerLevel level) {
        var center=Prison.at(0,11,0);
        boolean open=level.hasNearbyAlivePlayer(center.getX(),center.getY(),center.getZ(),42) && Prison.present(level);
        var phase=PrisonAlert.phase(level);
        for (var post : Post.values()) {
            var actor=level.getEntity(post.id);
            if (actor==null) {
                if (open) post.station(level);
            } else if (member(actor)) {
                boolean deployed=post.kind==null && phase!=PrisonAlert.Phase.QUIET && Prison.inside(actor.blockPosition());
                if (!open || !deployed && !post.feet.closerToCenterThan(actor.position(),1.5)) actor.discard();
            }
        }
        PrisonCrowd.tick(level,open,phase);
    }

    static boolean talk(ServerPlayer p,Entity actor) {
        if (!member(actor)) return false;
        if (p.isSpectator() || !actor.isAlive() || actor.level()!=p.level() || p.distanceToSqr(actor)>25
                || !p.hasLineOfSight(actor) || !Prison.present(p.serverLevel())) return true;
        var phase=PrisonAlert.phase(p.serverLevel());
        if (phase==PrisonAlert.Phase.LOCKDOWN || phase==PrisonAlert.Phase.RIOT && actor instanceof Constable) {
            Prison.say(p,phase==PrisonAlert.Phase.LOCKDOWN ? "Lockdown • No visits or trades." :
                    "The officers are trying to break up the riot!",ChatFormatting.RED);
            return true;
        }
        for (var post : Post.values()) {
            if (!post.id.equals(actor.getUUID()) || !post.feet.closerToCenterThan(actor.position(),1.5)) continue;
            if (actor instanceof Inhabitant citizen) citizen.speakToVisitor();
            else actor.playSound(SoundEvents.NOTE_BLOCK_BIT.value(),.4f,1.25f);
            var sentence=Police.detained(p) && Police.record(p).contains("prison") ? Police.record(p).getCompound("prison") : null;
            String line=sentence==null ? visitor(p,post) : inmate(p,post,sentence);
            p.sendSystemMessage(actor.getName().copy().append(Component.literal("   "+line).withStyle(ChatFormatting.WHITE)));
            break;
        }
        return true;
    }

    /** A pilot's game played with one die. Guests play for bragging rights. */
    private static String eleven(ServerPlayer p,CompoundTag game,boolean inmate) {
        int total=game.getInt("dice");
        boolean prize=inmate && !game.getBoolean("won");
        if (total>=8 && p.isShiftKeyDown()) {
            game.remove("dice");
            if (!prize) return "You banked "+total+". Care for another round?";
            int credit=(total-6)*5;
            game.putBoolean("won",true);
            Breakout.Ally.PELL.befriend(p);
            Prison.reduce(p,credit);
            return "Banked "+total+". I'll cover your next shift. That's "+credit+"s off.";
        }
        int roll=1+p.getRandom().nextInt(6);
        total+=roll;
        if (total>11) {
            game.remove("dice");
            return "Rolled "+roll+" for "+total+". Over eleven! Try again.";
        }
        game.putInt("dice",total);
        String score="Rolled "+roll+" • Total "+total+"/11. ";
        if (total<8) return score+"Use again to roll. Bank 8–11 by sneaking. Over 11 busts.";
        return score+"Sneak + use to bank"+(prize ? " for "+(total-6)*5+"s off" : "")+
                (total<11 ? ", or roll again." : ". Don't push it!");
    }

    private static String visitor(ServerPlayer p,Post post) {
        return switch (post) {
            case TARN, WATCH -> "Visitors stay on this floor. Keep the aisles clear for the medics.";
            case NIX -> Breakout.Ally.NIX.friend(p) ? "You came back! The crew could use a hand. Sneak + use the laundry screen to loop the scanners." :
                    "I wired the fans back on in the Works. They charged me for every minute of clean air.";
            case PILOT -> eleven(p,GUEST_GAMES.computeIfAbsent(p,key->new CompoundTag()),false);
            case MEDIC -> "Another dryer burn. I go through more dressings here than I did on the front.";
            case COOK -> "One bowl per inmate. I count the bowls. What goes into them is my business.";
            case FOREMAN -> "I used to fix landing lights at the port. Now I fix locks from the wrong side.";
            case LAUNDRY -> "Got a friend making a run for it? Use the laundry console to keep the guards busy.";
        };
    }

    private static String inmate(ServerPlayer p,Post post,CompoundTag sentence) {
        return switch (post) {
            case TARN -> {
                if (sentence.getBoolean("credited")) yield "Already logged your run. Check /law for your release time.";
                if (!sentence.getBoolean("favor")) yield "Delivery detail. Take a medkit from the west infirmary to the south laundry. Report back for 20 seconds off.";
                sentence.remove("favor");
                sentence.putBoolean("credited",true);
                Prison.reduce(p,20);
                yield "Tevi says the kit arrived. I took 20 seconds off your sentence.";
            }
            case NIX -> {
                if (p.isShiftKeyDown() && (Breakout.Ally.NIX.friend(p) || !sentence.getBoolean("ration")))
                    yield Breakout.Ally.NIX.invite(p,sentence);
                if (!sentence.getBoolean("ration") && Breakout.Ally.NIX.friend(p))
                    yield "Good to see you. Sneak + use to bring me along. I've still got my wrench.";
                if (sentence.getBoolean("tool")) yield "My wrench fits the laundry grate. Override the lock in the east workshop first.";
                if (!sentence.getBoolean("ration")) yield "They locked me up for turning the Works fans back on. Bring me a spare ration from the north mess. I'll trade you my wrench.";
                sentence.remove("ration");
                sentence.putBoolean("tool",true);
                Breakout.Ally.NIX.befriend(p);
                yield "A hot meal! Take my wrench. Override the lock in the east workshop, then try the laundry grate. You'll hear my fans on the way down.";
            }
            case COOK -> sentence.getBoolean("tool") ? "If Tarn asks, I never saw that wrench." :
                    sentence.getBoolean("ration") ? "Still hot. Nix is in the northeast cell." :
                    "Try the mess console for a spare ration. Nix up in the northeast will want it.";
            case MEDIC -> sentence.getBoolean("favor") || sentence.getBoolean("credited") ? "Tevi will keep both hands thanks to you." :
                    "Pick up a kit at this console. The laundry crew down south need it more than we do.";
            case LAUNDRY -> sentence.getBoolean("credited") ? "Tarn kept his word, then. Glad you got those seconds back." :
                    sentence.getBoolean("favor") ? "Thanks. Find Officer Tarn on the west side of the tower for your time credit." :
                    "The dryer blew again. Use the laundry console if you've got a medkit.";
            case FOREMAN -> "Use the workshop console. The order on the panel matters. Watch all three signals.";
            case WATCH -> "Tarn handles time credits across the floor. I handle the ones who run.";
            case PILOT -> {
                if (p.isShiftKeyDown() && sentence.getInt("dice")<8) yield Breakout.Ally.PELL.invite(p,sentence);
                yield eleven(p,sentence,true);
            }
        };
    }
}
