package com.pinnacle.pop.naboo;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.TropicalFish;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class LakeLifeTests {
    @GameTest(template = "arena", batch = "naboo", timeoutTicks = 300)
    public static void schoolInLake(GameTestHelper h) {
        var level = Galaxy.level(h.getLevel().getServer(), Naboo.WORLD);
        var center = new BlockPos(88, 58, 520);
        var chunk = new ChunkPos(center);
        var area = new AABB(center).inflate(4);
        boolean forced = level.setChunkForced(chunk.x, chunk.z, true);
        h.startSequence().thenWaitUntil(() ->
                h.assertTrue(level.isPositionEntityTicking(center), "Waiting for the lake")
        ).thenExecute(() -> {
            var existing = level.getEntitiesOfClass(TropicalFish.class, area);
            try {
                h.assertTrue(LakeLife.school(level, center.above(12), EntityType.TROPICAL_FISH, 4) == 0,
                        "No fish in the air");
                h.assertTrue(LakeLife.school(level, center, EntityType.TROPICAL_FISH, 4) == 4,
                        "School fills the last four places");
                var school = level.getEntitiesOfClass(TropicalFish.class, area, fish -> !existing.contains(fish));
                h.assertTrue(school.size() == 4 && school.stream().filter(TropicalFish::isFollower).count() == 3,
                        "One leader and three followers");
                h.assertTrue(school.stream().noneMatch(fish -> fish.fromBucket() || fish.isPersistenceRequired()),
                        "Wild fish can despawn");
            } finally {
                for (var fish : level.getEntitiesOfClass(TropicalFish.class, area))
                    if (!existing.contains(fish)) fish.discard();
                if (forced) level.setChunkForced(chunk.x, chunk.z, false);
            }
        }).thenSucceed();
    }
}
