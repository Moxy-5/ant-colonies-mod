package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.climb.Moves;
import com.antcolonies.savanna.climb.TreeClimb;
import com.antcolonies.savanna.climb.Wood;
import com.antcolonies.savanna.climb.WoodReader;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * How many of new land's trees with a hanging comb the honey badger can climb, how well, and how long the game takes to work
 * each climb out ({@code docs/plans/honey-badger-climb-game.md}, step A). Only a measure, and minutes long, so it runs only when
 * asked for: {@code ANTCOLONIES_CLIMB_SURVEY=4} (every fourth comb; 1 for all of them) with
 * {@code ./gradlew :savanna:test --tests '*BadgerClimbSurveyTest*' --rerun}. Written to {@code build/badger_climb_survey.txt}
 * (in the JUnit game folder). {@code ANTCOLONIES_CLIMB_COMBS=176,464} writes those trees out instead, to be looked at
 * ({@code python tools/badger_climb_game.py look --combs=176,464}).
 */
class BadgerClimbSurveyTest {
    private static Wood wood(BadgerHiveReachTest.Scene s) {
        Wood wood = new Wood(s.x0 * 4, 0, s.z0 * 4, s.nx, s.ny, s.nz);
        for (Long2ObjectMap.Entry<BlockState> e : s.at.long2ObjectEntrySet()) {
            long k = e.getLongKey();
            WoodReader.put(wood, BlockPos.getX(k), BlockPos.getY(k), BlockPos.getZ(k),
                    WoodReader.of(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, e.getValue(), s.cubes.get(k)));
        }
        List<double[]> wax = new ArrayList<>();
        for (int y = s.lower.getY(); y <= s.upper.getY(); y++) {   // (a box round the comb: the survey's, fromWax)
            boolean low = y == s.lower.getY();
            wax.add(new double[] {s.upper.getX() + 0.02, y + (low ? 0.26 : 0), s.upper.getZ() + 0.02, s.upper.getX() + 0.98, y + 1,
                    s.upper.getZ() + 0.98});
        }
        wood.wax(wax);
        return wood;
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "ANTCOLONIES_CLIMB_COMBS", matches = "[0-9,]+")
    void treesToLookAt() throws IOException {
        List<String> wanted = List.of(System.getenv("ANTCOLONIES_CLIMB_COMBS").split(","));
        RandomSource random = RandomSource.create(20261210L);
        BadgerHiveReachTest.Scene[] scenes = new BadgerHiveReachTest.Scene[wanted.size()];
        int combs = 0;
        for (int i = 0; i < 1000; i++) {
            BadgerHiveReachTest.Scene s = BadgerHiveReachTest.bigTree(GiantTreeStructure.pick("big", random), new BlockPos(i * 97, 64, i * 31));
            int at = s == null ? -1 : wanted.indexOf(String.valueOf(combs++));
            if (at >= 0) {
                scenes[at] = s;
            }
        }
        Files.createDirectories(Path.of("build"));
        Files.writeString(Path.of("build/badger_climb_combs.json"), BadgerHiveReachTest.samplesJson(List.of(scenes),
                Arrays.stream(scenes).map(BadgerHiveReachTest::measure).toList()));
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "ANTCOLONIES_CLIMB_SURVEY", matches = "[1-9][0-9]*")
    void howManyTreesHeCanClimb() throws IOException {
        int every = Integer.parseInt(System.getenv("ANTCOLONIES_CLIMB_SURVEY"));
        Moves moves = Moves.of(SavannaMod.class, "antcolonies", "honey_badger");
        assertNotNull(moves);
        RandomSource random = RandomSource.create(20261210L);   // the survey's own trees
        StringBuilder out = new StringBuilder();
        List<Double> times = new ArrayList<>();
        int combs = 0, asked = 0, climbed = 0, over = 0, faulty = 0, seen = 0, ticks = 0;
        Map<String, Integer> whys = new TreeMap<>();
        for (int i = 0; i < 1000; i++) {
            GiantTreeStructure.Pick pick = GiantTreeStructure.pick("big", random);
            BadgerHiveReachTest.Scene s = BadgerHiveReachTest.bigTree(pick, new BlockPos(i * 97, 64, i * 31));
            if (s == null || combs++ % every != 0) {
                continue;
            }
            asked++;
            BadgerHiveReachTest.Way w = BadgerHiveReachTest.search(s, false, true);
            String said;
            double took = 0;
            if (w.path.length == 0) {
                said = "leaves in every way";
                whys.merge(said, 1, Integer::sum);
            } else {
                Wood wood = wood(s);
                long t0 = System.nanoTime();
                TreeClimb c = TreeClimb.plan(moves, wood, w.path[0], w.path[w.path.length - 1]);
                took = (System.nanoTime() - t0) / 1e9;
                times.add(took);
                if (c.why == null) {
                    climbed++;
                    over += c.overTheEdge ? 1 : 0;
                    faulty += c.faulty();
                    seen += c.off(1);
                    ticks += c.ticks();
                }
                said = (c.why == null ? c.overTheEdge ? "climbs, out along the limb" : "climbs, up the bark" : "no: " + c.why)
                        + String.format(Locale.ROOT, "; %d ticks, %d with a fault", c.ticks(), c.faulty());
                if (c.faulty() > 0) {
                    said += String.format(Locale.ROOT, "; off by over 0.5 px %d, 1 px %d, 2 px %d (%s)", c.off(0.5), c.off(1), c.off(2),
                            c.said());
                }
                if (c.why != null) {
                    whys.merge(c.ticks() > 0 ? "it would look wrong" : c.why, 1, Integer::sum);
                }
            }
            out.append(String.format(Locale.ROOT, "%4d %-18s comb %s: %s (%.2f s)%n", combs - 1, s.kind, s.upper.toShortString(), said, took));
        }
        times.sort(null);
        String head = String.format(Locale.ROOT, "The honey badger's climbs worked out by the game: %d trees of %d with a hanging comb%n"
                + "he climbs %d (%d%%), %d of them out along a limb; %.1f%% of their ticks have a fault, %.1f%% one over a pixel; not climbed: %s%n"
                + "time a tree: half within %.2f s, 9 in 10 within %.2f s, the longest %.2f s%n%n", asked, combs, climbed,
                100 * climbed / Math.max(1, asked), over, 100.0 * faulty / Math.max(1, ticks), 100.0 * seen / Math.max(1, ticks), whys, times.get(times.size() / 2),
                times.get(times.size() * 9 / 10), times.get(times.size() - 1));
        Files.createDirectories(Path.of("build"));
        Files.writeString(Path.of("build/badger_climb_survey.txt"), head + out);
        System.out.println(head);
    }
}
