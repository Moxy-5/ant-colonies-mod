package com.antcolonies.savanna.sandbox;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase8Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Explicitly prepared 8A households. Native care is on; no flight, replacement or care outcome is prepared. */
final class Phase8Household {
    static final int FORMAT = 7;
    static final int SURVEY = 10;
    static final long SEED = 42;
    private static final int MAX_CELLS = 256;
    private enum Fixture { WINDOW, LIGHT, GRASS, BED, RIB }

    private final Map<BlockPos, Fixture> cells = new LinkedHashMap<>();
    final Phase8Masonry masonry = new Phase8Masonry();
    // R4 households have no layout field and keep their exact cells, including a doorway bed.
    // Only new trials place all three starter beds inside the room searched by the nurses.
    private static final int ROOM_LAYOUT = 2;
    private boolean roomLayout = true;
    boolean roomLayout() { return roomLayout; }
    private boolean preparedRetained;
    // Only for unwinding the one synchronous setup operation. Not authority on reload.
    private final LinkedHashMap<BlockPos, BlockState> original = new LinkedHashMap<>();
    private final ArrayList<AbstractAntEntity> setupMembers = new ArrayList<>();
    private final Map<BlockPos, BlockState> setupWrites = new LinkedHashMap<>();

    void prepare(ServerLevel level, UUID id, BlockPos center) {
        var queen = Objects.requireNonNull(SavannaEntities.TERMITE_QUEEN.get().create(level), "Queen unavailable");
        var king = Objects.requireNonNull(SavannaEntities.TERMITE_KING.get().create(level), "King unavailable");
        var colony = ColonyManager.get(level).createTrial(SavannaSpecies.MACROTERMES, id, queen.getUUID(), center,
                SavannaParts.TERMITE_TRIAL);
        colony.foodMap().enableTrialPlot(SURVEY);
        colony.reseedDice(SEED);
        colony.nest().configurePhase6Trial(true, SEED);
        FoodCycle.enable(colony);
        // Living parents only: vanilla grass spreads three blocks down into lit rooms, and dies
        // under a growing mound. Use diggable, non-spreading soil here, never in daughter plots.
        int radius = Phase8Masonry.RADIUS;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-radius, -1, -radius), center.offset(radius, -1, radius))) {
            if (p.equals(center.below())) continue;
            if (level.getBlockState(p) != Blocks.GRASS_BLOCK.defaultBlockState())
                throw new IllegalStateException("Parent surface changed during preparation.");
            put(level, p, Blocks.COARSE_DIRT, null, center);
        }
        masonry.prepareSurface(center);
        colony.part(SavannaParts.MOUND).orElseThrow().masonry().prepareSurface(center);
        // The inert arena's cyan surface marker is not in the diggable tag and would make
        // the native planner reject every possible shaft. Change only this exact authored cap.
        put(level, center.below(), Blocks.DIRT, null, center);
        // Same three canonical soil-plot ribs as the existing fork. North is the only viable first
        // approach, so both independently minted parents have a reliable glass lookout to the north.
        var hub = center.below(3);
        for (var rib : java.util.List.of(hub.south(), hub.west(), hub.east()))
            put(level, rib, Blocks.STONE, Fixture.RIB, center);
        var rooms = colony.nest().getPlannedChambers(level);
        var bottom = colony.nest().getShaftBottom(level);
        if (rooms.size() != 1 || rooms.getFirst().kind() != NestPlan.Kind.QUEEN
                || !hub.equals(bottom) || rooms.getFirst().center().getZ() >= center.getZ())
            throw new IllegalStateException("Unexpected native chamber layout (rooms " + rooms.size() + ", shaft " + bottom
                    + "); no lineage trial enabled.");
        for (int depth = 1; depth <= 3; depth++) put(level, center.below(depth), Blocks.AIR, null, center);
        var royal = rooms.getFirst();
        var garden = colony.nest().getGardens(level).getFirst();
        reveal(level, center, royal);
        reveal(level, center, garden);
        // The queen and king are the actual incumbents. Preparing their home and hunger timestamp is explicit.
        queen.becomeQueenOf(colony);
        king.becomeKingOf(level, colony);
        add(level, queen, royal.center());
        add(level, king, royal.cells().stream().filter(at -> !at.equals(royal.center())).findFirst().orElseThrow());
        colony.queenCare().setQueenLastFed(level.getGameTime());
        king.setLastFed(level.getGameTime());
        Phase8Trial.enable(level, colony, king.getUUID());

        for (var bed : starterBeds(garden, roomLayout)) {
            register(bed, Fixture.BED, center);
            if (!colony.food().depositSeed(level, bed))
                throw new IllegalStateException("Could not place an unmarked prepared comb.");
            var food = level.getBlockState(bed);
            setupWrites.put(bed, food);
            if (!(food.getBlock() instanceof FungusCombBlock))
                throw new IllegalStateException("Expected real comb at a prepared bed.");
            var withTips = food.setValue(FungusCombBlock.NODULES, 2);
            if (!level.setBlock(bed, withTips, Block.UPDATE_CLIENTS) && level.getBlockState(bed) != withTips)
                throw new IllegalStateException("Could not set the prepared unmarked tips.");
            setupWrites.put(bed, withTips);
        }
        for (int x = -4; x <= 4; x += 2)
            for (int z = 4; z <= 8; z += 2)
                put(level, center.offset(x, 0, z), SavannaBlocks.DRY_GRASS.get(), Fixture.GRASS, center);
        if (!cells.equals(canonical(center, roomLayout)))
            throw new IllegalStateException("The planned lineage household differed from its canonical footprint.");
        colony.food().rescanPlantsSoon();

        var stands = royal.cells().stream().filter(at -> !at.equals(royal.center())).toList();
        for (int index = 0; index < 12; index++) {
            var worker = Objects.requireNonNull(SavannaEntities.TERMITE_WORKER.get().create(level), "Worker unavailable");
            worker.restoreWorkerForm(colony, index % 2 != 0);
            worker.joinColony(colony);
            worker.setGrownUpAt(level.getGameTime() - (index < 6 ? 1_000 + index : 90_000 + index));
            worker.setLastAte(level.getGameTime());
            add(level, worker, index < 6 ? stands.get(index % stands.size()) : center.above());
        }
        ColonyManager.get(level).markChanged();
    }

    void launched() {
        setupMembers.clear();
        original.clear();
        setupWrites.clear();
    }

    void undo(ServerLevel level) {
        for (var body : setupMembers) if (level.getEntity(body.getUUID()) == body) body.discard();
        for (var e : original.sequencedEntrySet().reversed()) {
            var at = e.getKey();
            var state = level.getBlockState(at);
            if (state == setupWrites.get(at) && state != e.getValue())
                level.setBlock(at, e.getValue(), Block.UPDATE_CLIENTS);
        }
        launched();
    }

    private void reveal(ServerLevel level, BlockPos center, NestPlan.Chamber room) {
        for (var cell : room.cells()) {
            if (cell.getY() != center.getY() - 3) throw new IllegalStateException("Unrecognized room depth.");
            put(level, cell, Blocks.AIR, null, center);
            put(level, cell.above(), Blocks.GLASS, Fixture.WINDOW, center);
            put(level, cell.above(2), Blocks.GLASS, Fixture.WINDOW, center);
        }
        put(level, room.center().below(), Blocks.SEA_LANTERN, Fixture.LIGHT, center);
    }

    private void put(ServerLevel level, BlockPos at, Block block, @Nullable Fixture fixture, BlockPos center) {
        if (!within(center, at)) throw new IllegalStateException("A prepared household cell lies outside its own site.");
        at = at.immutable();
        var before = level.getBlockState(at);
        original.putIfAbsent(at, before);
        if (fixture != null) register(at, fixture, center);
        var next = block.defaultBlockState();
        if (before != next && !level.setBlock(at, next, Block.UPDATE_CLIENTS))
            throw new IllegalStateException("Unable to prepare household cell " + at.toShortString());
        setupWrites.put(at, next);
    }

    private void register(BlockPos at, Fixture fixture, BlockPos center) {
        if (!valid(center, at, fixture) || cells.size() >= MAX_CELLS || cells.putIfAbsent(at.immutable(), fixture) != null)
            throw new IllegalStateException("Unexpected or duplicate household fixture at " + at.toShortString());
    }

    private void add(ServerLevel level, AbstractAntEntity ant, BlockPos at) {
        setupMembers.add(ant);
        ant.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        if (!level.addFreshEntity(ant)) throw new IllegalStateException("An exact household member could not join.");
    }

    boolean preparedBed(BlockPos at) { return cells.get(at) == Fixture.BED; }

    boolean matchesCell(BlockPos at, BlockState state) {
        var kind = cells.get(at);
        if (kind == null) return false;
        return switch (kind) {
            case WINDOW -> state.is(Blocks.GLASS);
            case LIGHT -> state.is(Blocks.SEA_LANTERN);
            case GRASS -> state.is(SavannaBlocks.DRY_GRASS.get());
            case BED -> false; // even a prepared bed needs the live, paired placement receipt
            case RIB -> state.is(Blocks.STONE);
        };
    }

    static boolean matches(Colony colony, UUID id, BlockPos center) {
        return colony != null && id.equals(colony.getId()) && center.equals(colony.getCenter())
                && SavannaSpecies.MACROTERMES.equals(colony.getSpecies()) && colony.version() == SavannaParts.TERMITE_TRIAL
                && colony.foodMap().surveyRadius() == SURVEY && colony.nest().phase6Cathedral()
                && colony.nest().phase6Seed() == SEED && FoodCycle.active(colony) && Phase8Trial.active(colony);
    }

    private static boolean within(BlockPos center, BlockPos at) {
        return Math.abs(at.getX() - center.getX()) <= 11 && Math.abs(at.getZ() - center.getZ()) <= 11
                && at.getY() >= center.getY() - 4 && at.getY() <= center.getY();
    }

    private static java.util.List<BlockPos> starterBeds(NestPlan.Chamber garden, boolean roomLayout) {
        var beds = new ArrayList<BlockPos>();
        beds.add(garden.center());
        var sites = roomLayout ? garden.room() : garden.cells();
        sites.stream().filter(p -> !p.equals(garden.center())).limit(2).forEach(beds::add);
        return beds;
    }

    /** Reconstruct the exact authored palette from geometry, without consulting world blocks or saved claims. */
    private static Map<BlockPos, Fixture> canonical(BlockPos center, boolean roomLayout) {
        var hub = center.below(3);
        var royal = NestPlan.chambers(hub, Direction.NORTH, 1).getFirst();
        var garden = NestPlan.gardens(royal, Direction.NORTH, 1).getFirst();
        var expected = new LinkedHashMap<BlockPos, Fixture>();
        for (var rib : java.util.List.of(hub.south(), hub.west(), hub.east())) expected.put(rib, Fixture.RIB);
        for (var room : java.util.List.of(royal, garden)) {
            for (var cell : room.cells()) {
                expected.put(cell.above(), Fixture.WINDOW);
                expected.put(cell.above(2), Fixture.WINDOW);
            }
            expected.put(room.center().below(), Fixture.LIGHT);
        }
        for (var bed : starterBeds(garden, roomLayout)) expected.put(bed, Fixture.BED);
        for (int x = -4; x <= 4; x += 2)
            for (int z = 4; z <= 8; z += 2) expected.put(center.offset(x, 0, z), Fixture.GRASS);
        return expected;
    }

    private static boolean valid(BlockPos center, BlockPos at, Fixture kind) {
        if (!within(center, at)) return false;
        int dy = at.getY() - center.getY();
        return switch (kind) {
            case WINDOW -> dy == -1 || dy == -2;
            case LIGHT -> dy == -4;
            case GRASS -> dy == 0 && (at.getX() - center.getX()) % 2 == 0
                    && Math.abs(at.getX() - center.getX()) <= 4 && Set.of(4, 6, 8).contains(at.getZ() - center.getZ());
            case BED -> dy == -3;
            case RIB -> dy == -3 && (at.equals(center.below(3).west()) || at.equals(center.below(3).east())
                    || at.equals(center.below(3).south()));
        };
    }

    boolean preparedRetained() { return preparedRetained; }
    void recordPreparedRetained() { preparedRetained = true; }

    CompoundTag save() {
        var list = new ListTag();
        cells.forEach((pos, kind) -> {
            var row = new CompoundTag();
            row.putLong("pos", pos.asLong());
            row.putString("kind", kind.name());
            list.add(row);
        });
        var tag = new CompoundTag();
        tag.put("cells", list);
        if (roomLayout) tag.putInt("gardenLayout", ROOM_LAYOUT);
        masonry.save(tag);
        tag.putBoolean("preparedRetained", preparedRetained);
        return tag;
    }

    static @Nullable Phase8Household load(CompoundTag tag, BlockPos center) {
        boolean versioned = tag.contains("gardenLayout");
        if (versioned && (!tag.contains("gardenLayout", Tag.TAG_INT) || tag.getInt("gardenLayout") != ROOM_LAYOUT))
            return null;
        if (!Set.of("cells", "preparedRetained", "gardenLayout", Phase8Masonry.KEY, Phase8Masonry.SURFACE).containsAll(tag.getAllKeys())
                || !(tag.get("cells") instanceof ListTag rows)
                || rows.isEmpty() || rows.size() > MAX_CELLS || !tag.contains("preparedRetained", Tag.TAG_BYTE)
                || tag.getByte("preparedRetained") < 0 || tag.getByte("preparedRetained") > 1) return null;
        var result = new Phase8Household();
        result.roomLayout = versioned;
        if (!result.masonry.read(tag, center)) return null;
        result.preparedRetained = tag.getBoolean("preparedRetained");
        for (Tag raw : rows) {
            if (!(raw instanceof CompoundTag row) || !row.getAllKeys().equals(Set.of("pos", "kind"))
                    || !row.contains("pos", Tag.TAG_LONG) || !row.contains("kind", Tag.TAG_STRING)) return null;
            var pos = BlockPos.of(row.getLong("pos"));
            try {
                result.register(pos, Fixture.valueOf(row.getString("kind")), center);
            } catch (IllegalStateException | IllegalArgumentException e) {
                return null;
            }
        }
        return result.cells.equals(canonical(center, versioned)) ? result : null;
    }
}
