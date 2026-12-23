package com.pinnacle.pop.campaigns;

import com.pinnacle.pop.armor.Armory;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.story.Praxis;
import com.pinnacle.pop.fleet.TroopTransport;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.util.Reward;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.*;
import static com.pinnacle.pop.campaigns.Briefing.*;
import static com.pinnacle.pop.campaigns.FrontTrooper.Role.*;

/** A run lives only on its owning server. Its clock advances in five-tick steps. */
final class Operation {
    static final class Service {
        int kills, outside;
        float damage;
    }
    final ServerLevel level;
    final Battlefield field;
    final long seed;
    final Briefing plan;
    final Side side;
    final Tier tier;
    final Map<ServerPlayer,Service> members=new LinkedHashMap<>();
    private final Set<UUID> roster=new HashSet<>();
    final List<FrontTrooper> units=new ArrayList<>();
    final List<Objective> objectives=new ArrayList<>();
    final List<BlockPos> strikes=new ArrayList<>();
    private final Random random;
    private TroopTransport transport;
    private ServerPlayer carrier;
    FrontTrooper commander;
    SaberDuelist duelist;
    private Battlefield.Post firstPost;
    private boolean duelWon;
    private int elapsed, impact, nextStrike=300;
    private boolean reserve;
    boolean intel, closed;

    Operation(ServerPlayer captain,Side side,Tier tier,Battlefield field,long seed) {
        this.level=captain.serverLevel();
        this.field=field;
        this.seed=seed;
        this.plan=Briefing.roll(seed);
        this.side=side;
        this.tier=tier;
        this.random=new Random(seed);
        members.put(captain,new Service());
        roster.add(captain.getUUID());
        for (int i=0;i<3;i++) objectives.add(new Objective(plan.orders().get(i),field.posts().get(i)));
    }

    boolean contains(ServerPlayer p) { return !closed && members.containsKey(p); }
    boolean taken(Order order) {
        for (var point:objectives) if (point.order==order) return point.secured;
        return false;
    }
    int secured() { return (int)objectives.stream().filter(o->o.secured).count(); }
    int remaining() { return tier.seconds-elapsed/20; }

    void tell(String line) {
        for (var p:members.keySet()) Reward.CONTRACT.send(p,plan.name(),line);
    }
    private void cue(net.minecraft.sounds.SoundEvent sound, float pitch) {
        for (var p:members.keySet()) p.playNotifySound(sound,SoundSource.PLAYERS,.65f,pitch);
    }
    boolean deploy() {
        for (var objective:objectives) {
            for (int i=0;i<3+tier.ordinal();i++) {
                var role=i==0 && objective.order==Order.BATTERY ? HEAVY :
                        i==1 && plan.condition()==Condition.CROSSFIRE ? MARKSMAN :
                        i==1 && plan.condition()==Condition.VANGUARD ? HEAVY : RIFLE;
                var guard=spawn(objective.post,role,false,false,
                        i==0 && objective.order==Order.BATTERY ? "Flak gunner" : null);
                if (guard==null) return false;
                objective.guard.add(guard);
            }
        }
        if (side==Side.REPUBLIC) transport=TroopTransport.dispatch(level,field.rally());
        if (transport==null) relief(field.rally(),2);
        tell(side==Side.REPUBLIC
                ? "Praxis, a dark side order from the Unknown Regions, fights for the Separatists. Take a post to draw out their blade."
                : "Praxis liaison  /  We sent the Jedi a false flight log. Take a post and they’ll come looking for it.");
        tell("Squadmates can use /campaigns join until the first capture. Sneak at the violet signal for intel.");
        cue(Arsenal.LAUNCH.get(),.92f);
        broadcast();
        return true;
    }

