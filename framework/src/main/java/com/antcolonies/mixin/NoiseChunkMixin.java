package com.antcolonies.mixin;

import java.util.Arrays;
import java.util.List;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.antcolonies.worldgen.CornerColumns;
import com.antcolonies.worldgen.LastSpot;
import com.antcolonies.worldgen.QuickNoise;
import com.antcolonies.worldgen.RoughSurface;

import net.minecraft.server.level.ColumnPos;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;

/**
 * New land's shape, the same and sooner: cells of open sky are skipped ({@link QuickNoise}), the blending of a cell's
 * corners is worked out only for the blocks that ask ({@link NoiseInterpolatorMixin}), and the rough surface under a spot
 * is remembered for the whole world ({@link RoughSurface}).
 */
@Mixin(NoiseChunk.class)
public abstract class NoiseChunkMixin implements QuickNoise.Chunk {
    @Shadow @Final private NoiseSettings noiseSettings;
    @Shadow @Final List<NoiseChunk.NoiseInterpolator> interpolators;
    @Shadow @Final List<?> cellCaches;
    @Shadow @Final private Aquifer aquifer;
    @Shadow @Final @Mutable private NoiseChunk.BlockStateFiller blockStateRule;
    @Shadow @Final private Blender blender;
    @Shadow @Final int cellWidth;
    @Shadow @Final int cellHeight;
    @Shadow @Final int cellNoiseMinY;
    @Shadow @Final private int firstCellZ;
    @Shadow boolean fillingCell;
    @Shadow private int cellStartBlockX;
    @Shadow int cellStartBlockY;
    @Shadow private int cellStartBlockZ;
    @Shadow int inCellX;
    @Shadow int inCellY;
    @Shadow int inCellZ;
    @Shadow long interpolationCounter;
    @Shadow long arrayInterpolationCounter;

    @Unique private QuickNoise antcolonies$quick;
    @Unique private RoughSurface antcolonies$rough;
    @Unique private CornerColumns antcolonies$corners;
    @Unique private boolean antcolonies$inAir;
    @Unique private double antcolonies$partX = Double.NaN;
    @Unique private double antcolonies$partY = Double.NaN;
    @Unique private double antcolonies$partZ = Double.NaN;

    @Inject(method = "<init>", at = @At("RETURN"), require = 0)
    private void antcolonies$made(int cellCountXZ, RandomState random, int firstNoiseX, int firstNoiseZ, NoiseSettings noiseSettings,
            DensityFunctions.BeardifierOrMarker beardifier, NoiseGeneratorSettings settings, Aquifer.FluidPicker fluids, Blender blender, CallbackInfo callback) {
        RoughSurface.Holder world = blender == Blender.empty() && (Object) random instanceof RoughSurface.Holder holder ? holder : null;
        antcolonies$rough = world == null ? null : world.antcolonies$roughSurface(noiseSettings);
        CornerColumns corners = cellCountXZ != 1 || world == null ? null : world.antcolonies$corners(noiseSettings);
        if (QuickNoise.ON && (Object) random instanceof RoughSurface.Holder holder && holder.antcolonies$nested()) {
            return;
        }
        QuickNoise quick = QuickNoise.of((NoiseChunk) (Object) this, blockStateRule, cellCaches, aquifer, beardifier, fluids, corners != null, firstNoiseX, firstNoiseZ,
                cellCountXZ * cellWidth, noiseSettings.minY() + noiseSettings.height());
        if (quick != null) {
            antcolonies$quick = quick;
            antcolonies$corners = quick.column() ? corners : null;
            blockStateRule = quick;
            for (NoiseChunk.NoiseInterpolator number : interpolators) {
                if (quick.column() || number != quick.shape()) {
                    ((QuickNoise.Corners) number).antcolonies$onAsking();
                }
            }
        }
    }

    /** One column of land not made yet: the edges of its cells come from the columns asked before, or are left to be worked out when asked. */
    @Inject(method = "fillSlice", at = @At("HEAD"), cancellable = true, require = 0)
    private void antcolonies$knownEdges(boolean west, int cellX, CallbackInfo callback) {
        if (antcolonies$corners != null) {
            for (int z = 0; z <= 1; z++) {
                for (int i = 0; i < interpolators.size(); i++) {
                    ((QuickNoise.Corners) interpolators.get(i)).antcolonies$edge(west, z, antcolonies$corners.edge(i, cellX, firstCellZ + z));
                }
            }
            callback.cancel();
        }
    }

