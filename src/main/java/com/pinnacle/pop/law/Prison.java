package com.pinnacle.pop.law;

import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.city.Furnishings;
import com.pinnacle.pop.city.NightLine;
import com.pinnacle.pop.identity.PlayerIdentity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Coruscant's cell block. The sentence, including job progress, travels with the Watch case. */
public final class Prison {
    private Prison() {}

    static BlockPos at(int x,int y,int z) { return Coruscant.PRISON.offset(x,y,z); }

    public enum Station {
        DESK("Republic Prison  •  Visitors",0,1,44),
        MESS("North  •  Mess",0,11,-20),
        WORKSHOP("East  •  Workshop",20,11,0),
        INFIRMARY("West  •  Infirmary",-20,11,0),
        LAUNDRY("South  •  Laundry",0,11,20),
        GRATE("Exhaust  •  Night Line",-2,12,34);

        public final String label;
        public final BlockPos pos;

        Station(String label,int x,int y,int z) {
            this.label=label;
            this.pos=Coruscant.PRISON.offset(x,y,z);
        }

        public boolean present(Level level) {
            return level.hasChunkAt(pos) && level.getBlockState(pos)==Furnishings.state(
                    this==GRATE ? "pinnacleofpower:exhaust_rotor" : "pinnacleofpower:dispatch_scope");
        }
    }

    private static final Station[] STATIONS=Station.values();
    private static final BlockPos VISITOR=at(0,11,11), EXIT=at(0,1,46);
    private static final BlockPos[] CELLS={at(-15,11,-15),at(15,11,15),at(-15,11,15),at(15,11,-15)};

    static boolean present(ServerLevel level) {
        return Police.capital(level) && Station.MESS.present(level);
    }

    /** Old chunks, custom generators and tight world borders must never strand an inmate. */
    private static boolean intakeOpen(ServerLevel level) {
        for (var station:STATIONS) {
            if (!level.getWorldBorder().isWithinBounds(station.pos)) return false;
            level.getChunkAt(station.pos);
            if (!station.present(level) || !Coruscant.prisonFoundation(level,station.pos)) return false;
        }
        // A partially explored old save can have a row of original towers between the desks.
        for (int x=-2;x<=1;x++) for (int z=-2;z<=2;z++) {
            var check=at(16*x,0,16*z);
            level.getChunkAt(check);
            if (!Coruscant.prisonFoundation(level,check)) return false;
        }
        return true;
    }

    static int seconds(int rank,boolean voluntary) {
        return (30+15*rank)*(voluntary ? 1 : 2);
    }

    static boolean book(ServerPlayer p,CompoundTag r,boolean voluntary) {
        if (!intakeOpen(p.serverLevel()) || !toCell(p)) {
            say(p,"Republic Prison unavailable. Serving a short local hold.",ChatFormatting.GOLD);
            return false;
        }
        r.put("prison",new CompoundTag());
        r.putInt("custody",20*seconds(Police.heat(r),voluntary));
        r.remove("tip");
        r.remove("tipUntil");
        p.playNotifySound(SoundEvents.IRON_DOOR_CLOSE,SoundSource.PLAYERS,.7f,.72f);
        update(p,r);
        brief(p,r);
        return true;
    }

    static boolean toCell(ServerPlayer p) {
        int start=Math.floorMod(p.getUUID().hashCode(),CELLS.length);
        for (int i=0;i<CELLS.length;i++) {
            var cell=CELLS[(start+i)%CELLS.length];
            if (move(p,cell,(float)Math.toDegrees(Math.atan2(cell.getX()-Coruscant.PRISON.getX(),
                    Coruscant.PRISON.getZ()-cell.getZ())))) return true;
        }
        return move(p,VISITOR,180);
    }

    /** Leave room to move around the bunk, but enforce the assigned threshold on the server. */
    private static void lockdown(ServerPlayer p,CompoundTag r,CompoundTag s) {
        s.remove("run");
        s.remove("cover");
        s.remove("pressed");
        var cell=BlockPos.of(s.getLong("lockedCell"));
        var pos=p.blockPosition().subtract(cell);
        if (!s.contains("lockedCell") || Math.abs(pos.getX())>2 || Math.abs(pos.getZ())>2
                || pos.getY()<0 || pos.getY()>3 || p.isInWall()) {
            if (!toCell(p)) {
                r.putInt("custody",1);
                return;
            }
            cell=p.blockPosition();
            s.putLong("lockedCell",cell.asLong());
        }
        if (p.tickCount%5==0 && !cell.equals(VISITOR)) {
            int dx=Integer.signum(Coruscant.PRISON.getX()-cell.getX());
            int dz=Integer.signum(Coruscant.PRISON.getZ()-cell.getZ());
            var door=cell.offset(3*dx,1,3*dz).getCenter();
            p.serverLevel().sendParticles(p,DustParticleOptions.REDSTONE,false,door.x,door.y,door.z,14,.34,.77,.34,0);
        }
    }

