package com.antcolonies.savanna.driver.nest;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.cubes.CutSoilBlock;
import com.antcolonies.cubes.CutSoils;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.CellMap;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.TreeBlocks;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Where a driver ants' nest fits: under a tree, the room right below the trunk, in soil that can be dug in cubes and holds
 * still. Looks only, changes nothing.
 */
public final class DriverSite {
    /** The soils they dig in ({@code data/antcolonies/tags/block/driver_nest_soil.json}): none that falls, no wood, no pulp. */
    public static final TagKey<Block> SOIL = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "driver_nest_soil"));
    /** How far a tree is looked for (blocks), and how much higher or lower than the feet its foot may stand. */
    public static final int REACH = 16;
    private static final int UP_DOWN = 6;
    /** How far any other colony must be: its ants would be foes. */
    public static final int APART = 48;

    /** The plan that fits, or in {@code why} what was in the way at the best tree. */
    public record Found(@Nullable DriverPlan plan, String why) {
    }

    /** A trunk: the middle of its foot, as seen from above, and the height of the first open cell beside it. */
    private record Trunk(double x, double z, int y) {
    }

    private DriverSite() {
    }

    /** The nearest tree a nest fits under. */
    public static Found near(ServerLevel level, BlockPos feet, long seed) {
        for (Colony colony : ColonyManager.get(level).getColonies()) {
            if (colony.getCenter().distSqr(feet) < (double) (APART + REACH) * (APART + REACH)
                    && Math.hypot(colony.getCenter().getX() - feet.getX(), colony.getCenter().getZ() - feet.getZ()) < APART) {
                return new Found(null, "another colony lives " + (int) Math.sqrt(colony.getCenter().distSqr(feet)) + " blocks away (they need " + APART + ")");
            }
        }
        List<Trunk> trunks = trunks(level, feet);
        if (trunks.isEmpty()) {
            return new Found(null, "there is no tree on soil within " + REACH + " blocks");
        }
        String why = null;
        for (Trunk trunk : trunks) {
            if (ColonyManager.get(level).getColonies().stream().anyMatch(c -> Math.hypot(c.getCenter().getX() - trunk.x, c.getCenter().getZ() - trunk.z) < APART
                    && Math.abs(c.getCenter().getY() - trunk.y) < APART)) {
                why = why == null ? "another colony lives nearer than " + APART + " blocks to it" : why;
                continue;
            }
            Found found = under(level, trunk, seed);
            if (found.plan() != null) {
                return found;
            }
            why = why == null ? found.why() : why;
        }
        return new Found(null, "no nest fits under " + (trunks.size() == 1 ? "the tree: " : "any of the " + trunks.size() + " trees near. The nearest: ") + why);
    }

    private static Found under(ServerLevel level, Trunk trunk, long seed) {
        String best = null;
        int bestParts = -1;
        int turn = (int) Math.floorMod(seed, 4L);
        boolean left = (seed >> 2 & 1) == 0;
        for (int t = 0; t < 8; t++) {
            Direction front = Direction.from2DDataValue(turn + t / 2 & 3);
            Direction right = front.getCounterClockWise();
            // the block edge x = 0 and the middle of the row z = 0 as near the trunk's middle as they go
            List<BlockPos> places = new ArrayList<>();
            BlockPos under = BlockPos.containing(trunk.x, trunk.y, trunk.z);
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    places.add(under.relative(right, a).relative(front, b));
                }
            }
            places.removeIf(p -> off(p, right, trunk) > 1.0);
            places.sort(Comparator.comparingDouble(p -> off(p, right, trunk)));
            for (BlockPos ground : places) {
                Object found = fit(level, ground, front, (t & 1) == 0 == left, seed);
                if (found instanceof DriverPlan plan) {
                    return new Found(plan, "");
                }
                String said = (String) found;
                int parts = Integer.parseInt(said.substring(0, said.indexOf(' ')));
                if (parts > bestParts) {
                    bestParts = parts;
                    best = said.substring(said.indexOf(' ') + 1);
                }
            }
        }
        return new Found(null, best);
    }

    /** How far the queen's place under {@code ground} would lie from the trunk's middle, seen from above. */
    private static double off(BlockPos ground, Direction right, Trunk trunk) {
        return Math.hypot(ground.getX() + 0.5 - 0.5 * right.getStepX() - trunk.x, ground.getZ() + 0.5 - 0.5 * right.getStepZ() - trunk.z);
    }

    /** The nest at this very place, or null. */
    @Nullable
    public static DriverPlan at(ServerLevel level, BlockPos ground, Direction front, boolean leftFirst, long seed) {
        return fit(level, ground, front, leftFirst, seed) instanceof DriverPlan plan ? plan : null;
    }

    /** What is in the way at this very place; empty if nothing. */
    public static String whyNot(ServerLevel level, BlockPos ground, Direction front, boolean leftFirst, long seed) {
        return fit(level, ground, front, leftFirst, seed) instanceof String said ? said.substring(said.indexOf(' ') + 1) : "";
    }

    /** The plan, or a text: how far the look came (a number), a blank, and what was in the way. */
    private static Object fit(ServerLevel level, BlockPos ground, Direction front, boolean leftFirst, long seed) {
        DriverPlan first = new DriverPlan(ground, front, seed, leftFirst, 4, 4, ground);
        if (!LandReady.box(level, ground.getX() - 14, ground.getZ() - 14, ground.getX() + 14, ground.getZ() + 14)) {
            return "0 the land is not loaded yet";
        }
        // the roof is whole
        for (int x = DriverPlan.X0; x <= DriverPlan.X1; x++) {
            for (int z = DriverPlan.Z0; z <= DriverPlan.Z1; z++) {
                for (int y = DriverPlan.UPPER + 1; y < 0; y++) {
                    BlockPos at = first.cell(x, y, z);
                    BlockState state = level.getBlockState(at);
                    if (!isSoil(state) && !isWood(state)) {
                        return "1 " + name(state) + " over the room, " + depth(ground, at);
                    }
                }
                BlockPos floor = first.cell(x, DriverPlan.FLOOR - 1, z);
                BlockState under = level.getBlockState(floor);
                if (!under.isCollisionShapeFullBlock(level, floor) || falls(under)) {
                    return "2 " + name(under) + " under the room, " + depth(ground, floor);
                }
            }
        }
        // the slopes come up into the daylight
        int[] ramps = new int[2];
        for (int hole = DriverPlan.LEFT; hole <= DriverPlan.RIGHT; hole++) {
            DriverPlan longest = new DriverPlan(ground, front, seed, leftFirst, DriverPlan.MOST_RAMP, DriverPlan.MOST_RAMP, ground);
            for (int n = DriverPlan.LEAST_RAMP; n <= DriverPlan.MOST_RAMP && ramps[hole] == 0; n++) {
                BlockPos mouth = longest.ramp(hole, n);
                if (isFree(level, mouth) && isFree(level, mouth.above())) {
                    BlockPos under = mouth.below();
                    if (!level.getBlockState(under).isFaceSturdy(level, under, Direction.UP)) {
                        return "3 the " + side(hole) + " hole would open into the air";
                    }
                    ramps[hole] = n;
                }
            }
            if (ramps[hole] == 0) {
                return "3 the " + side(hole) + " hole does not come up into the daylight within " + DriverPlan.MOST_RAMP + " blocks";
            }
        }
        DriverPlan plan = new DriverPlan(ground, front, seed, leftFirst, ramps[0], ramps[1], ground);
        // every block some of which goes is soil that holds still, and nothing beside or over it runs in
        Map<BlockPos, Long> dug = plan.dug();
        Set<BlockPos> open = new HashSet<>();
        for (int hole = DriverPlan.LEFT; hole <= DriverPlan.RIGHT; hole++) {
            for (int n = 0; n <= plan.ramps(hole); n++) {
                open.add(plan.ramp(hole, n));
                open.add(plan.ramp(hole, n).above());
                open.add(plan.ramp(hole, n).above(2));
            }
        }
        for (Map.Entry<BlockPos, Long> e : dug.entrySet()) {
            BlockPos at = e.getKey();
            BlockState state = level.getBlockState(at);
            boolean free = isFree(level, at);
            if (!free && !isSoil(state) || free && !open.contains(at) && e.getValue() == -1L) {
                return "4 " + (free ? "a hollow" : name(state)) + " where they would dig, " + depth(ground, at);
            }
            for (Direction side : Direction.values()) {
                BlockPos by = at.relative(side);
                if (dug.containsKey(by)) {
                    continue;
                }
                BlockState beside = level.getBlockState(by);
                if (!beside.getFluidState().isEmpty()) {
                    return "4 water beside it, " + depth(ground, by);
                }
                if (side != Direction.DOWN && falls(beside)) {
                    return "4 " + name(beside) + " that would fall in, " + depth(ground, by);
                }
                if (e.getValue() == -1L && isFree(level, by) && !open.contains(by) && !open.contains(at)) {
                    return "4 a hollow beside it, " + depth(ground, by);
                }
            }
        }
        // the queen waits outside her first hole, a little to the side of the diggers' way, from there it is a few steps in;
        // no room there: at the trunk's foot, in front or behind, or farther out. Always where she can walk to the hole from
        // (big roots may fence a place in).
        List<BlockPos> waits = new ArrayList<>();
        BlockPos mouth = plan.mouth(plan.firstHole());
        Direction outward = plan.outward(plan.firstHole());
        for (int out : new int[] {2, 3, 1}) {
            for (int side : new int[] {1, 2, -1, 0}) {
                waits.add(mouth.relative(outward, out).relative(front, side));
            }
        }
        for (int z : new int[] {1, 2, 3, 4, 5, -2, -3, -4, -5}) {
            for (int x : new int[] {0, -1, 1, -2}) {
                waits.add(plan.cell(x, 0, z));
            }
        }
        for (int out = 4; out <= 6; out++) {
            for (int side : new int[] {0, 1, -1, 2, -2}) {
                waits.add(mouth.relative(outward, out).relative(front, side));
            }
        }
        CellMap map = new LevelCellMap(level);
        int asked = 0;
        for (BlockPos at : waits) {
            for (int y = 1; y >= -1; y--) {
                BlockPos wait = at.above(y);
                if (isFree(level, wait) && isFree(level, wait.above()) && level.getBlockState(wait.below()).isFaceSturdy(level, wait.below(), Direction.UP)) {
                    if (asked++ > 20) {
                        return "5 no place from which the queen could walk to the hole";
                    }
                    if (AntPathFinder.find(map, wait, mouth, 1500) != null) {
                        return new DriverPlan(ground, front, seed, leftFirst, ramps[0], ramps[1], wait);
                    }
                    break;
                }
            }
        }
        return "5 no level ground beside the trunk for the queen to wait on";
    }

    private static String side(int hole) {
        return hole == DriverPlan.LEFT ? "left" : "right";
    }

    private static String depth(BlockPos ground, BlockPos at) {
        int d = ground.getY() - at.getY();
        return d > 0 ? d + (d == 1 ? " block" : " blocks") + " down at " + at.toShortString() : "at " + at.toShortString();
    }

    private static String name(BlockState state) {
        return state.isAir() ? "a hollow" : state.getBlock().getName().getString();
    }

    /** Soil they dig, whole or already cut. */
    static boolean isSoil(BlockState state) {
        return state.getBlock() instanceof CutSoilBlock || state.is(SOIL) && CutSoils.mayCut(state);
    }

    /** The land's own ground, where loose soil may be heaped: never a path, a floor or a roof. */
    static boolean isLand(BlockState state) {
        return isSoil(state) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD);
    }

    static boolean isWood(BlockState state) {
        return state.is(TreeBlocks.TREE_WOOD) || state.is(BlockTags.LOGS);
    }

    private static boolean falls(BlockState state) {
        return state.getBlock() instanceof FallingBlock;
    }

    /** Nothing there an ant could not walk through. */
    static boolean isFree(ServerLevel level, BlockPos at) {
        BlockState state = level.getBlockState(at);
        return state.isAir() || state.getFluidState().isEmpty() && state.getCollisionShape(level, at).isEmpty();
    }

    /** The trunks near, the nearest first. */
    private static List<Trunk> trunks(ServerLevel level, BlockPos feet) {
        Map<BlockPos, Boolean> feetOfWood = new HashMap<>();
        for (int x = feet.getX() - REACH; x <= feet.getX() + REACH; x++) {
            for (int z = feet.getZ() - REACH; z <= feet.getZ() + REACH; z++) {
                if (!LandReady.at(level, x, z)) {
                    continue;
                }
                for (int y = feet.getY() + UP_DOWN; y >= feet.getY() - UP_DOWN; y--) {
                    BlockPos at = new BlockPos(x, y, z);
                    // (wood with wood over it, standing on soil: a trunk, not a root or a log lying there)
                    if (isWood(level.getBlockState(at)) && isWood(level.getBlockState(at.above())) && isWood(level.getBlockState(at.above(2)))
                            && isSoil(level.getBlockState(at.below()))) {
                        feetOfWood.put(at, true);
                        break;
                    }
                }
            }
        }
        List<Trunk> trunks = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (BlockPos start : feetOfWood.keySet()) {
            if (!seen.add(start)) {
                continue;
            }
            ArrayDeque<BlockPos> open = new ArrayDeque<>(List.of(start));
            double x = 0, z = 0;
            int n = 0, top = Integer.MIN_VALUE;
            while (!open.isEmpty()) {
                BlockPos at = open.poll();
                n++;
                x += at.getX() + 0.5;
                z += at.getZ() + 0.5;
                top = Math.max(top, at.getY());
                for (int a = -1; a <= 1; a++) {
                    for (int b = -1; b <= 1; b++) {
                        for (int c = -1; c <= 1; c++) {
                            BlockPos by = at.offset(a, c, b);
                            if (feetOfWood.containsKey(by) && seen.add(by)) {
                                open.add(by);
                            }
                        }
                    }
                }
            }
            // the ground beside it: the first open cell round the trunk, the commonest height
            Map<Integer, Integer> heights = new HashMap<>();
            for (int a = -3; a <= 3; a++) {
                for (int b = -3; b <= 3; b++) {
                    for (int y = top + 2; y >= top - 3; y--) {
                        BlockPos at = BlockPos.containing(x / n + a, y, z / n + b);
                        if (isFree(level, at) && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP) && !isWood(level.getBlockState(at.below()))) {
                            heights.merge(y, 1, Integer::sum);
                            break;
                        }
                    }
                }
            }
            int y = heights.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(start.getY());
            trunks.add(new Trunk(x / n, z / n, y));
        }
        trunks.sort(Comparator.comparingDouble(t -> feet.distToCenterSqr(t.x, t.y, t.z)));
        return trunks;
    }
}
