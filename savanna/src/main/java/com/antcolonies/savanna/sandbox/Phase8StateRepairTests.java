package com.antcolonies.savanna.sandbox;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8StarterGarden;
import com.antcolonies.savanna.colony.Phase8Tandem;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Isolated, one fresh world per filter. Explicitly mixed histories, not naturally observed corruption. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8StateRepairTests {
    private static final String SESSION = "antcolonies_termite_sandbox", MANAGER = "antcolonies_colonies";
    private Phase8StateRepairTests() {}

    private static TermiteSandboxSession start(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        session.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE);
        return session;
    }

    private static TermiteAlateEntity restore(ServerLevel level, CompoundTag saved) {
        var body = SavannaEntities.TERMITE_ALATE.get().create(level);
        body.load(saved.copy());
        return body;
    }

    private static boolean listed(ServerLevel level, Colony colony, UUID id, Sex sex) {
        return Phase8Development.candidates(level, colony, sex).candidates().stream().anyMatch(c -> c.member().equals(id));
    }

    private static CompoundTag development(Colony colony) {
        return colony.save().getCompound("foodCycleTrial").getCompound("lineageDevelopment");
    }

    @GameTest(template = "arena", batch = "p8_reverse", timeoutTicks = 27000, skyAccess = true)
    public static void phase8BoundOverridesOlderHomeBothSexes(GameTestHelper h) {
        var level = h.getLevel();
        var storage = level.getDataStorage();
        CompoundTag[] early = new CompoundTag[3];
        h.onEachTick(() -> {
            if (level.getGameTime() < 25210 || early[0] != null) return;
            var s = TermiteSandboxSession.get(level);
            var mom = s.lineageColony(level, false);
            var dad = s.lineageColony(level, true);
            if (mom == null || dad == null) return;
            var f = Phase8Development.homeFeedingBodies(level, mom);
            var m = Phase8Development.homeFeedingBodies(level, dad);
            if (f.size() != 1 || m.size() != 1) return;
            early[0] = ColonyManager.get(level).save(new CompoundTag(), level.registryAccess()).copy();
            early[1] = f.getFirst().saveWithoutId(new CompoundTag()).copy();
            early[2] = m.getFirst().saveWithoutId(new CompoundTag()).copy();
            SavannaMod.LOGGER.info("[p8-reverse] authentic HOME t={} f={} m={}", level.getGameTime(),
                    f.getFirst().getUUID(), m.getFirst().getUUID());
        });
        Phase8LiveBindingFixture.startWithPublished(h, proof -> {
            h.assertTrue(early[0] != null, "Missed authentic HOME window");
            var seal = proof.seal();
            var f = new Phase8Tandem.Member(seal.female().member(), seal.female().natal(), Sex.FEMALE);
            var m = new Phase8Tandem.Member(seal.male().member(), seal.male().natal(), Sex.MALE);
            var latest = TermiteSandboxSession.get(level).save(new CompoundTag(), level.registryAccess()).copy();
            var newer = TermiteSandboxSession.load(latest, level.registryAccess());
            var host = newer.activeFlight();
            h.assertTrue(host != null && host.matchesPointer(seal.arena(), seal.plot(), seal.pair(), seal.daughter(), seal.sealedAt())
                    && host.settlementOwnsMember(f) && host.settlementOwnsMember(m)
                    && proof.child().lineageBirthAllowed(level), "No native published daughter or BOUND history");
            var older = ColonyManager.loadForTests(early[0].copy(), level.getGameTime());
            h.assertTrue(older.getColony(seal.daughter()) == null, "Early manager already had child");
            var pre = TermiteSandboxSession.load(proof.preclaimSession().copy(), level.registryAccess());
            var publishedQueen = proof.child().getQueen(level);
            storage.set(SESSION, pre);
            h.assertTrue(!proof.child().lineageBirthAllowed(level) && !pre.rejectsRetiredEntity(publishedQueen)
                    && Phase8Development.homeFeedingBodies(level, pre.lineageColony(level, false)).isEmpty(),
                    "Older session activated a later daughter or reclaimed a departed adult");
            // Cross the *manager* rows separately: old parents, new native child, still preclaim session.
            // The immutable child proof alone must veto HOME, even with its outer version unavailable.
            var currentManager = ColonyManager.get(level);
            for (boolean future : new boolean[]{false, true}) {
                var mixed = early[0].copy();
                var child = proof.child().save().copy();
                if (future) child.getCompound(RoyalLineage.KEY).putInt("format", Integer.MAX_VALUE);
                mixed.getList("colonies", Tag.TAG_COMPOUND).add(child);
                var cross = ColonyManager.loadForTests(mixed, level.getGameTime());
                storage.set(MANAGER, cross);
                h.assertTrue(cross.inactiveVersion(seal.daughter()) == future
                        && !listed(level, pre.lineageColony(level, false), f.id(), Sex.FEMALE)
                        && !listed(level, pre.lineageColony(level, true), m.id(), Sex.MALE)
                        && cross.save(new CompoundTag(), level.registryAccess()).getList("colonies", Tag.TAG_COMPOUND).contains(child),
                        "A later daughter record lost its founders to an older parent or was changed");
            }
            storage.set(MANAGER, currentManager);
            storage.set(SESSION, newer);
            var childQueen = proof.child().getQueen(level);
            var childKing = proof.child().getKing(level);
            h.assertTrue(childQueen != null && childKing != null, "Restoring coherent session did not restore royals");
            childQueen.discard();
            childKing.discard();
            storage.set(MANAGER, older);
            return new Runnable() {
                int ticks;
                TermiteAlateEntity female, male, sibling;

                @Override public void run() {
                    var mom = newer.lineageColony(level, false);
                    var dad = newer.lineageColony(level, true);
                    h.assertTrue(mom != null && dad != null && older.getColony(seal.daughter()) == null
                            && host.settlementOwnsMember(f) && host.settlementOwnsMember(m), "Lost mixed witnesses");
                    if (++ticks == 1) {
                        boolean absentListed = listed(level, mom, f.id(), Sex.FEMALE) || listed(level, dad, m.id(), Sex.MALE);
                        female = restore(level, early[1]);
                        h.assertTrue(female.getUUID().equals(f.id()) && level.addFreshEntity(female), "Older female did not rejoin");
                        boolean home = Phase8Development.ownsBody(level, female);
                        boolean feed = Phase8Development.homeFeedingBodies(level, mom).contains(female);
                        boolean permit = Phase8DepartureAuthority.authorize(level, mom, female, null).isPresent();
                        SavannaMod.LOGGER.info("[p8-reverse] t={} BOUND={} noChild=true absentListed={} femaleHOME={} feed={} permit={}",
                                level.getGameTime(), seal.pair(), absentListed, home, feed, permit);
                        h.assertTrue(!absentListed && !home && !feed && !permit, "BOUND founder still authorized as HOME");
                    }
                    if (ticks == 25) {
                        male = restore(level, early[2]);
                        h.assertTrue(male.getUUID().equals(m.id()) && level.addFreshEntity(male)
                                && !Phase8Development.ownsBody(level, male)
                                && !Phase8Development.homeFeedingBodies(level, dad).contains(male)
                                && Phase8DepartureAuthority.observeStarter(level, dad, male, proof.starter().source()).isEmpty()
                                && !listed(level, dad, m.id(), Sex.MALE), "Late BOUND male regained HOME");
                        var spot = mom.nest().getHomeChamber(level).room().stream()
                                .filter(p -> !p.equals(female.blockPosition()) && level.isEmptyBlock(p)
                                        && level.getBlockState(p.below()).isSolidRender(level, p.below()))
                                .findFirst().orElseThrow();
                        sibling = Phase8Development.seedHomeAdultForTests(level, mom, UUID.randomUUID(), Sex.MALE, spot);
                        h.assertTrue(sibling != null && listed(level, mom, sibling.getUUID(), Sex.MALE)
                                && Phase8Development.homeFeedingBodies(level, mom).contains(sibling), "Unrelated sibling lost HOME");
                        newer.challengeRoyalLoss(level, false, RoyalLineage.Role.QUEEN);
                        newer.challengeRoyalLoss(level, false, RoyalLineage.Role.KING);
                    }
                    var r = mom.royalLineage().orElseThrow();
                    h.assertTrue(!f.id().equals(r.queenMember()) && (r.attempt() == null || !r.attempt().reserves(f.id())),
                            "Founder was reserved or promoted at home");
                    if (ticks != 200) return;
                    var again = ColonyManager.loadForTests(older.save(new CompoundTag(), level.registryAccess()), level.getGameTime());
                    var reread = TermiteSandboxSession.load(newer.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
                    storage.set(MANAGER, again);
                    storage.set(SESSION, reread);
                    var original = again.getColony(f.natal());
                    h.assertTrue(female.isAlive() && male.isAlive() && !Phase8Development.ownsBody(level, female)
                            && !Phase8Development.ownsBody(level, male) && !listed(level, original, f.id(), Sex.FEMALE)
                            && Phase8Development.issuedHomeMembers(level, original).containsKey(f.id())
                            && Phase8Development.issuedHomeMembers(level, again.getColony(m.natal())).containsKey(m.id())
                            && reread.activeFlight().settlementOwnsMember(f) && reread.activeFlight().settlementOwnsMember(m)
                            && again.getColony(seal.daughter()) == null && r.attempt() != null,
                            "Reread erased evidence, activated founders, or minted daughter");
                    SavannaMod.LOGGER.info("[p8-reverse] t={} controlled both snapshot orders; late male={} sibling={} attempt={} gen={} held both actors",
                            level.getGameTime(), m.id(), sibling.getUUID(), r.attempt().status(), r.generation());
                    h.succeed();
                }
            };
        });
    }

    @GameTest(template = "arena", batch = "p8_join_repair", timeoutTicks = 600, skyAccess = true)
    public static void phase8LethalOrCanceledHomeIsAtomic(GameTestHelper h) {
        var level = h.getLevel();
        var session = start(h);
        var mom = session.lineageColony(level, false);
        for (Sex target : List.of(Sex.MALE, Sex.FEMALE)) for (boolean cancel : new boolean[]{true, false}) {
            var staged = new TermiteAlateEntity[1];
            Consumer<EntityJoinLevelEvent> hook = e -> {
                if (e.getLevel() != level || !(e.getEntity() instanceof TermiteAlateEntity a) || a.sex() != target) return;
                h.assertTrue(staged[0] == null && level.getEntity(a.getUUID()) == null, "Already registered");
                staged[0] = a;
                if (cancel) e.setCanceled(true);
                else h.assertTrue(a.hurt(level.damageSources().genericKill(), Float.MAX_VALUE) && !a.isAlive(),
                        "Lethal native join stimulus refused");
            };
            NeoForge.EVENT_BUS.addListener(hook);
            boolean refused = false;
            try { session.prepareRetainedPair(level, false); }
            catch (IllegalStateException failure) { refused = true; }
            finally { NeoForge.EVENT_BUS.unregister(hook); }
            h.assertTrue(staged[0] != null && refused, "Expected native registration refusal");
            UUID id = staged[0].getUUID();
            var issued = Phase8Development.issuedHomeMembers(level, mom);
            var reread = Phase8Development.issuedHomeMembers(level, Colony.load(mom.save().copy()));
            SavannaMod.LOGGER.info("[p8-join] sex={} cancel={} staged={} living={} registered={} issued={} listed={} reread={}",
                    target, cancel, id, staged[0].isAlive(), level.getEntity(id) == staged[0], issued, listed(level, mom, id, target), reread);
            h.assertTrue(issued.isEmpty() && reread.isEmpty() && !listed(level, mom, id, target)
                    && level.getEntity(id) != staged[0] && development(mom).getList("home", Tag.TAG_COMPOUND).isEmpty(),
                    "Failed staged insert left an owner or a body");
        }
        var stage = new TermiteAlateEntity[2];
        Consumer<EntityJoinLevelEvent> invalidateFirst = e -> {
            if (e.getLevel() != level || !(e.getEntity() instanceof TermiteAlateEntity a)) return;
            if (a.sex() == Sex.FEMALE) stage[0] = a;
            else {
                stage[1] = a;
                h.assertTrue(level.getEntity(stage[0].getUUID()) == stage[0]
                        && stage[0].hurt(level.damageSources().genericKill(), Float.MAX_VALUE),
                        "First body was not invalidated by second callback");
            }
        };
        NeoForge.EVENT_BUS.addListener(invalidateFirst);
        boolean refused = false;
        try { session.prepareRetainedPair(level, false); }
        catch (IllegalStateException failure) { refused = true; }
        finally { NeoForge.EVENT_BUS.unregister(invalidateFirst); }
        h.assertTrue(refused && stage[0] != null && stage[1] != null
                && level.getEntity(stage[0].getUUID()) == null && level.getEntity(stage[1].getUUID()) == null
                && Phase8Development.issuedHomeMembers(level, mom).isEmpty()
                && development(mom).getList("retired", Tag.TAG_COMPOUND).isEmpty(),
                "Invalidated first insertion left partial ownership");
        session.prepareRetainedPair(level, false);
        var valid = Phase8Development.issuedHomeMembers(level, mom);
        h.assertTrue(valid.size() == 2 && Phase8Development.homeFeedingBodies(level, mom).size() == 2, "Retry did not yield one pair");
        h.runAfterDelay(60, () -> {
            h.assertTrue(valid.equals(Phase8Development.issuedHomeMembers(level, mom))
                    && Phase8Development.candidates(level, mom, Sex.FEMALE).candidates().size() == 1
                    && Phase8Development.candidates(level, mom, Sex.MALE).candidates().size() == 1,
                    "Staged ghost or lost candidate after delay");
            h.succeed();
        });
    }

    @GameTest(template = "arena", batch = "p8_fence_repair", timeoutTicks = 600, skyAccess = true)
    public static void phase8ResetFencesRetiredAndIssuedOnly(GameTestHelper h) {
        var level = h.getLevel();
        var session = start(h);
        var mom = session.lineageColony(level, false);
        var origin = session.scene().origin();
        session.prepareRetainedPair(level, false);
        var bodies = Phase8Development.homeFeedingBodies(level, mom);
        var f = bodies.stream().filter(a -> a.sex() == Sex.FEMALE).findFirst().orElseThrow();
        var m = bodies.stream().filter(a -> a.sex() == Sex.MALE).findFirst().orElseThrow();
        var oldF = f.saveWithoutId(new CompoundTag()).copy();
        var oldM = m.saveWithoutId(new CompoundTag()).copy();
        h.assertTrue(f.hurt(level.damageSources().genericKill(), Float.MAX_VALUE) && !f.isAlive(), "Lethal stimulus failed");
        f.discard();
        h.assertTrue(Phase8Development.issuedHomeMembers(level, mom).size() == 1
                && development(mom).getList("retired", Tag.TAG_COMPOUND).getCompound(0).getUUID("member").equals(f.getUUID()),
                "No positive death receipt");
        session.clearForReset(level);
        var restored = TermiteSandboxSession.load(session.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        level.getDataStorage().set(SESSION, restored);
        var foreign = restore(level, oldF);
        foreign.setUUID(UUID.randomUUID());
        var wrongSex = oldF.copy();
        wrongSex.putString("lineageSex", Sex.MALE.name());
        var wrongNatal = oldF.copy();
        wrongNatal.putUUID("lineageNatal", UUID.randomUUID());
        boolean dead = restored.rejectsRetiredEntity(restore(level, oldF));
        boolean issued = restored.rejectsRetiredEntity(restore(level, oldM));
        SavannaMod.LOGGER.info("[p8-fence] dead={} protected={} issued={} protected={}", f.getUUID(), dead, m.getUUID(), issued);
        h.assertTrue(dead && issued && !restored.rejectsRetiredEntity(foreign)
                && !restored.rejectsRetiredEntity(restore(level, wrongSex)) && !restored.rejectsRetiredEntity(restore(level, wrongNatal)),
                "Missing exact former owner or suppressed unrelated identity");
        restored.startLineage(level, origin, TermiteSandboxSession.Kind.LINEAGE);
        restored.validateReset(level, null);
        h.assertTrue(restored.rejectsRetiredEntity(restore(level, oldF))
                && restored.rejectsRetiredEntity(restore(level, oldM)), "Replacement erased fence");
        h.succeed();
    }

    @GameTest(template = "arena", batch = "p8_window_repair", timeoutTicks = 600, skyAccess = true)
    public static void phase8ForgedWindowCannotAuthorizeReset(GameTestHelper h) {
        var level = h.getLevel();
        var session = start(h);
        var mom = session.lineageColony(level, false);
        var pos = mom.getCenter().offset(10, -1, 10);
        var genuine = session.save(new CompoundTag(), level.registryAccess());
        var clean = TermiteSandboxSession.load(genuine.copy(), level.registryAccess());
        level.getDataStorage().set(SESSION, clean);
        clean.validateReset(level, null);
        var visitor = EntityType.PIG.create(level);
        visitor.moveTo(mom.getCenter().above(), 0, 0);
        h.assertTrue(level.addFreshEntity(visitor), "Visitor did not join");
        boolean refused = false;
        try { clean.validateReset(level, null); }
        catch (IllegalStateException blocked) { refused = true; }
        h.assertTrue(refused && visitor.isAlive(), "Existing visitor was not protected");
        visitor.discard();
        clean.validateReset(level, null);
        h.assertTrue(level.setBlockAndUpdate(pos, Blocks.GLASS.defaultBlockState()), "Foreign glass not placed");
        var altered = genuine.copy();
        var cells = altered.getList("households", Tag.TAG_COMPOUND).getCompound(0).getList("cells", Tag.TAG_COMPOUND);
        var forged = new CompoundTag();
        forged.putLong("pos", pos.asLong());
        forged.putString("kind", "WINDOW");
        cells.add(forged);
        var read = TermiteSandboxSession.load(altered, level.registryAccess());
        level.getDataStorage().set(SESSION, read);
        refused = false;
        try { read.validateReset(level, null); }
        catch (IllegalStateException blocked) { refused = true; }
        SavannaMod.LOGGER.info("[p8-window] genuineVisitorProtected=true forgedWindow={} refused={} glass={}",
                pos.toShortString(), refused, level.getBlockState(pos).is(Blocks.GLASS));
        h.assertTrue(refused && read.scene() == null && read.save(new CompoundTag(), level.registryAccess()).equals(altered)
                && level.getBlockState(pos).is(Blocks.GLASS), "Extra WINDOW entry authorized changed land or lost bytes");
        h.succeed();
    }

    @GameTest(template = "arena", batch = "p8_starter_source", timeoutTicks = 27000, skyAccess = true)
    public static void phase8StarterBoundToNatalFootprint(GameTestHelper h) {
        var level = h.getLevel();
        Phase8LiveBindingFixture.startWithPublished(h, proof -> {
            var session = TermiteSandboxSession.get(level);
            var father = session.lineageColony(level, true);
            var male = proof.seal().male();
            var source = proof.starter().source();
            var world = ColonyManager.get(level).save(new CompoundTag(), level.registryAccess());
            var scene = session.save(new CompoundTag(), level.registryAccess());
            h.assertTrue(father.getId().equals(male.natal()) && level.setBlockAndUpdate(source, Blocks.AIR.defaultBlockState())
                    && Phase8Development.finishVerifiedSettlement(level, proof.seal())
                    && proof.starter().equals(Phase8Development.departureFor(level, male.natal(), male.member()).starter())
                    && TermiteSandboxSession.load(scene.copy(), level.registryAccess()).matchesCommittedSeal(proof.seal())
                    && ColonyManager.loadForTests(world.copy(), level.getGameTime()).getColony(male.natal()) != null,
                    "A prior, authenticated bed became invalid after normal physical change");
            var bad = source.east(1_000_000);
            var forged = scene.copy();
            forged.getCompound("flight").getCompound("plots").getList("rows", Tag.TAG_COMPOUND).getCompound(0)
                    .getCompound("starter").putLong("source", bad.asLong());
            var read = TermiteSandboxSession.load(forged, level.registryAccess());
            var altered = world.copy();
            var row = (CompoundTag) altered.getList("colonies", Tag.TAG_COMPOUND).stream()
                    .filter(t -> ((CompoundTag)t).getUUID("id").equals(male.natal())).findFirst().orElseThrow();
            var departure = row.getCompound("foodCycleTrial").getCompound("lineageDevelopment").getCompound("departures")
                    .getList("departed", Tag.TAG_COMPOUND).getCompound(0);
            departure.getCompound("starter").putLong("source", bad.asLong());
            var held = ColonyManager.loadForTests(altered, level.getGameTime());
            SavannaMod.LOGGER.info("[p8-source] controlled male={} actual={} altered={} token={} oldBedRemoved=true ledgerActive={} sceneActive={}",
                    male.member(), source, bad, proof.starter().token(), held.getColony(male.natal()) != null, read.scene() != null);
            h.assertTrue(held.getColony(male.natal()) == null && held.inactiveVersion(male.natal())
                    && held.save(new CompoundTag(), level.registryAccess()).getList("colonies", Tag.TAG_COMPOUND).contains(row)
                    && read.scene() == null && read.save(new CompoundTag(), level.registryAccess()).equals(forged),
                    "Impossible source was accepted or unrecognized record rewritten");
            departure.getCompound("starter").putLong("source", source.asLong());
            departure.getCompound("starter").putLong("generation", 2);
            departure.getCompound("progress").putLong("generation", 2);
            h.assertTrue(ColonyManager.loadForTests(altered, level.getGameTime()).inactiveVersion(male.natal()),
                    "Future generation in progress and starter overrode the natal lineage");
            var another = father.nest().getGardenCells(level).stream().filter(p -> !p.equals(source)).findFirst().orElseThrow();
            for (String variant : List.of("depleted", "shaft", "other-bed", "epoch", "epoch-all", "unknown", "missing")) {
                checkStarterAnchors(h, world.copy(), scene.copy(), proof, father.getCenter().below(3), another, variant);
            }
            // A real positive end marker, rather than an absent/quarantined manager row, is a distinct case.
            var manager = ColonyManager.get(level);
            manager.colonyEnded(level, father);
            var copy = ColonyManager.loadForTests(manager.save(new CompoundTag(), level.registryAccess()), level.getGameTime());
            level.getDataStorage().set(MANAGER, copy);
            var child = copy.getColony(proof.child().getId());
            h.assertTrue(copy.endedAway(male.natal()) && copy.getColony(male.natal()) == null
                    && child.lineageBirthAllowed(level) && Phase8StarterGarden.status(level, child) == Phase8StarterGarden.Status.DORMANT
                    && !child.food().hasHadFood(), "Confirmed natal end erased or consumed historical starter");
            SavannaMod.LOGGER.info("[p8-source] controlled natal end after sealed birth: old receipt retained, no food");
            h.succeed();
            return null;
        });
    }

    private static CompoundTag owner(CompoundTag world, UUID id) {
        return (CompoundTag) world.getList("colonies", Tag.TAG_COMPOUND).stream()
                .filter(t -> ((CompoundTag)t).getUUID("id").equals(id)).findFirst().orElseThrow();
    }

    private static CompoundTag ledger(CompoundTag parent) {
        return parent.getCompound("foodCycleTrial").getCompound("lineageDevelopment").getCompound("departures");
    }

    /** Contradictory copies of genuine authorizations; neither stock nor a live actor is used as a witness. */
    private static void checkStarterAnchors(GameTestHelper h, CompoundTag world, CompoundTag scene,
            Phase8LiveBindingFixture.Published proof, BlockPos shaft, BlockPos otherBed, String variant) {
        var level = h.getLevel();
        var savedManager = ColonyManager.get(level);
        var savedScene = TermiteSandboxSession.get(level);
        var natal = proof.seal().male().natal();
        var childId = proof.child().getId();
        var parent = owner(world, natal);
        var ledger = ledger(parent);
        var departure = ledger.getList("departed", Tag.TAG_COMPOUND).getCompound(0);
        var born = owner(world, childId).getCompound(RoyalLineage.KEY).getCompound("birth");
        var plot = scene.getCompound("flight").getCompound("plots").getList("rows", Tag.TAG_COMPOUND).getCompound(0);
        var receipt = plot.getCompound("starter");
        switch (variant) {
            case "shaft", "other-bed" -> {
                long wrong = ("shaft".equals(variant) ? shaft : otherBed).asLong();
                receipt.putLong("source", wrong);
                born.putLong("starterSource", wrong);
            }
            case "epoch", "epoch-all" -> {
                receipt.putLong("generation", 97);
                born.putLong("starterGeneration", 97);
                if (variant.equals("epoch-all")) {
                    departure.getCompound("starter").putLong("generation", 97);
                    departure.getCompound("progress").putLong("generation", 97);
                }
            }
            case "unknown" -> ledger.putInt("format", Integer.MAX_VALUE);
            case "missing" -> world.getList("colonies", Tag.TAG_COMPOUND).remove(parent);
            case "depleted" -> { }
            default -> throw new IllegalArgumentException(variant);
        }
        try {
            var restored = ColonyManager.loadForTests(world.copy(), level.getGameTime());
            var session = TermiteSandboxSession.load(scene.copy(), level.registryAccess());
            level.getDataStorage().set(MANAGER, restored);
            level.getDataStorage().set(SESSION, session);
            var child = restored.getColony(childId);
            boolean allowed = child != null && child.lineageBirthAllowed(level);
            var state = child == null ? null : Phase8StarterGarden.status(level, child);
            boolean positive = variant.equals("depleted");
            var result = restored.save(new CompoundTag(), level.registryAccess());
            boolean retained = (variant.equals("missing") || ledger(owner(result, natal)).equals(ledger))
                    && owner(result, childId).getCompound(RoyalLineage.KEY).getCompound("birth").equals(born)
                    && session.save(new CompoundTag(), level.registryAccess()).getCompound("flight").getCompound("plots")
                            .equals(scene.getCompound("flight").getCompound("plots"));
            SavannaMod.LOGGER.info("[p8-source] controlled variant={} parentActive={} sceneActive={} childAllowed={} starter={} retained={}",
                    variant, restored.getColony(natal) != null, session.activeFlight() != null, allowed, state, retained);
            h.assertTrue(retained && allowed == positive && state == (positive
                    ? Phase8StarterGarden.Status.DORMANT : Phase8StarterGarden.Status.HELD)
                    && (!variant.equals("shaft") || session.activeFlight() == null)
                    && (positive || TermiteSandboxSession.currentFlightForagingSky(level, child) == null),
                    "Wrong source eligibility or lost evidence: " + variant);
        } finally {
            level.getDataStorage().set(MANAGER, savedManager);
            level.getDataStorage().set(SESSION, savedScene);
        }
    }
}
