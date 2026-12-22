package com.antcolonies.savanna.colony;

import com.antcolonies.colony.ColonyHooks;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.colony.TunnelRoute;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.CellMap;
import com.antcolonies.nav.Foothold;
import com.antcolonies.nav.Route;
import com.antcolonies.species.SpeciesProfile;

import com.antcolonies.savanna.species.SavannaNumbers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The termites-underground safety net, step 0 (the user's plan of 2026-10-17, {@code docs/plans/termites-underground.md}):
 * proves on hundreds of made-up landscapes (rolling hills, cliffs, stone, ponds, caves) that every foraging tunnel the
 * route planner ({@link TunnelRoute}) plans can really be used, like the mound's "never stuck" proof: the real route
 * finder ({@link AntPathFinder}, with the real search budget) walks a termite from the tunnel's start out of its hole
 * and back, and the tunnel never opens to the open air on a hillside (a cave beside it is allowed: the nest walls
 * plaster it shut, {@link NestWalls}). A failure names the landscape's seed and the block.
 */
class GalleryProofTest {
    private static final int LANDSCAPES = 400;
    private static final int SIZE = 60;

    /** One made-up landscape: the top ground block of each column, stone columns, pond columns and cave cells. */
    private static final class Landscape {
        final int[][] height = new int[2 * SIZE + 1][2 * SIZE + 1];
        final Set<Long> stone = new HashSet<>();
        final Set<Long> water = new HashSet<>();
        final Set<BlockPos> caves = new HashSet<>();
        final Set<BlockPos> dug = new HashSet<>();

        Landscape(long seed) {
            Random random = new Random(seed);
            // Rolling hills: a few random bumps, some steep.
            int bumps = 2 + random.nextInt(5);
            double[][] bump = new double[bumps][4];
            for (double[] b : bump) {
                b[0] = random.nextInt(2 * SIZE) - SIZE;
                b[1] = random.nextInt(2 * SIZE) - SIZE;
                b[2] = 4 + random.nextInt(20); // width
                b[3] = random.nextInt(11) - 4; // height (dips too)
            }
            boolean terraces = random.nextInt(3) == 0;
            for (int x = -SIZE; x <= SIZE; x++) {
                for (int z = -SIZE; z <= SIZE; z++) {
                    double h = 64;
                    for (double[] b : bump) {
                        double d = Math.hypot(x - b[0], z - b[1]) / b[2];
                        h += b[3] * Math.exp(-d * d);
                    }
                    if (terraces) {
                        h = Math.floor(h / 3) * 3; // steps of 3: cliffs the tunnel must go round
                    }
                    height[x + SIZE][z + SIZE] = (int) Math.round(h);
                }
            }
            // Stone outcrops, ponds and caves, away from the nest's start.
            for (int i = random.nextInt(6); i > 0; i--) {
                blob(random, stone, 1 + random.nextInt(4));
            }
            for (int i = random.nextInt(3); i > 0; i--) {
                blob(random, water, 1 + random.nextInt(3));
            }
            for (int i = random.nextInt(5); i > 0; i--) {
                int cx = random.nextInt(2 * SIZE - 10) - SIZE + 5;
                int cz = random.nextInt(2 * SIZE - 10) - SIZE + 5;
                if (Math.abs(cx) + Math.abs(cz) < 6) {
                    continue;
                }
                int depth = 1 + random.nextInt(4);
                int length = 2 + random.nextInt(8);
                Direction way = Direction.from2DDataValue(random.nextInt(4));
                for (int k = 0; k < length; k++) {
                    int x = cx + way.getStepX() * k;
                    int z = cz + way.getStepZ() * k;
                    if (inside(x, z)) {
                        caves.add(new BlockPos(x, top(x, z) - depth, z));
                    }
                }
            }
        }

        private void blob(Random random, Set<Long> into, int radius) {
            int cx = random.nextInt(2 * SIZE) - SIZE;
            int cz = random.nextInt(2 * SIZE) - SIZE;
            if (Math.abs(cx) + Math.abs(cz) < 6 + radius) {
                return;
            }
            for (int x = cx - radius; x <= cx + radius; x++) {
                for (int z = cz - radius; z <= cz + radius; z++) {
                    if (inside(x, z) && (x - cx) * (x - cx) + (z - cz) * (z - cz) <= radius * radius) {
                        into.add(column(x, z));
                    }
                }
            }
        }

        boolean inside(int x, int z) {
            return Math.abs(x) <= SIZE && Math.abs(z) <= SIZE;
        }

        int top(int x, int z) {
            return height[Math.clamp(x, -SIZE, SIZE) + SIZE][Math.clamp(z, -SIZE, SIZE) + SIZE];
        }

        /** Water lies in a pond column's top block (the ground is one lower there). */
        boolean isWater(BlockPos pos) {
            return water.contains(column(pos.getX(), pos.getZ())) && pos.getY() == top(pos.getX(), pos.getZ());
        }

        boolean isSolid(BlockPos pos) {
            if (!inside(pos.getX(), pos.getZ())) {
                return pos.getY() <= 64;
            }
            int top = top(pos.getX(), pos.getZ()) - (water.contains(column(pos.getX(), pos.getZ())) ? 1 : 0);
            return pos.getY() <= top && !caves.contains(pos) && !dug.contains(pos);
        }

        /** Open space above the ground (the sky side of a hill), not a cave or a tunnel. */
        boolean isOutsideAir(BlockPos pos) {
            return !isSolid(pos) && !caves.contains(pos) && !dug.contains(pos);
        }

        TunnelRoute.Ground ground() {
            return new TunnelRoute.Ground() {
                @Override
                public Integer groundTop(int x, int z) {
                    if (!inside(x, z)) {
                        return null;
                    }
                    return top(x, z) - (water.contains(column(x, z)) ? 1 : 0);
                }

                @Override
                public boolean mayDig(BlockPos cell) {
                    if (!isSolid(cell) || stone.contains(column(cell.getX(), cell.getZ()))) {
                        return false;
                    }
                    for (Direction side : Direction.values()) {
                        if (isWater(cell.relative(side))) {
                            return false;
                        }
                    }
                    return true;
                }

                @Override
                public boolean mayOpenHole(BlockPos hole) {
                    return mayDig(hole) && !isSolid(hole.above()) && !isWater(hole.above());
                }
            };
        }

        CellMap cells() {
            return new CellMap() {
                @Override
                public boolean isOpen(BlockPos pos) {
                    return !isSolid(pos);
                }

                @Override
                public boolean isSolidFace(BlockPos pos, Direction face) {
                    return isSolid(pos);
                }
            };
        }
    }

    private static long column(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    @Test
    void everyPlannedTunnelCanBeWalkedOutAndBackAndNeverOpensToTheSky() {
        int planned = 0;
        int caveSides = 0;
        List<String> failures = new ArrayList<>();
        for (long seed = 1; seed <= LANDSCAPES; seed++) {
            Landscape land = new Landscape(seed);
            Random random = new Random(seed * 31 + 7);
            // The nest's foraging tunnel start: one under the ground at the middle, already dug (with its shaft up).
            BlockPos start = new BlockPos(0, land.top(0, 0) - 1, 0);
            land.dug.add(start);
            double angle = random.nextDouble() * 2 * Math.PI;
            int distance = 12 + random.nextInt(39); // 12 to 50 blocks out (the planned reach, about 50)
            int fx = (int) Math.round(Math.cos(angle) * distance);
            int fz = (int) Math.round(Math.sin(angle) * distance);
            BlockPos food = new BlockPos(fx, land.top(fx, fz) + 1, fz);
            TunnelRoute.Plan plan = TunnelRoute.plan(start, food, land.ground(), 50 + 16);
            if (plan == null) {
                continue;
            }
            planned++;
            String where = "landscape " + seed + " (food at " + food.toShortString() + ", hole at " + plan.hole().toShortString() + ")";
            caveSides += check(land, start, plan, where, failures);
        }
        System.out.println("[gallery proof] " + planned + " of " + LANDSCAPES + " landscapes got a tunnel, " + caveSides
                + " cave sides (plastered shut by the nest walls), " + failures.size() + " failures");
        failures.forEach(line -> System.out.println("[gallery proof] " + line));
        if (!failures.isEmpty()) {
            fail(failures.size() + " failures, first ones:\n" + String.join("\n", failures.subList(0, Math.min(15, failures.size()))));
        }
        assertTrue(planned >= LANDSCAPES / 2, "too few landscapes got a tunnel to prove anything: " + planned);
    }

    /**
     * Digs the planned tunnel into the landscape and checks it: never open to the sky (every side of a tunnel block is
     * ground, another tunnel block, the hole, or a cave, which the nest walls plaster shut), and walked out of the hole
     * and back in by the real route finder with the real search budget. Failures are added; the cave sides are counted.
     */
    private static int check(Landscape land, BlockPos start, TunnelRoute.Plan plan, String where, List<String> failures) {
        land.dug.addAll(plan.cells());
        land.dug.add(plan.hole());
        int caveSides = 0;
        for (BlockPos cell : plan.cells()) {
            for (Direction side : Direction.values()) {
                BlockPos next = cell.relative(side);
                if (land.caves.contains(next)) {
                    caveSides++;
                } else if (land.isOutsideAir(next) && !next.equals(plan.hole())) {
                    failures.add(where + ": the tunnel block " + cell.toShortString() + " opens to the open air " + side + " [its column's ground at "
                            + land.top(cell.getX(), cell.getZ()) + ", the next column's at " + land.top(next.getX(), next.getZ()) + "]");
                }
            }
        }
        CellMap map = land.cells();
        BlockPos hole = plan.hole();
        java.util.function.Predicate<Foothold> outside = at -> at.isFloor() && at.cell().getY() == hole.getY() + 1
                && Math.abs(at.cell().getX() - hole.getX()) + Math.abs(at.cell().getZ() - hole.getZ()) == 1;
        Route out = AntPathFinder.find(map, AntPathFinder.footholdsIn(map, start), outside, hole, AntPathFinder.DEFAULT_MAX_EXPANSIONS,
                AntPathFinder.StepCosts.NONE);
        if (out == null) {
            failures.add(where + ": no way out of the hole from the tunnel's start " + start.toShortString());
        } else if (AntPathFinder.find(map, out.end().cell(), start, AntPathFinder.DEFAULT_MAX_EXPANSIONS) == null) {
            failures.add(where + ": no way back in from " + out.end().cell().toShortString());
        }
        return caveSides;
    }

    /**
     * The nest's own two foraging tunnels ({@link TunnelRoute#straight}, 8 blocks out from 2 under the entrance, as
     * {@code Nest} plans them on uneven ground) in all four directions on every landscape: the same checks.
     */
    @Test
    void theNestsOwnTunnelsCanBeWalkedOutAndBackAndNeverOpenToTheSky() {
        int planned = 0;
        List<String> failures = new ArrayList<>();
        for (long seed = 1; seed <= LANDSCAPES; seed++) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                Landscape land = new Landscape(seed);
                int entrance = land.top(0, 0);
                for (int y = entrance - 2; y <= entrance; y++) {
                    land.dug.add(new BlockPos(0, y, 0)); // the shaft up to the entrance
                }
                BlockPos start = new BlockPos(0, entrance - 2, 0);
                TunnelRoute.Plan plan = TunnelRoute.straight(start, side, 8, 4, land.ground());
                if (plan == null) {
                    continue;
                }
                planned++;
                check(land, start, plan, "landscape " + seed + " toward " + side + " (hole at " + plan.hole().toShortString() + ")", failures);
            }
        }
        System.out.println("[gallery proof] the nest's own tunnels: " + planned + " of " + 4 * LANDSCAPES + " planned, " + failures.size() + " failures");
        failures.forEach(line -> System.out.println("[gallery proof] " + line));
        if (!failures.isEmpty()) {
            fail(failures.size() + " failures, first ones:\n" + String.join("\n", failures.subList(0, Math.min(15, failures.size()))));
        }
        assertTrue(planned >= 2 * LANDSCAPES, "too few tunnels planned to prove anything: " + planned);
    }

    /**
     * Termites underground, step 1 (holes take turns): on every landscape the nest's own 2 side tunnels, the 4 arms out
     * from them ({@link Galleries#planArms}) and the holes along every tunnel ({@link Galleries#holesAlong}), all dug and
     * every hole open at once (the worst case): no tunnel block opens to the open air but at a hole, no arm block is dug
     * near the middle (the mound and the rooms), the holes keep their spacing and stay off the mound, and from the
     * shaft a termite walks out of every hole and back in, with the real route finder and search budget.
     */
    @Test
    void theArmsAndTheHolesAlongThemCanAllBeWalkedOutOfAndBackIntoAndNeverOpenToTheSky() {
        int landscapes = 0;
        int arms = 0;
        int holes = 0;
        int insteads = 0;
        List<String> failures = new ArrayList<>();
        for (long seed = 1; seed <= LANDSCAPES; seed++) {
            Landscape land = new Landscape(seed);
            int entrance = land.top(0, 0);
            BlockPos center = new BlockPos(0, entrance, 0);
            for (int y = entrance - 2; y <= entrance; y++) {
                land.dug.add(new BlockPos(0, y, 0)); // the shaft up to the entrance
            }
            BlockPos start = new BlockPos(0, entrance - 2, 0);
            Direction front = Direction.NORTH;
            List<NestPlan.ForagingTunnel> own = new ArrayList<>();
            for (Direction side : List.of(front.getCounterClockWise(), front.getClockWise())) {
                TunnelRoute.Plan plan = TunnelRoute.straight(start, side, 8, 4, land.ground());
                if (plan != null) {
                    own.add(new NestPlan.ForagingTunnel(plan.cells(), plan.hole(), side));
                    land.dug.addAll(plan.cells());
                }
            }
            if (own.isEmpty()) {
                continue;
            }
            landscapes++;
            List<Direction> ways = new ArrayList<>();
            own.forEach(tunnel -> ways.add(tunnel.side()));
            ways.add(front);
            ways.add(front.getOpposite());
            List<NestPlan.ForagingTunnel> planned = GalleryWeb.planArms(own, ways, land.ground(), center, 16, 9);
            arms += planned.size();
            List<NestPlan.ForagingTunnel> tunnels = new ArrayList<>(own);
            tunnels.addAll(planned);
            String where = "landscape " + seed;
            for (NestPlan.ForagingTunnel arm : planned) {
                land.dug.addAll(arm.tunnel());
                for (BlockPos cell : arm.tunnel()) {
                    boolean leadIn = own.stream().anyMatch(tunnel -> tunnel.tunnel().contains(cell));
                    if (!leadIn && Math.hypot(cell.getX(), cell.getZ()) < 9) {
                        failures.add(where + ": the arm to the " + arm.side() + " digs " + cell.toShortString() + " near the middle");
                    }
                }
            }
            List<BlockPos> taken = new ArrayList<>(List.of(center));
            tunnels.forEach(tunnel -> taken.add(tunnel.hole()));
            List<NestPlan.ForagingTunnel> all = new ArrayList<>(tunnels);
            for (NestPlan.ForagingTunnel tunnel : tunnels) {
                all.addAll(HoleTurns.holesAlong(tunnel, land.ground(), center, 8, 4, taken));
            }
            holes += all.size();
            Set<BlockPos> holeCells = new HashSet<>();
            all.forEach(tunnel -> holeCells.add(tunnel.hole()));
            for (NestPlan.ForagingTunnel a : all) {
                if (Math.hypot(a.hole().getX(), a.hole().getZ()) < 8 && !own.contains(a)) {
                    failures.add(where + ": a hole at " + a.hole().toShortString() + " under the mound");
                }
                for (NestPlan.ForagingTunnel b : all) {
                    if (a != b && Math.hypot(a.hole().getX() - b.hole().getX(), a.hole().getZ() - b.hole().getZ()) < 4 && tunnels.indexOf(b) < 0) {
                        failures.add(where + ": the holes at " + a.hole().toShortString() + " and " + b.hole().toShortString() + " are too close");
                    }
                }
            }
            // Brain step 4g, step 3: the first hole along an arm is left for good (attacked again and again beside it): a
            // new hole on the same gallery ({@link Galleries#holeInstead}), at least 7 blocks from the attack, off the mound,
            // not beside another hole; it is checked with the rest below (no tunnel open to the air, walked out and in).
            NestPlan.ForagingTunnel attacked = all.stream().filter(tunnel -> !tunnels.contains(tunnel)).findFirst().orElse(null);
            if (attacked != null) {
                BlockPos spot = attacked.hole().east();
                BlockPos under = attacked.tunnel().get(attacked.tunnel().size() - 1);
                NestPlan.ForagingTunnel gallery = null;
                for (NestPlan.ForagingTunnel base : tunnels) {
                    if (base.tunnel().contains(under) && (gallery == null || base.tunnel().size() < gallery.tunnel().size())) {
                        gallery = base;
                    }
                }
                List<BlockPos> holesNow = new ArrayList<>(List.of(center));
                all.forEach(tunnel -> holesNow.add(tunnel.hole()));
                NestPlan.ForagingTunnel instead = gallery == null ? null : HoleTurns.holeInstead(gallery, land.ground(), center, 8, spot, 7.0, holesNow,
                        cell -> Math.hypot(cell.getX() - spot.getX(), cell.getZ() - spot.getZ()) <= 6);
                if (gallery == null) {
                    failures.add(where + ": no gallery found under the hole at " + attacked.hole().toShortString());
                } else if (instead != null) {
                    insteads++;
                    BlockPos hole = instead.hole();
                    if (Math.hypot(hole.getX() - spot.getX(), hole.getZ() - spot.getZ()) < 7 || Math.hypot(hole.getX(), hole.getZ()) < 8
                            || land.top(hole.getX(), hole.getZ()) != hole.getY()) {
                        failures.add(where + ": the new hole at " + hole.toShortString() + " is too near the attack at " + spot.toShortString()
                                + " or the mound, or not at the top of the ground");
                    }
                    for (BlockPos other : holesNow) {
                        if (Math.hypot(hole.getX() - other.getX(), hole.getZ() - other.getZ()) < 2) {
                            failures.add(where + ": the new hole at " + hole.toShortString() + " is beside the hole at " + other.toShortString());
                        }
                    }
                    if (!gallery.tunnel().containsAll(instead.tunnel())) {
                        failures.add(where + ": the new hole at " + hole.toShortString() + " is not on the left hole's gallery");
                    }
                    for (BlockPos cell : instead.tunnel()) {
                        if (Math.hypot(cell.getX() - spot.getX(), cell.getZ() - spot.getZ()) <= 6) {
                            failures.add(where + ": the way to the new hole at " + hole.toShortString() + " passes the attack at " + cell.toShortString());
                        }
                    }
                    all.add(instead);
                    holeCells.add(hole);
                }
            }
            land.dug.addAll(holeCells);
            for (NestPlan.ForagingTunnel tunnel : all) {
                for (BlockPos cell : tunnel.tunnel()) {
                    for (Direction side : Direction.values()) {
                        BlockPos next = cell.relative(side);
                        if (land.isOutsideAir(next) && !holeCells.contains(next) && !(cell.getX() == 0 && cell.getZ() == 0)) {
                            failures.add(where + ": the tunnel block " + cell.toShortString() + " opens to the open air " + side);
                        }
                    }
                }
            }
            CellMap map = land.cells();
            for (NestPlan.ForagingTunnel tunnel : all) {
                BlockPos hole = tunnel.hole();
                java.util.function.Predicate<Foothold> outside = at -> at.isFloor() && at.cell().getY() == hole.getY() + 1
                        && Math.abs(at.cell().getX() - hole.getX()) + Math.abs(at.cell().getZ() - hole.getZ()) == 1;
                Route out = AntPathFinder.find(map, AntPathFinder.footholdsIn(map, start), outside, hole, AntPathFinder.DEFAULT_MAX_EXPANSIONS,
                        AntPathFinder.StepCosts.NONE);
                if (out == null) {
                    failures.add(where + ": no way out of the hole at " + hole.toShortString() + " from the shaft");
                } else if (AntPathFinder.find(map, out.end().cell(), start, AntPathFinder.DEFAULT_MAX_EXPANSIONS) == null) {
                    failures.add(where + ": no way back in from the hole at " + hole.toShortString());
                }
            }
        }
        System.out.println("[gallery proof] arms and holes: " + landscapes + " landscapes, " + arms + " arms, " + holes + " holes, "
                + insteads + " new holes in place of left ones, " + failures.size() + " failures");
        failures.forEach(line -> System.out.println("[gallery proof] " + line));
        if (!failures.isEmpty()) {
            fail(failures.size() + " failures, first ones:\n" + String.join("\n", failures.subList(0, Math.min(15, failures.size()))));
        }
        assertTrue(arms >= 3 * landscapes, "too few arms planned to prove anything: " + arms + " on " + landscapes + " landscapes");
        assertTrue(insteads >= landscapes / 2, "too few new holes in place of left ones to prove anything: " + insteads + " on " + landscapes + " landscapes");
    }

    /** How many landscapes the whole webs are grown on (each is many route plans and walks). */
    private static final int WEB_LANDSCAPES = 100;
    /** How long a web is grown (blocks in all): the most a colony may have (max_length, about 2,400 workers at 1 block per 4). */
    private static final int WEB_LENGTH = 600;

    /**
     * Termites underground, step 2a (the galleries grow tip by tip): on each landscape the arms are planned as in step 1,
     * then the tips grow one piece at a time ({@link Galleries#pickTip}, {@link Galleries#grow}, each piece dug before
     * the next, as in the game) until the web is {@link #WEB_LENGTH} blocks long or no tip can grow, and the holes are
     * laid out along every piece. Checked: no piece dug near the middle; no tunnel block opens to the open air but at a
     * hole; no hole past the reach (50); the tips fork; the web reaches out on every side of the mound on most
     * landscapes (spread evenly); and from the shaft a termite walks out of every hole and back in with the real route
     * finder and search budget (the long walks the game will ask of it).
     */
    @Test
    void wholeWebsGrownTipByTipCanAllBeWalkedAndNeverOpenToTheSky() {
        SavannaNumbers.GalleryNumbers numbers = new SavannaNumbers.GalleryNumbers(true, 16, 4, 6, 0.5, 6, 2);
        int landscapes = 0;
        int pieces = 0;
        int forks = 0;
        int holes = 0;
        int allSides = 0;
        int longest = 0;
        int foodPieces = 0;
        int filledIn = 0;
        List<String> failures = new ArrayList<>();
        for (long seed = 1; seed <= WEB_LANDSCAPES; seed++) {
            Landscape land = new Landscape(seed);
            net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(seed);
            int entrance = land.top(0, 0);
            BlockPos center = new BlockPos(0, entrance, 0);
            for (int y = entrance - 2; y <= entrance; y++) {
                land.dug.add(new BlockPos(0, y, 0));
            }
            BlockPos start = new BlockPos(0, entrance - 2, 0);
            Direction front = Direction.NORTH;
            List<NestPlan.ForagingTunnel> own = new ArrayList<>();
            for (Direction side : List.of(front.getCounterClockWise(), front.getClockWise())) {
                TunnelRoute.Plan plan = TunnelRoute.straight(start, side, 8, 4, land.ground());
                if (plan != null) {
                    own.add(new NestPlan.ForagingTunnel(plan.cells(), plan.hole(), side));
                    land.dug.addAll(plan.cells());
                }
            }
            if (own.isEmpty()) {
                continue;
            }
            landscapes++;
            List<Direction> ways = new ArrayList<>();
            own.forEach(tunnel -> ways.add(tunnel.side()));
            ways.add(front);
            ways.add(front.getOpposite());
            List<NestPlan.ForagingTunnel> web = new ArrayList<>(GalleryWeb.planArms(own, ways, land.ground(), center, 16, 9));
            Set<BlockPos> ownCells = new HashSet<>();
            own.forEach(tunnel -> ownCells.addAll(tunnel.tunnel()));
            List<GalleryWeb.Tip> tips = new ArrayList<>();
            Set<BlockPos> webCells = new HashSet<>();
            for (NestPlan.ForagingTunnel arm : web) {
                land.dug.addAll(arm.tunnel());
                arm.tunnel().stream().filter(cell -> !ownCells.contains(cell)).forEach(webCells::add);
                tips.add(new GalleryWeb.Tip(arm, GalleryWeb.bearing(center, arm.hole()), 0, 8 + random.nextInt(5)));
            }
            Map<BlockPos, Integer> fails = new HashMap<>();
            String where = "landscape " + seed;
            while (webCells.size() < WEB_LENGTH) {
                List<GalleryWeb.Tip> order = new ArrayList<>(tips);
                java.util.Collections.shuffle(order, new Random(seed * 1000 + webCells.size()));
                Set<BlockPos> stopped = new HashSet<>();
                fails.forEach((hole, count) -> {
                    if (count >= 3) {
                        stopped.add(hole);
                    }
                });
                GalleryWeb.Tip tip = GalleryWeb.pickTip(order, center, numbers.reach(), stopped);
                if (tip == null) {
                    break;
                }
                List<GalleryWeb.Tip> grown = GalleryWeb.grow(tip, tips, land.ground(), center, 9, numbers, random);
                if (grown.isEmpty()) {
                    fails.merge(tip.way().hole(), 1, Integer::sum);
                    continue;
                }
                forks += grown.size() > 1 ? 1 : 0;
                tips.remove(tip);
                tips.addAll(grown);
                for (GalleryWeb.Tip piece : grown) {
                    pieces++;
                    web.add(piece.way());
                    List<BlockPos> fresh = piece.way().tunnel().subList(tip.way().tunnel().size(), piece.way().tunnel().size());
                    for (BlockPos cell : fresh) {
                        if (Math.hypot(cell.getX(), cell.getZ()) < 9) {
                            failures.add(where + ": a piece digs " + cell.toShortString() + " near the middle");
                        }
                    }
                    land.dug.addAll(fresh);
                    webCells.addAll(fresh);
                }
            }
            longest = Math.max(longest, webCells.size());
            int grownPieces = web.size();
            // Step 3: pieces out to food from the nearest gallery (2 per landscape, 20 to 45 blocks out, any way).
            int arms = Math.min(4, web.size());
            for (int f = 0; f < 2; f++) {
                double way = random.nextDouble() * Math.PI * 2;
                double out = 20 + random.nextInt(26);
                int fx = (int) Math.round(Math.cos(way) * out);
                int fz = (int) Math.round(Math.sin(way) * out);
                BlockPos food = new BlockPos(fx, land.top(fx, fz) + 1, fz);
                List<NestPlan.ForagingTunnel> from = new ArrayList<>(own);
                from.addAll(web);
                ColonyHooks.GalleryPiece piece = GalleryWeb.planPiece(from, food, land.ground(), center, 9, numbers.reach() + 16);
                if (piece == null) {
                    continue;
                }
                foodPieces++;
                List<BlockPos> cells = piece.tunnel().tunnel();
                List<BlockPos> lead = cells.subList(0, piece.from());
                if (lead.isEmpty() || from.stream().noneMatch(tunnel -> tunnel.tunnel().size() >= lead.size()
                        && tunnel.tunnel().subList(0, lead.size()).equals(lead))) {
                    failures.add(where + ": the piece to the food at " + food.toShortString() + " does not leave from a gallery");
                }
                BlockPos hole = piece.tunnel().hole();
                if (Math.hypot(hole.getX() - fx, hole.getZ() - fz) > TunnelRoute.HOLE_REACH + 1) {
                    failures.add(where + ": the hole " + hole.toShortString() + " of the piece to the food at " + food.toShortString() + " is not beside it");
                }
                List<BlockPos> fresh = cells.subList(piece.from(), cells.size());
                for (BlockPos cell : fresh) {
                    if (Math.hypot(cell.getX(), cell.getZ()) < 9) {
                        failures.add(where + ": the piece to the food digs " + cell.toShortString() + " near the middle");
                    }
                }
                land.dug.addAll(fresh);
                webCells.addAll(fresh);
                web.add(piece.tunnel());
            }
            // No two pieces end at one hole (the user's game, 2026-10-17: two did, and filling one in lost the other's start).
            Set<BlockPos> ends = new HashSet<>();
            own.forEach(tunnel -> ends.add(tunnel.hole()));
            for (NestPlan.ForagingTunnel piece : web) {
                if (!ends.add(piece.hole())) {
                    failures.add(where + ": two pieces end at the hole " + piece.hole().toShortString() + (web.indexOf(piece) >= grownPieces ? " (to food)" : " (grown)"));
                }
            }
            // Filling in: far pieces nothing leads on from are packed with soil, in rounds (back toward their forks); the
            // blocks another tunnel uses stay open. The first arms never fill in.
            for (int round = 0; round < 3; round++) {
                for (int i = web.size() - 1; i >= arms; i--) {
                    NestPlan.ForagingTunnel piece = web.get(i);
                    BlockPos end = piece.tunnel().get(piece.tunnel().size() - 1);
                    Set<BlockPos> others = new HashSet<>(ownCells);
                    for (NestPlan.ForagingTunnel other : web) {
                        if (other != piece) {
                            others.addAll(other.tunnel());
                        }
                    }
                    if (others.contains(end) || random.nextInt(3) != 0) {
                        continue; // something leads on from it (or not this one)
                    }
                    for (BlockPos cell : piece.tunnel()) {
                        if (!others.contains(cell)) {
                            land.dug.remove(cell);
                            webCells.remove(cell);
                        }
                    }
                    web.remove(i);
                    filledIn++;
                }
            }
            for (NestPlan.ForagingTunnel tunnel : web) {
                for (BlockPos cell : tunnel.tunnel()) {
                    if (!land.dug.contains(cell)) {
                        failures.add(where + ": the gallery to " + tunnel.hole().toShortString() + " runs through the filled-in block " + cell.toShortString());
                        break;
                    }
                }
            }
            // The holes: each piece's own, and along every gallery.
            List<BlockPos> taken = new ArrayList<>(List.of(center));
            own.forEach(tunnel -> taken.add(tunnel.hole()));
            web.forEach(tunnel -> taken.add(tunnel.hole()));
            List<NestPlan.ForagingTunnel> all = new ArrayList<>(own);
            all.addAll(web);
            for (NestPlan.ForagingTunnel tunnel : new ArrayList<>(all)) {
                all.addAll(HoleTurns.holesAlong(tunnel, land.ground(), center, 8, 4, taken));
            }
            holes += all.size();
            Set<BlockPos> holeCells = new HashSet<>();
            all.forEach(tunnel -> holeCells.add(tunnel.hole()));
            boolean[] side = new boolean[4];
            for (BlockPos hole : holeCells) {
                double out = Math.hypot(hole.getX(), hole.getZ());
                if (out > numbers.reach() + TunnelRoute.HOLE_REACH) {
                    failures.add(where + ": a hole at " + hole.toShortString() + " is " + Math.round(out) + " blocks out, past the reach");
                }
                if (out >= 20) {
                    side[Math.abs(hole.getX()) >= Math.abs(hole.getZ()) ? (hole.getX() > 0 ? 0 : 1) : (hole.getZ() > 0 ? 2 : 3)] = true;
                }
            }
            allSides += side[0] && side[1] && side[2] && side[3] ? 1 : 0;
            land.dug.addAll(holeCells);
            for (NestPlan.ForagingTunnel tunnel : all) {
                for (BlockPos cell : tunnel.tunnel()) {
                    for (Direction way : Direction.values()) {
                        BlockPos next = cell.relative(way);
                        if (land.isOutsideAir(next) && !holeCells.contains(next) && !(cell.getX() == 0 && cell.getZ() == 0)) {
                            failures.add(where + ": the tunnel block " + cell.toShortString() + " opens to the open air " + way);
                        }
                    }
                }
            }
            CellMap map = land.cells();
            for (NestPlan.ForagingTunnel tunnel : all) {
                BlockPos hole = tunnel.hole();
                java.util.function.Predicate<Foothold> outside = at -> at.isFloor() && at.cell().getY() == hole.getY() + 1
                        && Math.abs(at.cell().getX() - hole.getX()) + Math.abs(at.cell().getZ() - hole.getZ()) == 1;
                Route out = AntPathFinder.find(map, AntPathFinder.footholdsIn(map, start), outside, hole, AntPathFinder.DEFAULT_MAX_EXPANSIONS,
                        AntPathFinder.StepCosts.NONE);
                if (out == null) {
                    Route big = AntPathFinder.find(map, AntPathFinder.footholdsIn(map, start), outside, hole, 400000, AntPathFinder.StepCosts.NONE);
                    failures.add(where + ": no way out of the hole at " + hole.toShortString() + " (" + Math.round(Math.hypot(hole.getX(), hole.getZ()))
                            + " blocks out) from the shaft" + (big == null ? ", none at all (cut off)" : ", but there is one with a bigger search ("
                            + big.size() + " steps): the search budget runs out"));
                } else if (AntPathFinder.find(map, out.end().cell(), start, AntPathFinder.DEFAULT_MAX_EXPANSIONS) == null) {
                    failures.add(where + ": no way back in from the hole at " + hole.toShortString());
                }
            }
        }
        System.out.println("[gallery proof] whole webs: " + landscapes + " landscapes, " + pieces + " pieces, " + forks + " forks, "
                + holes + " holes, the longest web " + longest + " blocks, out on every side on " + allSides + ", " + foodPieces + " pieces out to food, "
                + filledIn + " filled in, " + failures.size() + " failures");
        failures.forEach(line -> System.out.println("[gallery proof] " + line));
        if (!failures.isEmpty()) {
            fail(failures.size() + " failures, first ones:\n" + String.join("\n", failures.subList(0, Math.min(15, failures.size()))));
        }
        assertTrue(forks >= landscapes, "too few forks: " + forks + " on " + landscapes + " landscapes");
        assertTrue(foodPieces >= landscapes, "too few pieces out to food: " + foodPieces + " on " + landscapes + " landscapes");
        assertTrue(filledIn >= landscapes / 2, "too few pieces filled in: " + filledIn + " on " + landscapes + " landscapes");
        assertTrue(allSides >= landscapes * 3 / 4, "the webs should reach out on every side of the mound on most landscapes: " + allSides
                + " of " + landscapes);
    }
}
