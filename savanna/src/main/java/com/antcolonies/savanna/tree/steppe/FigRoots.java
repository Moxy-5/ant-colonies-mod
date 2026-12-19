package com.antcolonies.savanna.tree.steppe;

import com.antcolonies.savanna.registry.SteppeTreeBlocks;
import com.antcolonies.savanna.tree.TreeShapes;
import com.antcolonies.savanna.tree.cube.RockRoots;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Form;
import com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Tree;

/** A rock fig's roots over its rock ({@link RockRoots}; Neon's card: 3 or 4, an old crown 4 or 5, a little one 1). */
public final class FigRoots {
    public static final RockRoots ROOTS = new RockRoots(() -> SteppeTreeBlocks.ROCK_FIG.limb().get(), 2,
            (seed, age, dice) -> age < SteppeTreeShape.SAPLING_END ? 1 : (SteppeTreeShape.form(Tree.ROCK_FIG, seed) == Form.ANCIENT_FIG ? 4 : 3) + dice.nextInt(2),
            (seed, age) -> SteppeTreeShape.at(Tree.ROCK_FIG, seed, Math.max(age, TreeShapes.GROWN)).wood());

    private FigRoots() {
    }
}
