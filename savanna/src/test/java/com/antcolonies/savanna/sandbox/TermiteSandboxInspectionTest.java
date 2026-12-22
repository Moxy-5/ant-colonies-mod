package com.antcolonies.savanna.sandbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.commands.CommandSourceStack;

import org.junit.jupiter.api.Test;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

class TermiteSandboxInspectionTest {
    private static final Vec3 EYE = new Vec3(0, 0, 0);
    private static final Vec3 END = new Vec3(0, 0, 24);

    private static AABB worker(double x, double z) {
        return new AABB(x - 0.05, -0.05, z - 0.05, x + 0.05, 0.05, z + 0.05);
    }

    private static double score(double x, double z) {
        return TermiteSandboxInspection.aimScore(EYE, END, worker(x, z));
    }

    @Test
    void controlsAttachToTheGatedParentAndOfferOnlyBoundedRates() {
        var builder = LiteralArgumentBuilder.<CommandSourceStack>literal("termites").requires(source -> false);
        TermiteSandboxControls.register(builder, level -> null);
        var parent = builder.build();
        assertFalse(parent.canUse(null));
        for (String name : List.of("inspect", "speed", "overlay")) {
            assertNotNull(parent.getChild(name).getCommand());
        }
        for (String name : List.of("on", "off")) {
            assertNotNull(parent.getChild("overlay").getChild(name).getCommand());
        }
        var rate = parent.getChild("speed");
        assertEquals(Set.of("0.25", "0.5", "1", "2", "5", "normal"),
                rate.getChildren().stream().map(CommandNode::getName).collect(Collectors.toSet()));
        assertNull(rate.getChild("0"));
        assertNull(rate.getChild("100"));
    }

    @Test
    void directRayTargetsTheFirstWorkerNotTheClosestOffAxisWorker() {
        assertTrue(score(0, 3) < score(0, 6));
        assertTrue(score(0, 6) < score(0.15, 1));
        assertTrue(Double.isFinite(score(0.15, 1)));
        assertTrue(Double.isInfinite(score(0.25, 1)));
    }

    @Test
    void cannotSelectBehindPlayerBeyondRangeOrThroughClosedPassage() {
        assertTrue(Double.isInfinite(score(0, -1)));
        assertTrue(Double.isInfinite(score(0, 25)));
        assertTrue(Double.isInfinite(TermiteSandboxInspection.aimScore(EYE, new Vec3(0, 0, 3), worker(0, 4))));
        assertTrue(Double.isInfinite(TermiteSandboxInspection.aimScore(EYE, EYE, worker(0, 1))));
        assertEquals(0.0, score(0, 0));
    }
}
