package com.antcolonies.worldgen;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.material.MaterialRuleList;

/**
 * New land's shape worked out with the same answers, sooner (night of 2026-12-22, {@code docs/plans/savanna-loading-3.md}).
 *
 * <p>Making the land's shape was half of the world builder's work, and most of that went on the empty sky. Minecraft asks
 * of every block, up to the top of the world, how solid it is, which building stands near it and which underground
 * water it belongs to. High above the ground all three answers are known beforehand:
 * <ul>
 * <li><b>Solid or not:</b> the land's shape is worked out at the corners of cells of 4 by 8 by 4 blocks and blended in
 * between, so a cell whose eight corners are all empty enough is empty throughout ({@link Top}: the most the recipe can
 * give inside the cell, worked out from the corners by the recipe's own steps).</li>
 * <li><b>Buildings</b> (a village's flattened ground): each reaches 12 blocks at most ({@link Beard}).</li>
 * <li><b>Underground water:</b> a water spot more than 20 blocks above the land's rough surface always holds the world's
 * own sea level, so far enough above every rough surface near the chunk a block that is not solid is air
 * ({@link #skyFloor}).</li>
 * </ul>
 * Where all three hold, the cell is air and nothing in it is asked. Everywhere else Minecraft's own code runs, but for one
 * more thing: the numbers for thin caves and ore veins, which Minecraft works out beforehand for the whole chunk up to the
 * top of the world, are worked out where the land asks for them; and where only one column is asked for (how high will the
 * ground be here: our trees and mounds, Minecraft's villages) nothing is worked out beforehand, and what one column works
 * out is kept for its neighbours ({@link CornerColumns}). The land is the same block for block; {@code FLIGHT_LAND_CHECK} in {@code tools/flight.sh} proves it on whole chunks.
 *
 * <p>One is made for each {@link NoiseChunk} whose recipe has the overworld's form ({@link #of}); any other (the Nether,
 * another mod's) is left to Minecraft. Switched in by {@code mixin/NoiseChunkMixin}.
 */
public final class QuickNoise implements NoiseChunk.BlockStateFiller {
    /** For measuring and proving: {@code -Dantcolonies.plainNoise=true} leaves the land's shape to Minecraft's own code. */
    public static final boolean ON = !Boolean.getBoolean("antcolonies.plainNoise");
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    /** Corners are blended with tiny rounding errors: a cell is called empty only when it is so by more than this. */
    private static final double MARGIN = -1.0E-6;
    /** The ore veins' lowest and highest block ({@code OreVeinifier.VeinType}): outside it the veins' rule answers nothing. */
    private static final int VEINS_FROM = -60, VEINS_TO = 50;

    /** What {@code mixin/NoiseChunkMixin} tells of the chunk being made. */
    public interface Chunk {
        /** Whether the cell being made is known to be all air. */
        boolean antcolonies$inAir();

        /** How far through the cell the block being made is, as last told to the blending. */
        double antcolonies$partX();

        double antcolonies$partY();

        double antcolonies$partZ();

        /** The spot of a corner of the cell being made: its west or east side, and its place in the grid of cells. */
        DensityFunction.FunctionContext antcolonies$corner(int east, int cellY, int cellZ);

        /** Whether a cell's numbers are being worked out for the cell as a whole (Minecraft blends them in another order then). */
        void antcolonies$setFilling(boolean filling);
    }

    /** What {@code mixin/BeardifierMixin} tells of the buildings near a chunk. */
    public interface Beard {
        /** Whether no building's reach touches this box (then each block's share in it is exactly 0). */
        boolean antcolonies$clearOf(int minX, int minY, int minZ, int maxX, int maxY, int maxZ);
    }

    /** What {@code mixin/NoiseInterpolatorMixin} tells of a blended number. */
    public interface Corners {
        /** The greatest of the cell's eight corners. */
        double antcolonies$greatest(int cellY, int cellZ);

        /** The cell now being made. */
        void antcolonies$cell(int cellY, int cellZ);

        /** From now on its corners are worked out when they are asked for, not all beforehand. */
        void antcolonies$onAsking();

        /** Whether its corners are worked out when they are asked for. */
        boolean antcolonies$isOnAsking();

        /** Its corners up one edge of the cells, known from other columns (NaN where not known yet). */
        void antcolonies$edge(boolean west, int cellZ, double[] corners);
    }

    /** A recipe step with one part, as Minecraft's {@code Mapped} and {@code MulOrAdd} are ({@code mixin/OnePartMixin}). */
    public interface OnePart {
        DensityFunction input();

        double transform(double value);
    }

