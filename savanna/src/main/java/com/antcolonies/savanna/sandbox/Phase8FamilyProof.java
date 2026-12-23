package com.antcolonies.savanna.sandbox;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.FoodStore;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase8DaughterBinding;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8StarterGarden;
import com.antcolonies.savanna.colony.Phase8Tandem;
import com.antcolonies.savanna.entity.TermiteWorkerEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.sandbox.Phase8MilestoneTests.Track;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Test observer, not a second driver. One record per actual reciprocal contact, including links
 * which subsequently dissolve. Never join up milestone results from different contacts or worlds.
 */
final class Phase8FamilyProof {
    private final GameTestHelper h;
    private final Phase8FlightScene host;
    private final ServerLevel level;
    private final long began;
    private final boolean followBrood;
    private final CompoundTag beforeClaims;
    private final Map<UUID, Link> links = new LinkedHashMap<>();

    Phase8FamilyProof(GameTestHelper h, Phase8FlightScene host, long began, boolean followBrood) {
        this.h = h;
        this.host = host;
        this.level = h.getLevel();
        this.began = began;
        this.followBrood = followBrood;
        beforeClaims = TermiteSandboxSession.get(level).save(new CompoundTag(), level.registryAccess());
    }

    private long dt() { return level.getGameTime() - began; }
    boolean success() { return links.values().stream().anyMatch(p -> p.survived && p.tandem); }
    boolean childSeen() { return links.values().stream().anyMatch(p -> p.child != null); }

    void observe(Map<UUID, Track> watched) {
        for (var pair : host.pairs()) {
            var link = links.computeIfAbsent(pair.id(), id ->
                    new Link(pair, watched.get(pair.female().id()), watched.get(pair.male().id())));
            link.progress(pair);
        }
        if (links.isEmpty()) return;
        for (var plot : host.plots()) {
            var link = links.get(plot.pair());
            h.assertTrue(link != null, "Plot without a previously witnessed reciprocal contact");
            if (!plot.equals(link.plot)) link.claim(plot);
        }
        for (var link : links.values()) if (link.child != null && followBrood && !link.survived) link.nursery();
    }

    void report() {
        for (var p : links.values())
            SavannaMod.LOGGER.info("[p8-family-final] dt={} pair={} female={} male={} tandem={} plot={} child={} "
                            + "comb={} firstMealDt={} paid={} sameWorkerPlus400={} continuous={}",
                    dt(), p.id, p.f.body.getUUID(), p.m.body.getUUID(), p.tandem, p.plot, p.child == null ? null : p.child.getId(),
                    p.comb, p.firstMeal, p.paid, p.survived, p.survived && p.tandem);
    }

    private final class Link {
        final UUID id;
        final Track f, m;
        final Vec3 femaleStart, maleStart;
        final Phase8Settlement.Pair contact;
        boolean tandem, survived;
        Phase8Settlement.PlotView plot;
        Colony child;
        Phase8StarterGarden.FirstComb comb;
        FoodStore.ForageSample food;
        Phase8DaughterBroodTests.FedWorker paid;
        TermiteWorkerEntity adult;
        Runnable brood;
        long firstMeal = -1;

        Link(Phase8Tandem.Pair pair, Track female, Track male) {
            f = female;
            m = male;
            id = pair.id();
            contact = host.currentPair(level, id);
            h.assertTrue(contact != null && f != null && m != null && f.sex == Sex.FEMALE && m.sex == Sex.MALE
                    && f.first != null && m.first != null && f.crossed && m.crossed
                    && f.natal.equals(pair.female().natal()) && m.natal.equals(pair.male().natal())
                    && pair.pairedAt() >= Math.max(f.landed, m.landed) - 1 && level.getGameTime() - pair.pairedAt() <= 1
                    && Phase8MilestoneTests.liveShed(level, f.body, Sex.FEMALE, f.landed)
                    && Phase8MilestoneTests.liveShed(level, m.body, Sex.MALE, m.landed)
                    && f.body.distanceToSqr(m.body) < 1 && f.body.hasLineOfSight(m.body),
                    "Missing native post-shed contact and both exact origin receipts");
            femaleStart = f.body.position();
            maleStart = m.body.position();
            SavannaMod.LOGGER.info("[p8-family] dt={} reciprocal={} female={} male={} separation={} visible=true sameNatal={}",
                    dt(), contact, femaleStart, maleStart, femaleStart.distanceTo(maleStart), f.natal.equals(m.natal));
        }

