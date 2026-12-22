package com.antcolonies.savanna.sandbox;

import java.util.UUID;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Same raised volume and north lookout as the fork, but the founders must dig every cell. */
public final class TermiteFoundingScene {
    static final int SURVEY = 9;
    // Keep a distinct saved radius so a stale scene kind cannot authorize a reset.
    static final int SHORT_SURVEY = 10;

    private TermiteFoundingScene() {}

    /** The caller reserves the empty plot and UUID. No later construction callbacks. */
    public static UUID start(ServerLevel level, BlockPos origin, UUID id) {
        return build(level, origin, id, false, false);
    }

    /** Newly created Phase 5 trials only. Never called to visit a scene or resume a save. */
    public static UUID startFoodTrial(ServerLevel level, BlockPos origin, UUID id, boolean shortage) {
        return build(level, origin, id, true, shortage);
    }

    private static UUID build(ServerLevel level, BlockPos origin, UUID id, boolean foodTrial, boolean shortage) {
        if (!level.getServer().isSameThread() || !LandReady.round(level, origin, 12)
                || !level.isInWorldBounds(TermiteForkScene.min(origin)) || !level.isInWorldBounds(TermiteForkScene.max(origin)))
            throw new IllegalStateException("Founding needs a loaded plot within build height.");
        var queen = SavannaEntities.TERMITE_QUEEN.get().create(level);
        var king = SavannaEntities.TERMITE_KING.get().create(level);
        if (queen == null || king == null) throw new IllegalStateException("Could not create both founders.");
        var manager = ColonyManager.get(level);
        var colony = manager.createTrial(SavannaSpecies.MACROTERMES, id, queen.getUUID(), origin.immutable(),
                SavannaParts.TERMITE_TRIAL);
        colony.foodMap().enableTrialPlot(shortage ? SHORT_SURVEY : SURVEY);
        if (foodTrial) FoodCycle.enable(colony);
        TermiteForkScene.foundation(level, origin);

        var rooms = colony.nest().getPlannedChambers(level);
        if (rooms.size() != 1 || rooms.getFirst().kind() != NestPlan.Kind.QUEEN
                || !rooms.getFirst().center().equals(origin.north(5).below(3)))
            throw new IllegalStateException("The royal chamber no longer fits under the window.");
        // Keep the dig cells intact. Widen the window toward the lookout for oblique views.
        for (var cell : rooms.getFirst().cells()) {
            if (cell.getY() != origin.getY() - 3 || !level.getBlockState(cell).is(Blocks.DIRT))
                throw new IllegalStateException("The chamber must start as solid soil.");
            put(level, cell.above(), Blocks.GLASS);
            put(level, cell.above(2), Blocks.GLASS);
        }
        for (int x = -2; x <= 2; x++) for (int z = -9; z <= -7; z++) {
            for (int y = -2; y <= -1; y++) put(level, origin.offset(x, y, z), Blocks.GLASS);
        }
        put(level, rooms.getFirst().center().below(), Blocks.SEA_LANTERN);
        if (foodTrial) {
            // The first gardens adjoin the queen to the north, west and east. Glaze the
            // ceiling only: workers still have to dig the doors and the beds themselves.
            for (var garden : colony.nest().getGardens(level).stream().limit(3).toList()) {
                for (var p : garden.cells()) {
                    if (p.getY() != origin.getY() - 3 || Math.abs(p.getX() - origin.getX()) > 11
                            || Math.abs(p.getZ() - origin.getZ()) > 11 || !level.getBlockState(p).is(Blocks.DIRT))
                        throw new IllegalStateException("A garden no longer fits under the window.");
                    for (int y = 1; y <= 2; y++) {
                        if (!level.getBlockState(p.above(y)).is(Blocks.GLASS)) put(level, p.above(y), Blocks.GLASS);
                    }
                }
                put(level, garden.center().below(), Blocks.SEA_LANTERN);
            }
        }
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
            var cell = origin.offset(x, 0, z);
            if (Math.abs(x) == 12 || Math.abs(z) == 12) {
                put(level, cell, Blocks.CUT_SANDSTONE);
                put(level, cell.above(), Blocks.GLASS);
            }
        }
        for (int x = -2; x <= 2; x++) {
            put(level, origin.offset(x, 0, -11), Blocks.CUT_SANDSTONE);
            put(level, origin.offset(x, 1, -11), Blocks.CUT_SANDSTONE);
            put(level, origin.offset(x, 2, -11), x == 0 ? Blocks.SEA_LANTERN : Blocks.SMOOTH_SANDSTONE);
        }
        for (int x : new int[]{-3, 3}) put(level, origin.offset(x, -1, 1), Blocks.SEA_LANTERN);
        // Four raw pieces per tuft. The queen, nurses and competing young can consume
        // much more than one worker's nominal budget before the first adult emerges.
        int width = shortage ? 0 : foodTrial ? 6 : 2;
        int depth = foodTrial && !shortage ? 2 : 0;
        for (int x = -width; x <= width; x += 2) {
            for (int z = 6 - depth; z <= 6 + depth; z += 2) {
                var plant = origin.offset(x, 0, z);
                put(level, plant.below(), Blocks.GRASS_BLOCK);
                put(level, plant, SavannaBlocks.DRY_GRASS.get());
            }
        }
        colony.food().rescanPlantsSoon();
        queen.becomeQueenOf(colony);
        add(level, queen, origin);
        king.becomeKingOf(level, colony);
        add(level, king, origin.east(2).south());
        manager.markChanged();
        return id;
    }

    private static void add(ServerLevel level, AbstractAntEntity founder, BlockPos cell) {
        founder.moveTo(cell.getX() + 0.5, cell.getY(), cell.getZ() + 0.5, 0, 0);
        if (!level.addFreshEntity(founder)) throw new IllegalStateException("Could not place a founder.");
    }

    private static void put(ServerLevel level, BlockPos pos, Block block) {
        if (!level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS))
            throw new IllegalStateException("Could not place the plot block at " + pos.toShortString());
    }
}
