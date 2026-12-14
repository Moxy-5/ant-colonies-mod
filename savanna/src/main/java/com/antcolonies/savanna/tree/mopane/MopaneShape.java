package com.antcolonies.savanna.tree.mopane;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.tree.TreeLife;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The mopane of the red thornveld (<i>Colophospermum mopane</i>), as Neon's approved page builds it ({@code
 * references/red_thornveld/neon_mopane.html}, {@code emitVariant3}, "cozy draped bushveld"): whole blocks as Minecraft's
 * own trees, a trunk one block thick stepping out into a few boughs, a crown of three layers with its corners hanging
 * down a block or two; and the low mound elephants browse it to. {@link #page} is the page's own tree, held to it block for
 * block by the build's check; {@link #grown} is a tree of the game's: one of those turned, mirrored, its crown's corners
 * and hanging ends its own, now and then without its top layer (Neon's lower heights), by its seed. Plain code, no game in it.
 *
 * <p>Growing up ({@link #at}, by the tree book's age) it is a bush a block high, then a slim young tree, then its own
 * grown tree one block short with a smaller crown, then that (my picks: the page has only the seedling and the grown ones).
 */
public final class MopaneShape {
    /** Neon's forms: browsed to a low mound, the common tree, the tall one. */
    public enum Form {
        SCRUB, BUSHVELD, CATHEDRAL
    }

    /** The colour of its leaves: green, or turning gold or copper as mopane does through the dry months; mixed within a grove. */
    public enum Coat {
        OLIVE, OCHRE, COPPER
    }

    /** A sprig of mistletoe on it: where, and the side of it its trunk is on (null: it hangs from the leaves or wood over it). */
    public record Sprig(long at, @Nullable Direction trunk) {
    }

    /**
     * A tree: its wood (its trunk straight up from its foot at (0, 0, 0), {@code trunk} blocks of it, then its boughs, each touching
     * the last by a side, an edge or a corner) and its leaves, in blocks ({@link BlockPos#asLong}); a leaf may lie where wood is, which then shows.
     */
    public record Tree(Form form, Coat coat, boolean dead, int trunk, LongOpenHashSet wood, LongOpenHashSet leaves) {
        /** Whether a leaf has none under it: the crown's shaded underside. */
        public boolean under(long leaf) {
            return !leaves.contains(BlockPos.offset(leaf, Direction.DOWN));
        }

        /** How far it reaches from its foot, in blocks. */
        public int reach() {
            int far = 0;
            for (LongOpenHashSet of : List.of(wood, leaves)) {
                for (long c : of) {
                    far = Math.max(far, Math.max(Math.abs(BlockPos.getX(c)), Math.abs(BlockPos.getZ(c))));
                }
            }
            return far;
        }
    }

    /** Set in a tree's seed: it stands beside a dust hollow, its trunk's two lowest blocks rubbed red by what bathes there. */
    private static final long RUBBED = 1L << 40;
    /** Neon's shares of the forms and the coats. */
    private static final double SCRUBS = 0.2, BUSHVELDS = 0.5, OLIVES = 0.3, OCHRES = 0.35;
    /** One tree in this many stands dead, and one living grown tree in this many carries mistletoe (my picks). */
    private static final int DEAD_ONE_IN = 11, MISTLETOE_ONE_IN = 5;
    /** Of the trees this share is without its top layer (my pick; the heights Neon gives are 6 to 7 and 7 to 8). */
    private static final double CAPLESS = 0.35;
    /** The ages at which a growing one takes its next look: a slim young tree, its own one block short, itself. */
    static final double SLIM = 0.2, SHORT = TreeLife.YOUNG_END, WHOLE = 0.8;

    private MopaneShape() {
    }

    private static Random dice(long seed, int salt) {
        return TreeLife.dice(seed & ~RUBBED, salt);
    }

    public static Form form(long seed) {
        double r = dice(seed, -501).nextDouble();
        return r < SCRUBS ? Form.SCRUB : r < SCRUBS + BUSHVELDS ? Form.BUSHVELD : Form.CATHEDRAL;
    }

    public static Coat coat(long seed) {
        double r = dice(seed, -502).nextDouble();
        return r < OLIVES ? Coat.OLIVE : r < OLIVES + OCHRES ? Coat.OCHRE : Coat.COPPER;
    }

    /** Whether the tree of this seed stands dead in new land: bare grey wood (never a browsed one, which sprouts again). */
    public static boolean dead(long seed) {
        return form(seed) != Form.SCRUB && dice(seed, -503).nextInt(DEAD_ONE_IN) == 0;
    }

    /** A number like this one whose tree can grow up from a seedling: any that stands green (this one itself if it does). */
    public static long growing(long seed) {
        long s = seed;
        while (dead(s)) {
            s = s * 1103515245L + 12345 & 0xFFFFFFFFL;
        }
        return s;
    }

    /** The same tree beside a dust hollow, its trunk rubbed red. */
    public static long rubbed(long seed) {
        return seed | RUBBED;
    }

    public static boolean isRubbed(long seed) {
        return (seed & RUBBED) != 0;
    }

    /** The page's own tree of a form. */
    public static Tree page(Form form, Coat coat, boolean dead) {
        return new Maker(0, true).tree(form, coat, dead);
    }

    /** The tree of this seed, full grown. */
    public static Tree grown(long seed) {
        return at(seed, 1);
    }

    /** The tree of this seed at an age past its seedling's ({@link TreeLife#YOUNG}). */
    public static Tree at(long seed, double age) {
        Random r = dice(seed, -504);
        int quarters = r.nextInt(4);
        boolean mirrored = r.nextBoolean();
        Maker maker = new Maker(1 + r.nextInt(1 << 16), r.nextDouble() >= CAPLESS);
        Form form = form(seed);
        Tree made = age >= (form == Form.SCRUB ? SHORT : WHOLE) ? maker.tree(form, coat(seed), dead(seed)) : maker.young(form, coat(seed), age);
        return new Tree(made.form, made.coat, made.dead, made.trunk, turned(made.wood, quarters, mirrored), turned(made.leaves, quarters, mirrored));
    }

    private static LongOpenHashSet turned(LongOpenHashSet cells, int quarters, boolean mirrored) {
        LongOpenHashSet out = new LongOpenHashSet(cells.size());
        for (long c : cells) {
            int x = mirrored ? -BlockPos.getX(c) : BlockPos.getX(c), z = BlockPos.getZ(c);
            for (int i = 0; i < quarters; i++) {
                int was = x;
                x = -z;
                z = was;
            }
            out.add(BlockPos.asLong(x, BlockPos.getY(c), z));
        }
        return out;
    }

    /** The mistletoe on the grown tree of this seed: none on most; one or two sprigs, under its crown or on its trunk. */
    public static List<Sprig> mistletoe(long seed, Tree tree) {
        Random r = dice(seed, -505);
        if (tree.dead || tree.form == Form.SCRUB || r.nextInt(MISTLETOE_ONE_IN) != 0) {
            return List.of();
        }
        LongArrayList under = new LongArrayList(); // the free cells under its crown a player walks below
        for (long c : sorted(tree.leaves)) {
            long below = BlockPos.offset(c, Direction.DOWN);
            if (BlockPos.getY(below) >= 2 && !tree.leaves.contains(below) && !tree.wood.contains(below)) {
                under.add(below);
            }
        }
        List<Sprig> out = new ArrayList<>();
        for (int i = 1 + r.nextInt(2); i > 0 && !under.isEmpty(); i--) {
            Direction side = Direction.from2DDataValue(r.nextInt(4));
            long on = BlockPos.asLong(-side.getStepX(), tree.trunk - 1, -side.getStepZ());
            boolean trunk = r.nextInt(3) == 0 && !tree.leaves.contains(on) && !tree.wood.contains(on);
            Sprig sprig = trunk ? new Sprig(on, side) : new Sprig(under.removeLong(r.nextInt(under.size())), null);
            if (out.stream().noneMatch(o -> o.at == sprig.at)) {
                out.add(sprig);
            }
        }
        return out;
    }

    /** Its cells in one order whatever the set's own (the dice pick among them). */
    static long[] sorted(LongOpenHashSet cells) {
        long[] out = cells.toLongArray();
        java.util.Arrays.sort(out);
        return out;
    }

    /** A tree cut down: its stump (its foot block), its trunk lying {@code way}, and the boughs that did not break under it. */
    public record Fallen(Direction way, LongOpenHashSet trunk, LongOpenHashSet boughs) {
    }

    /** The tree turned over toward its heavier side, its trunk flat on the ground a block from its stump. */
    public static Fallen fallen(Tree tree) {
        double mx = 0, mz = 0;
        for (LongOpenHashSet of : List.of(tree.wood, tree.leaves)) {
            for (long c : of) {
                mx += BlockPos.getX(c);
                mz += BlockPos.getZ(c);
            }
        }
        Direction way = Math.abs(mx) > Math.abs(mz) ? mx > 0 ? Direction.EAST : Direction.WEST : mz > 0 ? Direction.SOUTH : Direction.NORTH;
        LongOpenHashSet trunk = new LongOpenHashSet(), boughs = new LongOpenHashSet();
        for (long c : tree.wood) {
            int up = BlockPos.getY(c), over = -(BlockPos.getX(c) * way.getStepX() + BlockPos.getZ(c) * way.getStepZ());
            if (up == 0 || over < 0) {
                continue; // the stump; a bough on the side it fell on
            }
            Direction side = way.getClockWise();
            int aside = BlockPos.getX(c) * side.getStepX() + BlockPos.getZ(c) * side.getStepZ();
            (up < tree.trunk ? trunk : boughs).add(BlockPos.asLong(way.getStepX() * up + side.getStepX() * aside, over, way.getStepZ() * up + side.getStepZ() * aside));
        }
        return new Fallen(way, trunk, boughs);
    }

    /** Builds a tree as the page does. {@code own}: 0 for the page's own ragged corners, any other number for others. */
    private record Maker(int own, boolean cap) {
        private Tree tree(Form form, Coat coat, boolean dead) {
            LongOpenHashSet wood = new LongOpenHashSet(), leaves = new LongOpenHashSet();
            int trunk = form == Form.SCRUB ? 2 : form == Form.BUSHVELD ? 3 : 4;
            for (int y = 0; y < trunk; y++) {
                wood.add(BlockPos.asLong(0, y, 0));
            }
            if (form == Form.SCRUB) {
                disk(leaves, 0, 1, 0, 2, 1, true, 71);
                disk(leaves, 0, 2, 0, 2, 2, true, 72);
                disk(leaves, 0, 3, 0, 1, 1, true, 73);
            } else {
                boughs(wood, trunk);
                if (dead && own != 0) { // (the page's bough to the south-east meets the trunk at a corner only: with no leaves round it, it hung in the air; my pick)
                    wood.add(BlockPos.asLong(0, trunk, 0));
                }
                int y = trunk + 1;
                disk(leaves, 0, y, 0, 3, 3, true, 81);
                disk(leaves, 0, y + 1, 0, 2, 2, true, 82);
                if (cap) {
                    disk(leaves, -1, y + 2, 0, 1, 1, false, 83);
                }
                disk(leaves, 1, y + 1, 1, 2, 2, true, 84);
                disk(leaves, -1, y + 1, -1, 2, 1, true, 85);
                int[][] hanging = {{-2, -1}, {-2, 1}, {2, 2}, {2, -1}, {0, -2}, {1, 2}, {-1, 2}};
                for (int[] at : hanging) {
                    leaves.add(BlockPos.asLong(at[0], y - 1, at[1]));
                    if (hash(at[0] + 7, at[1] + 13, 89 + 131 * own) > 0.55) {
                        leaves.add(BlockPos.asLong(at[0], y - 2, at[1]));
                    }
                }
            }
            return new Tree(form, coat, dead, trunk, wood, dead ? new LongOpenHashSet() : leaves);
        }

        private static void boughs(LongOpenHashSet wood, int fork) {
            for (int[] at : new int[][] {{-1, 0, 0}, {-1, 1, -1}, {1, 0, 1}, {1, 1, 1}, {0, 0, -1}}) {
                wood.add(BlockPos.asLong(at[0], fork + at[1], at[2]));
            }
        }

        /** It growing up (the looks between are my picks). */
        private Tree young(Form form, Coat coat, double age) {
            LongOpenHashSet wood = new LongOpenHashSet(), leaves = new LongOpenHashSet();
            int trunk;
            if (age < SLIM) {
                trunk = 1;
                disk(leaves, 0, 1, 0, 1, 1, true, 61);
            } else if (age < SHORT) {
                trunk = 2;
                disk(leaves, 0, 2, 0, 1, 1, false, 62);
                disk(leaves, 0, 3, 0, 1, 1, true, 63);
            } else {
                trunk = form == Form.BUSHVELD ? 2 : 3;
                boughs(wood, trunk);
                disk(leaves, 0, trunk + 1, 0, 2, 2, true, 64);
                disk(leaves, 0, trunk + 2, 0, 1, 1, false, 65);
                leaves.add(BlockPos.asLong(-2, trunk, 0));
                leaves.add(BlockPos.asLong(0, trunk, 2));
            }
            for (int y = 0; y < trunk; y++) {
                wood.add(BlockPos.asLong(0, y, 0));
            }
            return new Tree(form, coat, false, trunk, wood, leaves);
        }

        /** The page's {@code addDisk}: a round layer of leaves, its corners ragged. */
        private void disk(LongOpenHashSet into, int cx, int y, int cz, int rx, int rz, boolean trim, int salt) {
            for (int dx = -rx; dx <= rx; dx++) {
                for (int dz = -rz; dz <= rz; dz++) {
                    if (trim && Math.abs(dx) == rx && Math.abs(dz) == rz && hash(dx + cx * 3, dz + cz * 5, salt + 131 * own) > 0.25) {
                        continue;
                    }
                    if (dx * dx / (rx * rx + 0.35) + dz * dz / (rz * rz + 0.35) <= 1.05) {
                        into.add(BlockPos.asLong(cx + dx, y, cz + dz));
                    }
                }
            }
        }
    }

    /** The page's {@code hash2}, bit for bit. */
    static double hash(int x, int z, int seed) {
        int h = x * 374761393 ^ z * 668265263 ^ seed * 1442695041;
        h = (h ^ h >>> 13) * 1274126177;
        return Integer.toUnsignedLong(h ^ h >>> 16) / 4294967295.0;
    }
}
