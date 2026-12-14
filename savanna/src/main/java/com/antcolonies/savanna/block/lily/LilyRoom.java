package com.antcolonies.savanna.block.lily;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.block.bush.BushHides;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;

/**
 * A lily by a wall grows away from it (Neon's card part 3B, {@code docs/handoff/savanna_lilies.md}; the user, 2026-12-07,
 * "Yes, build them"): a plant shaded on one side leans out to the light, so a lily put down or growing beside a wall
 * takes its species' one-sided form (the river lily's bank-leaning, the impala lily's sun-leaning: each drawn with a flat
 * back, leaning along +x, {@link LilyShape#oneSided}) turned to lean away from the wall. A wall is a side whose block, at
 * the lily's foot or a block up, shows it a sturdy face (a bank of soil, a stone, a tree's trunk, a mound's wall; not
 * another plant, water nor a fence).
 *
 * <p>The one rule ({@link #choose}): with no wall the lily keeps the form and turn it was given. With walls it leans to
 * the open side that points most away from them (one wall: straight out; a corner: out of either open side; three: the
 * one open side; two facing each other: along the gap), a river lily choosing among equal sides the one nearer water,
 * and the first of them whose grown plant has room for its guards ({@link GrownLilyBlock#unfit}); with no open side, or
 * none with room, it keeps its own form if that has room, else leans the first way and waits (a young one grows only with
 * room). It is asked when a lily is planted, each time a young one grows and when the command puts one down without a
 * form or turn, so a wall built beside a young lily turns it as it grows; a grown lily stays as it is.
 *
 * <p>A climber (the flame lily, {@link LilyShape#climber}; {@code docs/plans/red-thornveld.md}, step 3) first looks for a
 * living bush beside it, any of ours ({@link BushHides#leafyAt}), and takes its climbing form turned into it; with no bush
 * beside it, it never has that form.
 */
public final class LilyRoom {
    /** A lily's form and turn. */
    public record Choice(int form, Direction facing) {
    }

    private LilyRoom() {
    }

