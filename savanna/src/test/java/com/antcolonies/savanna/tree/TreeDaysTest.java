package com.antcolonies.savanna.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;

/** A tree's days put back in a world whose clock was once set back (review R20-3; R21: every living tree died of it). */
class TreeDaysTest {
    private static Forest.Tree tree(TreeStage stage) {
        return new Forest.Tree("camel_thorn_v2", BlockPos.ZERO, 7L, 1.0, stage, 1.0, 30L);
    }

    @Test
    void aLivingTreeLivesOn() {
        Forest.Tree t = tree(TreeStage.LIVING);
        t.daysBack(29);
        assertEquals(1, t.lastDay);
        assertTrue(t.living(), "still alive");
        assertEquals(HeartRot.NONE, t.rotFrom, "still sound");
    }

    @Test
    void aDeadOneIsDeadAsLongAsBefore() {
        Forest.Tree t = tree(TreeStage.LIVING);
        t.died = 25;
        t.rotFrom = 10;
        t.daysBack(29);
        assertEquals(-4, t.died);
        assertEquals(-19, t.rotFrom);
    }
}
