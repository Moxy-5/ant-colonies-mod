package com.antcolonies.savanna.sandbox;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.FoodWays;
import com.antcolonies.colony.ForagingHoles;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.MatabeleEntity;
import com.antcolonies.savanna.entity.MatabeleLoads;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** A prepared, opt-in defensive comparison. No raid order, alerted worker, load, or feeding event is seeded. */
final class TermiteDefenseScene {
    static final int ARM = 8, SURVEY = 11;
    static final long SEED = 42;
    static final long MORNING = 1000, NIGHT = 18000;
    static final String MATABELE_SITE = "at the Phase 7 defense plot";
    static final int INITIAL_WORKERS = 12, INITIAL_MINORS = 3, INITIAL_MAJORS = 1, INITIAL_ANTS = 30;

    private TermiteDefenseScene() {}

    static final int EDGE = 24, NORTH = -17, SOUTH = 43, WALL_HEIGHT = 4;
    static BlockPos min(BlockPos origin) { return origin.offset(-EDGE, -12, NORTH); }
    static BlockPos max(BlockPos origin) { return origin.offset(EDGE, 5, SOUTH); }
    static BlockPos observation(BlockPos origin) { return origin.offset(0, 3, -11); }
    static BlockPos home(BlockPos origin) { return origin.south(27); }
    static BlockPos cover(BlockPos origin, boolean east) { return sheeting(origin, east, 0); }
    static BlockPos hole(BlockPos origin, boolean east) { return origin.offset(east ? ARM : -ARM, -1, 0); }
    static BlockPos patch(BlockPos origin, boolean east, int row) {
        return origin.offset(east ? ARM + 1 : -ARM - 1, 0, row);
    }
    static BlockPos runwayCell(BlockPos origin, boolean east, int row) {
        return origin.offset(east ? ARM : -ARM, 0, row);
    }
    static BlockPos sheeting(BlockPos origin, boolean east, int row) {
        return origin.offset(east ? ARM - 1 : -ARM + 1, 0, row);
    }
    static BlockPos lookout(BlockPos origin, String which) {
        return switch (which) {
            case "east" -> origin.offset(10, 3, -3);
            case "west" -> origin.offset(-10, 3, -3);
            case "home" -> home(origin).offset(0, 3, -5);
            default -> throw new IllegalArgumentException("Unknown defense lookout.");
        };
    }

