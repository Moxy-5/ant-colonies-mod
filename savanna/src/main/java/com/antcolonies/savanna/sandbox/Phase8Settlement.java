package com.antcolonies.savanna.sandbox;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.colony.NestPlan;
import com.antcolonies.registry.ModTags;
import com.antcolonies.savanna.block.TermiteMoundBlock;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority;
import com.antcolonies.savanna.colony.Phase8DepartureLedger;
import com.antcolonies.savanna.colony.Phase8Tandem;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Dormant Step 12 settlement authority for one explicitly owned 8B arena.
 * The C3 reciprocal pair and C2 departure rows remain their owners' only live authority.
 * This journal stores a fixed pair claim, not another peer-selection or movement state.
 * No code here creates a colony, spawns a royal, credits food, or consumes a starter.
 */
public final class Phase8Settlement {
    private static final int FORMAT = 3, MAX_ROWS = 12, WORK_PERIOD = 8, LEASE = 2400;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final Set<String> ROOT = Set.of("format", "arena", "origin", "clock", "rows");
    private static final Set<String> ROW = Set.of("pair", "female", "male", "starter", "pairedAt", "daughter", "plot",
            "state", "started", "last", "mask", "f", "m", "sealed");
    private static final Set<String> FOUNDER = Set.of("natal", "member");
    private static final Set<String> STARTER = Set.of("token", "natal", "member", "source", "generation", "tick", "observedAt");

    private final UUID arena;
    private final BlockPos origin;
    private final Set<UUID> parents;
    private final Map<UUID, Claim> rows = new LinkedHashMap<>();
    // Bounded by the at-most MAX_ROWS currently reserved journal. Runtime-only: a fresh load or
    // genuinely missing peer must begin visibility sampling anew.
    private record Stall(long first, long last, long workAt) {}
    private final Map<UUID, Stall> observedStalls = new LinkedHashMap<>();
    private long clock;
    private @Nullable CompoundTag unread;

    /** Must be owned by the one arena journal; repeated construction is not a reset or a recovery mechanism. */
    public Phase8Settlement(UUID arena, BlockPos origin, Set<UUID> parents) {
        this.arena = Objects.requireNonNull(arena);
        this.origin = origin.immutable();
        this.parents = Set.copyOf(parents);
        if (arena.version() != 8 || !this.parents.contains(arena) || this.parents.size() > 2
                || this.parents.stream().anyMatch(p -> !inFamily(p)))
            throw new IllegalArgumentException("Unverified lineage arena parent IDs.");
    }

    public record Founder(UUID natal, UUID member) {
        public Founder {
            Objects.requireNonNull(natal);
            Objects.requireNonNull(member);
            if (natal.equals(member)) throw new IllegalArgumentException("A member is not a colony ID.");
        }
    }

    public record Starter(UUID token, UUID natal, UUID member, BlockPos source, long generation, long tick, long observedAt) {
        public Starter(UUID token, UUID natal, UUID member, BlockPos source, long generation, long tick) {
            this(token, natal, member, source, generation, tick, tick);
        }
        public Starter {
            // Decode and mint through the same exact male token and departure clock rules as the parent ledger.
            var identity = new Phase8DepartureAuthority.Member(natal, member, Sex.MALE);
            var receipt = new Phase8DepartureAuthority.StarterReceipt(token,
                    new Phase8DepartureAuthority.DepartureKey(identity, generation, tick), source, observedAt);
            source = receipt.source();
        }
    }

    /** Snapshot from C3's one reciprocal relationship plus the C2/C1 departure token, never inferred from proximity. */
    public record Pair(UUID id, Founder female, Founder male, Starter starter, long pairedAt) {
        public Pair {
            Objects.requireNonNull(id);
            Objects.requireNonNull(female);
            Objects.requireNonNull(male);
            Objects.requireNonNull(starter);
            if (id.equals(female.member) || id.equals(male.member) || female.member.equals(male.member)
                    || !male.natal.equals(starter.natal) || !male.member.equals(starter.member)
                    || pairedAt < starter.tick || pairedAt == Long.MAX_VALUE)
                throw new IllegalArgumentException("The starter does not belong to this exact departing male.");
        }
    }

    public record Seal(UUID arena, int plot, UUID pair, UUID daughter, BlockPos center,
                       Founder female, Founder male, Starter starter, long sealedAt) {
        public Seal { center = center.immutable(); }
    }

    /** Integration must validate the saved arena capability, C3 row and exact C2 departures and their present state. */
    public interface Authority {
        boolean arenaReady(ServerLevel level, UUID arena, BlockPos origin);
        @Nullable Pair currentPair(ServerLevel level, UUID pair);
        boolean confirmedDeath(ServerLevel level, Founder member);
        default boolean publishedBirth(ServerLevel level, Seal seal) { return false; }
        void dirty();
    }

