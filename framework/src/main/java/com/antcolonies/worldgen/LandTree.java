package com.antcolonies.worldgen;

import net.minecraft.world.level.biome.Climate;

/**
 * Minecraft's search for the land that fits a spot's climate best, with the same steps in the same order (so the same land
 * even where two fit equally well) on numbers laid side by side (night of 2026-12-22). A chunk asks it 1,536 times, and each
 * ask compares the climate with dozens of branches of a tree. Minecraft's branches keep each number's range as an object of
 * its own, and always add up all seven; here a branch's sum is stopped as soon as it is too great to win.
 */
public final class LandTree {
    /** A branch or a leaf of Minecraft's tree ({@code mixin/LandNodeMixin}, {@code LandBranchMixin}, {@code LandLeafMixin}). */
    public interface Node {
        Climate.Parameter[] antcolonies$ranges();

        /** The branches off this one, or null for a leaf. */
        default Object[] antcolonies$branches() {
            return null;
        }

        /** A leaf's land. */
        default Object antcolonies$land() {
            return null;
        }
    }

    private static final int NUMBERS = 7;

    private static final class Branch {
        /** Least and greatest of each number, one after the other. */
        final long[] ranges = new long[2 * NUMBERS];
        final Branch[] branches;
        final Object land;

        Branch(Node node) {
            Climate.Parameter[] from = node.antcolonies$ranges();
            for (int i = 0; i < NUMBERS; i++) {
                ranges[2 * i] = from[i].min();
                ranges[2 * i + 1] = from[i].max();
            }
            Object[] off = node.antcolonies$branches();
            if (off == null) {
                branches = null;
                land = node.antcolonies$land();
            } else {
                land = null;
                branches = new Branch[off.length];
                for (int i = 0; i < off.length; i++) {
                    branches[i] = new Branch((Node) off[i]);
                }
            }
        }

        /** How far this climate is from the branch's own; at once {@code tooFar} or more where it is that far. */
        long distance(long[] climate, long tooFar) {
            long[] ranges = this.ranges;
            long sum = 0;
            for (int i = 0; i < NUMBERS; i++) {
                long at = climate[i], over = at - ranges[2 * i + 1], under = ranges[2 * i] - at;
                long off = over > 0 ? over : Math.max(under, 0);
                sum += off * off;
                if (sum >= tooFar) {
                    return sum;
                }
            }
            return sum;
        }

        /** The best leaf off this branch, or {@code best} where none is nearer than it. */
        Branch search(long[] climate, Branch best) {
            if (branches == null) {
                return this;
            }
            long nearest = best == null ? Long.MAX_VALUE : best.distance(climate, Long.MAX_VALUE);
            for (Branch branch : branches) {
                long distance = branch.distance(climate, nearest);
                if (distance < nearest) {
                    if (branch.branches != null) {
                        Branch leaf = branch.search(climate, best);
                        if (leaf == best) {
                            continue;
                        }
                        distance = leaf.distance(climate, nearest);
                        if (distance >= nearest) {
                            continue;
                        }
                        branch = leaf;
                    }
                    nearest = distance;
                    best = branch;
                }
            }
            return best;
        }
    }

    private final Branch root;
    /** The last land found on this thread: where the next search starts, as in Minecraft (most often it is the answer again). */
    private final ThreadLocal<Branch> last = new ThreadLocal<>();

    public LandTree(Node root) {
        this.root = new Branch(root);
    }

    /** The land whose climate is nearest this one. */
    public Object search(long[] climate) {
        Branch before = last.get(), found = root.search(climate, before);
        if (found != before) {
            last.set(found);
        }
        return found.land;
    }
}
