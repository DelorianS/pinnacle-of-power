package vale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.IdentityHashMap;
import java.util.Map;

import static vale.LightGrid.*;

@Mod.EventBusSubscriber(modid="valelight", value=Dist.CLIENT)
public final class LightAtlas {
    private static final ResourceLocation ATLAS = new ResourceLocation("valelight", "volume");
    private static final Map<Block, Integer> COLORS = new IdentityHashMap<>();
    private static final LightGrid GRID = new LightGrid();
    private static DynamicTexture atlas;
    private static boolean sampled;
    private static final int[] previous = new int[SIZE];
    private static ClientLevel lastLevel;
    private static int lastX, lastY, lastZ, age;

    // Peak block level in the high, middle or low nibble for red, green or blue.
    private static int palette(Block block) {
        return switch (ForgeRegistries.BLOCKS.getKey(block).toString()) {
            case "pinnacleofpower:cyan_sign" -> 0x1df;
            case "pinnacleofpower:pink_sign" -> 0xf1b;
            case "pinnacleofpower:orange_sign" -> 0xf91;
            case "pinnacleofpower:ice_windows" -> 0x468;
            case "pinnacleofpower:amber_windows" -> 0x974;
            case "pinnacleofpower:transit_pad", "pinnacleofpower:archive_light",
                    "pinnacleofpower:holotable_emitter" -> 0x199;
            case "minecraft:soul_lantern", "minecraft:soul_torch", "minecraft:soul_wall_torch",
                    "minecraft:soul_fire", "minecraft:soul_campfire" -> 0x18a;
            case "minecraft:sea_lantern" -> 0xade;
            case "minecraft:glowstone", "minecraft:shroomlight", "minecraft:lantern",
                    "minecraft:torch", "minecraft:wall_torch" -> 0xec8;
            case "minecraft:lava", "minecraft:fire", "minecraft:campfire" -> 0xf61;
            case "minecraft:redstone_torch", "minecraft:redstone_wall_torch" -> 0x710;
            case "minecraft:nether_portal" -> 0x82b;
            case "minecraft:end_rod" -> 0xdbe;
            default -> 0;
        };
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (atlas == null) {
            // Oculus looks up this texture by resource ID when binding the
            // sampler. An inactive pack never requests it, so skip the scan.
            atlas = new DynamicTexture(W, W*H, true) {
                @Override public int getId() {
                    sampled = true;
                    return super.getId();
                }
            };
            mc.getTextureManager().register(ATLAS, atlas);
            sampled = false;
        }
        ClientLevel level = mc.level;
        if (level == null || mc.getCameraEntity() == null) {
            lastLevel = null;
            return;
        }
        if (!sampled) return;
        BlockPos center = mc.gameRenderer.getMainCamera().getBlockPosition();
        int ox = center.getX() - W/2, oy = center.getY() - H/2, oz = center.getZ() - W/2;
        if (level == lastLevel && ++age < 6 && Math.abs(ox-lastX) < 4 &&
                Math.abs(oy-lastY) < 4 && Math.abs(oz-lastZ) < 4) return;
        sampled = false;
        boolean moved = level != lastLevel || ox != lastX || oy != lastY || oz != lastZ;
        lastLevel = level;
        lastX = ox;
        lastY = oy;
        lastZ = oz;
        age = 0;
        GRID.clear();
        // Only read already loaded sections, on the client thread. Air is passable,
        // absent chunks stay sealed. Never query the world from a worker.
        for (int cx = (ox+1)>>4; cx <= (ox+W-2)>>4; cx++) {
            for (int cz = (oz+1)>>4; cz <= (oz+W-2)>>4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx,cz);
                if (chunk == null) continue;
                int x0 = Math.max(1, cx*16-ox), x1 = Math.min(W-1, cx*16+16-ox);
                int z0 = Math.max(1, cz*16-oz), z1 = Math.min(W-1, cz*16+16-oz);
                for (int y=1; y<H-1; y++) {
                    int sy = level.getSectionIndex(oy+y);
                    if (sy<0 || sy>=chunk.getSectionsCount()) continue;
                    var section = chunk.getSection(sy);
                    for (int z=z0; z<z1; z++) {
                        int row = y*SLICE + z*W;
                        if (section.hasOnlyAir()) {
                            java.util.Arrays.fill(GRID.rgb, row+x0, row+x1, 0);
                            continue;
                        }
                        for (int x=x0; x<x1; x++) {
                            BlockState s = section.getBlockState((ox+x)&15, (oy+y)&15, (oz+z)&15);
                            int color = s.getLightEmission()>0 ? COLORS.computeIfAbsent(s.getBlock(), LightAtlas::palette) : 0;
                            GRID.put(row+x, color!=0 ? color : s.canOcclude() ? -1 : 0);
                        }
                    }
                }
            }
        }
        if (!moved && java.util.Arrays.equals(GRID.rgb, previous)) {
            GRID.resetQueue();
            return;
        }
        System.arraycopy(GRID.rgb, 0, previous, 0, SIZE);
        GRID.spread();
        var image = atlas.getPixels();
        for (int i=1; i<SIZE; i++) {
            int c = GRID.rgb[i];
            int abgr = c<=0 ? 0 : ((c&15)<<16 | (c&240)<<4 | c>>8)*17;
            image.setPixelRGBA(i%W,i/W,0xff000000 | abgr);
        }
        // 250 divides the 30,000-block camera rebase used by Oculus.
        image.setPixelRGBA(0,0,0xff000000 | Math.floorMod(ox,250)
                | Math.floorMod(oy,250)<<8 | Math.floorMod(oz,250)<<16);
        atlas.upload();
        atlas.setFilter(true,false);
        sampled = false;
    }
}