    private enum State {
        DIGGING, SEALED, BOUND, ABANDONED, REJECTED_SEAL;
        boolean occupiesPlot() { return this != ABANDONED && this != REJECTED_SEAL; }
        boolean physicalSeal() { return this == SEALED || this == BOUND || this == REJECTED_SEAL; }
        boolean recognizedSeal() { return this == SEALED || this == BOUND; }
    }

    private record Claim(Pair pair, UUID daughter, int plot, State state, long started, long last,
                         long dug, int femaleDigs, int maleDigs, long sealed) {
        long leaseEnd() { return started + LEASE; }
        Claim dig(int index, Sex sex, long now) {
            return new Claim(pair, daughter, plot, state, started, now, dug | 1L << index,
                    femaleDigs + (sex == Sex.FEMALE ? 1 : 0), maleDigs + (sex == Sex.MALE ? 1 : 0), -1);
        }
        Claim seal(long now) { return new Claim(pair, daughter, plot, State.SEALED, started, now, dug, femaleDigs, maleDigs, now); }
        Claim abandon(long now) {
            return new Claim(pair, daughter, plot, State.ABANDONED, started, now, dug, femaleDigs, maleDigs, -1);
        }
        Claim disposition(State status, long now) {
            return new Claim(pair, daughter, plot, status, started, now, dug, femaleDigs, maleDigs, sealed);
        }
    }

    public record Geometry(BlockPos mouth, List<BlockPos> digCells, List<BlockPos> room, Set<BlockPos> ribs, AABB bounds) {
        public Geometry {
            mouth = mouth.immutable();
            digCells = List.copyOf(digCells);
            room = List.copyOf(room);
            ribs = Set.copyOf(ribs);
        }

        long fullMask() { return (1L << digCells.size()) - 1; }
    }

    /** A native northward founding room and depth-three shaft, inside one disjoint arena plot. */
    public Geometry geometry(int plot) {
        var mouth = Phase8Arena.plot(origin, plot);
        var hub = mouth.below(3);
        var nativeRoom = NestPlan.chambers(hub, Direction.NORTH, 1).getFirst();
        var dig = new ArrayList<BlockPos>();
        for (int i = 1; i <= 3; i++) dig.add(mouth.below(i));
        dig.addAll(nativeRoom.cells());
        var bounds = AABB.encapsulatingFullBlocks(mouth.offset(-3, -4, -8), mouth.offset(3, 0, 1));
        if (dig.size() >= Long.SIZE || dig.stream().anyMatch(p -> !bounds.contains(p.getCenter())))
            throw new IllegalStateException("Native Queen chamber no longer fits the exact lineage plot.");
        return new Geometry(mouth, dig, nativeRoom.room(), Set.of(hub.east(), hub.west(), hub.south()), bounds);
    }

    /** Exact authored guard-ribs the enabling arena must prepare *before* it accepts any claims. */
    public Set<BlockPos> requiredRibs(int plot) { return geometry(plot).ribs(); }

    public record PlotView(UUID pair, UUID reservedDaughter, int plot, String stage,
                           int femaleDigs, int maleDigs, long started, long last, long leaseEnd) {}

    public boolean operational() { return unread == null; }
    public boolean isParent(UUID id) { return parents.contains(id); }
    long savedClock() { return clock; }

    /** Read-only derived index for the arena, driver and status UI. Never creates or expires a claim. */
    public List<PlotView> plots() {
        if (unread != null) return List.of();
        return rows.values().stream().map(row -> new PlotView(row.pair.id, row.daughter, row.plot, row.state.name(),
                row.femaleDigs, row.maleDigs, row.started, row.last, row.leaseEnd())).toList();
    }

    private boolean ready(ServerLevel level, Authority authority) {
        return unread == null && level.getServer().isSameThread() && level.getGameTime() >= clock
                && authority.arenaReady(level, arena, origin);
    }

    private boolean inFamily(UUID id) {
        return id.version() == 8 && id.getLeastSignificantBits() == arena.getLeastSignificantBits();
    }

    /** Only the live arena authenticates parent offsets. A detached journal alone has no registered parents. */
    boolean authenticatedStarterSources() {
        for (var row : rows.values()) {
            var s = row.pair.starter;
            if (!Phase8DepartureLedger.natalGardenCell(Phase8Arena.parent(origin, !arena.equals(s.natal)), s.source))
                return false;
        }
        return true;
    }

