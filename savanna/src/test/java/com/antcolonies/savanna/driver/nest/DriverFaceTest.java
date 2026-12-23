package com.antcolonies.savanna.driver.nest;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Where the ants stand while the room grows round the queen. */
class DriverFaceTest {
    @Test
    void nobodyLoadsInsideTheQueen() {
        BlockPos ground = new BlockPos(100, 64, -40);
        int beside = 0;
        for (int seed = 0; seed < 32; seed++) {
            Direction front = Direction.from2DDataValue(seed & 3);
            DriverPlan plan = new DriverPlan(ground, front, seed, (seed & 4) == 0, 4, 4, ground.relative(front, 2));
            assertTrue(plan.inQueen(plan.queenPlace()));
            for (DriverPlan.Job job : plan.jobs()) {
                if (job.stage() == 0) {
                    continue; // (she is not in yet)
                }
                float yaw = DriverFace.facing(job).toYRot();
                for (int half = 0; half < 2; half++) {
                    for (int layer = 0; layer < 4; layer++) {
                        Vec3 pile = DriverFace.pile(plan, DriverFace.stand(plan, job, half, -1, layer, 0.080), yaw, DriverHome.BEHIND);
                        DriverFace.Loading loading = DriverFace.loading(plan, pile, half, yaw, 0.18);
                        String where = "seed " + seed + ", " + job.kind() + " " + job.parts().get(0).block().toShortString() + ", half " + half + ", layer " + layer;
                        assertFalse(plan.inQueen(pile), "the pile lies on her: " + where);
                        assertFalse(plan.inQueen(loading.stand()), "the carrier stands in her: " + where);
                        beside += loading.yaw() != yaw ? 1 : 0;
                    }
                }
            }
        }
        assertTrue(beside > 0, "no pile was ever near her: this test looks at the wrong place");
    }
}
