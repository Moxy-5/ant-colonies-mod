package com.antcolonies.mixin;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.antcolonies.worldgen.QuickNoise;

import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;

/**
 * A number blended between a cell's corners, worked out when it is asked for. Minecraft works out all of them (eight in
 * the overworld) for every block, and most blocks ask for none: only the ore veins read them, in stone. The same steps in
 * the same order (up, then east, then south), so the very same number. The corners too, for the numbers {@link QuickNoise}
 * says so of: each from the same recipe at the same spot.
 */
@Mixin(NoiseChunk.NoiseInterpolator.class)
public abstract class NoiseInterpolatorMixin implements QuickNoise.Corners {
    @Shadow(remap = false) @Final NoiseChunk this$0;
    @Shadow @Final private DensityFunction noiseFiller;
    @Shadow double[][] slice0;
    @Shadow double[][] slice1;
    @Shadow private double noise000;
    @Shadow private double noise001;
    @Shadow private double noise100;
    @Shadow private double noise101;
    @Shadow private double noise010;
    @Shadow private double noise011;
    @Shadow private double noise110;
    @Shadow private double noise111;
    @Shadow private double value;

    @Unique private boolean antcolonies$onAsking;
    /** The cell now being made, its corners not read yet; false once they are. */
    @Unique private boolean antcolonies$unread;
    @Unique private int antcolonies$cellY;
    @Unique private int antcolonies$cellZ;

    /**
     * @author Ant and Termite Colonies
     * @reason a number worked out when asked only notes the cell; the others read their corners as Minecraft does
     */
    @Overwrite
    void selectCellYZ(int y, int z) {
        antcolonies$cellY = y;
        antcolonies$cellZ = z;
        antcolonies$unread = true;
        if (!antcolonies$onAsking) {
            antcolonies$read();
        }
    }

    @Unique
    private void antcolonies$read() {
        int y = antcolonies$cellY, z = antcolonies$cellZ;
        noise000 = antcolonies$corner(slice0, 0, z, y);
        noise001 = antcolonies$corner(slice0, 0, z + 1, y);
        noise100 = antcolonies$corner(slice1, 1, z, y);
        noise101 = antcolonies$corner(slice1, 1, z + 1, y);
        noise010 = antcolonies$corner(slice0, 0, z, y + 1);
        noise011 = antcolonies$corner(slice0, 0, z + 1, y + 1);
        noise110 = antcolonies$corner(slice1, 1, z, y + 1);
        noise111 = antcolonies$corner(slice1, 1, z + 1, y + 1);
        antcolonies$unread = false;
    }

    @Unique
    private double antcolonies$corner(double[][] slice, int east, int z, int y) {
        double[] edge = slice[z];
        double corner = edge[y];
        if (corner != corner && antcolonies$onAsking) {
            edge[y] = corner = noiseFiller.compute(((QuickNoise.Chunk) this$0).antcolonies$corner(east, y, z));
        }
        return corner;
    }

    @Redirect(method = "compute", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/world/level/levelgen/NoiseChunk$NoiseInterpolator;noise000:D"), require = 0)
    private double antcolonies$firstCorner(NoiseChunk.NoiseInterpolator self) {
        if (antcolonies$unread) {
            antcolonies$read();
        }
        return noise000;
    }

    @Redirect(method = "compute", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/world/level/levelgen/NoiseChunk$NoiseInterpolator;value:D"), require = 0)
    private double antcolonies$blend(NoiseChunk.NoiseInterpolator self) {
        QuickNoise.Chunk chunk = (QuickNoise.Chunk) this$0;
        double x = chunk.antcolonies$partX(), y = chunk.antcolonies$partY(), z = chunk.antcolonies$partZ();
        if (z != z) { // (never noted: another mod does the blending its own way)
            return value;
        }
        if (antcolonies$unread) {
            antcolonies$read();
        }
        return Mth.lerp(z, Mth.lerp(x, Mth.lerp(y, noise000, noise010), Mth.lerp(y, noise100, noise110)),
                Mth.lerp(x, Mth.lerp(y, noise001, noise011), Mth.lerp(y, noise101, noise111)));
    }

    @Override
    public double antcolonies$greatest(int cellY, int cellZ) {
        return Math.max(
                Math.max(Math.max(antcolonies$corner(slice0, 0, cellZ, cellY), antcolonies$corner(slice0, 0, cellZ, cellY + 1)),
                        Math.max(antcolonies$corner(slice0, 0, cellZ + 1, cellY), antcolonies$corner(slice0, 0, cellZ + 1, cellY + 1))),
                Math.max(Math.max(antcolonies$corner(slice1, 1, cellZ, cellY), antcolonies$corner(slice1, 1, cellZ, cellY + 1)),
                        Math.max(antcolonies$corner(slice1, 1, cellZ + 1, cellY), antcolonies$corner(slice1, 1, cellZ + 1, cellY + 1))));
    }

    @Override
    public void antcolonies$cell(int cellY, int cellZ) {
        selectCellYZ(cellY, cellZ);
    }

    @Override
    public void antcolonies$onAsking() {
        antcolonies$onAsking = true;
    }

    @Override
    public boolean antcolonies$isOnAsking() {
        return antcolonies$onAsking;
    }

    @Override
    public void antcolonies$edge(boolean west, int cellZ, double[] corners) {
        (west ? slice0 : slice1)[cellZ] = corners;
    }
}
