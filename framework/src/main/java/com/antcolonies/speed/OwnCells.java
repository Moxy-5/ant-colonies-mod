package com.antcolonies.speed;

import com.antcolonies.colony.LandReady;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Two questions every creature asks every tick about the few cells it is in: is its head stuck in a block, and is it standing in fire.
 * Minecraft sets up a stream of cells for each, with a shape test for the head. Here the cells are looked at first, and only where one holds
 * something (a block at the head; fire or lava) is it asked Minecraft's own way.
 *
 * <p>Switched in by {@code mixin/OwnCellsMixin}.
 */
public final class OwnCells {
    /** Whether the cells are looked at first (false: Minecraft's own way). */
    public static boolean on = !Boolean.getBoolean("antcolonies.ownCellsOff");
    /** Anything wider or higher than this (blocks) goes Minecraft's own way. */
    private static final double WIDEST = 3;

    private OwnCells() {
    }

    /** Whether every cell the eyes' plate (as wide as {@code wide}) touches is air. */
    public static boolean inAir(Level level, double x, double eyes, double z, float wide) {
        if (wide > WIDEST) {
            return false;
        }
        double half = (double) wide / 2.0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int cy = Mth.floor(eyes - 5.0E-7), y1 = Mth.floor(eyes + 5.0E-7); cy <= y1; cy++) {
            for (int cx = Mth.floor(x - half), x1 = Mth.floor(x + half); cx <= x1; cx++) {
                for (int cz = Mth.floor(z - half), z1 = Mth.floor(z + half); cz <= z1; cz++) {
                    if (!level.getBlockState(at.set(cx, cy, cz)).isAir()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Whether it is sure that no cell of this box holds fire or lava (its land all loaded). */
    public static boolean noFire(Level level, AABB box) {
        if (box.getXsize() > WIDEST || box.getYsize() > WIDEST || box.getZsize() > WIDEST) {
            return false;
        }
        int x0 = Mth.floor(box.minX), x1 = Mth.floor(box.maxX), z0 = Mth.floor(box.minZ), z1 = Mth.floor(box.maxZ);
        if (!LandReady.box(level, x0, z0, x1, z1)) {
            return false;
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = Mth.floor(box.minY), y1 = Mth.floor(box.maxY); y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    BlockState state = level.getBlockState(at.set(x, y, z));
                    if (!state.isAir() && (state.is(BlockTags.FIRE) || state.is(Blocks.LAVA))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