    static UUID start(ServerLevel level, BlockPos origin, UUID termiteId, UUID matabeleId, Phase7Trial.Layout layout) {
        if (!level.getServer().isSameThread() || !level.isInWorldBounds(min(origin)) || !level.isInWorldBounds(max(origin))
                || !LandReady.box(level, min(origin).getX(), min(origin).getZ(), max(origin).getX(), max(origin).getZ()))
            throw new IllegalStateException("The whole defense plot needs to be loaded and within build height.");
        var manager = ColonyManager.get(level);
        var queen = Objects.requireNonNull(SavannaEntities.TERMITE_QUEEN.get().create(level), "Queen unavailable");
        var king = Objects.requireNonNull(SavannaEntities.TERMITE_KING.get().create(level), "King unavailable");
        var c = manager.createTrial(SavannaSpecies.MACROTERMES, termiteId, queen.getUUID(), origin, SavannaParts.TERMITE_TRIAL);
        c.reseedDice(SEED);
        c.foodMap().enableTrialPlot(SURVEY);
        FoodCycle.enable(c);
        Phase7Trial.enable(c, layout);
        if (Phase7Trial.layout(c) != layout) throw new IllegalStateException("The defense identity was refused.");

        TermiteForkScene.foundation(level, origin);
        for (int z = 13; z <= 34; z++) for (int x = -12; x <= 12; x++) for (int y = -7; y < 0; y++)
            put(level, origin.offset(x, y, z), y == -7 ? Blocks.STONE : Blocks.DIRT);

        surround(level, origin);

        var nest = c.nest();
        BlockPos bottom = nest.getShaftBottom(level);
        var chambers = nest.getPlannedChambers(level);
        var gardens = nest.getGardens(level);
        var arms = nest.getForagingTunnels(level);
        if (!origin.below(3).equals(bottom) || chambers.size() != 1 || gardens.size() < 2 || arms.size() != 2)
            throw new IllegalStateException("The native nest no longer fits the defense plot.");
        for (BlockPos p = origin.below(); p.getY() >= bottom.getY(); p = p.below()) put(level, p, Blocks.AIR);
        put(level, origin, Blocks.CUT_SANDSTONE); // The prepared plot starts with the two native foraging arms, not a third mouth.
        var royal = chambers.getFirst();
        for (NestPlan.Chamber room : List.of(royal, gardens.get(0), gardens.get(1))) {
            for (BlockPos p : room.cells()) {
                if (p.getY() != bottom.getY() || !inside(origin, p)) throw new IllegalStateException("An unowned room cell.");
                put(level, p, Blocks.AIR);
                put(level, p.above(), Blocks.TINTED_GLASS);
                put(level, p.above(2), Blocks.TINTED_GLASS);
            }
        }
        for (var arm : arms) {
            boolean east = arm.hole().getX() > origin.getX();
            boolean open = layout == Phase7Trial.Layout.TWO_ROUTE || layout == Phase7Trial.Layout.SINGLE_ROUTE && east;
            prepareArm(level, c, origin, arm, east, open);
        }

        put(level, observation(origin).below(), Blocks.SMOOTH_SANDSTONE);
        put(level, lookout(origin, "east").below(), Blocks.CYAN_CONCRETE);
        put(level, lookout(origin, "west").below(), Blocks.ORANGE_CONCRETE);
        put(level, lookout(origin, "home").below(), Blocks.SMOOTH_SANDSTONE);
        queen.becomeQueenOf(c);
        add(level, queen, royal.center());
        king.becomeKingOf(level, c);
        add(level, king, royal.center().east());
        king.setLastFed(level.getGameTime());
        for (var garden : gardens.subList(0, 2)) {
            BlockPos bed = garden.center();
            if (!c.food().depositSeed(level, bed)) throw new IllegalStateException("Could not stock the prepared garden.");
            put(level, bed, level.getBlockState(bed).setValue(FungusCombBlock.NODULES, 3));
        }
        for (int i = 0; i < INITIAL_WORKERS; i++) {
            var worker = Objects.requireNonNull(SavannaEntities.TERMITE_WORKER.get().create(level), "Worker unavailable");
            worker.restoreWorkerForm(c, (i % 2) != 0);
            worker.joinColony(c);
            worker.setGrownUpAt(level.getGameTime() - (i < 4 ? 1100 + i : i < 8 ? 96000 + i : 210000 + i));
            worker.setLastAte(level.getGameTime());
            // Initial placements only, not role assignments; all adults should choose their own jobs.
            BlockPos at = i < 4 ? royal.center().relative(List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST).get(i))
                    : standForWorker(origin, i);
            add(level, worker, at);
        }
        for (int i = 0; i < INITIAL_MINORS + INITIAL_MAJORS; i++) {
            var guard = Objects.requireNonNull((i < INITIAL_MINORS ? SavannaEntities.TERMITE_MINOR_SOLDIER.get()
                    : SavannaEntities.TERMITE_MAJOR_SOLDIER.get()).create(level), "Soldier unavailable");
            guard.joinColony(c);
            guard.setGrownUpAt(level.getGameTime() - 50000 - i);
            guard.setLastFed(level.getGameTime());
            add(level, guard, origin.offset(i < 2 ? 2 + i : 1 - i, -2, 0));
        }
        c.food().rescanPlantsSoon();
        prepareMatabele(level, manager, home(origin), matabeleId);
        manager.markChanged();
        return termiteId;
    }

    // Panes collide, but unlike full glass blocks their sides offer no climbing foothold.
    // Set connections explicitly so corner collision is complete even before neighbor updates.
    private static void surround(ServerLevel level, BlockPos origin) {
        for (int z = NORTH; z <= SOUTH; z++) for (int x = -EDGE; x <= EDGE; x++) {
            if (Math.abs(x) <= 12 && z >= -12 && z <= 34) continue;
            BlockPos p = origin.offset(x, 0, z);
            put(level, p.below(2), Blocks.STONE);
            put(level, p.below(), Blocks.DIRT);
            boolean side = Math.abs(x) == EDGE;
            boolean end = z == NORTH || z == SOUTH;
            if (!side && !end) continue;
            var pane = Blocks.LIGHT_BLUE_STAINED_GLASS_PANE.defaultBlockState()
                    .setValue(IronBarsBlock.NORTH, side && z > NORTH)
                    .setValue(IronBarsBlock.SOUTH, side && z < SOUTH)
                    .setValue(IronBarsBlock.WEST, end && x > -EDGE)
                    .setValue(IronBarsBlock.EAST, end && x < EDGE);
            for (int y = 0; y < WALL_HEIGHT; y++) put(level, p.above(y), pane);
        }
    }

    private static BlockPos standForWorker(BlockPos origin, int i) {
        return switch (i) {
            case 4, 5, 6, 7 -> origin.offset(i - 3, -2, 0);
            case 8, 9, 10, 11 -> origin.offset(7 - i, -2, 0);
            default -> throw new IllegalArgumentException("Unexpected prepared worker");
        };
    }

    private static void prepareArm(ServerLevel level, Colony c, BlockPos origin, NestPlan.ForagingTunnel arm,
            boolean east, boolean open) {
        if (!arm.hole().equals(hole(origin, east)) || !arm.tunnel().contains(cover(origin, east).below(2)))
            throw new IllegalStateException("The native arm no longer lines up with the feeding view.");
        for (BlockPos p : arm.tunnel()) {
            if (!inside(origin, p)) throw new IllegalStateException("A defense arm leaves the plot.");
            put(level, p, Blocks.AIR);
            put(level, p.above(), Blocks.CUT_SANDSTONE);
        }
        put(level, arm.hole(), open ? Blocks.AIR : Blocks.STONE);
        var crust = SavannaBlocks.MUD_CRUST.get();
        List<BlockPos> lane = new ArrayList<>();
        for (int z = 0; z < 3; z++) {
            BlockPos cell = runwayCell(origin, east, z);
            lane.add(cell);
            put(level, cell, Blocks.AIR);
            put(level, cell.above(), Blocks.PACKED_MUD);
            // The first two biteable side plates stand directly above or adjacent to the native arm.
            // A clay/glass observation roof does not substitute for real Matabele access.
            put(level, sheeting(origin, east, z), open && z < 2
                    ? crust.withFace(crust.defaultBlockState(), east ? Direction.EAST : Direction.WEST)
                    : Blocks.GLASS.defaultBlockState());
            put(level, patch(origin, east, z), Blocks.HAY_BLOCK);
        }
        put(level, runwayCell(origin, east, -1), Blocks.GLASS);
        put(level, runwayCell(origin, east, 3), Blocks.GLASS);
        if (open) {
            c.nest().foodWays().prepareObservationRunway(level,
                    new FoodWays.Runway(arm.hole(), patch(origin, east, 2), lane));
            if (!ForagingHoles.isOpen(level, arm.hole()))
                throw new IllegalStateException("The prepared gallery does not open.");
        } else {
            // Keep the same crops, floors and chamber sizes, with no worker access to this control arm.
            // Backstop the mouth beyond the shelter boundary; this is construction, not a raid seal.
            put(level, origin.offset(east ? 6 : -6, -2, 0), Blocks.STONE);
        }
    }

    private static void prepareMatabele(ServerLevel level, ColonyManager manager, BlockPos entry, UUID id) {
        var queen = Objects.requireNonNull(SavannaEntities.MATABELE_QUEEN.get().create(level), "Matabele queen unavailable");
        if (manager.getColony(id) != null || manager.inactiveVersion(id) || manager.endedAway(id))
            throw new IllegalStateException("An owned Matabele colony ID is already registered.");
        var c = manager.createColony(MatabeleEntity.SPECIES, id, queen.getUUID(), entry);
        c.reseedDice(SEED);
        var shaft = List.of(entry.below(), entry.below(2), entry.below(2).south());
        var room = new ArrayList<BlockPos>();
        var center = entry.offset(0, -2, 3);
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-2, 0, -1), center.offset(2, 0, 1))) room.add(p.immutable());
        var path = new ArrayList<>(shaft);
        path.add(center.north());
        var cells = new ArrayList<>(shaft);
        cells.addAll(room);
        for (BlockPos cell : cells) put(level, cell, Blocks.AIR);
        // A transparent full roof is not a way into the Matabele nest.
        for (BlockPos cell : room) put(level, cell.above(), Blocks.TINTED_GLASS);
        c.nest().settle(MATABELE_SITE, List.of(new NestPlan.Chamber(NestPlan.Kind.QUEEN, List.copyOf(cells),
                center, List.copyOf(path), List.copyOf(room))));
        queen.becomeQueenOf(c);
        add(level, queen, center);
        long now = level.getGameTime();
        for (int i = 0; i < INITIAL_ANTS; i++) {
            var ant = Objects.requireNonNull(MatabeleEntity.pickBody(c.random()).create(level), "Matabele worker unavailable");
            ant.joinColony(c);
            ant.setGrownUpAt(now - 1000 - i * 2000);
            ant.setLastMeal(now);
            add(level, ant, entry.offset(i % 7 - 3, 0, -1 - i / 7));
        }
        // Leave the ordinary hunger and scout rules in charge. No initial kill or prey is granted.
    }

    /** The inner defense plug, the outer entrance and the food veto have different clocks. */
    private static String routeStatus(ServerLevel level, Colony colony, BlockPos origin, boolean east) {
        String label = east ? "East" : "West";
        BlockPos mouth = hole(origin, east);
        var ways = colony.nest().foodWays();
        var lane = ways.runwayAt(mouth);
        if (lane == null) return label + " has no runway";
        var reasons = new java.util.ArrayList<String>();
        if (colony.part(SavannaParts.RAID_DEFENCE).orElseThrow().seals().stream()
                .anyMatch(p -> (p.getX() > origin.getX()) == east)) reasons.add("inner seal");
        if (colony.isHoleKeptShut(level, mouth) || colony.keepsOff(level, lane.food()))
            reasons.add("avoiding remembered danger");
        if (colony.isAlarmed(level, lane.food())) reasons.add("active alarm");
        if (!ForagingHoles.isOpen(level, mouth)) reasons.add("outer entrance closed");
        if (!ways.isRunwayClosed(level, lane)) reasons.add("cover incomplete");
        if (!colony.food().isFoodPlant(level.getBlockState(lane.food()))) reasons.add("target depleted");
        return label + (reasons.isEmpty() ? " has no observed closure" : " — " + String.join(", ", reasons));
    }

    static String observe(ServerLevel level, TermiteSandboxSession.Scene scene, Colony termites, Colony ants, String view) {
        var origin = scene.origin();
        var defence = termites.part(SavannaParts.RAID_DEFENCE).orElseThrow();
        return switch (view) {
            case "defense" -> "Tick " + level.getGameTime() + defence.describe(level)
                    + "\n" + routeStatus(level, termites, origin, true)
                    + "\n" + routeStatus(level, termites, origin, false)
                    + "; east cover " + sample(level, cover(origin, true)) + ", west cover " + sample(level, cover(origin, false))
                    + "; east second plate " + sample(level, sheeting(origin, true, 1))
                    + ", west second plate " + sample(level, sheeting(origin, false, 1))
                    + "; committed seals " + defence.seals().stream().map(p -> p.subtract(origin).toShortString()).toList()
                    + " (relative to termite entrance; a block state alone does not identify a worker)."
                    + defence.incidents().stream().limit(4).map(i -> "\n" + i.state() + " incident "
                            + i.incident().subtract(origin).toShortString() + " due " + i.due()
                            + ": breach " + i.breach().subtract(origin).toShortString()
                            + ", next stand " + i.stand().subtract(origin).toShortString()
                            + ", assigned helper " + (i.helper() == null ? "none" : i.helper())
                            + ", workers " + i.workers().size() + ", soldiers outside " + i.soldiersOutside().size())
                            .collect(Collectors.joining());
            case "carriers" -> {
                var carriers = level.getEntitiesOfClass(TermiteWorkerEntity.class, scene.bounds(),
                        w -> w.isAlive() && termites.getId().equals(w.getColonyId()) && w.isCarryingSeed());
                carriers.sort(Comparator.comparing(AbstractAntEntity::getUUID));
                yield "Tick " + level.getGameTime() + "; visible loaded carriers only: " + (carriers.isEmpty() ? "none"
                        : carriers.stream().limit(4).map(w -> w.getUUID() + " @ " + w.blockPosition().subtract(origin).toShortString()
                            + " ×" + w.getCarriedSeed().getCount() + " " + w.getCarriedSeed().getHoverName().getString()
                            + (w.isSheltered() ? " sheltered" : " exposed")).collect(Collectors.joining("; ")));
            }
            case "raid" -> {
                var raid = ants.part(SavannaParts.RAIDS).orElseThrow().column();
                var pile = ants.part(SavannaParts.PREY_PILE).orElseThrow();
                var session = TermiteSandboxSession.get(level);
                var receipt = session.preyReceipt();
                var capture = session.preyCapture();
                var laden = level.getEntitiesOfClass(MatabeleEntity.class, scene.bounds(), ant -> ant.isAlive()
                        && ants.getId().equals(ant.getColonyId()) && MatabeleLoads.termitesHeldBy(ant) > 0);
                laden.sort(Comparator.comparing(AbstractAntEntity::getUUID));
                yield "Tick " + level.getGameTime() + "; ant home " + ants.getId()
                        + (raid == null ? "; no active column" : "; column " + raid.stage() + " led by " + raid.leader())
                        + "; loaded raiders with prey " + laden.size()
                        + (laden.isEmpty() ? "" : ": " + laden.stream().limit(3).map(a -> a.getUUID() + " @ "
                            + a.blockPosition().subtract(origin).toShortString() + " ×" + MatabeleLoads.termitesHeldBy(a))
                                .collect(Collectors.joining("; ")))
                        + "; loose prey " + pile.looseTermites() + "; prey credited since load " + pile.broughtIn()
                        + " (count includes existing virtual receipts, not evidence of physical handoff)."
                        + (receipt == null ? (capture == null ? "\nNo matched real handoff has been witnessed."
                                : "\nFollowing prey " + capture.prey() + " picked up at tick " + capture.tick()
                                    + "; no matched physical receipt yet.")
                            : "\nWitnessed prey " + receipt.capture().prey() + " picked up at tick " + receipt.capture().tick()
                                + " by " + receipt.capture().ant() + "; physically delivered to "
                                + receipt.pile().subtract(origin).toShortString() + " at tick " + receipt.tick() + ".");
            }
            default -> throw new IllegalArgumentException("Unknown defense view.");
        };
    }

    static String counts(Colony c) {
        return "; minor soldiers " + c.getCount(TermiteSoldierEntity.Rank.MINOR.caste())
                + "; major soldiers " + c.getCount(TermiteSoldierEntity.Rank.MAJOR.caste());
    }

    private static String sample(ServerLevel level, BlockPos p) {
        return LandReady.at(level, p) ? level.getBlockState(p).getBlock().getName().getString() : "unloaded";
    }

    private static boolean inside(BlockPos origin, BlockPos p) {
        return AABB.encapsulatingFullBlocks(min(origin), max(origin)).contains(p.getCenter());
    }

    private static void add(ServerLevel level, AbstractAntEntity mob, BlockPos p) {
        mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
        if (!level.addFreshEntity(mob)) throw new IllegalStateException("Could not add a prepared member at " + p.toShortString());
    }

    private static void put(ServerLevel level, BlockPos p, Block block) { put(level, p, block.defaultBlockState()); }

    private static void put(ServerLevel level, BlockPos p, BlockState state) {
        if (!level.getBlockState(p).equals(state) && !level.setBlock(p, state, Block.UPDATE_CLIENTS))
            throw new IllegalStateException("Could not prepare the defense plot at " + p.toShortString());
    }
}
