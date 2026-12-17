package com.antcolonies.savanna.worldgen.kopje;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.RandomSource;

/**
 * Where the rocky steppe's kopjes stand: the user's pick, "far apart", exactly as the page shows it ({@code tools/drylands/kopje_layout.js};
 * {@code docs/plans/rocky-steppe.md}, "The kopjes' spacing"). One group in every square of Minecraft's structure grid (11 chunks, no nearer
 * than 6 to the next): six in ten a hero kopje with up to two tors trailing off it, the others one or two tors. The tors trail along the
 * land's grain, one direction for a whole world, bent a little a group: granite breaks along its joints, so real kopjes run in lines.
 */
public final class Kopjes {
    static final double HEROES = 0.6;
    /** The weights of none, one, two tors more: round a hero, and round a tor. */
    static final int[] TORS = {1, 2, 1}, ALONE = {2, 2};
    /** How near another one's middle may come to a hero's, and to a tor's. */
    public static final int FROM_HERO = 26, FROM_TOR = 19;
    /** None stands nearer the land's edge than this. */
    public static final int INSIDE = 28;
    /** The farthest a tor stands from its group's middle. */
    public static final int FARTHEST = 42;

    /** A kopje and its middle column's corner. */
    public record Place(Kopje.Pick pick, int x, int z) {
    }

    private Kopjes() {
    }

    /** The group from a square of the grid whose place is {@code x, z}, by its dice alone, its middle one first. */
    public static List<Place> group(RandomSource dice, long world, int x, int z) {
        List<Place> out = new ArrayList<>();
        double grain = KopjeShape.hash2((int) world, (int) (world >>> 32), 99) * Math.PI + (dice.nextDouble() - 0.5) * 0.9;
        boolean hero = dice.nextDouble() < HEROES;
        out.add(new Place(pick(dice, hero), x, z));
        for (int more = weighed(dice, hero ? TORS : ALONE); more > 0; more--) {
            for (int tries = 0; tries < 12; tries++) {
                double way = grain + (dice.nextBoolean() ? 0 : Math.PI) + (dice.nextDouble() - 0.5) * 1.3, far = (hero ? 27 : 20) + 15 * dice.nextDouble();
                double px = x + far * Math.cos(way), pz = z + far * Math.sin(way);
                if (out.stream().noneMatch(k -> Math.hypot(k.x() - px, k.z() - pz) < (k.pick().kind().hero ? FROM_HERO : FROM_TOR))) {
                    out.add(new Place(pick(dice, false), (int) Math.round(px), (int) Math.round(pz)));
                    break;
                }
            }
        }
        return out;
    }

    private static Kopje.Pick pick(RandomSource dice, boolean hero) {
        KopjeShape.Kind[] kinds = KopjeShape.Kind.values(); // (three tors, then three heroes)
        return new Kopje.Pick(kinds[(hero ? 3 : 0) + dice.nextInt(3)], dice.nextInt(1_000_000), dice.nextInt(4), dice.nextBoolean());
    }

    private static int weighed(RandomSource dice, int[] weights) {
        int all = 0;
        for (int w : weights) {
            all += w;
        }
        int at = dice.nextInt(all);
        for (int i = 0; i < weights.length; i++) {
            at -= weights[i];
            if (at < 0) {
                return i;
            }
        }
        return 0;
    }
}
