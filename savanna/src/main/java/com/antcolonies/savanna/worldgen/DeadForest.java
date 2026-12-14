package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.antcolonies.savanna.tree.leadwood.LeadwoodShape;
import com.antcolonies.savanna.tree.leadwood.LeadwoodShape.Form;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;

/**
 * Which dead trees the deadwood flats have in each chunk and where ({@code docs/plans/deadwood-flats.md}, "The dead forest"; the
 * user, 2026-12-14: "I honestly want it to be a forest of dead trees"; of the page's ranges "1-3 is perfect"): plain numbers,
 * the land asked through a {@link Site} ({@link DeadForestFeature} for new land and the command).
 *
 * <p>Every chunk plants its own {@link #FEWEST} to {@link #MOST} leadwoods, thick stands and thin places by a slow noise, each number
 * alike often. A chunk keeps its trees off the first tree of each chunk beside it, whose place it works out itself, so the chunks
 * may be made in any order and none asks what another did. The rule is the page's ({@code tools/dead_forest_look.js}, its {@code
 * lists} and {@code counts}): change it there first, then here.
 *
 * <p>Toward the flats' edge the forest thins out to nothing over the last blocks, tree by tree ({@link #FIRST} to {@link
 * DryGround#FADE}), the whole sentinels and old giants ending sooner ({@link #WHOLE}).
 */
public final class DeadForest {
    /** A chunk's trees, the fewest and the most (the user, 2026-12-14). */
    public static final int FEWEST = 1, MOST = 3;
    /** From which number of the slow noise on a chunk has a second tree, and a third: a third of the chunks each. */
    private static final double[] THICK = {0.516, 0.733};
    /** How deep in the flats (blocks, {@link Drylands#intoFlats}) the first lying and broken trees are found, and the whole ones (Neon's edge: one thing after another, 0 to 40). */
    public static final int FIRST = 12, WHOLE = 26;
    /** No tree stands nearer an old river's line than this: its dry bed runs open through the forest. */
    public static final double BED = 5.5;
    /** Of a chunk's first tree and of its others, the share of each {@link Form} (the first is never a slim pole). */
    private static final double[] FIRST_FORMS = shares(0.56, 0.20, 0.14, 0.10, 0), FORMS = shares(0.30, 0.19, 0.13, 0.05, 0.33);
    /** How near two trees stand: at 1 their boughs just meet; and so many blocks more. */
    static final double TOUCH = 0.74, BETWEEN = 0.6;
    /** A lying trunk is as wide as its wood on one side only: this is room enough round its middle. */
    private static final double LYING = 3.2;
    private static final int THROWS = 40;
    /** With less room than this a tree is left out (on land that takes none of the good places). */
    private static final double LEAST_ROOM = 0.5;

    /** The size of the places where one thing gathers at the trunks, in blocks; up to which of the noise it is dust, over how much of it that ends, and from which on it is grass. */
    private static final double GATHERED = 11, DUSTY = 0.30, DUST_ENDS = 0.06, GRASSY = 0.66;

    private DeadForest() {
    }

    private static double[] shares(double sentinel, double stag, double trunk, double giant, double pole) {
        return new double[] {sentinel, stag, trunk, giant, pole};
    }

    /** The land asked. */
    public interface Site {
        /** How many blocks inside the flats a column lies, 0 or less where the land is kept open. */
        double into(int x, int z);

        /** Stands the tree there ({@link LeadwoodShape#form} of its seed says which), if the ground will have it. */
        boolean stand(long tree, int x, int z);
    }

    private record Spot(int x, int z, double reach) {
        private double room(int x, int z, double reach) {
            return Math.hypot(x - this.x, z - this.z) / (TOUCH * (reach + this.reach) + BETWEEN);
        }
    }

    /**
     * What has gathered at the foot of the dead wood round a spot, from one slow noise, or every trunk would stand in grass with a
     * pile of dust behind it: dust where it is low, the last grass where it is high, and bare ground between.
     */
    private static double gathered(long seed, int x, int z) {
        return DryGround.noise(seed, x, z, GATHERED, 650);
    }

