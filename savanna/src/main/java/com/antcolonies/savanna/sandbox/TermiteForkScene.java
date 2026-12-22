package com.antcolonies.savanna.sandbox;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.colony.ForagingHoles;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;

/**
 * A raised, glazed observation nest. The entrance is the origin. Looking south from the
 * observation step, the left arm is east. The session owns the volume and cleanup.
 * This is construction only: no worker orders, staged discoveries or scheduled trips.
 */
public final class TermiteForkScene {
    private TermiteForkScene() {}

    static final int ARM = 8;
    private static final int CROSS = 5;

    public static BlockPos min(BlockPos origin) { return origin.offset(-12, -12, -12); }
    public static BlockPos max(BlockPos origin) { return origin.offset(12, 4, 12); }
    public static BlockPos observation(BlockPos origin) { return origin.offset(0, 3, -11); }
    public static BlockPos route(BlockPos origin, boolean left) { return origin.offset(left ? ARM : -ARM, 0, 2); }
    public static BlockPos patch(BlockPos origin, boolean left) { return origin.offset(left ? 7 : -7, 0, 7); }

    // The foe's 16-block radius just reaches the chosen arm, never the opposite arm.
    // Only the alarm's coordinates lie outside the enclosure; no blocks are placed there.
    public static BlockPos alarm(BlockPos origin, boolean left) { return origin.offset(left ? 17 : -17, 0, 4); }

    public static UUID start(ServerLevel level, BlockPos origin) {
        return start(level, origin, UUID.randomUUID());
    }

    /** Caller reserves a blank enclosure and its id first; construction is synchronous on the level thread. */
    public static UUID start(ServerLevel level, BlockPos origin, UUID id) {
        require(level.getServer().isSameThread(), "Build the fork on the server thread.");
        require(min(origin).getY() >= level.getMinBuildHeight() && max(origin).getY() < level.getMaxBuildHeight()
                && LandReady.round(level, origin, 12), "The whole enclosure needs to be loaded and within build height.");
        var manager = ColonyManager.get(level);
        var queen = Objects.requireNonNull(SavannaEntities.TERMITE_QUEEN.get().create(level), "Queen unavailable");
        Colony colony = manager.createTrial(SavannaSpecies.MACROTERMES, id, queen.getUUID(), origin.immutable(),
                SavannaParts.TERMITE_TRIAL);
        colony.foodMap().enableTrialPlot(ARM);
        require(colony.version() == SavannaParts.TERMITE_TRIAL && colony.foodMap().investigationsEnabled()
                && colony.foodMap().findsByLooking(), "Trial investigation is unavailable.");

        foundation(level, origin);
        BlockPos royal = excavate(level, colony);
        enclosure(level, origin);
        queen.becomeQueenOf(colony);
        add(level, queen, royal);
        require(colony.getQueen(level) == queen, "The trial queen did not register.");
        var king = Objects.requireNonNull(SavannaEntities.TERMITE_KING.get().create(level), "King unavailable");
        king.becomeKingOf(level, colony);
        add(level, king, royal.east());

        var garden = colony.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        BlockPos bed = colony.food().pickFoodSpot(level, level.getRandom());
        require(bed != null && colony.nest().getGardenCells(level).contains(bed)
                && colony.food().depositSeed(level, bed), "No receiving garden.");
        level.setBlock(bed, level.getBlockState(bed).setValue(FungusCombBlock.NODULES, 3), Block.UPDATE_ALL);
        require(garden.countCombLayers(level) == 1 && colony.food().wantsSeeds(level),
                "Could not establish the one-layer garden baseline.");

        colony.food().rescanPlantsSoon();
        var plants = colony.food().plants(level);
        for (boolean left : new boolean[]{true, false}) {
            BlockPos plant = patch(origin, left);
            require(plants.contains(plant) && !colony.foodMap().isKnown(plant), "The trial patch is not discoverable.");
        }
        workers(level, colony, royal);
        manager.markChanged();
        return id;
    }

    static void foundation(ServerLevel level, BlockPos origin) {
        // Soil all the way down, even in a world whose ordinary terrain is only three blocks deep.
        for (BlockPos cell : BlockPos.betweenClosed(min(origin), origin.offset(12, -1, 12))) {
            Block material = cell.getY() == origin.getY() - 12 ? Blocks.STONE : Blocks.DIRT;
            put(level, cell, material);
        }
        // Three foundation ribs make north the only suitable room direction, independent of
        // the colony id. Fit the *actual* nest to flat soil before adding the observation deck.
        BlockPos hub = origin.below(3);
        for (var p : List.of(hub.south(), hub.east(), hub.west())) put(level, p, Blocks.STONE);
    }