    static boolean inside(BlockPos pos) {
        var local=pos.subtract(Coruscant.PRISON);
        int x=local.getX(), y=local.getY(), z=local.getZ();
        return y>=11 && y<=22 && (Math.abs(x)<=22 && Math.abs(z)<=22 && Math.abs(x)+Math.abs(z)<=35
                || x>=-9 && x<=8 && z>=21 && z<=35 && y<=13);
    }

    private static boolean move(ServerPlayer p,BlockPos pos,float yaw) {
        var level=p.serverLevel();
        if (!level.getWorldBorder().isWithinBounds(pos) || level.isOutsideBuildHeight(pos)) return false;
        level.getChunkAt(pos);
        var dest=Vec3.atBottomCenterOf(pos);
        var box=p.getDimensions(Pose.STANDING).makeBoundingBox(dest);
        var floor=level.getBlockState(pos.below());
        if (!floor.getFluidState().isEmpty() || floor.is(Blocks.MAGMA_BLOCK) || floor.is(Blocks.CACTUS)
                || floor.is(Blocks.CAMPFIRE) || floor.is(Blocks.SOUL_CAMPFIRE)
                || !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())
                || !level.noCollision(p,box) || level.noCollision(p,box.move(0,-.08,0))) return false;
        if (p.isPassenger()) p.stopRiding();
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        p.teleportTo(level,dest.x,dest.y,dest.z,yaw,0);
        return true;
    }

    static void release(ServerPlayer p,CompoundTag r) {
        if (!Police.capital(p.level())) return;
        var a=r.getCompound("anchor");
        if (Coruscant.CITY.toString().equals(a.getString("world"))) {
            var origin=BlockPos.containing(a.getDouble("x"),a.getDouble("y"),a.getDouble("z"));
            if (!inside(origin) && move(p,origin,p.getYRot())) return;
        }
        if (!move(p,Coruscant.PORT,0)) move(p,EXIT,0);
    }

    static void escape(ServerPlayer p,CompoundTag r) {
        var landing=new BlockPos(96,NightLine.FLOOR+1,26);
        if (!move(p,landing,180) && !move(p,landing.north(8),180)) {
            say(p,"The chute is blocked. The crew will still process your release.",ChatFormatting.GOLD);
            return;
        }
        // Keep open charges and identified disguises. An escape is a new incident, never a pardon.
        var s=r.getCompound("prison");
        r.remove("prison");
        r.remove("custody");
        r.remove("anchor");
        r.remove("located");
        r.remove("stun");
        r.remove("lost");
        r.putInt("level",Math.max(2,Police.heat(r)));
        PlayerIdentity.addCrime(p,"Prison escape - Coruscant");
        WatchUpdate.clear(p);
        p.playNotifySound(SoundEvents.IRON_TRAPDOOR_OPEN,SoundSource.PLAYERS,.7f,.7f);
        PrisonReunion.meet(p,Breakout.Ally.NIX.joined(s),Breakout.Ally.PELL.joined(s));
        say(p,"Night Line • Lose the Watch for 4s. Stay more than five blocks from inspectors or break sight.",ChatFormatting.GOLD);
    }

    static void tick(ServerPlayer p,CompoundTag r) {
        if (p.isPassenger()) p.stopRiding();
        if (!Police.capital(p.level())) {
            // Death can respawn a player on another world. Finish there under the local restraint rules.
            r.remove("prison");
            r.remove("anchor");
            r.putInt("custody",Math.min(r.getInt("custody"),Police.FORCED));
            return;
        }
        var s=r.getCompound("prison");
        if (r.getInt("custody")%10==0) update(p,r);
        var alarm=PrisonAlert.get(p.serverLevel());
        long now=p.serverLevel().getGameTime();
        if (alarm.phase(now)==PrisonAlert.Phase.LOCKDOWN) {
            lockdown(p,r,s);
            return;
        }
        s.remove("lockedCell");
        boolean missed=s.getInt("run")>0 && alarm.sealed(now,s);
        if (missed) {
            s.remove("run");
            s.remove("cover");
            say(p,"The guards sealed your vent during lockdown. Start again at laundry.",ChatFormatting.GOLD);
        }
        if (missed || !inside(p.blockPosition()) || p.isInWall()) {
            if (!toCell(p)) r.putInt("custody",1);
            return;
        }
        PrisonDetail.tick(p,s);
    }

    static void update(ServerPlayer p,CompoundTag r) {
        var level=p.serverLevel();
        int alert=PrisonAlert.get(level).display(level.getGameTime());
        WatchUpdate.show(p,WatchUpdate.Phase.HELD,Math.max(1,Police.heat(r)),alert,(r.getInt("custody")+19)/20,false);
    }

    static void reduce(ServerPlayer p,int seconds) {
        var r=Police.record(p);
        r.putInt("custody",Math.max(1,r.getInt("custody")-seconds*20));
        update(p,r);
        p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.PLAYERS,.6f,1.3f);
    }

    static void say(ServerPlayer p,String text,ChatFormatting color) {
        p.sendSystemMessage(Component.literal(text).withStyle(color));
    }

    static void brief(ServerPlayer p,CompoundTag r) {
        say(p,"Republic Prison   •   "+(r.getInt("custody")+19)/20+"s online   •   Inventory secured",ChatFormatting.AQUA);
        if (PrisonAlert.phase(p.serverLevel())==PrisonAlert.Phase.LOCKDOWN) {
            say(p,"Lockdown • Stay in your cell. Your release time is unchanged.",ChatFormatting.RED);
            return;
        }
        say(p,"Earn time off at the west infirmary or east workshop, or play Eleven with Pell in the southwest cell.",ChatFormatting.WHITE);
        var s=r.getCompound("prison");
        say(p,PrisonDetail.next(p,s),ChatFormatting.GOLD);
        Breakout.plan(p,s);
    }

    static void directions(ServerPlayer p) {
        say(p,inside(p.blockPosition()) ? "Visit Pell in the southwest cell for a game of Eleven. Use /law leave to return to reception." :
                "Republic Prison • Visit the south desk at "+Station.DESK.pos.toShortString()+".",ChatFormatting.AQUA);
    }

    static int leave(ServerPlayer p) {
        if (Police.capital(p.level()) && !Police.detained(p) && !p.isPassenger() && inside(p.blockPosition())
                && Coruscant.prisonFoundation(p.serverLevel(),p.blockPosition())
                && (move(p,EXIT,0) || move(p,Coruscant.PORT,0))) return 1;
        say(p,"Only visitors inside the cell block can check out.",ChatFormatting.GOLD);
        return 0;
    }

    static boolean use(ServerPlayer p,BlockPos pos,InteractionHand hand) {
        if (!Police.capital(p.level()) || !p.isAlive() || p.isSpectator() || p.distanceToSqr(pos.getCenter())>25) return false;
        for (var station:STATIONS) {
            if (!station.pos.equals(pos) || !station.present(p.level())) continue;
            if (hand!=InteractionHand.MAIN_HAND) return true;
            var phase=PrisonAlert.phase(p.serverLevel());
            if (phase==PrisonAlert.Phase.LOCKDOWN || phase==PrisonAlert.Phase.RIOT && station==Station.DESK) {
                say(p,"Security alert • Visits suspended. Visitors inside can use /law leave.",ChatFormatting.RED);
                return true;
            }
            if (Police.detained(p)) {
                var r=Police.record(p);
                if (r.contains("prison") && inside(p.blockPosition())) PrisonDetail.use(p,r,station);
            } else if (station==Station.DESK) {
                if (Police.wanted(p) || !Custody.canHold(p)) {
                    say(p,"Clear your warrants and stand on solid ground to enter.",ChatFormatting.GOLD);
                } else if (intakeOpen(p.serverLevel()) && move(p,VISITOR,180)) {
                    directions(p);
                    say(p,"Meet the crew or use the south laundry console to cover a friend's escape.",ChatFormatting.GRAY);
                } else say(p,"Visiting hours suspended. Cell block unavailable.",ChatFormatting.GOLD);
            } else if (inside(p.blockPosition())) {
                if (station==Station.LAUNDRY) PrisonDetail.divert(p);
                else directions(p);
            }
            return true;
        }
        return false;
    }
}
