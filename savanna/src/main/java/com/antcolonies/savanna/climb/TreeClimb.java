package com.antcolonies.savanna.climb;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import javax.annotation.Nullable;

/**
 * One climber's climb of one tree, worked out whole before he sets off: his way up, the ready-made moves laid along it on the
 * real wood, and the checks run on every tick of it. Nothing is worked out while he climbs. Safe on a thread of its own:
 * it reads only what it is given.
 *
 * <p>The rule is {@code tools/badger_lay.py}'s, looked at and approved on its page; the moves come from the climber's own data
 * file ({@link Moves}). Change either there first.
 */
public final class TreeClimb {
    /**
     * What an eye sees (px, a 16th of a block): a tree where something of him is further out of place ({@link ClimbCheck#off})
     * on more than one tick in twenty he leaves alone. Not the checks' own count of faults: they are far finer (a belly a third
     * of a pixel in the bark), and turned down trees whose climbs look right.
     */
    private static final double SEEN = 1.0, MOST_SEEN = 0.05;
    /** How long he stands at the top (ticks). */
    private static final int PAUSE = 20;

    /** Why he does not climb this tree (null: he does). */
    @Nullable
    public final String why;
    /** The laid climb, a tick after another: its clip's name, his body's place and turn, his bones; empty with no way up. */
    final List<PlainClimb.Step> steps;
    final List<ClimbLayer.Laid> laid;
    /** What the checks found on each tick ({@link ClimbCheck}; 0: nothing). */
    final int[] faults;
    /** How far out of place the worst of him is on each tick (px, {@link ClimbCheck#off}). */
    final double[] off;
    /** Over an edge and out along a limb, or up the bark all the way. */
    public final boolean overTheEdge;

    private TreeClimb(@Nullable String why, List<PlainClimb.Step> steps, List<ClimbLayer.Laid> laid, int[] faults, double[] off,
            boolean edge) {
        this.why = why;
        this.steps = steps;
        this.laid = laid;
        this.faults = faults;
        this.off = off;
        this.overTheEdge = edge;
    }

    /** The climb from the ground near {@code start} to within a quarter block of {@code goal} (blocks, in the wood's own frame). */
    public static TreeClimb plan(Moves moves, Wood wood, double[] start, double[] goal) {
        ClimbWay search = new ClimbWay(moves, wood);
        ClimbWay.Route way = search.find(start, goal);
        if (way == null) {
            return new TreeClimb(search.why, List.of(), List.of(), new int[0], new double[0], false);
        }
        PlainClimb plain = PlainClimb.on(moves, way, PAUSE);
        ClimbLayer layer = new ClimbLayer(moves, wood, plain);
        List<ClimbLayer.Laid> laid = layer.run();
        double[] off = new double[laid.size()];
        int[] faults = layer.faults(laid, off);
        long seen = Arrays.stream(off).filter(d -> d > SEEN).count();
        String why = seen > MOST_SEEN * off.length ? seen + " of " + off.length + " ticks look wrong" : null;
        return new TreeClimb(why, plain.steps, laid, faults, off, way.edge() != null);
    }

    /** How many game ticks the whole climb takes, up and down. */
    public int ticks() {
        return laid.size();
    }

    /** How many of them have a fault, however small. */
    public int faulty() {
        return (int) Arrays.stream(faults).filter(f -> f != 0).count();
    }

    /** How many ticks have something of him so far out of place (px). */
    public int off(double px) {
        return (int) Arrays.stream(off).filter(d -> d > px).count();
    }

    /** What the faults are, in words: each kind, and the moves it happens in, the most first (for the tools and tests). */
    public String said() {
        Map<String, Integer> kinds = new TreeMap<>(), moves = new TreeMap<>();
        for (int i = 0; i < faults.length; i++) {
            for (int k = 0; k < ClimbCheck.SAID.length; k++) {
                if ((faults[i] >> k & 1) != 0) {
                    kinds.merge(ClimbCheck.SAID[k], 1, Integer::sum);
                }
            }
            if (faults[i] != 0) {
                moves.merge(steps.get(i).clip(), 1, Integer::sum);
            }
        }
        return most(kinds) + (moves.isEmpty() ? "" : " | in " + most(moves));
    }

    private static String most(Map<String, Integer> of) {
        return of.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).map(e -> e.getKey() + " " + e.getValue())
                .collect(Collectors.joining(", "));
    }
}