    private static BlockPos excavate(ServerLevel level, Colony colony) {
        var nest = colony.nest();
        BlockPos origin = colony.getCenter();
        BlockPos bottom = nest.getShaftBottom(level);
        var rooms = nest.getPlannedChambers(level);
        var gardens = nest.getGardens(level);
        var arms = nest.getForagingTunnels(level);
        require(origin.below(3).equals(bottom) && rooms.size() == 1 && rooms.getFirst().kind() == NestPlan.Kind.QUEEN
                && rooms.getFirst().center().getZ() < origin.getZ() && gardens.size() >= 2 && arms.size() == 2,
                "The current nest plan does not fit this observation enclosure.");

        for (BlockPos cell = origin.below(); cell.getY() >= bottom.getY(); cell = cell.below()) {
            put(level, cell, Blocks.AIR);
        }
        // Six workers support two gardens. Glaze only above the planned cells, leaving
        // solid adjoining walls, a full-height roof and the original walkable floors.
        for (var room : List.of(rooms.getFirst(), gardens.get(0), gardens.get(1))) {
            for (BlockPos p : room.cells()) {
                require(Math.abs(p.getX() - origin.getX()) <= 11 && Math.abs(p.getZ() - origin.getZ()) <= 11
                        && p.getY() == bottom.getY(), "A chamber extends beyond the observation enclosure.");
                put(level, p, Blocks.AIR);
                for (int y = 1; y <= 3; y++) put(level, p.above(y), Blocks.GLASS);
            }
            put(level, room.center().below(), Blocks.SEA_LANTERN);
        }
        for (var arm : arms) {
            require(arm.hole().equals(origin.east(ARM).below()) || arm.hole().equals(origin.west(ARM).below()),
                    "The foraging exit does not meet its observation lane.");
            for (BlockPos p : arm.tunnel()) {
                put(level, p, Blocks.AIR);
                put(level, p.above(), Blocks.GLASS);
                put(level, p.above(2), Blocks.GLASS);
            }
            put(level, arm.hole(), Blocks.AIR);
            require(ForagingHoles.isDug(level, arm) && ForagingHoles.isOpen(level, arm.hole()),
                    "One of the foraging tunnels is blocked.");
        }
        return rooms.getFirst().center();
    }

    private static void enclosure(ServerLevel level, BlockPos origin) {
        // The glazed surface seals the centre. The only ordinary exits lead up through the
        // colony's own two foraging holes to the covered lanes. A solid cover over a hay
        // block would hide it from FoodStore: use the same persistent crown as the fork tests.
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
            BlockPos p = origin.offset(x, 0, z);
            int ax = Math.abs(x);
            boolean lane = ax == ARM && z >= 0 && z <= 7 || z == CROSS && ax < ARM;
            boolean food = ax == 7 && z == 7;
            if (food) {
                put(level, p, Blocks.HAY_BLOCK);
                level.setBlock(p.above(), Blocks.OAK_LEAVES.defaultBlockState()
                        .setValue(LeavesBlock.PERSISTENT, true), Block.UPDATE_ALL);
            } else if (lane) {
                put(level, p, Blocks.AIR);
                put(level, p.above(), Blocks.GLASS);
                if (z != 0) put(level, p.below(), z == CROSS && ax % 4 == 0 || z == 2 || z == 7
                        ? Blocks.SEA_LANTERN : Blocks.SMOOTH_SANDSTONE);
            } else if (!level.getBlockState(p).is(Blocks.GLASS)) {
                boolean edge = ax == 12 || Math.abs(z) == 12;
                put(level, p, p.equals(origin) ? Blocks.GLASS : edge ? Blocks.POLISHED_ANDESITE : Blocks.TERRACOTTA);
            }
        }
        // Step and distinct arm markers are outside the walkable volume. Do not cap a patch.
        for (int x = -3; x <= 3; x++) for (int z = -12; z <= -11; z++) {
            put(level, origin.offset(x, 1, z), Blocks.SMOOTH_SANDSTONE);
            put(level, origin.offset(x, 2, z), x == 0 ? Blocks.SEA_LANTERN : Blocks.CUT_SANDSTONE);
        }
        for (boolean left : new boolean[]{true, false}) {
            for (int z : new int[]{2, 7}) {
                put(level, origin.offset(left ? 9 : -9, 0, z), left ? Blocks.CYAN_CONCRETE : Blocks.ORANGE_CONCRETE);
            }
        }
    }

    private static void workers(ServerLevel level, Colony colony, BlockPos royal) {
        BlockPos hub = colony.getCenter().below(2);
        // These are starting ages and positions in the nest, not assignments. The colony
        // balances jobs itself. Both forms have an older worker eligible to go outside.
        var positions = List.of(royal.west(), royal.north(), royal.south(), hub.west(2), hub.west(4), hub.east(3));
        var workers = new ArrayList<TermiteWorkerEntity>();
        for (int i = 0; i < positions.size(); i++) {
            var worker = Objects.requireNonNull(SavannaEntities.TERMITE_WORKER.get().create(level), "Worker unavailable");
            worker.restoreWorkerForm(colony, i != 0 && i != 5);
            worker.joinColony(colony);
            worker.setGrownUpAt(level.getGameTime() - (i == 0 ? 1_000 : 210_000 + i));
            worker.setLastAte(level.getGameTime());
            add(level, worker, positions.get(i));
            workers.add(worker);
        }
        workers.forEach(w -> colony.roleOf(level, w));
        var foragers = workers.stream().filter(w -> w.hasRole(ColonyRole.FORAGER)).toList();
        require(foragers.stream().anyMatch(w -> !w.secondWorkerForm())
                && foragers.stream().anyMatch(TermiteWorkerEntity::secondWorkerForm),
                "The colony could not assign both minor and major foragers.");
    }

    private static void add(ServerLevel level, AbstractAntEntity ant, BlockPos pos) {
        ant.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        require(level.addFreshEntity(ant), "Could not add a member of the trial colony.");
    }

    private static void put(ServerLevel level, BlockPos pos, Block block) {
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }
}