        void progress(Phase8Tandem.Pair pair) {
            h.assertTrue(pair.female().id().equals(f.body.getUUID()) && pair.male().id().equals(m.body.getUUID())
                    && pair.pairedAt() == contact.pairedAt(), "Reciprocal identity changed in place");
            if (tandem || plot != null || pair.checkedAt() <= pair.pairedAt() || pair.separatedSince() >= 0
                    || host.settlementOwnsMember(pair.female())) return;
            // A pair already on top of a site cannot count as proof that both partners travelled.
            if (femaleStart.distanceToSqr(f.body.position()) < .25 || maleStart.distanceToSqr(m.body.position()) < .25
                    || !contact.equals(host.currentPair(level, id))) return;
            tandem = true;
            SavannaMod.LOGGER.info("[p8-family] dt={} tandem={} female={} male={} checked={} lastContact={}", dt(), id,
                    f.body.position(), m.body.position(), pair.checkedAt(), pair.lastContact());
        }

        void claim(Phase8Settlement.PlotView p) {
            if (plot == null) {
                h.assertTrue("DIGGING".equals(p.stage()) && p.started() >= contact.pairedAt()
                        && ColonyManager.get(level).getColony(p.reservedDaughter()) == null
                        && contact.equals(host.currentPair(level, id)), "Reservation included a premature child or changed partner");
            } else {
                h.assertTrue(plot.reservedDaughter().equals(p.reservedDaughter()) && plot.plot() == p.plot()
                        && plot.femaleDigs() <= p.femaleDigs() && plot.maleDigs() <= p.maleDigs(), "Claim was rewritten");
            }
            if (plot == null || !plot.stage().equals(p.stage()) || p.femaleDigs() != plot.femaleDigs() || p.maleDigs() != plot.maleDigs())
                SavannaMod.LOGGER.info("[p8-family] dt={} plot={} tandem={} female={} male={}", dt(), p, tandem,
                        f.body.position(), m.body.position());
            plot = p;
            if ("BOUND".equals(p.stage()) && child == null) bound(p);
        }

        void bound(Phase8Settlement.PlotView p) {
            var seal = host.recordedSeal(id);
            child = ColonyManager.get(level).getColony(p.reservedDaughter());
            var fr = Phase8Development.departureFor(level, f.natal, f.body.getUUID());
            var mr = Phase8Development.departureFor(level, m.natal, m.body.getUUID());
            h.assertTrue(p.femaleDigs() > 0 && p.maleDigs() > 0 && seal != null && p.plot() == seal.plot()
                    && seal.pair().equals(id) && seal.arena().equals(host.id()) && p.reservedDaughter().equals(seal.daughter())
                    && seal.female().equals(contact.female()) && seal.male().equals(contact.male())
                    && seal.starter().equals(contact.starter()) && seal.sealedAt() > p.started()
                    && level.getBlockState(seal.center()).is(SavannaBlocks.TERMITE_MOUND.get())
                    && fr != null && mr != null && fr.seal() != null && fr.seal().equals(mr.seal())
                    && fr.seal().daughter().equals(seal.daughter()) && mr.starter() != null
                    && mr.starter().token().equals(seal.starter().token()) && mr.starter().source().equals(seal.starter().source())
                    && mr.starter().observedAt() == seal.starter().observedAt() && f.body.isRemoved() && m.body.isRemoved()
                    && child != null && Phase8DaughterBinding.isBoundChild(child, seal)
                    && Phase8DaughterBinding.publishedFounderAuthority(level, seal) == Phase8DaughterBinding.FounderAuthority.LIVE_PAIR,
                    "Missing both physical digs, male seal, starter, live successor pair or natal acknowledgements");
            var birth = child.royalLineage().orElseThrow().birth();
            h.assertTrue(birth.queenMember().equals(f.body.getUUID()) && birth.kingMember().equals(m.body.getUUID())
                    && birth.queenBody().equals(child.getQueen(level).getUUID()) && birth.kingBody().equals(child.getKing(level).getUUID())
                    && birth.starter().equals(seal.starter().token()) && birth.starterObservedAt() == mr.starter().observedAt()
                    && !child.food().hasHadFood() && child.food().getFood() == 0
                    && Phase8StarterGarden.status(level, child) == Phase8StarterGarden.Status.DORMANT,
                    "Native transfer changed member identities or gave food");
            SavannaMod.LOGGER.info("[p8-family] dt={} seal={} birth={} dormant=true food=0", dt(), seal, birth);
            if (!followBrood) return;
            food = child.food().sampleForTests(); // transient counters only; no fragment tags, weather edits or crop changes
            var published = new Phase8LiveBindingFixture.Published(child, seal, mr.starter(), beforeClaims);
            brood = Phase8DaughterBroodTests.observeFounding(h, published, clutch ->
                    Phase8DaughterBroodTests.followGardenFedAdult(h, clutch, began + 151_501, p8 -> {
                        paid = p8;
                        h.assertTrue(level.getEntity(paid.adult()) instanceof TermiteWorkerEntity, "Missing exact paid adult");
                        adult = (TermiteWorkerEntity) level.getEntity(paid.adult());
                    }));
        }

