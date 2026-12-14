package com.antcolonies.savanna.block.bush;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One of a grown raisin bush's 17 guards (the plan's step 2), a {@link PlantGuardBlock}: invisible, nothing to bump into,
 * part of the bush (outlined, used and broken as the bush). A wall to Minecraft's route planning, two blocks tall (the
 * spider burrow's lesson: a "blocked" block one tall makes the space over it look like ground), so routes go round the
 * bush and nothing walks into it; walking in it slows as the bush does ({@link RaisinBushBlock#insideGuard}).
 */
public class RaisinBushGuardBlock extends PlantGuardBlock {
    public RaisinBushGuardBlock(Properties properties) {
        super(properties, true);
    }

    /** Its bush's root block. */
    public static BlockPos root(BlockPos pos, BlockState state) {
        return PlantGuardBlock.root(pos, state);
    }
}
