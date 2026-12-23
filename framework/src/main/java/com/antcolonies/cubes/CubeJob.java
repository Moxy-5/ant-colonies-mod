package com.antcolonies.cubes;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** A shape to dig at a place: {@code at} is the block the shape is laid at ({@link CubeShape}). */
public record CubeJob(BlockPos at, CubeShape shape) {
    public CubeJob {
        at = at.immutable();
    }

    /** The cubes the job wants gone from {@code block}; none if it has no part there. */
    public long cubesAt(BlockPos block) {
        return shape.cubesAt(block.getX() - at.getX(), block.getY() - at.getY(), block.getZ() - at.getZ());
    }

    /** Its block number {@code i} (0 up to {@link CubeShape#blocks}). */
    public BlockPos block(int i) {
        return at.offset(shape.dx(i), shape.dy(i), shape.dz(i));
    }

    /** The box round all its blocks. */
    public BoundingBox box() {
        BoundingBox box = new BoundingBox(block(0));
        for (int i = 1; i < shape.blocks(); i++) {
            box.encapsulate(block(i));
        }
        return box;
    }

    /** Whether all its cubes are gone. Never while part of it is not loaded (that ground counts as full). */
    public boolean done(CubeGround ground) {
        return CubeRules.shapeDone(ground, at.getX(), at.getY(), at.getZ(), shape);
    }
}
