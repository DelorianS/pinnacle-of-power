package com.pinnacle.pop.construction;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

/** Optional adapter for Axiom 6.2 on Connector. Never apply Axiom edits directly. */
public final class AxiomPlans {
    private static Object field(Object packet,String name) throws ReflectiveOperationException {
        var f=packet.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(packet);
    }

    public static boolean readOnly(Object permission) {
        return permission instanceof Enum<?> kind && switch (kind.name()) {
            case "CHUNK_REQUEST","BLUEPRINT_REQUEST","BLUEPRINT_MANIFEST","USE","EDITOR_USE" -> true;
            default -> false;
        };
    }

    public static void accept(ServerPlayer p,Object packet) {
        var plan=new HashMap<BlockPos,BlockState>();
        try {
            var loader=packet.getClass().getClassLoader();
            boolean single=packet.getClass().getSimpleName().equals("AxiomServerboundSetBlock");
            if (single) {
                int sequence=(int)field(packet,"sequenceId");
                if (sequence>=0) p.connection.ackBlockChangesUpTo(sequence);
            }
            if (!NanoDroids.equipped(p)) {
                NanoDroids.fail(p,"Equip a nano droid in your offhand.");
                return;
            }
            var server=loader.loadClass("com.moulberry.axiom.AxiomServer");
            if (!Boolean.TRUE.equals(server.getMethod("canUseAxiom",ServerPlayer.class).invoke(null,p))) return;
            var permission=loader.loadClass("com.moulberry.axiom.restrictions.AxiomPermission");
            var requested=permission.getField(single ? "BUILD_PLACE" : "BUILD_SECTION").get(null);
            if (!Boolean.TRUE.equals(server.getMethod("hasPermission",ServerPlayer.class,permission).invoke(null,p,requested))) {
                NanoDroids.fail(p,"Axiom building is disabled by this server.");
                return;
            }
            if (single) {
                var blocks=(Map<?,?>)field(packet,"blocks");
                if (blocks.size()>NanoDroids.LIMIT) throw new IllegalArgumentException();
                for (var e:blocks.entrySet()) plan.put(((BlockPos)e.getKey()).immutable(),(BlockState)e.getValue());
            } else {
                if (field(packet,"world")!=p.level().dimension()) throw new IllegalArgumentException();
                var buffer=field(packet,"buffer");
                var type=loader.loadClass("com.moulberry.axiom.world_modification.BlockBuffer");
                if (!type.isInstance(buffer) || (int)type.getMethod("getSectionCount").invoke(buffer)>32
                        || !((Map<?,?>)type.getMethod("blockEntities").invoke(buffer)).isEmpty())
                    throw new IllegalArgumentException();
                int sections=(int)type.getMethod("getSectionCount").invoke(buffer);
                if (!Boolean.TRUE.equals(server.getMethod("consumeDispatchSends",ServerPlayer.class,int.class,int.class)
                        .invoke(null,p,sections,field(packet,"clientAvailableDispatchSends")))) return;
                var consumer=loader.loadClass("com.moulberry.axiom.collections.PositionConsumer");
                type.getMethod("forEach",consumer).invoke(buffer,Proxy.newProxyInstance(loader,new Class<?>[]{consumer},
                        (proxy,method,args)->{
                            if (plan.size()>=NanoDroids.LIMIT) throw new IllegalArgumentException();
                            plan.put(new BlockPos((int)args[0],(int)args[1],(int)args[2]),(BlockState)args[3]);
                            return null;
                        }));
            }
            NanoDroids.submit(p,plan);
        } catch (ReflectiveOperationException | RuntimeException e) {
            NanoDroids.fail(p,"Unsupported plan. Use plain blocks, up to 512 per job.");
        } finally {
            // Clear local predictions. The server publishes real blocks as the drones finish.
            for (var pos:plan.keySet()) if (pos.closerToCenterThan(p.position(),48) && p.level().hasChunkAt(pos))
                p.connection.send(new ClientboundBlockUpdatePacket(p.level(),pos));
        }
    }
}