    /** The sides of pos with a wall: a block showing it a sturdy face at its foot or a block up. */
    public static List<Direction> walls(LevelReader level, BlockPos pos) {
        List<Direction> walls = new ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int up = 0; up <= 1; up++) {
                BlockPos p = pos.above(up).relative(d);
                if (level.getBlockState(p).isFaceSturdy(level, p, d.getOpposite())) {
                    walls.add(d);
                    break;
                }
            }
        }
        return walls;
    }

    /** Its species' one-sided form (the one leaning along +x, flat backed), or -1 if it has none. */
    public static int leaningForm(String species) {
        for (int form = 0; form < LilyShape.FORMS; form++) {
            if (LilyShape.of(species, "grown", form).oneSided()) {
                return form;
            }
        }
        return -1;
    }

    /** Its species' climbing form ({@link LilyShape#climber}), or -1 if it has none. */
    public static int climbingForm(String species) {
        for (int form = 0; form < LilyShape.FORMS; form++) {
            if (LilyShape.of(species, "grown", form).climber()) {
                return form;
            }
        }
        return -1;
    }

    /** A climber's choice at pos: into the first living bush beside it where it has room; null with no such bush. */
    private static @Nullable Choice climbing(LevelReader level, BlockPos pos, GrownLilyBlock grown, int climber) {
        double toward = LilyShape.of(grown.species(), "grown", climber).climbsToward();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = pos.relative(d);
            if (BushHides.leafyAt(level, p, level.getBlockState(p))) {
                Choice c = new Choice(climber, facingFor(toward, degrees(d)));
                if (fits(level, pos, grown, c)) {
                    return c;
                }
            }
        }
        return null;
    }

    /**
     * The turn that brings a one-sided shape's lean ({@link LilyShape#leaning}, degrees round from +x toward +z) nearest
     * the way {@code toDegrees} (the same measure): each turn a quarter clockwise from above, north unturned.
     */
    public static Direction facingFor(double leaning, double toDegrees) {
        return switch (Math.floorMod((int) Math.round((toDegrees - leaning) / 90.0), 4)) {
            case 1 -> Direction.EAST;
            case 2 -> Direction.SOUTH;
            case 3 -> Direction.WEST;
            default -> Direction.NORTH;
        };
    }

    /** The way of a side, in degrees round from +x toward +z. */
    private static double degrees(Direction d) {
        return Math.toDegrees(Math.atan2(d.getStepZ(), d.getStepX()));
    }

    /** The lily of {@code grown}'s species to stand at pos, given the form and turn it would have away from walls. */
    public static Choice choose(LevelReader level, BlockPos pos, GrownLilyBlock grown, int form, Direction facing, RandomSource random) {
        int climber = climbingForm(grown.species());
        if (climber >= 0) {
            Choice c = climbing(level, pos, grown, climber);
            if (c != null) {
                return c;
            }
            if (form == climber) {
                form = 0;                                    // (its bush gone, or never there)
            }
        }
        List<Direction> walls = walls(level, pos);
        int leaning = leaningForm(grown.species());
        if (walls.isEmpty() || leaning < 0) {
            return new Choice(form, facing);
        }
        int awayX = 0, awayZ = 0;
        for (Direction wall : walls) {
            awayX -= wall.getStepX();
            awayZ -= wall.getStepZ();
        }
        List<Direction> open = new ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (!walls.contains(d)) {
                open.add(d);
            }
        }
        if (open.isEmpty()) {
            return new Choice(form, facing);
        }
        java.util.Collections.shuffle(open, new java.util.Random(random.nextLong()));
        BlockPos water = grown instanceof RiverLilyBlock ? RiverLilyBlock.waterNear(level, pos) : null;
        int ax = awayX, az = awayZ;
        Comparator<Direction> best = Comparator.comparingInt((Direction d) -> -(d.getStepX() * ax + d.getStepZ() * az));
        if (water != null) {
            double toWater = Math.toDegrees(Math.atan2(water.getZ() - pos.getZ(), water.getX() - pos.getX()));
            best = best.thenComparingDouble(d -> Math.abs(net.minecraft.util.Mth.wrapDegrees(degrees(d) - toWater)));
        }
        open.sort(best);
        double lean = LilyShape.of(grown.species(), "grown", leaning).leaning();
        Choice first = null;
        for (Direction d : open) {
            if (d.getStepX() * ax + d.getStepZ() * az < 0) {
                break;                                       // (never toward the walls)
            }
            Choice c = new Choice(leaning, facingFor(lean, degrees(d)));
            if (first == null) {
                first = c;
            }
            if (fits(level, pos, grown, c)) {
                return c;
            }
        }
        Choice own = new Choice(form, facing);
        return first == null || fits(level, pos, grown, own) ? own : first;
    }

    /** Whether the grown plant of this choice has room at pos. */
    private static boolean fits(LevelReader level, BlockPos pos, GrownLilyBlock grown, Choice c) {
        return grown.unfit(level, pos, grown.defaultBlockState().setValue(GrownLilyBlock.SHAPE, c.form())
                .setValue(GrownLilyBlock.FACING, c.facing())) == null;
    }

    /** {@link #choose} for a lily with no form or turn of its own yet (a random form; a river lily's turn toward water). */
    public static Choice chooseNew(LevelReader level, BlockPos pos, GrownLilyBlock grown, RandomSource random) {
        int form = random.nextInt(LilyShape.FORMS);
        Direction facing = grown instanceof RiverLilyBlock ? RiverLilyBlock.facingToward(level, pos, form, random)
                : Direction.from2DDataValue(random.nextInt(4));
        return choose(level, pos, grown, form, facing, random);
    }

    /** A lily's choice as a state of {@code block} (its SHAPE and FACING set). */
    public static net.minecraft.world.level.block.state.BlockState apply(net.minecraft.world.level.block.state.BlockState state, @Nullable Choice c) {
        return c == null ? state : state.setValue(GrownLilyBlock.SHAPE, c.form()).setValue(GrownLilyBlock.FACING, c.facing());
    }
}