    private boolean validPair(Pair pair, long now) {
        return pair.starter.source.getX() >= Phase8Arena.min(origin).getX()
                && pair.starter.source.getX() <= Phase8Arena.max(origin).getX()
                && pair.starter.source.getZ() >= Phase8Arena.min(origin).getZ()
                && pair.starter.source.getZ() <= Phase8Arena.max(origin).getZ()
                && pair.starter.source.getY() >= Phase8Arena.min(origin).getY()
                && pair.starter.source.getY() <= origin.getY()
                && parents.contains(pair.female.natal) && parents.contains(pair.male.natal)
                && !parents.contains(pair.female.member) && !parents.contains(pair.male.member)
                && pair.pairedAt <= now;
    }

    private static @Nullable TermiteAlateEntity body(ServerLevel level, Founder f, Sex sex) {
        if (!(level.getEntity(f.member) instanceof TermiteAlateEntity ant) || !ant.isAlive()
                || !f.natal.equals(ant.natal()) || sex != ant.sex()
                || !level.isPositionEntityTicking(ant.blockPosition())) return null;
        return ant;
    }

    private boolean siteReady(ServerLevel level, Geometry site) {
        var min = BlockPos.containing(site.bounds.minX, site.bounds.minY, site.bounds.minZ);
        var max = BlockPos.containing(site.bounds.maxX - .01, site.bounds.maxY - .01, site.bounds.maxZ - .01);
        return level.isInWorldBounds(min) && level.isInWorldBounds(max) && level.getWorldBorder().isWithinBounds(min)
                && level.getWorldBorder().isWithinBounds(max)
                && LandReady.box(level, min.getX(), min.getZ(), max.getX(), max.getZ());
    }

    private boolean foreignOccupant(ServerLevel level, Geometry g, Pair pair) {
        var manager = ColonyManager.get(level);
        if (hasArchivedDaughterAt(manager, g, null)) return true;
        for (var c : manager.getColonies())
            if (!parents.contains(c.getId()) && c.nestArea().intersects(g.bounds)) return true;
        return !level.getEntitiesOfClass(LivingEntity.class, g.bounds,
                e -> e.isAlive() && !e.getUUID().equals(pair.female.member) && !e.getUUID().equals(pair.male.member)).isEmpty();
    }

    private boolean hasArchivedDaughterAt(ColonyManager manager, Geometry site, @Nullable UUID except) {
        return manager.hasUnreadDaughterAt(com.antcolonies.savanna.SavannaSpecies.MACROTERMES,
                com.antcolonies.savanna.colony.SavannaParts.TERMITE_TRIAL, site.mouth, except);
    }

