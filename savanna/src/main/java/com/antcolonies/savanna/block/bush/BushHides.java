package com.antcolonies.savanna.block.bush;

import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.LilyShape;
import com.antcolonies.savanna.block.plant.WoodlandBushBlock;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Where small insects hide in a bush by day (2026-12-09, the user: crickets "crawl up into the bush so there fully covered
 * and with a maximum of 2 crickets"; the first take, three on the ground under it, came the same day). A grown bush that
 * is alive (the raisin bush, the woodland bush, the natal plum, the kei apple, the popcorn cassia; a burned one hides
 * nothing) has {@link #PLACES} roosts up in its crown, each at the end of one of its climbing lines (the bush files'
 * {@code climbs}: from the ground outside its crown in to a stem's foot, up the stem and out along a branch). An insect
 * that hides in bushes ({@code SmallCreature.hidesInBushes}) walks to a free line's foot and climbs it
 * ({@code animal/BushClimb}). A bush's blocks have nothing to bump into, so such an insect's routes go through them
 * ({@link #bushBlock}); every other animal's still go round.
 * <p>
 * The roosts (my picks, one rule for every bush): a point 10 to 15 px up, within 11.5 px of the stems, so deep in the
 * crown with its leaves all round and over it (the raisin bush's 10.5 to 26.5 px, the woodland bushes' down to the
 * ground and up to 31): a woodland bush's are Neon's {@code hides} ("shady interior branch roost coordinates for daytime
 * insect shelter") in that room, the raisin bush has none, so the ends of its climbing lines there. The first film
 * (2026-12-09) had them up to 21 px, near the raisin bush's top, and both crickets showed from three quarters above. Of
 * these each bush keeps two: one picked by where the bush stands (so bushes differ) and the one farthest from it. Fun
 * first, inspired by real armored crickets and katydids sheltering in shrubs by day.
 */
public final class BushHides {
    /** Roosts in one bush (the user's two). */
    public static final int PLACES = 2;
    /** A roost's room in a crown: this high (blocks: 10 to 15 px) and this near its stems (11.5 px). */
    static final double LOW = 10.0 / 16.0, HIGH = 15.0 / 16.0, OUT = 11.5 / 16.0;

    private BushHides() {
    }

    /** Whether this is one of a bush's blocks that are walls to routes (its root block or a guard). */
    public static boolean bushBlock(BlockState s) {
        Block b = s.getBlock();
        return b instanceof RaisinBushBlock || b instanceof WoodlandBushBlock || b instanceof PlantGuardBlock g && g.walls();
    }

    /** Whether the bush whose root block this is hides insects now: grown and alive (not burned). */
    public static boolean shelters(BlockState root) {
        return root.getBlock() instanceof RaisinBushBlock && RaisinBushBlock.living(root)
                || root.getBlock() instanceof WoodlandBushBlock bush && bush.living(root);
    }

    /**
     * The climbs to the bush's roosts (index: the roost, at most {@link #PLACES}; each from the ground outside its crown
     * to the roost at its end, in world blocks), for the bush whose root block this is; none for anything else.
     */
    public static List<List<Vec3>> climbs(BlockPos root, BlockState state) {
        List<List<Vec3>> all = lines(state);
        if (all.isEmpty()) {
            return List.of();
        }
        List<Vec3> first = all.get(Math.floorMod(Mth.getSeed(root), all.size()));
        List<Vec3> second = null;
        double far = 0.0;
        Vec3 top = first.getLast();
        for (List<Vec3> line : all) {
            double d = line.getLast().distanceToSqr(top);
            if (d > far) {
                far = d;
                second = line;
            }
        }
        List<List<Vec3>> out = new ArrayList<>();
        for (List<Vec3> line : second == null ? List.of(first) : List.of(first, second)) {
            out.add(line.stream().map(p -> p.add(root.getX(), root.getY(), root.getZ())).toList());
        }
        return out;
    }

    /** Every line up to a roost the bush has (blocks from its root block's lowest corner, turned), one a roost. */
    private static List<List<Vec3>> lines(BlockState state) {
        List<List<Vec3>> out = new ArrayList<>();
        if (state.getBlock() instanceof RaisinBushBlock) {
            for (List<Vec3> line : RaisinBushBlock.shapeOf(state).climbs(RaisinBushShape.quarters(state.getValue(RaisinBushBlock.FACING)))) {
                Vec3 end = line.getLast();
                if (deep(end) && out.stream().noneMatch(o -> o.getLast().distanceToSqr(end) < 1.0E-4)) {
                    out.add(line);
                }
            }
        } else if (state.getBlock() instanceof WoodlandBushBlock bush) {
            LilyShape shape = bush.shapeOf(state);
            int quarters = GrownLilyBlock.quarters(state);
            List<Vec3> hides = shape.hides(quarters);
            for (List<Vec3> line : shape.climbs(quarters)) {
                // (the line up to its highest roost)
                for (int i = line.size() - 1; i > 0; i--) {
                    Vec3 p = line.get(i);
                    if (deep(p) && hides.stream().anyMatch(h -> h.distanceToSqr(p) < 1.0E-4)) {
                        out.add(line.subList(0, i + 1));
                        break;
                    }
                }
            }
        }
        return out;
    }

    /** Whether a point of a bush (blocks from its root block's lowest corner) is deep in its crown: a roost's room. */
    private static boolean deep(Vec3 p) {
        return p.y >= LOW && p.y <= HIGH && Math.hypot(p.x - 0.5, p.z - 0.5) <= OUT;
    }
}
