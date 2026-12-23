package com.antcolonies.nav;

import com.antcolonies.cubes.Spots;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Where a climbing insect is: the cell (block space) it is in, and the surface in that cell it holds on to.
 * {@code surface} points from the insect to the block it stands on: {@link Direction#DOWN} = the floor (the top of the
 * block below), a horizontal direction = a wall (the side of the block next to it in that direction),
 * {@link Direction#UP} = the ceiling (the underside of the block above: the insect hangs upside down).
 *
 * <p>Or the insect is inside a narrow channel through the block in that cell ({@link Channel}, a termite tunnel):
 * {@code spot} is {@link #CHANNEL}, and then the surface is always {@link Direction#DOWN} (the legs work out how the body
 * lies in it). The same for a tunnel dug by cubes: {@code spot} is then what its way in this block is called ({@link
 * Spots}, 0 to 63). {@link #NO_SPOT} everywhere else.
 */
public record Foothold(BlockPos cell, Direction surface, int spot) {
    public static final int NO_SPOT = -1;
    public static final int CHANNEL = 64;

    public Foothold {
        cell = cell.immutable();
    }

    public Foothold(BlockPos cell, Direction surface, boolean inChannel) {
        this(cell, surface, inChannel ? CHANNEL : NO_SPOT);
    }

    public Foothold(BlockPos cell, Direction surface) {
        this(cell, surface, false);
    }

    public static Foothold floor(BlockPos cell) {
        return new Foothold(cell, Direction.DOWN);
    }

    public static Foothold ceiling(BlockPos cell) {
        return new Foothold(cell, Direction.UP);
    }

    /** Inside the channel of the block in this cell. */
    public static Foothold channel(BlockPos cell) {
        return new Foothold(cell, Direction.DOWN, true);
    }

    /** On the way called {@code spot} through the block in this cell, a tunnel dug by cubes. */
    public static Foothold way(BlockPos cell, int spot) {
        return new Foothold(cell, Direction.DOWN, spot);
    }

    public boolean isFloor() {
        return surface == Direction.DOWN && !isChannel();
    }

    public boolean isWall() {
        return surface.getAxis().isHorizontal() && !isChannel();
    }

    public boolean isCeiling() {
        return surface == Direction.UP && !isChannel();
    }

    /** Inside a block: in its channel, or on a way of a tunnel dug by cubes. */
    public boolean isChannel() {
        return spot != NO_SPOT;
    }

    /** On a way of a tunnel dug by cubes. */
    public boolean isWay() {
        return spot >= 0 && spot < CHANNEL;
    }

    public boolean inChannel() {
        return isChannel();
    }

    /** A slope this low (in pixels, at its highest) leaves room for an insect over it in its own cell, even under a ceiling. */
    static final int LOW_SLOPE_PIXELS = 8;

    /**
     * Whether an insect can hold on here: the cell is open and the block on that side has a solid face toward it. A
     * slope's cell has a floor too (its surface), if there is room over it: the cell above is open, or the slope is low
     * (at most {@link #LOW_SLOPE_PIXELS}, like a fungus comb on the floor of a room one block tall). In the room over a
     * low slope a wall beside it can be held too (docs/BUGS.md 416: a crust plate, a carpet or a bottom slab lying a
     * block below a floor beside it was left only, never got onto; the legs climb down onto it and up off it by the
     * wall); its ceiling cannot. A channel foothold: the block in the cell has a channel the insect fits through, open
     * out of at least one side.
     */
    public boolean isValid(CellMap map) {
        if (isWay()) {
            return Spots.named(map.ways(cell), spot) != 0;
        }
        if (isChannel()) {
            return map.channelSides(cell) != 0;
        }
        return isValid(map, cell, surface);
    }

    static boolean isValid(CellMap map, BlockPos cell, Direction surface) {
        if (map.isSlope(cell)) {
            if (surface == Direction.DOWN) {
                return map.isOpen(cell.above()) || map.slopeTop(cell) <= LOW_SLOPE_PIXELS;
            }
            return surface.getAxis().isHorizontal() && isLowSlope(map, cell)
                    && map.isSolidFace(cell.relative(surface), surface.getOpposite());
        }
        return map.isOpen(cell) && map.isSolidFace(cell.relative(surface), surface.getOpposite());
    }

    /** Whether the cell holds a slope low enough to leave an insect room over it in its own cell ({@link #LOW_SLOPE_PIXELS}). */
    static boolean isLowSlope(CellMap map, BlockPos cell) {
        return map.isSlope(cell) && map.slopeTop(cell) <= LOW_SLOPE_PIXELS;
    }

    @Override
    public String toString() {
        return cell.toShortString() + (isWay() ? " way " + spot : isChannel() ? " channel" : isFloor() ? " floor" : isCeiling() ? " ceiling" : " " + surface.getSerializedName() + " wall");
    }
}
