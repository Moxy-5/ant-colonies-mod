package com.antcolonies.savanna.gametest;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import com.antcolonies.colony.Brood;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.entity.AntEggEntity;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.colony.FoodCycle;
import com.antcolonies.savanna.colony.Phase8DaughterBinding;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.Phase8Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.sandbox.Phase8Settlement;
import com.antcolonies.savanna.sandbox.Phase8LiveBindingFixture;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8DaughterBindingTests {
    private Phase8DaughterBindingTests() {}

    @GameTest(template = "arena", batch = "p8_prepared_native_binding", timeoutTicks = 27000, skyAccess = true)
    public static void phase8PreparedGroundedPairBindsOneNativeDaughter(GameTestHelper h) {
        Phase8LiveBindingFixture.start(h);
    }

    /** Observe an authentic daughter queen's own first due egg. Cancel only the initial physical registration. */
    @GameTest(template = "arena", batch = "p8_prepared_native_clutch_veto", timeoutTicks = 27000, skyAccess = true)
    public static void phase8DaughterEggJoinVetoKeepsFirstOrdinal(GameTestHelper h) {
        Phase8LiveBindingFixture.startWithPublished(h, published -> {
            var level = h.getLevel();
            var child = published.child();
            var care = child.queenCare();
            long started = level.getGameTime();
            var blocked = new AtomicReference<AntEggEntity>();
            var retry = new AtomicReference<AntEggEntity>();
            var attempted = new AtomicInteger();
            var didReceiveIdentityBeforeJoin = new AtomicBoolean(true);
            Consumer<EntityJoinLevelEvent> listener = event -> {
                if (event.getLevel() != level || !(event.getEntity() instanceof AntEggEntity egg)
                        || !child.getId().equals(egg.getColonyId())) return;
                int seen = attempted.incrementAndGet();
                if (egg.commitment() == null || egg.commitment().path() != Brood.WorkerPath.FEMALE_FIRST
                        || !egg.isPlaced() || care.getEggsLaid() != 0)
                    didReceiveIdentityBeforeJoin.set(false);
                if (seen == 1) {
                    blocked.set(egg);
                    // Real join callback tries to lay this ordinal again before the first identity is committed.
                    care.layFoundingEgg(level, egg.getX(), egg.getY(), egg.getZ());
                    event.setCanceled(true);
                } else {
                    retry.compareAndSet(null, egg);
                }
            };
            NeoForge.EVENT_BUS.addListener(listener);
            var checked = new AtomicBoolean();
            return () -> {
                try {
                    h.assertTrue(level.getGameTime() <= started + 700,
                            "Did not see the real daughter's first due clutch egg and native retry");
                    var refused = blocked.get();
                    if (refused == null) return;
                    if (!checked.getAndSet(true)) {
                        h.assertTrue(attempted.get() == 1 && care.getEggsLaid() == 0
                                && child.brood().countBrood(level) == 0 && level.getEntity(refused.getUUID()) == null,
                                "Refused or reentrant physical first egg spent a clutch ordinal or left another owner");
                    }
                    var accepted = retry.get();
                    if (accepted == null) return;
                    h.assertTrue(didReceiveIdentityBeforeJoin.get() && attempted.get() == 2 && care.getEggsLaid() == 1
                                    && child.brood().countBrood(level) == 1 && !accepted.getUUID().equals(refused.getUUID())
                                    && accepted.commitment().equals(refused.commitment())
                                    && child.food().getFood() == 0,
                            "The retry lost ordinal-one worker identity, duplicated the egg, or credited virtual food");
                    NeoForge.EVENT_BUS.unregister(listener);
                    SavannaMod.LOGGER.info("[p8-native-clutch-controlled] daughter={} cancelledBody={} acceptedBody={} sameMember={} paidByNativeReserves ordinal={} tick={}",
                            child.getId(), refused.getUUID(), accepted.getUUID(), accepted.commitment().id(), care.getEggsLaid(), level.getGameTime());
                    h.succeed();
                } catch (RuntimeException | AssertionError failure) {
                    NeoForge.EVENT_BUS.unregister(listener);
                    throw failure;
                }
            };
        });
    }

    /** Older SavedData plus an actual newer ordinal-five entity region, in a genuinely bound controlled daughter. */
    @GameTest(template = "arena", batch = "p8_prepared_native_torn_clutch", timeoutTicks = 29500, skyAccess = true)
    public static void phase8DaughterOlderClutchKeepsNewerFifthEgg(GameTestHelper h) {
        Phase8LiveBindingFixture.startWithPublished(h, published -> {
            var level = h.getLevel();
            var child = published.child();
            var manager = ColonyManager.get(level);
            // Controlled custody hold only. The native queen still lays on her original real clock.
            child.getKing(level).setNoAi(true);
            var seen = new HashSet<UUID>();
            var olderFourth = new AtomicReference<CompoundTag>();
            long start = level.getGameTime();
            return () -> {
                int count = child.queenCare().getEggsLaid();
                h.assertTrue(level.getGameTime() <= start + 2900, "Native fifth clutch egg was not observed");
                if (count < 5) {
                    child.brood().getEggs(level).forEach(egg -> seen.add(egg.commitment().id()));
                    if (count == 4) olderFourth.set(child.save());
                    return;
                }
                var old = olderFourth.get();
                h.assertTrue(count == 5 && seen.size() == 4 && old != null && old.getInt("eggsLaid") == 4,
                        "The older snapshot is not the real live four-ordinal brain");
                var newer = child.brood().getEggs(level).stream().filter(egg -> !seen.contains(egg.commitment().id())).toList();
                h.assertTrue(newer.size() == 1, "The exact newer fifth physical egg is missing or ambiguous");
                var fifth = newer.getFirst();
                var member = fifth.commitment();
                var tornOwner = ColonyManager.loadForTests(singleColony(old), level.getGameTime()).getColony(child.getId());
                h.assertTrue(tornOwner != null && tornOwner.queenCare().getEggsLaid() == 4
                                && old.getLong("nextFoundingEgg") <= level.getGameTime(),
                        "Older typed due record was not accepted for the controlled newer-entity splice");
                manager.replaceForTests(tornOwner);
                var laterJoins = new AtomicInteger();
                Consumer<EntityJoinLevelEvent> capture = event -> {
                    if (event.getLevel() == level && event.getEntity() instanceof AntEggEntity egg
                            && child.getId().equals(egg.getColonyId())) laterJoins.incrementAndGet();
                };
                NeoForge.EVENT_BUS.addListener(capture);
                try {
                    var queen = tornOwner.getQueen(level);
                    h.assertTrue(queen != null && level.getEntity(fifth.getUUID()) == fifth && fifth.isAlive(),
                            "Missing physical evidence before native ordinal handling");
                    tornOwner.queenCare().raiseFoundingBatch(level, queen);
                    h.assertTrue(tornOwner.queenCare().getEggsLaid() == 5 && laterJoins.get() == 0
                                    && level.getEntity(fifth.getUUID()) == fifth && member.equals(fifth.commitment())
                                    && tornOwner.brood().getEggs(level).stream().filter(e -> member.equals(e.commitment())).count() == 1,
                            "Actual newer fifth ordinal was lost, duplicated or ignored instead of exact reconciliation");
                    tornOwner.queenCare().raiseFoundingBatch(level, queen);
                    h.assertTrue(tornOwner.queenCare().getEggsLaid() == 5 && laterJoins.get() == 0,
                            "A second native check reissued the already accounted egg");
                    SavannaMod.LOGGER.info("[phase8-clutch-torn] controlled actual daughter={} olderOrdinals=4 reconciled=5 existingBody={} member={} addedBodies=0",
                            child.getId(), fifth.getUUID(), member.id());
                    h.succeed();
                } finally {
                    NeoForge.EVENT_BUS.unregister(capture);
                }
            };
        });
    }

    @GameTest(template = "arena", timeoutTicks = 150, skyAccess = true)
    public static void phase8UnhostedSealCannotPublishProvisionalRoyalPair(GameTestHelper h) {
        var level = h.getLevel();
        var manager = ColonyManager.get(level);
        var home = h.absolutePos(new BlockPos(32, 12, 32));
        var queen = SavannaEntities.TERMITE_QUEEN.get().create(level);
        var king = SavannaEntities.TERMITE_KING.get().create(level);
        var id = UUID.randomUUID();
        var unrelatedId = UUID.randomUUID();
        var unrelated = manager.createColony(SavannaSpecies.MACROTERMES, unrelatedId, UUID.randomUUID(), home.south(5));
        unrelated.setCount(Caste.WORKER, 3);
        long now = level.getGameTime();
        var arena = UUID.fromString("37d4206d-c6e5-8f0d-84ca-d31c2bdcf9ef");
        var female = new Phase8Settlement.Founder(arena, UUID.randomUUID());
        var male = new Phase8Settlement.Founder(arena, UUID.randomUUID());
        var starter = new Phase8Settlement.Starter(Phase8DepartureAuthority.starterToken(
                new Phase8DepartureAuthority.Member(male.natal(), male.member(), Sex.MALE)),
                male.natal(), male.member(), home.north(), 1, now);
        var seal = new Phase8Settlement.Seal(arena, 0, UUID.randomUUID(), id, home, female, male, starter, now);
        var fabricated = new Phase8Settlement(arena, home, Set.of(arena));
        var gate = new Phase8Settlement.Authority() {
            @Override public boolean arenaReady(ServerLevel s, UUID a, BlockPos p) { return true; }
            @Override public Phase8Settlement.Pair currentPair(ServerLevel s, UUID pair) {
                return new Phase8Settlement.Pair(seal.pair(), female, male, starter, now);
            }
            @Override public boolean confirmedDeath(ServerLevel s, Phase8Settlement.Founder member) { return false; }
            @Override public void dirty() {}
        };
        try {
            h.assertTrue(Phase8DaughterBinding.bindSealed(level, fabricated, gate, seal, home.below(), home.below(2)) == null
                    && manager.getColony(id) == null, "an unhosted fabricated seal created an owner");
            var staged = manager.stageSealedDaughter(SavannaSpecies.MACROTERMES, id, queen.getUUID(), home, SavannaParts.TERMITE_TRIAL);
            h.assertTrue(staged != null && manager.getColony(id) == null, "staging published an owner");
            FoodCycle.enableProcessing(staged);
            staged.initializeSealedDaughter(new RoyalLineage.BirthOrigin(arena, 0, seal.pair(), id, home.asLong(),
                    female.natal(), female.member(), male.natal(), male.member(), queen.getUUID(), king.getUUID(), starter.token(),
                    starter.source().asLong(), starter.generation(), starter.observedAt(), starter.tick(), seal.sealedAt(), now));
            queen.stageLineageBody(id);
            king.stageLineageBody(id);
            queen.moveTo(home.getX() + .5, home.getY(), home.getZ() + .5, 0, 0);
            king.moveTo(home.getX() + 1.5, home.getY(), home.getZ() + .5, 0, 0);
            h.assertTrue(level.addFreshEntity(queen) && level.addFreshEntity(king), "could not stage actual controlled native bodies");
            queen.tick();
            king.tick();
            var stamp = new CompoundTag();
            queen.addAdditionalSaveData(stamp);
            h.assertTrue(stamp.contains(Phase8Trial.ROYAL_BODY_KEY) && queen.getColony() == null && king.getColony() == null
                    && staged.getQueen(level) == null && staged.getKing(level) == null && !manager.publishSealedDaughter(level, staged)
                    && manager.getColony(id) == null, "inert provisional royals acquired an owner without committed C4 seal");
            h.assertTrue(manager.getColony(unrelatedId) == unrelated && unrelated.getCount(Caste.WORKER) == 3
                    && !unrelated.isQueenless(), "refused settlement modified an ordinary colony");
            requireMalformedClutchQuarantined(h, staged.save(), unrelated.save());
            h.succeed();
        } finally {
            queen.discard();
            king.discard();
            manager.removeColony(id);
            manager.removeColony(unrelatedId);
        }
    }

    /** The exact same ordinary shape keeps its optional historical defaults. */
    private static void requireMalformedClutchQuarantined(GameTestHelper h, CompoundTag genuine, CompoundTag ordinary) {
        long now = h.getLevel().getGameTime();
        UUID id = genuine.getUUID("id");
        h.assertTrue(ColonyManager.loadForTests(singleColony(genuine), now).getColony(id) != null,
                "The original supported daughter save could not be read");
        List<Consumer<CompoundTag>> changes = List.of(
                raw -> raw.remove("eggsLaid"),
                raw -> raw.putLong("eggsLaid", 0L),
                raw -> raw.remove("secondBatch"),
                raw -> raw.putBoolean("secondBatch", true), // no five-egg history
                raw -> raw.putByte("secondBatch", (byte) 2),
                raw -> raw.remove("nextFoundingEgg"),
                raw -> raw.putLong("nextFoundingEgg", now + 100_000),
                raw -> raw.putLong("nextStreamEgg", Long.MAX_VALUE));
        for (var edit : changes) {
            var bad = genuine.copy();
            edit.accept(bad);
            var parsed = ColonyManager.loadForTests(singleColony(bad), now);
            var reread = parsed.save(new CompoundTag(), h.getLevel().registryAccess()).getList("colonies", Tag.TAG_COMPOUND);
            h.assertTrue(parsed.getColony(id) == null && parsed.inactiveVersion(id)
                            && reread.size() == 1 && bad.equals(reread.getCompound(0)),
                    "Invalid native daughter clutch reissued founding history or was not kept byte-for-byte: " + bad);
        }
        ordinary.remove("eggsLaid");
        ordinary.remove("secondBatch");
        ordinary.remove("nextFoundingEgg");
        ordinary.remove("nextStreamEgg");
        h.assertTrue(ColonyManager.loadForTests(singleColony(ordinary), now).getColony(ordinary.getUUID("id")) != null,
                "Legacy optional clutch fields became required for unrelated earlier saves");
    }

    private static CompoundTag singleColony(CompoundTag colony) {
        var list = new ListTag();
        list.add(colony);
        var saved = new CompoundTag();
        saved.put("colonies", list);
        return saved;
    }

    /** Controlled garden setup, exact physical body/contact and real loss; no flight is committed by this test. */
    @GameTest(template = "arena", timeoutTicks = 150, skyAccess = true)
    public static void phase8SameTickRoyalLossInvalidatesRealStarterPermit(GameTestHelper h) {
        var level = h.getLevel();
        var parent = Phase7SoldierDevelopmentTests.prepared(h);
        var king = parent.getKing(level);
        Phase8Trial.enable(level, parent, king.getUUID());
        var garden = parent.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        // The earlier trial's observation glass is the room ceiling: climb-above would put the male in glass.
        // Prepare a side contact between two actual adjacent supported garden floor cells instead.
        record ContactCells(BlockPos bed, BlockPos stand) {}
        var gardenFloor = parent.nest().getGardenCells(level);
        var contactCells = gardenFloor.stream().filter(level::isEmptyBlock)
                .flatMap(b -> java.util.stream.Stream.of(b.north(), b.east(), b.south(), b.west())
                        .filter(gardenFloor::contains).filter(level::isEmptyBlock)
                        .filter(p -> level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP))
                        .map(stand -> new ContactCells(b, stand))).findFirst()
                .orElseThrow(() -> new IllegalStateException("prepared garden has no actual adjacent bed and stand"));
        var bed = contactCells.bed();
        for (int i = 0; i < 3; i++) {
            h.assertTrue(parent.food().depositCarried(level, bed, parent.food().harvestedPiece()), "marked prepared deposit missed its bed");
        }
        garden.setAgeingSpeedForTests(100000);
        garden.grow(level);
        garden.setAgeingSpeedForTests(0);
        for (int i = 0; i < 10000 && level.getBlockState(bed).getValue(FungusCombBlock.NODULES) == 0; ++i) garden.grow(level);
        int before = level.getBlockState(bed).getValue(FungusCombBlock.NODULES);
        h.assertTrue(before > 0 && garden.harvestTips() > 0, "no real harvested tip ripened");
        UUID member = UUID.randomUUID();
        var male = Phase8Development.seedHomeAdultForTests(level, parent, member, Sex.MALE, contactCells.stand());
        h.assertTrue(male != null, "prepared male did not occupy his exact home ledger");
        try {
            h.assertTrue(Phase8DepartureAuthority.authorize(level, parent, male, null).isEmpty(),
                    "male authorization minted a starter without physical contact");
            var contact = Phase8DepartureAuthority.observeStarter(level, parent, male, bed)
                    .orElseThrow(() -> new IllegalStateException("actual adjacent natal starter contact was not accepted"));
            var permit = Phase8DepartureAuthority.authorize(level, parent, male, contact)
                    .orElseThrow(() -> new IllegalStateException("fresh physical male starter did not authorize the live pair"));
            h.assertTrue(permit.starter() != null && permit.starter().key().member().id().equals(member)
                    && permit.starter().source().equals(bed) && Phase8DepartureAuthority.recheck(level, parent, male, permit)
                    && level.getBlockState(bed).getValue(FungusCombBlock.NODULES) == before,
                    "read-only exact contact was not authorized or added/consumed food");
            long now = level.getGameTime();
            king.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            h.assertTrue(level.getGameTime() == now && !Phase8DepartureAuthority.recheck(level, parent, male, permit)
                    && Phase8DepartureAuthority.authorize(level, parent, male, contact).isEmpty()
                    && Phase8Development.loadedHomeAdult(level, parent, member, Sex.MALE) == male
                    && level.getBlockState(bed).getValue(FungusCombBlock.NODULES) == before,
                    "loss-first race used starter/retained owner instead of rejecting the stale permit");
            h.succeed();
        } finally {
            male.discard();
        }
    }
}