    // Full shell validation only at admission and seal. The authored ribs force the same native north plan after binding.
    private boolean knownShell(ServerLevel level, Geometry site, long dug, boolean sealed) {
        var min = BlockPos.containing(site.bounds.minX, site.bounds.minY, site.bounds.minZ);
        var max = BlockPos.containing(site.bounds.maxX - .01, site.bounds.maxY - .01, site.bounds.maxZ - .01);
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            var actual = level.getBlockState(p);
            int key = site.digCells.indexOf(p);
            var expected = sealed && p.equals(site.mouth) ? nativePlug()
                    : key >= 0 && (dug & 1L << key) != 0 ? Blocks.AIR.defaultBlockState()
                    : site.ribs.contains(p) ? Blocks.STONE.defaultBlockState()
                    : Phase8Arena.preparedState(origin, p, parents.size() == 2);
            if (actual != expected || actual.hasBlockEntity() || !actual.getFluidState().isEmpty()) return false;
            if (key >= 0 && (dug & 1L << key) == 0 && !actual.is(ModTags.DIGGABLE)) return false;
        }
        return true;
    }

    /** Site selection and final reserve use the same exact loaded pristine-shell and ownership checks. */
    public boolean available(ServerLevel level, Authority authority, UUID pairId, int plot) {
        if (!ready(level, authority) || plot < 0 || plot >= Phase8Arena.PLOTS || rows.containsKey(pairId)
                || rows.size() >= MAX_ROWS) return false;
        var pair = authority.currentPair(level, pairId);
        if (pair == null || !pairId.equals(pair.id) || !validPair(pair, level.getGameTime())
                || rows.values().stream().anyMatch(r -> r.state.occupiesPlot() && (r.plot == plot || overlaps(r.pair, pair))))
            return false;
        var site = geometry(plot);
        return siteReady(level, site) && !foreignOccupant(level, site, pair) && knownShell(level, site, 0, false);
    }

    /** Positive real arrival is required, not a path target, disappearing peer or unowned plot marker. */
    public @Nullable UUID reserve(ServerLevel level, Authority authority, UUID pairId, int plot) {
        if (!available(level, authority, pairId, plot)) return null;
        long now = level.getGameTime();
        if (now > Long.MAX_VALUE - LEASE) return null;
        var pair = authority.currentPair(level, pairId);
        if (pair == null || !pairId.equals(pair.id) || !validPair(pair, now)) return null;
        var female = body(level, pair.female, Sex.FEMALE);
        var male = body(level, pair.male, Sex.MALE);
        var g = geometry(plot);
        if (!nearGround(level, female, g.mouth) || !nearGround(level, male, g.mouth)) return null;
        var manager = ColonyManager.get(level);
        long random = UUID.randomUUID().getMostSignificantBits();
        UUID daughter = new UUID((random & ~0xf000L) | 0x8000L, arena.getLeastSignificantBits());
        if (parents.contains(daughter) || daughter.equals(pair.female.member) || daughter.equals(pair.male.member)
                || manager.getColony(daughter) != null || manager.inactiveVersion(daughter) || manager.endedAway(daughter)
                || rows.values().stream().anyMatch(r -> r.daughter.equals(daughter))) return null;
        publish(authority, new Claim(pair, daughter, plot, State.DIGGING, now, now, 0, 0, 0, -1));
        return daughter;
    }

    private static boolean nearGround(ServerLevel level, @Nullable TermiteAlateEntity body, BlockPos mouth) {
        if (body == null || !body.onGround() || Math.abs(body.getY() - mouth.getY()) >= 1
                || body.blockPosition().distSqr(mouth) > 9) return false;
        var p = body.blockPosition();
        var floor = p.below();
        return LandReady.at(level, p) && level.getBlockState(p).getFluidState().isEmpty()
                && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                && level.getFluidState(floor).isEmpty() && level.noCollision(body, body.getBoundingBox());
    }

    private static boolean overlaps(Pair a, Pair b) {
        return a.starter.token.equals(b.starter.token) || a.female.member.equals(b.female.member)
                || a.female.member.equals(b.male.member) || a.male.member.equals(b.female.member)
                || a.male.member.equals(b.male.member);
    }

    private void publish(Authority authority, Claim row) {
        rows.put(row.pair.id, row);
        clock = row.last;
        authority.dirty();
    }

    private @Nullable Claim currentDig(ServerLevel level, Authority authority, UUID pairId) {
        if (!ready(level, authority)) return null;
        var row = rows.get(pairId);
        return row != null && row.state == State.DIGGING && row.pair.equals(authority.currentPair(level, pairId)) ? row : null;
    }

    private static boolean touches(BlockPos stand, BlockPos next) {
        return stand.distManhattan(next) == 1;
    }

    /** One bite by an exact present member, against the next authored cell from a physically reached open face. */
    public boolean dig(ServerLevel level, Authority authority, UUID pairId, TermiteAlateEntity worker, BlockPos target) {
        var row = currentDig(level, authority, pairId);
        if (row == null || level.getGameTime() - row.last < WORK_PERIOD) return false;
        var site = geometry(row.plot);
        int index = site.digCells.indexOf(target);
        if (index < 0 || (row.dug & 1L << index) != 0 || !siteReady(level, site)
                || foreignOccupant(level, site, row.pair)) return false;
        var female = body(level, row.pair.female, Sex.FEMALE);
        var male = body(level, row.pair.male, Sex.MALE);
        if (female == null || male == null || worker != female && worker != male) return false;
        var stand = worker.blockPosition();
        int standIndex = site.digCells.indexOf(stand);
        if (!touches(stand, target) || !(stand.equals(site.mouth) || standIndex >= 0 && (row.dug & 1L << standIndex) != 0)
                || !level.isEmptyBlock(stand) || !level.noCollision(worker, worker.getBoundingBox())
                || !(worker.onGround() && level.getBlockState(stand.below()).isFaceSturdy(level, stand.below(), Direction.UP)
                        || sideSupport(level, stand))
                || level.getBlockState(target) != Phase8Arena.preparedState(origin, target, parents.size() == 2)
                || !level.getBlockState(target).is(ModTags.DIGGABLE)) return false;
        if (!level.setBlock(target, Blocks.AIR.defaultBlockState(), FLAGS) || !level.isEmptyBlock(target)) return false;
        publish(authority, row.dig(index, worker == female ? Sex.FEMALE : Sex.MALE, level.getGameTime()));
        return true;
    }

    private static boolean sideSupport(ServerLevel level, BlockPos p) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos side = p.relative(dir);
            if (LandReady.at(level, side) && level.getBlockState(side).isFaceSturdy(level, side, dir.getOpposite())) return true;
        }
        return false;
    }

    /** Only the physically present male closes a real mouth from inside. A saved seal never repeats the block write. */
    public @Nullable Seal seal(ServerLevel level, Authority authority, UUID pairId, TermiteAlateEntity closer) {
        var row = currentDig(level, authority, pairId);
        if (row == null || level.getGameTime() - row.last < WORK_PERIOD) return null;
        var site = geometry(row.plot);
        if (row.dug != site.fullMask() || row.femaleDigs == 0 || row.maleDigs == 0 || !siteReady(level, site)
                || foreignOccupant(level, site, row.pair) || !knownShell(level, site, row.dug, false)) return null;
        var female = body(level, row.pair.female, Sex.FEMALE);
        var male = body(level, row.pair.male, Sex.MALE);
        if (female == null || male == null || closer != male || !site.room.contains(female.blockPosition())
                || !male.blockPosition().equals(site.mouth.below()) || !sideSupport(level, male.blockPosition())
                || male.getBoundingBox().intersects(new AABB(site.mouth))) return null;
        if (!level.setBlock(site.mouth, nativePlug(), FLAGS) || level.getBlockState(site.mouth) != nativePlug()) return null;
        var completed = row.seal(level.getGameTime());
        publish(authority, completed);
        return asSeal(completed);
    }

    // Selected by the authenticated enclosing scene before use. A detached/legacy journal
    // continues to compare its exact original one-layer cell. Never rewrite a saved plug.
    private boolean packedSeal;
    void usePackedSeal() { packedSeal = true; }

    private BlockState nativePlug() {
        var original = SavannaBlocks.TERMITE_MOUND.get().defaultBlockState();
        return packedSeal ? original.setValue(TermiteMoundBlock.LAYERS, TermiteMoundBlock.FINISHED)
                .setValue(TermiteMoundBlock.AGE, TermiteMoundBlock.OLDEST) : original;
    }

    private Seal asSeal(Claim row) {
        return new Seal(arena, row.plot, row.pair.id, row.daughter, geometry(row.plot).mouth,
                row.pair.female, row.pair.male, row.pair.starter, row.sealed);
    }

    /** A released dig no longer owns a plot, but it still proves these two adults left HOME. */
    boolean recordsDeparture(UUID member) {
        for (var row : rows.values()) {
            if (row.pair.female.member.equals(member) || row.pair.male.member.equals(member)) return true;
        }
        return false;
    }

    public boolean ownsPair(UUID pairId) {
        var row = rows.get(pairId);
        return unread == null && row != null && row.state.occupiesPlot();
    }

    /** Keep exact original members out of loose contact and dawn decisions even if their C3 pair row is unavailable. */
    public boolean ownsMember(Phase8Tandem.Member member) {
        if (unread != null) return false;
        for (var row : rows.values()) {
            if (!row.state.occupiesPlot()) continue;
            var founder = member.sex() == Sex.FEMALE ? row.pair.female : row.pair.male;
            if (founder.natal.equals(member.natal()) && founder.member.equals(member.id())) return true;
        }
        return false;
    }

    /** Exact saved receipt for cross-checking an independently registered child's immutable birth record. */
    public @Nullable Seal recordedSeal(UUID pairId) {
        var row = rows.get(pairId);
        return unread == null && row != null && row.state.recognizedSeal() ? asSeal(row) : null;
    }

    public @Nullable Seal recordedChild(UUID daughter) {
        if (unread != null) return null;
        for (var r : rows.values()) if (r.state.recognizedSeal() && r.daughter.equals(daughter)) return asSeal(r);
        return null;
    }

    public @Nullable Pair claimPair(UUID id) {
        var row = rows.get(id);
        return unread == null && row != null && row.state.occupiesPlot() ? row.pair : null;
    }

    public boolean bound(UUID id) {
        var row = rows.get(id);
        return unread == null && row != null && row.state == State.BOUND;
    }

    /** Confirm the already published exact immutable birth; never regenerates a missing child. */
    public boolean acknowledgeBound(ServerLevel level, Authority authority, Seal proof) {
        if (!ready(level, authority) || proof == null) return false;
        var row = rows.get(proof.pair);
        if (row == null || !row.state.recognizedSeal() || !asSeal(row).equals(proof)
                || !authority.publishedBirth(level, proof)) return false;
        if (row.state == State.SEALED) publish(authority, row.disposition(State.BOUND, level.getGameTime()));
        return true;
    }

    /** Only positive member death can cancel an unbound seal; an existing or unread possible child prevents cancellation. */
    public boolean rejectUnboundDeath(ServerLevel level, Authority authority, UUID pairId) {
        if (!ready(level, authority)) return false;
        var row = rows.get(pairId);
        if (row == null || row.state != State.SEALED || authority.publishedBirth(level, asSeal(row))) return false;
        var manager = ColonyManager.get(level);
        if (manager.getColony(row.daughter) != null || manager.inactiveVersion(row.daughter) || manager.endedAway(row.daughter)
                || !authority.confirmedDeath(level, row.pair.female) && !authority.confirmedDeath(level, row.pair.male))
            return false;
        publish(authority, row.disposition(State.REJECTED_SEAL, level.getGameTime()));
        return true;
    }

    /** Explicit positive terrain invalidation while both original parts of the encounter remain available. */
    public boolean releaseAltered(ServerLevel level, Authority authority, UUID pairId) {
        var row = currentDig(level, authority, pairId);
        if (row == null || body(level, row.pair.female, Sex.FEMALE) == null || body(level, row.pair.male, Sex.MALE) == null)
            return false;
        var g = geometry(row.plot);
        if (!siteReady(level, g)) return false;
        var manager = ColonyManager.get(level);
        boolean foreignSite = hasArchivedDaughterAt(manager, g, null)
                || manager.getColonies().stream().anyMatch(c -> !parents.contains(c.getId()) && c.nestArea().intersects(g.bounds));
        if (!foreignSite && knownShell(level, g, row.dug, false)) return false;
        observedStalls.remove(pairId);
        publish(authority, row.abandon(level.getGameTime()));
        return true;
    }

    public record Work(int plot, @Nullable BlockPos target, @Nullable BlockPos stand, Sex worker, List<BlockPos> openCells) {}

    /** Bounded ordered frontier. No progress or time is written by this read. */
    public @Nullable Work work(ServerLevel level, Authority authority, UUID pairId) {
        var row = currentDig(level, authority, pairId);
        if (row == null) return null;
        var site = geometry(row.plot);
        if (!siteReady(level, site)) return null;
        var open = new ArrayList<BlockPos>();
        if (level.isEmptyBlock(site.mouth)) open.add(site.mouth);
        for (int i = 0; i < site.digCells.size(); i++) {
            var p = site.digCells.get(i);
            if ((row.dug & 1L << i) != 0 && level.isEmptyBlock(p)) open.add(p);
        }
        if (row.dug != site.fullMask()) {
            for (int i = 0; i < site.digCells.size(); i++) {
                if ((row.dug & 1L << i) != 0) continue;
                var next = site.digCells.get(i);
                for (var stand : open) if (touches(stand, next))
                    return new Work(row.plot, next, stand, row.femaleDigs <= row.maleDigs ? Sex.FEMALE : Sex.MALE, List.copyOf(open));
            }
            return null;
        }
        return new Work(row.plot, null, null, Sex.MALE, List.copyOf(open));
    }

    /** Authenticate the one exact initial seal before a daughter exists. No missing block means success. */
    public boolean hasExactSeal(ServerLevel level, Authority authority, Seal proof) {
        if (proof == null || !ready(level, authority)) return false;
        var row = rows.get(proof.pair);
        if (row == null || row.state != State.SEALED || !asSeal(row).equals(proof)) return false;
        var site = geometry(row.plot);
        if (!siteReady(level, site) || !knownShell(level, site, row.dug, true)) return false;
        var manager = ColonyManager.get(level);
        return !hasArchivedDaughterAt(manager, site, proof.daughter) && manager.getColonies().stream()
                .noneMatch(c -> !parents.contains(c.getId()) && !proof.daughter.equals(c.getId()) && c.nestArea().intersects(site.bounds));
    }

    public @Nullable Seal initialSeal(ServerLevel level, Authority authority, UUID pairId) {
        var row = rows.get(pairId);
        var proof = row != null && row.state == State.SEALED ? asSeal(row) : null;
        return hasExactSeal(level, authority, proof) ? proof : null;
    }

    /** Missing is not loss. Only a positive source death or two positively present abandoned bodies can release. */
    public boolean release(ServerLevel level, Authority authority, UUID pairId) {
        if (!ready(level, authority)) return false;
        var row = rows.get(pairId);
        if (row == null || row.state != State.DIGGING) return false;
        long now = level.getGameTime();
        boolean lost = authority.confirmedDeath(level, row.pair.female) || authority.confirmedDeath(level, row.pair.male);
        if (!lost) {
            if (!row.pair.equals(authority.currentPair(level, pairId))) {
                observedStalls.remove(pairId);
                return false;
            }
            var female = body(level, row.pair.female, Sex.FEMALE);
            var male = body(level, row.pair.male, Sex.MALE);
            var site = geometry(row.plot);
            var at = site.mouth;
            if (female == null || male == null) {
                observedStalls.remove(pairId);
                return false; // no decision from partial visibility
            }
            boolean leftTogether = female.blockPosition().distSqr(at) > 81 && male.blockPosition().distSqr(at) > 81;
            // Even one displaced founder can otherwise pin a claim forever. Require a full period
            // of continuous positive scope observation without new physical work. Neither reentry
            // after absence nor simply reopening after the absolute lease counts as an observed stall.
            var old = observedStalls.get(pairId);
            boolean observed = (old != null && now >= old.last && now - old.last <= 1 || now % 20 == 0)
                    && siteReady(level, site);
            if (!observed) observedStalls.remove(pairId);
            else {
                boolean continuous = old != null && old.workAt == row.last && now >= old.last && now - old.last <= 1;
                observedStalls.put(pairId, new Stall(continuous ? old.first : now, now, row.last));
            }
            var stall = observedStalls.get(pairId);
            if (now < row.leaseEnd() || !leftTogether && (stall == null || now - stall.first < LEASE)) return false;
        }
        observedStalls.remove(pairId);
        publish(authority, row.abandon(now));
        return true;
    }

    private static boolean connectedMask(Geometry geometry, long mask) {
        long reachable = 0;
        for (int retry = 0; retry < geometry.digCells.size() && reachable != mask; retry++) {
            long before = reachable;
            for (int i = 0; i < geometry.digCells.size(); i++) {
                long bit = 1L << i;
                if ((mask & bit) == 0 || (reachable & bit) != 0) continue;
                BlockPos p = geometry.digCells.get(i);
                if (touches(p, geometry.mouth)) reachable |= bit;
                for (int j = 0; j < geometry.digCells.size() && (reachable & bit) == 0; j++)
                    if ((reachable & 1L << j) != 0 && touches(p, geometry.digCells.get(j))) reachable |= bit;
            }
            if (before == reachable) break;
        }
        return reachable == mask;
    }

    public CompoundTag save() {
        if (unread != null) return unread.copy();
        var root = new CompoundTag();
        root.putInt("format", FORMAT);
        root.putUUID("arena", arena);
        root.putLong("origin", origin.asLong());
        root.putLong("clock", clock);
        var out = new ListTag();
        rows.values().forEach(row -> {
            var tag = new CompoundTag();
            tag.putUUID("pair", row.pair.id);
            tag.put("female", saveFounder(row.pair.female));
            tag.put("male", saveFounder(row.pair.male));
            tag.put("starter", saveStarter(row.pair.starter));
            tag.putLong("pairedAt", row.pair.pairedAt);
            tag.putUUID("daughter", row.daughter);
            tag.putInt("plot", row.plot);
            tag.putString("state", row.state.name());
            tag.putLong("started", row.started);
            tag.putLong("last", row.last);
            tag.putLong("mask", row.dug);
            tag.putInt("f", row.femaleDigs);
            tag.putInt("m", row.maleDigs);
            tag.putLong("sealed", row.sealed);
            out.add(tag);
        });
        root.put("rows", out);
        return root;
    }

    public static Phase8Settlement read(CompoundTag raw, UUID arena, BlockPos origin, Set<UUID> parents, long now) {
        var out = new Phase8Settlement(arena, origin, parents);
        try {
            if (!out.checked(raw, now)) throw new IllegalArgumentException("Unknown settlement record.");
        } catch (IllegalArgumentException invalid) {
            out.rows.clear();
            out.unread = raw.copy();
        }
        return out;
    }

    private boolean checked(CompoundTag root, long now) {
        if (!root.getAllKeys().equals(ROOT) || !root.contains("format", Tag.TAG_INT) || root.getInt("format") != FORMAT
                || !root.hasUUID("arena") || !arena.equals(root.getUUID("arena")) || !root.contains("origin", Tag.TAG_LONG)
                || origin.asLong() != root.getLong("origin") || !root.contains("clock", Tag.TAG_LONG)
                || !(root.get("rows") instanceof ListTag source) || source.size() > MAX_ROWS) return false;
        clock = root.getLong("clock");
        if (clock < 0 || clock > now) return false;
        var daughters = new HashSet<UUID>();
        var busyPlots = new HashSet<Integer>();
        long maximumLast = 0;
        for (Tag raw : source) {
            if (!(raw instanceof CompoundTag tag) || !tag.getAllKeys().equals(ROW)
                    || !tag.hasUUID("pair") || !tag.hasUUID("daughter") || !tag.contains("female", Tag.TAG_COMPOUND)
                    || !tag.contains("male", Tag.TAG_COMPOUND) || !tag.contains("starter", Tag.TAG_COMPOUND)
                    || !tag.contains("pairedAt", Tag.TAG_LONG) || !tag.contains("plot", Tag.TAG_INT) || !tag.contains("state", Tag.TAG_STRING)
                    || !tag.contains("started", Tag.TAG_LONG) || !tag.contains("last", Tag.TAG_LONG)
                    || !tag.contains("mask", Tag.TAG_LONG) || !tag.contains("f", Tag.TAG_INT)
                    || !tag.contains("m", Tag.TAG_INT) || !tag.contains("sealed", Tag.TAG_LONG)) return false;
            var pair = new Pair(tag.getUUID("pair"), readFounder(tag.getCompound("female")),
                    readFounder(tag.getCompound("male")), readStarter(tag.getCompound("starter")), tag.getLong("pairedAt"));
            UUID daughter = tag.getUUID("daughter");
            var row = new Claim(pair, daughter, tag.getInt("plot"), State.valueOf(tag.getString("state")), tag.getLong("started"),
                    tag.getLong("last"), tag.getLong("mask"), tag.getInt("f"), tag.getInt("m"), tag.getLong("sealed"));
            if (row.plot < 0 || row.plot >= Phase8Arena.PLOTS || rows.containsKey(pair.id) || !inFamily(daughter)
                    || parents.contains(daughter) || daughter.equals(pair.female.member) || daughter.equals(pair.male.member)
                    || !daughters.add(daughter) || !validPair(pair, row.started) || row.started < 0
                    || row.started > Long.MAX_VALUE - LEASE || row.last < row.started || row.last > clock
                    || row.dug < 0 || (row.dug & ~geometry(row.plot).fullMask()) != 0
                    || !connectedMask(geometry(row.plot), row.dug)
                    || row.femaleDigs < 0 || row.maleDigs < 0 || row.femaleDigs > 63 || row.maleDigs > 63
                    || row.femaleDigs + row.maleDigs != Long.bitCount(row.dug)
                    || row.last - row.started < (long) (row.femaleDigs + row.maleDigs + (row.state.physicalSeal() ? 1 : 0)) * WORK_PERIOD
                    || row.state.physicalSeal() && (row.sealed > row.last
                        || row.sealed - row.started < (long) (row.femaleDigs + row.maleDigs + 1) * WORK_PERIOD
                        || row.state == State.SEALED && row.sealed != row.last
                        || row.dug != geometry(row.plot).fullMask() || row.femaleDigs == 0 || row.maleDigs == 0)
                    || !row.state.physicalSeal() && row.sealed != -1
                    || row.state.occupiesPlot() && (!busyPlots.add(row.plot)
                        || rows.values().stream().anyMatch(previous -> previous.state.occupiesPlot() && overlaps(previous.pair, pair))))
                return false;
            rows.put(pair.id, row);
            maximumLast = Math.max(maximumLast, row.last);
        }
        return maximumLast == clock;
    }

    private static CompoundTag saveFounder(Founder f) {
        var tag = new CompoundTag();
        tag.putUUID("natal", f.natal);
        tag.putUUID("member", f.member);
        return tag;
    }

    private static Founder readFounder(CompoundTag tag) {
        if (!tag.getAllKeys().equals(FOUNDER) || !tag.hasUUID("natal") || !tag.hasUUID("member"))
            throw new IllegalArgumentException("Malformed founder.");
        return new Founder(tag.getUUID("natal"), tag.getUUID("member"));
    }

    private static CompoundTag saveStarter(Starter s) {
        var tag = new CompoundTag();
        tag.putUUID("token", s.token);
        tag.putUUID("natal", s.natal);
        tag.putUUID("member", s.member);
        tag.putLong("source", s.source.asLong());
        tag.putLong("generation", s.generation);
        tag.putLong("tick", s.tick);
        tag.putLong("observedAt", s.observedAt);
        return tag;
    }

    private static Starter readStarter(CompoundTag tag) {
        if (!tag.getAllKeys().equals(STARTER) || !tag.hasUUID("token") || !tag.hasUUID("natal") || !tag.hasUUID("member")
                || !tag.contains("source", Tag.TAG_LONG) || !tag.contains("generation", Tag.TAG_LONG) || !tag.contains("tick", Tag.TAG_LONG) || !tag.contains("observedAt", Tag.TAG_LONG))
            throw new IllegalArgumentException("Malformed starter.");
        return new Starter(tag.getUUID("token"), tag.getUUID("natal"), tag.getUUID("member"),
                BlockPos.of(tag.getLong("source")), tag.getLong("generation"), tag.getLong("tick"), tag.getLong("observedAt"));
    }
}
