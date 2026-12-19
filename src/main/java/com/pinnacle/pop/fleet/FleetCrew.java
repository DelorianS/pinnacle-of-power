package com.pinnacle.pop.fleet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.UUID;

/** Invitations are short-lived. An accepted visitor keeps their own return berth across restarts. */
final class FleetCrew {
    private record Invitation(UUID captain,long expiry) {}
    record Visit(UUID captain, ResourceLocation world, Vec3 position, float yaw, float pitch) {}

    private final HashMap<UUID,Invitation> invitations=new HashMap<>();
    private final HashMap<UUID,Visit> passengers=new HashMap<>();

    Visit visit(UUID player) { return passengers.get(player); }
    boolean empty() { return passengers.isEmpty(); }

    boolean invite(UUID captain,UUID guest,long now) {
        if(captain.equals(guest) || passengers.containsKey(captain) || passengers.containsKey(guest)) return false;
        invitations.put(guest,new Invitation(captain,now+20*120));
        return true;
    }

    boolean accept(UUID guest,Visit visit,long now) {
        var invite=invitations.get(guest);
        if(invite==null || !invite.captain.equals(visit.captain) || now>=invite.expiry
                || passengers.containsKey(visit.captain) || passengers.containsKey(guest)) return false;
        invitations.remove(guest);
        passengers.put(guest,visit);
        return true;
    }

    // Only the original ship holds a guest's pass while they are on the pier.
    void resume(UUID guest,Visit ticket) { passengers.put(guest,ticket); }
    boolean leave(UUID guest) { return passengers.remove(guest)!=null; }

    void clearInvites(UUID player) {
        invitations.remove(player);
        invitations.values().removeIf(invite->invite.captain.equals(player));
    }

    void save(CompoundTag root) { root.put("Crew",saveVisits(passengers)); }
    void load(CompoundTag root) { loadVisits(root.getList("Crew",10),passengers); }

    static ListTag saveVisits(HashMap<UUID,Visit> visits) {
        var list=new ListTag();
        visits.forEach((id,v)->{
            var entry=new CompoundTag();
            entry.putUUID("Guest",id);
            entry.putUUID("Captain",v.captain);
            entry.putString("World",v.world.toString());
            entry.putDouble("X",v.position.x);
            entry.putDouble("Y",v.position.y);
            entry.putDouble("Z",v.position.z);
            entry.putFloat("Yaw",v.yaw);
            entry.putFloat("Pitch",v.pitch);
            list.add(entry);
        });
        return list;
    }

    static void loadVisits(ListTag list,HashMap<UUID,Visit> visits) {
        for(var raw:list) {
            var entry=(CompoundTag)raw;
            var pos=new Vec3(entry.getDouble("X"),entry.getDouble("Y"),entry.getDouble("Z"));
            var visit=new Visit(entry.getUUID("Captain"),ResourceLocation.parse(entry.getString("World")),
                    pos,entry.getFloat("Yaw"),entry.getFloat("Pitch"));
            visits.put(entry.getUUID("Guest"),visit);
        }
    }
}