    /** A recipe step with two parts, as Minecraft's {@code Ap2} is ({@code mixin/TwoPartsMixin}). */
    public interface TwoParts {
        DensityFunction argument1();

        DensityFunction argument2();
    }

    /** The most a part of the recipe can give inside a cell. */
    private interface Top {
        double in(int cellY, int cellZ);
    }

    private final NoiseChunk chunk;
    private final DensityFunction density;
    private final Aquifer aquifer;
    private final NoiseChunk.@Nullable BlockStateFiller veins;
    private final Aquifer.FluidPicker fluids;
    private final Top top;
    /** The blended number that is the land's own shape: the only one Minecraft works out beforehand here. */
    private final Corners shape;
    /** One column of land not made yet: nothing at all is worked out beforehand. */
    private final boolean column;
    private final @Nullable Beard beard;
    private final int minX, minZ, width, topY;
    private int skyFloor = Integer.MIN_VALUE;

    private QuickNoise(NoiseChunk chunk, DensityFunction density, Aquifer aquifer, NoiseChunk.@Nullable BlockStateFiller veins, Aquifer.FluidPicker fluids,
            Top top, Corners shape, boolean column, @Nullable Beard beard, int minX, int minZ, int width, int topY) {
        this.chunk = chunk;
        this.density = density;
        this.aquifer = aquifer;
        this.veins = veins;
        this.fluids = fluids;
        this.top = top;
        this.shape = shape;
        this.column = column;
        this.beard = beard;
        this.minX = minX;
        this.minZ = minZ;
        this.width = width;
        this.topY = topY;
    }

    /**
     * The quick way for this chunk, or null where its recipe is not the overworld's form: one number kept for a whole cell
     * (the land's shape plus the buildings' share), Minecraft's own water with it, and at most the ore veins after it.
     */
    public static @Nullable QuickNoise of(NoiseChunk chunk, NoiseChunk.BlockStateFiller rule, List<?> cellCaches, Aquifer aquifer, Object beardifier,
            Aquifer.FluidPicker fluids, boolean column, int minX, int minZ, int width, int topY) {
        if (!ON || aquifer.getClass() != Aquifer.NoiseBasedAquifer.class || cellCaches.size() != 1 || !(rule instanceof MaterialRuleList(var rules))
                || rules.isEmpty() || rules.size() > 2 || !(cellCaches.get(0) instanceof DensityFunctions.MarkerOrMarked kept)
                || !(kept.wrapped() instanceof TwoParts whole) || !is(kept.wrapped(), "add") || whole.argument2() != beardifier) {
            return null;
        }
        Beard beard;
        if (beardifier instanceof Beard b) {
            beard = b;
        } else if (((DensityFunction) beardifier).minValue() == 0 && ((DensityFunction) beardifier).maxValue() == 0) {
            beard = null; // (a single column asked: no buildings)
        } else {
            return null;
        }
        Corners[] shape = {null};
        Top top = top(whole.argument1(), shape);
        if (shape[0] == null) {
            return null;
        }
        column &= beard == null;
        return new QuickNoise(chunk, column ? kept.wrapped() : kept, aquifer, rules.size() == 2 ? rules.get(1) : null, fluids, top, shape[0], column, beard, minX, minZ,
                width, topY);
    }

    /**
     * Whether a world's recipe blends a number inside another blended number (no recipe of Minecraft's or ours; a data pack's
     * may). Minecraft works out the outer one's corners with whatever the inner one last held, so such land depends on the
     * very order of its steps, and is left to Minecraft.
     */
    public static boolean nested(NoiseRouter recipe) {
        List<DensityFunction> blended = new ArrayList<>();
        recipe.mapAll(part -> {
            if (part instanceof DensityFunctions.MarkerOrMarked marked && is(part, "interpolated")) {
                blended.add(marked.wrapped());
            }
            return part;
        });
        boolean[] found = {false};
        for (DensityFunction inside : blended) {
            inside.mapAll(part -> {
                found[0] |= part instanceof DensityFunctions.MarkerOrMarked && is(part, "interpolated");
                return part;
            });
        }
        return found[0];
    }

    private static boolean is(DensityFunction part, String kind) {
        ResourceLocation name = BuiltInRegistries.DENSITY_FUNCTION_TYPE.getKey(part.codec().codec());
        return name != null && name.getNamespace().equals("minecraft") && name.getPath().equals(kind);
    }