    /** A number worked out when asked is only marked as not known yet. */
    @Redirect(method = "fillSlice", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/NoiseChunk$NoiseInterpolator;fillArray([DLnet/minecraft/world/level/levelgen/DensityFunction$ContextProvider;)V"), require = 0)
    private void antcolonies$notBeforehand(NoiseChunk.NoiseInterpolator number, double[] corners, DensityFunction.ContextProvider provider) {
        if (((QuickNoise.Corners) number).antcolonies$isOnAsking()) {
            Arrays.fill(corners, Double.NaN);
        } else {
            number.fillArray(corners, provider);
        }
    }

    @Inject(method = "selectCellYZ", at = @At("HEAD"), cancellable = true, require = 0)
    private void antcolonies$skipSky(int y, int z, CallbackInfo callback) {
        antcolonies$inAir = false;
        QuickNoise quick = antcolonies$quick;
        if (quick == null) {
            return;
        }
        cellStartBlockY = (y + cellNoiseMinY) * cellHeight;
        cellStartBlockZ = (firstCellZ + z) * cellWidth;
        antcolonies$inAir = quick.allAir(y, z, cellStartBlockX, cellStartBlockY, cellStartBlockZ, cellWidth, cellHeight);
        if (antcolonies$inAir || quick.column()) {
            if (!antcolonies$inAir) {
                for (NoiseChunk.NoiseInterpolator number : interpolators) {
                    ((QuickNoise.Corners) number).antcolonies$cell(y, z);
                }
            }
            fillingCell = false;
            // (what Minecraft counts to know a remembered number is an old one goes on counting)
            arrayInterpolationCounter += 2;
            interpolationCounter++;
            callback.cancel();
        }
    }

    /** The land's rough three-dimensional noise, asked up to three times at a spot, is worked out once ({@link LastSpot}). */
    @Inject(method = "wrapNew", at = @At("HEAD"), cancellable = true, require = 0)
    private void antcolonies$once(DensityFunction part, CallbackInfoReturnable<DensityFunction> callback) {
        if (QuickNoise.ON && part instanceof BlendedNoise) {
            callback.setReturnValue(new LastSpot(part));
        }
    }

    /**
     * @author Ant and Termite Colonies
     * @reason only noted here; blended by the numbers asked for ({@link NoiseInterpolatorMixin})
     */
    @Overwrite
    public void updateForY(int cellEndBlockY, double y) {
        inCellY = cellEndBlockY - cellStartBlockY;
        antcolonies$partY = y;
    }

    /**
     * @author Ant and Termite Colonies
     * @reason only noted here; blended by the numbers asked for ({@link NoiseInterpolatorMixin})
     */
    @Overwrite
    public void updateForX(int cellEndBlockX, double x) {
        inCellX = cellEndBlockX - cellStartBlockX;
        antcolonies$partX = x;
    }

    /**
     * @author Ant and Termite Colonies
     * @reason only noted here; blended by the numbers asked for ({@link NoiseInterpolatorMixin})
     */
    @Overwrite
    public void updateForZ(int cellEndBlockZ, double z) {
        inCellZ = cellEndBlockZ - cellStartBlockZ;
        interpolationCounter++;
        antcolonies$partZ = z;
    }

    @Inject(method = "computePreliminarySurfaceLevel", at = @At("HEAD"), cancellable = true, require = 0)
    private void antcolonies$remembered(long packed, CallbackInfoReturnable<Integer> callback) {
        if (antcolonies$rough != null) {
            int level = antcolonies$rough.get(ColumnPos.getX(packed), ColumnPos.getZ(packed));
            if (level != RoughSurface.UNKNOWN) {
                callback.setReturnValue(level);
            }
        }
    }

    @Inject(method = "computePreliminarySurfaceLevel", at = @At("RETURN"), require = 0)
    private void antcolonies$remember(long packed, CallbackInfoReturnable<Integer> callback) {
        if (antcolonies$rough != null) {
            antcolonies$rough.put(ColumnPos.getX(packed), ColumnPos.getZ(packed), callback.getReturnValueI());
        }
    }

    @Override
    public boolean antcolonies$inAir() {
        return antcolonies$inAir;
    }

    @Override
    public DensityFunction.FunctionContext antcolonies$corner(int east, int cellY, int cellZ) {
        return new DensityFunction.SinglePointContext(cellStartBlockX + east * cellWidth, (cellY + cellNoiseMinY) * cellHeight, (firstCellZ + cellZ) * cellWidth);
    }

    @Override
    public void antcolonies$setFilling(boolean filling) {
        fillingCell = filling;
    }

    @Override
    public double antcolonies$partX() {
        return antcolonies$partX;
    }

    @Override
    public double antcolonies$partY() {
        return antcolonies$partY;
    }

    @Override
    public double antcolonies$partZ() {
        return antcolonies$partZ;
    }
}
