package com.antcolonies.savanna.tree;

/**
 * The tree shape maker (M7.5 step 2) for the kinds drawn in whole blocks, today only the baobab ({@link BaobabShape}):
 * the blocks of a tree for its kind, seed, age and stage, around its foot at (0, 0, 0). The same seed always gives the
 * same tree, and a tree only adds wood as it grows (real growth, the user's decision). Ages: 0 a seedling, 0.45 the end
 * of the young look, 1 grown, 1.25 ancient. Placing the shape in the world with the kind's blocks is {@code TreePlacer}.
 * <p>
 * The acacias are Neon's (the remake, {@code docs/plans/acacia-remake.md}): their shapes come from {@code tree/acacia}
 * ({@code AcaciaPlacer}), not from here. Today's acacia makers ({@code UmbrellaShape}, {@code AcaciaShape}, their dead
 * wood and the hollows carved in their trunks) were taken out at the remake's step 8 (2026-12-01; new worlds only; kept
 * in git at {@code 78be698c}).
 */
public final class TreeShapes {
    /** The grown tree. */
    public static final double GROWN = 1;
    /** The oldest a tree gets. */
    public static final double ANCIENT = 1.25;

    private TreeShapes() {
    }

    public static TreeVoxels build(TreeKind kind, long seed, double age, TreeStage stage) {
        return build(kind, seed, age, stage, false);
    }

    /** leafless: a baobab in the dry season. */
    public static TreeVoxels build(TreeKind kind, long seed, double age, TreeStage stage, boolean leafless) {
        if (!kind.isBaobab()) {
            throw new IllegalArgumentException("no whole-block shape maker for the tree form " + kind.form() + " (the acacias are tree/acacia's)");
        }
        TreeVoxels v = new BaobabShape(kind, seed).build(age, stage, leafless);
        v.clearLooseFoliage();
        return v;
    }

    /** The stages a kind goes through. */
    public static TreeStage[] stages(TreeKind kind) {
        return kind.isBaobab() ? TreeStage.BAOBAB : TreeStage.ACACIA;
    }
}