    /** The most this part can give in a cell: step by step where the steps only ever rise with their part, else its own known limit. */
    private static Top top(DensityFunction part, Corners[] shape) {
        double most = part.maxValue();
        if (part instanceof Corners corners) {
            shape[0] = corners;
            return corners::antcolonies$greatest;
        }
        // (steps that rise with their part: a sum, a product with a number not below 0, squeeze, cube, half and quarter
        // negative; not abs and square, which give +1 for -1)
        if (part instanceof OnePart step && step.transform(1) >= step.transform(0) && step.transform(0) >= step.transform(-1)) {
            Top input = top(step.input(), shape);
            return (y, z) -> step.transform(input.in(y, z));
        }
        if (part instanceof TwoParts two && is(part, "min")) {
            Top a = top(two.argument1(), shape);
            double b = two.argument2().maxValue(); // (the first part is the land's shape; the second, thin caves, only ever takes away)
            return (y, z) -> Math.min(a.in(y, z), b);
        }
        return (y, z) -> most;
    }

    /** The blended number that is the land's own shape. */
    public Corners shape() {
        return shape;
    }

    /** Whether this is one column of land not made yet, asked for its height. */
    public boolean column() {
        return column;
    }

    /** Whether every block of this cell is surely air: asked before anything in it is worked out. */
    public boolean allAir(int cellY, int cellZ, int blockX, int blockY, int blockZ, int cellWidth, int cellHeight) {
        return top.in(cellY, cellZ) < MARGIN && blockY >= skyFloor()
                && (beard == null || beard.antcolonies$clearOf(blockX, blockY, blockZ, blockX + cellWidth - 1, blockY + cellHeight - 1, blockZ + cellWidth - 1));
    }

    /**
     * From this height up, a block that is not solid is air whatever the underground water holds.
     *
     * <p>Minecraft gives each such block the water of the nearest of 12 water spots round it, 2 by 2 across and 3 high, one
     * to each square of 16 blocks and 12 high, each spot on the lowest 9 or 10 blocks of its square. A spot more than 20
     * blocks above the land's rough surface over it holds the world's own water ({@code Aquifer.computeFluid}'s first
     * test), whose level is the sea's. So where the lowest spot asked is that high above the highest rough surface under
     * any place a spot can have, every spot holds the same water, no wall can stand between two of them, and above the sea
     * that is air.
     */
    private int skyFloor() {
        if (skyFloor == Integer.MIN_VALUE) {
            int most = Integer.MIN_VALUE;
            for (int gx = Math.floorDiv(minX - 5, 16); gx <= Math.floorDiv(minX + width - 6, 16) + 1; gx++) {
                for (int gz = Math.floorDiv(minZ - 5, 16); gz <= Math.floorDiv(minZ + width - 6, 16) + 1; gz++) {
                    for (int at = 0; at < 9; at++) { // (a spot lies 0 to 9 blocks into its square; the surface is asked every 4 blocks)
                        int surface = chunk.preliminarySurfaceLevel(gx * 16 + at / 3 * 4, gz * 16 + at % 3 * 4);
                        if (surface != Integer.MAX_VALUE) { // (no ground at all: such a spot holds the world's own water too)
                            most = Math.max(most, surface);
                        }
                    }
                }
            }
            // the lowest spot asked for a block at y is at floorDiv(y + 1, 12) * 12 - 12 or higher; it must be above most + 20
            int floor = most == Integer.MIN_VALUE ? -1 : 12 * Math.floorDiv(most + 20, 12) + 23;
            Aquifer.FluidStatus sky = fluids.computeFluid(minX, topY, minZ);
            while (floor < topY && !(sky.at(floor).isAir() && fluids.computeFluid(minX, floor, minZ) == sky && fluids.computeFluid(minX, floor - 24, minZ) == sky)) {
                floor++;
            }
            skyFloor = floor;
        }
        return skyFloor;
    }

    /** The block here, or null for the land's own stone, as Minecraft's rules give it. */
    @Override
    public @Nullable BlockState calculate(DensityFunction.FunctionContext context) {
        Chunk made = (Chunk) (Object) chunk;
        if (context == chunk && made.antcolonies$inAir()) {
            return AIR;
        }
        double solid;
        if (column && context == chunk) { // (this one block, as it would be in the cell worked out whole)
            made.antcolonies$setFilling(true);
            solid = density.compute(context);
            made.antcolonies$setFilling(false);
        } else {
            solid = density.compute(context);
        }
        int y = context.blockY();
        if (solid <= 0 && skyFloor != Integer.MIN_VALUE && y >= skyFloor) {
            return AIR;
        }
        BlockState state = aquifer.computeSubstance(context, solid);
        if (state != null || veins == null || y < VEINS_FROM || y > VEINS_TO) {
            return state;
        }
        return veins.calculate(context);
    }
}
