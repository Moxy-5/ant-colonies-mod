package com.antcolonies.savanna.sandbox;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

import com.antcolonies.colony.Brood.Commitment;
import com.antcolonies.colony.Brood.WorkerPath;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.NurseFood;
import com.antcolonies.entity.AntEggEntity;
import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase8DaughterBinding;
import com.antcolonies.savanna.colony.Phase8StarterGarden;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8DaughterBroodTests {
    private Phase8DaughterBroodTests() {}

    public record FirstClutch(Colony child, Phase8Settlement.Seal seal, Set<UUID> originalYoung,
                              List<UUID> minors, List<UUID> majors, long completedAt) {}

    @GameTest(template = "arena", batch = "phase8_daughter_clutch", timeoutTicks = 43000, skyAccess = true)
    public static void phase8DaughterFirstClutchNative(GameTestHelper h) {
        Phase8LiveBindingFixture.startWithPublished(h, proof -> {
            withdrawAuthoredPlants(h.getLevel(), proof.seal());
            return founding(h, proof, true, true, clutch -> { h.succeed(); return null; });
        });
    }

    /** Controlled crop availability and prepared grounded parents; actual first garden/nurse/next worker unassisted. */
    @GameTest(template = "arena", batch = "phase8_daughter_paid", timeoutTicks = 115000, skyAccess = true)
    public static void phase8DaughterGardenFeedsNextWorker(GameTestHelper h) {
        var level = h.getLevel();
        Phase8LiveBindingFixture.startWithPublished(h, proof -> {
            var crops = withdrawAuthoredPlants(level, proof.seal());
            h.assertTrue(!crops.isEmpty(), "No actual authored dry tufts for plant-only control");
            return awaitFoundingSurvival(h, proof, clutch -> {
                crops.forEach((p, state) -> {
                    h.assertTrue(level.isEmptyBlock(p) && level.setBlockAndUpdate(p, state), "failed to restore exact real dry tuft at " + p);
                });
                SavannaMod.LOGGER.info("[p8-daughter-paid] t={} daughter={} exactly restored authored crop cells={}",
                        level.getGameTime(), clutch.child().getId(), crops.keySet());
                return followGardenFedAdult(h, clutch, level.getGameTime() + 85000, paid -> h.succeed());
            });
        });
    }

    private static Map<BlockPos, BlockState> withdrawAuthoredPlants(ServerLevel level, Phase8Settlement.Seal seal) {
        var host = TermiteSandboxSession.get(level).activeFlight();
        var crops = new LinkedHashMap<BlockPos, BlockState>();
        for (var p : host.foundingPlants(seal.plot())) {
            var state = level.getBlockState(p);
            if (state.is(SavannaBlocks.DRY_GRASS.get()) && level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState())) {
                crops.put(p, state);
            }
        }
        return crops;
    }

    /** Another controlled test can start actual plant work once the native zero-stock first generation exists. */
    public static Runnable awaitFoundingSurvival(GameTestHelper h, Phase8LiveBindingFixture.Published proof,
                                                  Function<FirstClutch, Runnable> afterClutch) {
        return founding(h, proof, false, true, afterClutch);
    }

    /** Passive same-arena follow-up: no actor veto, crop staging, chunk tickets, or changes to native work. */
    static Runnable observeFounding(GameTestHelper h, Phase8LiveBindingFixture.Published proof,
                                    Function<FirstClutch, Runnable> afterClutch) {
        return founding(h, proof, false, false, afterClutch);
    }

    private static Runnable founding(GameTestHelper h, Phase8LiveBindingFixture.Published proof, boolean vetoFirstAdult, boolean keepChunks,
                                      Function<FirstClutch, Runnable> afterClutch) {
        var level = h.getLevel();
        var child = proof.child();
        var seal = proof.seal();
        var start = starting(h, proof);
        if (vetoFirstAdult) rejectAliasedYoungReadbacks(h, child);
        Runnable release = keepChunks ? keepNurseryTicking(level, child) : () -> {};
        return new Runnable() {
            final Map<UUID, Commitment> firstYoung = new LinkedHashMap<>();
            final Map<UUID, AntLarvaEntity> followed = new LinkedHashMap<>();
            final Map<UUID, CompoundTag> genuinePartialYoung = new LinkedHashMap<>();
            final Map<UUID, UUID> grown = new LinkedHashMap<>();
            record Refusal(AntLarvaEntity young, Commitment identity, int fed, int actualWorkers,
                           TermiteWorkerEntity staged, boolean killed) {}
            Refusal pendingRefusal;
            CompoundTag olderLarva;
            UUID olderMember;
            AntLarvaEntity stale;
            TermiteWorkerEntity newerAdult;
            Vec3 adultHome;
            boolean adultWasPaused;
            long afterStale = -1;
            FirstClutch completedClutch;
            int laid;
            Runnable next;
            boolean complete, listened, vetoVerified, killVerified;

            final Consumer<EntityJoinLevelEvent> veto = event -> {
                if (event.getLevel() != level || !(event.getEntity() instanceof TermiteWorkerEntity worker)
                        || worker.getGrownUpAt() != level.getGameTime() || pendingRefusal != null || killVerified
                        || !child.nestArea().contains(worker.position())) return;
                int existing = child.getCount(Caste.WORKER);
                if (vetoVerified && existing < 1) return; // a staged death must challenge a positive existing population
                var candidates = child.brood().getLarvae(level).stream()
                        .filter(y -> y.isFull() && y.distanceToSqr(worker) < 1.0e-8 && y.commitment() != null
                                && worker.secondWorkerForm() == (y.commitment().path() == WorkerPath.MALE_SECOND)
                                && firstYoung.containsKey(y.commitment().id())).toList();
                if (candidates.size() != 1) return;
                var exact = candidates.getFirst();
                h.assertTrue(worker.getColonyId() == null && level.getEntity(worker.getUUID()) == null,
                        "unregistered native stage already had an authoritative or foreign colony owner");
                pendingRefusal = new Refusal(exact, exact.commitment(), exact.getFed(), existing, worker, vetoVerified);
                if (!vetoVerified) event.setCanceled(true);
                else h.assertTrue(worker.hurt(level.damageSources().genericKill(), Float.MAX_VALUE) && !worker.isAlive(),
                        "could not apply actual lethal damage during native unregistered join callback");
            };

            @Override public void run() {
                if (complete) { if (next != null) next.run(); return; }
                long now = level.getGameTime();
                try {
                    if (stale != null) {
                        h.assertTrue(stale.isAlive() && !child.brood().uniqueLineageYoung(level, stale.commitment())
                                && child.getCount(Caste.WORKER) == 5 && level.getEntity(newerAdult.getUUID()) == newerAdult,
                                "old body gained ownership or duplicated its positive native worker across a live tick");
                        if (now < afterStale) return;
                        SavannaMod.LOGGER.info("[p8-daughter-clutch] t={} stale older loaded larva={} stable={} withheld 30 ticks; native adult={} across chunk, original worker count=5",
                                now, stale.getUUID(), stale.commitment().id(), newerAdult.getUUID());
                        verifyDurableMoltWithMissingAdult(now);
                        stale.discard(); // only the deliberately introduced older checkpoint copy
                        finish(completedClutch);
                        return;
                    }
                    h.assertTrue(now - start.at() < 15000, "native daughter's founding did not finish: " + laid + " eggs, "
                            + child.getCount(Caste.WORKER) + " adults, " + child.brood().countBrood(level) + " young");
                    if (vetoFirstAdult && !listened && !killVerified) {
                        NeoForge.EVENT_BUS.addListener(veto);
                        listened = true;
                    }
                    if (pendingRefusal != null) {
                        var refused = pendingRefusal;
                        var young = refused.young();
                        h.assertTrue(level.getEntity(young.getUUID()) == young && young.isAlive() && young.isFull()
                                && young.getFed() == refused.fed() && refused.identity().equals(young.commitment())
                                && child.getCount(Caste.WORKER) == refused.actualWorkers()
                                && level.getEntity(refused.staged().getUUID()) == null,
                                "declined stage published a ghost worker, changed live headcount, or spent the original larva");
                        if (refused.killed()) { killVerified = true; detach(); }
                        else {
                            vetoVerified = true;
                            olderMember = refused.identity().id();
                            olderLarva = young.saveWithoutId(new CompoundTag());
                        }
                        pendingRefusal = null;
                        SavannaMod.LOGGER.info("[p8-daughter-clutch] t={} adult-{} original={} portions={} workersUnchanged={}",
                                now, refused.killed() ? "killed-before-ownership" : "veto", refused.identity(), refused.fed(), refused.actualWorkers());
                    }
                    int laidNow = child.queenCare().getEggsLaid();
                    h.assertTrue(laidNow <= 5, "a sixth egg appeared before the first daughter clutch and real garden");
                    if (laidNow != laid) {
                        var shot = census(h, proof);
                        h.assertTrue(laidNow == laid + 1 && !shot.rescueStarted() && shot.harvestedBroodMeals() == 0,
                                "unexpected ordinal, rescue or garden meal inside the initial brood");
                        shot.young().stream().filter(Phase8DaughterBroodProbe.Witness::authoritative)
                                .forEach(w -> firstYoung.putIfAbsent(w.identity().id(), w.identity()));
                        h.assertTrue(firstYoung.size() == laidNow && shot.young().stream()
                                .filter(Phase8DaughterBroodProbe.Witness::authoritative)
                                .allMatch(w -> w.identity().equals(firstYoung.get(w.identity().id())) && shot.owners(w.identity().id()).size() == 1),
                                "first clutch lost or re-authored a stable owner");
                        laid = laidNow;
                        SavannaMod.LOGGER.info("[p8-daughter-clutch] t={} daughter={} native-egg={} initial={}",
                                now, child.getId(), laid, firstYoung.values());
                    }
                    for (var larva : child.brood().getLarvae(level)) {
                        var member = larva.commitment();
                        if (member != null && firstYoung.containsKey(member.id())) {
                            h.assertTrue(member.equals(firstYoung.get(member.id())), "hatch rewrote first-clutch identity or caste");
                            followed.put(member.id(), larva);
                            if (vetoFirstAdult && larva.getFed() == larva.getMeal() - 1)
                                genuinePartialYoung.computeIfAbsent(member.id(), ignored -> larva.saveWithoutId(new CompoundTag()));
                        }
                    }
                    followed.forEach((id, animal) -> {
                        if (animal.isRemoved() && !grown.containsKey(id)) {
                            var replacement = Phase8DaughterBroodProbe.matchedNewborn(level, child, seal, animal, id);
                            if (replacement != null) {
                                h.assertTrue(!grown.containsValue(replacement.getUUID()), "same newborn attached to two stable young");
                                grown.put(id, replacement.getUUID());
                                SavannaMod.LOGGER.info("[p8-daughter-clutch] t={} native-molt young={} body={} form={}",
                                        now, animal.commitment(), replacement.getUUID(), replacement.workerForm());
                            }
                        }
                    });
                    if (now % 600 == 0 && child.getCount(Caste.WORKER) < 5)
                        SavannaMod.LOGGER.info("[p8-daughter-clutch] t={} watch laid={} larvae={} workers={} births={}",
                                now, laid, child.brood().countLarvae(level), child.getCount(Caste.WORKER), grown.size());
                    if (child.getCount(Caste.WORKER) != 5 || child.brood().countBrood(level) != 0) return;
                    var end = census(h, proof);
                    h.assertTrue(laid == 5 && firstYoung.size() == 5 && grown.size() == 5
                            && end.minors().size() == 3 && end.majors().size() == 2 && end.harvestedBroodMeals() == 0
                            && !end.rescueStarted() && (!vetoFirstAdult || vetoVerified && killVerified),
                            "first survivors or tracked physical forms did not reconcile");
                    h.assertTrue(Set.copyOf(grown.values()).containsAll(end.minors())
                            && Set.copyOf(grown.values()).containsAll(end.majors()), "unexplained physical first-clutch adult");
                    SavannaMod.LOGGER.info("[p8-daughter-clutch] t={} daughter={} complete first=5 minors={} majors={} start={}",
                            now, child.getId(), end.minors(), end.majors(), start.at());
                    var clutch = new FirstClutch(child, seal, Set.copyOf(firstYoung.keySet()), end.minors(), end.majors(), now);
                    if (vetoFirstAdult) {
                        completedClutch = clutch;
                        var owned = level.getEntity(grown.get(olderMember));
                        h.assertTrue(owned instanceof TermiteWorkerEntity && olderLarva != null, "no exact newer native adult and captured old full body");
                        newerAdult = (TermiteWorkerEntity) owned;
                        adultHome = newerAdult.position();
                        adultWasPaused = newerAdult.isNoAi();
                        // Only the isolated older-entity replay moves the already genuine native body. Use a
                        // different, genuinely loaded chunk. The ordinary 3/2 observation is complete above.
                        var oldChunk = newerAdult.chunkPosition();
                        var crossing = java.util.stream.Stream.of(child.getCenter().east(24), child.getCenter().west(24),
                                child.getCenter().north(24), child.getCenter().south(24)).filter(p -> !new ChunkPos(p).equals(oldChunk)
                                && level.isPositionEntityTicking(p) && level.isEmptyBlock(p)).findFirst().orElseThrow();
                        newerAdult.setNoAi(true);
                        newerAdult.getNavigation().stop();
                        newerAdult.moveTo(crossing.getX() + .5, crossing.getY(), crossing.getZ() + .5, 0, 0);
                        stale = SavannaEntities.TERMITE_NYMPH.get().create(level);
                        stale.load(olderLarva.copy());
                        h.assertTrue(stale.isFull() && stale.commitment().id().equals(olderMember)
                                && !newerAdult.chunkPosition().equals(oldChunk) && level.addFreshEntity(stale)
                                && !child.brood().uniqueLineageYoung(level, stale.commitment())
                                && !child.brood().hatchLarva(level, stale) && child.getCount(Caste.WORKER) == 5,
                                "older loaded full larva produced a second adult or altered the actual colony headcount");
                        afterStale = now + 30;
                    } else finish(clutch);
                } catch (RuntimeException testFailure) {
                    detach();
                    release.run();
                    throw testFailure;
                }
            }

            /** Withhold the native entity as though its chunk were absent, not a simulated adult death. */
            private void verifyDurableMoltWithMissingAdult(long now) {
                var manager = ColonyManager.get(level);
                var currentBytes = child.save();
                var receipt = currentBytes.getCompound("daughterClutchMolt");
                h.assertTrue(receipt.contains("mask", Tag.TAG_INT) && receipt.getInt("mask") == 31,
                        "native first five did not individually persist the exact ordinal mask");
                for (int malformed = 0; malformed < 3; malformed++) {
                    var broken = currentBytes.copy();
                    var bad = broken.getCompound("daughterClutchMolt");
                    switch (malformed) {
                        case 0 -> bad.putInt("mask", 63); // #6 was never laid or grown
                        case 1 -> bad.putLong("mask", 31);
                        case 2 -> bad.putUUID("pair", UUID.randomUUID());
                    }
                    assertDaughterReadback(h, broken, child.getId(), false);
                }
                var adultBytes = newerAdult.saveWithoutId(new CompoundTag());
                UUID adultId = newerAdult.getUUID();
                var frozenProbe = Colony.load(currentBytes.copy());
                frozenProbe.away().setOnForTests(true);
                frozenProbe.away().freeze(level, newerAdult); // same native snapshot callback, on an isolated SavedData copy
                var frozenBytes = frozenProbe.save();
                frozenBytes.getCompound("daughterClutchMolt").putInt("mask", 0); // isolate persistent frozen-owner check
                newerAdult.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK); // explicit absent-body control, not a real chunk unload test
                var restored = Colony.load(currentBytes.copy());
                manager.replaceForTests(restored);
                try {
                    var earlier = genuinePartialYoung.get(olderMember);
                    h.assertTrue(earlier != null && restored.getCount(Caste.WORKER) == 5 && level.getEntity(adultId) == null,
                            "need actual captured partial older young and only the durable manager's prior native count");
                    stale.load(earlier.copy());
                    int portions = stale.getFed();
                    h.assertTrue(portions > 0 && !stale.isFull() && !stale.wantsFood(), "stale partly-fed daughter can take a second meal");
                    stale.takeFood();
                    h.assertTrue(stale.getFed() == portions, "stale older daughter progressed while her previously admitted body was unavailable");
                    stale.load(olderLarva.copy());
                    h.assertTrue(stale.isFull() && !restored.brood().uniqueLineageYoung(level, stale.commitment())
                            && !restored.brood().hatchLarva(level, stale) && restored.getCount(Caste.WORKER) == 5
                            && level.getEntity(adultId) == null && restored.save().getCompound("daughterClutchMolt").equals(receipt),
                            "reloaded durable mask either remolted absent native adult or fabricated a sixth counted worker");
                    var frozen = Colony.load(frozenBytes);
                    manager.replaceForTests(frozen);
                    h.assertTrue(frozen.away().isFrozen(adultId) && !frozen.brood().uniqueLineageYoung(level, stale.commitment())
                            && !frozen.brood().hatchLarva(level, stale) && frozen.getCount(Caste.WORKER) == 5 && level.getEntity(adultId) == null,
                            "persistent frozen native owner failed to protect an absent adult independently of the ordinal mask");
                    var preFeature = currentBytes.copy();
                    preFeature.remove("daughterClutchMolt");
                    var ambiguous = Colony.load(preFeature);
                    manager.replaceForTests(ambiguous);
                    h.assertTrue(!ambiguous.brood().hatchLarva(level, stale) && ambiguous.getCount(Caste.WORKER) == 5
                            && !ambiguous.save().contains("daughterClutchMolt") && level.getEntity(adultId) == null,
                            "missing pre-feature nonvirgin receipt was misread as a new empty ordinal ledger");
                    SavannaMod.LOGGER.info("[p8-daughter-clutch] t={} older larva={} native adult={} explicitly absent, persisted actual mask=31; partial feed and full remolt refused, count=5",
                            now, olderMember, adultId);
                } finally {
                    manager.replaceForTests(child);
                    var restoredAdult = SavannaEntities.TERMITE_WORKER.get().create(level);
                    restoredAdult.load(adultBytes);
                    restoredAdult.moveTo(adultHome.x, adultHome.y, adultHome.z, restoredAdult.getYRot(), restoredAdult.getXRot());
                    restoredAdult.setNoAi(adultWasPaused);
                    h.assertTrue(restoredAdult.getUUID().equals(adultId) && level.addFreshEntity(restoredAdult),
                            "failed to return the exact pre-existing test adult from its real payload");
                }
            }

            private void finish(FirstClutch passed) {
                complete = true;
                detach();
                release.run();
                next = afterClutch.apply(passed);
            }

            private void detach() {
                if (listened) { NeoForge.EVENT_BUS.unregister(veto); listened = false; }
            }
        };
    }

    @GameTest(template = "arena", batch = "phase8_daughter_rescue", timeoutTicks = 43000, skyAccess = true)
    public static void phase8DaughterNativeRescueOnce(GameTestHelper h) {
        Phase8LiveBindingFixture.startWithPublished(h, proof -> {
            var level = h.getLevel();
            var child = proof.child();
            var start = starting(h, proof);
            var release = keepNurseryTicking(level, child);
            int spacing = child.profile().founding().orElseThrow().eggIntervalTicks();
            return new Runnable() {
                int phase;
                long edge;
                UUID retained;
                Set<UUID> original = Set.of();

                @Override public void run() {
                    long now = level.getGameTime();
                    try {
                        h.assertTrue(now - start.at() < 15000, "native daughter rescue stopped at phase " + phase);
                        int laid = child.queenCare().getEggsLaid();
                        if (phase == 0 && laid == 5 && child.brood().countBrood(level) == 5) {
                            var visible = physicalYoung(level, child);
                            if (visible.size() != 5) return; // custody is not loss: wait for a positive exact physical original set
                            var sample = census(h, proof);
                            h.assertTrue(child.isFounding() && !sample.rescueStarted() && sample.liveWorkerTotal() == 0,
                                    "not the first complete surviving five-owner batch");
                            var lastEgg = child.brood().getEggs(level).stream().filter(e -> e.commitment() != null)
                                    .max(java.util.Comparator.comparingInt(e -> -e.tickCount)).orElse(null);
                            if (lastEgg == null) return;
                            original = Set.copyOf(visible.keySet());
                            retained = lastEgg.commitment().id();
                            h.assertTrue(original.stream().allMatch(id -> sample.owners(id).size() == 1), "original five custody ambiguous");
                            visible.forEach((id, body) -> { if (!id.equals(retained)) body.discard(); });
                            edge = now;
                            phase = 1;
                        } else if (phase == 1 && now >= edge + spacing + 25) {
                            var sample = census(h, proof);
                            h.assertTrue(laid == 5 && !sample.rescueStarted() && sample.broodTotal() == 1
                                    && sample.owners(retained).size() == 1, "rescue started with one positively surviving young");
                            var survivor = physicalYoung(level, child).get(retained);
                            if (survivor == null) return;
                            survivor.discard(); // controlled complete first-clutch loss, not unload or synthetic failed growth
                            h.assertTrue(child.brood().countBrood(level) == 0 && child.isFounding(), "first owned brood not fully lost");
                            SavannaMod.LOGGER.info("[p8-daughter-rescue] t={} daughter={} complete first batch loss, original={}",
                                    now, child.getId(), original);
                            phase = 2;
                        } else if (phase == 2 && laid == 7 && child.brood().countBrood(level) == 2) {
                            var bodies = physicalYoung(level, child);
                            if (bodies.size() != 2) return;
                            var sample = census(h, proof);
                            var owners = sample.young().stream().filter(Phase8DaughterBroodProbe.Witness::authoritative).toList();
                            h.assertTrue(sample.rescueStarted() && owners.size() == 2 && owners.stream().noneMatch(o -> original.contains(o.identity().id()))
                                    && owners.stream().map(w -> w.identity().path()).collect(java.util.stream.Collectors.toSet())
                                            .equals(Set.of(WorkerPath.FEMALE_FIRST, WorkerPath.MALE_SECOND)),
                                    "expected exactly one new minor egg and one new major egg, not a reset or fallback");
                            SavannaMod.LOGGER.info("[p8-daughter-rescue] t={} daughter={} native recovery two={}, saved=7",
                                    now, child.getId(), owners);
                            bodies.values().forEach(Entity::discard);
                            edge = now;
                            phase = 3;
                        } else if (phase == 3 && now >= edge + 4L * spacing + 40) {
                            var end = census(h, proof);
                            h.assertTrue(laid == 7 && end.rescueStarted() && end.broodTotal() == 0 && end.liveWorkerTotal() == 0
                                    && end.harvestedBroodMeals() == 0 && child.queenCare().isSpent(level),
                                    "a third clutch, free feeding or a restarted clock was observed");
                            SavannaMod.LOGGER.info("[p8-daughter-rescue] t={} daughter={} no third branch after {} ticks",
                                    now, child.getId(), now - edge);
                            release.run();
                            h.succeed();
                        }
                    } catch (RuntimeException testFailure) {
                        release.run();
                        throw testFailure;
                    }
                }
            };
        });
    }

    public record FedWorker(UUID young, UUID adult, UUID firstPhysicalNurse, long firstPaidPortionAt, long adultAt) {}

    /** Observe the actual daughter garden, native nurse and worker; writes no stage, resource, or actor. */
    public static Runnable followGardenFedAdult(GameTestHelper h, FirstClutch first, long deadline,
                                                Consumer<FedWorker> whenWorkerVerified) {
        var level = h.getLevel();
        var child = first.child();
        var care = FoodCycle.nutrition(child);
        h.assertTrue(care != null && care.harvestedBroodMeals() == 0, "start the paid proof before a garden meal arrived");
        return new Runnable() {
            final Map<UUID, AntLarvaEntity> animals = new LinkedHashMap<>();
            Map<UUID, Integer> priorPortions = Map.of();
            Map<UUID, Vec3> priorMarkedCrops = Map.of();
            final Map<UUID, NurseReceipt> paid = new LinkedHashMap<>();
            int counted;
            boolean complete;

            record NurseReceipt(UUID nurse, long time) {}

            @Override public void run() {
                if (complete) return;
                long now = level.getGameTime();
                h.assertTrue(now <= deadline, "paid daughter worker not yet observed: harvest=" + counted + " proven=" + paid);
                var firstComb = Phase8StarterGarden.firstComb(level, child);
                if (firstComb == null) {
                    h.assertTrue(care.harvestedBroodMeals() == 0, "marked food recorded before the real first daughter comb");
                    return;
                }
                h.assertTrue(Phase8DaughterBinding.isBoundChild(child, first.seal())
                        && firstComb.starter().equals(first.seal().starter().token()) && child.lineageBirthAllowed(level),
                        "garden is no longer the exact native daughter's starter-backed garden");
                var ripeYoung = new LinkedHashMap<UUID, Integer>();
                for (var animal : child.brood().getLarvae(level)) {
                    var id = animal.commitment() == null ? null : animal.commitment().id();
                    if (id == null || first.originalYoung().contains(id)) continue;
                    animals.put(id, animal);
                    ripeYoung.put(id, animal.getFed());
                }
                var workers = level.getEntitiesOfClass(TermiteWorkerEntity.class, child.nestArea(),
                        w -> child.getId().equals(w.getColonyId()) && w.isAlive());
                var markedCrops = new LinkedHashMap<UUID, Vec3>();
                workers.stream().filter(w -> w.isFoodInCrop() && NurseFood.harvested(w.getCarriedSeed()))
                        .forEach(w -> markedCrops.put(w.getUUID(), w.position()));
                int accepted = care.harvestedBroodMeals();
                if (accepted == counted + 1) {
                    var increased = ripeYoung.entrySet().stream().filter(e -> priorPortions.getOrDefault(e.getKey(), -100) + 1 == e.getValue()).toList();
                    if (increased.size() == 1) {
                        UUID key = increased.getFirst().getKey();
                        var receiver = animals.get(key);
                        var emptied = workers.stream().filter(w -> !w.isFoodInCrop() && priorMarkedCrops.containsKey(w.getUUID())
                                && priorMarkedCrops.get(w.getUUID()).distanceToSqr(receiver.position()) < 3.25
                                && w.distanceToSqr(receiver) < 3.25 && w.hasLineOfSight(receiver)).toList();
                        if (emptied.size() == 1 && (counted > 0 || key.equals(care.firstBrood()))) {
                            var nurse = emptied.getFirst();
                            paid.putIfAbsent(key, new NurseReceipt(nurse.getUUID(), now));
                            SavannaMod.LOGGER.info("[p8-daughter-paid] t={} daughter={} physicalNurse={} exactYoung={} fed={} actualMarkedReceipt={} starter={} firstCombBed={}",
                                    now, child.getId(), nurse.getUUID(), receiver.commitment(), receiver.getFed(), accepted, firstComb.starter(), firstComb.bed());
                        }
                    }
                }
                counted = accepted;
                priorPortions = Map.copyOf(ripeYoung);
                priorMarkedCrops = Map.copyOf(markedCrops);
                for (var tracked : paid.entrySet()) {
                    var body = animals.get(tracked.getKey());
                    if (body == null || !body.isRemoved()) continue;
                    var newWorker = Phase8DaughterBroodProbe.matchedNewborn(level, child, first.seal(), body, tracked.getKey());
                    if (newWorker == null) continue; // not an authorized visible match; do not use a numeric adult
                    h.assertTrue(child.queenCare().getEggsLaid() > 5 && firstComb.packedAt() <= tracked.getValue().time()
                            && tracked.getValue().time() < now && !first.minors().contains(newWorker.getUUID()) && !first.majors().contains(newWorker.getUUID()),
                            "candidate was not later paid brood or had no new physical adult");
                    SavannaMod.LOGGER.info("[p8-daughter-paid] t={} daughter={} survivingWorker={} originalYoung={} firstConfirmedPaid={} via={} firstComb={} firstHarvestBrood={}",
                            now, child.getId(), newWorker.getUUID(), tracked.getKey(), tracked.getValue().time(), tracked.getValue().nurse(), firstComb, care.firstBrood());
                    complete = true;
                    whenWorkerVerified.accept(new FedWorker(tracked.getKey(), newWorker.getUUID(), tracked.getValue().nurse(),
                            tracked.getValue().time(), now));
                    return;
                }
            }
        };
    }

    /** Raw-store positive and negative contracts use copies of the actually published zero-stock daughter. */
    private static void rejectAliasedYoungReadbacks(GameTestHelper h, Colony child) {
        var level = h.getLevel();
        long now = level.getGameTime();
        var base = child.save();
        UUID member = UUID.randomUUID(), alternate = UUID.randomUUID(), body = UUID.randomUUID();
        var numbered = new CompoundTag();
        numbered.putBoolean("egg", true);
        numbered.putLong("left", 400);
        numbered.putInt("fed", 0);
        Commitment.save(numbered, new Commitment(member, WorkerPath.FEMALE_FIRST));
        for (boolean folded : new boolean[]{false, true}) {
            var state = base.copy();
            var inside = new ListTag();
            inside.add(numbered.copy());
            state.put("youngInside", inside);
            var rows = new ListTag();
            rows.add(frozenEgg(member, body, now, folded));
            state.getCompound("away").put("frozen", rows);
            assertDaughterReadback(h, state, child.getId(), folded);
            if (!folded) {
                var carried = new CompoundTag();
                carried.putUUID("carrier", UUID.randomUUID());
                carried.putLong("left", 400);
                Commitment.save(carried, new Commitment(member, WorkerPath.MALE_SECOND));
                var load = new ListTag();
                load.add(carried);
                state = base.copy();
                state.put("youngInside", inside.copy());
                state.put("carriedEggs", load);
                assertDaughterReadback(h, state, child.getId(), false);
            }
        }
        for (boolean reversed : new boolean[]{false, true}) {
            var state = base.copy();
            var rows = new ListTag();
            rows.add(frozenEgg(reversed ? alternate : member, body, now, false));
            rows.add(frozenEgg(reversed ? member : alternate, body, now, false));
            state.getCompound("away").put("frozen", rows);
            assertDaughterReadback(h, state, child.getId(), false);
        }
        SavannaMod.LOGGER.info("[p8-daughter-clutch] t={} raw duplicate stable owners and repeated frozen body quarantined in both orders; genuine folded alias allowed", now);
    }

    private static CompoundTag frozenEgg(UUID member, UUID body, long now, boolean folded) {
        var row = new CompoundTag();
        row.putUUID("id", body);
        row.putString("kind", "EGG");
        row.putString("caste", "");
        row.putLong("grownUpAt", 0);
        row.putString("load", "NONE");
        row.putLong("left", 400);
        row.putInt("fed", 0);
        row.putLong("frozenAt", now);
        row.putBoolean("folded", folded);
        row.putLong("lastMeal", Colony.NOT_SET);
        Commitment.save(row, new Commitment(member, WorkerPath.FEMALE_FIRST));
        return row;
    }

    private static void assertDaughterReadback(GameTestHelper h, CompoundTag raw, UUID id, boolean accepted) {
        var source = new CompoundTag();
        var list = new ListTag();
        list.add(raw.copy());
        source.put("colonies", list);
        var level = h.getLevel();
        var copy = ColonyManager.loadForTests(source, level.getGameTime());
        h.assertTrue(accepted ? copy.getColony(id) != null : copy.getColony(id) == null && copy.inactiveVersion(id)
                && copy.save(new CompoundTag(), level.registryAccess()).getList("colonies", Tag.TAG_COMPOUND).getCompound(0).equals(raw),
                accepted ? "genuine folded historical alias was quarantined" : "contradictory owner activated or raw rollback dropped evidence");
    }

    private static Phase8DaughterBroodProbe.Census starting(GameTestHelper h, Phase8LiveBindingFixture.Published proof) {
        var initial = census(h, proof);
        h.assertTrue(initial.laid() == 0 && initial.liveWorkerTotal() == 0 && initial.broodTotal() == 0
                && !initial.rescueStarted() && initial.harvestedBroodMeals() == 0 && !proof.child().food().hasHadFood()
                && Phase8DaughterBinding.publishedFounderAuthority(h.getLevel(), proof.seal()) == Phase8DaughterBinding.FounderAuthority.LIVE_PAIR,
                "needs true empty exact native published daughter and two original founders");
        return initial;
    }

    private static Phase8DaughterBroodProbe.Census census(GameTestHelper h, Phase8LiveBindingFixture.Published proof) {
        var sample = Phase8DaughterBroodProbe.checkpoint(h.getLevel(), proof.child(), proof.seal());
        h.assertTrue(sample != null, "lost canonical daughter/plot authority");
        return sample;
    }

    private static Map<UUID, Entity> physicalYoung(ServerLevel level, Colony child) {
        var out = new LinkedHashMap<UUID, Entity>();
        for (AntEggEntity egg : child.brood().getEggs(level)) if (egg.commitment() != null) out.put(egg.commitment().id(), egg);
        for (AntLarvaEntity larva : child.brood().getLarvae(level)) if (larva.commitment() != null) out.put(larva.commitment().id(), larva);
        return out;
    }

    private static Runnable keepNurseryTicking(ServerLevel level, Colony child) {
        var area = child.nestArea();
        var added = new ArrayList<ChunkPos>();
        for (int cx = Mth.floor(area.minX) >> 4; cx <= Mth.floor(area.maxX) >> 4; cx++) {
            for (int cz = Mth.floor(area.minZ) >> 4; cz <= Mth.floor(area.maxZ) >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) added.add(new ChunkPos(cx, cz));
            }
        }
        return () -> {
            added.forEach(p -> level.setChunkForced(p.x, p.z, false));
            added.clear();
        };
    }
}
