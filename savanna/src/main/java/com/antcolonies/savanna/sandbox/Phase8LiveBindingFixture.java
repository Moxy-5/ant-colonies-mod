package com.antcolonies.savanna.sandbox;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.FungusCombBlock;
import com.antcolonies.savanna.colony.Phase8DaughterBinding;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority.StarterReceipt;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8FlightClock;
import com.antcolonies.savanna.colony.Phase8FlightProgress;
import com.antcolonies.savanna.colony.Phase8FlankTrial;
import com.antcolonies.savanna.colony.Phase8Tandem;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.entity.TermiteKingEntity;
import com.antcolonies.savanna.registry.SavannaBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** GameTest only: prepared physical contacts and grounded rows, never prepared C4 claims or native daughter state. */
public final class Phase8LiveBindingFixture {
    private Phase8LiveBindingFixture() {}

    public record Published(Colony child, Phase8Settlement.Seal seal, StarterReceipt starter, CompoundTag preclaimSession) {}

    public static void start(GameTestHelper h) {
        startWithPublished(h, proof -> {
            var level = h.getLevel();
            var child = proof.child();
            var seal = proof.seal();
            var birth = child.royalLineage().orElseThrow().birth();
            var king = child.getKing(level);
            h.assertTrue(king.hurt(level.damageSources().genericKill(), Float.MAX_VALUE)
                    && Phase8DaughterBinding.publishedFounderAuthority(level, seal)
                            == Phase8DaughterBinding.FounderAuthority.CONFIRMED_LOSS
                    && Phase8Development.finishVerifiedSettlement(level, seal)
                    && proof.starter().equals(Phase8Development.departureFor(level, seal.male().natal(), seal.male().member()).starter())
                    && child.royalLineage().orElseThrow().birth().equals(birth)
                    && TermiteSandboxSession.get(level).activeFlight().pairs().stream().noneMatch(p -> p.id().equals(seal.pair())),
                    "known post-publication king death replaced or consumed the dormant starter or repeated bind");
            SavannaMod.LOGGER.info("[p8-native-bind-controlled] after true child king death same dormant token {}", proof.starter().token());
            h.succeed();
            return null;
        });
    }

    /**
     * Other GameTests may observe the same genuine native publication before stimulating any royal loss.
     * Return the next per-tick task or null if complete; do not schedule new vanilla callback entries from inside this callback.
     */
    public static void startWithPublished(GameTestHelper h, Function<Published, Runnable> afterPublish) {
        start(h, afterPublish, false, null);
    }

    static void observeExcavation(GameTestHelper h) {
        start(h, proof -> { throw new AssertionError("Passive observation must not use guided binding"); }, true, null);
    }

    static void checkpointContact(GameTestHelper h, java.util.function.Consumer<UUID> checkpoint) {
        start(h, proof -> { throw new AssertionError("Expected a contact-only snapshot"); }, true, checkpoint);
    }

    private static void start(GameTestHelper h, Function<Published, Runnable> afterPublish, boolean passive,
                              java.util.function.Consumer<UUID> checkpoint) {
        // The checked clock rejects spells too early for 24,000+1,200 prior ticks. Do not set a global game clock.
        // Use a single registered callback; modifying GameTest's scheduled-task map inside its iterator is unsafe.
        long earliest = Phase8FlightClock.DAY_TICKS + Phase8FlightClock.MIN_RAIN_TICKS + 10L;
        Runnable[] phase = new Runnable[1];
        phase[0] = () -> {
            if (h.getLevel().getGameTime() >= earliest) prepared(h, phase, afterPublish, passive, checkpoint);
        };
        h.onEachTick(() -> phase[0].run());
    }