    String joinIssue(ServerPlayer p) {
        String reason=Campaigns.available(p,side,tier);
        if (!reason.isEmpty()) return reason;
        if (roster.contains(p.getUUID())) return "You already left this operation.";
        if (secured()!=0 || roster.size()>=4) return "Squad full or already past the first capture.";
        return "";
    }
    void join(ServerPlayer p) {
        if (!roster.add(p.getUUID())) return;
        members.put(p,new Service());
        for (var point:objectives) {
            var unit=spawn(point.post,RIFLE,false,false,null);
            if (unit!=null) point.guard.add(unit);
        }
        tell(p.getScoreboardName()+" joined. Enemy patrols reinforced.");
        broadcast();
    }
    void remove(ServerPlayer p,String why) {
        if (members.remove(p)==null) return;
        if (carrier==p) {
            carrier=null;
            tell("Power cell returned to its depot.");
        }
        clearHud(p);
        Reward.QUEST.send(p,plan.name(),why);
        if (why.equals("Lost in action.")) {
            String tip=commander!=null && commander.isAlive() ? "Take out the officer first to stop orbital fire."
                    : duelist!=null && !duelWon ? "Fall back to your squad after the first capture. Let them cover the duel."
                    : "Fight from cover. Clear a post before moving into its capture ring.";
            p.sendSystemMessage(Reward.link(Reward.QUEST.line("After action",Component.literal(tip+"  [Retry]")),
                    "/campaigns","Review a new operation after respawning"));
        }
        if (members.isEmpty()) finish(false,why);
    }

    ServerPlayer closest(Vec3 where) {
        ServerPlayer best=null;
        double distance=Double.MAX_VALUE;
        for (var p:members.keySet()) {
            if (!p.isAlive() || p.isSpectator() || p.level()!=level) continue;
            double d=p.distanceToSqr(where);
            if (d<distance) { distance=d; best=p; }
        }
        return best;
    }

    LivingEntity target(FrontTrooper actor,int radius) {
        LivingEntity best=null;
        double range=radius*radius;
        if (!actor.ally()) {
            for (var p:members.keySet()) {
                if (!p.isAlive() || p.isCreative() || p.isSpectator() || p.level()!=level) continue;
                double d=actor.distanceToSqr(p);
                if (d<range && actor.hasLineOfSight(p)) { best=p; range=d; }
            }
        }
        for (var u:units) {
            if (!u.isAlive() || !actor.opposes(u)) continue;
            double d=actor.distanceToSqr(u);
            if (d<range && actor.hasLineOfSight(u)) { range=d; best=u; }
        }
        return best;
    }

    void record(ServerPlayer p,float damage,boolean kill) {
        var service=members.get(p);
        if (service==null) return;
        service.damage+=damage;
        if (kill) service.kills++;
    }

    private FrontTrooper spawn(Battlefield.Post post, FrontTrooper.Role role,boolean friendly,boolean mobile,String title) {
        var army=friendly ? side : side.opposite();
        var unit=(army==Side.REPUBLIC ? FrontTrooper.CLONE : FrontTrooper.DROID).get().create(level);
        if (unit==null) return null;
        int offset=random.nextInt(post.pads().size());
        for (int i=0;i<post.pads().size();i++) {
            var feet=post.pads().get((i+offset)%post.pads().size());
            if (!Battlefield.clear(level,feet)) continue;
            unit.moveTo(Vec3.atBottomCenterOf(feet));
            if (!level.noCollision(unit) || !level.getEntitiesOfClass(LivingEntity.class,unit.getBoundingBox()).isEmpty()) continue;
            unit.assign(this,role,post.at(),mobile,title);
            if (!level.addFreshEntity(unit)) return null;
            units.add(unit);
            return unit;
        }
        return null;
    }

    private void relief(BlockPos center,int count) {
        reinforce(center,4,count,true);
    }

