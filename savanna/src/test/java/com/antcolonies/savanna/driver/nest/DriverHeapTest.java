package com.antcolonies.savanna.driver.nest;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.antcolonies.cubes.CubeMask;

import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** The heap round the driver ants' tree has room for what they dig, on level ground (elsewhere it grows higher). */
class DriverHeapTest {
    @Test
    void holdsWhatIsDug() {
        BlockPos ground = new BlockPos(100, 64, -40);
        int least = Integer.MAX_VALUE;
        for (long seed = 0; seed < 100; seed++) {
            Direction front = Direction.from2DDataValue((int) (seed & 3));
            DriverPlan plan = new DriverPlan(ground, front, seed, (seed & 4) == 0, 4, 4, ground.relative(front, 2));
            int dug = plan.dug().values().stream().mapToInt(CubeMask::count).sum(), holds = DriverHeap.onPaper(plan).holds();
            least = Math.min(least, holds - dug);
        }
        assertTrue(least >= 0, "short of room by " + -least + " cubes");
    }
}
