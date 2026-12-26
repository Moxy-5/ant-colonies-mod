package com.antcolonies.savanna.driver.nest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/** Where the soil of a digger comes to lie: as much as she dug, on the ground or on each other, along her own wall. */
class LyingSoilTest {
    /** A tunnel one block wide and high, dug to the south up to z = 0; the floor at y = 0. */
    private static final LyingSoil.Ground HALL = (x, y, z) -> y < 0 || z >= 0 || (x < 0 || x > 7) && y < 8;

    private static LyingSoil.Lane lane(int half) {
        return new LyingSoil.Lane(BlockPos.ZERO, Direction.SOUTH, half, new Vec3(half == 0 ? 0.75 : 0.25, 0, -0.08), DriverSwipe.back(com.antcolonies.savanna.entity.DriverAntEntity.Build.MEDIUM), false, at -> false);
    }

    private static void lies(LyingSoil... all) {
        Set<BlockPos> there = new HashSet<>();
        for (LyingSoil soil : all) {
            for (int at : soil.all()) {
                assertTrue(there.add(cell(soil, at)), "two in one place");
            }
        }
        for (BlockPos at : there) {
            assertTrue(!HALL.full(at.getX(), at.getY(), at.getZ()), "one lies in the ground");
            assertTrue(HALL.full(at.getX(), at.getY() - 1, at.getZ()) || there.contains(at.below()), "one hangs in the air");
        }
    }

    private static BlockPos cell(LyingSoil soil, int at) {
        return new BlockPos(soil.base().getX() * 8 + LyingSoil.x(at), soil.base().getY() * 8 + LyingSoil.y(at), soil.base().getZ() * 8 + LyingSoil.z(at));
    }

    /** For the eye: how high it lies, from the wall back. */
    private static void map(List<LyingSoil> both) {
        int[][] high = new int[27][8];
        for (LyingSoil soil : both) {
            for (int at : soil.all()) {
                BlockPos c = cell(soil, at);
                high[-1 - c.getZ()][c.getX()] = Math.max(high[-1 - c.getZ()][c.getX()], c.getY() + 1);
            }
        }
        for (int[] row : high) {
            StringBuilder line = new StringBuilder("map ");
            for (int n : row) {
                line.append(n == 0 ? "." : n);
            }
            System.out.println(line);
        }
    }

    @Test
    void asMuchLiesThereAsWasDug() {
        LyingSoil left = new LyingSoil(), right = new LyingSoil();
        List<LyingSoil> both = List.of(left, right);
        for (int cubes = 2; cubes <= 24; cubes += 2) {
            int[] before = left.all();
            assertEquals(16, left.fit(HALL, lane(0), both, cubes).length);
            for (int i = 0; i < before.length; i++) {
                assertEquals(before[i], left.all()[i], "what lies there stays where it is");
            }
            right.fit(HALL, lane(1), both, cubes);
            lies(left, right);
            if (cubes == 8) {
                map(both);
            }
        }
        assertEquals(192, left.all().length);
        map(both);
        left.fit(HALL, lane(0), both, 16);          // (a load is taken off)
        assertEquals(128, left.all().length);
        lies(left, right);
        CompoundTag tag = new CompoundTag();
        left.save(tag);
        LyingSoil again = new LyingSoil();
        again.load(tag);
        assertTrue(java.util.Arrays.equals(left.all(), again.all()) && left.base().equals(again.base()));
    }

    @Test
    void whatLosesItsHoldDropsAndNoneIsLost() {
        LyingSoil soil = new LyingSoil();
        soil.fit(HALL, lane(0), List.of(soil), 12);
        // (the floor behind her is dug out half a block deep)
        LyingSoil.Ground dug = (x, y, z) -> HALL.full(x, y, z) && !(z < -6 && z > -20 && y >= -4 && y < 0 && x >= 0 && x < 8);
        soil.fit(dug, lane(0), List.of(soil), 12);
        assertEquals(96, soil.all().length);
        Set<BlockPos> there = new HashSet<>();
        for (int at : soil.all()) {
            there.add(cell(soil, at));
        }
        for (BlockPos at : there) {
            assertTrue(dug.full(at.getX(), at.getY() - 1, at.getZ()) || there.contains(at.below()), "one hangs in the air");
        }
    }
}
