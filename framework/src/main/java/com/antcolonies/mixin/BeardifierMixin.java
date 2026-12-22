package com.antcolonies.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import com.antcolonies.worldgen.BeardReach;
import com.antcolonies.worldgen.QuickNoise;

import it.unimi.dsi.fastutil.objects.ObjectListIterator;

import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;

/** The ground fitted to buildings (villages, trial chambers), asked only of the buildings near the block ({@link BeardReach}). */
@Mixin(Beardifier.class)
public abstract class BeardifierMixin implements QuickNoise.Beard, BeardReach.Sums {
    @Shadow @Final protected ObjectListIterator<Beardifier.Rigid> pieceIterator;
    @Shadow @Final protected ObjectListIterator<JigsawJunction> junctionIterator;
    @Unique private BeardReach antcolonies$reach;

    @Shadow
    protected static double getBuryContribution(double x, double y, double z) {
        throw new AssertionError();
    }

    @Shadow
    protected static double getBeardContribution(int x, int y, int z, int height) {
        throw new AssertionError();
    }

    @Override
    public double bury(double x, double y, double z) {
        return getBuryContribution(x, y, z);
    }

    @Override
    public double beard(int x, int y, int z, int height) {
        return getBeardContribution(x, y, z, height);
    }

    @Unique
    private BeardReach antcolonies$reach() {
        BeardReach reach = antcolonies$reach;
        if (reach == null) {
            antcolonies$reach = reach = new BeardReach(pieceIterator, junctionIterator);
        }
        return reach;
    }

    /**
     * @author Ant and Termite Colonies
     * @reason every block of every chunk near a village walked all its pieces; most are out of reach of all of them
     */
    @Overwrite
    public double compute(DensityFunction.FunctionContext context) {
        return antcolonies$reach().share(context.blockX(), context.blockY(), context.blockZ(), this);
    }

    @Override
    public boolean antcolonies$clearOf(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return antcolonies$reach().clearOf(minX, minY, minZ, maxX, maxY, maxZ);
    }
}