    private static void prepared(GameTestHelper h, Runnable[] phase, Function<Published, Runnable> afterPublish, boolean passive,
                                 java.util.function.Consumer<UUID> checkpoint) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var manager = ColonyManager.get(level);
        var scene = session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)),
                TermiteSandboxSession.Kind.LINEAGE_FLIGHT_PAIR);
        var host = session.activeFlight();
        session.prepareFlightWeather(level); // tag the explicit controlled route; this does not edit world weather.
        var preclaim = session.save(new CompoundTag(), level.registryAccess());
        var mother = session.lineageColony(level, false);
        var father = session.lineageColony(level, true);
        var garden = father.part(SavannaParts.FUNGUS_GARDEN).orElseThrow();
        record Contact(BlockPos bed, BlockPos stand) {}
        var floor = father.nest().getGardenCells(level);
        var contact = floor.stream().filter(level::isEmptyBlock)
                .flatMap(b -> Direction.Plane.HORIZONTAL.stream().map(b::relative)
                        .filter(floor::contains).filter(level::isEmptyBlock)
                        .filter(p -> level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP))
                        .map(p -> new Contact(b, p))).findFirst().orElseThrow();
        for (int i = 0; i < 3; ++i)
            h.assertTrue(father.food().depositCarried(level, contact.bed(), father.food().harvestedPiece()),
                    "prepared marked meal deposit into natal comb was refused");
        garden.setAgeingSpeedForTests(100000);
        garden.grow(level);
        garden.setAgeingSpeedForTests(0);
        for (int i = 0; i < 10000 && level.getBlockState(contact.bed()).getValue(FungusCombBlock.NODULES) == 0; ++i) garden.grow(level);
        int tip = level.getBlockState(contact.bed()).getValue(FungusCombBlock.NODULES);
        h.assertTrue(tip > 0, "no marked natal source ripened");

        var f = Phase8Development.seedHomeAdultForTests(level, mother, UUID.randomUUID(), Sex.FEMALE,
                mother.nest().getHomeRoomCells(level).getFirst());
        var m = Phase8Development.seedHomeAdultForTests(level, father, UUID.randomUUID(), Sex.MALE, contact.stand());
        h.assertTrue(f != null && m != null, "unable to set up exact two registered real HOME adults");
        f.setNoAi(true);
        m.setNoAi(true);
        var fPermit = Phase8DepartureAuthority.authorize(level, mother, f, null).orElseThrow();
        var touched = Phase8DepartureAuthority.observeStarter(level, father, m, contact.bed()).orElseThrow();
        var mPermit = Phase8DepartureAuthority.authorize(level, father, m, touched).orElseThrow();
        var starter = mPermit.starter();
        h.assertTrue(starter != null && !f.natal().equals(m.natal()) && starter.source().equals(contact.bed())
                && tip == level.getBlockState(contact.bed()).getValue(FungusCombBlock.NODULES),
                "wrong parents, no real starter, or starter authorization awarded/debited edible food");

        long groundAt = level.getGameTime() + 4;
        phase[0] = () -> {
            if (level.getGameTime() < groundAt) return;
            // This is a controlled, codec-checked saved-state splice. It deliberately skips flight and weather
            // play, but preserves the actual live identity and starter evidenced by the original natal contact.
            var here = new Phase8Settlement(scene.colonyId(), scene.origin(), Set.copyOf(session.lineageParents())).geometry(1);
            var her = ground(f, fPermit, here.mouth(), mother.getCenter());
            var his = ground(m, mPermit, here.mouth(), father.getCenter());
            manager.replaceForTests(loadGrounded(level, mother, scene.colonyId(), her, null));
            manager.replaceForTests(loadGrounded(level, father, scene.colonyId(), his, starter));
            h.assertTrue(Phase8Development.departedBody(level, f).progress().equals(her)
                    && Phase8Development.departedBody(level, m).progress().equals(his)
                    && starter.equals(Phase8Development.departedBody(level, m).starter()),
                    "prepared codec reload did not retain exact real pairs and source receipt");
            var beside = here.mouth().south();
            place(f, beside, -.22);
            place(m, beside, .22);
            var paired = Phase8Tandem.tryPair(level, UUID.randomUUID(), f, her, m, his, host.bounds()).orElseThrow();
            // The live ticker may already have paired these same two bodies before this callback.
            // Adopt only its exact reciprocal identities; never replace a different current pairing.
            var current = host.pairs().stream().filter(p -> p.female().equals(paired.female())
                    && p.male().equals(paired.male())).findFirst().orElse(null);
            if (current == null) {
                h.assertTrue(host.writePair(null, paired), "C4 did not accept exact C3 physical encounter");
                current = paired;
            }
            if (passive) {
                f.setNoAi(false);
                m.setNoAi(false);
                long released = level.getGameTime();
                UUID pair = current.id();
                SavannaMod.LOGGER.info("[p8-excavation] STAGED contact, not flight. tick={} female={} male={} pair={} site={}",
                        released, f.getUUID(), m.getUUID(), pair, here.mouth());
                if (checkpoint != null) {
                    phase[0] = () -> {};
                    checkpoint.accept(pair);
                    return;
                }
                phase[0] = () -> {
                    long dt = level.getGameTime() - released;
                    var row = host.plots().stream().filter(p -> pair.equals(p.pair())).findFirst().orElse(null);
                    if (dt % 100 == 0)
                        SavannaMod.LOGGER.info("[p8-excavation] dt={} female={} male={} claim={}", dt, f.position(), m.position(), row);
                    h.assertTrue(dt <= 2510, "No autonomous excavation after staged contact: " + row);
                    if (row == null || !row.stage().equals("BOUND")) return;
                    var seal = host.recordedSeal(pair);
                    h.assertTrue(seal != null && row.femaleDigs() > 0 && row.maleDigs() > 0 && seal.pair().equals(pair)
                            && seal.female().member().equals(f.getUUID()) && seal.male().member().equals(m.getUUID())
                            && seal.starter().token().equals(starter.token()) && f.isRemoved() && m.isRemoved()
                            && level.getBlockState(seal.center()).is(SavannaBlocks.TERMITE_MOUND.get())
                            && Phase8DaughterBinding.publishedFounderAuthority(level, seal) == Phase8DaughterBinding.FounderAuthority.LIVE_PAIR,
                            "Natural excavation lacked both diggers, native mound, starter or exact living daughter");
                    SavannaMod.LOGGER.info("[p8-excavation] STAGED contact to autonomous native seal dt={} claim={} seal={}", dt, row, seal);
                    h.succeed();
                };
                return;
            }
            phase[0] = guideToNativeBinding(h, session, host, here, current.id(), f, m, starter, preclaim, proof -> {
                var following = afterPublish.apply(proof);
                phase[0] = following == null ? () -> {} : following;
            });
        };
    }

    private static Colony loadGrounded(ServerLevel level, Colony parent, UUID arena,
                                       Phase8FlightProgress progress, StarterReceipt starter) {
        var snapshot = parent.save();
        var data = snapshot.getCompound("foodCycleTrial").getCompound("lineageDevelopment");
        var home = data.getList("home", Tag.TAG_COMPOUND);
        for (int i = home.size() - 1; i >= 0; --i)
            if (progress.member().equals(home.getCompound(i).getUUID("member"))) home.remove(i);
        data.putInt("format", 3);
        data.putLong("clock", level.getGameTime());
        var clock = new Phase8FlightClock();
        long at = progress.departedAt();
        for (int i = -25200; i <= 0; ++i) clock.observe(at + i, 36000L + i, i >= -1200 && i < 0);
        if (!clock.recordDeparture(at, new Phase8FlightClock.LaunchGates(true, true, true, false)))
            throw new IllegalStateException("Invalid synthetic historical weather for grounded fixture");
        var departure = new CompoundTag();
        departure.putInt("format", 1);
        departure.putUUID("natal", parent.getId());
        departure.putUUID("arena", arena);
        departure.putLong("mound", parent.getCenter().asLong());
        departure.put("clock", clock.save());
        var rows = new ListTag();
        var row = new CompoundTag();
        row.put("progress", progress.save());
        if (starter != null) row.put("starter", starter.save());
        rows.add(row);
        departure.put("departed", rows);
        data.put("departures", departure);
        var colonies = new ListTag();
        colonies.add(snapshot);
        var managerSnapshot = new CompoundTag();
        managerSnapshot.put("colonies", colonies);
        return java.util.Objects.requireNonNull(
                ColonyManager.loadForTests(managerSnapshot, level.getGameTime()).getColony(parent.getId()),
                "Prepared exact grounded receipt was quarantined by the real colony reader");
    }

    private static Phase8FlightProgress ground(TermiteAlateEntity body,
            Phase8DepartureAuthority.DeparturePermit permit, BlockPos at, BlockPos mound) {
        long tick = permit.key().departedAt();
        var side = at.getX() >= mound.getX() ? Phase8FlankTrial.Side.EAST : Phase8FlankTrial.Side.WEST;
        BlockPos outlet = Phase8FlankTrial.flank(mound, side).plug().above();
        var course = new Phase8FlightProgress.Course(mound, outlet, at, mound.getY() + 18);
        return new Phase8FlightProgress(body.getUUID(), body.natal(), body.sex(), permit.key().generation(),
                tick, tick, course, Phase8FlightProgress.Stage.GROUNDED, tick + 3, tick + 3,
                permit.starter() == null ? null : permit.starter().token());
    }

    private static Runnable guideToNativeBinding(GameTestHelper h, TermiteSandboxSession session, Phase8FlightScene host,
            Phase8Settlement.Geometry site, UUID pair, TermiteAlateEntity f, TermiteAlateEntity m, StarterReceipt starter,
            CompoundTag preclaim, Consumer<Published> published) {
        var level = h.getLevel();
        var manager = ColonyManager.get(level);
        var scene = session.scene();
        var veto = new AtomicBoolean(true);
        var attempted = new AtomicBoolean();
        Consumer<EntityJoinLevelEvent> refuseFirstNativeKing = event -> {
            if (veto.get() && event.getLevel() == level && event.getEntity() instanceof TermiteKingEntity king
                    && site.room().contains(king.blockPosition())) {
                attempted.set(true);
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(refuseFirstNativeKing);
        var registered = new AtomicBoolean(true);
        Runnable cleanup = () -> {
            if (registered.getAndSet(false)) NeoForge.EVENT_BUS.unregister(refuseFirstNativeKing);
        };
        long start = level.getGameTime();
        Runnable step = () -> {
            var raw = session.save(new CompoundTag(), level.registryAccess()).getCompound("flight").getCompound("plots");
            // This copy is read-only telemetry. Session.matchesCommittedSeal asks the *live* canonical witness.
            var saved = Phase8Settlement.read(raw, scene.colonyId(), scene.origin(),
                    Set.copyOf(session.lineageParents()), level.getGameTime());
            h.assertTrue(level.getGameTime() <= start + 290, "timed out awaiting controlled actual physical seal/binding: "
                    + saved.plots() + " f=" + f.blockPosition() + " m=" + m.blockPosition());
            var seal = saved.recordedSeal(pair);
            if (seal != null) {
                h.assertTrue(session.matchesCommittedSeal(seal)
                        && level.getBlockState(site.mouth()).is(SavannaBlocks.TERMITE_MOUND.get())
                        && starter.token().equals(seal.starter().token()) && starter.observedAt() == seal.starter().observedAt()
                        && starter.source().equals(seal.starter().source()), "physical seal or actual starter receipt changed");
                var child = manager.getColony(seal.daughter());
                if (veto.get()) {
                    h.assertTrue(attempted.get() && child == null && f.isAlive() && m.isAlive()
                            && Phase8Development.departedBody(level, f).seal() == null
                            && starter.equals(Phase8Development.departedBody(level, m).starter()),
                            "vetoed native registration mutated source parents, published, or prematurely acknowledged");
                    veto.set(false);
                    cleanup.run();
                    SavannaMod.LOGGER.info("[p8-native-bind-controlled] actual physical seal at {}, real king registration vetoed; original actors, token and empty child preserved",
                            seal.sealedAt());
                    return; // production periodic retry must find the exact same actual seal.
                }
                if (child == null) return;
                var birth = child.royalLineage().orElseThrow().birth();
                var femaleRow = Phase8Development.departureFor(level, f.natal(), f.getUUID());
                var maleRow = Phase8Development.departureFor(level, m.natal(), m.getUUID());
                h.assertTrue(saved.bound(pair) && child.getQueen(level) != null && child.getKing(level) != null
                        && birth.queenNatal().equals(f.natal()) && birth.kingNatal().equals(m.natal())
                        && birth.queenMember().equals(f.getUUID()) && birth.kingMember().equals(m.getUUID())
                        && birth.queenBody().equals(child.getQueen(level).getUUID())
                        && birth.kingBody().equals(child.getKing(level).getUUID())
                        && !birth.queenBody().equals(f.getUUID()) && !birth.kingBody().equals(m.getUUID())
                        && birth.boundAt() > seal.sealedAt() && birth.starter().equals(starter.token())
                        && birth.starterObservedAt() == starter.observedAt()
                        && femaleRow.seal() != null && femaleRow.seal().equals(maleRow.seal())
                        && femaleRow.seal().daughter().equals(child.getId()) && starter.equals(maleRow.starter())
                        && f.isRemoved() && m.isRemoved() && child.food().getFood() == 0 && !child.food().hasHadFood(),
                        "positive bind lacked both actual native founders, exact origin and acknowledgements, or minted edible stock");
                SavannaMod.LOGGER.info("[p8-native-bind-controlled] prepared grounded pair {} physical seal={} unique daughter={} starter={} two parent acks",
                        pair, seal.sealedAt(), child.getId(), starter.token());
                published.accept(new Published(child, seal, starter, preclaim));
                return;
            }
            var livePair = host.pairs().stream().filter(p -> pair.equals(p.id())).findFirst().orElseThrow();
            var claim = saved.plots().stream().filter(p -> pair.equals(p.pair())).findFirst().orElse(null);
            if (claim != null) {
                h.assertTrue(manager.getColony(claim.reservedDaughter()) == null, "digging published a provisional child");
                var open = new ArrayList<BlockPos>(List.of(site.mouth()));
                site.digCells().stream().filter(level::isEmptyBlock).forEach(open::add);
                if (open.size() == site.digCells().size() + 1) {
                    place(f, site.room().getFirst(), 0);
                    place(m, site.mouth().below(), 0);
                } else {
                    for (var target : site.digCells()) {
                        if (level.isEmptyBlock(target)) continue;
                        var stand = open.stream().filter(p -> p.distManhattan(target) == 1).findFirst().orElse(null);
                        if (stand == null) continue;
                        place(claim.femaleDigs() <= claim.maleDigs() ? f : m, stand, 0);
                        break;
                    }
                }
            }
            host.trySettle(level, livePair, f, m);
        };
        return () -> {
            try {
                step.run();
            } catch (RuntimeException | AssertionError failure) {
                cleanup.run();
                throw failure;
            }
        };
    }

    private static void place(TermiteAlateEntity body, BlockPos p, double dx) {
        Vec3 at = Vec3.atBottomCenterOf(p);
        body.getNavigation().stop();
        body.moveTo(at.x() + dx, at.y(), at.z(), 0, 0);
        body.setDeltaMovement(Vec3.ZERO);
        body.setOnGround(true);
    }
}
