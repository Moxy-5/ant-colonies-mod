package com.antcolonies.savanna.sandbox;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.block.TermiteMoundBlock;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** A matched, prepared comparison. No soil is granted, no builder ordered, and no mound block placed. */
public final class TermiteGrowthScene {
    static final long SEED = 42L;
    static final int SURVEY = 11;
    private static final int RADIUS = 16;

    private TermiteGrowthScene() {}

    static BlockPos min(BlockPos origin) { return origin.offset(-RADIUS, -12, -RADIUS); }
    static BlockPos max(BlockPos origin) { return origin.offset(RADIUS, 32, RADIUS); }
    static BlockPos observation(BlockPos origin) { return origin.offset(0, 3, -8); }
    static BlockPos ringView(BlockPos origin) { return origin.offset(0, 3, 8); }

    /** The scene session reserves a blank footprint and its own ID before calling this. */
    public static UUID start(ServerLevel level, BlockPos origin, UUID id, boolean cathedral, long seed) {
        if (!level.getServer().isSameThread() || !level.isInWorldBounds(min(origin)) || !level.isInWorldBounds(max(origin))
                || !LandReady.box(level, min(origin).getX(), min(origin).getZ(), max(origin).getX(), max(origin).getZ()))
            throw new IllegalStateException("The whole growth plot needs to be loaded and within build height.");

        var manager = ColonyManager.get(level);
        var queen = Objects.requireNonNull(SavannaEntities.TERMITE_QUEEN.get().create(level), "Queen unavailable");
        var king = Objects.requireNonNull(SavannaEntities.TERMITE_KING.get().create(level), "King unavailable");
        var colony = manager.createTrial(SavannaSpecies.MACROTERMES, id, queen.getUUID(), origin.immutable(),
                SavannaParts.TERMITE_TRIAL);
        colony.reseedDice(seed);
        colony.foodMap().enableTrialPlot(SURVEY);
        FoodCycle.enable(colony);
        colony.nest().configurePhase6Trial(cathedral, seed);
        if (!colony.nest().phase6Active() || colony.nest().phase6Cathedral() != cathedral
                || colony.nest().phase6Seed() != seed)
            throw new IllegalStateException("The growth comparison could not set its trial identity.");

        TermiteForkScene.foundation(level, origin);
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                if (Math.abs(x) <= 12 && Math.abs(z) <= 12) continue;
                for (int y = -12; y < 0; y++) put(level, origin.offset(x, y, z), y == -12 ? Blocks.STONE : Blocks.DIRT);
            }
        }
        var nest = colony.nest();
        BlockPos bottom = nest.getShaftBottom(level);
        var rooms = nest.getPlannedChambers(level);
        if (!bottom.equals(origin.below(3)) || rooms.size() != 1 || rooms.getFirst().kind() != NestPlan.Kind.QUEEN)
            throw new IllegalStateException("The royal room no longer fits the prepared growth plot.");
        for (BlockPos at = origin.below(); at.getY() >= bottom.getY(); at = at.below())
            put(level, at, Blocks.AIR);
        var royalRoom = rooms.getFirst();
        // Expose the initial route and royal chamber. Leave all planned gardens and joins
        // but one as diggable soil, including the native underground supply for the first ring.
        reveal(level, origin, royalRoom);
        var gardenRoom = nest.getGardens(level).getFirst();
        reveal(level, origin, gardenRoom);

        for (int x = -2; x <= 2; x++) {
            for (int z : new int[]{-8, 8}) {
                for (int y = 0; y < 3; y++) put(level, origin.offset(x, y, z), y == 2 && x == 0
                        ? Blocks.SEA_LANTERN : Blocks.CUT_SANDSTONE);
            }
        }
        for (int x : new int[]{-8, 8}) {
            for (int z : new int[]{-6, -4, -2, 0, 2, 4, 6}) {
                BlockPos plant = origin.offset(x, 0, z);
                put(level, plant.below(), Blocks.GRASS_BLOCK);
                put(level, plant, SavannaBlocks.DRY_GRASS.get());
            }
        }
        colony.food().rescanPlantsSoon();

        BlockPos royal = royalRoom.center();
        queen.becomeQueenOf(colony);
        add(level, queen, royal);
        king.becomeKingOf(level, colony);
        add(level, king, royal.east());
        king.setLastFed(level.getGameTime());

        // Pair both plots with two receiving beds, one layer and three starter tips each.
        // These are unmarked prepared food, not evidence of grass-to-fungus or feeding.
        List<BlockPos> beds = List.of(gardenRoom.center(), gardenRoom.center().east());
        for (var bed : beds) {
            if (!gardenRoom.cells().contains(bed) || !colony.food().depositSeed(level, bed))
                throw new IllegalStateException("Could not prepare the two matched comb beds.");
            level.setBlock(bed, level.getBlockState(bed).setValue(FungusCombBlock.NODULES, 3), Block.UPDATE_ALL);
        }

        for (int i = 0; i < 12; i++) {
            var worker = Objects.requireNonNull(SavannaEntities.TERMITE_WORKER.get().create(level), "Worker unavailable");
            worker.restoreWorkerForm(colony, i % 2 != 0);
            worker.joinColony(colony);
            // Mixed ages; the existing worker scheduler chooses roles and actual tasks.
            worker.setGrownUpAt(level.getGameTime() - (i < 4 ? 1_000 + i : i < 8 ? 90_000 + i : 210_000 + i));
            worker.setLastAte(level.getGameTime());
            var at = i < 6 ? royal.offset((i % 3) - 1, 0, i / 3) : bottom;
            add(level, worker, at);
        }
        manager.markChanged();
        return id;
    }

    private static void reveal(ServerLevel level, BlockPos origin, NestPlan.Chamber room) {
        for (BlockPos cell : room.cells()) {
            if (cell.getY() != origin.getY() - 3 || Math.abs(cell.getX() - origin.getX()) > 11
                    || Math.abs(cell.getZ() - origin.getZ()) > 11)
                throw new IllegalStateException("A chamber extends outside the observation plot.");
            put(level, cell, Blocks.AIR);
            put(level, cell.above(), Blocks.GLASS);
            put(level, cell.above(2), Blocks.GLASS);
        }
        put(level, room.center().below(), Blocks.SEA_LANTERN);
    }

    /** Counts only the visible first-ring cells. Does not read planning code or tick any subsystem. */
    static String ringStatus(ServerLevel level, BlockPos origin) {
        if (!LandReady.box(level, origin.getX() - 1, origin.getZ() - 1, origin.getX() + 1, origin.getZ() + 1))
            return "ring area is not loaded";
        int soilCells = 0, layers = 0;
        for (var cell : BlockPos.betweenClosed(origin.offset(-1, 0, -1), origin.offset(1, 0, 1))) {
            if (!origin.equals(cell)) {
                var state = level.getBlockState(cell);
                if (state.is(SavannaBlocks.TERMITE_MOUND.get())) {
                    soilCells++;
                    layers += state.getValue(TermiteMoundBlock.LAYERS);
                }
            }
        }
        return "ring soil cells " + soilCells + "/8, visible soil layers " + layers + "/40; center "
                + (level.isEmptyBlock(origin) ? "open" : "occupied");
    }

    /** Raw block states and an already committed press; never asks the planner or assigns a task. */
    static String observe(ServerLevel level, BlockPos origin, Colony colony, String checkpoint) {
        return switch (checkpoint) {
            case "press" -> {
                var press = colony.part(SavannaParts.MOUND).orElseThrow().lastPhase6Press();
                if (press == null) yield "No experimental press observed in this process. " + ringStatus(level, origin);
                yield "Last experimental press at tick " + press.tick() + ": worker " + press.worker()
                        + " stood at " + press.from().subtract(origin).toShortString()
                        + ", placed at " + press.at().subtract(origin).toShortString()
                        + " (relative to entrance); " + press.before() + " -> " + press.after()
                        + "; current cell: " + state(level, press.at()) + " (transient record).";
            }
            case "link" -> "Design samples (not a measured path): west entrance " + sample(level, origin, origin.west().north(2).below(3))
                    + "; east entrance " + sample(level, origin, origin.east().north(2).below(3))
                    + "; west turn " + sample(level, origin, origin.west(4).north(3).below(3))
                    + "; east turn " + sample(level, origin, origin.east(4).north(3).below(3))
                    + "; west rear " + sample(level, origin, origin.west(2).north(9).below(3))
                    + "; east rear " + sample(level, origin, origin.east(2).north(9).below(3));
            case "return" -> "Shaft samples (not a measured route): "
                    + java.util.Arrays.stream(new int[]{-3, -2, -1, 0, 7, 8, 11})
                            .mapToObj(y -> sample(level, origin, origin.offset(0, y, 0)))
                            .collect(java.util.stream.Collectors.joining("; "));
            case "tip" -> "Seed-42 compact tip checkpoint: " + sample(level, origin, origin.above(12))
                    + "; underneath " + sample(level, origin, origin.above(11))
                    + "; above " + sample(level, origin, origin.above(13));
            default -> throw new IllegalArgumentException("Unknown growth checkpoint.");
        };
    }

    private static String sample(ServerLevel level, BlockPos origin, BlockPos cell) {
        return cell.subtract(origin).toShortString() + " = " + state(level, cell);
    }

    private static String state(ServerLevel level, BlockPos cell) {
        return LandReady.at(level, cell) ? level.getBlockState(cell).toString() : "unloaded";
    }

    private static void add(ServerLevel level, AbstractAntEntity member, BlockPos at) {
        member.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        if (!level.addFreshEntity(member)) throw new IllegalStateException("Could not add a growth-trial member.");
    }

    private static void put(ServerLevel level, BlockPos pos, Block block) {
        var state = block.defaultBlockState();
        if (!level.getBlockState(pos).equals(state) && !level.setBlock(pos, state, Block.UPDATE_CLIENTS))
            throw new IllegalStateException("Could not place the plot block at " + pos.toShortString());
    }
}