    private void reinforce(BlockPos center,int radius,int count,boolean friendly) {
        var pads=new ArrayList<BlockPos>();
        for (int i=0;i<16;i++) {
            double a=i*Math.PI/8;
            var point=center.offset((int)Math.round(radius*Math.sin(a)),0,(int)Math.round(radius*Math.cos(a)));
            if (!level.hasChunkAt(point)) continue;
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,point.getX(),point.getZ());
            if (Math.abs(y-center.getY())<=3) pads.add(point.atY(y));
        }
        if (pads.isEmpty()) return;
        var landing=new Battlefield.Post(center,pads);
        for (int i=0;i<count;i++) spawn(landing,RIFLE,friendly,true,null);
    }

    final class Objective {
        final Order order;
        final Battlefield.Post post;
        final List<FrontTrooper> guard=new ArrayList<>();
        int progress;
        boolean secured, counterattack;
        Objective(Order order,Battlefield.Post post) { this.order=order; this.post=post; }
        void update() {
            if (secured) return;
            var at=post.at();
            var p=closest(Vec3.atCenterOf(at));
            boolean near=p!=null && at.closerToCenterThan(p.position(),5);
            boolean complete=false;
            switch (order) {
                case RELAY -> {
                    boolean slice=members.keySet().stream().anyMatch(m->m.isShiftKeyDown() && at.closerToCenterThan(m.position(),5));
                    progress=slice ? progress+5 : 0;
                    complete=progress>=60;
                }
                case BEACON -> {
                    progress=near ? progress+5 : Math.max(0,progress-5);
                    if (progress>=80 && !counterattack) {
                        counterattack=true;
                        tell("Landing signal intercepted. Hold the perimeter!");
                        reinforce(at,16,2,false);
                    }
                    complete=progress>=300;
                }
                case CELL -> {
                    if (carrier==null) for (var m:members.keySet()) {
                        if (!m.isShiftKeyDown() || !at.closerToCenterThan(m.position(),5)) continue;
                        carrier=m;
                        tell(m.getScoreboardName()+" has the power cell. Take it back to HQ.");
                        cue(Arsenal.CHARGE.get(),1.1f);
                        break;
                    }
                    complete=carrier!=null && field.rally().closerToCenterThan(carrier.position(),5);
                }
                case BUNKER -> complete=guard.stream().allMatch(u->u.getHealth()<=0);
                case BATTERY -> complete=guard.get(0).getHealth()<=0;
                default -> throw new IllegalStateException("Invalid field objective");
            }
            if (!complete) return;
            secured=true;
            if (firstPost==null) {
                firstPost=post;
                if (tier==Tier.PATROL) {
                    for (var member:members.keySet()) member.heal(6);
                    tell("Field medics restored up to three hearts. Regroup before the duel.");
                }
            }
            if (order==Order.CELL) carrier=null;
            if (order==Order.BATTERY) relief(at,2);
            if (order==Order.BEACON) {
                for (var m:members.keySet()) m.heal(10);
                for (var u:units) if (u.ally()) u.heal(10);
            }
            if (order==Order.BUNKER && commander!=null) commander.getAttribute(Attributes.ARMOR).setBaseValue(0);
            if (plan.condition()==Condition.RESERVES)
                reinforce(at,16,2,false);
            tell(order.title+" secured. "+order.perk+".");
            if (secured()==3 && !intel) tell("All posts linked. Cipher located. Sneak at the violet signal for S rank.");
            cue(Arsenal.READY.get(),1.16f);
        }

        WarTable.Mark mark() {
            var at=post.at();
            if (order==Order.CELL && carrier!=null) return new WarTable.Mark(Order.HQ,field.rally(),0);
            if (order==Order.BATTERY) at=guard.get(0).blockPosition();
            if (order==Order.BUNKER) {
                var last=guard.stream().filter(LivingEntity::isAlive).toList();
                if (last.size()==1) at=last.get(0).blockPosition();
                return new WarTable.Mark(order,at,100*(guard.size()-last.size())/guard.size());
            }
            return new WarTable.Mark(order,at,progress*100/(order==Order.RELAY ? 60 : 300));
        }
    }

    private void challenge() {
        if (duelWon || firstPost==null) return;
        if (duelist!=null) {
            if (duelist.getHealth()<=0) {
                duelWon=true;
                tell(side==Side.REPUBLIC ? "Praxis blade down. Their flight log points to a Separatist command ship."
                        : "Praxis liaison  /  Jedi down. We’ve burned the decoy log. The convoy routes are ours.");
                return;
            }
            if (duelist.isRemoved() || duelist.level()!=level || !field.rally().closerToCenterThan(duelist.position(),88)) {
                finish(false,"Duelist lost beyond the front. Regroup on open ground.");
                return;
            }
            if (!(duelist.getTarget() instanceof ServerPlayer target) || !contains(target) || !duelist.canAttack(target))
                duelist.setTarget(closestFighter(duelist.position()));
            return;
        }
        boolean republic=side==Side.REPUBLIC;
        var blade=switch (tier) {
            case PATROL -> republic ? Praxis.Blade.RUNNER : Praxis.Blade.KNIGHT;
            case ASSAULT -> republic ? Praxis.Blade.BREAKER : Praxis.Blade.KNIGHT;
            case SIEGE -> republic ? Praxis.Blade.PREFECT : Praxis.Blade.MASTER;
        };
        String name=switch (tier) {
            case PATROL -> republic ? "Twin Fang" : "Pathfinder";
            case ASSAULT -> republic ? "Linebreaker" : "Vanguard";
            case SIEGE -> republic ? "Prefect" : "Battlemaster";
        };
        int hp=32+12*tier.ordinal()+8*(members.size()-1);
        // Prefer the captured post, then use another surveyed approach if the squad built over it.
        for (var post:List.of(firstPost,field.posts().get(3))) for (var pad:post.pads()) {
            if (!Battlefield.clear(level,pad)) continue;
            var target=closestFighter(Vec3.atBottomCenterOf(pad));
            if (target!=null && pad.closerToCenterThan(target.position(),3)) continue;
            duelist=Praxis.deploy(level,pad,blade,name,hp,this::contains,target);
            if (duelist==null) continue;
            tell(duelist.getName().getString()+" has entered the field. Defeat the duelist and the officer to win.");
            cue(Arsenal.READY.get(),.68f);
            return;
        }
        finish(false,"No clear ground for the duel. Regroup in the open.");
    }

    private ServerPlayer closestFighter(Vec3 at) {
        return members.keySet().stream().filter(p->p.isAlive() && !p.isCreative() && !p.isSpectator() && p.level()==level)
                .min(Comparator.comparingDouble(p->p.distanceToSqr(at))).orElse(null);
    }

    private void command() {
        var position=field.posts().get(3);
        if (commander==null) {
            commander=spawn(position,COMMANDER,false,false,side==Side.REPUBLIC ? "Tactical droid  /  KX-7" : "Clone marshal  /  CT-906");
            if (commander==null) { finish(false,"Enemy command withdrew. Deployment area obstructed."); return; }
            if (taken(Order.BUNKER)) commander.getAttribute(Attributes.ARMOR).setBaseValue(0);
            for (int i=0;i<2+tier.ordinal();i++) spawn(position,i==0 ? HEAVY : RIFLE,false,false,null);
            tell("Command exposed. Eliminate the officer"+(secured()<3 ? " or secure the last objective first." : "."));
            cue(Arsenal.SALVO.get(),.82f);
            if (tier==Tier.SIEGE) tell("Crossfire! Dodge along the line toward or away from the officer.");
            nextStrike=elapsed+100;
        }
        if (commander.getHealth()<=0) {
            if (duelWon) finish(true,"");
            return;
        }
        if (!reserve && commander.getHealth()<=commander.getMaxHealth()*.5f) {
            reserve=true;
            if (!taken(Order.CELL)) {
                tell("Command is calling in reserves!");
                for (int i=0;i<2+tier.ordinal();i++) spawn(position,RIFLE,false,true,null);
            }
        }
    }

    private void bombard() {
        if (!strikes.isEmpty() && elapsed>=impact) {
            for (var at:strikes) {
                // A concussive strike never calls Level.explode or hits anyone outside this squad.
                for (var p:List.copyOf(members.keySet())) if (at.closerToCenterThan(p.position(),4))
                    p.hurt(level.damageSources().explosion(null,commander),6+2*tier.ordinal());
                level.playSound(null,at,Arsenal.COLLAPSE.get(),SoundSource.HOSTILE,.85f,1.3f);
            }
            strikes.clear();
        }
        if (elapsed<nextStrike || commander==null && plan.condition()!=Condition.BARRAGE) return;
        for (var p:members.keySet()) if (strikes.stream().noneMatch(at->at.closerThan(p.blockPosition(),8)))
            strikes.add(p.blockPosition());
        // In Siege, bracket each fighter across the line to command. Move toward or
        // away from the officer. Keep every circle visible for the entire warning.
        if (tier==Tier.SIEGE && commander!=null) {
            for (var at:List.copyOf(strikes)) {
                boolean alongX=Math.abs(at.getX()-commander.getX()) >= Math.abs(at.getZ()-commander.getZ());
                for (int side:new int[]{-6,6}) {
                    var flank=alongX ? at.offset(0,0,side) : at.offset(side,0,0);
                    if (strikes.stream().noneMatch(mark->mark.closerThan(flank,4))) strikes.add(flank);
                }
            }
        }
        impact=elapsed+(tier==Tier.PATROL ? 65 : 50);
        nextStrike=elapsed+(commander==null ? 340 : tier==Tier.SIEGE ? 170 : 210);
        cue(Arsenal.CHARGE.get(),.65f);
    }

    void tick() {
        if (closed) return;
        elapsed+=5;
        if (remaining()<=0 || level.getDifficulty()==Difficulty.PEACEFUL) { finish(false,"Operation expired."); return; }
        for (var p:List.copyOf(members.keySet())) {
            if (p.level()!=level || !p.isAlive() || p.isRemoved() || p.isSpectator() || Police.detained(p)
                    || !contract(p).allows(side)) { remove(p,"Deployment ended."); continue; }
            var stats=members.get(p);
            if (field.rally().closerToCenterThan(p.position(),78)) stats.outside=0;
            else if ((stats.outside+=5)>=200) remove(p,"Left the combat zone.");
            else if (stats.outside%20==5) Reward.QUEST.flash(p,"Return to HQ",Component.literal(field.rally().toShortString()+"  •  "+(10-stats.outside/20)+"s"));
        }
        if (closed) return;
        if (units.stream().anyMatch(u->!u.ally() && (u.level()!=level || u.isRemoved() && u.getHealth()>0))) {
            finish(false,"The front unloaded. Find open ground closer to the squad.");
            return;
        }
        if (transport!=null && elapsed==TroopTransport.DEPLOY) relief(field.rally(),2);
        if (!intel && members.keySet().stream().anyMatch(p->p.isShiftKeyDown() && field.intel().closerToCenterThan(p.position(),3))) {
            intel=true;
            tell(side==Side.REPUBLIC
                    ? "Cipher decoded  /  A payment to Praxis. Every pilot on the evacuation run is listed by name. Bonus salvage on victory."
                    : "Praxis cipher  /  Keep the cargo. Send us the names of the pilots who flew the chart out. Bonus salvage on victory.");
            cue(Arsenal.READY.get(),1.5f);
        }
        for (var point:objectives) point.update();
        challenge();
        if (closed) return;
        if (secured()>=2) command();
        if (closed) return;
        if (commander==null || commander.isAlive()) bombard();
        else strikes.clear();
        if (!closed) broadcast();
    }

    private void broadcast() {
        var signals=new ArrayList<WarTable.Mark>();
        for (var point:objectives) if (!point.secured) signals.add(point.mark());
        if (duelist!=null && !duelWon) signals.add(new WarTable.Mark(side==Side.REPUBLIC ? Order.PRAXIS : Order.JEDI,
                duelist.blockPosition(),Math.round(duelist.getHealth()*100/duelist.getMaxHealth())));
        if (commander!=null && commander.isAlive()) signals.add(new WarTable.Mark(Order.COMMAND,commander.blockPosition(),
                Math.round(commander.getHealth()*100/commander.getMaxHealth())));
        for (var p:members.keySet()) {
            var marks=new ArrayList<>(signals);
            if (!intel && (secured()==3 || field.intel().closerToCenterThan(p.position(),15))) marks.add(new WarTable.Mark(Order.INTEL,field.intel(),0));
            WarTable.send(p,new WarTable.Pulse(level.dimension().location(),side,remaining(),secured(),members.get(p).kills,
                    members.size(),intel,Math.min(8,(int)members.get(p).damage),marks,List.copyOf(strikes)));
        }
    }
    private void clearHud(ServerPlayer p) {
        WarTable.send(p,new WarTable.Pulse(level.dimension().location(),side,0,0,0,0,false,0,List.of(),List.of()));
    }

    static int score(int secured,boolean intel,int secondsLeft,Tier tier) {
        return 60+(secured==3 ? 15 : 0)+(intel ? 15 : 0)+(secondsLeft>=tier.seconds/2 ? 10 : 0);
    }
    public static String grade(int points) { return points>=100 ? "S+" : points>=90 ? "S" : points>=75 ? "A" : "B"; }

    private void pay(ServerPlayer p,Service service) {
        if (service.damage<8 || service.outside>0 || !contract(p).allows(side)) {
            Reward.QUEST.send(p,plan.name(),"No payout. Stay on the field and deal at least 8 damage.");
            return;
        }
        int points=score(secured(),intel,remaining(),tier);
        var log=Campaigns.history(p);
        log.putInt("wins",log.getInt("wins")+1);
        log.putInt("best",Math.max(log.getInt("best"),points));
        log.putInt("best_" + tier.name(), Math.max(Campaigns.best(p,tier), points));
        int paid=Credits.add(p,tier.credits*points/60);
        int xp=tier.xp*points/60;
        GalacticLevel.award(p,xp);
        var plate=tier==Tier.PATROL ? Armory.PLASTOID.get() : Armory.DURASTEEL.get();
        int count=1+(intel ? 1 : 0)+(points==100 ? 1 : 0);
        ItemHandlerHelper.giveItemToPlayer(p,new ItemStack(plate,count));
        Reward.VICTORY.send(p,plan.name()+"  /  "+grade(points),points+"/100  •  "+service.kills+" kills  •  "+secured()+"/3 posts  •  "+(intel?"Intel recovered":"Intel missed"));
        Reward.LOOT.send(p,"Field pay",Reward.paid(paid).append("   +"+xp+" XP   +"+count+" ").append(plate.getDescription()));
        if (tier==Tier.SIEGE && points<90) {
            String missed=secured()<3 ? (intel ? "the third post" : "the third post and cipher") : "the cipher";
            Reward.QUEST.send(p,"Siege Crown","Next time secure "+missed+" before both leaders fall. No speed bonus needed.");
        }
        for (var next:Tier.values()) if (next.wins==log.getInt("wins")) Reward.RANK.send(p,"Campaigns",next.title+" unlocked");
        p.sendSystemMessage(Reward.link(Component.literal("§b[Next operation]"),"/campaigns","Open the war table"));
    }

    void finish(boolean victory,String reason) {
        if (closed) return;
        closed=true;
        for (var unit:units) if (!unit.isRemoved()) unit.discard();
        if (duelist!=null && !duelist.isRemoved()) duelist.discard();
        if (transport!=null) transport.discard();
        for (var entry:members.entrySet()) {
            var p=entry.getKey();
            clearHud(p);
            if (victory) pay(p,entry.getValue());
            else Reward.QUEST.send(p,plan.name(),reason);
        }
        members.clear();
    }
}