    /** How much of its dust ({@link DustDrifts}) the dead wood there holds, 0 to 1. */
    public static double dusty(long seed, int x, int z) {
        return 1 - DryGround.smooth((gathered(seed, x, z) - DUSTY) / DUST_ENDS);
    }

    /** Whether the last grass ({@link GrassFields#tucked}) grows round the dead wood there. */
    static boolean grassy(long seed, int x, int z) {
        return gathered(seed, x, z) > GRASSY;
    }

    /** How many trees a chunk of the flats has. */
    public static int number(long seed, int cx, int cz) {
        double thick = DryGround.noise(seed, cx, cz, 2.1, 640) + 0.25 * DryGround.hash(seed, cx, cz, 641);
        return thick < THICK[0] ? 1 : thick < THICK[1] ? 2 : 3;
    }

    /** One of a chunk's trees by its dice, which go on to throw its places: {@code deep} so far inside the flats it needs to stand. */
    private record Tree(RandomSource dice, Form form, long looks, double reach, double deep, int x0, int z0, int edge) {
        private static Tree of(long seed, int cx, int cz, int i) {
            RandomSource dice = new XoroshiroRandomSource(seed ^ cx * 0x9E3779B97F4A7C15L ^ cz * 0xC2B2AE3D27D4EB4FL ^ 0x64656164776F6F64L + i * 0x165667B19E3779F9L);
            Form form = form(dice.nextDouble(), i == 0 ? FIRST_FORMS : FORMS);
            long looks = dice.nextLong();
            double deep = FIRST + (DryGround.FADE - FIRST) * dice.nextDouble();
            return new Tree(dice, form, looks, form == Form.TRUNK ? LYING : LeadwoodShape.reach(form, LeadwoodShape.seed(form, looks)), deep, cx << 4, cz << 4, i == 0 ? 3 : 1);
        }

        private static Form form(double roll, double[] shares) {
            for (Form form : Form.values()) {
                if ((roll -= shares[form.ordinal()]) < 0) {
                    return form;
                }
            }
            return Form.SENTINEL;
        }

        private Spot next() {
            return new Spot(x0 + edge + dice.nextInt(16 - 2 * edge), z0 + edge + dice.nextInt(16 - 2 * edge), reach);
        }

        /** Its seed, so many blocks inside the flats: the whole ones are snapped short by the edge. */
        private long seed(double into) {
            return LeadwoodShape.seed(into < WHOLE && (form == Form.SENTINEL || form == Form.GIANT) ? Form.STAG : form, looks);
        }
    }

    /** Plants a chunk's trees; how many found a place. */
    public static int plant(long seed, int cx, int cz, Site site) {
        List<Spot> others = new ArrayList<>();
        int planted = 0;
        for (int i = 0, trees = number(seed, cx, cz); i < trees; i++) {
            Tree tree = Tree.of(seed, cx, cz, i);
            if (i == 1) {
                for (int k = 0; k < 9; k++) {
                    if (k != 4) {
                        others.add(Tree.of(seed, cx + k % 3 - 1, cz + k / 3 - 1, 0).next());
                    }
                }
            }
            Spot stands = null;
            List<Spot> tight = new ArrayList<>();
            for (int t = 0; t < THROWS && stands == null; t++) {
                Spot at = tree.next();
                if (room(at, others) < 1) {
                    tight.add(at);
                } else if (stand(site, tree, at)) {
                    stands = at;
                }
            }
            tight.sort(Comparator.comparingDouble(at -> -room(at, others)));
            for (int t = 0; t < tight.size() && stands == null && room(tight.get(t), others) >= LEAST_ROOM; t++) {
                stands = stand(site, tree, tight.get(t)) ? tight.get(t) : null;
            }
            if (stands != null) {
                others.add(stands);
                planted++;
            }
        }
        return planted;
    }

    private static double room(Spot at, List<Spot> others) {
        double room = 1;
        for (Spot o : others) {
            room = Math.min(room, o.room(at.x, at.z, at.reach));
        }
        return room;
    }

    private static boolean stand(Site site, Tree tree, Spot at) {
        double into = site.into(at.x, at.z);
        return into >= tree.deep && site.stand(tree.seed(into), at.x, at.z);
    }
}
