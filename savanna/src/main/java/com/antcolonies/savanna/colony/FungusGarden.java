package com.antcolonies.savanna.colony;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyHooks;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.sandbox.TermiteSandboxSession;
import java.util.UUID;
import com.antcolonies.colony.FoodStore;
import com.antcolonies.colony.NestLedger;
import com.antcolonies.colony.NurseFood;
import com.antcolonies.colony.Population;
import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.block.SeedPileBlock;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaItems;

import com.antcolonies.savanna.species.SavannaNumbers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The termites' fungus garden (species with a {@code garden} in their profile): the garden rooms round the royal
 * chamber, where the foragers' pieces are built into fungus comb ({@link FungusCombBlock}, one layer per piece, through
 * the food store: the profile's food pile is the comb). The fungus grows white nodules on the comb, and the nurses pick
 * them to feed the queen and the nymphs: for termites this is the nurses' food ({@link NurseFood}) instead of ant bread.
 * The comb ages like the real conveyor belt (the user's request, 2026-10-15; see {@link FungusCombBlock}): new forage
 * goes on top as a fresh layer, a fresh layer ripens, a nodule grows from a ripe layer and turns it old (the fungus
 * has used it up; before, a nodule used the layer up), a ripe layer also goes old by itself in time, the old workers
 * eat old layers from the bottom ({@link WorkerFood}), and an old layer nobody eats crumbles away. So one piece of
 * forage feeds twice: a nodule, then old comb. Nothing is counted here: the comb and the nodules are looked up in the
 * world (what the brain last saw is kept for while the colony is away).
 */
public class FungusGarden implements NurseFood, FoodStore.Processing {
    private final HarvestBeds harvest = new HarvestBeds();
    private boolean allSeenVerified;
    // If even the thinnest bed survives every pending debit, no tip can lose support.
    private int minimumLayers;

    @Override
    public boolean active() { return FoodCycle.active(colony); }

    @Override
    public boolean processing() { return FoodCycle.processing(colony); }

    @Override
    public boolean processor(AbstractAntEntity worker, boolean youngOnly) {
        return worker instanceof com.antcolonies.savanna.entity.TermiteWorkerEntity termite && termite.secondWorkerForm()
                && (!youngOnly || worker.getAgeTicks() < colony.profile().worker().nurseUntilTicks());
    }

    @Override
    public @Nullable FoodStore.ForagingSky privateForagingSky(ServerLevel level) {
        return Phase8Trial.active(colony) ? TermiteSandboxSession.currentFlightForagingSky(level, colony) : null;
    }

    @Override
    public boolean needsPhysicalFirstLayer(ServerLevel level) {
        var state = Phase8StarterGarden.status(level, colony);
        return state == Phase8StarterGarden.Status.DORMANT || state == Phase8StarterGarden.Status.HELD;
    }

    private boolean awaitingFirst(Level level) {
        return level instanceof ServerLevel server && needsPhysicalFirstLayer(server);
    }

    private boolean exactWorker(ServerLevel level, AbstractAntEntity worker) {
        return worker instanceof com.antcolonies.savanna.entity.TermiteWorkerEntity && worker.isAlive()
                && worker.level() == level && level.getEntity(worker.getUUID()) == worker
                && level.isPositionEntityTicking(worker.blockPosition()) && colony.getId().equals(worker.getColonyId());
    }

    @Override
    public boolean witnessedFirstCut(ServerLevel level, BlockPos plant, AbstractAntEntity cutter, UUID fragment) {
        var birth = Phase8StarterGarden.exactBirth(level, colony);
        var at = colony.getCenter();
        if (birth == null || colony.food().hasHadFood() || !exactWorker(level, cutter)
                || !LandReady.at(level, plant) || !colony.food().isFoodPlant(level.getBlockState(plant))
                || plant.distSqr(cutter.blockPosition()) > 4
                || Math.abs((long) plant.getX() - at.getX()) > 10 || Math.abs((long) plant.getZ() - at.getZ()) > 10
                || !TermiteSandboxSession.get(level).flightBoundsFor(birth.arena()).test(new net.minecraft.world.phys.AABB(plant))) return false;
        boolean accepted = FoodCycle.startGarden(colony, birth).sawCut(birth, fragment, cutter.getUUID(), plant, level.getGameTime());
        if (accepted) ColonyManager.get(level).markChanged();
        return accepted;
    }

    @Override
    public void transferFirstCut(ServerLevel level, UUID fragment, UUID from, UUID to) {
        var birth = Phase8StarterGarden.exactBirth(level, colony);
        var garden = FoodCycle.starterGarden(colony);
        if (birth != null && garden != null && garden.transferred(birth, fragment, from, to, level.getGameTime()))
            ColonyManager.get(level).markChanged();
    }

    @Override
    public boolean positivelyInvalidFirstCut(ServerLevel level, @Nullable UUID fragment, AbstractAntEntity holder) {
        var birth = Phase8StarterGarden.exactBirth(level, colony);
        if (birth == null || !exactWorker(level, holder)
                || Phase8StarterGarden.status(level, colony) != Phase8StarterGarden.Status.DORMANT) return false;
        var garden = FoodCycle.starterGarden(colony);
        return fragment == null || garden == null || garden.positivelyInvalidCut(birth, fragment, holder.getUUID(), level.getGameTime());
    }

    @Override
    public boolean consumedFirstCut(ServerLevel level, UUID fragment) {
        var birth = Phase8StarterGarden.exactBirth(level, colony);
        var garden = FoodCycle.starterGarden(colony);
        return birth != null && garden != null && garden.wasPacked(birth, fragment, level.getGameTime());
    }

    @Override
    public @Nullable FoodStore.FirstLayer beginFirstLayer(ServerLevel level, BlockPos bed, AbstractAntEntity packer,
                                                         UUID fragment, long chewedFor) {
        var birth = Phase8StarterGarden.exactBirth(level, colony);
        var garden = FoodCycle.starterGarden(colony);
        if (birth == null || garden == null || colony.food().hasHadFood() || colony.ledger().store() != 0
                || chewedFor < 20 || !exactWorker(level, packer) || !processor(packer, false)
                || bed.distSqr(packer.blockPosition()) > 2
                || !LandReady.at(level, bed) || !level.isPositionEntityTicking(bed)
                || !level.isEmptyBlock(bed) || !accessibleToNurse(level, bed)
                || !TermiteSandboxSession.get(level).flightBoundsFor(birth.arena()).test(new net.minecraft.world.phys.AABB(bed))) return null;
        var sites = colony.nest().getFoodStoreCells(level);
        if (!sites.contains(bed) || sites.stream().anyMatch(p -> !LandReady.at(level, p)
                || level.getBlockState(p).is(SavannaBlocks.FUNGUS_COMB.get()))) return null;
        long now = level.getGameTime();
        var permit = garden.launchPacking(birth, fragment, packer.getUUID(), bed, now);
        if (permit == null) return null;
        return (before, after) -> {
            if (!before.isAir() || !after.is(SavannaBlocks.FUNGUS_COMB.get())
                    || FungusCombBlock.layers(after) != 1 || level.getBlockState(bed) != after
                    || !exactWorker(level, packer) || !birth.equals(Phase8StarterGarden.exactBirth(level, colony))
                    || !garden.packed(birth, permit, level.getGameTime(), 0,
                        FungusCombBlock.fresh(after), after.getValue(FungusCombBlock.NODULES))) return false;
            ColonyManager.get(level).markChanged();
            var first = garden.firstComb(birth, now);
            SavannaMod.LOGGER.info("[p8-first-comb] t={} daughter={} starter={} fragment={} cut={} cutter={} major={} bed={} actual=0->1 edible=0",
                    now, colony.getId(), birth.starter(), fragment, first.plant(), first.cutter(), first.processor(), bed);
            return true;
        };
    }

    @Override
    public void layerChanged(BlockPos at, BlockState before, BlockState after, boolean cut) {
        allSeenVerified = false;
        harvest.layerChanged(at, before, after, cut);
        var first = FoodCycle.starterGarden(colony);
        if (first != null) first.changedStack(at, freshDepth(before), freshDepth(after), cut && before.isAir());
    }

    private static int freshDepth(BlockState state) {
        return state.is(SavannaBlocks.FUNGUS_COMB.get()) && FungusCombBlock.layers(state) == FungusCombBlock.fresh(state)
                && state.getValue(FungusCombBlock.NODULES) == 0 ? FungusCombBlock.layers(state) : 0;
    }

    /** Genuine cut receipts since this experiment began, never starter comb, corpses or loose forage. */
    public int harvestLayers() { return active() ? harvest.accepted() : 0; }

    /** Currently proved physical tips only; not an additional food balance. */
    public int harvestTips() { return active() ? harvest.verified() : 0; }

    /** A counted serving has no position. Certify it only if every available tip has the same proved origin. */
    @Override
    public boolean nextHarvested(ServerLevel level) {
        if (!active() || colony.ledger().nurseFood() > 0 || counted(level) == 0) return false;
        if (!colony.away().isHere(level)) {
            return allSeenVerified && seenNodules > 0 && seenNodules == harvest.verified() && !noSupportAway();
        }
        int total = 0;
        for (var bed : getCombs(level)) {
            var state = level.getBlockState(bed);
            int tips = state.getValue(FungusCombBlock.NODULES);
            if (tips != harvest.verifiedAt(bed, state)) return false;
            total += tips;
        }
        return total + colony.ledger().nurseFood() > 0;
    }

    @Override
    public void countedIn(boolean rich) {
        // An anonymous return may cancel a pending withdrawal without touching a block.
        if (active() && colony.ledger().nurseFood() < 0) harvest.countedWithdrawal();
        allSeenVerified = false;
    }

    @Override
    public boolean takeCounted(ServerLevel level, boolean wantRich) {
        // In a homogeneous pool the ledger reserves quantity and removeTip retires the mark
        // on settlement. A mixed pool cannot identify which tip was consumed.
        if (active() && !nextHarvested(level)) harvest.countedWithdrawal();
        return false; // no rich bread
    }

    private final Colony colony;
    /** How many nodules have grown since the colony was loaded (each used up a piece of comb). Not saved: for tests. */
    private int nodulesGrown;
    /**
     * What the garden looked like the last second it was loaded (for the brain while the colony is away, when no block
     * may be read): how many comb blocks, how many layers they have over their beds, how many nodules. Saved.
     */
    private int seenCombs;
    private int seenFresh;
    private int seenRipe;
    private int seenOld;
    private int seenNodules;
    /** How many old layers have crumbled away since the colony was loaded (out of the food count). Not saved: for tests. */
    private int layersCrumbled;
    /** How many nodules went with a comb block that was used up, since the colony was loaded. Not saved: for tests. */
    private int nodulesLost;
    /** Tests only: how many times faster the comb ripens, goes old and crumbles. Not saved. */
    private float ageingSpeedForTests = 1.0F;

    /** The colony whose garden this is. */
    /** " | gardens 2 dug (planned 6), comb 14 layers on 5 blocks, nodules 3, mushrooms ..." for the colony list. */
    public String describe(Level level) {
        java.util.Set<BlockPos> cells = new java.util.HashSet<>(colony.nest().getGardenCells(level));
        long dug = colony.nest().getGardens(level).stream().filter(garden -> cells.containsAll(garden.room())).count();
        return " | gardens " + dug + " dug (planned " + colony.nest().getGardens(level).size() + "), comb "
                + countCombLayers(level) + " layers on " + getCombs(level).size() + " blocks, nodules "
                + available(level) + describeMushrooms(level);
    }

    /** ", mushrooms after rain: 2 (last rain 2 came up)" or ", no mushrooms yet (comb 5 of 8 layers)". */
    private String describeMushrooms(Level level) {
        Mushrooms mushrooms = colony.part(SavannaParts.MUSHROOMS).orElse(null);
        if (mushrooms == null) {
            return "";
        }
        int wanted = mushrooms.wanted(level);
        int last = mushrooms.getLastFlush();
        String lastRain = last < 0 ? "" : " (last rain " + last + " came up)";
        if (wanted == 0) {
            return ", no mushrooms yet (comb " + countCombLayers(level) + " of "
                    + colony.profile().section(SavannaNumbers.GARDEN).get().mushroomCombLayers() + " layers)" + lastRain;
        }
        return ", mushrooms after rain: " + wanted + lastRain;
    }

    Colony colony() {
        return colony;
    }

    FungusGarden(Colony colony) {
        this.colony = colony;
    }

    /**
     * Step 9c, moved from {@link NestLedger}: the layers that ripened and went old while away, put on combs out of every
     * player's sight, at most {@code most} of each; a kind no comb is left to take is dropped.
     */
    ColonyHooks.Ages age(ServerLevel level, List<net.minecraft.world.phys.Vec3> eyes, ColonyHooks.Ages owed, int most) {
        int ripened = owed.ripened();
        int aged = owed.aged();
        boolean changed = false;
        List<BlockPos> combs = getCombs(level);
        for (int tries = 0; ripened > 0 && tries < most; tries++) {
            BlockPos spot = pickToAge(level, combs, eyes, state -> FungusCombBlock.fresh(state) > 0);
            if (spot == null) {
                ripened = combs.stream().anyMatch(pos -> level.getBlockState(pos).getBlock() instanceof FungusCombBlock && FungusCombBlock.fresh(level.getBlockState(pos)) > 0) ? ripened : 0;
                break;
            }
            level.setBlock(spot, FungusCombBlock.ripenOne(level.getBlockState(spot)), 3);
            ripened--;
            changed = true;
        }
        for (int tries = 0; aged > 0 && tries < most; tries++) {
            BlockPos spot = pickToAge(level, combs, eyes, state -> FungusCombBlock.ripe(state) > 0);
            if (spot == null) {
                aged = combs.stream().anyMatch(pos -> level.getBlockState(pos).getBlock() instanceof FungusCombBlock && FungusCombBlock.ripe(level.getBlockState(pos)) > 0) ? aged : 0;
                break;
            }
            var before = level.getBlockState(spot);
            var after = FungusCombBlock.ageOne(before);
            level.setBlock(spot, after, 3);
            if (active()) harvest.age(spot, before, after, 1, false);
            aged--;
            changed = true;
        }
        return new ColonyHooks.Ages(ripened, aged, changed);
    }

    /** A comb out of every player's sight whose state passes {@code test}, or null. */
    @Nullable
    private BlockPos pickToAge(ServerLevel level, List<BlockPos> combs, List<net.minecraft.world.phys.Vec3> eyes,
            java.util.function.Predicate<BlockState> test) {
        List<BlockPos> fits = new ArrayList<>();
        for (BlockPos pos : combs) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof FungusCombBlock && test.test(state)
                    && Population.outOfSight(level, net.minecraft.world.phys.Vec3.atCenterOf(pos), eyes)) {
                fits.add(pos);
            }
        }
        return fits.isEmpty() ? null : fits.get(colony.random().nextInt(fits.size()));
    }

    private List<BlockPos> gardenFloor(Level level) {
        return colony.nest().phase6Cathedral() ? colony.nest().phase6StructuralGardenCells(level)
                : colony.nest().getGardenCells(level);
    }

    /** Phase 8B starter provenance. A proof reads one established owned bed; no food is used or created. */
    boolean hasLineageStarterSource(ServerLevel level, BlockPos bed) {
        if (!Phase8Trial.active(colony) || !active() || !level.isPositionEntityTicking(bed)
                || !gardenFloor(level).contains(bed) || !accessibleToNurse(level, bed)) return false;
        var state = level.getBlockState(bed);
        return state.is(SavannaBlocks.FUNGUS_COMB.get()) && state.getFluidState().isEmpty()
                && state.getValue(FungusCombBlock.NODULES) > 0 && harvest.verifiedAt(bed, state) > 0;
    }

    /** The fungus comb blocks in the dug-out garden rooms. */
    public List<BlockPos> getCombs(Level level) {
        List<BlockPos> combs = new ArrayList<>();
        for (BlockPos pos : gardenFloor(level)) {
            if ((!colony.nest().phase6Cathedral() || com.antcolonies.colony.LandReady.at(level, pos))
                    && level.getBlockState(pos).is(SavannaBlocks.FUNGUS_COMB.get())) {
                combs.add(pos);
            }
        }
        return combs;
    }

    /**
     * The garden's comb as the colony ends, perhaps away (review R5-24, R5-50): in land not loaded nothing is read (it
     * would load that land on the spot); every garden cell there is handed on, to be read when it loads.
     */
    public List<BlockPos> combsAtEnd(Level level) {
        List<BlockPos> combs = new ArrayList<>();
        for (BlockPos pos : gardenFloor(level)) {
            if (!com.antcolonies.colony.LandReady.at(level, pos) || level.getBlockState(pos).is(SavannaBlocks.FUNGUS_COMB.get())) {
                combs.add(pos);
            }
        }
        return combs;
    }

    /** How many layers of comb there are in all the gardens. */
    public int countCombLayers(Level level) {
        int layers = 0;
        for (BlockPos pos : getCombs(level)) {
            layers += level.getBlockState(pos).getValue(SeedPileBlock.LAYERS);
        }
        return layers;
    }

    /**
     * The fungus grows and the comb ages, called once a second (by the queen). On every comb block: each fresh layer
     * ripens about once every {@code ripenTicks}; with a ripe layer and room for another nodule, a nodule sprouts about
     * once every {@code noduleTicks} and that ripe layer goes old; each other ripe layer goes old by itself about once
     * every {@code oldTicks}; and the bottom old layer crumbles away about once every {@code crumbleTicks} (taken out of
     * the food count). Not under an egg or a nymph lying on the comb (it would sink). A layer goes at most one step a
     * second (only the layers that were ripe when the second began can go old, only those that were old can crumble):
     * each stage takes time, so no layer ripens, goes old and crumbles all at once (docs/BUGS.md 27). Returns true if
     * anything changed.
     */
    public boolean grow(ServerLevel level) {
        if (awaitingFirst(level)) return false;
        SavannaNumbers.GardenNumbers numbers = colony.profile().section(SavannaNumbers.GARDEN).orElse(null);
        if (numbers == null) {
            return false;
        }
        boolean tracking = active();
        boolean pendingRemoval = supportUnsettled();
        if (tracking) harvest.checkSupports(level);
        RandomSource random = colony.random();
        float chance = chancePerSecond(numbers);
        float ripen = Math.min(1.0F, ageingSpeedForTests * 20.0F / Math.max(20, numbers.ripenTicks()));
        float age = Math.min(1.0F, ageingSpeedForTests * 20.0F / Math.max(20, numbers.oldTicks()));
        float crumble = Math.min(1.0F, ageingSpeedForTests * 20.0F / Math.max(20, numbers.crumbleTicks()));
        java.util.Set<BlockPos> young = colony.brood().getBroodCells(level);
        boolean changed = false;
        int combs = 0;
        int fresh = 0;
        int ripe = 0;
        int old = 0;
        int shallowest = FungusCombBlock.MAX_COMB_LAYERS;
        int allNodules = 0;
        int verified = 0;
        for (BlockPos pos : getCombs(level)) {
            BlockState state = level.getBlockState(pos);
            if (!state.is(SavannaBlocks.FUNGUS_COMB.get())) {
                continue; // gone since the list was made: a comb whose floor crumbled away earlier this second fell with it (docs/BUGS.md 71)
            }
            BlockState was = state;
            int ripeBefore = FungusCombBlock.ripe(state);
            int oldBefore = FungusCombBlock.old(state);
            for (int i = FungusCombBlock.fresh(state); i > 0; i--) {
                if (random.nextFloat() < ripen) {
                    state = FungusCombBlock.ripenOne(state);
                    level.sendParticles(ParticleTypes.WHITE_ASH, pos.getX() + 0.5, pos.getY() + FungusCombBlock.topOf(state), pos.getZ() + 0.5,
                            2, 0.3, 0.02, 0.3, 0.0); // fine white fungus threads spreading through it
                }
            }
            int nodules = state.getValue(FungusCombBlock.NODULES);
            if (ripeBefore > 0 && nodules < FungusCombBlock.MAX_NODULES && random.nextFloat() < chance) {
                state = FungusCombBlock.ageOne(state).setValue(FungusCombBlock.NODULES, nodules + 1);
                ripeBefore--;
                nodulesGrown++;
                level.sendParticles(ParticleTypes.WHITE_ASH, pos.getX() + 0.5, pos.getY() + FungusCombBlock.topOf(state), pos.getZ() + 0.5,
                        4, 0.25, 0.05, 0.25, 0.0);
            }
            for (int i = ripeBefore; i > 0; i--) {
                if (random.nextFloat() < age) {
                    state = FungusCombBlock.ageOne(state);
                }
            }
            int aged = FungusCombBlock.old(state) - oldBefore;
            nodules = state.getValue(FungusCombBlock.NODULES);
            for (int i = oldBefore; i > 0 && !pendingRemoval && !young.contains(pos); i--) {
                if (random.nextFloat() < crumble) {
                    BlockState less = FungusCombBlock.withoutBottomLayer(state);
                    colony.food().used(1);
                    layersCrumbled++;
                    level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, state),
                            pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5, 3, 0.3, 0.02, 0.3, 0.0);
                    if (less == null) {
                        state = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                        break;
                    }
                    state = less;
                }
            }
            if (state != was) {
                level.setBlock(pos, state, 3);
                var first = FoodCycle.starterGarden(colony);
                if (first != null && state.is(SavannaBlocks.FUNGUS_COMB.get()) && level.getBlockState(pos) == state) {
                    var birth = Phase8StarterGarden.exactBirth(level, colony);
                    if (birth != null && tracking && harvest.bottomFromCut(pos, was) && freshDepth(was) > 0
                            && FungusCombBlock.old(state) == 0 && state.getValue(FungusCombBlock.NODULES) == 0
                            && first.sawThreads(birth, pos, level.getGameTime(), FungusCombBlock.fresh(was),
                            FungusCombBlock.ripe(state), FungusCombBlock.layers(state))) {
                        ColonyManager.get(level).markChanged();
                        SavannaMod.LOGGER.info("[p8-first-threads] t={} daughter={} starter={} actual first-bed pale threads at {} depth={} ripe={} bottomFromCut=true",
                                level.getGameTime(), colony.getId(), birth.starter(), pos, FungusCombBlock.layers(was),
                                FungusCombBlock.ripe(state));
                    }
                }
                if (tracking) harvest.age(pos, was, state, aged, nodules > was.getValue(FungusCombBlock.NODULES));
                if (state.isAir()) {
                    loseNodules(nodules);
                }
                changed = true;
            }
            if (state.is(SavannaBlocks.FUNGUS_COMB.get())) {
                combs++;
                fresh += FungusCombBlock.fresh(state);
                ripe += FungusCombBlock.ripe(state);
                old += FungusCombBlock.old(state);
                allNodules += state.getValue(FungusCombBlock.NODULES);
                shallowest = Math.min(shallowest, FungusCombBlock.layers(state));
                if (tracking) verified += harvest.verifiedAt(pos, state);
            }
        }
        minimumLayers = combs == 0 ? 0 : shallowest;
        seenCombs = combs;
        seenFresh = fresh;
        seenRipe = ripe;
        seenOld = old;
        seenNodules = allNodules;
        allSeenVerified = verified > 0 && verified == allNodules;
        return changed;
    }

    /**
     * A comb block is gone (its last layer eaten or crumbled away) with {@code nodules} still on it: they go with it, as
     * on a real comb eaten away (the user's decision, 2026-10-15; docs/BUGS.md 26). The brain counts the nodules in
     * the world, so its count simply has these fewer; they are only counted here, for tests.
     */
    void loseNodules(int nodules) {
        nodulesLost += nodules;
    }

    /** Tests only: the comb ripens, goes old and crumbles this many times faster (here and while away). */
    public void setAgeingSpeedForTests(float speed) {
        ageingSpeedForTests = speed;
    }

    /** How many times faster than the profile says the comb ages (1 except in tests). */
    float ageingSpeed() {
        return ageingSpeedForTests;
    }

    /** A nodule grew while the colony was away ({@link NestLife}): counted with the ones grown here (for tests). */
    void grewAway() {
        // GardenAway posts the new, unattributed tip before calling us.
        if (active() && colony.ledger().nurseFood() <= 0) harvest.countedWithdrawal();
        allSeenVerified = false;
        nodulesGrown++;
    }

    /** The chance each second that a comb block with room for it grows a nodule. */
    static float chancePerSecond(SavannaNumbers.GardenNumbers numbers) {
        return 20.0F / Math.max(20, numbers.noduleTicks());
    }

    /**
     * The comb counted as it lies, nothing changed (what {@link #grow} counts each second while here): as the colony goes
     * away far before it was ever here, as a colony new land put in far from every player does (docs/BUGS.md 146).
     */
    boolean look(ServerLevel level) {
        boolean tracking = active();
        if (tracking) harvest.checkSupports(level);
        int combs = 0;
        int fresh = 0;
        int ripe = 0;
        int old = 0;
        int shallowest = FungusCombBlock.MAX_COMB_LAYERS;
        int allNodules = 0;
        int verified = 0;
        for (BlockPos pos : getCombs(level)) {
            BlockState state = level.getBlockState(pos);
            if (state.is(SavannaBlocks.FUNGUS_COMB.get())) {
                combs++;
                fresh += FungusCombBlock.fresh(state);
                ripe += FungusCombBlock.ripe(state);
                old += FungusCombBlock.old(state);
                allNodules += state.getValue(FungusCombBlock.NODULES);
                shallowest = Math.min(shallowest, FungusCombBlock.layers(state));
                if (tracking) verified += harvest.verifiedAt(pos, state);
            }
        }
        minimumLayers = combs == 0 ? 0 : shallowest;
        seenCombs = combs;
        seenFresh = fresh;
        seenRipe = ripe;
        seenOld = old;
        seenNodules = allNodules;
        allSeenVerified = verified > 0 && verified == allNodules;
        return false;
    }

    /** How many comb blocks the garden had the last second it was loaded. */
    int seenCombs() {
        return seenCombs;
    }

    /**
     * How many comb blocks the garden has as far as the brain knows: those last seen, and at least as many as the layers
     * it knows of need (R5-2: forage laid while away is comb too; a pair put down and left, with no comb block seen yet,
     * never grew a nodule away).
     */
    int combsKnown() {
        int layers = freshKnown() + ripeKnown() + oldKnown();
        return Math.max(seenCombs, (layers + FungusCombBlock.MAX_COMB_LAYERS - 1) / FungusCombBlock.MAX_COMB_LAYERS);
    }

    /**
     * What the brain knows of the comb's ages: what it saw the last second the garden was loaded, with what the counts
     * have changed since and the blocks have not caught up with ({@link NestLedger}: layers added on top are fresh,
     * layers taken off the bottom old; layers ripened and gone old). Every layer put on and every layer taken off
     * counts, also those that cancel in what the blocks are owed (R5-2).
     */
    public int freshKnown() {
        NestLedger ledger = colony.ledger();
        return Math.max(0, seenFresh + ledger.storePutOn() - ledger.ripened());
    }

    public int ripeKnown() {
        NestLedger ledger = colony.ledger();
        return Math.max(0, seenRipe + ledger.ripened() - ledger.aged());
    }

    public int oldKnown() {
        NestLedger ledger = colony.ledger();
        return Math.max(0, seenOld + ledger.aged() - ledger.storeTakenOff());
    }

    /** The nodules on the comb as far as the brain knows: in the world while the nest is loaded, as last seen while away, with what the ledger still owes the world. */
    @Override
    public int counted(ServerLevel level) {
        if (awaitingFirst(level)) return 0;
        boolean here = colony.away().isHere(level);
        if (colony.nest().phase6Cathedral() && (!here || colony.nest().phase6HasStrandedComb(level))) {
            // No address in the counted meal ledger: do not let abstract care spend an isolated bed's tips.
            return 0;
        }
        if (unsafeSupport(level, here) || !here && noSupportAway()) return 0;
        int nodules = here ? available(level) : seenNodules();
        return Math.max(0, nodules + colony.ledger().nurseFood());
    }

    /** A pending bottom removal has no bed address until reconciliation. Hold, do not discard, disputed tips. */
    private boolean unsafeSupport(Level level, boolean here) {
        if (!supportUnsettled()) return false;
        int owed = colony.ledger().storeTakenOff();
        if (!here) return minimumLayers <= owed;
        var beds = getCombs(level);
        return beds.isEmpty() || beds.stream().anyMatch(p -> FungusCombBlock.layers(level.getBlockState(p)) <= owed);
    }

    private boolean supportUnsettled() {
        return active() && colony.ledger().storeTakenOff() > 0;
    }

    /** No per-bed information while away: only the loss of the very last layer proves every tip is gone. */
    private boolean noSupportAway() {
        return active() && colony.food().getFood() == 0 && freshKnown() == 0 && ripeKnown() == 0 && oldKnown() == 0;
    }

    boolean clearUnsupportedAway() {
        if (!noSupportAway()) return false;
        int left = seenNodules + colony.ledger().nurseFood();
        if (left <= 0) return false;
        colony.ledger().addNurseFood(-left);
        harvest.countedWithdrawal();
        loseNodules(left);
        return true;
    }

    @Override
    public ItemStack piece() {
        return new ItemStack(SavannaItems.FUNGUS_NODULE.get());
    }

    /** How many nodules there were the last second the garden was loaded. */
    int seenNodules() {
        return seenNodules;
    }

    /** Tests only: a sample in every saved number (the save and load check, {@code AwayKit.everyPartSavesAndLoads}). */
    public void fillForTests(ServerLevel level) {
        seenCombs = 3;
        seenFresh = 2;
        seenRipe = 1;
        seenOld = 1;
        seenNodules = 4;
    }

    void save(net.minecraft.nbt.CompoundTag tag) {
        net.minecraft.nbt.CompoundTag seen = new net.minecraft.nbt.CompoundTag();
        seen.putInt("combs", seenCombs);
        seen.putInt("fresh", seenFresh);
        seen.putInt("ripe", seenRipe);
        seen.putInt("old", seenOld);
        seen.putInt("nodules", seenNodules);
        if (active()) {
            seen.putInt("minimumLayers", minimumLayers);
            harvest.save(seen);
            if (allSeenVerified) seen.putBoolean("allTipsVerified", true);
        }
        tag.put("gardenSeen", seen);
    }

    void load(net.minecraft.nbt.CompoundTag tag) {
        net.minecraft.nbt.CompoundTag seen = tag.getCompound("gardenSeen");
        seenCombs = seen.getInt("combs");
        seenFresh = seen.getInt("fresh");
        seenRipe = seen.contains("ripe") ? seen.getInt("ripe") : seen.getInt("spare"); // (older saves: the layers over the beds)
        seenOld = seen.getInt("old");
        seenNodules = seen.getInt("nodules");
        minimumLayers = seen.contains("minimumLayers") ? seen.getInt("minimumLayers")
                : seenCombs == 1 ? seenFresh + seenRipe + seenOld : 0;
        harvest.load(seen, tag.contains("foodCycleTrial"));
        allSeenVerified = seen.getBoolean("allTipsVerified");
    }

    /** How many old layers have crumbled away since the colony was loaded (for tests). */
    public int getLayersCrumbled() {
        return layersCrumbled;
    }

    /** How many nodules went with used-up comb blocks since the colony was loaded (for tests). */
    public int getNodulesLost() {
        return nodulesLost;
    }

    /** How many nodules have grown since the colony was loaded, here or away (for tests: each turned a ripe layer old). */
    public int getNodulesGrown() {
        return nodulesGrown;
    }

    // ---- the nurses' food: fungus nodules on the comb ----

    @Override
    public int available(Level level) {
        if (awaitingFirst(level)) return 0;
        int nodules = 0;
        for (BlockPos pos : getCombs(level)) {
            nodules += level.getBlockState(pos).getValue(FungusCombBlock.NODULES);
        }
        return nodules;
    }

    private boolean accessibleToNurse(Level level, BlockPos spot) {
        return !colony.nest().phase6Cathedral() || colony.nest().phase6ReachableFloor(level).contains(spot);
    }

    @Override
    @Nullable
    public BlockPos findFood(Level level, RandomSource random) {
        if (awaitingFirst(level)) return null;
        List<BlockPos> withNodules = new ArrayList<>();
        for (BlockPos pos : getCombs(level)) {
            if (accessibleToNurse(level, pos) && level.getBlockState(pos).getValue(FungusCombBlock.NODULES) > 0) {
                withNodules.add(pos);
            }
        }
        return withNodules.isEmpty() ? null : withNodules.get(random.nextInt(withNodules.size()));
    }

    @Override
    public ItemStack takeFoodAt(Level level, BlockPos spot, boolean wantRich) {
        if (colony.nest().phase6Cathedral() && !colony.nest().phase6RouteStillClear(level, spot)) return ItemStack.EMPTY;
        // The count pays first, its block follows out of sight. Do not sell that visible tip twice.
        int debt = colony.ledger().nurseFood();
        if (debt < 0 && colony.nest().phase6HasStrandedComb(level)) return ItemStack.EMPTY;
        if (unsafeSupport(level, true) || active() && debt < 0 && available(level) + debt <= 0) return ItemStack.EMPTY;
        return removeTip(level, spot);
    }

    private ItemStack removeTip(Level level, BlockPos spot) {
        if (awaitingFirst(level)) return ItemStack.EMPTY;
        BlockState state = level.getBlockState(spot);
        if (!state.is(SavannaBlocks.FUNGUS_COMB.get()) || state.getValue(FungusCombBlock.NODULES) == 0) {
            return ItemStack.EMPTY;
        }
        var after = state.setValue(FungusCombBlock.NODULES, state.getValue(FungusCombBlock.NODULES) - 1);
        if (!level.setBlock(spot, after, 3)) return ItemStack.EMPTY;
        allSeenVerified = false;
        ItemStack piece = piece();
        if (active() && harvest.withdraw(spot, state, after)) {
            CustomData.update(DataComponents.CUSTOM_DATA, piece, tag -> tag.putBoolean("antcolonies:harvested_tip", true));
        }
        return piece;
    }

    @Override
    @Nullable
    public BlockPos pickReturnSpot(Level level, RandomSource random) {
        List<BlockPos> room = new ArrayList<>();
        for (BlockPos pos : getCombs(level)) {
            if (accessibleToNurse(level, pos) && level.getBlockState(pos).getValue(FungusCombBlock.NODULES) < FungusCombBlock.MAX_NODULES) {
                room.add(pos);
            }
        }
        return room.isEmpty() ? null : room.get(random.nextInt(room.size()));
    }

    @Override
    public boolean putBack(Level level, BlockPos spot, boolean rich) {
        return putBack(level, spot, rich, ItemStack.EMPTY);
    }

    @Override
    public boolean putBack(Level level, BlockPos spot, boolean rich, ItemStack piece) {
        if (colony.nest().phase6Cathedral() && !colony.nest().phase6RouteStillClear(level, spot)) return false;
        return restoreTip(level, spot, piece);
    }

    private boolean restoreTip(Level level, BlockPos spot, ItemStack piece) {
        if (awaitingFirst(level)) return false;
        BlockState state = level.getBlockState(spot);
        if (!state.is(SavannaBlocks.FUNGUS_COMB.get()) || state.getValue(FungusCombBlock.NODULES) >= FungusCombBlock.MAX_NODULES) {
            return false;
        }
        var after = state.setValue(FungusCombBlock.NODULES, state.getValue(FungusCombBlock.NODULES) + 1);
        if (!level.setBlock(spot, after, 3)) return false;
        allSeenVerified = false;
        if (active()) harvest.returned(spot, state, after, piece.is(SavannaItems.FUNGUS_NODULE.get()) && NurseFood.harvested(piece));
        return true;
    }

    @Override
    public boolean addPieceAt(Level level, BlockPos spot) {
        return putBack(level, spot, false);
    }

    @Override
    public boolean removePieceAt(Level level, BlockPos spot) {
        // Reconcile a purchase already made by the numbers, not a second purchase.
        return !removeTip(level, spot).isEmpty();
    }

    @Override
    public void forget(int pieces) {
        // nodules are not counted: nothing to take out of a count
    }

    @Override
    public boolean putDownWhereItStands(Level level, AbstractAntEntity ant) {
        // Onto the comb it stands on, if that has room; otherwise the nodule is lost (it is only a little fungus).
        BlockPos here = ant.blockPosition();
        ItemStack piece = ant.getCarriedSeed();
        if (colony.nest().phase6Cathedral()) {
            // No journey is implied: this insect physically stands in the blocked room with its nodule.
            if (ant.level() == level && colony.getId().equals(ant.getColonyId())
                    && piece.is(SavannaItems.FUNGUS_NODULE.get()) && piece.getCount() == 1
                    && com.antcolonies.colony.LandReady.at(level, here)
                    && colony.nest().phase6StructuralGardenCells(level).contains(here) && restoreTip(level, here, piece)) {
                if (level instanceof ServerLevel server) com.antcolonies.colony.ColonyManager.get(server).markChanged();
                return true;
            }
        } else if (putBack(level, here, false, piece)) {
            return true;
        }
        SavannaMod.LOGGER.info("[garden] termite {} could take its nodule nowhere and lost it at {}", ant.getId(), ant.blockPosition().toShortString());
        return false;
    }
}