        void nursery() {
            brood.run();
            var care = FoodCycle.nutrition(child);
            var initial = Phase8StarterGarden.firstComb(level, child);
            h.assertTrue(care != null, "No nutrition authority for this daughter");
            if (initial != null && comb == null) {
                var state = level.getBlockState(initial.bed());
                h.assertTrue(initial.starter().equals(contact.starter().token()) && host.foundingPlants(plot.plot()).contains(initial.plant())
                        && initial.cutAt() > plot.started() && initial.packedAt() > initial.cutAt() && food.cuts > 0
                        && food.deposits == 1 && food.processed == 1 && child.food().getFood() == 1
                        && state.is(SavannaBlocks.FUNGUS_COMB.get()) && FungusCombBlock.layers(state) == 1
                        && FungusCombBlock.fresh(state) == 1 && state.getValue(FungusCombBlock.NODULES) == 0
                        && Phase8StarterGarden.status(level, child) == Phase8StarterGarden.Status.CONSUMED,
                        "First native starter-backed comb lacks a real local cut, pack and nonedible first layer");
                comb = initial;
                SavannaMod.LOGGER.info("[p8-family] dt={} daughter={} firstComb={} cuts={} arrivals={} handoffs={} processed={} deposits={} tips=0",
                        dt(), child.getId(), comb, food.cuts, food.arrivals, food.handoffs, food.processed, food.deposits);
            }
            if (comb != null) {
                h.assertTrue(initial != null && initial.fragment().equals(comb.fragment()) && initial.starter().equals(comb.starter())
                        && initial.packedAt() == comb.packedAt(), "First fragment or starter changed");
                if (initial.threadsAt() > comb.threadsAt()) {
                    comb = initial;
                    SavannaMod.LOGGER.info("[p8-family] dt={} daughter={} firstThreads={} bed={}", dt(), child.getId(), comb.threadsAt(), comb.bed());
                }
            }
            if (firstMeal < 0 && care.queenMeals() + care.kingMeals() + care.harvestedBroodMeals() > 0) {
                h.assertTrue(comb != null && comb.packedAt() < level.getGameTime(), "Meal without an earlier real packed layer");
                // A meal alone never identifies which layer ripened. Require the native first-bed
                // witness, including a verified paid bottom layer under any later deposits.
                if (comb.threadsAt() <= comb.packedAt()) {
                    SavannaMod.LOGGER.info("[p8-family-incomplete] dt={} daughter={} packed={} deposits={} bed={} "
                                    + "state={} queenMeals={} kingMeals={} harvestedBroodMeals={} firstLayerThreads=unproved",
                            dt(), child.getId(), comb.packedAt(), food.deposits, comb.bed(), level.getBlockState(comb.bed()),
                            care.queenMeals(), care.kingMeals(), care.harvestedBroodMeals());
                    h.fail("First meal observed but paid first-layer ripening was not witnessed; see the bed trace");
                    return;
                }
                firstMeal = dt();
                SavannaMod.LOGGER.info("[p8-family] dt={} daughter={} firstMeal queen={} king={} harvestBrood={}",
                        firstMeal, child.getId(), care.queenMeals(), care.kingMeals(), care.harvestedBroodMeals());
            }
            if (dt() % 5000 == 0) SavannaMod.LOGGER.info("[p8-family] dt={} daughter={} cuts={} arrivals={} layers={} laid={} "
                            + "queenMeals={} kingMeals={} harvestBrood={}", dt(), child.getId(), food.cuts, food.arrivals, food.deposits,
                    child.queenCare().getEggsLaid(), care.queenMeals(), care.kingMeals(), care.harvestedBroodMeals());
            if (paid == null) return;
            h.assertTrue(comb != null && firstMeal >= 0 && paid.firstPaidPortionAt() >= comb.packedAt()
                    && level.getEntity(paid.adult()) == adult && adult.isAlive() && child.getId().equals(adult.getColonyId())
                    && !child.away().isFrozen(paid.adult()) && ColonyManager.get(level).getColony(child.getId()) == child
                    && Phase8DaughterBinding.isBoundChild(child, host.recordedSeal(id)), "Lost or substituted the exact later adult");
            if (level.getGameTime() - paid.adultAt() >= 400) {
                survived = true;
                SavannaMod.LOGGER.info("[p8-family] dt={} pair={} daughter={} paid={} sameWorkerPlus400=true health={} position={} tandem={}",
                        dt(), id, child.getId(), paid, adult.getHealth(), adult.position(), tandem);
            }
        }
    }
}
